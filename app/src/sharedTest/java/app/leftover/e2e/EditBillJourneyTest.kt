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

/** Marking a bill paid adds it to your entries; Undo takes that back, and the bill is due again. */
@RunWith(AndroidJUnit4::class)
class PayABillJourneyTest : JourneyBase() {
    private fun now() = runBlocking { app.repository.snapshot.first() }

    @Test fun payingCanBeUndone() {
        val today = java.time.LocalDate.now()
        runBlocking { app.repository.saveBill(BillEntity(name = "Netflix", amount = rupees(499), dueDay = today.dayOfMonth, icon = "play", categoryId = now().categories.first { it.name == "Eating out" }.id)) }
        val bill = now().bills.single()
        launchHome()
        withViewModel { it.requestRoute(Routes.BILLS) }
        waitForText("Mark as paid")
        compose.onNodeWithText("Mark as paid").performScrollTo().performClick()
        until { now().transactions.size == 1 }
        assertEquals(rupees(499) to bill.categoryId, now().transactions.single().let { it.amount to it.categoryId })
        assertEquals(today.toEpochDay(), now().bills.single().paidThroughEpochDay)
        waitForText("Paid ₹499")
        compose.onNodeWithText("Undo").performClick()
        until { now().transactions.isEmpty() && now().bills.single() == bill }
    }
}
