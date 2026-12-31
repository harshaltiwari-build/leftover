package app.leftover.e2e

import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.GoalEntity
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A goal can be put right, switched off and removed, and what's left to spend follows each time. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GoalEditJourneyTest : JourneyBase() {
    private fun now() = runBlocking { app.repository.snapshot.first() }
    private fun left() = now().ledger.leftToSpend.left

    @Test fun aGoalCanBeCorrectedSwitchedOffAndRemoved() {
        val start = left()
        val payday = now().cycle.nextPayday
        // Three crore typed by mistake.
        val id = runBlocking {
            app.repository.addGoal(GoalEntity(name = "Trip", target = rupees(30_000_250), perCycle = rupees(5_000_100), cover = "sky", targetEpochDay = payday.plusMonths(5).toEpochDay()))
        }
        launchHome()
        withViewModel { it.requestRoute(Routes.goal(id)) }
        waitForText("Auto set-aside on payday")

        navigate { compose.onNodeWithText("Edit").performClick() }
        waitForText("Edit goal")
        compose.onNode(hasSetTextAction() and hasContentDescription("Saving for")).performTextReplacement("Goa trip")
        compose.onNode(hasSetTextAction() and hasContentDescription("Price")).performTextReplacement("6000")
        waitForText("₹1,000 each payday from now on", substring = true)
        navigate { compose.onNodeWithText("Save").performScrollTo().performClick() }
        until { now().goals.single().let { it.name == "Goa trip" && it.target == rupees(6_000) && it.perCycle == rupees(1_000) } }
        assertEquals(start - rupees(1_000), left())

        // Off means off: nothing is held back, and the page says so.
        compose.onNodeWithText("Auto set-aside on payday").performScrollTo().performClick()
        until { !now().goals.single().autoSave }
        waitForText("Off. Nothing is held back for it.")
        assertEquals(start, left())
        compose.onNodeWithText("Auto set-aside on payday").performClick()
        until { now().goals.single().autoSave }
        assertEquals(start - rupees(1_000), left())

        // With money in it, it says where that goes first.
        runBlocking { app.repository.moveGoalMoney(now().goals.single(), rupees(400), now().accounts.first().id, deposit = true) }
        navigate { compose.onNodeWithText("Edit").performScrollTo().performClick() }
        waitForText("Edit goal")
        compose.onNodeWithContentDescription("Hold to remove this goal").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitForText("The ₹400 saved in it goes back to", substring = true)
        navigate { compose.onNodeWithText("Remove").performClick() }
        until { now().goals.isEmpty() }
        assertEquals(start, left())

        waitForText("Goa trip removed")
        compose.onNodeWithText("Undo").performClick()
        until { now().goals.size == 1 && now().ledger.goalSaved(id) == rupees(400) }
    }
}
