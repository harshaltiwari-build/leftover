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

/** A goal can run without a date, or to a day of your own. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GoalDateJourneyTest : JourneyBase() {
    /** Waits with the screen still running, so a goal that isn't saved fails the test instead of hanging it. */
    private fun goals(count: Int): List<app.leftover.data.db.GoalEntity> {
        fun now() = runBlocking { app.repository.snapshot.first() }.goals
        compose.waitUntil(10_000) { now().size == count }
        return now()
    }

    /** "No date" sets nothing aside by itself; a day from the calendar is kept as picked. */
    @Test fun aGoalCanHaveNoDateOrADayOfYourOwn() {
        launchHome()
        fun start(name: String) {
            withViewModel { it.requestRoute("plan/goals/add?name=$name") }
            waitForText("How much does it cost?")
            compose.onNode(hasSetTextAction() and hasContentDescription("Target")).performTextReplacement("60000")
            compose.onNodeWithText("Continue").performClick()
            waitForText("By when?")
        }
        start("Bike")
        compose.onNodeWithText("No date").performClick()
        waitForText("Nothing is set aside for you", substring = true)
        navigate { compose.onNodeWithText("Start goal").performClick() }
        val open = goals(1).single()
        assertEquals(null, open.targetEpochDay); assertEquals(0L, open.perCycle)

        start("Camera")
        compose.onNodeWithText("Pick a date").performClick()
        val day = java.time.LocalDate.now().plusMonths(8).withDayOfMonth(15)
        val label = java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.ENGLISH).format(day)
        fun shown() = compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("Later month").fetchSemanticsNodes().isNotEmpty() }
        repeat(6) { if (!shown()) { compose.onNodeWithContentDescription("Later month").performClick(); compose.waitForIdle() } }
        compose.onAllNodesWithContentDescription(label).onFirst().performClick()
        // What the page says about Left to spend is what happens to it: this cycle's share goes straight away.
        waitForText("lower each month, starting with this one", substring = true)
        fun left() = runBlocking { app.repository.snapshot.first() }.ledger.leftToSpend.left
        val before = left()
        navigate { compose.onNodeWithText("Start goal").performClick() }
        val dated = goals(2).single { it.name == "Camera" }
        assertEquals(day.toEpochDay(), dated.targetEpochDay); assertTrue(dated.perCycle > 0)
        assertEquals(before - dated.perCycle, left())
    }
}
