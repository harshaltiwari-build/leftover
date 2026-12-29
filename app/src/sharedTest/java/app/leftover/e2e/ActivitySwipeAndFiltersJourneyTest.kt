package app.leftover.e2e

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Swipe an entry right to move it to another category (with Undo), and narrow the list with More filters. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ActivitySwipeAndFiltersJourneyTest : JourneyBase() {
    @Test fun swipeRightRecategorisesAndFiltersNarrowTheList() {
        seedExpense("Swiggy", 450)
        seedExpense("Blue Tokai", 160)
        launchHome()
        navigate { tab("Money").performClick() }
        waitForText("Swiggy")

        val row = SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions) and hasAnyDescendant(hasText("Swiggy"))
        compose.onNode(row).performTouchInput { swipeRight() }
        waitForText("Move Swiggy to")
        compose.onNodeWithText("Groceries").performClick()
        waitForText("Moved to Groceries")
        val swiggy = runBlocking { app.repository.snapshot.first() }.let { s -> s.transactions.single { it.merchant == "Swiggy" } to s }
        assertEquals("Groceries", swiggy.second.categories.single { it.id == swiggy.first.categoryId }.name)

        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(5_000) {
            runBlocking { app.repository.snapshot.first() }.let { s -> s.categories.single { c -> c.id == s.transactions.single { it.merchant == "Swiggy" }.categoryId }.name == "Eating out" }
        }

        compose.onNodeWithText("More filters").performScrollTo().performClick()
        waitForText("Any category")
        compose.onNodeWithText("Any category").performScrollTo().performClick()
        waitForText("Pick as many as you like.")
        compose.onNodeWithText("Groceries").performScrollTo().performClick()
        compose.onNodeWithText("Done").performClick()
        waitForText("No entries match")
        compose.onNode(hasText("Groceries") and hasClickAction()).performScrollTo().performClick()
        waitForText("Pick as many as you like.")
        compose.onNode(hasText("Groceries") and SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Checkbox)).performScrollTo().performClick()
        compose.onNodeWithText("Done").performClick()
        waitForText("Show 2 entries")
        // Both entries are Eating out, so narrow by amount: from ₹300 keeps Swiggy (₹450), drops Blue Tokai (₹160).
        compose.onNode(hasSetTextAction() and hasContentDescription("From")).performScrollTo().performTextInput("300")
        waitForText("Show 1 entry")
        compose.onNodeWithText("Show 1 entry").performClick()
        waitForText("Filters · 1")
        compose.onNodeWithText("Blue Tokai").assertDoesNotExist()
        compose.onNodeWithText("Swiggy").assertExists()
    }
}

/** Earlier cycles are one arrow or one month away, and an empty one has a way back. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MoneyByMonthJourneyTest : JourneyBase() {
    @Test fun earlierCyclesCanBeBrowsed() {
        seedExpense("Swiggy", 450)
        launchHome()
        navigate { tab("Money").performClick() }
        waitForText("Swiggy")
        compose.onNodeWithContentDescription("Earlier cycle").performClick()
        waitForText("Back to this cycle")
        compose.onNodeWithText("Swiggy").assertDoesNotExist()
        // From an empty month, a filter that names its own days counts what the list will really show.
        compose.onNodeWithText("More filters").performScrollTo().performClick()
        waitForText("No entries match")
        compose.onNodeWithText("This cycle").performClick()
        waitForText("Show 1 entry")
        compose.onNodeWithText("Show 1 entry").performClick()
        waitForText("Swiggy")
        waitForText("1 match")
        compose.onNodeWithText("Filters · 1").performScrollTo().performClick()
        waitForText("Clear")
        compose.onNodeWithText("Clear").performClick()
        waitForText("1 entry")
        compose.onNodeWithContentDescription("Earlier cycle").performClick()
        waitForText("Back to this cycle")
        compose.onNodeWithText("Back to this cycle").performClick()
        waitForText("Swiggy")
        compose.onNodeWithText("Spent this cycle").performClick()
        waitForText("Choose a month")
        compose.onNodeWithContentDescription("Earlier year").performClick()
        compose.onNodeWithText("Mar").performClick()
        waitForText("Back to now")
        compose.onNodeWithText("Swiggy").assertDoesNotExist()
    }
}
