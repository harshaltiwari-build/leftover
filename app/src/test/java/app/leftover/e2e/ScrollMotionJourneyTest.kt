package app.leftover.e2e

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** What waits to be scrolled to has to be there once it is, and a page's name has to be there once its head has gone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScrollMotionJourneyTest : JourneyBase() {
    /** Whether the words are really drawn: a node can be on screen and still be see-through. */
    private fun SemanticsNodeInteraction.assertDrawn(what: String) {
        val picture = captureToImage().asAndroidBitmap()
        val light = (0 until picture.width).flatMap { x -> (0 until picture.height).map { y -> android.graphics.Color.luminance(picture.getPixel(x, y)) } }
        assertTrue("$what isn't drawn: ${light.min()} to ${light.max()}", light.max() - light.min() > 0.4f)
    }

    private fun settle() { compose.mainClock.advanceTimeBy(1_200); compose.waitForIdle() }

    @Test fun sectionsAndNamesShowOnceScrolledTo() {
        runBlocking {
            val repo = app.repository; val s = repo.snapshot.first()
            repo.importTransactions((0 until 4).map { i ->
                TransactionEntity(type = TxType.EXPENSE, amount = rupees(100L + i), accountId = s.accounts.first().id, categoryId = s.categories.first { it.name == "Transport" }.id, merchant = "Uber $i", occurredAt = System.currentTimeMillis() - i * 3_600_000L, source = TxSource.IMPORT)
            }, "a.csv")
        }
        launchHome()
        withViewModel { it.requestRoute(Routes.REPORTS) }
        waitForText("Where it went", substring = true)
        settle()
        for (section in listOf("Where it went", "Last 7 days", "Biggest spends")) {
            compose.onNodeWithText(section).performScrollTo(); settle()
            compose.onNodeWithText(section).assertDrawn(section)
        }
        withViewModel { it.requestRoute(Routes.SETTINGS) }
        waitForText("Preferences", substring = true)
        settle()
        compose.onNodeWithText("Settings").assertDrawn("The large title")
        compose.onAllNodes(isRoot()).onLast().performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.3f, durationMillis = 600) }
        settle()
        val root = compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        // The strip beside the back arrow, where the small title lands.
        val density = app.resources.displayMetrics.density
        val strip = (0 until (110 * density).toInt()).flatMap { x -> (0 until (30 * density).toInt()).map { y -> android.graphics.Color.luminance(root.getPixel((66 * density).toInt() + x, (20 * density).toInt() + y)) } }
        assertTrue("The small title isn't beside the arrow", strip.max() - strip.min() > 0.4f)
    }
}
