package app.leftover.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val COIN = Color(0xFFD6F478)
private val COIN_EDGE = Color(0xFF8FAE2F)

/** One of Leftover's coins, turning as it goes: [turn] is how many times it has gone round. */
internal fun DrawScope.coin(at: Offset, radius: Dp, turn: Float = 0f, alpha: Float = 1f) {
    if (alpha <= 0f) return
    val r = radius.toPx()
    scale(abs(cos(turn * 2 * PI)).toFloat().coerceAtLeast(0.4f), 1f, at) {
        drawCircle(COIN_EDGE, r, at, alpha)
        drawCircle(COIN, r * 0.84f, at, alpha)
        drawRoundRect(COIN_EDGE, Offset(at.x - r * 0.12f, at.y - r * 0.42f), Size(r * 0.24f, r * 0.84f), CornerRadius(r), alpha = alpha)
    }
}

/** A point on a throw from [from] to [to] that goes [lift] higher than a straight line at its middle. */
internal fun thrown(from: Offset, to: Offset, u: Float, lift: Float): Offset =
    Offset(from.x + (to.x - from.x) * u, from.y + (to.y - from.y) * u - lift * 4f * u * (1f - u))

/** A coin in the air for as long as [u] is between 0 and 1. It fades in as it leaves and out as it lands. */
internal fun DrawScope.toss(u: Float, from: Offset, to: Offset, radius: Dp = 10.dp, lift: Dp = 46.dp) {
    if (u <= 0f || u >= 1f) return
    coin(thrown(from, to, u, lift.toPx()), radius, u * 1.5f, minOf(u * 8f, (1f - u) * 8f, 1f))
}

/** How far through [from]..[to] a loop is, 0 before and 1 after, at an even pace. */
internal fun across(life: Float, from: Float, to: Float): Float = ((life - from) / (to - from)).coerceIn(0f, 1f)

/** A loop from 0 to 1, or standing still at 0 for people who've turned animations off. */
@Composable
internal fun rememberLoop(ms: Int): () -> Float {
    if (rememberReduceMotion()) return remember { { 0f } }
    val turn = rememberInfiniteTransition("loop").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), "loop")
    return remember(turn) { { turn.value } }
}

/** Goes from 0 to 1 each time [key] becomes something new. It's at 1 to begin with, so nothing plays for an answer you gave earlier. */
@Composable
internal fun rememberPlay(key: Any?, ms: Int): () -> Float {
    val still = rememberReduceMotion()
    val run = remember { Animatable(1f) }
    var last by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (key == last) return@LaunchedEffect
        last = key
        if (key == null || still) return@LaunchedEffect
        run.snapTo(0f); run.animateTo(1f, tween(ms, easing = LinearEasing))
    }
    return remember(run) { { run.value } }
}

/** While an answer is waited for, the choices give a small hop one after another. */
@Composable
internal fun Modifier.waits(waiting: Boolean, order: Int): Modifier {
    if (!waiting) return this
    val loop = rememberLoop(2_600)
    return graphicsLayer { val u = across(loop(), 0.3f + order * 0.05f, 0.46f + order * 0.05f); translationY = -sin(u * PI).toFloat() * 6.dp.toPx() }
}

/** The button springs up once as it becomes ready to press. */
@Composable
internal fun Modifier.readies(ready: Boolean): Modifier {
    val play = rememberPlay(ready.takeIf { it }, 460)
    return graphicsLayer { val s = 1f + sin(play() * PI).toFloat() * 0.045f; scaleX = s; scaleY = s }
}

/** A coin hops from today to payday, a day at a time, and the days it has passed light up. With no payday picked it waits at the start. */
@Composable
internal fun PaydayPath(days: Int?, payday: String) {
    val c = Leftover.colors
    val still = rememberReduceMotion()
    // Sets off from today each time another day is picked.
    val loop = androidx.compose.runtime.key(days) { rememberLoop(4_800) }
    val dots = (days ?: 30).coerceIn(1, 31)
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.spacedBy(8.dp), Alignment.Bottom) {
        Text("Today", style = Type.small, color = c.lavenderInk)
        Canvas(Modifier.weight(1f).height(36.dp)) {
            val r = 8.dp.toPx(); val base = size.height - 7.dp.toPx(); val last = size.width - r
            fun x(i: Float) = r + (last - r) * i / dots
            // It gets there at three quarters of the loop, and rests on payday for what's left.
            val along = if (days == null) 0f else if (still) 1f else across(loop(), 0.06f, 0.74f).let { it * it * (3 - 2 * it) }
            // Few days are hopped one by one; a long month takes bigger steps, so it never turns into a blur.
            val hops = minOf(dots, 8)
            val hop = along * hops
            for (i in 0..dots) {
                val passed = days != null && i.toFloat() / dots <= along + 0.001f
                drawCircle(if (passed) c.limeDeep else c.lavenderInk.copy(alpha = 0.28f), if (i == dots) 5.dp.toPx() else 2.6.dp.toPx(), Offset(x(i.toFloat()), base))
            }
            val up = if (days == null) (if (still) 0f else abs(sin(loop() * 4 * PI)).toFloat() * 5.dp.toPx()) else abs(sin(hop * PI)).toFloat() * 11.dp.toPx()
            val landed = if (days == null || still) 0f else across(loop(), 0.74f, 0.9f)
            if (landed > 0f && landed < 1f) drawCircle(c.limeDeep, r * (0.8f + landed * 1.1f), Offset(last, base - 6.dp.toPx() - r), alpha = (1f - landed) * 0.35f)
            // Payday: a little shower of coins.
            if (landed > 0f) repeat(5) { i -> toss(across(landed, i * 0.09f, 0.62f + i * 0.09f), Offset(last, base - 12.dp.toPx()), Offset(last - (14 + i * 15).dp.toPx(), base - 5.dp.toPx()), 5.dp, (22 + i % 3 * 8).dp) }
            coin(Offset(r + (last - r) * along, base - 6.dp.toPx() - r - up), 8.dp, if (days == null) 0f else hop / 2f)
        }
        Text(payday, style = Type.captionBold, color = c.lavenderInk)
    }
}

/** What you have as one bar. Bills take their part off the end, and coins drop in as you type what you've got. */
@Composable
internal fun LeftBar(have: Long, bills: Long) {
    val c = Leftover.colors
    val share by animateFloatAsState(if (have <= 0L) 0f else (bills.toFloat() / have).coerceIn(0f, 1f), spring(0.62f, 260f), label = "bills")
    val filled by animateFloatAsState(if (have > 0L) 1f else 0f, tween(Motion.DRAW_MS, easing = Motion.settle), label = "have")
    val drop = rememberPlay(have.takeIf { it > 0L }, 700)
    val paid = rememberPlay(bills.takeIf { it > 0L && have > 0L }, 620)
    val loop = rememberLoop(3_400)
    Canvas(Modifier.fillMaxWidth().height(34.dp).clearAndSetSemantics {}) {
        val high = 12.dp.toPx(); val top = size.height - high; val round = CornerRadius(high)
        val all = size.width * filled
        // Even a small bill is a dot you can see.
        val taken = if (share <= 0f) 0f else maxOf(all * share, high).coerceAtMost(all)
        val gap = if (taken > 0f && taken < all) 3.dp.toPx() else 0f
        for (i in 0..2) {
            val u = across(drop(), i * 0.16f, 0.62f + i * 0.16f)
            if (u > 0f && u < 1f) coin(Offset(size.width * (0.16f + i * 0.13f), -4.dp.toPx() + (top + high / 2 + 4.dp.toPx()) * u * u), 8.dp, u, minOf(1f, u * 5f, (1f - u) * 6f))
        }
        drawRoundRect(c.track, Offset(0f, top), Size(size.width, high), round)
        val left = all - taken
        if (left > gap) {
            drawRoundRect(c.limeDeep, Offset(0f, top), Size(left - gap, high), round)
            // A glint runs along what's yours.
            val u = across(loop(), 0.35f, 0.75f); val w = 34.dp.toPx()
            if (u > 0f && u < 1f) clipPath(Path().apply { addRoundRect(RoundRect(0f, top, left - gap, top + high, round)) }) {
                drawRect(Color.White, Offset((left - gap + w) * u - w, top), Size(w, high), 0.38f)
            }
        }
        if (taken > 0f) drawRoundRect(c.ink, Offset(left + gap, top), Size((taken - gap).coerceAtLeast(0f), high), round)
        // A bill's part hops over from what's yours.
        if (taken > 0f) repeat(2) { i -> toss(across(paid(), i * 0.2f, 0.8f + i * 0.2f), Offset(left * 0.45f, top), Offset(left + taken * 0.5f, top + high / 2), 7.dp, 20.dp) }
    }
}

private val PAPER = listOf(Color(0xFFD6F478), Color(0xFFFFC94D), Color(0xFFF2788F), Color(0xFF8C7BEA), Color(0xFF58B7F0))

/** A burst of paper and coins from whoever is cheering, once, that falls and is gone. */
@Composable
internal fun Modifier.celebrates(from: Dp): Modifier {
    if (rememberReduceMotion()) return this
    val run = remember { Animatable(0f) }
    LaunchedEffect(Unit) { run.animateTo(1f, tween(2_600, delayMillis = 250, easing = LinearEasing)) }
    return drawWithContent {
        drawContent()
        val u = run.value
        if (u <= 0f || u >= 1f) return@drawWithContent
        val start = Offset(size.width / 2f, from.toPx())
        repeat(22) { i ->
            // The same scatter every time: each piece has its own direction, strength and size.
            val a = (i * 137.5f % 360f) * PI / 180; val push = 0.15f + (i * 29 % 97) / 88f
            val t = u * 2.2f
            val at = Offset(
                start.x + (cos(a) * push * size.width * 0.62f * (1 - 1 / (1 + 2.6f * t))).toFloat(),
                start.y + (sin(a) * push * 120.dp.toPx() - 130.dp.toPx() * push).toFloat() * (1 - 1 / (1 + 3f * t)) + 150.dp.toPx() * t * t,
            )
            val fade = ((1f - u) * 3f).coerceAtMost(1f)
            if (i % 6 == 0) coin(at, 8.dp, t + i * 0.1f, fade)
            else rotate(t * 260f * (if (i % 2 == 0) 1 else -1) + i * 40f, at) {
                val w = (5 + i % 4).dp.toPx()
                drawRoundRect(PAPER[i % PAPER.size], Offset(at.x - w / 2, at.y - w * 0.8f), Size(w, w * 1.6f), CornerRadius(w * 0.3f), alpha = fade)
            }
        }
    }
}

/** Coins spring out of the middle each time [key] changes, as when you type an amount. */
@Composable
internal fun Modifier.springsCoins(key: Any?, at: Float = 0.4f): Modifier {
    val play = rememberPlay(key, 640)
    return drawWithContent {
        drawContent()
        repeat(4) { i ->
            val side = if (i % 2 == 0) -1 else 1
            toss(across(play(), i * 0.05f, 0.8f + i * 0.05f), Offset(size.width / 2 + side * 34.dp.toPx(), size.height * at), Offset(size.width / 2 + side * (92 + i * 16).dp.toPx(), size.height * at + (26 + i * 5).dp.toPx()), if (i < 2) 9.dp else 6.dp, 34.dp)
        }
    }
}

/** Coins fall in from above, once, as something is counted up. */
@Composable
internal fun Modifier.fillsWithCoins(): Modifier {
    if (rememberReduceMotion()) return this
    val run = remember { Animatable(0f) }
    LaunchedEffect(Unit) { run.animateTo(1f, tween(1_700, delayMillis = 350, easing = LinearEasing)) }
    return drawWithContent {
        drawContent()
        repeat(6) { i ->
            val u = across(run.value, i * 0.11f, 0.4f + i * 0.11f)
            if (u > 0f && u < 1f) coin(Offset(size.width * (0.58f + (i * 37 % 40) / 100f), size.height * 0.52f * u * u), 9.dp, u * 1.4f, minOf(1f, u * 5f, (1f - u) * 5f))
        }
    }
}

/** The days left until payday, one dot each. A light runs along them, over and over. */
@Composable
internal fun DaysAhead(days: Int) {
    val c = Leftover.colors
    val loop = rememberLoop(3_600)
    Canvas(Modifier.fillMaxWidth().height(12.dp).clearAndSetSemantics {}) {
        val n = days.coerceIn(2, 31); val r = 3.dp.toPx(); val step = (size.width - 4 * r) / (n - 1)
        repeat(n) { i ->
            val near = (1f - abs(loop() * 1.3f * n - i - 1) / 2.2f).coerceIn(0f, 1f)
            drawCircle(c.heroNumber, r * (1f + near * 0.8f), Offset(2 * r + step * i, center.y), 0.35f + near * 0.65f)
        }
    }
}
