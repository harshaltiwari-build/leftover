package app.leftover.e2e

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
        waitForText("Add a bill")
        compose.onNode(hasSetTextAction() and hasContentDescription("Amount")).performTextInput("1800")
        navigate { compose.onNodeWithText("Add Milk").performClick() }
        waitForText("Milk")
        val bill = runBlocking { app.repository.snapshot.first { it.bills.isNotEmpty() }.bills.single() }
        assertEquals("Milk", bill.name); assertEquals(rupees(1_800), bill.amount); assertEquals("bottle", bill.icon); assertEquals(5, bill.dueDay)
        navigate { compose.onNodeWithContentDescription("Back").performClick() }
        waitForText("Preferences")
    }
}
