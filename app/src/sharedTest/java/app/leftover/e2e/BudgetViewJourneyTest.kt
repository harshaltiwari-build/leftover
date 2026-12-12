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

/** The Budgets page can count by week or calendar month instead of by pay cycle, and remembers the choice. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BudgetViewJourneyTest : JourneyBase() {
    @Test fun switchBudgetsToWeeklyAndMonthly() {
        launchHome()
        navigate { compose.onNodeWithText("Plan").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Weekly"), 10_000)
        compose.onNodeWithText("This cycle", substring = true).performScrollTo().assertExists()

        compose.onNodeWithText("Weekly").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("This week", substring = true), 10_000)
        compose.onNodeWithText("scaled to these days", substring = true).assertExists()
        assertEquals(BudgetView.WEEKLY, runBlocking { app.settings.settings.first().budgetView })

        compose.onNodeWithText("Monthly").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("This month", substring = true), 10_000)
        assertEquals(BudgetView.MONTHLY, runBlocking { app.settings.settings.first().budgetView })
    }
}
