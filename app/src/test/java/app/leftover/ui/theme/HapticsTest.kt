package app.leftover.ui.theme

import android.view.HapticFeedbackConstants
import org.junit.Assert.assertEquals
import org.junit.Test

class HapticsTest {
    @Test fun newPhonesGetTheGentleTicks() {
        assertEquals(HapticFeedbackConstants.SEGMENT_TICK, Buzz.TICK.constant(34))
        assertEquals(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK, Buzz.PASS.constant(35))
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, Buzz.CLICK.constant(35))
        assertEquals(HapticFeedbackConstants.CONFIRM, Buzz.DONE.constant(30))
    }

    @Test fun olderPhonesOnlyGetOnesTheyKnow() {
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, Buzz.TICK.constant(33))
        assertEquals(HapticFeedbackConstants.TEXT_HANDLE_MOVE, Buzz.PASS.constant(33))
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, Buzz.PASS.constant(26))
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, Buzz.DONE.constant(29))
    }
}
