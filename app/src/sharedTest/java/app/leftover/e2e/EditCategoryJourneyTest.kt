package app.leftover.e2e

import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A category renamed, hidden and merged from its own sheet. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EditCategoryJourneyTest : JourneyBase() {
    private fun open(name: String) {
        compose.onNodeWithText(name).performScrollTo().performClick(); compose.mainClock.advanceTimeBy(1_000)
        waitForText("Edit category")
    }

    @Test fun categoriesCanBeRenamedHiddenAndMerged() {
        seedExpense("Dhaba", 200)
        launchHome()
        navigate { compose.onNodeWithContentDescription("Your profile").performClick() }
        navigate { compose.onNodeWithText("Categories").performClick() }
        waitForText("All categories")
        val before = runBlocking { app.repository.snapshot.first().categories }

        open("Shopping")
        compose.onNode(hasSetTextAction() and hasContentDescription("Category name")).performTextReplacement("Clothes")
        navigate { compose.onNodeWithText("Save changes").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Clothes"), 10_000)

        open("Transport")
        navigate { compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Hide")); compose.onNodeWithText("Hide").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Transport (hidden)"), 10_000)

        open("Eating out")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Merge…"))
        compose.onNodeWithText("Merge…").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Merge…") or hasText("Keep it"))
        compose.onAllNodesWithText("Groceries").onLast().performClick()
        navigate { compose.onNodeWithText("Merge into Groceries").performClick() }

        compose.waitUntil(10_000) { runBlocking { app.repository.snapshot.first().categories.none { it.name == "Eating out" } } }
        val after = runBlocking { app.repository.snapshot.first() }
        assertEquals(before.size - 1, after.categories.size)
        assertEquals(before.first { it.name == "Shopping" }.id, after.categories.first { it.name == "Clothes" }.id)
        assertTrue(after.categories.first { it.name == "Transport" }.hidden)
        assertEquals(after.categories.first { it.name == "Groceries" }.id, after.transactions.single().categoryId)
    }
}
