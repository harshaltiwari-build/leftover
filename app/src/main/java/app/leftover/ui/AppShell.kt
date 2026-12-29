package app.leftover.ui

import app.leftover.ui.components.tipSpot
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.ui.components.FeatureIcon
import app.leftover.ui.theme.FeatureIcons
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.ticking
import app.leftover.ui.theme.Buzz
import app.leftover.ui.theme.rememberHaptics
import androidx.compose.runtime.LaunchedEffect
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.pressScale

data class Tab(val label: String, val icon: ImageVector, val route: String, val sections: Set<String>)

val tabs = listOf(
    Tab("Today", FeatureIcons.tabs.getValue("Today"), Routes.HOME, setOf(Routes.HOME)),
    Tab("Money", FeatureIcons.tabs.getValue("Money"), Routes.ACTIVITY, setOf(Routes.ACTIVITY, Routes.INSIGHTS)),
    Tab("Plan", FeatureIcons.tabs.getValue("Plan"), Routes.PLAN, setOf(Routes.PLAN, Routes.GOALS, Routes.BILLS)),
    Tab("People", FeatureIcons.tabs.getValue("People"), Routes.SPLIT, setOf(Routes.SPLIT)),
)

/** The floating bar's measurements, shared with the screens that open out of its Add button. */
object BarSize {
    val height = 74.dp
    /** Add and voice are the same size, side by side in the middle, with [gap] between them. */
    val addSize = 52.dp
    val gap = 5.dp
    /** Corners: round on the outside of the pair, tight where the two meet. */
    val outer = 18.dp
    val inner = 8.dp
    /** Space between the bar and the edges of the screen. */
    val side = 14.dp
    val bottom = 10.dp
}

/**
 * One floating bar: two named tabs, Add and voice joined as a pair, then two more tabs. Voice starts listening straight
 * away. Each tab is one question: can I spend, where did it go, what's coming, who owes whom. Screens leave room at the
 * bottom so their last row scrolls clear of it.
 */
@Composable
fun BottomBar(currentRoute: String?, onTab: (String) -> Unit, onAdd: () -> Unit, onVoice: () -> Unit = {}) {
    val c = Leftover.colors
    val open = tabs.indexOfFirst { currentRoute in it.sections }
    // The page fades out behind the bar, so rows passing under it don't compete with the labels.
    val fade = Brush.verticalGradient(listOf(c.ground.copy(alpha = 0f), c.ground.copy(alpha = 0.92f)))
    Box(Modifier.fillMaxWidth().background(fade).navigationBarsPadding().padding(horizontal = BarSize.side).padding(top = 20.dp, bottom = BarSize.bottom)) {
        Row(
            // A soft shadow in light, and a hairline edge that also shows in dark.
            Modifier.tipSpot("bar").fillMaxWidth().height(BarSize.height).shadow(14.dp, Radius.xl, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
                .clip(Radius.xl).background(c.barPill).border(1.dp, c.hairline, Radius.xl).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, tab ->
                if (i == tabs.size / 2) AddPair(onAdd, onVoice)
                TabItem(tab, i == open, onTab, Modifier.weight(1f))
            }
        }
    }
}

private val leftHalf = RoundedCornerShape(topStart = BarSize.outer, bottomStart = BarSize.outer, topEnd = BarSize.inner, bottomEnd = BarSize.inner)
private val rightHalf = RoundedCornerShape(topStart = BarSize.inner, bottomStart = BarSize.inner, topEnd = BarSize.outer, bottomEnd = BarSize.outer)

/** Add and voice, two halves of one block. Holding Add listens too. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AddPair(onAdd: () -> Unit, onVoice: () -> Unit) {
    val c = Leftover.colors
    val add = remember { MutableInteractionSource() }
    val voice = remember { MutableInteractionSource() }
    Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(BarSize.gap)) {
        Box(
            Modifier.tipSpot("add").pressScale(add, 0.92f).size(BarSize.addSize).clip(leftHalf).background(c.hero)
                .combinedClickable(add, LocalIndication.current, role = Role.Button, onLongClickLabel = "Say it", onLongClick = onVoice, onClick = ticking(onAdd))
                .semantics { contentDescription = "Add an expense" },
            contentAlignment = Alignment.Center,
        ) { Icon(LeftoverIcons.Plus, null, tint = c.heroNumber, modifier = Modifier.size(26.dp)) }
        // In dark, Add is the lime half, so voice is the pale lavender one.
        Box(
            Modifier.tipSpot("voice").pressScale(voice, 0.92f).size(BarSize.addSize).clip(rightHalf).background(if (c.isDark) c.lavenderInk else c.lime)
                .clickable(voice, LocalIndication.current, role = Role.Button, onClick = ticking(onVoice))
                .semantics { contentDescription = "Add by voice" },
            contentAlignment = Alignment.Center,
        ) { Icon(LeftoverIcons.Mic, null, tint = if (c.isDark) c.lavender else c.onLime, modifier = Modifier.size(25.dp)) }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, onTab: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    val press = remember { MutableInteractionSource() }
    val on by animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "tab")
    Column(
        modifier.fillMaxHeight().clickable(press, indication = null, role = Role.Tab, onClick = ticking { onTab(tab.route) })
            .semantics { this.selected = selected }.pressScale(press, 0.92f),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        // The open tab's icon sits on a lime patch that grows out from its middle.
        Box(
            Modifier.size(48.dp, 30.dp).drawBehind {
                if (on > 0f) { val w = size.width * (0.5f + 0.5f * on); drawRoundRect(c.lime, Offset((size.width - w) / 2, 0f), Size(w, size.height), CornerRadius(12.dp.toPx()), alpha = on) }
            },
            contentAlignment = Alignment.Center,
        ) {
            FeatureIcon(tab.icon, c.muted, 24.dp, Modifier.graphicsLayer { alpha = 1f - on })
            Icon(FeatureIcons.tabsSolid.getValue(tab.label), null, tint = c.onLime, modifier = Modifier.size(24.dp).graphicsLayer { alpha = on })
        }
        Text(tab.label, style = Type.tab, color = lerp(c.muted, c.ink, on), maxLines = 1)
    }
}

/** The "Saved · Undo" pill that drops in from the top after a quick save, clear of the bar and whatever you're reading. */
@Composable
fun ToastHost(toast: Toast?, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    // Kept while it slides away, so it doesn't vanish first.
    var last by remember { mutableStateOf(toast) }
    if (toast != null) last = toast
    // Something was saved: you feel it as well as see it.
    val haptics = rememberHaptics()
    LaunchedEffect(toast) { if (toast?.undoTransactionId != null || toast?.undoTransactionIds?.isNotEmpty() == true) haptics.play(Buzz.DONE) }
    AnimatedVisibility(visible = toast != null, enter = slideInVertically { -it }, exit = slideOutVertically { -it }, modifier = modifier) {
        val shown = last
        if (shown != null) {
            Row(
                Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = 420.dp).shadow(12.dp, Radius.pill).clip(Radius.pill).background(c.surface)
                    .border(1.dp, c.hairline, Radius.pill).heightIn(min = 52.dp).padding(start = 8.dp, end = 5.dp, top = 5.dp, bottom = 5.dp)
                    .semantics { contentDescription = "${shown.title}. ${shown.subtitle}" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(34.dp).clip(Radius.pill).background(c.lime), contentAlignment = Alignment.Center) { val pal = app.leftover.ui.components.LocalBuddy.current.keeping; if (pal != null && shown.undoTransactionId ?: shown.undoTransactionIds.firstOrNull() != null) app.leftover.ui.components.BuddyView(pal, 30.dp, mood = app.leftover.domain.Mood.CHEERING, shadow = false) else Icon(LeftoverIcons.Check, null, tint = c.onLime, modifier = Modifier.size(17.dp)) }
                Column(Modifier.weight(1f, fill = false).padding(end = 6.dp)) {
                    Text(shown.title, style = Type.captionBold, color = c.ink)
                    if (shown.subtitle.isNotBlank()) Text(shown.subtitle, style = Type.small, color = c.muted)
                }
                if (shown.undoTransactionId != null || shown.undoTransactionIds.isNotEmpty() || shown.restore != null || shown.revert != null) {
                    Box(
                        Modifier.height(44.dp).clip(Radius.pill).background(c.chipSelected).clickable(role = Role.Button, onClick = onUndo).padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Undo", style = Type.captionBold, color = c.onChipSelected) }
                }
            }
        }
    }
}
