package app.leftover.ui.components

import android.util.LruCache
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.leftover.domain.Buddy
import app.leftover.domain.BuddyAct
import app.leftover.domain.BuddyChoice
import app.leftover.domain.Casting
import app.leftover.domain.Mood
import app.leftover.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The character you chose and where it may show. */
val LocalBuddy = staticCompositionLocalOf { BuddyChoice() }

private val INK = Color(0xFF20251B)
private val SHOE = Color(0xFF4B5648)
private val LACE = Color(0xFFD6F478)
private val BROW = Color(0xE620251B)
private val MOUTH = Color(0xFF45180C)
private val TONGUE = Color(0xFFEF7F5F)
private val BAND = Color(0xFF6B57C4)
private val SHINE = Color(0xFFD3C8FB)
private val CUSHION = Color(0xFFA796EE)

/** One turn of everything a character does on its own: moving, looking about, blinking. */
private const val TURN_MS = 4_800

internal class Drawn(val path: Path, val color: Color, val line: Stroke?, val alpha: Float)

private fun List<Piece>.drawn() = map { Drawn(PathParser().parsePathString(it.path).toPath(), Color(it.color), if (it.line > 0f) Stroke(it.line, cap = StrokeCap.Round, join = StrokeJoin.Round) else null, it.alpha) }

internal class DrawnPart(val part: Part) { val pieces = part.pieces.drawn() }

internal class BuddyShapes private constructor(private val buddy: Buddy) {
    companion object {
        private val known = ConcurrentHashMap<Buddy, BuddyShapes>()

        /** Reading a character's outlines takes longer than a frame, so each is read once and kept. */
        fun of(buddy: Buddy): BuddyShapes = known.getOrPut(buddy) { BuddyShapes(buddy) }

        /** Reads all of them away from the screen, so none holds up the first page it's on. */
        suspend fun warm() = withContext(Dispatchers.Default) { Buddy.entries.forEach { ensureActive(); of(it) } }
    }

    val body: BuddyBody = BuddyArt.of(buddy)
    val look: Look = BuddyLooks.of(buddy)
    private val front = body.body.drawn()
    private val cheeks = body.cheeks.drawn()
    private val held = look.holds?.drawn()
    private val parts = look.parts.map(::DrawnPart)

    /** Shoes and legs in a darker shade of its own colour. */
    val leg = Color(body.feet.first().color)
    val limb = Color(body.limb)
    /** Hands a touch lighter than the arms, so they show against the body. */
    val hand = lerp(limb, Color.White, 0.22f)
    /** Some jump for joy, some dance and some twirl. */
    val cheer = buddy.ordinal % 3

    /** The highest point of its body. */
    val top = front.minOf { it.path.getBounds().top - (it.line?.width ?: 0f) / 2 }

    /**
     * The body never changes shape, only where it is, so it's drawn once at the size it's shown and that picture is moved about.
     * It's many outlines on top of each other, and drawing them all again was most of the work in a frame.
     */
    fun DrawScope.body(scale: Float) {
        val side = ceil((100f + ROOM * 2) * scale).toInt()
        if (side < 1) return
        val picture = pictures.get(Triple(buddy, side, "body")) { picture(side, scale) { draw(front); draw(cheeks) } }
        scale(1f / scale, Offset.Zero) { translate(-ROOM * scale, -ROOM * scale) { drawImage(picture, filterQuality = FilterQuality.Medium) } }
    }
    fun DrawScope.held() { held?.let { draw(it) } }
    val holding get() = held != null
    /** What it holds is to its right, so it stands a little to the left to keep the two in the middle. */
    val shift = if (look.holds != null) -3f else 0f
    fun DrawScope.parts(behind: Boolean, t: Float) = parts.forEach { if (it.part.behind == behind) moved(it, t) }
}

/** Who suits each main page right now, worked out from what's going on with your money. */
val LocalCasting = staticCompositionLocalOf { Casting.Usual }

/** Which of its four things a character does now. Null follows its mood. */
val LocalBuddyAct = staticCompositionLocalOf<BuddyAct?> { null }

/**
 * A character, moving in its own way. It's only company, so a screen reader skips it. [still] draws it without moving;
 * so does the phone's own "Remove animations". [calm] keeps it standing where it is, breathing and blinking and no more. [act] picks one of its four animations; without one, its [mood] does.
 */
@Composable
fun BuddyView(
    buddy: Buddy, size: Dp, modifier: Modifier = Modifier, mood: Mood = Mood.HAPPY, still: Boolean = false, shadow: Boolean = true, headphones: Boolean = false, act: BuddyAct? = LocalBuddyAct.current, calm: Boolean = false,
) {
    val shapes = remember(buddy) { BuddyShapes.of(buddy) }
    val turn = if (still || rememberReduceMotion()) null
    else rememberInfiniteTransition("buddy").animateFloat(0f, 1f, infiniteRepeatable(tween(TURN_MS, easing = LinearEasing), RepeatMode.Restart), "turn")
    val does = act ?: BuddyAct.of(mood)
    Canvas(modifier.size(size).clearAndSetSemantics {}) {
        if (turn != null) return@Canvas drawBuddy(shapes, mood, does, turn.value, shadow, headphones, calm)
        // Standing still it's one picture, however many of them there are on the page.
        val scale = this.size.width / 100f
        val side = ceil((100f + ROOM * 2) * scale).toInt()
        val picture = pictures.get(Triple(buddy, side, "$mood $does $shadow $headphones $calm")) { picture(side, scale) { drawBuddy(shapes, mood, does, null, shadow, headphones, calm, by = 1f, pixels = scale) } }
        drawImage(picture, Offset(-ROOM * scale, -ROOM * scale))
    }
}

/** Room round a character's square for what sticks out of it, in hundredths of its size. */
private const val ROOM = 24f

/** Pictures of characters, the ones used longest ago let go first. Only the main thread draws, so nothing else touches it. */
private val pictures = object : LruCache<Triple<Buddy, Int, String>, ImageBitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: Triple<Buddy, Int, String>, value: ImageBitmap) = value.width * value.height * 4
}

private inline fun LruCache<Triple<Buddy, Int, String>, ImageBitmap>.get(key: Triple<Buddy, Int, String>, make: () -> ImageBitmap): ImageBitmap = get(key) ?: make().also { put(key, it) }

/** What [draws], in a character's own hundred by hundred, on a picture [side] pixels each way. */
private fun DrawScope.picture(side: Int, scale: Float, draws: DrawScope.() -> Unit): ImageBitmap = ImageBitmap(side, side).also { image ->
    CanvasDrawScope().draw(this, layoutDirection, Canvas(image), Size(side.toFloat(), side.toFloat())) { translate(ROOM * scale, ROOM * scale) { scale(scale, Offset.Zero) { draws() } } }
}

/** One outline used for everything drawn afresh each frame: it's drawn before the next one is made. */
private val pen = Path()
private inline fun outline(make: Path.() -> Unit): Path { pen.rewind(); pen.make(); return pen }

private fun DrawScope.draw(pieces: List<Drawn>, fade: Float = 1f) = pieces.forEach { p -> if (p.line == null) drawPath(p.path, p.color, p.alpha * fade) else drawPath(p.path, p.color, p.alpha * fade, p.line) }

private fun wave(turn: Float, times: Int) = sin(turn * times * 2f * PI.toFloat())
private fun arch(share: Float) = sin(share.coerceIn(0f, 1f) * PI.toFloat())
private fun ease(share: Float) = share.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/** One part at [t], drawn about its own point. */
private fun DrawScope.moved(drawn: DrawnPart, t: Float) {
    val p = drawn.part
    val u = (t * p.times + p.late) % 1f
    val round = u * 2f * PI.toFloat()
    var x = p.x; var y = p.y; var turned = 0f; var wide = 1f; var tall = 1f; var fade = 1f
    when (p.way) {
        Way.STILL -> Unit
        Way.SWING -> turned = sin(round) * p.far
        Way.BOB -> y += sin(round) * p.far
        Way.RISE -> { y -= u * p.far; x += sin(round) * 1.4f; fade = arch(u); wide = 0.75f + u * 0.4f; tall = wide }
        Way.FALL -> { y += u * u * p.far; fade = if (u < 0.12f) u / 0.12f else ((1f - u) / 0.12f).coerceAtMost(1f); wide = (0.4f + u * 3f).coerceAtMost(1f); tall = wide }
        Way.COIN -> { val d = (u / COIN_LANDS).coerceAtMost(1f); y += (d * d - 0.35f) * p.far; turned = (1f - d) * 40f; fade = if (u < 0.08f) u / 0.08f else if (u > COIN_LANDS + 0.04f) 0f else 1f }
        Way.TWINKLE -> { val a = arch(u * 1.7f); wide = 0.3f + a * 0.8f; tall = wide; fade = if (u * 1.7f > 1f) 0f else a; turned = u * 40f }
        Way.PULSE -> { wide = 1f + sin(round) * p.far; tall = wide }
        Way.SPIN -> turned = u * 360f
        Way.FLICKER -> { val f = sin(round * 3f) * 0.6f + sin(round * 7f) * 0.4f; tall = 1f + f * p.far; wide = 1f - f * p.far * 0.5f; turned = sin(round * 2f) * 5f }
        Way.SLIDE -> x += sin(round) * p.far
        Way.PUFF -> { x += u * p.far; y -= u * 5f; wide = 0.4f + u * 0.9f; tall = wide; fade = (1f - u) * (u * 8f).coerceAtMost(1f) }
        // Round behind it, smaller and fainter while it's at the back.
        Way.ORBIT -> { x += cos(round) * p.far; y += sin(round) * p.far * 0.3f; val near = 0.78f + sin(round) * 0.22f; wide = near * if (sin(round) > 0f) -1f else 1f; tall = near }
        Way.TOSS -> { y -= 4f * u * (1f - u) * p.far; turned = u * 360f; fade = if (u < 0.06f) u / 0.06f else ((1f - u) / 0.06f).coerceAtMost(1f) }
    }
    if (fade <= 0.01f) return
    translate(x, y) { rotate(turned, Offset.Zero) { scale(wide, tall, Offset.Zero) { draw(drawn.pieces, fade) } } }
}

/** How far through its fall a coin is when it drops in, which is when the pot squashes. */
private const val COIN_LANDS = 0.42f

/** Where the whole body is at a moment. */
private class Pose(val lift: Float = 0f, val aside: Float = 0f, val turned: Float = 0f, val wide: Float = 1f, val tall: Float = 1f, val from: Offset = Offset(50f, 88f))

private fun own(move: Move, t: Float): Pose {
    val half = t * 2f % 1f
    return when (move) {
        Move.SWAY -> Pose(turned = wave(t, 2) * 3.6f, tall = 1f + wave(t, 4) * 0.012f, wide = 1f - wave(t, 4) * 0.01f)
        Move.SQUASH -> { val d = ((half - COIN_LANDS) / 0.4f).coerceIn(0f, 1f); val s = if (half < COIN_LANDS) 0f else sin(d * 3f * PI.toFloat()) * (1f - d) * 0.13f; Pose(tall = 1f - s, wide = 1f + s * 0.8f) }
        Move.FLOAT -> Pose(lift = 3.4f + wave(t, 2) * 3.4f, turned = wave(t + 0.08f, 2) * 4f, aside = wave(t, 1) * 2f)
        Move.RATTLE -> { val loud = arch(half / 0.46f).takeIf { half < 0.46f } ?: 0f; Pose(turned = wave(t, 14) * 3f * loud, lift = loud * 1.6f, tall = 1f + wave(t, 2) * 0.01f) }
        Move.HOP -> { val hops = half / 0.3f; val up = if (hops < 2f) arch(hops % 1f) else 0f; val land = if (hops < 2f) 0f else (1f - (hops - 2f)).coerceIn(0f, 1f) * 0.07f; Pose(lift = up * 7f, tall = 1f + up * 0.04f - land, wide = 1f - up * 0.03f + land) }
        Move.LEAN -> Pose(turned = wave(t, 1) * 6f, aside = wave(t, 1) * 2f, tall = 1f + wave(t, 4) * 0.012f)
        Move.ROLL -> Pose(turned = wave(t, 1) * 13f, aside = wave(t, 1) * 4f, lift = abs(wave(t, 1)) * 1f)
        Move.SWING -> Pose(turned = wave(t, 3) * 8f, from = Offset(50f, 8f))
    }
}

private fun cheering(kind: Int, t: Float): Pose {
    val beat = t * 4f % 1f
    val up = arch(beat)
    val land = if (beat < 0.14f) (1f - beat / 0.14f) * 0.09f else if (beat > 0.86f) (beat - 0.86f) / 0.14f * 0.09f else 0f
    return when (kind) {
        0 -> Pose(lift = up * 9f, tall = 1f + up * 0.05f - land, wide = 1f - up * 0.04f + land)
        1 -> Pose(lift = up * 4f, turned = wave(t, 2) * 10f, aside = wave(t, 2) * 3f, tall = 1f - land, wide = 1f + land)
        // A jump, then a twirl in the air, then a jump.
        else -> { val spin = if ((t * 4f).toInt() % 2 == 1) cos(ease(beat) * 2f * PI.toFloat()) else 1f; Pose(lift = up * 8f, tall = 1f + up * 0.04f - land, wide = (if (abs(spin) < 0.12f) 0.12f else spin) * (1f + land)) }
    }
}

internal fun DrawScope.drawBuddy(shapes: BuddyShapes, mood: Mood, act: BuddyAct, turn: Float?, shadow: Boolean, headphones: Boolean, calm: Boolean = false, by: Float = size.width / 100f, pixels: Float = by) = scale(by, Offset.Zero) {
    val b = shapes.body
    // In pixels, so the picture of its body is as sharp as the rest, also when all of this goes into a picture.
    val bodyScale = pixels * BODY
    val moving = turn != null && !calm
    // Standing still, it's caught at a good moment.
    val t = if (calm) STILL_AT else turn ?: STILL_AT
    val worried = mood == Mood.WORRIED
    val pose = when {
        calm && turn != null -> Pose(tall = 1f + wave(turn, 2) * 0.008f, wide = 1f - wave(turn, 2) * 0.005f)
        !moving -> Pose()
        act == BuddyAct.CHEER -> cheering(shapes.cheer, t)
        act == BuddyAct.HELLO -> Pose(turned = wave(t, 2) * 3f, lift = if (t < 0.2f) arch(t / 0.2f) * 5f else 0f)
        act == BuddyAct.DOZE -> Pose(turned = 3f + wave(t, 1) * 2.4f, tall = 1f + wave(t, 1) * 0.03f, wide = 1f - wave(t, 1) * 0.014f)
        worried -> Pose(turned = wave(t, 6) * 1.4f, tall = 0.98f + wave(t, 2) * 0.01f)
        else -> own(shapes.look.move, t)
    }
    if (shadow) { val w = 26f * (1f - pose.lift * 0.03f); drawOval(INK.copy(alpha = 0.13f), Offset(50f + shapes.shift - w, 93f), Size(w * 2, 5.6f)) }
    legs(shapes, pose)
    // A little smaller than its square, which leaves room for legs under it and for what it holds.
    translate(pose.aside + shapes.shift, -pose.lift) { scale(BODY, Offset(50f, 14f)) { rotate(pose.turned, pose.from) { scale(pose.wide, pose.tall, pose.from) {
        val plays = act == BuddyAct.OWN && !worried
        val seen = if (headphones) Mood.CALM else mood
        if (plays) with(shapes) { parts(true, t) }
        arm(shapes, left = true, act, seen, t, moving)
        if (!shapes.holding || !plays) arm(shapes, left = false, act, seen, t, moving)
        with(shapes) { body(bodyScale) }
        face(shapes, act, mood, turn ?: t, turn != null)
        if (headphones) headphones(b, shapes.top)
        if (plays) with(shapes) { parts(false, t) }
        // Whatever it holds comes in front of it.
        if (shapes.holding && plays) arm(shapes, left = false, act, seen, t, moving)
        if (worried) sweat(b, t)
    } } } }
    if (act == BuddyAct.DOZE) snore(t, moving)
    if (act == BuddyAct.CHEER && !calm) confetti(t)
}

private const val BODY = 0.86f
private const val STILL_AT = 0.2f

/** Two short legs in shoes. They tuck up in a jump, and stay put while the body leans. */
private fun DrawScope.legs(shapes: BuddyShapes, pose: Pose) {
    val tuck = pose.lift.coerceIn(0f, 9f)
    for (side in listOf(-1f, 1f)) {
        val x = 50f + side * 8.2f + pose.aside * 0.5f + shapes.shift
        val foot = 93f - tuck
        drawLine(shapes.leg, Offset(x, 78f - tuck), Offset(x, foot - 3f), 4.6f, StrokeCap.Round)
        val shoe = outline { moveTo(x - side * 3.6f, foot); quadraticTo(x - side * 3.8f, foot - 5.4f, x + side * 1f, foot - 5.4f); quadraticTo(x + side * 8.4f, foot - 5f, x + side * 8.4f, foot); close() }
        drawPath(shoe, SHOE)
        drawLine(LACE, Offset(x - side * 3.4f, foot + 0.4f), Offset(x + side * 8.2f, foot + 0.4f), 1.7f, StrokeCap.Round)
    }
}

private fun DrawScope.arm(shapes: BuddyShapes, left: Boolean, act: BuddyAct, mood: Mood, t: Float, moving: Boolean) {
    val b = shapes.body
    val side = if (left) -1f else 1f
    val from = if (left) b.leftArm else b.rightArm
    val holds = !left && shapes.holding && act == BuddyAct.OWN && mood != Mood.WORRIED
    val up = when (act) { BuddyAct.CHEER -> true; BuddyAct.HELLO -> !left; BuddyAct.OWN -> holds; BuddyAct.DOZE -> false }
    val swing = when {
        !moving -> 0f
        act == BuddyAct.CHEER -> wave(t, 6) * 13f * side
        act == BuddyAct.HELLO && !left -> wave(t, 5) * 16f
        // Towards its mouth and back, or up and down, whichever suits what it holds.
        holds -> if (shapes.look.swing < 0f) shapes.look.swing * ease(arch((t * 2f % 1f - 0.4f) / 0.5f)) else wave(t, 2) * shapes.look.swing
        else -> wave(t, 2) * 5f * side
    }
    val out = from + side * 9f
    rotate(swing, Offset(from, b.armY)) {
        val hand = if (up) Offset(out, b.armY - 16f) else Offset(out - side, b.armY + 11f)
        if (holds) translate(hand.x, hand.y) { with(shapes) { held() } }
        drawPath(outline {
            moveTo(from - side * 2f, b.armY)
            if (up) quadraticTo(out + side, b.armY - 3f, hand.x, hand.y) else quadraticTo(out, b.armY + 1f, hand.x, hand.y)
        }, shapes.limb, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(shapes.hand, 4.2f, hand)
    }
}

/** Where it looks: a glance to one side, then the other, then back at you. */
private fun glance(t: Float): Float = when {
    t < 0.34f -> 0f
    t < 0.4f -> -ease((t - 0.34f) / 0.06f)
    t < 0.52f -> -1f
    t < 0.6f -> -1f + 2f * ease((t - 0.52f) / 0.08f)
    t < 0.72f -> 1f
    t < 0.78f -> 1f - ease((t - 0.72f) / 0.06f)
    else -> 0f
}

private fun DrawScope.face(shapes: BuddyShapes, act: BuddyAct, mood: Mood, t: Float, moving: Boolean) {
    val b = shapes.body
    scale(shapes.look.face, Offset(50f, (b.eyeY + b.mouthY) / 2)) {
        fun line(width: Float = 2.2f, color: Color = INK, make: Path.() -> Unit) = drawPath(outline(make), color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val y = b.eyeY - 0.6f; val m = b.mouthY + 3f
        val asleep = act == BuddyAct.DOZE
        val glad = act == BuddyAct.CHEER
        val worried = mood == Mood.WORRIED
        // A blink three times a turn, two of them close together.
        val shut = if (!moving) 0f else listOf(0.3f, 0.86f, 0.91f).maxOf { (1f - abs(t - it) / 0.018f).coerceIn(0f, 1f) }
        val look = if (moving && !worried) glance(t) else 0f
        val lids = lerp(shapes.limb, INK, 0.12f)
        for ((x, side) in listOf(b.leftEye to -1f, b.rightEye to 1f)) when {
            glad -> line(2.8f) { moveTo(x - 4.8f, y + 2f); quadraticTo(x, y - 6f, x + 4.8f, y + 2f) }
            asleep -> { line(2.6f) { moveTo(x - 4.8f, y); quadraticTo(x, y + 4.8f, x + 4.8f, y) }; line(1.4f) { moveTo(x + side * 4.6f, y + 0.6f); lineTo(x + side * 6.6f, y - 0.4f) } }
            else -> {
                val tall = EYE_TALL * (1f - 0.9f * shut)
                drawOval(Color.White, Offset(x - EYE_WIDE, y - tall), Size(EYE_WIDE * 2, tall * 2))
                if (shut < 0.5f) {
                    val px = x + look * 2.1f - side * 0.7f; val py = y + (if (worried) 1.4f else 0.7f)
                    val r = if (worried) 3.1f else 4.1f
                    drawCircle(INK, r, Offset(px, py))
                    drawCircle(Color.White, 1.4f, Offset(px + 1.4f, py - 1.6f))
                    drawCircle(Color.White, 0.6f, Offset(px - 1.3f, py + 1.6f))
                } else line(1.8f, lids) { moveTo(x - EYE_WIDE, y); lineTo(x + EYE_WIDE, y) }
                if (shapes.look.glasses) drawCircle(INK, EYE_TALL + 1.2f, Offset(x, y), style = Stroke(1.8f))
            }
        }
        if (shapes.look.glasses && !glad && !asleep) line(1.8f) { moveTo(b.leftEye + EYE_TALL + 1.2f, y - 0.6f); quadraticTo(50f, y - 2.4f, b.rightEye - EYE_TALL - 1.2f, y - 0.6f) }
        // One eyebrow goes up as it looks round, which is most of what makes it somebody.
        if (!asleep) {
            val high = y - EYE_TALL - (if (shapes.look.glasses) 4f else 2.6f)
            val raised = if (moving) arch((t - 0.5f) / 0.3f).coerceAtLeast(0f) * 2.6f else 1.4f
            for ((x, side) in listOf(b.leftEye to -1f, b.rightEye to 1f)) {
                val lift = if (side > 0f && !worried && !glad) raised else 0f
                if (worried) line(2.1f, BROW) { moveTo(x + side * 4f, high + 1.6f); lineTo(x - side * 3.4f, high - 1.2f) }
                else line(2.1f, BROW) { moveTo(x - 4f, high + 0.8f - lift + (if (side < 0) 0.8f else 0f)); quadraticTo(x, high - 2f - lift, x + 4f, high + 0.8f - lift + (if (side > 0) 0.8f else 0f)) }
            }
        }
        when {
            asleep -> drawOval(MOUTH, Offset(47.6f, m), Size(4.8f, 4f + (if (moving) wave(t, 1) * 1.4f else 0f)))
            worried -> line { moveTo(45.4f, m + 4f); quadraticTo(47.6f, m + 1f, 50f, m + 3f); quadraticTo(52.4f, m + 5f, 54.6f, m + 2f) }
            mood == Mood.CALM && !glad && act == BuddyAct.OWN -> line { moveTo(44.6f, m + 0.6f); quadraticTo(50f, m + 6f, 55.4f, m + 0.2f) }
            else -> {
                // Opens a little wider as it goes, as if it's talking to you.
                val open = if (glad) 1.25f else if (moving) 1f + wave(t, 3) * 0.12f else 1f
                scale(1f, open, Offset(50f, m)) {
                    drawPath(outline { moveTo(43.4f, m); quadraticTo(50f, m + 1.8f, 56.6f, m - 0.4f); quadraticTo(56.2f, m + 8f, 50f, m + 8f); quadraticTo(44f, m + 8f, 43.4f, m); close() }, MOUTH)
                    drawPath(outline { moveTo(44.3f, m + 0.4f); quadraticTo(50f, m + 2f, 55.8f, m + 0.1f); lineTo(55.4f, m + 2.3f); quadraticTo(50f, m + 4f, 44.8f, m + 2.5f); close() }, Color.White)
                    drawPath(outline { moveTo(46.4f, m + 6f); quadraticTo(50f, m + 3.4f, 53.6f, m + 6f); quadraticTo(50f, m + 8.8f, 46.4f, m + 6f); close() }, TONGUE)
                }
            }
        }
    }
}

private const val EYE_WIDE = 6f
private const val EYE_TALL = 6.8f

/** One drop of worry down the side of its head. */
private fun DrawScope.sweat(b: BuddyBody, t: Float) {
    val u = t * 2f % 1f
    val x = b.rightEye + 12.6f; val y = b.eyeY - 10f + u * u * 14f
    drawPath(outline { moveTo(x, y - 4f); cubicTo(x + 2f, y - 1f, x + 2.8f, y, x + 2.8f, y + 1.4f); cubicTo(x + 2.8f, y + 5f, x - 2.8f, y + 5f, x - 2.8f, y + 1.4f); cubicTo(x - 2.8f, y, x - 2f, y - 1f, x, y - 4f); close() }, Color(0xFF7CC6F2), arch(u))
}

private val PARTY = listOf(Color(0xFFB9DD45), Color(0xFFF3C23F), Color(0xFFEF6F7E), Color(0xFF7C6BD6), Color(0xFF5AB0E6))

/** Bits of paper thrown up on each jump, falling as they turn. */
private fun DrawScope.confetti(t: Float) {
    for (i in 0..9) {
        val u = (t * 2f + i * 0.13f) % 1f
        val way = (i - 4.5f) / 4.5f
        val x = 50f + way * (24f + u * 24f); val y = 24f - arch(u * 0.8f) * (22f - abs(way) * 8f) + u * u * 34f
        val fade = ((1f - u) * 3f).coerceAtMost(1f) * (u * 8f).coerceAtMost(1f)
        rotate(u * 400f + i * 40f, Offset(x, y)) {
            if (i % 3 == 0) drawCircle(PARTY[i % 5], 1.6f, Offset(x, y), fade) else drawRoundRect(PARTY[i % 5], Offset(x - 1.3f, y - 2.1f), Size(2.6f, 4.2f), CornerRadius(0.8f), alpha = fade)
        }
    }
}

/** A band over the head and a cushion on each ear, for whoever is listening. */
private fun DrawScope.headphones(b: BuddyBody, top: Float) {
    val y = b.eyeY + 1f
    // A tall character wears the band across its forehead.
    val over = maxOf(top - 2f, b.eyeY - 30f)
    val left = b.leftArm + 1f; val right = b.rightArm - 1f
    val band = outline { moveTo(left, y); cubicTo(left, over - (y - over) * 0.33f, right, over - (y - over) * 0.33f, right, y) }
    drawPath(band, BAND, style = Stroke(6f, cap = StrokeCap.Round))
    drawPath(band, SHINE, style = Stroke(2f, cap = StrokeCap.Round))
    for ((x, side) in listOf(left to -1f, right to 1f)) {
        drawRoundRect(BAND, Offset(x - 5.5f + side, y - 10f), Size(11f, 21f), CornerRadius(5f))
        drawRoundRect(CUSHION, Offset(x - 3.5f + side * 3f, y - 8f), Size(7f, 17f), CornerRadius(3.5f))
    }
}

/** Three small z's drifting up, each bigger than the last. */
private fun DrawScope.snore(t: Float, moving: Boolean) {
    for (i in 0..2) {
        val at = if (moving) (t * 1f + i / 3f) % 1f else 0.25f + i * 0.25f
        val s = 3f + at * 4.6f; val x = 76f + at * 15f; val y = 34f - at * 32f
        val alpha = if (moving) sin(at * PI.toFloat()) else 0.9f
        drawPath(outline { moveTo(x, y); lineTo(x + s, y); lineTo(x, y + s); lineTo(x + s, y + s) }, Color(0xFF8B9382), alpha, Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The chosen character on a page with nothing on it yet, or nothing at all when it's switched off. */
@Composable
fun EmptyBuddy(mood: Mood = Mood.CALM, size: Dp = 92.dp, modifier: Modifier = Modifier, headphones: Boolean = false) {
    LocalBuddy.current.keeping?.takeIf { seated(it) }?.let { BuddyView(it, size, modifier, mood, shadow = !headphones, headphones = headphones) }
}

/** Whoever suits [scene], or nothing at all when characters are switched off or the page already has one. [title] is for the one beside a page's title. */
@Composable
fun SceneBuddy(scene: Scene, size: Dp = 82.dp, modifier: Modifier = Modifier, shadow: Boolean = true, buddy: Buddy? = null, title: Boolean = false) {
    val casting = LocalCasting.current
    val cue = casting.at(scene)
    val choice = LocalBuddy.current
    val who = choice.at(scene, casting)?.let { if (choice.others) buddy ?: it else it } ?: return
    if (title) LocalSeat.current?.title() else if (!seated(who)) return
    BuddyView(who, size, modifier, cue?.mood ?: scene.mood, shadow = shadow, act = cue?.act ?: scene.act)
}

/** Whoever suits the page, at the end of its title row. Taller than the row, so it hangs over a little instead of pushing the page down.
 * It goes up with the page as you scroll. Where the title stays put, [scrolled] says how far the rest has gone. */
@Composable
fun TitleBuddy(scene: Scene, size: Dp = 62.dp, buddy: Buddy? = null, scrolled: (() -> Int)? = null) {
    val casting = LocalCasting.current
    val cue = casting.at(scene)
    val choice = LocalBuddy.current
    val who = choice.at(scene, casting)?.let { if (choice.others) buddy ?: it else it } ?: return
    LocalSeat.current?.title()
    val peek = LocalPeek.current
    BuddyView(
        // As it comes up to look over the sheet's edge it leaves its place here, so there's only ever one of it.
        who, size, (if (scrolled != null) Modifier.scrollsAway(scrolled) else Modifier.rides()).graphicsLayer { if (peek != null) alpha = 1f - (peek.share * 5f).coerceIn(0f, 1f) }.layout { measurable, _ ->
            val high = size.roundToPx()
            val row = 44.dp.roundToPx()
            val placed = measurable.measure(Constraints.fixed(high, high))
            layout(high, row) { placed.place(0, (row - high) / 2) }
        }, cue?.mood ?: scene.mood, shadow = false, act = cue?.act ?: scene.act,
    )
}

/** What a page or card says when there's nothing to show, with whoever suits it above the words, and the one thing to do about it. */
@Composable
fun SceneHint(scene: Scene, text: String, modifier: Modifier = Modifier, title: String? = null, size: Dp = 92.dp, buddy: Buddy? = null, action: String? = null, onAction: () -> Unit = {}) {
    val c = Leftover.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        SceneBuddy(scene, size, Modifier.padding(bottom = 6.dp), buddy = buddy)
        if (title != null) Text(title, style = Type.bodyExtra, color = c.ink, textAlign = TextAlign.Center)
        Text(text, style = Type.caption, color = c.muted, textAlign = TextAlign.Center)
        if (action != null) LButton(action, onAction, Modifier.padding(top = 12.dp).widthIn(max = 260.dp), height = 48.dp)
    }
}
