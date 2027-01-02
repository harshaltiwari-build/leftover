package app.leftover.e2e

import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.ui.Routes
import app.leftover.update.ReleaseInfo
import app.leftover.update.UpdateException
import app.leftover.update.UpdateSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** New versions, with a stand-in for GitHub so nothing touches the network. One journey a class, so each starts in a fresh process. */
abstract class UpdateJourney : JourneyBase() {
    protected val checks = AtomicInteger()
    protected val downloads = AtomicInteger()
    protected val release = ReleaseInfo("9.9.9", "## New\n- **A time on every entry.** More.", "leftover-9.9.9.apk", "https://github.com/x/leftover-9.9.9.apk", 24_700_000, "a".repeat(64))

    protected fun use(latest: ReleaseInfo? = release, failWith: () -> String? = { null }) {
        app.updateSource = object : UpdateSource {
            override suspend fun latest(): ReleaseInfo? { checks.incrementAndGet(); failWith()?.let { throw UpdateException(it) }; return latest }
            override suspend fun download(info: ReleaseInfo, dir: File, onProgress: (Long, Long) -> Unit): File {
                downloads.incrementAndGet(); dir.mkdirs(); onProgress(info.sizeBytes, info.sizeBytes)
                return File(dir, info.apkName).apply { writeText("apk") }
            }
        }
        // The stand-in's file isn't a real app; UpdateInstallTest covers the check on one.
        app.updateVerify = { _, _ -> null }
    }
}

/** Today says a new version is out; from there it's downloaded and ready. Nothing is fetched before the tap. */
@RunWith(AndroidJUnit4::class)
class UpdateFromTodayJourneyTest : UpdateJourney() {
    @Test fun todayLeadsToAReadyUpdate() {
        use()
        launchHome()
        waitForText("Leftover 9.9.9 is out")
        assertEquals(1, checks.get())
        assertEquals(0, downloads.get())
        navigate { compose.onNodeWithText("Leftover 9.9.9 is out").performScrollTo().performClick() }
        waitForText("Download · 24.7 MB")
        waitForText("A time on every entry")
        navigate { compose.onNodeWithText("Download · 24.7 MB").performClick() }
        waitForText("Leftover 9.9.9 is ready")
        compose.onNodeWithText("Install").assertHasClickAction()
        assertEquals(1, downloads.get())
    }
}

/** Switched off, opening the app asks nobody anything. */
@RunWith(AndroidJUnit4::class)
class UpdateSwitchedOffJourneyTest : UpdateJourney() {
    @Test fun nothingIsAskedWhenItsOff() {
        runBlocking { app.settings.setAutoCheckUpdates(false) }
        use()
        launchHome()
        Thread.sleep(1_500); compose.waitForIdle()
        assertEquals(0, checks.get())
        assertNull(runBlocking { app.settings.settings.first() }.newVersion)
    }
}

/** No connection: it says so in plain words, and another try works. */
@RunWith(AndroidJUnit4::class)
class UpdateOfflineJourneyTest : UpdateJourney() {
    @Test fun saysWhyAndTriesAgain() {
        runBlocking { app.settings.setAutoCheckUpdates(false) }
        var offline = true
        use(latest = null) { if (offline) "Couldn't connect. Check your internet and try again." else null }
        launchHome()
        navigate { withViewModel { it.requestRoute(Routes.SETTINGS) } }
        waitForText("Preferences")
        navigate { compose.onNodeWithText("Updates").performScrollTo().performClick() }
        waitForText("Couldn't connect. Check your internet and try again.")
        offline = false
        navigate { compose.onNodeWithText("Try again").performClick() }
        waitForText("You have the newest version")
    }
}
