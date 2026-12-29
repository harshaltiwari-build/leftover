package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Found on a real phone: Quick add stacked categories onto four lines and left only a sliver to scroll. Four quick tiles
 * and All now share one line, and the account, date and note all fit on screen with the keypad.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class QuickAddLayoutJourneyTest : JourneyBase() {
    @Test fun everythingFitsAndLinesUp() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performClickNode() }
        waitForText("Add a note, like lunch with Riya")

        val tiles = listOf("Eating out", "Coffee", "Groceries", "Transport", "All").map { compose.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode().boundsInWindow }
        assertTrue("tiles wrap: $tiles", tiles.all { abs(it.top - tiles[0].top) < 2f })
        assertTrue("tiles overlap: $tiles", tiles.zipWithNext().all { (a, b) -> a.right <= b.left + 1f })

        // Account, date and note are on screen without scrolling, with the Save button below the keypad.
        compose.onNodeWithContentDescription("Paid from", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Date Today").assertIsDisplayed()
        compose.onNodeWithText("Add a note, like lunch with Riya").assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsDisplayed()

        // Splitting a bill starts from People, not here.
        listOf("Expense", "Income", "Transfer").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Split").assertDoesNotExist()

        // The tiles, keypad and Save button share the same edges.
        val more = compose.onNodeWithContentDescription("More options").fetchSemanticsNode().boundsInWindow
        val save = compose.onNodeWithText("Save").fetchSemanticsNode().boundsInWindow
        assertTrue("left edges differ: ${tiles[0].left} ${more.left}", abs(tiles[0].left - more.left) < 2f)
        assertTrue("right edges differ: ${tiles.last().right} ${save.right}", abs(tiles.last().right - save.right) < 2f)
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteraction.performClickNode() = this.performClick()
