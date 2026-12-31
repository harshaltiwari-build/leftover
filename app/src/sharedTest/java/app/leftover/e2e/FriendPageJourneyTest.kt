package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.NewSharedExpense
import app.leftover.domain.ME
import app.leftover.domain.rupees
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/** A friend's page: what's owed, who covered what, and a way to settle it. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FriendPageJourneyTest : JourneyBase() {
    @Test fun aFriendsPageAddsUp() {
        runBlocking {
            val rohan = app.repository.addPerson("Rohan", null, "sky")
            app.repository.addSharedExpense(NewSharedExpense("Dinner", rupees(1_200), ME, mapOf(ME to rupees(600), rohan to rupees(600))))
        }
        launchHome()
        navigate { tab("People").performClick() }
        waitForText("Rohan")
        navigate { compose.onNodeWithText("Rohan").performScrollTo().performClick() }
        waitForText("Owes you")
        waitForText("You paid for Rohan")
        waitForText("1 bill together", substring = true)
        navigate { compose.onNodeWithText("Settle up").performClick() }
        waitForText("Rohan", substring = true)
    }
}
