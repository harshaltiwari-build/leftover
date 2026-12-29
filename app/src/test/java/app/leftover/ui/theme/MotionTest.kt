package app.leftover.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Charts and lists finish what they start, and nothing moves when motion is reduced. */
class MotionTest {
    @Test fun `every bar in a chart starts empty and ends full, first to last`() {
        for (count in listOf(1, 3, 12)) for (i in 0 until count) {
            assertEquals(0f, Motion.barProgress(0f, i, count))
            assertEquals(1f, Motion.barProgress(1f, i, count))
        }
        assertTrue(Motion.barProgress(0.3f, 0, 6) > Motion.barProgress(0.3f, 5, 6))
    }

    @Test fun `a long list isn't kept waiting`() {
        assertEquals(0, Motion.staggerMs(0))
        assertEquals(Motion.staggerMs(8), Motion.staggerMs(200))
    }

    @Test fun `reduce motion means no animation`() {
        assertEquals(0, Motion.durationMs(reduce = true))
        assertTrue(Motion.durationMs(reduce = false) in 300..900)
    }
}
