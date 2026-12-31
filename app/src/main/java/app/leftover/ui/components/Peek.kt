package app.leftover.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.leftover.domain.Mood
import app.leftover.domain.Scene
import app.leftover.ui.theme.Buzz
import app.leftover.ui.theme.rememberHaptics
import app.leftover.ui.theme.rememberReduceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val DEEPEST = 136.dp
private val TALL = 120.dp
private const val AWAKE = 0.34f

/** Where the character waits after you let go, and for how long. */
private const val STAYS_AT = 0.8f
private const val STAYS_MS = 700L

/** Up with a small bounce, and down slowly. Each ends within a pixel, or the wait would be longer than it says. */
private val UP = spring(dampingRatio = 0.62f, stiffness = 180f, visibilityThreshold = 1f)
private val DOWN = spring(dampingRatio = 1f, stiffness = 190f, visibilityThreshold = 1f)

/** How far a page has been pulled down past its top. It follows the finger at first, gets heavier the further it goes, and sinks back when let go. */
class Peek(private val deepest: Float, private val scope: CoroutineScope, private val onBuzz: (Buzz) -> Unit = {}) : NestedScrollConnection {
    var pulled by mutableFloatStateOf(0f)
        private set

    /** Pulled far enough for the character to see you. */
    val awake: Boolean get() = share > AWAKE
    private var closing: Job? = null
    val share: Float get() = (pulled / deepest).coerceIn(0f, 1f)

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (pulled <= 0f || available.y >= 0f) return Offset.Zero
        closing?.cancel()
        val taken = available.y.coerceAtLeast(-pulled)
        pulled += taken
        return Offset(0f, taken)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
        closing?.cancel()
        val before = awake
        pulled = (pulled + available.y * (1f - share)).coerceAtMost(deepest)
        if (awake && !before) onBuzz(Buzz.CLICK)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (pulled <= 0f) return Velocity.Zero
        val seen = awake
        if (seen) onBuzz(Buzz.TICK)
        // On its own, so the page scrolls again at once if you touch it.
        closing?.cancel()
        closing = scope.launch {
            val at = Animatable(pulled)
            // Someone who came all the way up stays long enough to be seen, even after a quick flick.
            if (seen) { at.animateTo(deepest * STAYS_AT, UP) { pulled = value.coerceIn(0f, deepest) }; delay(STAYS_MS) }
            at.animateTo(0f, DOWN) { pulled = value.coerceAtLeast(0f) }
        }
        return available
    }
}

/** The pull of the page you're on, for the character beside its title. */
val LocalPeek = androidx.compose.runtime.staticCompositionLocalOf<Peek?> { null }

@Composable
fun rememberPeek(): Peek {
    val deepest = with(LocalDensity.current) { DEEPEST.toPx() }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    // Nobody comes up when animations are off or the character is away, so there's nothing to feel either.
    val quiet by rememberUpdatedState(rememberReduceMotion() || LocalBuddy.current.peeking == null)
    return remember(deepest, scope, haptics) { Peek(deepest, scope) { if (!quiet) haptics.play(it) } }
}

/** The room a pull opens above the sheet, and the character that looks over its edge. It's only for fun, so a screen reader skips it. */
@Composable
fun PeekRoom(peek: Peek, scene: Scene? = null) {
    val still = rememberReduceMotion()
    val casting = LocalCasting.current
    val seat = LocalSeat.current
    val buddy = LocalBuddy.current.peekingAt(scene, casting)?.takeIf { seat == null || seat.lets(it) }
    val cue = scene?.let { casting.at(it) }
    Box(
        Modifier.fillMaxWidth().layout { measurable, limits ->
            val high = peek.pulled.roundToInt()
            val placed = measurable.measure(limits.copy(minHeight = high, maxHeight = high))
            layout(placed.width, high) { placed.place(0, 0) }
        }.clipToBounds().clearAndSetSemantics {},
    ) {
        // Asked once as a pull starts and once as it ends, not on every frame of it.
        val open by remember(peek) { derivedStateOf { peek.pulled > 0f } }
        if (still || buddy == null || !open) return@Box
        // Half asleep until it has come up far enough to see you.
        val awake by remember(peek) { derivedStateOf { peek.awake } }
        BuddyView(
            // Its head comes up with the edge of the sheet, and the sheet hides the rest.
            buddy, TALL, Modifier.align(Alignment.TopEnd).padding(end = 28.dp).wrapContentHeight(Alignment.Top, unbounded = true).offset { IntOffset(0, (14.dp.toPx() * (1f - peek.share)).roundToInt()) },
            if (awake) cue?.mood ?: Mood.HAPPY else Mood.CALM, shadow = false, act = if (awake) cue?.act else null,
        )
    }
}
