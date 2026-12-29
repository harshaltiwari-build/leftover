package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.Buddy
import app.leftover.domain.Scene
import app.leftover.domain.TipPage
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Settings: choose who keeps you company and where, have nobody, and ask for the tour and tips again. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CharactersJourneyTest : JourneyBase() {
    private fun settings() = runBlocking { app.settings.settings.first() }

    @Test fun chooseSwitchOffAndReplay() {
        // Someone who set the app up before the tips existed isn't stopped by them.
        assertEquals(emptySet<String>(), settings().tipsLeft)
        launchHome()
        withViewModel { it.requestRoute(Routes.SETTINGS) }
        waitForText("Characters")
        navigate { compose.onNodeWithText("Characters").performScrollTo().performClick() }
        waitForText("A bright little coin who counts every rupee.")
        Buddy.entries.forEach { compose.onNodeWithContentDescription("${it.label}. ${it.about}").assertExists() }
        compose.onNodeWithContentDescription("Kulfi.", substring = true).performScrollTo().performClick()
        until { settings().company.buddy == Buddy.KULFI }

        compose.onNodeWithText("Where they show").performScrollTo().performClick()
        waitForText("Around the app")
        assertEquals(Buddy.GHADI, settings().company.at(Scene.BILLS))
        compose.onNodeWithText("Let the others help").performScrollTo().performClick()
        until { settings().company.at(Scene.BILLS) == Buddy.KULFI }
        compose.onNodeWithText("Around the app").performScrollTo().performClick()
        until { !settings().company.onEmptyPages }
        assertEquals(null, settings().company.keeping)
        assertEquals(Buddy.KULFI, settings().company.peeking)

        compose.onNode(androidx.compose.ui.test.hasText("Characters") and androidx.compose.ui.test.isSelectable()).performClick()
        waitForText("Go without a character")
        compose.onNodeWithText("Go without a character").performScrollTo().performClick()
        until { settings().company.buddy == null }

        pressBack()
        waitForText("How Leftover works")
        navigate { compose.onNodeWithText("How Leftover works").performScrollTo().performClick() }
        waitForText("Know what's really left")
        navigate { compose.onNodeWithText("Skip").performClick() }
        waitForText(TipPage.TODAY.tips.first().title)
        navigate { compose.onNodeWithText("Skip").performClick() }
        until { settings().tipsLeft == TipPage.all - TipPage.TODAY.name }
    }
}
