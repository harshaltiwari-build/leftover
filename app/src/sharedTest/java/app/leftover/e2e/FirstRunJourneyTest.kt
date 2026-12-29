package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.Buddy
import app.leftover.domain.TipPage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** First run from the welcome page: the tour, a name and a character, the setup, then each page explains itself once. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FirstRunJourneyTest : JourneyBase() {
    private fun settings() = runBlocking { app.settings.settings.first() }

    @Test fun theTourTheCharacterAndTheTips() {
        runBlocking { app.repository.deleteEverything() }
        launchApp()
        waitForText("Get started")
        navigate { compose.onNodeWithText("Get started").performClick() }
        listOf("Know what's really left", "Add it in seconds", "Nothing sneaks up on you", "Split without the chasing").forEach {
            waitForText(it)
            navigate { compose.onNodeWithText("Next").performClick() }
        }
        waitForText("It stays on this phone")
        // Back goes one page back, not out of the tour.
        pressBack()
        compose.mainClock.advanceTimeBy(1_000)
        waitForText("Split without the chasing")
        navigate { compose.onNodeWithText("Next").performClick() }
        waitForText("Let's set it up")
        navigate { compose.onNodeWithText("Let's set it up").performClick() }

        waitForText("Who keeps you company?")
        compose.onNode(hasSetTextAction() and hasContentDescription("Your name, if you like")).performScrollTo().performTextInput("Ravi")
        compose.onNodeWithContentDescription("Samosa.", substring = true).performScrollTo().performClick()
        until { settings().company.buddy == Buddy.SAMOSA }
        navigate { compose.onNodeWithText("Continue").performClick() }
        waitForText("What did you last spend on?")
        navigate { compose.onNodeWithText("Skip").performClick() }
        waitForText("What's your money rhythm?")
        compose.onNodeWithText("1st").performScrollTo().performClick()
        navigate { compose.onNodeWithText("Continue").performClick() }
        waitForText("Two quick numbers")
        navigate { compose.onNodeWithText("Later").performClick() }
        waitForText("You're set, Ravi.")
        navigate { compose.onNodeWithText("Go to home").performClick() }

        TipPage.TODAY.tips.forEachIndexed { i, tip ->
            waitForText(tip.title)
            navigate { compose.onNodeWithText(if (i == TipPage.TODAY.tips.lastIndex) "Got it" else "Next").performClick() }
        }
        until { TipPage.TODAY.name !in settings().tipsLeft }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Your profile"), 10_000)

        // The next page explains itself on the first visit only.
        navigate { tab("Plan").performClick() }
        waitForText("What's coming")
        navigate { compose.onNodeWithText("Got it").performClick() }
        until { TipPage.PLAN.name !in settings().tipsLeft }
        navigate { tab("Today").performClick() }
        navigate { tab("Plan").performClick() }
        compose.onAllNodesWithText("What's coming").assertCountEquals(0)

        assertEquals("Ravi", settings().name)
        assertEquals(true, settings().company.asPicture)
    }
}
