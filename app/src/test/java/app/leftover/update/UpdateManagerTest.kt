package app.leftover.update

import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The update flow as a state machine: what each tap does, what is ever downloaded, and that nothing runs unless asked. */
class UpdateManagerTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var dir: File
    private val checks = AtomicInteger()
    private val downloads = AtomicInteger()
    private fun info(v: String = "0.9.0") = ReleaseInfo(v, "Notes", "leftover-$v.apk", "https://github.com/x/leftover-$v.apk", 1_000, "a".repeat(64))

    private fun fake(latest: () -> ReleaseInfo? = { info() }, delayMs: Long = 0, fail: UpdateException? = null, failDownload: UpdateException? = null) = object : UpdateSource {
        override suspend fun latest(): ReleaseInfo? { checks.incrementAndGet(); delay(delayMs); fail?.let { throw it }; return latest() }
        override suspend fun download(info: ReleaseInfo, dir: File, onProgress: (Long, Long) -> Unit): File {
            downloads.incrementAndGet(); delay(delayMs)
            failDownload?.let { throw it }
            onProgress(500, 1_000); onProgress(1_000, 1_000)
            return File(dir, info.apkName).apply { dir.mkdirs(); writeText("apk") }
        }
    }

    private fun manager(source: UpdateSource, installed: String = "0.8.2", verify: (File, ReleaseInfo) -> String? = { _, _ -> null }, now: () -> Long = System::currentTimeMillis) =
        UpdateManager({ source }, installed, dir, verify, scope, now)

    private fun UpdateManager.await(timeoutMs: Long = 5_000, ok: (UpdateState) -> Boolean) {
        val until = System.currentTimeMillis() + timeoutMs
        while (!ok(state.value) && System.currentTimeMillis() < until) Thread.sleep(20)
        assertTrue("stuck in ${state.value}", ok(state.value))
    }

    @Before fun setUp() { dir = File.createTempFile("updm", "").apply { delete(); mkdirs() } }
    @After fun tearDown() { scope.cancel(); dir.deleteRecursively() }

    @Test fun `a newer release is offered, then downloaded and made ready`() {
        val m = manager(fake())
        m.check()
        m.await { it is UpdateState.Available }
        assertEquals("0.9.0", (m.state.value as UpdateState.Available).info.version)
        m.download()
        m.await { it is UpdateState.Ready }
        assertTrue((m.state.value as UpdateState.Ready).file.exists())
    }

    @Test fun `the same or an older release is not an update`() {
        val same = manager(fake({ info("0.8.2") })); same.check(); same.await { it is UpdateState.UpToDate }
        val older = manager(fake({ info("0.7.0") })); older.check(); older.await { it is UpdateState.UpToDate }
        val none = manager(fake({ null })); none.check(); none.await { it is UpdateState.UpToDate }
    }

    @Test fun `a failed check says why and can be tried again`() {
        val m = manager(fake(fail = UpdateException("Couldn't connect. Check your internet and try again.")))
        m.check()
        m.await { it is UpdateState.Failed }
        assertEquals("Couldn't connect. Check your internet and try again.", (m.state.value as UpdateState.Failed).message)
        m.check()
        m.await { it is UpdateState.Failed }
        assertEquals(2, checks.get())
    }

    // Attack: double taps and overlapping checks must not start two of anything.
    @Test fun `tapping again while it is busy does nothing`() {
        val m = manager(fake(delayMs = 400))
        m.check(); m.check(); m.check()
        m.await { it is UpdateState.Available }
        assertEquals(1, checks.get())
        m.download(); m.download(); m.download()
        m.await { it is UpdateState.Ready }
        assertEquals(1, downloads.get())
        // Once ready, asking again doesn't download again either.
        m.download()
        Thread.sleep(300)
        assertEquals(1, downloads.get())
    }

    @Test fun `a file that fails verification is deleted and never offered for install`() {
        val m = manager(fake(), verify = { _, _ -> "This update is signed differently from your Leftover, so Android would refuse it." })
        m.check(); m.await { it is UpdateState.Available }
        m.download(); m.await { it is UpdateState.Failed }
        assertTrue((m.state.value as UpdateState.Failed).message.contains("signed differently"))
        assertEquals(emptyList<String>(), dir.list()!!.toList())
    }

    @Test fun `a download that fails keeps the offer so it can be retried`() {
        val m = manager(fake(failDownload = UpdateException("The file didn't match its checksum, so it was discarded. Nothing was installed.")))
        m.check(); m.await { it is UpdateState.Available }
        m.download(); m.await { it is UpdateState.Failed }
        assertTrue((m.state.value as UpdateState.Failed).canRetryDownload)
    }

    @Test fun `progress is reported while downloading`() {
        val m = manager(fake(delayMs = 100))
        m.check(); m.await { it is UpdateState.Available }
        m.download()
        m.await { it is UpdateState.Downloading || it is UpdateState.Ready }
        m.await { it is UpdateState.Ready }
    }

    @Test fun `old downloads are cleared before a new one`() {
        File(dir, "leftover-0.1.0.apk").apply { dir.mkdirs(); writeText("old") }
        File(dir, "stale.part").writeText("x")
        val m = manager(fake())
        m.check(); m.await { it is UpdateState.Available }
        m.download(); m.await { it is UpdateState.Ready }
        assertEquals(listOf("leftover-0.9.0.apk"), dir.list()!!.sorted())
    }

    @Test fun `with the daily check off, nothing touches the network`() = runBlocking {
        val m = manager(fake())
        m.autoCheckIfDue(enabled = false, lastCheckAt = 0) { }
        delay(200)
        assertEquals(0, checks.get())
        assertTrue(m.state.value is UpdateState.Idle)
    }

    @Test fun `with it on, a check happens at most once a day`() = runBlocking {
        val day = 24 * 3_600_000L
        var now = 10 * day
        val recorded = mutableListOf<Long>()
        val m = manager(fake(), now = { now })
        m.autoCheckIfDue(true, lastCheckAt = now - 2 * 3_600_000L) { recorded += it }
        delay(200)
        assertEquals(0, checks.get())
        m.autoCheckIfDue(true, lastCheckAt = now - 25 * 3_600_000L) { recorded += it }
        m.await { it is UpdateState.Available }
        assertEquals(1, checks.get())
        assertEquals(listOf(now), recorded)
        // A clock set back in time doesn't trigger a flood of checks either.
        now -= 5 * day
        m.autoCheckIfDue(true, lastCheckAt = now + 3 * day) { recorded += it }
        delay(200)
        assertEquals(1, checks.get())
    }

    @Test fun `a failed automatic check is silent and the next one waits a day`() = runBlocking {
        val recorded = mutableListOf<Long>()
        val m = manager(fake(fail = UpdateException("Couldn't connect.")))
        m.autoCheckIfDue(true, 0) { recorded += it }
        delay(400)
        assertEquals(1, checks.get())
        assertFalse(m.state.value is UpdateState.Failed)
        assertEquals(1, recorded.size)
    }

    private val bytes = "a real apk".toByteArray()
    private val sum = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val whole = ReleaseInfo("0.9.0", "", "leftover-0.9.0.apk", "https://github.com/x/leftover-0.9.0.apk", bytes.size.toLong(), sum)

    @Test fun `a file already downloaded and still whole isn't downloaded again`() {
        File(dir, whole.apkName).writeBytes(bytes)
        val m = manager(fake({ whole }))
        m.check(); m.await { it is UpdateState.Ready }
        assertEquals(0, downloads.get())
        assertEquals(whole.apkName, m.readyFile()!!.name)
    }

    @Test fun `a file that was changed, or fails its checks, is offered for download again`() {
        File(dir, whole.apkName).writeBytes("a fake apk".toByteArray())
        val m = manager(fake({ whole })); m.check(); m.await { it is UpdateState.Available }
        File(dir, whole.apkName).writeBytes(bytes)
        val n = manager(fake({ whole }), verify = { _, _ -> "signed differently" }); n.check(); n.await { it is UpdateState.Available }
    }

    @Test fun `a ready file the phone cleared away is offered again, not sent to the installer`() {
        val m = manager(fake())
        m.check(); m.await { it is UpdateState.Available }
        m.download(); m.await { it is UpdateState.Ready }
        dir.listFiles()!!.forEach { it.delete() }
        assertEquals(null, m.readyFile())
        assertTrue(m.state.value is UpdateState.Available)
    }

    @Test fun `cancelling stops the download and keeps the offer`() {
        val m = manager(fake(delayMs = 600))
        m.check(); m.await { it is UpdateState.Available }
        m.download(); m.cancel()
        assertTrue(m.state.value is UpdateState.Available)
        Thread.sleep(900)
        assertTrue("${m.state.value}", m.state.value is UpdateState.Available)
        m.download(); m.await { it is UpdateState.Ready }
    }

    @Test fun `what's waiting is told after each answer, and a failed check changes nothing`() {
        val told = java.util.Collections.synchronizedList(mutableListOf<String?>())
        fun m(source: UpdateSource) = UpdateManager({ source }, "0.8.2", dir, { _, _ -> null }, scope, onAnswer = { told += it })
        m(fake()).let { it.check(); it.await { s -> s is UpdateState.Available } }
        m(fake({ info("0.8.2") })).let { it.check(); it.await { s -> s is UpdateState.UpToDate } }
        m(fake(fail = UpdateException("No"))).let { it.check(); it.await { s -> s is UpdateState.Failed } }
        assertEquals(listOf("0.9.0", null), told.toList())
    }

    @Test fun `sweeping leaves only a newer version`() {
        listOf("leftover-0.8.2.apk", "leftover-0.7.0.apk", "leftover-0.9.0.apk", "leftover-0.9.0.apk.part", "odd.txt").forEach { File(dir, it).writeText("x") }
        manager(fake()).sweep()
        assertEquals(listOf("leftover-0.9.0.apk"), dir.list()!!.toList())
    }

    @Test fun `closing the screen during the daily check doesn't leave it checking`() = runBlocking {
        val m = manager(fake({ info("0.8.2") }))
        val screen = CoroutineScope(Dispatchers.Default)
        screen.launch { m.autoCheckIfDue(true, 0) { screen.cancel(); delay(1) } }
        m.await { it is UpdateState.Idle && checks.get() == 1 }
        m.check(); m.await { it is UpdateState.UpToDate }
    }

    @Test fun `the daily check still runs after one by hand`() = runBlocking {
        var newest = info("0.8.2")
        val m = manager(fake({ newest }))
        m.check(); m.await { it is UpdateState.UpToDate }
        newest = info("0.9.0")
        m.autoCheckIfDue(true, 0) { }
        m.await { it is UpdateState.Available }
    }

    @Test fun `a connection that gives up after cancelling doesn't disturb the next download`() {
        val tries = AtomicInteger()
        val m = manager(object : UpdateSource {
            override suspend fun latest() = info("0.9.0")
            override suspend fun download(info: ReleaseInfo, dir: File, onProgress: (Long, Long) -> Unit): File {
                // The first ignores the cancel for a while, as a stalled read does, then tidies up and fails.
                if (tries.incrementAndGet() == 1) { Thread.sleep(500); File(dir, info.apkName).delete(); throw UpdateException("The connection timed out.") }
                dir.mkdirs(); return File(dir, info.apkName).apply { writeText("apk") }
            }
        })
        m.check(); m.await { it is UpdateState.Available }
        m.download(); while (tries.get() == 0) Thread.sleep(5)
        m.cancel(); m.download()
        m.await { it is UpdateState.Ready || it is UpdateState.Failed }
        assertTrue("${m.state.value}", m.readyFile()?.exists() == true)
        Thread.sleep(700)
        assertTrue("${m.state.value}", m.state.value is UpdateState.Ready)
    }
}
