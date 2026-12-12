package app.leftover.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Found on the phone: with icons added, the last Plan section ran off the right edge. All sections must fit. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PlanTabsJourneyTest : JourneyBase() {
    // Plan is one page now: no sub-tabs, every section on the same scroll, each full list a tap away.
    @Test fun allPlanSectionsFitOnScreen() {
        launchHome()
        navigate { compose.onNodeWithText("Plan").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Bills and EMIs"), 10_000)
        val screen = compose.onAllNodes(isRoot()).fetchSemanticsNodes().first().boundsInWindow
        listOf("Bills and EMIs", "Goals", "Can I afford this?").forEach { label ->
            compose.onNodeWithText(label).performScrollTo()
            val b = compose.onNodeWithText(label).fetchSemanticsNode().boundsInWindow
            assertTrue("$label at $b is cut off (screen $screen)", b.left >= screen.left && b.right <= screen.right && b.width > 0)
        }
        navigate { compose.onNodeWithText("All bills").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) }
        compose.waitUntilAtLeastOneExists(hasText("Bills and EMIs"), 10_000)
        navigate { compose.onNodeWithContentDescription("Back").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("All goals"), 10_000)
    }
}
