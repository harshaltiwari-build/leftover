package app.leftover.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * How things move. The headline amount rolls digit by digit to its new value; with Android's "Remove animations" on,
 * nothing moves.
 *
 * Everything else shares one feel: quick off the mark, then a long soft landing ([settle]). Lists arrive one row after
 * another ([rise]), charts draw themselves in ([rememberGrow]), and buttons give a little under the finger ([pressScale]).
 * What's further down a page waits for you to scroll to it ([rememberGrowOnSight], [reveal]), and a page showing something
 * else dims for a moment and comes back ([refreshes]).
 */
object Motion {
    private const val CHANGE_MS = 600

    /** Quick off the mark, then a long soft landing. */
    val settle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    const val ENTER_MS = 420
    const val DRAW_MS = 800

    /** The delay before the [order]th thing in a list arrives. Capped, so a long list isn't kept waiting. */
    fun staggerMs(order: Int): Int = order.coerceIn(0, 8) * 45

    /** How far along bar [index] of [count] is when the whole chart is [progress] drawn: each starts a little after the one before. */
    fun barProgress(progress: Float, index: Int, count: Int): Float {
        if (progress >= 1f) return 1f
        val lag = if (count <= 1) 0f else 0.4f * index / (count - 1)
        return settle.transform(((progress - lag) / 0.6f).coerceIn(0f, 1f))
    }

    fun durationMs(reduce: Boolean): Int = if (reduce) 0 else CHANGE_MS
}

/** True when the phone's animations are switched off (Settings → Accessibility → Remove animations). */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

/** 0 to 1 the first time this appears, and already 1 when you come back to it. Read it while drawing, not while composing. */
@Composable
fun rememberGrow(durationMs: Int = Motion.DRAW_MS, delayMs: Int = 0, easing: Easing = LinearEasing): State<Float> {
    val reduce = rememberReduceMotion()
    var seen by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (seen || reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        seen = true
        if (progress.value < 1f) progress.animateTo(1f, tween(durationMs, delayMs, easing))
    }
    return progress.asState()
}

/** A [rememberGrow] that waits until it has been scrolled into view. Put [modifier] on what grows. */
class OnSight internal constructor(val progress: State<Float>, val modifier: Modifier)

@Composable
fun rememberGrowOnSight(durationMs: Int = Motion.DRAW_MS, easing: Easing = LinearEasing): OnSight {
    val reduce = rememberReduceMotion()
    var seen by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (seen || reduce) 1f else 0f) }
    LaunchedEffect(seen) { if (seen && progress.value < 1f) progress.animateTo(1f, tween(durationMs, easing = easing)) }
    // Once it has been seen there's nothing left to watch for, so scrolling costs nothing more.
    val watch = if (seen || reduce) Modifier else Modifier.onGloballyPositioned { at ->
        val showing = at.boundsInWindow().height
        if (showing > 0f && showing >= minOf(SIGHT_PX, at.size.height.toFloat())) seen = true
    }
    return OnSight(progress.asState(), watch)
}

/** How much of something has to show before it counts as seen. */
private const val SIGHT_PX = 48f

/** Comes up into place the first time it's scrolled to, and stays put after that. */
@Composable
fun Modifier.reveal(): Modifier {
    val shown = rememberGrowOnSight(Motion.ENTER_MS, Motion.settle)
    return then(shown.modifier).graphicsLayer {
        alpha = shown.progress.value
        translationY = (1f - shown.progress.value) * 20.dp.toPx()
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** Dims and comes back whenever [key] changes, so a page filled with something else reads as one change, not a jump. */
@Composable
fun Modifier.refreshes(key: Any?): Modifier {
    val reduce = rememberReduceMotion()
    val back = remember { Animatable(1f) }
    var showing by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (showing == key) return@LaunchedEffect
        back.snapTo(DIMMED)
        showing = key
        back.animateTo(1f, tween(Motion.ENTER_MS, easing = Motion.settle))
    }
    if (reduce) return this
    return graphicsLayer {
        alpha = if (showing == key) back.value else DIMMED
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

private const val DIMMED = 0.3f

/** Comes up into place while fading in. [order] is its place in a list, so rows arrive one after another. */
@Composable
fun Modifier.rise(order: Int = 0): Modifier {
    val shown by rememberGrow(Motion.ENTER_MS, Motion.staggerMs(order), Motion.settle)
    return graphicsLayer {
        alpha = shown
        translationY = (1f - shown) * 16.dp.toPx()
        // Fades each piece rather than a flat copy, which would cut a card's shadow off at its edges.
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** Lands from slightly larger, for ticks and stamps. */
@Composable
fun Modifier.land(from: Float = 1.7f, order: Int = 0): Modifier {
    val shown by rememberGrow(Motion.ENTER_MS, Motion.staggerMs(order), Motion.settle)
    return graphicsLayer {
        alpha = shown
        scaleX = from + (1f - from) * shown
        scaleY = scaleX
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** Gives a little while [source] is pressed, and springs back. */
@Composable
fun Modifier.pressScale(source: InteractionSource, to: Float = 0.96f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed && !rememberReduceMotion()) to else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}
