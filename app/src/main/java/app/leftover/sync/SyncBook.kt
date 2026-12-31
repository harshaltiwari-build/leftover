package app.leftover.sync

import androidx.room.withTransaction
import app.leftover.data.BackupCodec
import app.leftover.data.BackupData
import app.leftover.data.LeftoverRepository
import app.leftover.data.SettingsRepository
import app.leftover.data.db.DefaultCategories
import app.leftover.data.db.EntryChangeEntity
import app.leftover.data.db.LeftoverDatabase
import app.leftover.data.db.SyncFactEntity
import app.leftover.data.db.SyncRowEntity
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

/**
 * This phone's records in the shape every device shares, and what sync remembers about them.
 *
 * The rest of the app knows nothing about sync. It saves as it always has, and [scan] notices what changed by comparing each
 * record with how it last looked. That way no page can forget to tell sync about something. Records here have numbers for
 * ids, which mean nothing on another device, so each gets a shared id and every link between records is translated.
 */
class SyncBook(private val db: LeftoverDatabase, private val repository: LeftoverRepository, private val settings: SettingsRepository, private val clock: () -> Long = System::currentTimeMillis) {
    private val dao = db.sync()

    // ---- facts ----
    suspend fun fact(name: String) = dao.fact(name)
    suspend fun setFacts(vararg facts: Pair<String, String?>) = db.withTransaction { facts.forEach { (k, v) -> if (v == null) dao.dropFact(k) else dao.saveFacts(listOf(SyncFactEntity(k, v))) } }
    suspend fun seq() = fact("seq")?.toLong() ?: 0L
    suspend fun waiting() = dao.waiting()
    suspend fun hasRecords() = db.accounts().all().isNotEmpty() || db.transactions().all().isNotEmpty()

    // ---- noticing changes made here ----

    /** Notes everything that changed on this phone since last time. */
    suspend fun scan() = db.withTransaction { note(look()) }

    /** Every record here, by key, in the shared shape. */
    private suspend fun look(): Look {
        val rows = dao.rows().associateBy { it.key }
        val root = BackupCodec.toJson(repository.everything(), 0)
        val ids = Ids(rows.values)
        // Ids first, so a record can point at one that comes later.
        for (kind in KINDS) if (kind !in PAIRS && kind != "perks") each(root, kind) { r -> val n = r.getLong("id"); if (ids.shared(kind, n) == null) ids.give(kind, n, fresh(kind, r, ids)) }
        val now = LinkedHashMap<String, Here>()
        for (kind in KINDS) each(root, kind) { r ->
            val out = share(kind, r, ids)
            var id = when { kind == "perks" -> out.optString("accountId"); kind in PAIRS -> PAIRS.getValue(kind).let { (a, b) -> "${out.optString(a)}:${out.optString(b)}" }; else -> ids.shared(kind, r.getLong("id"))!! }
            while ("$kind/$id" in now) id += "~" // The same pair twice, in very old data.
            now["$kind/$id"] = Here(kind, id, if (kind in PAIRS || kind == "perks") null else r.getLong("id"), out.put("id", id))
        }
        now["settings/settings"] = Here("settings", "settings", null, settings.shared().put("id", "settings"))
        return Look(rows, now)
    }

    private suspend fun note(look: Look) {
        val out = ArrayList<SyncRowEntity>()
        for ((key, h) in look.now) {
            val was = look.rows[key]; val text = canon(h.record)
            if (was?.mine == text) { if (was.localId != h.localId) out += was.copy(localId = h.localId); continue }
            val at = maxOf(clock(), (was?.at ?: 0) + 1)
            // Only the fields that changed here are written over what every device knows, so anything a newer Leftover added stays.
            val before = was?.mine?.let(::JSONObject) ?: JSONObject()
            val shared = was?.shared?.let(::JSONObject) ?: JSONObject()
            // Right after an update this phone can hold a field another device already set, and still have only its starting
            // value here. That isn't a change made here: what the other device said is taken in instead.
            val learned = was?.shared != null && was.mine != null && learns(h, before, shared)
            if (learned) for (f in LEARNED.getValue(h.kind).keys) h.record.opt(f).let { if (it == null) before.remove(f) else before.put(f, it) }
            if (learned && canon(before) == text) { out += was!!.copy(localId = h.localId, mine = text, arrived = true); continue }
            for (f in (before.keys().asSequence() + h.record.keys().asSequence()).toSet()) {
                val new = h.record.opt(f)
                if (was?.shared == null || canonOf(before.opt(f)) != canonOf(new)) { if (new == null) shared.remove(f) else shared.put(f, new) }
            }
            out += SyncRowEntity(key, h.kind, h.id, h.localId, canon(shared), text, at, was?.rev ?: 0, dirty = true, arrived = learned || was?.arrived == true && was.shared != null)
        }
        for (was in look.rows.values) if (was.mine != null && was.key !in look.now) out += was.copy(shared = null, mine = null, at = maxOf(clock(), was.at + 1), dirty = true, arrived = false)
        if (out.isNotEmpty()) dao.save(out)
    }

    /** Whether another device filled in a field that this phone has only just come to know, and nobody has touched here. */
    private fun learns(h: Here, before: JSONObject, shared: JSONObject): Boolean {
        val fields = LEARNED[h.kind] ?: return false
        return fields.keys.none(before::has) && fields.keys.any(shared::has) && fields.all { (f, start) -> canonOf(h.record.opt(f)) == start }
    }

    /** Starter categories and the goals account get the same id on every device, so joining doesn't double them. */
    private fun fresh(kind: String, r: JSONObject, ids: Ids): String {
        val known = when {
            kind == "categories" && STARTERS.any { it == r.getString("kind") to r.getString("name") } -> starterId(r.getString("kind"), r.getString("name"))
            kind == "accounts" && r.getString("type") == "SAVINGS" && r.getString("name") == "Goal savings" -> GOAL_SAVINGS
            else -> null
        }
        return known?.takeIf { !ids.used(kind, it) } ?: UUID.randomUUID().toString()
    }

    /** One record with this phone's numbers swapped for shared ids. */
    private fun share(kind: String, r: JSONObject, ids: Ids): JSONObject {
        val out = JSONObject(r.toString()).apply { remove("id") }
        for ((f, to) in LINKS[kind].orEmpty()) {
            if (to.many) out.put(f, JSONArray(r.optString(f).split(',').mapNotNull { s -> s.trim().toLongOrNull()?.let { ids.shared(to.kind, it) } }))
            else if (r.has(f)) { val id = ids.shared(to.kind, r.getLong(f)); if (id == null) out.remove(f) else out.put(f, id) }
        }
        return out
    }

    // ---- taking in changes from other devices ----

    /** Notes [list] as arrived. The later of two edits wins; on a tie the server's does, so every device ends up the same. */
    suspend fun take(list: List<Arrival>, seq: Long?) = db.withTransaction {
        val out = ArrayList<SyncRowEntity>()
        for (a in list) {
            if (a.kind != "settings" && a.kind !in KINDS) continue // From a newer Leftover: left on the server, untouched.
            val key = "${a.kind}/${a.id}"; val was = dao.row(key)
            if (was != null && was.rev >= a.rev) continue
            out += if (was != null && was.dirty && was.at > a.at) was.copy(rev = a.rev)
            else SyncRowEntity(key, a.kind, a.id, was?.localId, a.record?.let(::canon), was?.mine, a.at, a.rev, dirty = false, arrived = a.record != null || was?.mine != null)
        }
        dao.save(out)
        if (seq != null) dao.saveFacts(listOf(SyncFactEntity("seq", seq.toString())))
    }

    /** Puts what arrived into the app's own tables, all at once. Anything changed here a moment ago is noted first and kept. */
    suspend fun apply() {
        if (dao.arrivedCount() == 0) return
        db.withTransaction {
            note(look())
            val rows = dao.rows().associateByTo(HashMap()) { it.key }
            val waiting = rows.values.filter { it.arrived && it.kind != "settings" }.groupBy { it.kind }
            if (waiting.isEmpty()) return@withTransaction
            val ids = Ids(rows.values.filter { it.mine != null || it.kind in PAIRS }); val everyId = Ids(rows.values); val touched = HashSet<String>()
            for (kind in KINDS.reversed()) waiting[kind].orEmpty().filter { it.shared == null }.forEach { drop(it, everyId); touched += it.key }
            for (kind in KINDS) {
                val live = waiting[kind].orEmpty().filter { it.shared != null }; if (live.isEmpty()) continue
                val table = TABLES[kind]
                var next = if (table == null) 0 else nextId(table, rows.values.filter { it.kind == kind })
                for (r in live) if (table != null && ids.local(kind, r.sharedId) == null) ids.give(kind, r.localId ?: next++, r.sharedId)
                for (r in live) if (put(r, ids)) { touched += r.key; if (table != null) rows[r.key] = r.copy(localId = ids.local(kind, r.sharedId)).also { dao.save(listOf(it)) } } else ids.forget(kind, r.sharedId)
            }
            // How each one looks now that it's in the tables, so it isn't mistaken for a change made here.
            val after = look()
            dao.save(touched.map { key -> after.rows.getValue(key).copy(mine = after.now[key]?.let { canon(it.record) }, arrived = false) })
        }
        dao.row("settings/settings")?.takeIf { it.arrived }?.let { r ->
            r.shared?.let { settings.takeShared(JSONObject(it)) }
            dao.save(listOf(r.copy(mine = canon(settings.shared().put("id", "settings")), arrived = false)))
        }
    }

    private fun nextId(table: String, rows: List<SyncRowEntity>): Long {
        fun ask(sql: String) = db.openHelper.writableDatabase.query(sql).use { if (it.moveToFirst()) it.getLong(0) else 0L }
        return maxOf(ask("SELECT IFNULL(MAX(id), 0) FROM $table"), ask("SELECT IFNULL(MAX(seq), 0) FROM sqlite_sequence WHERE name = '$table'"), rows.maxOfOrNull { it.localId ?: 0 } ?: 0) + 1
    }

    private suspend fun drop(r: SyncRowEntity, ids: Ids) {
        val pair = PAIRS[r.kind]
        if (pair != null || r.kind == "perks") {
            val links = LINKS.getValue(r.kind); val parts = r.sharedId.trimEnd('~').split(':')
            val a = ids.local(links.getValue(pair?.first ?: "accountId").kind, parts[0]) ?: return
            if (r.kind == "perks") { db.openHelper.writableDatabase.execSQL("DELETE FROM card_perks WHERE accountId = ?", arrayOf(a)); return }
            val b = ids.local(links.getValue(pair!!.second).kind, parts.getOrElse(1) { "" }) ?: return
            when (r.kind) { "members" -> dao.dropMember(a, b); "txTags" -> dao.dropTxTag(a, b); "shares" -> dao.dropShare(a, b) }
        } else r.localId?.let { db.openHelper.writableDatabase.execSQL("DELETE FROM ${TABLES.getValue(r.kind)} WHERE id = ?", arrayOf(it)) }
    }

    /** Writes one arrived record. False when what it belongs to isn't here (yet): it waits, and is tried again next time. */
    private suspend fun put(r: SyncRowEntity, ids: Ids): Boolean {
        val shared = JSONObject(r.shared!!); val o = JSONObject(r.shared)
        for ((f, to) in LINKS[r.kind].orEmpty()) {
            if (to.many) { val a = shared.optJSONArray(f) ?: JSONArray(); o.put(f, (0 until a.length()).mapNotNull { ids.local(to.kind, a.optString(it)) }.sorted().joinToString(",")) }
            else { val id = if (shared.has(f)) ids.local(to.kind, shared.getString(f)) else null; if (id != null) o.put(f, id) else if (to.needed) return false else o.remove(f) }
        }
        o.put("id", ids.local(r.kind, r.sharedId) ?: 0L)
        val x: BackupData
        try {
            if (r.kind == "changes") { dao.putChange(EntryChangeEntity(o.getLong("id"), o.getLong("transactionId"), o.getLong("at"), o.getString("what"), o.optString("was"), o.optString("now"))); return true }
            x = BackupCodec.read(JSONObject().put(r.kind, JSONArray().put(o)))
        } catch (_: JSONException) { return false }
        x.categories.forEach { dao.putCategory(it) }; x.accounts.forEach { dao.putAccount(it) }; x.goals.forEach { dao.putGoal(it) }; x.people.forEach { dao.putPerson(it) }; x.groups.forEach { dao.putGroup(it) }
        x.imports.forEach { dao.putImport(it) }; x.tags.forEach { dao.putTag(it) }
        // The receipt photo is only on this phone, so it isn't in what arrived.
        x.transactions.forEach { dao.putTransaction(it.copy(receiptFile = db.transactions().get(it.id)?.receiptFile)) }
        x.bills.forEach { dao.putBill(it) }; x.emis.forEach { dao.putEmi(it) }; x.members.forEach { dao.putMember(it) }; x.expenses.forEach { dao.putExpense(it) }
        x.shares.forEach { dao.putShare(it.copy(id = dao.shareId(it.expenseId, it.personId) ?: 0)) }
        x.settlements.forEach { dao.putSettlement(it) }; x.wishes.forEach { dao.putWish(it) }; x.rules.forEach { dao.putRule(it) }; x.txTags.forEach { dao.putTxTag(it) }
        x.templates.forEach { dao.putTemplate(it) }; x.perks.forEach { dao.putPerk(it) }; x.challenges.forEach { dao.putChallenge(it) }; x.recurring.forEach { dao.putRecurring(it) }
        return true
    }

    // ---- sending ----
    suspend fun toSend(): List<SyncRowEntity> = dao.dirty()
    /** The server has these now. One that changed again on the way stays marked, but remembers what the server has. */
    suspend fun agreed(sent: Map<String, Pair<SyncRowEntity, Long>>) = db.withTransaction {
        dao.save(sent.values.mapNotNull { (was, rev) -> dao.row(was.key)?.let { now -> now.copy(rev = rev, dirty = now.at != was.at || now.shared != was.shared) } })
    }

    // ---- joining and leaving ----

    /** Before joining a synced copy: everything here counts as new to it. With [yielding], settings and starter categories
     *  give way to the synced ones, so a fresh set-up here never overwrites limits and names chosen on another device. */
    suspend fun rejoin(epoch: String, yielding: Boolean) = db.withTransaction {
        note(look())
        dao.save(dao.rows().filter { it.shared != null }.map { it.copy(rev = 0, dirty = true, at = if (yielding && (it.kind == "settings" || it.sharedId.startsWith("start-"))) 1 else it.at) })
        dao.saveFacts(listOf(SyncFactEntity("seq", "0"), SyncFactEntity("epoch", epoch)))
    }

    /** Takes this phone's own records out, to make room for the synced copy. */
    suspend fun empty() = db.withTransaction {
        (TABLES.values + listOf("card_perks", "group_members", "transaction_tags", "split_shares")).forEach { db.openHelper.writableDatabase.execSQL("DELETE FROM $it") }
        dao.clearRows()
    }

    private class Here(val kind: String, val id: String, val localId: Long?, val record: JSONObject)
    private class Look(val rows: Map<String, SyncRowEntity>, val now: Map<String, Here>)
    class Arrival(val kind: String, val id: String, val record: JSONObject?, val at: Long, val rev: Long)

    /** Which number is which shared id. "me" is you, 0 in this app. */
    private class Ids(rows: Collection<SyncRowEntity>) {
        private val out = HashMap<String, String>(); private val back = HashMap<String, Long>()
        init { rows.forEach { r -> r.localId?.let { give(r.kind, it, r.sharedId) } }; give("people", 0, "me") }
        fun give(kind: String, local: Long, shared: String) { out["$kind/$local"] = shared; back["$kind/$shared"] = local }
        fun forget(kind: String, shared: String) { back.remove("$kind/$shared")?.let { out.remove("$kind/$it") } }
        fun shared(kind: String, local: Long) = out["$kind/$local"]
        fun local(kind: String, shared: String) = back["$kind/$shared"]
        fun used(kind: String, shared: String) = "$kind/$shared" in back
    }

    private inline fun each(root: JSONObject, kind: String, work: (JSONObject) -> Unit) { val a = root.optJSONArray(kind) ?: return; for (i in 0 until a.length()) work(a.getJSONObject(i)) }

    companion object {
        const val GOAL_SAVINGS = "start-goal-savings"
        private class Link(val kind: String, val needed: Boolean = false, val many: Boolean = false)

        /** Every kind of record that syncs, with what a record points at always before it. The names are the backup file's. */
        val KINDS = listOf("categories", "accounts", "goals", "people", "groups", "imports", "tags", "transactions", "bills", "emis", "members", "expenses", "shares", "settlements", "wishes", "rules", "txTags", "templates", "perks", "challenges", "recurring", "changes")
        private val TABLES = mapOf(
            "categories" to "categories", "accounts" to "accounts", "goals" to "goals", "people" to "people", "groups" to "friend_groups", "imports" to "imports", "tags" to "tags", "transactions" to "transactions",
            "bills" to "bills", "emis" to "emis", "expenses" to "shared_expenses", "settlements" to "settlements", "wishes" to "wishlist", "rules" to "capture_rules", "templates" to "templates",
            "challenges" to "challenges", "recurring" to "recurring_splits", "changes" to "entry_changes",
        )
        /** Joined by two records, so the same pair is the same record on every device. */
        private val PAIRS = mapOf("members" to ("groupId" to "personId"), "txTags" to ("transactionId" to "tagId"), "shares" to ("expenseId" to "personId"))
        private val CATEGORY = "categoryId" to Link("categories"); private val ACCOUNT = "accountId" to Link("accounts"); private val IMPORT = "importId" to Link("imports"); private val GROUP = "groupId" to Link("groups"); private val ENTRY = "transactionId" to Link("transactions")
        private val LINKS: Map<String, Map<String, Link>> = mapOf(
            "transactions" to mapOf("accountId" to Link("accounts", needed = true), "toAccountId" to Link("accounts"), CATEGORY, "goalId" to Link("goals"), "partOf" to Link("transactions"), IMPORT),
            "bills" to mapOf(CATEGORY, ACCOUNT), "emis" to mapOf(ACCOUNT), "members" to mapOf("groupId" to Link("groups", true), "personId" to Link("people", true)),
            "expenses" to mapOf("paidBy" to Link("people", true), GROUP, CATEGORY, ENTRY, IMPORT), "shares" to mapOf("expenseId" to Link("expenses", true), "personId" to Link("people", true)),
            "settlements" to mapOf("personId" to Link("people", true), GROUP, ENTRY, "covers" to Link("expenses", many = true), IMPORT),
            "wishes" to mapOf(CATEGORY), "rules" to mapOf("categoryId" to Link("categories", true)), "txTags" to mapOf("transactionId" to Link("transactions", true), "tagId" to Link("tags", true)),
            "templates" to mapOf(CATEGORY, ACCOUNT), "perks" to mapOf("accountId" to Link("accounts", true)), "challenges" to mapOf(CATEGORY),
            "recurring" to mapOf("paidBy" to Link("people", true), "participants" to Link("people", many = true), GROUP, CATEGORY, ACCOUNT),
            "changes" to mapOf("transactionId" to Link("transactions", true)), "imports" to mapOf(GROUP, "people" to Link("people", many = true), "categories" to Link("categories", many = true)),
        )
        /** Fields added after sync first came out, with what a phone holds in each until it's told otherwise. */
        private val LEARNED = mapOf("bills" to mapOf("everyMonths" to "1", "firstDueEpochDay" to null))
        private val STARTERS = DefaultCategories.all.map { it.kind.name to it.name }
        fun starterId(kind: String, name: String) = "start-${kind.lowercase(Locale.ROOT)}-" + Normalizer.normalize(name.lowercase(Locale.ROOT), Normalizer.Form.NFKD).replace(Regex("[^a-z0-9]+"), "-").trim('-')

        /** The record as text with its fields in order, so the same record is always the same text. */
        fun canon(o: JSONObject): String = canonOf(o)!!
        private fun canonOf(v: Any?): String? = when (v) {
            null, JSONObject.NULL -> null
            is JSONObject -> v.keys().asSequence().sorted().mapNotNull { k -> canonOf(v.opt(k))?.let { "${JSONObject.quote(k)}:$it" } }.joinToString(",", "{", "}")
            is JSONArray -> (0 until v.length()).joinToString(",", "[", "]") { canonOf(v.opt(it)) ?: "null" }
            is String -> JSONObject.quote(v)
            else -> v.toString()
        }
    }
}
