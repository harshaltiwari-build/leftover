package app.leftover.e2e

import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.BillEntity
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A bill you added can be changed, and taken off the list when you stop paying it. */
@RunWith(AndroidJUnit4::class)
class EditBillJourneyTest : JourneyBase() {
    private fun bills() = runBlocking { app.repository.snapshot.first().bills }

    @Test fun changeABillThenRemoveIt() {
        runBlocking { app.repository.saveBill(BillEntity(name = "Netflix", amount = rupees(499), dueDay = 12, icon = "play", isSubscription = true)) }
        launchHome()
        withViewModel { it.requestRoute(Routes.BILLS) }
        waitForText("Netflix")
        navigate { compose.onNodeWithText("Netflix").performScrollTo().performClick() }
        waitForText("Save changes")
        repeat(3) { compose.onNodeWithContentDescription("Delete digit").performClick() }
        listOf("6", "4", "9").forEach { compose.onNodeWithContentDescription(it).performClick() }
        navigate { compose.onNodeWithText("Save changes").performClick() }
        until { bills().single().amount == rupees(649) }
        val changed = bills().single()
        assertEquals(listOf("Netflix", 12, true), listOf(changed.name, changed.dueDay, changed.isSubscription))

        waitForText("Netflix")
        navigate { compose.onNodeWithText("Netflix").performScrollTo().performClick() }
        waitForText("Save changes")
        compose.onNodeWithContentDescription("More options").performClick()
        val hold = compose.onNodeWithContentDescription("Hold to remove this bill").performScrollTo()
        hold.performTouchInput { down(center); advanceEventTime(200); up() }
        compose.waitForIdle()
        assertEquals(1, bills().size)
        navigate { hold.performTouchInput { down(center) }; compose.mainClock.advanceTimeBy(1_500); }
        until { bills().isEmpty() }
    }
}
