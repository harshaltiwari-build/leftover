package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Found on the phone: coming back to Settings unfolded its title, so every row had moved from where it was. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsPlaceJourneyTest : JourneyBase() {
    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test fun comingBackFindsThePageWhereItWasLeft() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Your profile").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Preferences"), 10_000)
        compose.onRoot().performTouchInput { swipeUp(durationMillis = 600) }
        compose.waitForIdle()
        val before = top("Permissions")
        navigate { compose.onNodeWithText("Permissions").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Microphone"), 10_000)
        navigate { pressBack() }
        compose.waitUntilAtLeastOneExists(hasText("Your data"), 10_000)
        assertEquals(before, top("Permissions"), 2f)
    }
}
