package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.BudgetView
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Budgets run payday to payday. Someone who chose weeks or months before keeps that, and can go back. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BudgetViewJourneyTest : JourneyBase() {
    @Test fun anEarlierWeeklyChoiceStillWorks() {
        runBlocking { app.settings.setBudgetView(BudgetView.WEEKLY) }
        launchHome()
        navigate { tab("Plan").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Weekly"), 10_000)
        compose.waitUntilAtLeastOneExists(hasText("This week", substring = true), 10_000)
        compose.onNodeWithText("scaled to these days", substring = true).assertExists()

        compose.onNodeWithText("Monthly").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("This month", substring = true), 10_000)
        assertEquals(BudgetView.MONTHLY, runBlocking { app.settings.settings.first().budgetView })

        // Back to payday, and the other two step out of the way.
        compose.onNodeWithText("Payday").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Since payday · ", substring = true), 10_000)
        compose.onNodeWithText("Weekly").assertDoesNotExist()
    }
}
