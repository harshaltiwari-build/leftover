package app.leftover.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.util.lerp
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.rememberReduceMotion

/**
 * The line a report drew last, so the next one can grow out of it when the dates change instead of starting again.
 * Points run from 0 to 1 across, and from 0 to 1 up.
 */
class LineBefore {
    private var last: List<Offset>? = null

    /** True once a line has been drawn here. */
    val any: Boolean get() = last != null

    /** [shape], growing out of the line before it (or up from the bottom the first time). */
    @Composable
    fun reshape(shape: List<Offset>): Reshaping {
        val reduce = rememberReduceMotion()
        // Coming back to the page finds the line as it was left.
        var seen by rememberSaveable { mutableStateOf(false) }
        val going = remember(shape) { Reshaping(last ?: listOf(Offset(0f, 0f), Offset(1f, 0f)), shape, Animatable(if (reduce || (seen && last == null)) 1f else 0f)) }
        LaunchedEffect(going) {
            last = shape
            seen = true
            going.progress.animateTo(1f, tween(Motion.DRAW_MS, easing = Motion.settle))
        }
        return going
    }
}

/** A line on its way from one shape to another. Read it while drawing. */
class Reshaping(private val from: List<Offset>, private val to: List<Offset>, val progress: Animatable<Float, *>) {
    fun heightAt(x: Float): Float = if (progress.value >= 1f) heightOf(to, x) else lerp(heightOf(from, x), heightOf(to, x), progress.value)

    /** Every place between [start] and [end] where either line bends. */
    fun stops(start: Float, end: Float): List<Float> {
        val bends = if (progress.value >= 1f) to else from + to
        return (bends.map { it.x }.filter { it > start && it < end } + start + end).distinct().sorted()
    }
}

/** How high a line through [points] is at [x]. Past either end it stays level. */
internal fun heightOf(points: List<Offset>, x: Float): Float {
    if (points.isEmpty()) return 0f
    if (x <= points.first().x) return points.first().y
    val next = points.indexOfFirst { it.x >= x }
    if (next < 0) return points.last().y
    val a = points[next - 1]; val b = points[next]
    return if (b.x == a.x) b.y else lerp(a.y, b.y, (x - a.x) / (b.x - a.x))
}
