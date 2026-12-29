package app.leftover.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
import app.leftover.ui.theme.rememberReduceMotion
import kotlin.math.roundToInt

private val DEEPEST = 84.dp
private val TALL = 92.dp

/** How far a page has been pulled down past its top. The pull gets heavier the further it goes, and springs back when let go. */
class Peek(private val deepest: Float) : NestedScrollConnection {
    var pulled by mutableFloatStateOf(0f)
        private set
    val share: Float get() = (pulled / deepest).coerceIn(0f, 1f)

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (pulled <= 0f || available.y >= 0f) return Offset.Zero
        val taken = available.y.coerceAtLeast(-pulled)
        pulled += taken
        return Offset(0f, taken)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
        pulled = (pulled + available.y * 0.55f * (1f - share)).coerceAtMost(deepest)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (pulled <= 0f) return Velocity.Zero
        Animatable(pulled).animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 320f)) { pulled = value.coerceAtLeast(0f) }
        return available
    }
}

@Composable
fun rememberPeek(): Peek {
    val deepest = with(LocalDensity.current) { DEEPEST.toPx() }
    return remember(deepest) { Peek(deepest) }
}

/** The room a pull opens above the sheet, and the character that looks over its edge. It's only for fun, so a screen reader skips it. */
@Composable
fun PeekRoom(peek: Peek) {
    val still = rememberReduceMotion()
    val buddy = LocalBuddy.current.peeking
    Box(
        Modifier.fillMaxWidth().layout { measurable, limits ->
            val high = peek.pulled.roundToInt()
            val placed = measurable.measure(limits.copy(minHeight = high, maxHeight = high))
            layout(placed.width, high) { placed.place(0, 0) }
        }.clipToBounds().clearAndSetSemantics {},
    ) {
        if (still || buddy == null || peek.pulled <= 0f) return@Box
        // Half asleep until it has come up far enough to see you.
        val awake by remember(peek) { derivedStateOf { peek.share > 0.55f } }
        BuddyView(
            buddy, TALL, Modifier.align(Alignment.BottomEnd).padding(end = 28.dp).offset { IntOffset(0, (TALL.toPx() * (1.1f - peek.share)).roundToInt()) }.requiredSize(TALL),
            if (awake) Mood.HAPPY else Mood.CALM, shadow = false,
        )
    }
}
