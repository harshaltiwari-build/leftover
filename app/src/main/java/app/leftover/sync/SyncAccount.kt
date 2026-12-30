package app.leftover.sync

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import app.leftover.data.SettingsRepository
import app.leftover.data.db.LeftoverDatabase
import app.leftover.data.db.SyncRowEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.security.GeneralSecurityException

enum class SyncState { OFF, CHOOSE, SYNCING, SYNCED, OFFLINE, SIGNED_OUT, PROBLEM }
data class SyncView(val state: SyncState = SyncState.OFF, val email: String = "", val last: Long = 0, val waiting: Int = 0, val message: String? = null) {
    /** Signed in, whether or not there's a connection right now. */
    val on get() = state in setOf(SyncState.SYNCING, SyncState.SYNCED, SyncState.OFFLINE, SyncState.PROBLEM)
}

/**
 * Signing in, and keeping this phone and the synced copy the same without being asked. Nothing here goes online until
 * someone signs in, and it stops the moment they sign out.
 */
class SyncAccount(private val app: Application, private val db: LeftoverDatabase, private val book: SyncBook, private val server: SyncServer, private val settings: SettingsRepository, private val scope: CoroutineScope) {
    private val _view = MutableStateFlow(SyncView())
    val view: StateFlow<SyncView> = _view.asStateFlow()
    /** A new recovery code, kept until the person says they've saved it. It's nowhere else and can't be asked for again. */
    val code = MutableStateFlow<String?>(null)
    /** For what a page starts: it finishes even if the page moves on or closes meanwhile. */
    fun go(work: suspend () -> Unit) { scope.launch { work() } }
    /** Held by whatever is changing sync's notes, so two things never do at once. */
    private val busy = Mutex()
    @Volatile private var keys: SyncKeys? = null
    @Volatile private var pending: SyncKeys? = null
    @Volatile private var showing = 0
    /** Something was saved since the last look. */
    @Volatile private var changed = true
    private val ready = CompletableDeferred<Unit>()
    private var poll: Job? = null
    private var retry: Job? = null
    private var wait = 2_000L

    @OptIn(FlowPreview::class)
    fun begin() {
        scope.launch {
            busy.withLock {
                val email = book.fact("email"); val token = book.fact("token"); val seal = book.fact("seal"); val name = book.fact("name")
                if (email != null) {
                    if (token != null && seal != null && name != null) { server.token = token; keys = SyncKeys(SyncCrypto.unb64(seal), SyncCrypto.unb64(name)); set(SyncState.SYNCING, email) } else set(SyncState.SIGNED_OUT, email)
                    _view.value = _view.value.copy(last = book.fact("last")?.toLong() ?: 0)
                }
            }
            ready.complete(Unit)
            run()
            // Anything saved anywhere in the app goes up a moment later.
            merge(db.invalidationTracker.createFlow(*WATCHED, emitInitialState = false).map { }, settings.settings.map { }).onEach { changed = true }.debounce(700).collect { run() }
        }
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) { if (showing++ == 0) watch() }
            override fun onActivityStopped(activity: Activity) { if (--showing == 0) poll?.cancel() }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** While Leftover is on the screen it asks for news every few seconds. */
    private fun watch() { poll?.cancel(); poll = scope.launch { while (true) { if (keys != null) run(); delay(LOOK_EVERY) } } }

    private suspend fun set(state: SyncState, email: String = _view.value.email, message: String? = null) { _view.value = _view.value.copy(state = state, email = email, waiting = if (state == SyncState.OFF) 0 else book.waiting(), message = message) }
    private suspend fun <T> online(work: () -> T): T = withContext(Dispatchers.IO) { work() }
    private suspend fun <T> think(work: () -> T): T = withContext(Dispatchers.Default) { work() }

    /** Turns what went wrong into something to show. */
    private suspend fun <T> asking(wrong: String = "That email and password don't match.", work: suspend () -> T): T = try { work() } catch (e: HttpError) {
        throw SyncException(when (e.status) { 429 -> "Too many tries. Wait 15 minutes, then try again."; 409 -> "There's already an account with this email. Sign in instead."; 401, 403 -> wrong; else -> "The sync service didn't answer properly. Try again." })
    } catch (_: IOException) { throw SyncException("No internet right now. Try again when you're online.") }

    // ---- getting in ----

    /** Makes an account. Returns the recovery code, shown once: it's the only way back in if the password is forgotten everywhere. */
    suspend fun create(email: String, password: String): String = asking {
        val a = think { SyncCrypto.newAccount(email, password) }
        val got = online { server.call("/api/signup", "POST", hello(email, a.body)) }
        code.value = a.code; arrive(SyncCrypto.tidyEmail(email), a.keys, got.getString("token")); a.code
    }

    suspend fun signIn(email: String, password: String) = asking {
        val l = think { SyncCrypto.lockOf(email, password) }
        val got = online { server.call("/api/signin", "POST", hello(email, JSONObject().put("auth", l.auth))) }
        val k = think { val raw = SyncCrypto.unlock(Vault.of(got.getJSONObject("vault")), l); SyncCrypto.keysOf(raw).also { raw.fill(0) } }
        arrive(SyncCrypto.tidyEmail(email), k, got.getString("token"))
    }

    /** With the recovery code: sets a new password and gives a new code, since this one is used up. */
    suspend fun recover(email: String, code: String, password: String): String = asking("That email and recovery code don't match.") {
        val old = think { SyncCrypto.lockOf(email, code, recovery = true) }
        val vault = Vault.of(online { server.call("/api/recover", "POST", hello(email, JSONObject().put("rauth", old.auth))) }.getJSONObject("vault"))
        val next = SyncCrypto.newCode(); lateinit var k: SyncKeys
        val body = think {
            val raw = SyncCrypto.unlock(vault, old); val p = SyncCrypto.lockOf(email, password); val r = SyncCrypto.lockOf(email, next, recovery = true); k = SyncCrypto.keysOf(raw)
            JSONObject().put("code", old.auth).put("auth", p.auth).put("vault", SyncCrypto.lock(raw, p).json()).put("rauth", r.auth).put("rvault", SyncCrypto.lock(raw, r).json()).also { raw.fill(0) }
        }
        val got = online { server.call("/api/reset", "POST", hello(email, body)) }
        this.code.value = next; arrive(SyncCrypto.tidyEmail(email), k, got.getString("token")); next
    }

    private fun hello(email: String, body: JSONObject) = body.put("email", SyncCrypto.tidyEmail(email)).put("app", true).put("label", phoneName())
    private fun phoneName() = Build.MODEL.orEmpty().let { m -> if (m.startsWith(Build.MANUFACTURER.orEmpty(), ignoreCase = true)) m else "${Build.MANUFACTURER.orEmpty()} $m" }.trim().replaceFirstChar { it.uppercase() }.take(40).ifBlank { "Android phone" }

    /** Signed in. If this phone and the synced copy both have records of their own, asks before mixing them. */
    private suspend fun arrive(email: String, k: SyncKeys, token: String) {
        server.token = token
        val there = online { server.pull(0) }
        busy.withLock {
            val was = book.fact("email") ?: book.fact("was")
            if (was == email && book.fact("epoch") == there.epoch) { remember(email, k, token); set(SyncState.SYNCING, email) }
            else if (was != email && there.rows.isNotEmpty() && book.hasRecords()) { pending = k; set(SyncState.CHOOSE, email); return }
            else join(email, k, token, there)
        }
        run()
    }

    /** [keep]: put this phone's records in with the synced ones. Otherwise this phone takes the synced copy as it is. */
    suspend fun choose(keep: Boolean) = asking {
        val k = pending ?: return@asking
        val there = online { server.pull(0) }
        busy.withLock { if (!keep) book.empty(); join(_view.value.email, k, server.token!!, there); pending = null }
        run()
    }

    /** Changed their mind at the question above: nothing here has changed, so just leave. */
    suspend fun dontChoose() { runCatching { online { server.call("/api/signout", "POST", JSONObject()) } }; pending = null; server.token = null; set(if (book.fact("email") == null) SyncState.OFF else SyncState.SIGNED_OUT, book.fact("email").orEmpty()) }

    private suspend fun join(email: String, k: SyncKeys, token: String, there: Page) { book.rejoin(there.epoch, yielding = there.rows.isNotEmpty()); remember(email, k, token); set(SyncState.SYNCING, email) }
    private suspend fun remember(email: String, k: SyncKeys, token: String) {
        book.setFacts("email" to email, "was" to null, "token" to token, "seal" to SyncCrypto.b64(k.seal), "name" to SyncCrypto.b64(k.name)); keys = k
        SyncWorker.keep(app, true)
    }

    // ---- staying the same ----

    /** Brings this phone and the synced copy to the same place. Safe to stop anywhere: whatever wasn't agreed is still marked to send. */
    suspend fun run(): Boolean {
        ready.await()
        if (keys == null) return true
        return busy.withLock {
            val k = keys ?: return@withLock true
            try {
                if (changed) { changed = false; book.scan() }
                if (book.waiting() > 0) set(SyncState.SYNCING)
                exchange(k)
                if (!settings.settings.first().onboarded && book.hasRecords()) settings.setOnboarded()
                val now = System.currentTimeMillis(); book.setFacts("last" to now.toString()); _view.value = _view.value.copy(last = now); wait = 2_000; retry?.cancel(); set(SyncState.SYNCED); true
            } catch (e: CancellationException) { throw e
            } catch (_: StartedAgain) { signedOut(); book.setFacts("epoch" to null); true
            } catch (e: HttpError) {
                when (e.status) {
                    401 -> { signedOut(); true }
                    507 -> { set(SyncState.PROBLEM, message = "Your synced copy is full. New entries stay on this phone."); true }
                    else -> { set(SyncState.PROBLEM, message = "The sync service didn't answer properly. Leftover will try again."); again(); false }
                }
            } catch (_: IOException) { set(SyncState.OFFLINE); again(); false
            } catch (_: GeneralSecurityException) { set(SyncState.PROBLEM, message = "Some synced entries couldn't be opened. Update Leftover on all your devices."); false }
        }
    }
    private fun again() { retry?.cancel(); retry = scope.launch { delay(wait); wait = (wait * 2).coerceAtMost(300_000); scope.launch { run() } }; if (showing == 0) SyncWorker.whenOnline(app) }
    private suspend fun signedOut() { keys = null; server.token = null; book.setFacts("token" to null, "seal" to null, "name" to null); SyncWorker.keep(app, false); set(SyncState.SIGNED_OUT) }

    private suspend fun exchange(k: SyncKeys) {
        while (true) {
            val seq = book.seq(); val page = online { server.pull(seq) }; val epoch = book.fact("epoch")
            if (epoch == null) book.setFacts("epoch" to page.epoch) else if (epoch != page.epoch) throw StartedAgain()
            if (page.rows.isNotEmpty() || page.seq != seq) book.take(open(k, page.rows), page.seq)
            if (!page.more) break
        }
        book.apply()
        while (true) {
            val batch = LinkedHashMap<String, SyncRowEntity>(); val out = ArrayList<Outgoing>(); var size = 0
            for (r in book.toSend()) {
                val name = SyncCrypto.nameOf(k, r.kind, r.sharedId)
                val blob = SyncCrypto.seal(k, name, JSONObject().put("t", r.kind).put("id", r.sharedId).put("d", r.shared?.let(::JSONObject) ?: JSONObject.NULL).put("at", r.at).toString())
                if (blob.length > MOST) continue // Longer than any real entry. It stays here.
                if (out.size == 200 || (size + blob.length > 1_000_000 && out.isNotEmpty())) break
                size += blob.length; batch[name] = r; out += Outgoing(name, r.rev, blob)
            }
            if (out.isEmpty()) return
            val reply = online { server.push(out) }
            if (reply.epoch != book.fact("epoch")) throw StartedAgain()
            if (reply.done.isEmpty() && reply.clash.isEmpty()) throw IOException("The server took nothing.")
            book.agreed(reply.done.mapNotNull { (name, rev) -> batch[name]?.let { name to (it to rev) } }.toMap())
            if (reply.clash.isNotEmpty()) { book.take(open(k, reply.clash), null); book.apply() }
        }
    }
    private suspend fun open(k: SyncKeys, rows: List<Remote>) = think { rows.map { r -> val o = JSONObject(SyncCrypto.open(k, r.name, r.blob)); SyncBook.Arrival(o.getString("t"), o.getString("id"), o.optJSONObject("d"), o.getLong("at"), r.rev) } }

    // ---- looking after the account ----

    suspend fun devices(): List<SyncDevice> = asking { online { server.devices() } }
    suspend fun removeDevice(id: String) { asking { online { server.call("/api/devices/remove", "POST", JSONObject().put("id", id)) } } }

    /** Asks for the password again, then opens the data key just long enough to lock it another way. */
    private suspend fun relock(password: String, make: (ByteArray) -> JSONObject) = asking("That's not your password.") {
        val l = think { SyncCrypto.lockOf(_view.value.email, password) }
        val vault = Vault.of(online { server.call("/api/unlock", "POST", JSONObject().put("was", l.auth)) }.getJSONObject("vault"))
        val body = think { val raw = SyncCrypto.unlock(vault, l); try { make(raw) } finally { raw.fill(0) } }
        online { server.call("/api/password", "PUT", body.put("was", l.auth)) }
    }
    suspend fun newPassword(old: String, next: String) { relock(old) { raw -> val p = SyncCrypto.lockOf(_view.value.email, next); JSONObject().put("auth", p.auth).put("vault", SyncCrypto.lock(raw, p).json()) } }
    suspend fun newRecoveryCode(password: String): String { val code = SyncCrypto.newCode(); relock(password) { raw -> val r = SyncCrypto.lockOf(_view.value.email, code, recovery = true); JSONObject().put("rauth", r.auth).put("rvault", SyncCrypto.lock(raw, r).json()) }; this.code.value = code; return code }

    /** For a forgotten password, on a phone that's still in: this phone's records become the synced copy, under the new password. */
    suspend fun startAgain(password: String): String = asking {
        val email = _view.value.email; val a = think { SyncCrypto.newAccount(email, password) }
        busy.withLock {
            online { server.call("/api/start-again", "POST", a.body) }; code.value = a.code
            join(email, a.keys, server.token!!, online { server.pull(0) })
        }
        run(); a.code
    }

    /** Everything stays on this phone; it just stops syncing. */
    suspend fun signOut() { runCatching { online { server.call("/api/signout", "POST", JSONObject()) } }; leave(gone = false) }
    suspend fun deleteSynced() = asking("Sign in again first.") { online { server.call("/api/account", "DELETE") }; leave(gone = true) }
    private suspend fun leave(gone: Boolean) = busy.withLock {
        retry?.cancel(); keys = null; server.token = null
        book.setFacts("was" to (if (gone) null else _view.value.email), "email" to null, "token" to null, "seal" to null, "name" to null, "last" to null)
        if (gone) book.setFacts("epoch" to null, "seq" to null)
        SyncWorker.keep(app, false); _view.value = SyncView(); code.value = null
    }

    /** Stops syncing, then runs [work] with nothing of sync's in the way. For "Delete all data", which must never reach the synced copy. */
    suspend fun apart(work: suspend () -> Unit) { if (pending != null) dontChoose(); if (_view.value.state != SyncState.OFF) signOut(); busy.withLock { work() } }

    companion object {
        const val LOOK_EVERY = 10_000L
        private const val MOST = 64_000
        private val WATCHED = arrayOf("accounts", "categories", "transactions", "goals", "bills", "wishlist", "people", "friend_groups", "group_members", "shared_expenses", "split_shares", "settlements", "emis", "capture_rules", "tags", "transaction_tags", "templates", "card_perks", "challenges", "recurring_splits", "imports", "entry_changes")
    }
}
