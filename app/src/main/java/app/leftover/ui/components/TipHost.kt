package app.leftover.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.domain.TipPage
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.rememberReduceMotion
import kotlin.math.roundToInt

/** Where the things a tip can point at are on screen. */
class TipSpots { val at = mutableStateMapOf<String, Rect>() }

/** Set only while tips are waiting, so nothing is measured for them the rest of the time. */
val LocalTipSpots = staticCompositionLocalOf<TipSpots?> { null }

/** Marks what a tip named [key] lights up. */
@Composable
fun Modifier.tipSpot(key: String): Modifier {
    val spots = LocalTipSpots.current ?: return this
    return onGloballyPositioned { val now = it.boundsInRoot(); if (now.width > 0f && spots.at[key] != now) spots.at[key] = now }
}

/** A page's first-time tips: the page dims, one thing at a time stays lit, and your character says what it's for. */
@Composable
fun TipHost(page: TipPage, spots: TipSpots, onDone: () -> Unit) {
    val c = Leftover.colors
    val still = rememberReduceMotion()
    var step by rememberSaveable(page) { mutableIntStateOf(0) }
    val tip = page.tips[step.coerceIn(page.tips.indices)]
    val last = step >= page.tips.lastIndex
    val lit = tip.spot?.let { spots.at[it] }
    BackHandler { onDone() }

    val shown = remember(page) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(page) { shown.animateTo(1f, tween(Motion.ENTER_MS, easing = Motion.settle)) }
    // The light slides from one thing to the next.
    val hole = remember(page) { mutableStateOf<Animatable<Rect, *>?>(null) }
    LaunchedEffect(lit) {
        if (lit == null) return@LaunchedEffect
        val from = hole.value
        if (from == null || still) hole.value = Animatable(lit, Rect.VectorConverter) else from.animateTo(lit, tween(Motion.ENTER_MS, easing = Motion.settle))
    }

    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = if (last) "Got it" else "Next") { if (last) onDone() else step++ }
            .drawBehind {
                val around = if (lit == null) null else hole.value?.value
                val dim = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    around?.let { addRoundRect(RoundRect(it.inflate(4.dp.toPx()), CornerRadius(18.dp.toPx()))) }
                }
                drawPath(dim, Color.Black.copy(alpha = 0.72f))
                around?.inflate(4.dp.toPx())?.let { drawRoundRect(Color(0xFFD6F478), it.topLeft, it.size, CornerRadius(18.dp.toPx()), style = Stroke(2.dp.toPx())) }
            },
    ) {
        Box(Modifier.fillMaxSize().layout { measurable, limits ->
            val card = measurable.measure(limits.copy(minWidth = 0, minHeight = 0))
            layout(limits.maxWidth, limits.maxHeight) {
                // Under what's lit when there's room there, otherwise above it, and never off the screen.
                val gap = 20.dp.roundToPx()
                val y = when {
                    lit == null -> (limits.maxHeight - card.height) * 3 / 5
                    lit.center.y < limits.maxHeight / 2f -> lit.bottom.roundToInt() + gap
                    else -> lit.top.roundToInt() - gap - card.height
                }
                card.place((limits.maxWidth - card.width) / 2, y.coerceIn(0, (limits.maxHeight - card.height).coerceAtLeast(0)))
            }
        }) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 20.dp).widthIn(max = 440.dp)) {
                // When your picture is the same character it's on the page already.
                LocalBuddy.current.let { it.buddy.takeIf { _ -> it.picture == null } }?.let { BuddyView(it, 78.dp, Modifier.padding(start = 14.dp), tip.mood, shadow = false, calm = true) }
                Column(
                    Modifier.fillMaxWidth().clip(Radius.xl).background(c.surface).padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(tip.title, style = Type.h2, color = c.ink, modifier = Modifier.semantics { heading() })
                    Text(tip.text, style = Type.body, color = c.muted, modifier = Modifier.padding(end = 8.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (page.tips.size > 1) "${step + 1} of ${page.tips.size}" else "", style = Type.caption, color = c.muted, modifier = Modifier.weight(1f))
                        if (!last) Box(Modifier.heightIn(min = 44.dp).clip(Radius.pill).clickable(role = Role.Button, onClick = onDone).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text("Skip", style = Type.captionBold, color = c.muted)
                        }
                        Box(
                            Modifier.heightIn(min = 44.dp).clip(Radius.pill).background(c.lime).clickable(role = Role.Button) { if (last) onDone() else step++ }.padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(if (last) "Got it" else "Next", style = Type.captionBold, color = c.onLime) }
                    }
                }
            }
        }
    }
}
