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
import org.junit.Test
import org.junit.runner.RunWith

/** Someone who skipped the balance and added one spend. Nothing may call that being over, on any page. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FirstSpendJourneyTest : JourneyBase() {
    @Test fun aFirstSpendIsNeverShownAsBeingOver() {
        runBlocking {
            app.repository.deleteEverything()
            app.repository.completeOnboarding(OnboardingAnswers(rupees(60), "Coffee", "Salary", 0, 1, 0, emptyList()))
        }
        launchHome()
        navigate { tab("Money").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("To see what's left", substring = true), 10_000)

        navigate { compose.onNodeWithText("Accounts").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Not added yet"), 10_000)
        compose.onAllNodesWithText("Add balance").onFirst().assertExists()
        compose.onNodeWithText("₹60", substring = true).assertDoesNotExist()
        navigate { pressBack() }

        compose.waitUntilAtLeastOneExists(hasText("Trends, any dates, PDF"), 10_000)
        navigate { compose.onNodeWithText("Trends, any dates, PDF").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Not logged"), 10_000)
        compose.onNodeWithText("Not logged").performScrollTo()
        compose.onNodeWithText("Over").assertDoesNotExist()
    }
}
