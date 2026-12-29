package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** One supermarket bill divided between two categories from its detail page, then put back together. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DivideJourneyTest : JourneyBase() {
    @Test fun divideABillThenJoinItBack() {
        seedExpense("DMart", 1_000)
        launchHome()
        navigate { tab("Money").performClick() }
        waitForText("DMart")
        navigate { compose.onAllNodesWithText("DMart", substring = true).onFirst().performClick() }
        waitForText("Edit")
        compose.onNodeWithText("Edit").performClick()
        waitForText("Divide across categories")
        compose.onNodeWithText("Divide across categories").performScrollTo().performClick()
        waitForText("Tap a part, then pick its category.")

        // Part 1 keeps ₹1,000; make it ₹400 and put ₹600 in part 2 under Groceries.
        compose.onNode(hasSetTextAction() and hasContentDescription("Part 1 amount")).performTextReplacement("400")
        compose.onNode(hasSetTextAction() and hasContentDescription("Part 2 amount")).performTextReplacement("600")
        compose.onAllNodesWithText("Groceries").onLast().performScrollTo().performClick()
        compose.onNodeWithText("Adds up to ₹1,000").performScrollTo().assertExists()
        compose.onNodeWithText("Divide").performScrollTo().performClick()
        waitForText("Part of a ₹1,000 payment")

        val parts = runBlocking { app.repository.snapshot.first().transactions.filter { it.merchant == "DMart" } }
        assertEquals(listOf(40_000L, 60_000L), parts.sortedBy { it.id }.map { it.amount })

        compose.onNodeWithText("Join back into one").performScrollTo().performClick()
        waitForText("Divide across categories")
        val joined = runBlocking { app.repository.snapshot.first().transactions.filter { it.merchant == "DMart" } }
        assertEquals(listOf(100_000L), joined.map { it.amount })
    }
}
