package app.leftover.ui.components

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.Scene
import app.leftover.ui.theme.LeftoverTheme
import app.leftover.ui.theme.Type
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The character in the corner of a page goes up with it as you scroll, as far as you scroll, and doesn't wait in the corner. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CharacterScrollsTest {
    @get:Rule val compose = createComposeRule()

    /** The first and last row with the character on it. Nothing else is drawn in that strip above the sheet, whose top is where the page's own colour starts. */
    private fun rows(): IntRange? {
        val picture: Bitmap = compose.onNodeWithTag("page").captureToImage().asAndroidBitmap()
        val density = picture.width / 320f
        val x = (320 - 20 - 31) * density
        val ink = picture.getPixel((picture.width * 0.6f).toInt(), 2)
        // Its red shows on neither the ink nor the sheet.
        val on = (0 until picture.height).filter { y -> (-8..8).any { dx -> picture.getPixel((x + dx * density).toInt(), y).let { p -> p != ink && android.graphics.Color.red(p) > android.graphics.Color.green(p) + 60 } } }
        return if (on.isEmpty()) null else on.first()..on.last()
    }

    @Test fun `it goes up exactly as far as the page`() {
        // Standing still, so only the scroll moves it.
        Settings.Global.putFloat(ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val scroll = ScrollState(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            LeftoverTheme {
                Box(Modifier.size(320.dp, 600.dp).testTag("page")) {
                        InkPage(
                            scroll = scroll, pinned = { Text("Small", style = Type.small) },
                            head = {
                                Row(Modifier.fillMaxWidth()) { Spacer(Modifier.weight(1f)); TitleBuddy(Scene.MONEY) }
                                Spacer(Modifier.width(1.dp).height(140.dp))
                            },
                        ) { Spacer(Modifier.fillMaxWidth().height(1_500.dp)) }
                    }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        val start = rows(); assertNotNull("the red book is there to begin with", start)
        for (by in listOf(8, 16, 24)) {
            compose.runOnIdle { runBlocking { scroll.scrollBy(by - scroll.value.toFloat()) } }
            compose.mainClock.advanceTimeByFrame(); compose.mainClock.advanceTimeByFrame()
            assertEquals("scrolled $by", start!!.last - by, rows()!!.last)
        }
        compose.runOnIdle { runBlocking { scroll.scrollBy(600f) } }
        compose.mainClock.advanceTimeBy(500)
        assertNull("it has gone with the page", rows())
        assertTrue(scroll.value > 500)
    }
}
