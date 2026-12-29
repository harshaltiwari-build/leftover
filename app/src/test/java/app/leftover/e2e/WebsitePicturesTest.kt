package app.leftover.e2e

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The website's pictures, drawn on a computer. Skipped unless LEFTOVER_SHOTS names a folder to put them in. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h853dp-xxhdpi")
class WebsitePicturesTest : WebsiteScreenshots() {
    private val folder: String? = System.getenv("LEFTOVER_SHOTS")
    override val wanted get() = folder != null

    override fun shot(name: String) {
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        // A sheet is its own window, drawn over the page behind it.
        val roots = compose.onAllNodes(isRoot())
        val windows = List(roots.fetchSemanticsNodes().size) { roots[it].captureToImage().asAndroidBitmap() }
        val picture = windows.first().copy(Bitmap.Config.ARGB_8888, true)
        windows.drop(1).forEach { Canvas(picture).drawBitmap(it, 0f, (picture.height - it.height).toFloat(), null) }
        File(folder!!, "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
