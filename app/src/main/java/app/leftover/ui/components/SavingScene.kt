package app.leftover.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.leftover.domain.Buddy
import app.leftover.domain.Mood
import app.leftover.domain.Scene
import app.leftover.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.sin

private const val ROUND_MS = 3_600
private const val HOLD = 0.46f
private const val LAND = 0.58f
private const val SLOT = 104f
private const val HELD = 84f

private val CLAY = Color(0xFFD98A5E)
private val CLAY_EDGE = Color(0xFFAF6237)
private val CLAY_LIGHT = Color(0xFFF0B08A)
private val CREAM = Color(0xFFFBE9CF)
private val DARK = Color(0xFF5B2E17)
private val GOLD = Color(0xFFF7CB4D)
private val GOLD_EDGE = Color(0xFFC98F12)

/** Your character behind a clay money pot, letting go of a coin over the slot and cheering when it lands. Then another. */
@Composable
fun SavingScene(modifier: Modifier = Modifier) {
    val turn = if (rememberReduceMotion()) null
    else rememberInfiniteTransition("saving").animateFloat(0f, 1f, infiniteRepeatable(tween(ROUND_MS, easing = LinearEasing), RepeatMode.Restart), "saving")
    // The money pot can't stand behind itself.
    val buddy = LocalBuddy.current.keeping?.takeIf { it != Buddy.GULLAK } ?: LocalBuddy.current.at(Scene.GOALS)
    val cheering by remember(turn) { derivedStateOf { (turn?.value ?: 0f) in LAND..0.94f } }
    Box(modifier.size(200.dp, 196.dp).clearAndSetSemantics {}, contentAlignment = Alignment.TopCenter) {
        if (buddy != null && seated(buddy)) BuddyView(buddy, 106.dp, mood = if (cheering) Mood.CHEERING else Mood.HAPPY, shadow = false)
        Canvas(Modifier.size(200.dp, 196.dp)) {
            val t = turn?.value ?: 0.2f
            scale(size.width / 200f, Offset.Zero) {
                drawOval(Color(0xFF20251B).copy(alpha = 0.12f), Offset(42f, 183f), Size(116f, 10f))
                // The pot gives a little as the coin goes in.
                val since = (t - LAND) / 0.16f
                val give = if (since in 0f..1f) sin(since * PI.toFloat() * 2f) * (1f - since) * 0.05f else 0f
                scale(1f + give, 1f - give, Offset(100f, 188f)) { pot() }
                coin(t, still = turn == null)
            }
        }
    }
}

private fun DrawScope.pot() {
    val body = Path().apply {
        moveTo(74f, 104f); cubicTo(28f, 112f, 28f, 172f, 66f, 187f)
        quadraticTo(100f, 193f, 134f, 187f); cubicTo(172f, 172f, 172f, 112f, 126f, 104f)
        quadraticTo(100f, 96f, 74f, 104f); close()
    }
    drawPath(body, CLAY)
    clipPathTo(body) {
        // A painted band, the way a gullak from the potter comes.
        drawRect(CREAM, Offset(20f, 137f), Size(160f, 20f))
        for (i in 0..11) {
            val x = 34f + i * 12f
            drawPath(Path().apply { moveTo(x - 5f, 154f); lineTo(x, 141f); lineTo(x + 5f, 154f); close() }, CLAY_EDGE)
        }
    }
    drawPath(body, CLAY_EDGE, style = Stroke(3f))
    drawLine(CLAY_LIGHT, Offset(52f, 124f), Offset(47f, 132f), 5f, StrokeCap.Round)
    drawRoundRect(DARK, Offset(80f, SLOT - 2.5f), Size(40f, 6f), CornerRadius(3f))
}

private inline fun DrawScope.clipPathTo(path: Path, block: DrawScope.() -> Unit) {
    drawContext.canvas.save(); drawContext.canvas.clipPath(path); block(); drawContext.canvas.restore()
}

private fun DrawScope.coin(t: Float, still: Boolean) {
    if (t > LAND) return
    // Pops up, waits a moment, then drops faster and faster.
    val size = if (still) 1f else (t / 0.09f).coerceIn(0f, 1f)
    val fall = ((t - HOLD) / (LAND - HOLD)).coerceIn(0f, 1f)
    val bob = if (still || t > HOLD) 0f else sin(t * 2f * PI.toFloat() * 4f) * 1.6f
    val y = HELD + bob + fall * fall * 40f
    clipRect(0f, -20f, 200f, SLOT + 1f) {
        drawCircle(GOLD_EDGE, 14f * size, Offset(100f, y)); drawCircle(GOLD, 11.8f * size, Offset(100f, y))
        // The rupee sign, in three strokes.
        if (size > 0.9f) {
            drawLine(GOLD_EDGE, Offset(95f, y - 5.5f), Offset(105f, y - 5.5f), 1.7f, StrokeCap.Round)
            drawLine(GOLD_EDGE, Offset(95f, y - 2f), Offset(105f, y - 2f), 1.7f, StrokeCap.Round)
            drawPath(Path().apply { moveTo(97f, y - 5.5f); cubicTo(104.5f, y - 5.5f, 104.5f, y + 1.8f, 97f, y + 1.8f); lineTo(103f, y + 7f) }, GOLD_EDGE, style = Stroke(1.7f, cap = StrokeCap.Round))
        }
    }
}
