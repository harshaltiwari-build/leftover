package app.leftover.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.leftover.domain.Money
import app.leftover.domain.rupees
import app.leftover.ui.components.PictureTile
import app.leftover.ui.components.ProgressBar
import app.leftover.ui.plan.BillPicture
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type


/** How long an example takes to play through once. */
internal const val LIFE_MS = 8_400

private fun ease(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/** Something that happens in an example: 0 before [from], 1 once it's [done], and back to 0 as the example starts over. */
private fun during(life: Float, from: Float, done: Float): Float = ease((life - from) / (done - from)) * (1f - ease((life - 0.93f) / 0.06f))

/** How far the [i]th of a page's parts has come in, as the whole page goes from 0 to 1. */
private fun part(whole: Float, i: Int): Float = ((whole - i * 0.16f) / 0.36f).coerceIn(0f, 1f)

private fun Modifier.comes(progress: () -> Float, i: Int): Modifier = graphicsLayer { val p = part(progress(), i); alpha = p; translationY = (1f - p) * 18.dp.toPx() }

@Composable
private fun Glass(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = Leftover.colors
    Row(modifier.fillMaxWidth().clip(Radius.lg).background(c.ink.copy(alpha = 0.08f)).heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

@Composable
private fun DemoRow(title: String, sub: String?, value: String, modifier: Modifier, done: Boolean = false, doneSub: String? = null, picture: @Composable () -> Unit) = Glass(modifier) {
    val c = Leftover.colors
    picture()
    Column(Modifier.weight(1f)) {
        Text(title, style = Type.bodyStrong, color = c.ink)
        if (sub != null) AnimatedContent(if (done && doneSub != null) doneSub else sub, label = "sub", transitionSpec = { (fadeIn(tween(200)) + slideInVertically(tween(240)) { it }) togetherWith fadeOut(tween(100)) }) { Text(it, style = Type.small, color = c.muted) }
    }
    AnimatedContent(done, label = "done", contentAlignment = Alignment.CenterEnd, transitionSpec = { (fadeIn(tween(160)) + scaleIn(spring(0.5f, 420f), 0.3f)) togetherWith fadeOut(tween(100)) }) { ticked ->
        if (ticked) Box(Modifier.size(28.dp).clip(Radius.pill).background(c.lime), contentAlignment = Alignment.Center) { Icon(LeftoverIcons.Check, null, tint = c.onLime, modifier = Modifier.size(15.dp)) }
        else Text(value, style = Type.bodyExtra, color = c.ink)
    }
}

/** A ring that opens where something has just landed. */
private fun DrawScope.ring(u: Float, at: Offset, color: Color, reach: Dp = 26.dp) {
    if (u > 0f && u < 1f) drawCircle(color, reach.toPx() * (0.25f + 0.75f * u), at, (1f - u) * 0.7f, Stroke(2.dp.toPx()))
}

private class Spend(val name: String, val rupees: Int, val picture: @Composable () -> Unit)

private val SPENDS = listOf(
    Spend("Coffee", 180) { PictureTile("☕", size = 26.dp, colorKey = "peach") },
    Spend("Swiggy", 349) { BillPicture("Swiggy", "food", 26.dp) },
    Spend("Uber", 220) { BillPicture("Uber", "transport", 26.dp) },
)

/** Three spends drop onto today's bar, one after another. Each time the bar grows, the total counts up and what's left comes down. */
@Composable
internal fun SpentDemo(progress: () -> Float, life: () -> Float) {
    val c = Leftover.colors
    fun leaves(i: Int) = 0.06f + i * 0.27f
    fun landed(i: Int) = during(life(), leaves(i) + 0.13f, leaves(i) + 0.21f)
    val more by remember(life) { derivedStateOf { SPENDS.indices.sumOf { (landed(it) * SPENDS[it].rupees).toInt() } } }
    fun today() = 0.34f + SPENDS.indices.sumOf { landed(it).toDouble() }.toFloat() * 0.22f
    Column(
        Modifier.fillMaxWidth().drawWithContent {
            drawContent()
            val at = Offset(size.width - 9.dp.toPx(), size.height - 36.dp.toPx() - 72.dp.toPx() * today())
            SPENDS.indices.forEach { ring(across(life(), leaves(it) + 0.13f, leaves(it) + 0.23f), at, c.heroNumber) }
        },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.comes(progress, 0)) {
            Text("Spent since payday", style = Type.body, color = c.muted)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                Text(Money.format(rupees(8_740L + more)), style = Type.display48, color = c.heroNumber)
                SPENDS.forEachIndexed { i, spend ->
                    // Pops up, waits to be read, then drops into the bar below it.
                    Row(
                        Modifier.align(Alignment.CenterEnd).graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            val u = across(life(), leaves(i), leaves(i) + 0.14f)
                            val inn = ease(u / 0.3f); val fall = ((u - 0.62f) / 0.38f).coerceIn(0f, 1f)
                            alpha = if (u <= 0f || u >= 1f) 0f else minOf(inn, (1f - fall) * 3f, 1f)
                            translationY = fall * fall * 74.dp.toPx() - kotlin.math.sin(fall * Math.PI).toFloat() * 10.dp.toPx()
                            val s = (0.5f + inn * 0.5f) * (1f - fall * 0.7f); scaleX = s; scaleY = s
                            transformOrigin = TransformOrigin(1f, 0.5f)
                        }.clip(Radius.pill).background(c.lime).padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) { spend.picture(); Text("₹${spend.rupees}", style = Type.captionBold, color = c.onLime) }
                }
            }
        }
        Row(Modifier.comes(progress, 1).fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            val days = listOf(0.2f, 0.45f, 0.1f, 0.35f, 0.25f, 0.6f, 0.15f, 0.9f, 0.5f, 0.4f, 0.3f, 0.55f, 0.35f, 0f)
            days.forEachIndexed { i, share ->
                val now = i == days.lastIndex
                Box(
                    Modifier.weight(1f).layout { measurable, limits ->
                        // Each bar grows in after the one before it. Then a ripple runs back along them each time a spend lands.
                        val grown = ((progress() - 0.12f - i * 0.03f) / 0.4f).coerceIn(0f, 1f)
                        val ripple = if (now) 0f else SPENDS.indices.sumOf { k ->
                            val from = leaves(k) + 0.13f + (days.lastIndex - i) * 0.007f
                            kotlin.math.sin(across(life(), from, from + 0.07f) * Math.PI) * 0.12
                        }.toFloat()
                        val high = (72.dp.toPx() * ((if (now) today() else share) + ripple) * grown).toInt().coerceAtLeast(1)
                        val placed = measurable.measure(Constraints.fixed(limits.maxWidth, high))
                        layout(placed.width, high) { placed.place(0, 0) }
                    }.clip(Radius.pill).background(if (now) c.lime else c.ink.copy(alpha = 0.45f)),
                )
            }
        }
        Row(Modifier.comes(progress, 3).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Left until payday", style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
            Text(Money.format(rupees(12_471L - more)), style = Type.title, color = c.ink)
        }
    }
}

private const val SAID = "Chai 20 and Uber 180"

/** You say it and each part drops into its own entry. Then a payment screenshot is read, and becomes one too. */
@Composable
internal fun AddDemo(progress: () -> Float, life: () -> Float) {
    val c = Leftover.colors
    fun listening() = life() in 0.12f..0.36f
    // Whole to begin with, then said again from the start.
    val said by remember(life) { derivedStateOf { val t = life(); if (t < 0.09f) SAID.length else (((t - 0.13f) / 0.21f).coerceIn(0f, 1f) * SAID.length).toInt() } }
    val starts = listOf(0.42f, 0.5f, 0.78f)
    fun entry(i: Int): Float { val t = life(); return if (t < 0.05f) 1f else if (t < 0.09f) 1f - (t - 0.05f) / 0.04f else ((t - starts[i]) / 0.05f).coerceIn(0f, 1f) }
    fun Modifier.drops(i: Int) = graphicsLayer { val p = entry(i); alpha = p; val s = 0.92f + p * 0.08f + kotlin.math.sin(p * Math.PI).toFloat() * 0.04f; scaleX = s; scaleY = s }
    Row(
        Modifier.comes(progress, 0).clip(RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)).background(c.lime).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LeftoverIcons.Mic, null, tint = c.onLime, modifier = Modifier.drawBehind {
            // Your voice, going out from the microphone while it's listening.
            if (listening()) repeat(2) { i -> val u = (life() * 18f + i * 0.5f) % 1f; drawCircle(c.onLime, (10 + u * 16).dp.toPx(), alpha = (1f - u) * 0.4f, style = Stroke(1.6.dp.toPx())) }
        }.size(20.dp))
        // The rest of the words are there but can't be seen yet, so the bubble keeps its size.
        Text(buildAnnotatedString { append(SAID.take(said)); withStyle(SpanStyle(color = Color.Transparent)) { append(SAID.drop(said)) } }, style = Type.title, color = c.onLime, modifier = Modifier.weight(1f, fill = false))
        // How loud you are, moment by moment.
        Canvas(Modifier.size(30.dp, 22.dp)) {
            val loud = if (listening()) kotlin.math.sin(across(life(), 0.12f, 0.36f) * Math.PI).toFloat().coerceAtMost(0.5f) * 2f else 0f
            repeat(5) { i ->
                val h = 4.dp.toPx() + loud * (0.5f + 0.5f * kotlin.math.sin(life() * (190f + i * 37f) + i * 1.9f)) * 17.dp.toPx()
                val x = (2 + i * 6.5f).dp.toPx()
                drawLine(c.onLime, Offset(x, center.y - h / 2), Offset(x, center.y + h / 2), 3.dp.toPx(), StrokeCap.Round)
            }
        }
    }
    Spacer(Modifier.height(2.dp))
    @Composable fun Lands(i: Int, words: String, row: @Composable () -> Unit) = Box {
        Box(Modifier.drops(i)) { row() }
        // The words leave the bubble and become the entry.
        Text(words, style = Type.captionBold, color = c.onLime, modifier = Modifier.padding(start = 10.dp, top = 14.dp).graphicsLayer {
            compositingStrategy = CompositingStrategy.ModulateAlpha
            // Fades without a layer of its own, which would cut it off at the row's edge.
            val u = across(life(), starts[i] - 0.06f, starts[i] + 0.02f); val e = ease(u)
            alpha = if (u <= 0f || u >= 1f) 0f else minOf(u * 8f, (1f - u) * 5f, 1f)
            translationY = -(1f - e) * (58 + i * 74).dp.toPx(); translationX = kotlin.math.sin(e * Math.PI).toFloat() * 34.dp.toPx(); rotationZ = kotlin.math.sin(e * Math.PI).toFloat() * 7f
        }.clip(Radius.pill).background(c.lime).padding(horizontal = 12.dp, vertical = 6.dp))
    }
    Lands(0, "Chai 20") { DemoRow("Chai", "Coffee", "₹20", Modifier.comes(progress, 2)) { PictureTile("☕", colorKey = "peach") } }
    Lands(1, "Uber 180") { DemoRow("Uber", "Transport", "₹180", Modifier.comes(progress, 3)) { BillPicture("Uber", "transport", 40.dp) } }
    if (roomy()) Box {
        Box(Modifier.drops(2)) { DemoRow("Swiggy", "Eating out", "₹349", Modifier.comes(progress, 4)) { BillPicture("Swiggy", "food", 40.dp) } }
        // The screenshot pops up, a light reads down it, and what it says is the entry.
        Row(
            Modifier.matchParentSize().graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                val inn = ease(across(life(), 0.56f, 0.62f)); val out = across(life(), 0.77f, 0.81f)
                alpha = inn * (1f - out); val s = 0.84f + inn * 0.16f; scaleX = s; scaleY = s
            }.clip(Radius.lg).background(Color(0xFFF7F8F0)).drawWithContent {
                drawContent()
                val u = across(life(), 0.63f, 0.77f)
                if (u > 0f && u < 1f) {
                    val x = size.width * (0.5f - 0.5f * kotlin.math.cos(u * 2 * Math.PI).toFloat())
                    drawRect(Color(0xFF8FAE2F), Offset(x - 16.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(32.dp.toPx(), size.height), 0.22f)
                    drawLine(Color(0xFF8FAE2F), Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
                }
            }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(LeftoverIcons.Image, null, tint = Color(0xFF5D6355), modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text("Payment screenshot", style = Type.bodyStrong, color = Color(0xFF20251B))
                Text("Paid to Swiggy", style = Type.small, color = Color(0xFF5D6355))
            }
            Text("₹349", style = Type.bodyExtra, color = Color(0xFF20251B))
        }
    }
}

/** Whether there's height to spare for the parts of an example that are nice to have. */
@Composable
private fun roomy(): Boolean = LocalConfiguration.current.screenHeightDp / LocalDensity.current.fontScale >= 800

/** The days go by. Rent comes round and gets paid, then Netflix, and the goal moves on. */
@Composable
internal fun ComingDemo(progress: () -> Float, life: () -> Float) {
    val c = Leftover.colors
    // Which day it is: three days on to Rent, one more to Netflix.
    fun day() = during(life(), 0.06f, 0.28f) * 3f + during(life(), 0.4f, 0.48f)
    val now by remember(life) { derivedStateOf { (day() + 0.15f).toInt() } }
    val rent by remember(life) { derivedStateOf { life() in 0.35f..0.95f } }
    val netflix by remember(life) { derivedStateOf { life() in 0.55f..0.95f } }
    val saved by remember(life) { derivedStateOf { (during(life(), 0.66f, 0.8f) * 60).toInt() * 100 } }
    fun due(days: Int) = when { days <= 0 -> "Today"; days == 1 -> "Tomorrow"; else -> "In $days days" }
    // Each one gives a shake just before it's paid, like a reminder.
    fun Modifier.rings(from: Float) = graphicsLayer { val u = across(life(), from, from + 0.08f); rotationZ = kotlin.math.sin(u * 6 * Math.PI).toFloat() * 13f * (1f - u); val s = 1f + kotlin.math.sin(u * Math.PI).toFloat() * 0.12f; scaleX = s; scaleY = s }
    Column(Modifier.fillMaxWidth().drawWithContent {
        drawContent()
        repeat(4) { i -> val at = 0.61f + i * 0.04f; toss(across(life(), at, at + 0.1f), Offset(size.width * (0.2f + i * 0.2f), size.height - 150.dp.toPx()), Offset(size.width * (0.55f + i * 0.06f), size.height - 16.dp.toPx()), 8.dp, 26.dp) }
    }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (roomy()) Row(
            Modifier.comes(progress, 0).fillMaxWidth().drawBehind {
                // Today, moving along the week.
                val w = size.width / 7
                drawCircle(c.lime, 17.dp.toPx(), Offset(w * (day() + 0.5f), 17.dp.toPx() - kotlin.math.abs(kotlin.math.sin(day() * Math.PI)).toFloat() * 5.dp.toPx()))
                listOf(3 to rent, 4 to netflix).forEach { (d, paid) -> drawCircle(if (paid) c.lime else Color(0xFFFFC94D), 3.dp.toPx(), Offset(w * (d + 0.5f), 42.dp.toPx())) }
            }.height(48.dp),
        ) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, name ->
                Box(Modifier.weight(1f).height(34.dp), contentAlignment = Alignment.Center) { Text(name, style = Type.captionBold, color = if (i == now) c.onLime else c.muted) }
            }
        }
        DemoRow("Rent", due(3 - now), "₹9,000", Modifier.comes(progress, 1), rent, "Paid") { Box(Modifier.rings(0.27f)) { BillPicture("Rent", "home", 40.dp) } }
        DemoRow("Netflix", due(4 - now), "₹499", Modifier.comes(progress, 2), netflix, "Paid") { Box(Modifier.rings(0.47f)) { BillPicture("Netflix", "tv", 40.dp) } }
        Glass(Modifier.comes(progress, 3)) {
            Box(Modifier.graphicsLayer { val u = across(life(), 0.68f, 0.84f); translationY = -kotlin.math.abs(kotlin.math.sin(u * 3 * Math.PI)).toFloat() * 7.dp.toPx() * (1f - u) }) { PictureTile("🏖️", colorKey = "sky") }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text("Goa trip", style = Type.bodyStrong, color = c.ink)
                    Text("${Money.format(rupees(18_000L + saved))} of ₹30,000", style = Type.small, color = c.muted)
                }
                ProgressBar(0.6f + saved / 30_000f, color = c.heroNumber, track = c.ink.copy(alpha = 0.16f))
            }
        }
    }
}

/** A code to scan, as a picture: the three corners, and a scatter that's the same every time. */
private fun DrawScope.code(ink: Color) {
    val n = 9; val cell = size.width / n
    fun dot(x: Int, y: Int) = drawRect(ink, Offset(x * cell, y * cell), androidx.compose.ui.geometry.Size(cell + 0.5f, cell + 0.5f))
    for (y in 0 until n) for (x in 0 until n) {
        val corner = listOf(0 to 0, 6 to 0, 0 to 6).firstOrNull { (a, b) -> x in a..a + 2 && y in b..b + 2 }
        if (corner != null) { if (!(x == corner.first + 1 && y == corner.second + 1)) dot(x, y) }
        else if (!(x == 3 && y < 3) && !(y == 3 && x < 3) && (x * 7 + y * 11 + x * y) % 5 < 2) dot(x, y)
    }
}

/** Dinner is shared out. Then each friend scans a code, and their part comes back to you. */
@Composable
internal fun SplitDemo(progress: () -> Float, life: () -> Float) {
    fun turnAt(i: Int) = 0.24f + i * 0.3f
    fun paidAt(i: Int) = turnAt(i) + 0.17f
    val back by remember(life) { derivedStateOf { val t = life(); if (t > 0.95f) 0 else (0..1).count { t > paidAt(it) + 0.1f } } }
    fun DrawScope.friend(i: Int) = size.height * (if (i == 0) 0.5f else 0.84f)
    Column(Modifier.fillMaxWidth().drawWithContent {
        drawContent()
        val dinner = Offset(34.dp.toPx(), size.height * 0.16f)
        repeat(2) { i ->
            toss(across(life(), 0.06f + i * 0.05f, 0.18f + i * 0.05f), dinner, Offset(size.width - 32.dp.toPx(), friend(i)), 10.dp, 34.dp)
            toss(across(life(), paidAt(i), paidAt(i) + 0.12f), Offset(size.width - 28.dp.toPx(), friend(i)), dinner, 10.dp, 34.dp)
            ring(across(life(), paidAt(i) + 0.11f, paidAt(i) + 0.2f), dinner, COIN, 30.dp)
        }
    }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DemoRow("Dinner", when (back) { 0 -> "You paid, for 3 people"; 1 -> "₹400 still to come"; else -> "Everyone's paid" }, "₹1,200", Modifier.comes(progress, 0), back == 2) { PictureTile("🍜", colorKey = "peach") }
        listOf("Aarav" to "sky", "Meera" to "lavender").forEachIndexed { i, (name, tint) ->
            val paid by remember(life) { derivedStateOf { life() in paidAt(i)..0.95f } }
            // Their picture turns over to a code, a light reads it, and it turns back.
            fun turned() = ease(across(life(), turnAt(i), turnAt(i) + 0.05f)) - ease(across(life(), paidAt(i) + 0.02f, paidAt(i) + 0.07f))
            val front by remember(life) { derivedStateOf { turned() < 0.5f } }
            DemoRow(name, "owes you", "₹400", Modifier.comes(progress, i + 1), paid, "Settled by UPI") {
                Box(Modifier.size(40.dp).graphicsLayer { rotationY = turned() * 180f; cameraDistance = 14f; val s = 1f + turned() * 0.12f; scaleX = s; scaleY = s }) {
                    if (front) PictureTile(name.take(1), colorKey = tint)
                    else Canvas(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7F8F0)).padding(7.dp)) {
                        code(Color(0xFF20251B))
                        val u = across(life(), turnAt(i) + 0.05f, paidAt(i))
                        if (u > 0f && u < 1f) { val y = size.height * (0.5f - 0.5f * kotlin.math.cos(u * 2 * Math.PI).toFloat()); drawLine(Color(0xFFE4572E), Offset(-3.dp.toPx(), y), Offset(size.width + 3.dp.toPx(), y), 2.dp.toPx()) }
                    }
                }
            }
        }
    }
}

/** A light runs down from one promise to the next, and each comes on as it gets there. */
@Composable
internal fun PrivateDemo(progress: () -> Float, life: () -> Float) {
    val c = Leftover.colors
    val facts: List<Pair<ImageVector, String>> = listOf(
        LeftoverIcons.Shield to "Never online unless you sync", LeftoverIcons.Person to "No bank login, account optional", LeftoverIcons.EyeOff to "No ads, nothing tracked", LeftoverIcons.Lock to "Opens with your fingerprint, if you like",
    )
    fun at(i: Int) = 0.1f + i * 0.17f
    Column(Modifier.fillMaxWidth().drawBehind {
        val x = 20.dp.toPx(); val top = 26.dp.toPx(); val step = (size.height - 2 * top) / facts.lastIndex
        val gone = facts.indices.drop(1).sumOf { ease(across(life(), at(it) - 0.1f, at(it))).toDouble() }.toFloat() * (1f - ease((life() - 0.93f) / 0.06f))
        drawLine(c.ink.copy(alpha = 0.14f * progress()), Offset(x, top), Offset(x, top + step * facts.lastIndex), 2.dp.toPx())
        if (gone > 0f) {
            drawLine(c.lime, Offset(x, top), Offset(x, top + step * gone), 2.dp.toPx())
            if (gone % 1f > 0.02f) { drawCircle(c.lime, 9.dp.toPx(), Offset(x, top + step * gone), 0.25f); drawCircle(c.lime, 4.dp.toPx(), Offset(x, top + step * gone)) }
        }
        facts.indices.forEach { ring(across(life(), at(it), at(it) + 0.12f), Offset(x, top + step * it), c.lime, 38.dp) }
    }, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        facts.forEachIndexed { i, (icon, text) ->
            val lit by remember(life) { derivedStateOf { life() in at(i)..0.95f } }
            val fill by animateColorAsState(if (lit) c.lime else Color(0xFF3A4034), tween(220), label = "lit")
            val size by animateFloatAsState(if (lit) 1f else 0.86f, spring(0.35f, 420f), label = "pop")
            Row(Modifier.comes(progress, i).fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(40.dp).graphicsLayer { scaleX = size; scaleY = size }.clip(Radius.sm).background(fill), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = if (lit) c.onLime else c.heroNumber, modifier = Modifier.size(20.dp).graphicsLayer { rotationY = ease(across(life(), at(i), at(i) + 0.12f)) * 360f })
                }
                Text(text, style = Type.bodyStrong, color = c.ink, modifier = Modifier.graphicsLayer { val u = across(life(), at(i), at(i) + 0.1f); translationX = kotlin.math.sin(u * Math.PI).toFloat() * 7.dp.toPx() })
            }
        }
    }
}
