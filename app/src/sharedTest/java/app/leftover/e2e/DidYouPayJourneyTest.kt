package app.leftover.e2e

import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.*
import app.leftover.data.db.*
import app.leftover.domain.*
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** A bill due today is asked about on Home. "Yes, paid" saves it at once, stamps the card, and the question goes away. */
@RunWith(AndroidJUnit4::class)
class DidYouPayJourneyTest : JourneyBase() {
    @Test fun yesMarksItPaidAndStampsIt() {
        val today = LocalDate.now()
        runBlocking {
            val account = app.repository.snapshot.first().accounts.first().id
            app.repository.saveBill(BillEntity(name = "Wi-Fi", amount = rupees(799), dueDay = today.dayOfMonth, icon = "wifi", accountId = account))
        }
        launchHome()
        waitForText("Did you pay Wi-Fi?")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Yes, paid").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("PAID").assertExists()
        // Saved already, while the stamp is still showing.
        compose.waitUntil(10_000) { runBlocking { app.repository.snapshot.first().bills.single().paidThroughEpochDay == today.toEpochDay() } }
        // All the way out, the card's button stays dead: a second tap would pay the bill twice.
        repeat(40) {
            compose.mainClock.advanceTimeBy(50)
            compose.onAllNodes(hasText("Yes, paid") and isEnabled()).assertCountEquals(0)
        }
        compose.mainClock.autoAdvance = true
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Did you pay Wi-Fi?").fetchSemanticsNodes().isEmpty() }
        assertEquals(1, runBlocking { app.repository.snapshot.first().transactions.count { it.amount == rupees(799) } })
    }
}
