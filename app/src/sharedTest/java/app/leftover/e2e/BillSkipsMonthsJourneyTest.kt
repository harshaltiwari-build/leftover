package app.leftover.e2e

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import app.leftover.domain.rupees

/** A bill that comes once a year, set on its own page. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BillSkipsMonthsJourneyTest : JourneyBase() {
    @Test fun aBillCanSkipMonths() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Your profile").performClick() }
        navigate { compose.onNodeWithText("Recurring").performClick() }
        waitForText("What do you pay for, month after month?")
        navigate { compose.onNodeWithText("See all, or add your own").performScrollTo().performClick() }
        waitForText("What do you pay for?")
        compose.onNode(hasSetTextAction() and hasContentDescription("Netflix, rent, gym…")).performTextInput("milk")
        compose.waitUntilDoesNotExist(hasText("Spotify"), 5_000)
        navigate { compose.onNodeWithText("Milk").performClick() }
        waitForText("Every month")
        listOf("1", "8", "0", "0").forEach { compose.onNodeWithContentDescription(it).performClick() }
        compose.onNodeWithContentDescription("How often Every month").performClick()
        waitForText("How often do you pay it?")
        compose.onNodeWithText("Every year").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription("How often Every year")).fetchSemanticsNodes().isNotEmpty() }
        navigate { compose.onNodeWithText("Add Milk").performClick() }
        // Saved once the page adds it up.
        waitForText("a month in all", substring = true)
        val bill = runBlocking { app.repository.snapshot.first { it.bills.isNotEmpty() }.bills.single() }
        assertEquals(12, bill.everyMonths); assertEquals(java.time.LocalDate.ofEpochDay(bill.firstDueEpochDay!!).dayOfMonth, bill.dueDay)
    }
}
