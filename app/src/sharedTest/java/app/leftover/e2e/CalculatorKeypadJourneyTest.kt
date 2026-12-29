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

/** Quick add does sums on its keypad, and saves what the sum comes to. */
@RunWith(AndroidJUnit4::class)
class CalculatorKeypadJourneyTest : JourneyBase() {
    @Test fun aSumIsSavedAsItsAnswer() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        listOf("4", "5", "0", "Plus", "3", "6").forEach { compose.onNodeWithContentDescription(it).performClick() }
        compose.onNodeWithText("= ₹486").assertExists()
        compose.onNodeWithContentDescription("Sum: 450", substring = true).assertExists()
        compose.onNodeWithText("Coffee").performClick()
        navigate { compose.onNode(hasText("Save", substring = true) and hasClickAction()).performClick() }
        compose.waitUntil(10_000) { runBlocking { app.repository.snapshot.first().transactions.any { it.amount == rupees(486) } } }
    }
}
