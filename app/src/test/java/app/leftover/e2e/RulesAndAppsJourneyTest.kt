package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Leftover no longer reads SMS or notifications: the app as built can't ask to, and Settings says what to do instead. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class RulesAndAppsJourneyTest : JourneyBase() {
    @Test fun settingsLeadsToRulesAndSaysTextsAreNeverRead() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Your profile").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Preferences"), 10_000)
        navigate { compose.onNodeWithText("Rules and other apps").performScrollTo().performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Got a payment text or screenshot?"), 10_000)
        compose.waitUntilAtLeastOneExists(hasText("Nothing waiting"), 10_000)
        navigate { compose.onNodeWithText("Capture rules").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("New rule"), 10_000)
        navigate { pressBack() }
        navigate { pressBack() }
        compose.onNodeWithText("Permissions").performScrollTo()
        navigate { compose.onNodeWithText("Permissions").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Text messages"), 10_000)
    }

    /** Everything merged in from libraries counts too, so this looks at the finished app and not only our own manifest. */
    @Test fun theFinishedAppListsNothingPlayProtectBlocks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS)
        val asked = info.requestedPermissions.orEmpty().filter { "SMS" in it || "MMS" in it || "CALL_LOG" in it }
        val listeners = info.services.orEmpty().mapNotNull { it.permission }.filter { "NOTIFICATION_LISTENER" in it || "ACCESSIBILITY" in it }
        assertEquals(emptyList<String>(), asked + listeners)
    }
}
