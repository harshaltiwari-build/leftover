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

/** The first goal from a tile, and a target for the year. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GoalsPageJourneyTest : JourneyBase() {
    /** Waits with the screen still running, so a goal that isn't saved fails the test instead of hanging it. */
    private fun goals(count: Int): List<app.leftover.data.db.GoalEntity> {
        fun now() = runBlocking { app.repository.snapshot.first() }.goals
        compose.waitUntil(10_000) { now().size == count }
        return now()
    }

    @Test fun aYearTargetAndAFirstGoalCanBeSet() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Your profile").performClick() }
        navigate { compose.onNodeWithText("Goals").performClick() }
        waitForText("Saving for something?")
        compose.onNode(hasContentDescription("Set a target for", substring = true)).performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription("In your accounts on 31 Dec")).performScrollTo().performTextInput("200000")
        compose.onNodeWithText("Save target").performScrollTo().performClick()
        waitForText("Your target for", substring = true)
        assertEquals(rupees(2_00_000), runBlocking { app.settings.settings.first { it.yearTarget > 0 }.yearTarget })

        navigate { compose.onNodeWithText("Laptop").performScrollTo().performClick() }
        // A picked idea already has its name, so it opens on the price. The back arrow goes to the step before.
        waitForText("How much does it cost?")
        compose.onNodeWithContentDescription("Back").performClick()
        waitForText("What are you saving for?")
        compose.onNodeWithContentDescription("Back").performClick()
        waitForText("Discard what you entered?")
        compose.onNodeWithText("Keep editing").performClick()
        compose.onNodeWithText("Continue").performClick()
        waitForText("How much does it cost?")
        compose.onNode(hasSetTextAction() and hasContentDescription("Target")).performTextReplacement("75000")
        compose.onNodeWithText("Continue").performClick()
        waitForText("By when?")
        compose.onNodeWithText("1 year").performClick()
        waitForText("each payday, for 12 paydays")
        navigate { compose.onNodeWithText("Start goal").performClick() }
        val goal = goals(1).single()
        assertEquals("Laptop", goal.name); assertEquals(rupees(75_000), goal.target); assertTrue(goal.perCycle * 12 >= goal.target)
        waitForText("Saved across 1 goal")
    }
}
