package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.OnboardingAnswers
import app.leftover.domain.rupees
import kotlinx.coroutines.runBlocking
import app.leftover.ui.Routes
import androidx.compose.ui.test.assertIsNotEnabled
import org.junit.Test
import org.junit.runner.RunWith

/** Before anything is added at all: no balance isn't ₹0, a chart of zeros stays away, and a bill can't be added without its amount. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NothingAddedJourneyTest : JourneyBase() {
    @Test fun aBrandNewAppDoesNotCallNothingZero() {
        runBlocking {
            app.repository.deleteEverything()
            app.repository.completeOnboarding(OnboardingAnswers(null, "Coffee", "Salary", 0, 1, 0, emptyList()))
        }
        launchHome()
        withViewModel { it.requestRoute(Routes.ACCOUNTS) }
        compose.waitUntilAtLeastOneExists(hasText("Not added yet"), 10_000)
        compose.onAllNodesWithText("Add balance").onFirst().assertExists()
        compose.onNodeWithText("₹0").assertDoesNotExist()
        navigate { pressBack() }

        withViewModel { it.requestRoute(Routes.REPORTS) }
        compose.waitUntilAtLeastOneExists(hasText("Nothing to compare with yet."), 10_000)
        compose.onNodeWithText("Money in and out").assertDoesNotExist()
        navigate { pressBack() }

        withViewModel { it.requestRoute(Routes.BILLS) }
        compose.waitUntilAtLeastOneExists(hasText("Netflix"), 10_000)
        navigate { compose.onNodeWithText("Netflix").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Add Netflix"), 10_000)
        compose.onNodeWithText("Add Netflix").assertIsNotEnabled()
    }
}
