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

/** A group's three tabs, and a reminder for someone who owes you. */
@RunWith(AndroidJUnit4::class)
class GroupTabsJourneyTest : JourneyBase() {
    @Test fun billsThenWhoPaysThenTotals() {
        val group = runBlocking {
            val repo = app.repository
            val priya = repo.addPerson("Priya", null, "sky")
            val rahul = repo.addPerson("Rahul", null, "mint")
            val id = repo.addGroup(GroupEntity(name = "Goa trip", kind = GroupKind.TRIP), setOf(priya, rahul))
            repo.addSharedExpense(NewSharedExpense("Villa", rupees(9_000), ME, mapOf(ME to rupees(3_000), priya to rupees(3_000), rahul to rupees(3_000)), groupId = id))
            repo.addSharedExpense(NewSharedExpense("Scooters", rupees(1_200), priya, mapOf(ME to rupees(400), priya to rupees(400), rahul to rupees(400)), groupId = id))
            id
        }
        launchHome()
        withViewModel { it.requestRoute(Routes.group(group)) }
        waitForText("You get back")
        compose.onNodeWithText("Villa").assertExists()
        compose.onNodeWithText("you borrowed").assertExists()
        compose.onNodeWithText("Payments").performScrollTo().performClick()
        waitForText("No payments yet.")

        compose.onNodeWithText("Totals").performScrollTo().performClick()
        waitForText("Group total")

        compose.onAllNodesWithText("Settle up").onFirst().performClick()
        waitForText("Rahul pays you")
        compose.onAllNodesWithText("Remind").onFirst().performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("Reminder message").fetchSemanticsNodes().isNotEmpty() }
    }
}
