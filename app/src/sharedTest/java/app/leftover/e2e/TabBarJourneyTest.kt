package app.leftover.e2e

import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Found on the phone: the raised Add button was cut flat by the bar, and the tabs sat unevenly around it. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class TabBarJourneyTest : JourneyBase() {
    @Test fun addButtonIsWholeAndTabsAreEven() {
        launchHome()
        val add = compose.onNodeWithContentDescription("Add an expense").fetchSemanticsNode()
        val drawn = add.layoutInfo.coordinates.boundsInWindow()
        // Nothing clips it: what's drawn is the whole button.
        assertEquals("Add button is clipped: $drawn vs ${add.size}", add.size.height.toFloat(), drawn.height, 1f)

        // Add and voice are one pair: the same size, level, a sliver apart, and in the middle of the page.
        val voice = compose.onNodeWithContentDescription("Add by voice").fetchSemanticsNode().boundsInWindow
        val page = compose.onRoot().fetchSemanticsNode().boundsInWindow
        assertEquals("the pair differs in size", drawn.width, voice.width, 1f)
        assertEquals("the pair isn't level", drawn.top, voice.top, 1f)
        assertTrue("the pair isn't side by side: $drawn $voice", voice.left > drawn.right && voice.left - drawn.right < drawn.width / 4)
        assertEquals("the pair isn't in the middle", (page.left + page.right) / 2, (drawn.left + voice.right) / 2, 2f)

        // Four named tabs of equal width, two on each side of the pair.
        val names = listOf("Today", "Money", "Plan", "People")
        val tabs = names.map { tab(it).fetchSemanticsNode().boundsInWindow }
        val widths = tabs.map { it.width }
        assertTrue("tabs differ: $widths", widths.max() - widths.min() < 2f)
        assertTrue("tabs overlap the pair", tabs.take(2).all { it.right <= drawn.left + 1f } && tabs.drop(2).all { it.left >= voice.right - 1f })
        names.forEach { tab(it).assertIsDisplayed() }

        // The bar floats clear of the edges.
        assertTrue("the bar touches the edge", tabs.first().left > page.left && tabs.last().bottom < page.bottom)
    }
}

/** The voice half of the pair goes straight to Say it. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class VoiceButtonJourneyTest : JourneyBase() {
    @Test fun voiceButtonOpensSayIt() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add by voice").performClick() }
        waitForText("Or type an entry")
        compose.onNodeWithText("Add a note, like lunch with Riya").assertDoesNotExist()
    }
}

/** Holding Add goes straight to Say it; a tap still opens the keypad. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HoldAddJourneyTest : JourneyBase() {
    @Test fun holdingAddOpensSayIt() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performTouchInput { longClick() } }
        waitForText("Or type an entry")
        compose.onNodeWithText("Add a note, like lunch with Riya").assertDoesNotExist()
    }
}

/** All opens the categories; Eating out opens its places; one tap on Zomato fills in the name and the category. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class UsualSpotJourneyTest : JourneyBase() {
    @Test fun aSpotFillsNameAndCategory() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithText("Zomato").assertDoesNotExist()
        // With an amount and no category, the button leads to the picker too.
        compose.onNodeWithText("Pick a category").performClick()
        waitForText("What was it for?")
        compose.onAllNodesWithText("Eating out").onLast().performScrollTo().performClick()
        waitForText("Just Eating out")
        compose.onNodeWithText("Zomato").performScrollTo().performClick()
        waitForText("Save ₹5 · Eating out")
        navigate { compose.onNodeWithText("Save ₹5 · Eating out").performClick() }
        waitForText("Zomato")
    }
}

/** Each feature is under the tab that answers its question. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FeaturesByTabJourneyTest : JourneyBase() {
    @Test fun featuresAreUnderTheirTab() {
        launchHome()
        waitForText("Can I afford this?")
        compose.onNodeWithText("Can I afford this?").performScrollTo().assertIsDisplayed()
        // The last thing on Home: scrolled all the way, or the floating bar is over it.
        repeat(3) { compose.onRoot().performTouchInput { swipeUp() }; compose.mainClock.advanceTimeBy(1_000) }
        navigate { compose.onNodeWithText("Day by day").performClick() }
        waitForText("Until payday")
        navigate { compose.onNodeWithContentDescription("Back").performClick() }
        navigate { tab("Money").performClick() }
        waitForText("Trips")
        navigate { compose.onNodeWithText("Reports").performClick() }
        waitForText("Reports")
        navigate { compose.onNodeWithContentDescription("Back").performClick() }
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        compose.onNodeWithText("Statement").assertDoesNotExist()
        // The other ways to add are behind the keypad, one tap away.
        compose.onNodeWithContentDescription("More options").performClick()
        waitForText("Statement")
        listOf("Say it", "Screenshot", "Statement", "New trip").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("Back to the keypad").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Statement").assertDoesNotExist()
    }
}
