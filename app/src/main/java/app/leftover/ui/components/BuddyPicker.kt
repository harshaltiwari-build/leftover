package app.leftover.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.domain.Buddy
import app.leftover.domain.BuddyShelf
import app.leftover.domain.Mood
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import kotlinx.coroutines.delay

/** The chosen character, big. A new one hops in cheering, then settles. */
@Composable
fun BuddyStage(buddy: Buddy?, size: Dp, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AnimatedContent(
            buddy, transitionSpec = { (fadeIn(tween(200)) + scaleIn(tween(Motion.ENTER_MS, easing = Motion.settle), 0.7f)) togetherWith fadeOut(tween(120)) }, label = "stage",
        ) { shown ->
            if (shown == null) Box(Modifier.size(size), contentAlignment = Alignment.Center) { Icon(LeftoverIcons.EyeOff, null, tint = c.muted, modifier = Modifier.size(size * 0.3f)) }
            else {
                var mood by remember { mutableStateOf(Mood.CHEERING) }
                LaunchedEffect(shown) { delay(1_600); mood = Mood.HAPPY }
                BuddyView(shown, size, mood = mood, shadow = false)
            }
        }
        Text(buddy?.label ?: "No character", style = Type.h2, color = c.ink)
        Text(buddy?.about ?: "Just your numbers.", style = Type.caption, color = c.muted, textAlign = TextAlign.Center)
    }
}

/** Every character on its shelf, and a way to have none. */
@Composable
fun BuddyShelves(chosen: Buddy?, onChoose: (Buddy?) -> Unit, modifier: Modifier = Modifier) {
    val columns = if (LocalDensity.current.fontScale >= 1.3f) 3 else 4
    Column(modifier, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        BuddyShelf.entries.forEach { shelf ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(shelf.label, style = Type.title, color = Leftover.colors.ink, modifier = Modifier.semantics { heading() })
                TileGrid(Buddy.entries.filter { it.shelf == shelf }, columns, rowGap = 6.dp) { b -> BuddyTile(b, b == chosen, Modifier.weight(1f)) { onChoose(b) } }
            }
        }
        LButton(if (chosen == null) "No character chosen" else "Go without a character", { onChoose(null) }, kind = ButtonKind.Outline, enabled = chosen != null, height = 48.dp)
    }
}

@Composable
private fun BuddyTile(buddy: Buddy, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Leftover.colors
    Column(
        modifier.clip(Radius.md).background(if (on) c.surface else c.surfaceAlt).border(if (on) 2.dp else 0.dp, if (on) c.ink else c.surfaceAlt, Radius.md)
            .selectable(on, role = Role.RadioButton, onClick = onClick).heightIn(min = 92.dp).padding(vertical = 8.dp).semantics { contentDescription = "${buddy.label}. ${buddy.about}" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Only the chosen one moves, so a wall of them stays calm and light to draw.
        BuddyView(buddy, 60.dp, still = !on, shadow = false)
        Text(buddy.label, style = Type.tab, color = if (on) c.ink else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
