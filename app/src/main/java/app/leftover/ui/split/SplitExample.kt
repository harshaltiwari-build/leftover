package app.leftover.ui.split

import app.leftover.domain.Buddy
import app.leftover.domain.Mood
import app.leftover.ui.components.BuddyView
import app.leftover.ui.components.LocalBuddy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.domain.SplitExample
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LocalSeat
import app.leftover.ui.components.RollingAmount
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

/** What splitting does, before you've split anything: a picture, a line, and a dinner to try it on. */
@Composable
fun SplitIntro() {
    val c = Leftover.colors
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val you = LocalBuddy.current.keeping
        if (you == null) FriendsAndBill() else BuddiesAndBill(you)
        Text("Split with friends", style = Type.h2, color = c.ink, modifier = Modifier.padding(top = 14.dp).semantics { heading() })
        Text("Keep track of who paid, see everyone's share and settle up.", style = Type.body, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp).padding(horizontal = 36.dp))
    }
    var people by rememberSaveable { mutableIntStateOf(3) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Dinner for friends", style = Type.title, color = c.ink, modifier = Modifier.weight(1f))
            Text("Example", style = Type.caption, color = c.muted)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${app.leftover.domain.Money.format(SplitExample.TOTAL)} between", style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
            Round("−", "One person fewer", people > SplitExample.FEWEST) { people-- }
            Text("$people people", style = Type.bodyStrong, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.width(88.dp))
            Round("+", "One person more", people < SplitExample.MOST) { people++ }
        }
        Divider()
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Each person pays", style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
            RollingAmount(SplitExample.each(people), false, Type.h1, color = c.ink)
        }
    }
}

@Composable
private fun Round(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = Leftover.colors
    Box(
        Modifier.size(44.dp).clip(Radius.pill).background(c.track).clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(symbol, style = Type.title, color = if (enabled) c.ink else c.subtle) }
}

/** Your character between two others, with the dinner bill about to be split. */
@Composable
private fun BuddiesAndBill(you: Buddy) {
    // The three belong together, so they take the page's place as one.
    LocalSeat.current?.let { seat -> androidx.compose.runtime.DisposableEffect(seat) { seat.several(true); onDispose { seat.several(false) } } }
    val (left, right) = listOf(Buddy.CUTTING, Buddy.SAMOSA, Buddy.PENNY).filter { it != you }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
        BuddyView(left, 75.dp, mood = Mood.CALM)
        BuddyView(you, 106.dp)
        BuddyView(right, 75.dp, mood = Mood.CHEERING)
    }
}

/** Three friends round a long bill, in the theme's own tints. */
@Composable
private fun FriendsAndBill() {
    val c = Leftover.colors
    val ink = Color(0xFF20251B)
    Canvas(Modifier.size(width = 216.dp, height = 126.dp)) {
        val u = size.width / 216f
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        face(at(46f, 66f), 31f * u, Color(0xFFB9A8F5), ink, tilt = -10f, glasses = false)
        face(at(170f, 66f), 31f * u, Color(0xFFF2A97E), ink, tilt = 10f, glasses = true)
        face(at(108f, 42f), 38f * u, Color(0xFFD6F478), ink, tilt = 0f, glasses = false)
        // The bill they're holding, torn along the bottom.
        val bill = Path().apply {
            moveTo(72f * u, 66f * u); lineTo(144f * u, 66f * u); lineTo(144f * u, 118f * u)
            for (i in 0 until 6) { lineTo((138f - i * 12f) * u, 124f * u); lineTo((132f - i * 12f) * u, 118f * u) }
            close()
        }
        drawPath(bill, Color.White)
        drawPath(bill, if (c.isDark) Color(0xFFDCDBD0) else ink.copy(alpha = 0.16f), style = Stroke(1.5f * u))
        fun line(y: Float, from: Float, to: Float, color: Color) = drawLine(color, at(from, y), at(to, y), 3.5f * u, StrokeCap.Round)
        line(78f, 84f, 110f, ink.copy(alpha = 0.22f)); line(78f, 124f, 132f, ink.copy(alpha = 0.22f))
        line(89f, 84f, 104f, ink.copy(alpha = 0.22f)); line(89f, 124f, 132f, ink.copy(alpha = 0.22f))
        line(102f, 84f, 100f, ink); line(102f, 118f, 132f, Color(0xFFB7DB3E))
        // Hands over its top edge.
        drawCircle(Color(0xFFB9A8F5), 8f * u, at(72f, 88f)); drawCircle(Color(0xFFF2A97E), 8f * u, at(144f, 88f))
    }
}

private fun DrawScope.face(middle: Offset, r: Float, skin: Color, ink: Color, tilt: Float, glasses: Boolean) = rotate(tilt, middle) {
    drawCircle(skin, r, middle)
    val eyes = r * 0.36f
    val level = middle.y - r * 0.12f
    listOf(-1, 1).forEach { side ->
        val eye = Offset(middle.x + side * eyes, level)
        drawCircle(ink, r * 0.085f, eye)
        if (glasses) drawCircle(ink, r * 0.25f, eye, style = Stroke(r * 0.07f))
        drawCircle(Color.White.copy(alpha = 0.35f), r * 0.12f, Offset(middle.x + side * r * 0.62f, middle.y + r * 0.16f))
    }
    if (glasses) drawLine(ink, Offset(middle.x - eyes + r * 0.25f, level), Offset(middle.x + eyes - r * 0.25f, level), r * 0.07f)
    drawArc(ink, 20f, 140f, false, Offset(middle.x - r * 0.2f, middle.y - r * 0.02f), Size(r * 0.4f, r * 0.32f), style = Stroke(r * 0.08f, cap = StrokeCap.Round))
}
