package app.leftover.e2e

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.rupees
import app.leftover.ui.UiFormat
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The arrows over Today's chart show earlier cycles: their total on top, their bars, and their biggest spends. */
@RunWith(AndroidJUnit4::class)
class ChartMonthJourneyTest : JourneyBase() {
    private fun shows(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test fun earlierCycleAndBack() {
        val before = runBlocking {
            val s = app.repository.snapshot.first()
            val before = s.cycle.previous()
            suspend fun spend(name: String, amount: Long, at: Long) = app.repository.addTransaction(TransactionEntity(type = TxType.EXPENSE, amount = rupees(amount), accountId = s.accounts.first().id, categoryId = s.categories.first { it.name == "Eating out" }.id, merchant = name, occurredAt = at))
            spend("Corner cafe", 437, System.currentTimeMillis())
            spend("Old bakery", 812, before.start.plusDays(3).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
            before
        }
        launchHome()
        waitForText("Corner cafe")
        compose.onNodeWithContentDescription("Later month").assertIsNotEnabled()

        compose.onNodeWithContentDescription("Earlier month").performClick()
        compose.mainClock.advanceTimeBy(1_500)
        waitForText("Biggest spends")
        assertTrue("its name", shows("Spent ${UiFormat.cycle(before)}"))
        assertTrue("its total", shows("₹812"))
        assertTrue("only its entries", shows("Old bakery") && !shows("Corner cafe"))
        assertTrue("its bars", compose.onAllNodes(hasContentDescription("Daily spending. ₹812 in all")).fetchSemanticsNodes().isNotEmpty())
        // Nothing was saved before it, so there's nowhere further back to go.
        compose.onNodeWithContentDescription("Earlier month").assertIsNotEnabled()

        // The phone's own Back returns to now, and doesn't leave the app.
        pressBack()
        compose.mainClock.advanceTimeBy(1_500)
        waitForText("Recent entries")
        assertTrue("back to now", shows("How?") && shows("Corner cafe"))

        // The name opens the list of months.
        navigate { compose.onNodeWithText("Spent this month").performClick() }
        waitForText("Choose a month")
    }
}
