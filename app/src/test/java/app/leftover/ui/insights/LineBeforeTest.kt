package app.leftover.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

/** The report line on its way from one range of dates to the next. */
class LineBeforeTest {
    private val flat = listOf(Offset(0f, 0f), Offset(1f, 0f))
    private val peak = listOf(Offset(0.25f, 0f), Offset(0.5f, 1f), Offset(0.75f, 0.5f))

    @Test fun `height follows the line between its points and stays level past its ends`() {
        assertEquals(0f, heightOf(peak, 0f), 0.001f)
        assertEquals(0.5f, heightOf(peak, 0.375f), 0.001f)
        assertEquals(1f, heightOf(peak, 0.5f), 0.001f)
        assertEquals(0.75f, heightOf(peak, 0.625f), 0.001f)
        assertEquals(0.5f, heightOf(peak, 1f), 0.001f)
        assertEquals(0f, heightOf(emptyList(), 0.5f), 0.001f)
        assertEquals(0.4f, heightOf(listOf(Offset(0.5f, 0.4f)), 0.9f), 0.001f)
    }

    @Test fun `starts as the old line, ends as the new one, and is halfway in between`() {
        assertEquals(0f, Reshaping(flat, peak, Animatable(0f)).heightAt(0.5f), 0.001f)
        assertEquals(0.5f, Reshaping(flat, peak, Animatable(0.5f)).heightAt(0.5f), 0.001f)
        assertEquals(1f, Reshaping(flat, peak, Animatable(1f)).heightAt(0.5f), 0.001f)
    }

    @Test fun `bends where either line bends on the way, and only where the new one does at the end`() {
        val old = listOf(Offset(0f, 0f), Offset(0.6f, 1f), Offset(1f, 1f))
        assertEquals(listOf(0.25f, 0.5f, 0.6f, 0.75f), Reshaping(old, peak, Animatable(0.5f)).stops(0.25f, 0.75f))
        assertEquals(listOf(0.25f, 0.5f, 0.75f), Reshaping(old, peak, Animatable(1f)).stops(0.25f, 0.75f))
    }
}
