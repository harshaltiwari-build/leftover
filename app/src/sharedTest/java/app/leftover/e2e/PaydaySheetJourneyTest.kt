package app.leftover.e2e

import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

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
        waitForText("When does your cycle start?")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("25th").performClick()
        compose.onNodeWithText("Save").assertIsEnabled()
        assertEquals(before, payday())
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()
        compose.waitUntil(10_000) { payday() == 25 }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("When does your cycle start?").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("25th").assertExists()
    }
}
