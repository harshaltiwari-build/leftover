package app.leftover.e2e

import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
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

        // The open tab is a wide bubble with its name; the other three are icons of equal width, all before Add.
        val tabs = listOf("Today", "Activity", "Plan", "You").map { label ->
            compose.onAllNodes(hasText(label) and isSelectable(), useUnmergedTree = false).fetchSemanticsNodes().single().boundsInWindow
        }
        val others = tabs.drop(1).map { it.width }
        assertTrue("icon tabs differ: $others", others.max() - others.min() < 2f)
        assertTrue("tabs overlap Add", tabs.all { it.right <= drawn.left })
    }
}
