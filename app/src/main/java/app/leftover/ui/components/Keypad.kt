package app.leftover.ui.components

import androidx.compose.animation.animateColorAsState
import app.leftover.ui.theme.rise
import app.leftover.ui.theme.rememberReduceMotion
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.domain.AmountCalculator
import app.leftover.domain.KeypadInput
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.ticking
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

/** Shown down the right side when the keypad can do sums. */
private val operatorNames = mapOf(AmountCalculator.DIVIDE to "Divide", AmountCalculator.TIMES to "Times", AmountCalculator.MINUS to "Minus", AmountCalculator.PLUS to "Plus")

private val rows = listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf(KeypadInput.DOUBLE_ZERO, "0", KeypadInput.DELETE))
private val rowsWithPaise = rows.dropLast(1) + listOf(listOf(KeypadInput.POINT, "0", KeypadInput.DELETE))

/** Number pad shared by Quick add, onboarding and the widget sheet. Calls [onKey] with a digit, "00", "del", or with [calculator] a point for paise and ÷ × − +, which stay faint until there's a number to work on ([canSum]). */
@Composable
fun Keypad(onKey: (String) -> Unit, modifier: Modifier = Modifier, keyHeight: Dp = 52.dp, calculator: Boolean = false, canSum: Boolean = true, style: TextStyle = Type.keypad) {
    val c = Leftover.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            (if (calculator) rowsWithPaise else rows).forEach { row -> Row(Modifier.fillMaxWidth()) { row.forEach { key -> Key(key, keyHeight, onKey, Modifier.weight(1f), style = style) } } }
        }
        // The sum signs share one soft column at the side.
        if (calculator) Column(Modifier.width(58.dp).clip(Radius.lg).background(c.ink.copy(alpha = 0.06f))) {
            AmountCalculator.operators.forEach { key -> Key(key, keyHeight, onKey, Modifier.fillMaxWidth(), enabled = canSum, style = style) }
        }
    }
}

/** A flat key: only a soft patch while it's under the finger, which fades as you lift. */
@Composable
private fun Key(key: String, height: Dp, onKey: (String) -> Unit, modifier: Modifier, enabled: Boolean = true, style: TextStyle = Type.keypad) {
    val c = Leftover.colors
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val ink = animateColorAsState(if (enabled) c.ink else c.ink.copy(alpha = 0.28f), tween(180), label = "ink")
    val patch = animateFloatAsState(if (pressed) 0.10f else 0f, tween(if (pressed) 40 else 260), label = "key")
    Box(
        modifier.height(height).padding(2.dp).clip(Radius.md).drawBehind { drawRect(c.ink, alpha = patch.value) }
            .clickable(press, indication = null, enabled = enabled, role = Role.Button, onClick = ticking { onKey(key) })
            .semantics { contentDescription = when (key) { KeypadInput.DELETE -> "Delete digit"; KeypadInput.POINT -> "Point"; else -> operatorNames[key] ?: key } },
        contentAlignment = Alignment.Center,
    ) {
        if (key == KeypadInput.DELETE) Icon(LeftoverIcons.Delete, null, tint = c.ink, modifier = Modifier.size(25.dp))
        else Text(key, style = style, color = ink.value)
    }
}

/** The big rupee amount shown above the keypad. A [sum] is shown as it's typed, with its answer underneath. */
@Composable
fun AmountDisplay(digits: String, modifier: Modifier = Modifier, sign: String = "", signColor: Color = Leftover.colors.muted, sum: String = "", big: TextStyle = Type.display64) {
    val c = Leftover.colors
    val shown = sum.ifEmpty { KeypadInput.display(digits) }
    val empty = digits.isEmpty() && sum.isEmpty()
    // Long numbers and sums step down in size, and past that only the end shows.
    val style = if (shown.length <= 7) big else if (shown.length <= 11) Type.display48 else Type.h1
    val tail = if (shown.length > 18) "…" + shown.takeLast(17) else shown
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(sign + "₹", style = style, color = if (sign.isNotEmpty()) signColor else if (empty) c.ink.copy(alpha = 0.35f) else c.ink, maxLines = 1, softWrap = false)
            val caret = @Composable { Caret(with(LocalDensity.current) { style.fontSize.toDp() } * 0.86f) }
            if (empty) caret()
            // Each digit comes up as it's typed; screen readers still hear one number.
            Row(Modifier.clearAndSetSemantics { if (sum.isEmpty()) text = AnnotatedString(shown) else contentDescription = "Sum: $sum" }) {
                tail.forEachIndexed { i, digit ->
                    key(if (empty) -1 else i + shown.length - tail.length) {
                        Text("$digit", style = style, color = if (empty) c.ink.copy(alpha = 0.35f) else c.ink, maxLines = 1, softWrap = false, modifier = if (empty) Modifier else Modifier.rise())
                    }
                }
            }
            if (!empty) caret()
        }
        if (sum.isNotEmpty()) Text(if (digits.isEmpty()) "=" else "= ₹${KeypadInput.display(digits)}", style = Type.title, color = c.muted, maxLines = 1)
    }
}

/** Blinks after the number, to say the keypad types here. */
@Composable
private fun Caret(height: Dp) {
    val blink = rememberInfiniteTransition(label = "caret").animateFloat(1f, 0f, infiniteRepeatable(keyframes { durationMillis = 1100; 1f at 0; 1f at 550; 0f at 620; 0f at 1030 }), label = "caret")
    val steady = rememberReduceMotion()
    Box(Modifier.padding(start = 3.dp).size(width = 2.5.dp, height = height).graphicsLayer { alpha = if (steady) 1f else blink.value }.background(Leftover.colors.run { if (isDark) lime else ember }, Radius.pill))
}
