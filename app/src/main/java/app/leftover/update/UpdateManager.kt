package app.leftover.update

import java.io.File
import kotlinx.coroutines.CancellationException
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where the update flow stands, for the Updates page. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: ReleaseInfo) : UpdateState
    data class Downloading(val info: ReleaseInfo, val done: Long, val total: Long) : UpdateState
    data class Ready(val info: ReleaseInfo, val file: File) : UpdateState
    /** [info] is kept when the download can simply be tried again. */
    data class Failed(val message: String, val info: ReleaseInfo? = null) : UpdateState { val canRetryDownload: Boolean get() = info != null }
}

/**
 * The update flow: check, offer, download, verify. It only does anything when asked (the Updates page, or the daily check),
 * it ignores a tap while it's already busy, and a downloaded file is deleted unless it passes [verify]. A file that passed
 * is kept until it's installed, so an app Android closed in between doesn't download it twice.
 */
class UpdateManager(
    private val source: () -> UpdateSource,
    private val installedVersion: String,
    private val dir: File,
    private val verify: (File, ReleaseInfo) -> String?,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    /** Told after every check that got an answer: the newer version waiting, or null. Home keeps saying so after a restart. */
    private val onAnswer: suspend (String?) -> Unit = {},
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private val lock = Any()
    private var job: Job? = null

    /** Moves to [to] only from one of the [from] states; false (and nothing changes) otherwise. Makes double taps harmless. */
    private fun move(from: (UpdateState) -> Boolean, to: UpdateState): Boolean = synchronized(lock) {
        if (!from(_state.value)) false else { _state.value = to; true }
    }

    /** The "Check for updates" button. */
    fun check() {
        if (!move({ it is UpdateState.Idle || it is UpdateState.UpToDate || it is UpdateState.Failed || it is UpdateState.Available }, UpdateState.Checking)) return
        scope.launch { runCheck(silent = false) }
    }

    /** The once-a-day check, if switched on. Quiet: nothing is shown unless there's an update. */
    suspend fun autoCheckIfDue(enabled: Boolean, lastCheckAt: Long, recordCheck: suspend (Long) -> Unit) {
        if (!enabled) return
        val t = now()
        // A clock set back in time shouldn't mean checking all the time.
        if (lastCheckAt > t || t - lastCheckAt < DAY_MS) return
        if (!move({ it is UpdateState.Idle || it is UpdateState.UpToDate || (it is UpdateState.Failed && it.info == null) }, UpdateState.Checking)) return
        // In the app's own scope: closing the screen halfway must not leave it "checking" for good.
        scope.launch { runCheck(silent = true) }
        recordCheck(t)
    }

    private suspend fun runCheck(silent: Boolean) {
        try {
            val release = source().latest()
            val newer = release?.takeIf { AppUpdate.isNewer(installedVersion, it.version) }
            onAnswer(newer?.version)
            _state.value = when {
                newer != null -> kept(newer)?.let { UpdateState.Ready(newer, it) } ?: UpdateState.Available(newer)
                silent -> UpdateState.Idle
                else -> UpdateState.UpToDate
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            _state.value = if (silent) UpdateState.Idle else UpdateState.Failed((e as? UpdateException)?.message ?: "Couldn't check for updates.")
        }
    }

    /** "Download and install": fetches the offered release, verifies it, and makes it ready to install. */
    fun download() {
        val offered = synchronized(lock) {
            val s = _state.value
            val info = (s as? UpdateState.Available)?.info ?: (s as? UpdateState.Failed)?.info ?: return
            _state.value = UpdateState.Downloading(info, 0, info.sizeBytes)
            info
        }
        val before = job
        job = scope.launch {
            try {
                // A cancelled download may still be tidying up after itself.
                before?.join()
                // Only ever one downloaded file around: clear anything from before.
                dir.listFiles()?.forEach { it.delete() }
                val file = source().download(offered, dir) { done, total -> move({ it is UpdateState.Downloading }, UpdateState.Downloading(offered, done, total)) }
                ensureActive()
                val problem = verify(file, offered)
                ensureActive()
                if (problem != null) {
                    file.delete()
                    _state.value = UpdateState.Failed(problem)
                } else _state.value = UpdateState.Ready(offered, file)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                // A connection that only gives up after "Cancel" has nothing left to say.
                ensureActive()
                _state.value = UpdateState.Failed((e as? UpdateException)?.message ?: "The download failed.", offered)
            }
        }
    }

    /** "Cancel" while downloading. The source deletes what it had; the offer stays. */
    fun cancel() {
        val info = (state.value as? UpdateState.Downloading)?.info ?: return
        job?.cancel()
        move({ it is UpdateState.Downloading }, UpdateState.Available(info))
    }

    /** The checked file, ready for Android's installer. If the phone cleared it away in the meantime, the release is offered again. */
    fun readyFile(): File? {
        val ready = state.value as? UpdateState.Ready ?: return null
        if (ready.file.exists()) return ready.file
        move({ it === ready }, UpdateState.Available(ready.info))
        return null
    }

    /** The file downloaded before for this very release, if it's still whole and still passes every check. */
    private fun kept(info: ReleaseInfo): File? = File(dir, info.apkName).takeIf { it.length() == info.sizeBytes && sha256(it) == info.sha256 && verify(it, info) == null }

    /** Removes downloads that are no use any more: half a file, or a version that's already installed. */
    fun sweep() { dir.listFiles()?.filterNot { f -> Regex("leftover-(.+)\\.apk").matchEntire(f.name)?.let { AppUpdate.isNewer(installedVersion, it.groupValues[1]) } == true }?.forEach { it.delete() } }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buffer = ByteArray(64 * 1024); while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) } }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object { const val DAY_MS = 24L * 3_600_000L }
}
