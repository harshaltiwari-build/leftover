package app.leftover.ui.components

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.Brands
import app.leftover.ui.theme.LeftoverTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

/** With the brands' own apps on the phone, a tile shows its own app's icon, also after the list above it changes. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InstalledLogosTest {
    @get:Rule val compose = createComposeRule()

    private fun colorOf(tag: String): Int = compose.onNodeWithTag(tag).captureToImage().asAndroidBitmap().let { it.getPixel(it.width / 2, it.height / 2) }

    @Test fun `a logo never stays behind for the next brand in the list`() {
        val icons = mapOf("netflix" to Color.RED, "spotify" to Color.GREEN, "youtube" to Color.BLUE)
        val packages = shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>().packageManager)
        icons.forEach { (key, color) ->
            val app = Brands.of(key).app!!
            packages.installPackage(android.content.pm.PackageInfo().apply { packageName = app; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = app } })
            packages.setApplicationIcon(app, ColorDrawable(color))
        }
        var shown by mutableStateOf(listOf("netflix", "spotify", "youtube"))
        compose.setContent { LeftoverTheme { Column { shown.forEachIndexed { i, key -> BrandTile(Brands.of(key), Modifier.testTag("tile$i"), 60.dp) } } } }
        fun check() = shown.forEachIndexed { i, key -> compose.waitUntil(5_000) { colorOf("tile$i") == icons[key] }; assertEquals(key, icons[key], colorOf("tile$i")) }
        check()
        // Netflix was added as a bill, so it leaves the suggestions and the others move up.
        compose.runOnIdle { shown = listOf("spotify", "youtube") }
        check()
        compose.runOnIdle { shown = listOf("youtube", "netflix", "spotify") }
        check()
    }
}
