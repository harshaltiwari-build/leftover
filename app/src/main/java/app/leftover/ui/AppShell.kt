package app.leftover.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.FeatureIcons
import app.leftover.ui.components.FeatureIcon
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

data class Tab(val label: String, val icon: ImageVector, val route: String, val sections: Set<String>)

val tabs = listOf(
    Tab("Today", FeatureIcons.tabs.getValue("Today"), Routes.HOME, setOf(Routes.HOME)),
    Tab("Activity", FeatureIcons.tabs.getValue("Activity"), Routes.ACTIVITY, setOf(Routes.ACTIVITY)),
    Tab("Plan", FeatureIcons.tabs.getValue("Plan"), Routes.PLAN, setOf(Routes.PLAN, Routes.GOALS, Routes.BILLS)),
    Tab("You", FeatureIcons.tabs.getValue("You"), Routes.YOU, setOf(Routes.YOU, Routes.INSIGHTS, Routes.SPLIT)),
)

/**
 * A soft pill of tabs with a round Add button beside it. Only the open tab shows its name, in a white bubble; the
 * others are icons, named for TalkBack and tests. The bar floats: screens leave room at the bottom for it.
 */
@Composable
fun BottomBar(currentRoute: String?, onTab: (String) -> Unit, onAdd: () -> Unit) {
    val c = Leftover.colors
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.weight(1f).height(64.dp)
                .let { if (c.isDark) it else it.shadow(18.dp, Radius.pill, ambientColor = c.ink.copy(alpha = 0.18f), spotColor = c.ink.copy(alpha = 0.18f)) }
                .clip(Radius.pill).background(if (c.isDark) c.surface else c.barPill)
                .border(1.dp, if (c.isDark) c.hairline else Color.White.copy(alpha = 0.7f), Radius.pill)
                .padding(6.dp)
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute in tab.sections
                TabItem(tab, selected, onTab, if (selected) Modifier else Modifier.weight(1f))
            }
        }
        Box(
            Modifier.size(64.dp)
                .let { if (c.isDark) it else it.shadow(14.dp, Radius.pill, ambientColor = c.ink.copy(alpha = 0.3f), spotColor = c.ink.copy(alpha = 0.3f)) }
                .clip(Radius.pill).background(c.chipSelected)
                .clickable(role = Role.Button, onClick = onAdd).semantics { contentDescription = "Add an expense" },
            contentAlignment = Alignment.Center,
        ) { Icon(LeftoverIcons.Plus, null, tint = c.onChipSelected, modifier = Modifier.size(28.dp)) }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, onTab: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    val base = modifier.fillMaxHeight().clip(Radius.pill)
        .clickable(role = Role.Tab) { onTab(tab.route) }
        .semantics { this.selected = selected }
    if (selected) {
        Row(
            base.background(if (c.isDark) c.surfaceAlt else Color.White).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FeatureIcon(tab.icon, c.ink, 22.dp)
            Text(tab.label, style = Type.bodyExtra, color = c.ink, maxLines = 1)
        }
    } else {
        // Icon only; the name is still there for TalkBack.
        Box(base.semantics { text = androidx.compose.ui.text.AnnotatedString(tab.label) }, contentAlignment = Alignment.Center) {
            FeatureIcon(tab.icon, c.ink, 22.dp)
        }
    }
}

/** The "Saved · Undo" message that floats above the bottom bar after a quick save. */
@Composable
fun ToastHost(toast: Toast?, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    AnimatedVisibility(visible = toast != null, enter = slideInVertically { it }, exit = slideOutVertically { it }, modifier = modifier) {
        val shown = toast
        if (shown != null) {
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().heightIn(min = 56.dp).clip(Radius.md).background(c.hero)
                    .border(1.dp, c.hairline, Radius.md).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                    .semantics { contentDescription = "${shown.title}. ${shown.subtitle}" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(LeftoverIcons.Check, null, tint = c.heroNumber, modifier = Modifier.size(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(shown.title, style = Type.bodyExtra, color = c.onHero)
                    Text(shown.subtitle, style = Type.small, color = c.onHeroMuted)
                }
                if (shown.undoTransactionId != null || shown.restore != null || shown.revert != null) {
                    Box(
                        Modifier.height(44.dp).clip(Radius.sm).background(c.lime).clickable(role = Role.Button, onClick = onUndo).padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Undo", style = Type.captionBold, color = c.onLime) }
                }
            }
        }
    }
}
