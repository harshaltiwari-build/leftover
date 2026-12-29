package app.leftover.e2e

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.ui.Routes
import org.junit.Test
import org.junit.runner.RunWith

/** A page can close under a finger that's still dragging it: a reminder is opened, or the lock comes up. */
@RunWith(AndroidJUnit4::class)
class HeldPageJourneyTest : JourneyBase() {
    private fun hold(way: Float) = compose.onAllNodes(isRoot()).onLast().performTouchInput { down(center); repeat(12) { moveBy(Offset(0f, way)) } }
    private fun letGo() = compose.onAllNodes(isRoot()).onLast().performTouchInput { cancel() }

    @Test fun aPageClosesWhileItIsBeingPulled() {
        launchHome()
        hold(40f)
        withViewModel { it.requestRoute(Routes.RHYTHM) }
        waitForText("Payday and income")
        letGo()
        hold(-40f)
        withViewModel { it.requestRoute(Routes.ACTIVITY) }
        waitForText("Spent this cycle", substring = true)
        letGo()
        hold(40f)
        withViewModel { it.requestRoute(Routes.HOME) }
        waitForText("until payday", substring = true)
        letGo()
    }

    /** The whole app goes away with the finger still down. Closing it is the check. */
    @Test fun theAppClosesWhileAPageIsBeingPulled() {
        launchHome()
        hold(40f)
    }

    @Test fun theAppClosesWhileAPlainPageIsBeingPulled() {
        launchHome()
        withViewModel { it.requestRoute(Routes.SETTINGS) }
        waitForText("Preferences")
        hold(-40f)
    }
}
