package app.leftover.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/** What a small buzz means. The phone decides how each one feels, and stays still when its touch feedback is off. */
enum class Buzz {
    /** A key, a tab or a choice. */
    TICK,

    /** One more bar passing under a finger that's dragging: lighter, because many come in a row. */
    PASS,

    /** Something gives way, like a page pulled past its top. */
    CLICK,

    /** It's saved. */
    DONE;

    /** Phones older than the gentle ticks get the nearest one they know. */
    fun constant(sdk: Int = Build.VERSION.SDK_INT): Int = when (this) {
        TICK -> if (sdk >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
        PASS -> if (sdk >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else if (sdk >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else HapticFeedbackConstants.CLOCK_TICK
        CLICK -> HapticFeedbackConstants.VIRTUAL_KEY
        DONE -> if (sdk >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    }
}

class Haptics(private val view: View) {
    fun play(buzz: Buzz) { view.performHapticFeedback(buzz.constant()) }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/** [action] with a tick first, for controls you press many times. */
@Composable
fun ticking(action: () -> Unit): () -> Unit {
    val haptics = rememberHaptics()
    return { haptics.play(Buzz.TICK); action() }
}
