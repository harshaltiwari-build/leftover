package app.leftover.ui.insights

import app.leftover.ui.theme.rememberGrow
import app.leftover.ui.theme.Motion
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.domain.Money
import app.leftover.domain.Paise
import app.leftover.domain.SpendingPace
import app.leftover.ui.UiFormat
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type
import kotlin.math.abs

/** Spending adding up through the cycle, drawn over the last cycle's line, so being ahead or behind shows at a glance. */
@Composable
fun SpendingPaceChart(snapshot: Snapshot, hidden: Boolean, modifier: Modifier = Modifier, before: LineBefore = remember { LineBefore() }) {
    val c = Leftover.colors
    val pace = remember(snapshot.ledger) { SpendingPace.of(snapshot.ledger) }
    if (pace.spent <= 0 && !pace.hasHistory) return
    val days = maxOf(pace.totalDays, pace.before.size, 2)
    val top = maxOf(pace.now.max(), pace.before.maxOrNull() ?: 0L, 1L).toFloat()
    // Coming from other dates, the line grows out of theirs. The first time, it draws itself from day one.
    val reshaping = remember { before.any }
    val shape = remember(pace) { pace.now.mapIndexed { i, v -> Offset(i / (days - 1f), v.coerceAtLeast(0) / top) } }
    val turning = before.reshape(shape)
    val drawn = rememberGrow(easing = Motion.settle)
    val gap = pace.spent - pace.spentBefore
    val line = when {
        !pace.hasHistory -> "Next cycle you'll see this one drawn behind it."
        gap == 0L -> "The same as last cycle by day ${pace.day}"
        else -> "${if (hidden) "" else Money.format(abs(gap)) + " "}${if (gap < 0) "less" else "more"} than last cycle by day ${pace.day}"
    }
    Column(modifier.fillMaxWidth()) {
        Text(line, style = Type.caption, color = if (!pace.hasHistory || gap == 0L) c.muted else if (gap < 0) c.positive else c.emberText)
        Spacer(Modifier.height(10.dp))
        Canvas(Modifier.fillMaxWidth().height(116.dp).semantics { contentDescription = "Spending by day. $line" }) {
            val inset = 8.dp.toPx()
            fun point(i: Int, value: Paise) = Offset(inset + (size.width - 2 * inset) * i / (days - 1), size.height - inset - (size.height - 2 * inset) * (value.coerceAtLeast(0) / top))
            fun path(values: List<Paise>) = Path().apply { values.forEachIndexed { i, v -> point(i, v).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            drawLine(c.hairline, Offset(0f, size.height - inset), Offset(size.width, size.height - inset), 1.dp.toPx())
            if (pace.hasHistory) drawPath(path(pace.before), c.muted, alpha = drawn.value, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx()))))
            if (reshaping && turning.progress.value < 1f) {
                fun place(x: Float) = Offset(inset + (size.width - 2 * inset) * x, size.height - inset - (size.height - 2 * inset) * turning.heightAt(x))
                val end = shape.last().x
                val line = Path().apply { turning.stops(0f, end).forEachIndexed { n, x -> place(x).let { if (n == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
                drawPath(line, c.ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(c.ground, 8.dp.toPx(), place(end))
                drawCircle(c.heroNumber, 5.dp.toPx(), place(end))
                return@Canvas
            }
            // The line draws itself from day one, with the dot riding its end.
            val whole = PathMeasure().apply { setPath(path(pace.now), false) }
            val soFar = Path().also { whole.getSegment(0f, whole.length * drawn.value, it, true) }
            drawPath(soFar, c.ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val tip = if (drawn.value < 1f && whole.length > 0f) whole.getPosition(whole.length * drawn.value) else point(pace.now.lastIndex, pace.spent)
            drawCircle(c.ground, 8.dp.toPx(), tip)
            drawCircle(c.heroNumber, 5.dp.toPx(), tip)
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(UiFormat.dayMonth(snapshot.cycle.start), style = Type.small, color = c.muted)
            Text(if (pace.hasHistory) "━ this cycle   ┄ last cycle" else "━ this cycle", style = Type.small, color = c.muted)
            Text(UiFormat.dayMonth(snapshot.cycle.end), style = Type.small, color = c.muted)
        }
    }
}
