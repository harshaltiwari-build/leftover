package app.leftover.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.ticking
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.pressScale

/**
 * A picture with its name under it, for picking categories and places. The picked one gets a ring. [opened] is null for
 * a tile that picks, or whether the places under it are showing for one that opens.
 */
@Composable
fun PickTile(
    name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 56.dp, faded: Boolean = false,
    opened: Boolean? = null, quiet: Boolean = false, caption: String = "", role: Role = Role.RadioButton, tile: @Composable (Dp) -> Unit,
) {
    val c = Leftover.colors
    val press = remember { MutableInteractionSource() }
    Column(
        modifier.fillMaxWidth().pressScale(press, 0.92f).graphicsLayer { alpha = if (faded) 0.42f else 1f }
            .selectable(selected, press, indication = null, role = if (opened != null) Role.Button else role, onClick = ticking(onClick))
            .semantics { if (opened != null) stateDescription = if (opened) "Showing its places" else "Opens its places" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.border(2.dp, if (selected) c.ink else Color.Transparent, RoundedCornerShape((size + 8.dp) * 0.3f)).padding(4.dp), contentAlignment = Alignment.Center) { tile(size) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            // One word stays in one piece, a little smaller if it has to be; two words may take two lines.
            androidx.compose.foundation.text.BasicText(
                name, style = (if (selected) Type.smallBold else Type.small).copy(color = if (quiet) c.muted else c.ink, textAlign = TextAlign.Center),
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = Type.small.fontSize, stepSize = 0.5.sp),
                maxLines = if (' ' in name) 2 else 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            if (opened != null) Icon(LeftoverIcons.ChevronDown, null, tint = c.muted, modifier = Modifier.padding(start = 2.dp).size(12.dp).graphicsLayer { if (opened) rotationZ = 180f })
        }
        if (caption.isNotEmpty()) Text(caption, style = Type.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The dashed tile that makes something new. */
@Composable
fun DashedTile(size: Dp, icon: ImageVector = LeftoverIcons.Plus) {
    val c = Leftover.colors
    Box(
        Modifier.size(size).drawBehind {
            val edge = 1.4.dp.toPx()
            drawRoundRect(
                c.ink.copy(alpha = 0.28f), topLeft = androidx.compose.ui.geometry.Offset(edge / 2, edge / 2), size = androidx.compose.ui.geometry.Size(this.size.width - edge, this.size.height - edge),
                cornerRadius = CornerRadius(size.toPx() * 0.3f), style = Stroke(edge, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.5.dp.toPx()))),
            )
        },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = c.muted, modifier = Modifier.size(size * 0.36f)) }
}
