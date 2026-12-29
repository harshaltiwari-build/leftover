package app.leftover.e2e

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A wrong amount is put right on the page it was added on, and the entry remembers what it was. */
@RunWith(AndroidJUnit4::class)
class EditAnEntryJourneyTest : JourneyBase() {
    private fun entry() = runBlocking { app.repository.snapshot.first() }.transactions.single()
    private fun history() = runBlocking { app.repository.historyOf(entry().id) }

    @Test fun anAmountIsCorrectedAndRemembered() {
        seedExpense("Chai", 30)
        val before = entry()
        launchHome()
        withViewModel { it.requestRoute(Routes.tx(before.id)) }
        compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription("Hold to delete")).fetchSemanticsNodes().isNotEmpty() }
        waitForText("Added ", substring = true)
        navigate { compose.onNodeWithText("Edit").performClick() }
        waitForText("Save changes")
        compose.onNodeWithContentDescription("0").performClick()
        waitForText("It was ₹30")
        navigate { compose.onNodeWithText("Save changes").performClick() }
        until { entry().amount == rupees(300) }
        assertEquals(before.copy(amount = rupees(300)), entry())
        assertEquals(listOf(Triple("Amount", "₹30", "₹300")), history().map { Triple(it.what, it.was, it.now) })

        withViewModel { it.requestRoute(Routes.tx(before.id)) }
        waitForText("Changed ", substring = true)
        compose.onNodeWithText("History").performClick()
        waitForText("₹30 → ₹300")
        waitForText("Added by hand")
        navigate { compose.onNodeWithContentDescription("Close").performClick() }
        // Undo is a step back, not another change.
        waitForText("Undo")
        navigate { compose.onNodeWithText("Undo").performClick() }
        until { entry() == before }
        assertEquals(emptyList<Any>(), history())
    }
}

/** Deleting takes a finger that stays; a brush past does nothing. */
@RunWith(AndroidJUnit4::class)
class HoldToDeleteJourneyTest : JourneyBase() {
    private fun entries() = runBlocking { app.repository.snapshot.first() }.transactions

    @Test fun onlyAFullHoldDeletes() {
        seedExpense("Chai", 30)
        val chai = entries().single()
        launchHome()
        withViewModel { it.requestRoute(Routes.tx(chai.id)) }
        waitForText("Edit")
        val button = compose.onNode(hasContentDescription("Hold to delete"))
        button.performTouchInput { down(center); advanceEventTime(300); up() }
        compose.waitForIdle()
        assertEquals(1, entries().size)
        button.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        until { entries().isEmpty() }
        // The finger lifts from where the button was.
        compose.onAllNodes(androidx.compose.ui.test.isRoot()).onFirst().performTouchInput { cancel() }
        waitForText("Undo")
        navigate { compose.onNodeWithText("Undo").performClick() }
        until { entries() == listOf(chai) }
    }
}
