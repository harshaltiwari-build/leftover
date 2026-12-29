package app.leftover.ui.plan

import app.leftover.ui.theme.rememberGrowOnSight
import app.leftover.ui.theme.Motion
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.domain.GoalMonth
import app.leftover.domain.Money
import app.leftover.domain.Paise
import app.leftover.ui.components.Amount
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortMonth = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
private val longMonth = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/** What was saved by the end of each month, climbing toward the target line, and the months listed below. */
@Composable
fun GoalMonthsCard(months: List<GoalMonth>, target: Paise, hidden: Boolean) {
    if (months.isEmpty()) return
    val c = Leftover.colors
    // Three slots at least, so a new goal's first bar isn't a wall.
    val slots = maxOf(months.size, 3)
    val top = maxOf(target, months.maxOf { it.total }, 1L).toFloat()
    val sight = rememberGrowOnSight()
    val drawn = sight.progress
    val spoken = months.joinToString("; ") { "${it.month.format(longMonth)} ${Money.display(it.total, hidden)}" }
    Card(shape = Radius.xl, padding = PaddingValues(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Month by month", style = Type.title, color = c.ink)
            Text("┄ target ${Money.display(target, hidden)}", style = Type.small, color = c.muted)
        }
        Column(Modifier.semantics { contentDescription = "Saved by month: $spoken" }) {
            Canvas(sight.modifier.fillMaxWidth().height(130.dp)) {
                val room = size.height - 12.dp.toPx()
                val slot = size.width / slots
                val bar = minOf(slot * 0.56f, 40.dp.toPx())
                fun y(value: Paise) = size.height - room * (value.coerceAtLeast(0) / top)
                months.forEachIndexed { i, m ->
                    val h = ((size.height - y(m.total)) * Motion.barProgress(drawn.value, i, months.size)).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(if (i == months.lastIndex) c.ink else c.ink.copy(alpha = 0.28f), Offset(slot * i + (slot - bar) / 2, size.height - h), Size(bar, h), CornerRadius(6.dp.toPx()))
                }
                drawLine(c.muted, Offset(0f, y(target)), Offset(size.width, y(target)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
            }
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                repeat(slots) { i -> Text(months.getOrNull(i)?.month?.format(shortMonth).orEmpty(), style = if (i == months.lastIndex) Type.smallBold else Type.small, color = if (i == months.lastIndex) c.ink else c.muted, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f)) }
            }
        }
        months.reversed().take(6).forEach { m ->
            Divider()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(m.month.format(longMonth), style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                if (m.added == 0L) Text("Nothing added", style = Type.caption, color = c.muted)
                else Amount(m.added, hidden, Type.bodyExtra, color = if (m.added > 0) c.positive else c.ink, signed = true)
            }
        }
    }
}
