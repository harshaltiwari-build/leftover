package app.leftover.ui.components

import app.leftover.domain.Scene
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.leftover.domain.Buddy
import app.leftover.domain.BuddyChoice
import app.leftover.domain.Mood
import app.leftover.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** The character you chose and where it may show. */
val LocalBuddy = staticCompositionLocalOf { BuddyChoice() }

private val INK = Color(0xFF20251B)
private val TONGUE = Color(0xFFEF7F5F)
private val BAND = Color(0xFF6B57C4)
private val SHINE = Color(0xFFD3C8FB)
private val CUSHION = Color(0xFFA796EE)

/** One turn of everything a character does on its own: breathing, blinking, waving. */
private const val TURN_MS = 4_800

private class Drawn(val path: Path, val color: Color, val line: Stroke?, val alpha: Float)

private fun List<Piece>.drawn() = map { Drawn(PathParser().parsePathString(it.path).toPath(), Color(it.color), if (it.line > 0f) Stroke(it.line, cap = StrokeCap.Round, join = StrokeJoin.Round) else null, it.alpha) }

private class BuddyShapes(val body: BuddyBody) {
    val feet = body.feet.drawn()
    val front = body.body.drawn()
    val cheeks = body.cheeks.drawn()

    /** The highest point of its body. */
    val top = front.minOf { it.path.getBounds().top - (it.line?.width ?: 0f) / 2 }
}

/**
 * A character, breathing and blinking. It's only company, so a screen reader skips it. [still] draws it without moving;
 * so does the phone's own "Remove animations".
 */
@Composable
fun BuddyView(buddy: Buddy, size: Dp, modifier: Modifier = Modifier, mood: Mood = Mood.HAPPY, still: Boolean = false, shadow: Boolean = true, headphones: Boolean = false) {
    val shapes = remember(buddy) { BuddyShapes(BuddyArt.of(buddy)) }
    val turn = if (still || rememberReduceMotion()) null
    else rememberInfiniteTransition("buddy").animateFloat(0f, 1f, infiniteRepeatable(tween(TURN_MS, easing = LinearEasing), RepeatMode.Restart), "turn")
    Canvas(modifier.size(size).clearAndSetSemantics {}) { drawBuddy(shapes, mood, turn?.value, shadow, headphones) }
}

private fun DrawScope.draw(pieces: List<Drawn>) = pieces.forEach { p -> if (p.line == null) drawPath(p.path, p.color, p.alpha) else drawPath(p.path, p.color, p.alpha, p.line) }

private fun wave(turn: Float, times: Int) = sin(turn * times * 2f * PI.toFloat())

private fun DrawScope.drawBuddy(shapes: BuddyShapes, mood: Mood, turn: Float?, shadow: Boolean, headphones: Boolean) = scale(size.width / 100f, Offset.Zero) {
    val b = shapes.body
    val t = turn ?: 0f
    val moving = turn != null
    // Cheering hops twice a turn; everything else only breathes.
    val hop = if (moving && mood == Mood.CHEERING) abs(wave(t, 2)) * 5f else 0f
    val breath = if (moving) wave(t, if (mood == Mood.ASLEEP) 1 else 2) * 0.012f else 0f
    if (shadow) {
        val w = 25f * (1f - hop * 0.03f)
        drawOval(INK.copy(alpha = 0.13f), Offset(50f - w, 92f), Size(w * 2, 6f))
    }
    translate(top = -hop) {
        draw(shapes.feet)
        scale(1f - breath * 0.6f, 1f + breath, Offset(50f, 92f)) {
            arms(b, if (headphones) Mood.CALM else mood, t, moving)
            draw(shapes.front)
            draw(shapes.cheeks)
            face(b, mood, t, moving)
            if (headphones) headphones(b, shapes.top)
        }
        if (mood == Mood.ASLEEP) snore(t, moving)
    }
}

private fun DrawScope.arms(b: BuddyBody, mood: Mood, t: Float, moving: Boolean) {
    val limb = Stroke(5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun arm(from: Float, side: Float, up: Boolean, swing: Float) = rotate(swing, Offset(from, b.armY)) {
        val out = from + side * 9f
        drawPath(Path().apply {
            moveTo(from - side, b.armY)
            if (up) quadraticTo(out, b.armY - 5f, out, b.armY - 17f) else quadraticTo(out - side, b.armY + 2f, out - side, b.armY + 11f)
        }, Color(b.limb), style = limb)
    }
    val busy = if (moving) wave(t, 6) * 11f else 0f
    when (mood) {
        // Waves for the first part of each turn, then holds still.
        Mood.HAPPY -> { arm(b.leftArm, -1f, false, 0f); arm(b.rightArm, 1f, true, if (t < 0.5f) busy else 0f) }
        Mood.CHEERING -> { arm(b.leftArm, -1f, true, -busy); arm(b.rightArm, 1f, true, busy) }
        else -> { arm(b.leftArm, -1f, false, 0f); arm(b.rightArm, 1f, false, 0f) }
    }
}

private fun DrawScope.face(b: BuddyBody, mood: Mood, t: Float, moving: Boolean) {
    fun line(width: Float = 2.3f, make: Path.() -> Unit) = drawPath(Path().apply(make), INK, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val y = b.eyeY; val m = b.mouthY
    // A blink twice a turn, close together the second time.
    val shut = if (!moving) 0f else listOf(0.3f, 0.78f, 0.83f).maxOf { (1f - abs(t - it) / 0.018f).coerceIn(0f, 1f) }
    for (x in listOf(b.leftEye, b.rightEye)) when (mood) {
        Mood.CHEERING -> line(2.6f) { moveTo(x - 3.8f, y + 1.5f); quadraticTo(x, y - 5f, x + 3.8f, y + 1.5f) }
        Mood.ASLEEP -> line(2.4f) { moveTo(x - 3.8f, y); quadraticTo(x, y + 4f, x + 3.8f, y) }
        else -> {
            val down = if (mood == Mood.WORRIED) 1f else 0f
            val high = 4.1f * (1f - 0.88f * shut)
            drawOval(INK, Offset(x - 3.1f, y + down - high), Size(6.2f, high * 2))
            if (shut < 0.4f) drawCircle(Color.White, 1.25f, Offset(x + 1.1f, y + down - 1.5f))
        }
    }
    if (mood == Mood.WORRIED) {
        line { moveTo(b.leftEye - 4f, y - 6.5f); lineTo(b.leftEye + 3f, y - 8.8f) }
        line { moveTo(b.rightEye + 4f, y - 6.5f); lineTo(b.rightEye - 3f, y - 8.8f) }
    }
    when (mood) {
        Mood.HAPPY, Mood.CHEERING -> {
            drawPath(Path().apply { moveTo(45f, m); quadraticTo(50f, m - 0.6f, 55f, m); quadraticTo(54.4f, m + 6.6f, 50f, m + 6.6f); quadraticTo(45.6f, m + 6.6f, 45f, m); close() }, INK)
            drawPath(Path().apply { moveTo(47.1f, m + 4.6f); quadraticTo(50f, m + 2.7f, 52.9f, m + 4.6f); quadraticTo(50f, m + 7.6f, 47.1f, m + 4.6f); close() }, TONGUE)
        }
        Mood.CALM -> line { moveTo(45.5f, m + 0.5f); quadraticTo(50f, m + 5.5f, 54.5f, m + 0.5f) }
        Mood.WORRIED -> line { moveTo(46f, m + 4f); quadraticTo(50f, m, 54f, m + 4f) }
        Mood.ASLEEP -> drawOval(INK, Offset(48f, m + 0.1f), Size(4f, 4.8f))
    }
}

/** A band over the head and a cushion on each ear, for whoever is listening. */
private fun DrawScope.headphones(b: BuddyBody, top: Float) {
    val y = b.eyeY + 1f
    // A tall character wears the band across its forehead.
    val over = maxOf(top - 2f, b.eyeY - 30f)
    val left = b.leftArm + 1f; val right = b.rightArm - 1f
    val band = Path().apply { moveTo(left, y); cubicTo(left, over - (y - over) * 0.33f, right, over - (y - over) * 0.33f, right, y) }
    drawPath(band, BAND, style = Stroke(6f, cap = StrokeCap.Round))
    drawPath(band, SHINE, style = Stroke(2f, cap = StrokeCap.Round))
    for ((x, side) in listOf(left to -1f, right to 1f)) {
        drawRoundRect(BAND, Offset(x - 5.5f + side, y - 10f), Size(11f, 21f), CornerRadius(5f))
        drawRoundRect(CUSHION, Offset(x - 3.5f + side * 3f, y - 8f), Size(7f, 17f), CornerRadius(3.5f))
    }
}

/** Two small z's drifting up. */
private fun DrawScope.snore(t: Float, moving: Boolean) {
    for (i in 0..1) {
        val at = if (moving) (t + i * 0.5f) % 1f else 0.35f + i * 0.4f
        val s = 7f - i * 1.6f; val x = 82f + at * 9f; val y = 32f - at * 20f
        val alpha = if (moving) sin(at * PI.toFloat()) else 0.9f
        drawPath(Path().apply { moveTo(x, y); lineTo(x + s, y); lineTo(x, y + s); lineTo(x + s, y + s) }, Color(0xFF8B9382), alpha, Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The chosen character on a page with nothing on it yet, or nothing at all when it's switched off. */
@Composable
fun EmptyBuddy(mood: Mood = Mood.CALM, size: Dp = 108.dp, modifier: Modifier = Modifier, headphones: Boolean = false) {
    LocalBuddy.current.keeping?.let { BuddyView(it, size, modifier, mood, shadow = !headphones, headphones = headphones) }
}

/** Whoever suits [scene], or nothing at all when characters are switched off. */
@Composable
fun SceneBuddy(scene: Scene, size: Dp = 96.dp, modifier: Modifier = Modifier, shadow: Boolean = true) {
    LocalBuddy.current.at(scene)?.let { BuddyView(it, size, modifier, scene.mood, shadow = shadow) }
}

/** Whoever suits the page, at the end of its title row. Taller than the row, so it hangs over a little instead of pushing the page down. */
@Composable
fun TitleBuddy(scene: Scene, size: Dp = 72.dp) {
    val buddy = LocalBuddy.current.at(scene) ?: return
    BuddyView(
        buddy, size, Modifier.layout { measurable, _ ->
            val high = size.roundToPx()
            val row = 44.dp.roundToPx()
            val placed = measurable.measure(Constraints.fixed(high, high))
            layout(high, row) { placed.place(0, (row - high) / 2) }
        }, scene.mood, shadow = false,
    )
}

/** What a page or card says when there's nothing to show, with whoever suits it above the words. */
@Composable
fun SceneHint(scene: Scene, text: String, modifier: Modifier = Modifier, title: String? = null, size: Dp = 108.dp) {
    val c = Leftover.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        SceneBuddy(scene, size, Modifier.padding(bottom = 6.dp))
        if (title != null) Text(title, style = Type.bodyExtra, color = c.ink, textAlign = TextAlign.Center)
        Text(text, style = Type.caption, color = c.muted, textAlign = TextAlign.Center)
    }
}
