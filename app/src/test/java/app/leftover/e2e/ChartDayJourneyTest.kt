package app.leftover.e2e

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.rupees
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Dragging along Today's chart shows one day: its total on top, its entries below. */
@RunWith(AndroidJUnit4::class)
class ChartDayJourneyTest : JourneyBase() {
    private val name = DateTimeFormatter.ofPattern("'Spent on' EEE, d MMM", Locale.ENGLISH).format(LocalDate.now())
    private fun shows(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test fun dragPicksADayAndWholeCycleComesBack() {
        runBlocking {
            val s = app.repository.snapshot.first()
            app.repository.addTransaction(TransactionEntity(type = TxType.EXPENSE, amount = rupees(437), accountId = s.accounts.first().id, categoryId = s.categories.first { it.name == "Eating out" }.id, merchant = "Corner cafe", occurredAt = System.currentTimeMillis()))
        }
        launchHome()
        waitForText("Corner cafe")
        assertTrue(shows("Recent entries"))
        // Past the last bar there's nothing yet, so a drag to the edge lands on today.
        compose.onNode(hasContentDescription("Daily spending", substring = true)).performTouchInput {
            down(Offset(width * 0.2f, height / 2f)); repeat(10) { moveBy(Offset(width * 0.08f, 0f)) }; up()
        }
        compose.mainClock.advanceTimeBy(1_500)
        waitForText(name)
        assertTrue("the day's total", shows("₹437"))
        assertTrue("the day's entries", shows("Corner cafe") && !shows("Recent entries"))
        compose.onNodeWithText("Whole cycle").performClick()
        compose.mainClock.advanceTimeBy(1_500)
        waitForText("Recent entries")
        assertTrue("back to the cycle", !shows(name) && shows("How?"))
    }
}
