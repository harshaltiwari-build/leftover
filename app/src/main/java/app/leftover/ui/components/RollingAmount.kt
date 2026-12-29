package app.leftover.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import app.leftover.domain.Money
import app.leftover.domain.Paise
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.rememberReduceMotion
import kotlin.math.floor

private const val ROLL_MS = 700

/**
 * An amount whose digits roll like a meter: up from zero the first time it's seen, and to each new value after that.
 * Screen readers hear the finished number. A number too wide for its place is drawn smaller rather than cut.
 */
@Composable
fun RollingAmount(value: Paise, hidden: Boolean, style: TextStyle, modifier: Modifier = Modifier, color: Color = Leftover.colors.ink) {
    val shown = if (hidden) Money.HIDDEN else Money.format(value)
    val reduce = rememberReduceMotion()
    var seen by rememberSaveable { mutableStateOf(false) }
    // Coming back to a screen shows the number as it was; digits that arrive later still roll in.
    val rollNew = remember { mutableStateOf(!seen) }
    LaunchedEffect(Unit) { seen = true; rollNew.value = true }
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.clearAndSetSemantics { text = AnnotatedString(shown) }) {
        val fitted = remember(shown.length, style, constraints.maxWidth) {
            // It's drawn a character at a time, so it's measured that way: each one rounds up to a whole pixel.
            val digit = measurer.measure("0", style, maxLines = 1).size.width
            val width = shown.sumOf { if (it.isDigit()) digit else measurer.measure("$it", style, maxLines = 1).size.width }
            if (width <= constraints.maxWidth) style else style.copy(fontSize = style.fontSize * ((constraints.maxWidth - shown.length).coerceAtLeast(1).toFloat() / width))
        }
        Row(Modifier.travels(Travels.NUMBER)) {
            shown.forEachIndexed { i, ch ->
                // Counted from the right, so the units stay the units when the number gets longer.
                key(shown.length - i, ch.isDigit()) {
                    if (ch.isDigit()) RollingDigit(ch.digitToInt(), i, fitted, color, from = if (rollNew.value && !reduce) 0 else null, instant = reduce)
                    else Text("$ch", style = fitted, color = color, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun RollingDigit(digit: Int, order: Int, style: TextStyle, color: Color, from: Int?, instant: Boolean) {
    val measurer = rememberTextMeasurer()
    val glyphs = remember(style, color, measurer) { List(10) { measurer.measure("$it", style.copy(color = color)) } }
    val at = remember { Animatable((from ?: digit).toFloat()) }
    LaunchedEffect(digit) { if (instant) at.snapTo(digit.toFloat()) else at.animateTo(digit.toFloat(), tween(ROLL_MS, delayMillis = order * 30, easing = Motion.settle)) }
    val cell = glyphs.first().size
    val size = with(LocalDensity.current) { androidx.compose.ui.unit.DpSize(cell.width.toDp(), cell.height.toDp()) }
    Spacer(
        Modifier.size(size).drawBehind {
            val now = at.value.coerceIn(0f, 9f)
            val low = floor(now).toInt()
            val part = now - low
            if (part == 0f) { drawText(glyphs[low]); return@drawBehind }
            clipRect {
                drawText(glyphs[low], topLeft = Offset(0f, -part * cell.height))
                drawText(glyphs[low + 1], topLeft = Offset(0f, (1f - part) * cell.height))
            }
        },
    )
}
