package app.leftover.e2e

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.BillEntity
import app.leftover.ui.Routes
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Money, Plan and People share Today's layout, so they can't end in half a screen of nothing either. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w432dp-h960dp-xhdpi")
class PagesEndJourneyTest : JourneyBase() {
    private fun settle() { compose.mainClock.advanceTimeBy(1_500); compose.waitForIdle() }
    private fun shot(name: String) = System.getenv("LEFTOVER_END")?.let { folder -> File(folder, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }

    /** Scrolled as far as it goes, a page has its last words near the bar, or it fits and hasn't moved. */
    private fun endOf(name: String) {
        val density = app.resources.displayMetrics.density
        fun words() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and !hasAnyAncestor(isSelectable()) and !isSelectable()).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString() to it.boundsInRoot }.filter { it.second.height > 0f }
        settle(); shot("$name-top"); val before = words()
        repeat(4) { compose.onAllNodes(isRoot()).onLast().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f, durationMillis = 300) }; settle() }
        shot("$name-end"); val after = words()
        val page = compose.onAllNodes(isRoot()).onLast().fetchSemanticsNode().boundsInRoot
        val under = (page.bottom - after.maxOf { it.second.bottom }) / density
        val still = before == after
        assertTrue("$name: $under dp of nothing under the page", still || under < 260f)
    }

    @Test fun theOtherMainPagesStopWhereTheyEnd() {
        listOf("Zomato" to 700L, "Coffee" to 50L, "Uber" to 120L).forEach { (name, amount) -> seedExpense(name, amount) }
        launchHome()
        waitForText("Zomato", substring = true)
        for ((name, route) in listOf("money" to Routes.ACTIVITY, "plan" to Routes.PLAN, "people" to Routes.SPLIT)) {
            withViewModel { it.requestRoute(route) }
            endOf(name)
        }
    }
}

/** Once a page's head has folded away, the arrow in the small copy still goes back, wherever on it the tap lands. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w432dp-h960dp-xhdpi")
class FoldedBackJourneyTest : JourneyBase() {
    @Test fun theFoldedArrowGoesBack() {
        listOf("Netflix", "Spotify").forEach { runBlocking { app.repository.saveBill(BillEntity(name = it, amount = 100_00, dueDay = 5, icon = "play")) } }
        launchHome()
        withViewModel { it.requestRoute(Routes.BILLS) }
        waitForText("Before payday")
        val page = { compose.onAllNodes(isRoot()).onLast() }
        repeat(2) { page().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f, durationMillis = 300) }; compose.mainClock.advanceTimeBy(1_500); compose.waitForIdle() }
        val dp = app.resources.displayMetrics.density
        // Low on the bar, under the arrow itself.
        page().performTouchInput { down(androidx.compose.ui.geometry.Offset(34 * dp, 35 * dp)); up() }
        waitForText("Categories")
    }
}
