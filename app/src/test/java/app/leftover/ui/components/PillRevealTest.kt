package app.leftover.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import app.leftover.ui.BarSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Add grows from exactly where its button sits in the tab bar to exactly the whole screen. */
class PillRevealTest {
    private val screen = Size(1080f, 2400f)
    private val density = Density(2.625f)

    @Test fun `it starts as the button, the left half of the pair in the middle`() {
        val r = pillReveal(screen, density, navBar = 60f, progress = 0f)
        assertEquals(BarSize.addSize.value * 2.625f, r.width, 0.5f)
        assertEquals(BarSize.addSize.value * 2.625f, r.height, 0.5f)
        assertEquals((1080f - (BarSize.addSize + BarSize.gap).value * 2.625f) / 2, (r.left + r.right) / 2, 0.5f)
        assertTrue(r.bottom < 2400f - 60f - BarSize.bottom.value * 2.625f)
    }

    @Test fun `it ends as the whole screen, square-cornered`() {
        val r = pillReveal(screen, density, navBar = 60f, progress = 1f)
        assertEquals(listOf(0f, 0f, 1080f, 2400f), listOf(r.left, r.top, r.right, r.bottom))
        assertEquals(0f, r.topLeftCornerRadius.x, 0f)
    }
}
