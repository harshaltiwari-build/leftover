package app.leftover.e2e

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.BillEntity
import app.leftover.data.db.GoalEntity
import app.leftover.domain.rupees
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

abstract class HomeSpent : JourneyBase() {
    protected fun shows(text: String, part: Boolean = false) = compose.onAllNodes(hasText(text, substring = part)).fetchSemanticsNodes().isNotEmpty()
    protected fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
}

/** Home leads with what was spent. What's left until payday and the entries come after it. */
@RunWith(AndroidJUnit4::class)
class HomeSpentJourneyTest : HomeSpent() {
    @Test fun spentComesFirst() {
        seedExpense("Corner cafe", 437)
        launchHome()
        waitForText("Corner cafe")
        assertTrue(shows("Spent this month") && shows("₹437"))
        assertTrue("what's left comes after what was spent", top("Spent this month") < top("Left until payday"))
        assertTrue("entries come after both", top("Left until payday") < top("Recent entries"))
        // ₹10,000 to start with, less the ₹437.
        assertTrue(shows("₹9,563"))
    }
}

/** Recurring payments and goals are on Home, each one tap from its page. */
@RunWith(AndroidJUnit4::class)
class HomeCardsJourneyTest : HomeSpent() {
    @Test fun recurringAndGoalsOpenTheirPages() {
        runBlocking {
            app.repository.saveBill(BillEntity(name = "Netflix", amount = rupees(649), dueDay = LocalDate.now().dayOfMonth.coerceAtMost(28), icon = "tv"))
            app.repository.addGoal(GoalEntity(name = "Goa trip", target = rupees(30_000), perCycle = rupees(1_000), cover = "trip"))
        }
        launchHome()
        waitForText("Goa trip")
        navigate { compose.onNodeWithText("Goa trip").performScrollTo().performClick() }
        waitForText("What if I save")
        pressBack()
        waitForText("Recurring payments")
        assertTrue("the bill that's next", shows("Netflix ", part = true))
        navigate { compose.onNodeWithText("Recurring payments").performScrollTo().performClick() }
        waitForText("Upcoming")
    }
}

/** With nothing saved, both say what they are for. */
@RunWith(AndroidJUnit4::class)
class HomeNothingYetJourneyTest : HomeSpent() {
    @Test fun nothingYet() {
        launchHome()
        waitForText("Saving for something?")
        assertTrue(shows("Leftover can ask on the day they're due"))
    }
}
