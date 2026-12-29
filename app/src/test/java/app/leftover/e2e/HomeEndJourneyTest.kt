package app.leftover.e2e

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Today on a tall phone, scrolled as far as it goes: the big amount always folds into the small one at the top, and a page with
 * little on it ends with someone asleep, not with half a screen of nothing.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w432dp-h960dp-xhdpi")
class HomeEndJourneyTest : JourneyBase() {
    private fun settle() { compose.mainClock.advanceTimeBy(1_500); compose.waitForIdle() }
    private fun shot(name: String) = System.getenv("LEFTOVER_END")?.let { folder -> File(folder, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
    private fun swipe(from: Float, to: Float, millis: Long) { compose.onAllNodes(isRoot()).onLast().performTouchInput { swipeUp(startY = height * from, endY = height * to, durationMillis = millis) }; settle() }
    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y / app.resources.displayMetrics.density

    private fun folds(name: String) {
        settle(); shot("$name-top")
        val rest = top("Recent entries")
        // Let go early and it goes back; past the middle and it finishes.
        swipe(0.5f, 0.47f, 600); assertEquals("$name: a nudge doesn't go back", rest, top("Recent entries"), 1f)
        swipe(0.6f, 0.45f, 900); shot("$name-end")
        val folded = top("Recent entries")
        assertTrue("$name: the head only moved ${rest - folded} dp", rest - folded > 100f)
        val shown = compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        val density = app.resources.displayMetrics.density
        // The small amount sits on the ink at the very top.
        val strip = (0 until (120 * density).toInt() step 2).flatMap { x -> (0 until (46 * density).toInt() step 2).map { y -> android.graphics.Color.luminance(shown.getPixel((20 * density).toInt() + x, y)) } }
        assertTrue("$name: no small amount at the top", strip.max() - strip.min() > 0.5f)
        swipe(0.7f, 0.2f, 300)
    }

    @Test fun theAmountFoldsHoweverLittleIsOnThePage() {
        launchHome()
        folds("none")
        compose.onAllNodes(isRoot()).onLast().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.8f, durationMillis = 300) }; settle()
        listOf("Zomato" to 700L, "Coffee" to 50L, "Uber" to 120L, "Chai" to 20L).forEach { (name, amount) -> seedExpense(name, amount) }
        waitForText("Chai", substring = true)
        folds("few")
    }
}
