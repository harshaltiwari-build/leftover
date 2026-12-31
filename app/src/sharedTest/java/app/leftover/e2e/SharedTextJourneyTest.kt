package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.TxSource
import app.leftover.domain.rupees
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A bank's text, shared from the messages app: the amount, place and category are filled in, and nothing is saved until you say so. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SharedTextJourneyTest : ConfirmJourneyBase() {
    @Test fun aSharedBankTextFillsInTheEntry() {
        launchHome()
        withViewModel { it.captureShared(null, "Rs.349.00 debited from A/c XX1234 on 31-12-26 to VPA swiggy@icici SWIGGY. UPI Ref 636512345678") }
        Thread.sleep(4_000)
        compose.waitForIdle()
        waitForText("Read from the text you shared")
        compose.onNodeWithText("Amount, Swiggy filled in. Check them before saving.").assertExists()
        assertEquals(0, saved().size)

        compose.onNodeWithText("Save ₹349 · Eating out").performClick()
        settle()
        val tx = saved().single()
        assertEquals(rupees(349), tx.amount)
        assertEquals("Swiggy", tx.merchant)
        assertEquals(TxSource.SMS, tx.source)
    }
}
