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

/** From Settings: the first bill comes from the catalog, and Back returns to Settings, not Plan. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class RecurringCatalogJourneyTest : JourneyBase() {
    @Test fun aBillIsPickedFromTheCatalog() {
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
        compose.onNode(hasContentDescription("Due on ", substring = true)).performClick()
        waitForText("Short months use their last day.")
        compose.onNodeWithContentDescription("5th").performClick()
        compose.waitUntilDoesNotExist(hasText("Short months use their last day."), 5_000)
        compose.waitForIdle()
        navigate { compose.onNodeWithText("Add Milk").performClick() }
        waitForText("Milk")
        // Saved once the page adds it up.
        waitForText("a month in all", substring = true)
        val bill = runBlocking { app.repository.snapshot.first { it.bills.isNotEmpty() }.bills.single() }
        assertEquals("Milk", bill.name); assertEquals(rupees(1_800), bill.amount); assertEquals("bottle", bill.icon); assertEquals(5, bill.dueDay)
        navigate { compose.onNodeWithContentDescription("Back").performClick() }
        waitForText("Preferences")
    }
}
