package app.leftover.ui.insights

import app.leftover.ui.theme.rememberGrowOnSight
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.domain.Money
import app.leftover.domain.RangePreset
import app.leftover.domain.RangeReport
import app.leftover.domain.ReportBucket
import app.leftover.ui.UiFormat
import app.leftover.ui.activity.icon
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.EntryTile
import app.leftover.ui.components.ProgressBar
import app.leftover.ui.components.Section
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

/** One dot for each month, joined up. The last stretch is dotted, because this month isn't over. */
@Composable
internal fun MonthLine(months: List<ReportBucket>, hidden: Boolean, before: LineBefore = remember { LineBefore() }) {
    if (months.size < 2 || months.all { it.spent <= 0 }) return
    val c = Leftover.colors
    val peak = months.maxOf { it.spent }.coerceAtLeast(1L).toFloat()
    val shape = months.mapIndexed { i, m -> Offset((i + 0.5f) / months.size, m.spent.coerceAtLeast(0) / peak) }
    val line = before.reshape(shape)
    val spoken = months.joinToString("; ") { "${it.label} ${Money.display(it.spent, hidden)}" }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).semantics(mergeDescendants = true) { contentDescription = "Spent by month: $spoken" }) {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val inset = 9.dp.toPx()
            fun place(x: Float) = Offset(size.width * x, size.height - inset - (size.height - 2 * inset) * line.heightAt(x))
            fun at(i: Int) = place(shape[i].x)
            fun path(from: Float, to: Float) = Path().apply { line.stops(from, to).forEachIndexed { n, x -> place(x).let { if (n == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            val ongoing = shape[shape.lastIndex - 1].x
            drawPath(path(shape.first().x, ongoing), c.ink, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path(ongoing, shape.last().x), c.ink, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 6.dp.toPx()))))
            months.indices.forEach { i ->
                val last = i == months.lastIndex
                drawCircle(c.ground, if (last) 8.dp.toPx() else 5.dp.toPx(), at(i))
                drawCircle(if (last) c.heroNumber else c.ink, if (last) 5.dp.toPx() else 3.dp.toPx(), at(i))
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            months.forEachIndexed { i, m ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (months.size > 6) m.label.take(1) else m.label, style = Type.small, color = c.muted)
                    if (months.size <= 6) Text(if (hidden) "••" else Money.compact(m.spent), style = Type.smallBold, color = if (i == months.lastIndex) c.heroNumber else c.ink, maxLines = 1)
                }
            }
        }
    }
}

/** The last seven days, a bar each, with today picked out. */
@Composable
internal fun LastSevenDays(week: RangeReport, hidden: Boolean) {
    if (week.spent <= 0) return
    val c = Leftover.colors
    val sight = rememberGrowOnSight()
    val drawn = sight.progress
    val top = week.buckets.maxOf { it.spent }.coerceAtLeast(1L).toFloat()
    val spoken = week.buckets.joinToString("; ") { "${it.label} ${Money.display(it.spent, hidden)}" }
    Section {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Last 7 days", style = Type.title, color = c.ink, modifier = Modifier.weight(1f))
            Text("${Money.display(week.spent, hidden)} in all", style = Type.caption, color = c.muted)
        }
        Row(sight.modifier.fillMaxWidth().padding(top = 14.dp).semantics(mergeDescendants = true) { contentDescription = "Spent by day: $spoken" }, verticalAlignment = Alignment.Bottom) {
            week.buckets.forEachIndexed { i, day ->
                val today = i == week.buckets.lastIndex
                Column(Modifier.weight(1f).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (day.spent > 0 && !hidden) Text(Money.compact(day.spent), style = Type.smallBold, color = c.ink, maxLines = 1)
                    Canvas(Modifier.fillMaxWidth().height(if (day.spent > 0) (12 + 78 * (day.spent / top)).dp else 4.dp)) {
                        val w = if (day.spent > 0) 18.dp.toPx() else 10.dp.toPx()
                        val h = (size.height * (if (day.spent > 0) Motion.barProgress(drawn.value, i, week.buckets.size) else 1f)).coerceAtLeast(3.dp.toPx())
                        drawRoundRect(if (day.spent <= 0) c.track else if (today) c.limeDeep else c.ink.copy(alpha = 0.32f), Offset((size.width - w) / 2, size.height - h), Size(w, h), CornerRadius(5.dp.toPx()))
                    }
                    Text(if (today) "Today" else day.label, style = if (today) Type.smallBold else Type.small, color = if (today) c.ink else c.muted, maxLines = 1)
                }
            }
        }
    }
}

/** The three biggest single spends of the period, or six if you ask. */
@Composable
internal fun BiggestSpends(report: RangeReport, snapshot: Snapshot, hidden: Boolean) {
    val c = Leftover.colors
    var more by rememberSaveable { mutableStateOf(false) }
    val six = report.biggest(6)
    if (six.isEmpty()) return
    Section {
        Text("Biggest spends", style = Type.title, color = c.ink, modifier = Modifier.padding(bottom = 4.dp))
        six.take(if (more) 6 else 3).forEachIndexed { i, tx ->
            if (i > 0) Divider(Modifier.padding(start = 52.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EntryTile(tx.merchant, UiFormat.iconKey(tx, snapshot.ledger), UiFormat.colorKey(tx, snapshot.ledger), note = tx.note)
                Column(Modifier.weight(1f)) {
                    val title = UiFormat.title(tx, snapshot.ledger)
                    val category = snapshot.ledger.category(tx.categoryId)?.name ?: "No category"
                    Text(title, style = Type.bodyStrong, color = c.ink, maxLines = 1)
                    // Without a place, the title is already the category: don't say it twice.
                    Text(listOfNotNull(category.takeIf { it != title }, UiFormat.dayMonth(UiFormat.date(tx))).joinToString(" · "), style = Type.small, color = c.muted, maxLines = 1)
                }
                Text(Money.display(RangeReport.ownShare(tx), hidden), style = Type.bodyExtra, color = c.ink)
            }
        }
        if (six.size > 3) Box(
            Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 48.dp).clip(Radius.pill).background(c.track).clickable(role = Role.Button) { more = !more }, contentAlignment = Alignment.Center,
        ) { Text(if (more) "Show top 3" else "Show top ${six.size}", style = Type.captionBold, color = c.ink, textAlign = TextAlign.Center) }
    }
}

/** Which account the money left from. */
@Composable
internal fun ByAccount(report: RangeReport, hidden: Boolean) {
    val c = Leftover.colors
    val top = report.accounts.first().spent.coerceAtLeast(1L).toFloat()
    Section {
        Text("By account", style = Type.title, color = c.ink)
        val lines = report.accounts.map { Triple(it.account.name, it.spent, it.account.type.icon()) } + listOfNotNull(report.paidByFriends.takeIf { it > 0 }?.let { Triple("Your share, paid by friends", it, LeftoverIcons.People) })
        lines.forEach { (name, spent, icon) ->
            Row(Modifier.fillMaxWidth().padding(top = 14.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(42.dp).clip(Radius.md).background(c.track), contentAlignment = Alignment.Center) { Icon(icon, null, tint = c.ink, modifier = Modifier.size(20.dp)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(name, style = Type.bodyStrong, color = c.ink, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(Money.display(spent, hidden), style = Type.bodyExtra, color = c.ink)
                    }
                    ProgressBar(spent / top, color = c.limeDeep, track = Color.Transparent, height = 5.dp)
                }
            }
        }
    }
}

/** The periods as words on the ink, with the calendar at the end for dates of your own. */
@Composable
internal fun PeriodRow(preset: RangePreset, onPick: (RangePreset) -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(Modifier.weight(1f)) {
            items(RangePreset.entries.filter { it != RangePreset.CUSTOM }) { p ->
                val on = p == preset
                Box(
                    Modifier.heightIn(min = 44.dp).clip(Radius.pill).background(if (on) c.lime else Color.Transparent).selectable(on, role = Role.RadioButton) { onPick(p) }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(p.label, style = Type.captionBold, color = if (on) c.onLime else c.muted) }
            }
        }
        val own = preset == RangePreset.CUSTOM
        Box(
            Modifier.size(44.dp).clip(Radius.pill).background(if (own) c.lime else c.surface).selectable(own, role = Role.RadioButton) { onPick(RangePreset.CUSTOM) }.semantics { contentDescription = RangePreset.CUSTOM.label },
            contentAlignment = Alignment.Center,
        ) { Icon(LeftoverIcons.Calendar, null, tint = if (own) c.onLime else c.ink, modifier = Modifier.size(19.dp)) }
    }
}

/** How your goals are doing, in a line, or a way to start one. */
@Composable
internal fun GoalsLine(snapshot: Snapshot, hidden: Boolean, onOpen: () -> Unit) {
    val c = Leftover.colors
    val goals = snapshot.goals.filter { !it.archived }
    Section {
        Text("Goals", style = Type.title, color = c.ink)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (goals.isEmpty()) "No goals yet" else "${Money.display(goals.sumOf { snapshot.ledger.goalSaved(it.id) }, hidden)} saved of ${Money.display(goals.sumOf { it.target }, hidden)}",
                style = Type.body, color = c.muted, modifier = Modifier.weight(1f),
            )
            Chip(if (goals.isEmpty()) "Set a goal" else "See goals", false, onOpen, role = Role.Button)
        }
    }
}
