package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

/** Settings leads to the web app, in the row and on the Sync page. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WebAppLinkJourneyTest : JourneyBase() {
    @Test fun theWebAppIsOneTapAway() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Your profile").performClick() }
        compose.onNodeWithText("Web app").performScrollTo().assertHasClickAction()
        navigate { compose.onNodeWithText("Sync").performScrollTo().performClick() }
        compose.waitUntilAtLeastOneExists(hasText("leftover.harshaltiwari.xyz"), 10_000)
        compose.onNodeWithText("Open web app").performScrollTo().assertHasClickAction()
        compose.onNodeWithText("Share link").performScrollTo().assertHasClickAction()
    }
}
