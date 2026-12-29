package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.Money
import app.leftover.domain.rupees
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import org.junit.runner.RunWith

/** First run: edit a suggested bill, remove one, add your own, and the app starts with exactly those. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class OnboardingBillsJourneyTest : JourneyBase() {
    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasContentDescription(label))

    @Test fun billsCanBeEditedRemovedAndAddedDuringSetup() {
        runBlocking { app.repository.deleteEverything() }
        launchApp()
        passTheTour()
        waitForText("What did you last spend on?")
        navigate { compose.onNodeWithText("Skip").performClick() }
        waitForText("What's your money rhythm?")
        compose.onNodeWithText("1st").performScrollTo().performClick()
        navigate { compose.onNodeWithText("Continue").performClick() }
        waitForText("Two quick numbers")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("10000")

        // Edit a suggestion.
        compose.onNodeWithText("Rent ₹9,000").performScrollTo().performClick()
        waitForText("Edit Rent")
        compose.onNodeWithText("Edit Rent").performScrollTo().performClick()
        field("Name").performTextReplacement("Flat rent")
        field("Amount").performTextReplacement("12000")
        field("Due on").performTextReplacement("5")
        compose.onNodeWithText("Save bill").performScrollTo().performClick()
        compose.onNodeWithText("Flat rent ₹12,000").assertExists()

        // Switch one on, then remove it.
        compose.onNodeWithText("Spotify ₹119").performScrollTo().performClick()
        waitForText("Edit Spotify")
        compose.onNodeWithText("Edit Spotify").performScrollTo().performClick()
        compose.onNodeWithText("Remove bill").performScrollTo().performClick()
        compose.onAllNodesWithText("Spotify", substring = true).assertCountEquals(0)

        // Add your own.
        compose.onNodeWithText("Other").performScrollTo().performClick()
        field("Name").performTextInput("Wi-Fi")
        field("Amount").performTextInput("599")
        field("Due on").performTextInput("10")
        compose.onNodeWithText("Add bill").performScrollTo().performClick()

        // Paid on the 1st, so of these days only one still to come this month falls before payday.
        val today = LocalDate.now().dayOfMonth
        val before = (if (5 >= today) 12_000L else 0L) + (if (10 >= today) 599L else 0L)
        compose.onNodeWithText("₹10,000 − ${Money.format(rupees(before))} in bills").assertExists()
        compose.onAllNodesWithText("Due on the 5th, after payday").assertCountEquals(if (5 >= today) 0 else 1)
        navigate { compose.onNodeWithText("Looks right").performClick() }
        waitForText("Go to home")
        navigate { compose.onNodeWithText("Go to home").performClick() }
        // Home explains itself the first time.
        waitForText("What's left until payday")
        navigate { compose.onNodeWithText("Skip").performClick() }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Your profile"), 20_000)

        // Home starts from the same number setup showed.
        assertEquals(rupees(10_000 - before), runBlocking { app.repository.snapshot.first() }.ledger.leftToSpend.left)
        val bills = runBlocking { app.repository.snapshot.first().bills }.associateBy { it.name }
        assertEquals(setOf("Flat rent", "Wi-Fi"), bills.keys)
        assertEquals(rupees(12_000), bills.getValue("Flat rent").amount)
        assertEquals(5, bills.getValue("Flat rent").dueDay)
        assertEquals(10, bills.getValue("Wi-Fi").dueDay)
    }
}
