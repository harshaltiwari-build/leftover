package app.leftover.e2e

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.doubleClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.TxType
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A quick second tap on Save, while the page is already leaving, must not save again or press something on the page underneath. */
@RunWith(AndroidJUnit4::class)
class DoubleTapJourneyTest : JourneyBase() {
    private fun snapshot() = runBlocking { app.repository.snapshot.first() }

    @Test fun aDoubleTapOnSaveCountsOnce() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        compose.onNodeWithContentDescription("7").performClick()
        compose.onNodeWithText("Eating out").performClick()
        compose.onNodeWithText("Save ₹7 · Eating out").performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(2_000)
        until { snapshot().transactions.isNotEmpty() }
        compose.onNodeWithContentDescription("Your profile").assertExists()
        assertEquals(1, snapshot().transactions.count { it.type == TxType.EXPENSE })

        withViewModel { it.requestRoute(Routes.ADD_PERSON) }
        waitForText("UPI id (optional)")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithContentDescription("Name").performTextInput("Riya")
        compose.onAllNodes(hasText("Add friend")).onLast().performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(2_000)
        until { snapshot().shared.people.isNotEmpty() }
        compose.onNodeWithContentDescription("Your profile").assertExists()
        assertEquals(listOf("Riya"), snapshot().shared.people.map { it.name })
    }
}

/** The same, when the second tap lands before the phone has drawn anything new. */
@RunWith(AndroidJUnit4::class)
class FasterDoubleTapJourneyTest : JourneyBase() {
    @Test fun aTapBeforeThePageIsRedrawnCountsOnce() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        compose.onNodeWithContentDescription("7").performClick()
        compose.onNodeWithText("Eating out").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Save ₹7 · Eating out").performTouchInput { repeat(3) { down(center); up() } }
        compose.mainClock.autoAdvance = true
        compose.mainClock.advanceTimeBy(2_000)
        until { runBlocking { app.repository.snapshot.first() }.transactions.isNotEmpty() }
        compose.onNodeWithContentDescription("Your profile").assertExists()
        assertEquals(1, runBlocking { app.repository.snapshot.first() }.transactions.count { it.type == TxType.EXPENSE })
    }
}
