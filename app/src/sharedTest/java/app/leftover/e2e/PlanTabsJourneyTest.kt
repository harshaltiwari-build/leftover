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
        navigate { tab("Plan").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Bills and EMIs"), 10_000)
        val screen = compose.onAllNodes(isRoot()).fetchSemanticsNodes().first().boundsInWindow
        listOf("Categories", "Bills and EMIs", "Goals").forEach { label ->
            compose.onNodeWithText(label).performScrollTo()
            val b = compose.onNodeWithText(label).fetchSemanticsNode().boundsInWindow
            assertTrue("$label at $b is cut off (screen $screen)", b.left >= screen.left && b.right <= screen.right && b.width > 0)
        }
        navigate { compose.onNodeWithText("All bills").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) }
        // The full list is called Recurring; "Bills and EMIs" is only its name on Plan.
        compose.waitUntilAtLeastOneExists(hasText("Recurring"), 10_000)
        navigate { compose.onNodeWithContentDescription("Back").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("All goals"), 10_000)
    }

    /** Found on the phone: the phone's own Back jumped from Bills or Goals to Home, while the arrow went to Plan. */
    @Test fun phoneBackFromAFullListReturnsToPlan() {
        launchHome()
        navigate { tab("Plan").performClick() }
        listOf("All bills", "All goals").forEach { link ->
            compose.waitUntilAtLeastOneExists(hasText(link), 10_000)
            navigate { compose.onNodeWithText(link).performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) }
            compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasContentDescription("Back"), 10_000)
            navigate { pressBack() }
            compose.waitUntilAtLeastOneExists(hasText("All goals"), 10_000)
        }
    }
}
