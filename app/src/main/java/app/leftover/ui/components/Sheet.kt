package app.leftover.ui.components

import androidx.compose.ui.layout.layout
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.leftover.ui.BarSize
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Motion

private const val FOLD_MS = 320

/** The top corners of a sheet that slides up over a page. */
val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@Composable
fun Modifier.sheet(): Modifier = clip(SheetShape).background(Leftover.colors.ground)

/** Where a screen growing out of the tab bar's Add button has got to: the button's own outline at 0, the whole screen at 1. */
internal fun pillReveal(size: Size, density: Density, navBar: Float, progress: Float): RoundRect = with(density) {
    val width = BarSize.addSize.toPx()
    val height = BarSize.addSize.toPx()
    val bottom = size.height - navBar - (BarSize.bottom + (BarSize.height - BarSize.addSize) / 2).toPx()
    // Add is the left half of the pair in the middle of the bar.
    val middle = (size.width - (BarSize.addSize + BarSize.gap).toPx()) / 2
    val from = Rect(middle - width / 2, bottom - height, middle + width / 2, bottom)
    fun mix(a: Float, b: Float) = a + (b - a) * progress
    val outer = CornerRadius(mix(BarSize.outer.toPx(), 0f))
    val inner = CornerRadius(mix(BarSize.inner.toPx(), 0f))
    RoundRect(Rect(mix(from.left, 0f), mix(from.top, 0f), mix(from.right, size.width), mix(from.bottom, size.height)), topLeft = outer, topRight = inner, bottomRight = inner, bottomLeft = outer)
}

/**
 * Adding something opens out of the Add button and folds back into it when you're done. It starts once the page has drawn
 * its first frame: that one is slow, and would otherwise swallow most of the motion.
 */
@Composable
fun AnimatedContentScope.OpensFromPill(content: @Composable () -> Unit) {
    val open = remember { Animatable(if (transition.currentState == EnterExitState.Visible) 1f else 0f) }
    val leaving = transition.targetState == EnterExitState.PostExit
    LaunchedEffect(leaving) {
        if (leaving) open.animateTo(0f, tween(FOLD_MS, easing = Motion.settle))
        else if (open.value < 1f) { repeat(2) { withFrameNanos {} }; open.animateTo(1f, tween(Motion.ENTER_MS + 60, easing = Motion.settle)) }
    }
    // Keeps the page underneath, or this one on its way out, on screen until the pill has finished.
    transition.animateFloat({ tween(if (targetState == EnterExitState.PostExit) FOLD_MS + 40 else 900) }, label = "hold") { if (it == EnterExitState.Visible) 1f else 0f }.value
    val navBar = WindowInsets.navigationBars
    val pill = Leftover.colors.hero
    Box(
        Modifier.graphicsLayer {
            val p = open.value
            if (p < 1f) {
                clip = true
                shape = object : Shape {
                    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(pillReveal(size, density, navBar.getBottom(density).toFloat(), p))
                }
            }
        }.drawWithContent {
            drawContent()
            val cover = (1f - open.value * 2.5f).coerceIn(0f, 1f)
            if (cover > 0f) drawRect(pill, alpha = cover)
        },
    ) { content() }
}

/** Reaches past the sheet's side spacing to both edges of the screen, so a row lights up all the way across under your finger. */
fun Modifier.bleed(by: androidx.compose.ui.unit.Dp = 20.dp): Modifier = layout { part, limits ->
    val extra = by.roundToPx()
    val wide = part.measure(limits.copy(minWidth = limits.minWidth + extra * 2, maxWidth = limits.maxWidth + extra * 2))
    layout(wide.width - extra * 2, wide.height) { wide.place(-extra, 0) }
}
