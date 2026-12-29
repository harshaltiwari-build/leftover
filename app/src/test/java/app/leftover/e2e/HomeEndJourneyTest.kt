package app.leftover.e2e

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Today with little on it, scrolled as far as it goes on a tall phone: its last part ends just over the bar, not with half a page of nothing under it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w432dp-h960dp-xhdpi")
class HomeEndJourneyTest : JourneyBase() {
    private fun settle() { compose.mainClock.advanceTimeBy(1_500); compose.waitForIdle() }
    private fun shot(name: String) = System.getenv("LEFTOVER_END")?.let { folder -> File(folder, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }

    private fun end(name: String) {
        settle(); shot("$name-top")
        repeat(3) { compose.onAllNodes(isRoot()).onLast().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f, durationMillis = 300) }; settle() }
        shot("$name-end")
        val page = compose.onAllNodes(isRoot()).onLast().fetchSemanticsNode().boundsInRoot
        val last = compose.onNodeWithText("Day by day").fetchSemanticsNode().boundsInRoot
        val density = app.resources.displayMetrics.density
        val under = (page.bottom - last.bottom) / density
        // Either everything fits and it hasn't moved, or it ends over the bar.
        val moved = compose.onAllNodesWithContentDescription("Your profile").fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top?.let { it / density < 5f } ?: true
        assertTrue("$name: $under dp of nothing under the page", !moved || under < 190f)
    }

    @Test fun aShortPageStopsWhereItEnds() {
        launchHome()
        end("none")
        listOf("Zomato" to 700L, "Coffee" to 50L, "Uber" to 120L, "Chai" to 20L).forEach { (name, amount) -> seedExpense(name, amount) }
        waitForText("Chai", substring = true)
        end("few")
    }
}
