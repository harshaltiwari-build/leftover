package app.leftover.e2e

import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.PayCycle
import app.leftover.domain.Payday
import app.leftover.ui.Routes
import app.leftover.ui.UiFormat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Payday changes from its row in Settings, on a sheet that only counts once it's saved. */
@RunWith(AndroidJUnit4::class)
class PaydaySheetJourneyTest : JourneyBase() {
    private fun payday() = runBlocking { app.settings.settings.first().paydayDay }

    @Test fun paydayChangesOnlyWhenSaved() {
        launchHome()
        val before = payday()
        withViewModel { it.requestRoute(Routes.SETTINGS) }
        waitForText("Preferences")
        compose.onNodeWithText("Payday").performScrollTo().performClick()
        waitForText("When does your month start?")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("25th").performClick()
        compose.onNodeWithText("Save").assertIsEnabled()
        assertEquals(before, payday())
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()
        compose.waitUntil(10_000) { payday() == 25 }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("When does your month start?").fetchSemanticsNodes().isEmpty() }
        waitForText("25th")
    }
}

/** In its own class, so it starts in a fresh process like every journey. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LastWorkingDayJourneyTest : JourneyBase() {
    private fun payday() = runBlocking { app.settings.settings.first().paydayDay }

    /** Nobody has to know which date that is: the sheet names the next one, and Settings keeps the choice by name. */
    @Test fun theLastWorkingDayIsWorkedOutForYou() {
        launchHome()
        withViewModel { it.requestRoute(Routes.SETTINGS) }
        waitForText("Preferences")
        compose.onNodeWithText("Payday").performScrollTo().performClick()
        waitForText("When does your month start?")
        compose.onNodeWithText("Last working day").performScrollTo().performClick()
        val next = PayCycle.forPayday(Payday.LAST_WORKING, LocalDate.now()).nextPayday
        waitForText(UiFormat.weekdayDate(next), substring = true)
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.waitForIdle()
        compose.waitUntil(10_000) { payday() == Payday.LAST_WORKING }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("When does your month start?").fetchSemanticsNodes().isEmpty() }
        waitForText("Last working day")
    }
}
