package app.leftover.ui.insights

import app.leftover.ui.theme.rememberGrowOnSight
import app.leftover.ui.theme.Motion
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.leftover.data.Snapshot
import app.leftover.data.db.TxFeeling
import app.leftover.domain.DateSpan
import app.leftover.domain.Money
import app.leftover.domain.RangePreset
import app.leftover.domain.RangeReport
import app.leftover.domain.ReportCsv
import app.leftover.ui.UiFormat
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.DateRangeSheet
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.components.Travels
import app.leftover.ui.components.travels
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Everything about where your money went, on one page. This cycle also shows its pace, budgets and trend; any other period
 * works too, from "Today" to "This year" or dates you pick. Every chart can be read as a table instead, and the whole report
 * exports as a PDF, Excel file or CSV through the share sheet.
 */
@Composable
fun ReportsScreen(snapshot: Snapshot, onBack: () -> Unit, onOpenRecap: () -> Unit = {}, onOpenGoals: () -> Unit = {}) {
    val c = Leftover.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hidden = snapshot.settings.hideBalances
    var preset by rememberSaveable { mutableStateOf(RangePreset.THIS_CYCLE) }
    var customStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEnd by rememberSaveable { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf(false) }
    var asTable by rememberSaveable { mutableStateOf(false) }
    var includeNotes by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val span = if (preset == RangePreset.CUSTOM && customStart != null && customEnd != null) DateSpan(LocalDate.ofEpochDay(customStart!!), LocalDate.ofEpochDay(customEnd!!))
    else preset.span(snapshot.today, snapshot.cycle)
    val report = remember(snapshot.ledger, span) { RangeReport.build(snapshot.ledger, span) }

    fun share(file: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = mime; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, title))
    }

    app.leftover.ui.components.InkPage(
        onBack = onBack,
        peek = true, refresh = span, scene = app.leftover.domain.Scene.REPORTS,
        pinned = { c -> Text("Spent, ${span.label()}", style = Type.small, color = c.muted, modifier = Modifier.travels(Travels.LABEL)); Text(Money.display(report.spent, hidden), style = Type.h2, color = c.heroNumber, modifier = Modifier.travels(Travels.NUMBER)) },
        head = { c ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            app.leftover.ui.components.BackButton(onBack)
            Text("Reports", style = Type.h2, color = c.ink, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            // The title and the recap button come first: on a narrow phone or with large text there's no room for all three.
            val room = androidx.compose.ui.platform.LocalConfiguration.current.run { screenWidthDp / fontScale }
            if (room >= 400 || room >= 330 && snapshot.ledger.totalSpent(snapshot.cycle.previous()) <= 0) app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.REPORTS)
            // A recap of a cycle with nothing in it would be five empty cards.
            if (snapshot.ledger.totalSpent(snapshot.cycle.previous()) > 0) Text(
                "${snapshot.cycle.previous().start.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)} recap", style = Type.captionBold, color = c.ink,
                modifier = Modifier.clip(Radius.pill).background(c.surface).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpenRecap).padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
        Text("Spent, ${span.label()}", style = Type.body, color = c.muted, modifier = Modifier.padding(top = 14.dp).travels(Travels.LABEL))
        app.leftover.ui.components.RollingAmount(report.spent, hidden, Type.display48, color = c.heroNumber)
        Text("${span.days} ${if (span.days == 1) "day" else "days"} · ${report.entries.size} ${if (report.entries.size == 1) "spend" else "spends"}" + comparison(report, hidden), style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 4.dp))
        val before = remember { LineBefore() }
        Column(Modifier.animateContentSize(tween(Motion.ENTER_MS, easing = Motion.settle))) {
            if (preset == RangePreset.THIS_CYCLE) SpendingPaceChart(snapshot, hidden, before = before)
            if (preset.byMonth) MonthLine(remember(snapshot.ledger, span) { RangeReport.months(snapshot.ledger, span) }, hidden, before)
        }
        PeriodRow(preset) { p -> if (p == RangePreset.CUSTOM) picking = true else preset = p }
        },
    ) {
            SummaryGrid(report, hidden)

            val now = preset == RangePreset.THIS_CYCLE
            if (report.categories.isEmpty()) app.leftover.ui.components.Section {
                app.leftover.ui.components.SceneBuddy(app.leftover.domain.Scene.NOTHING_SPENT, 92.dp)
                Text("Nothing spent on these dates", style = Type.title, color = c.ink)
                Text("Try other dates above, or pick your own with the calendar.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 4.dp))
            } else WhereItWent(snapshot, report, hidden, now)

            if (now) LastSevenDays(remember(snapshot.ledger) { RangeReport.build(snapshot.ledger, RangePreset.LAST_7.span(snapshot.today, snapshot.cycle)) }, hidden)

            BiggestSpends(report, snapshot, hidden)

            if (report.accounts.isNotEmpty()) ByAccount(report, hidden)

            GoalsLine(snapshot, hidden, onOpenGoals)

            if (now) CycleProgress(snapshot, hidden)

            // A chart of zeros says nothing the page hasn't already.
            if (report.buckets.any { it.income != 0L || it.spent != 0L }) app.leftover.ui.components.Section {
                Text("Money in and out", style = Type.title, color = c.ink)
                Spacer(Modifier.height(12.dp))
                Segmented(listOf("Charts", "Tables"), if (asTable) "Tables" else "Charts", { asTable = it == "Tables" })
                Spacer(Modifier.height(16.dp))
                if (asTable) InOutTable(report, hidden) else InOutChart(report, hidden)
                if (asTable && report.categories.isNotEmpty()) { Spacer(Modifier.height(18.dp)); CategoryTable(report, hidden) }
            }

            // Only once you've marked a spend Needed, Worth it or Regret.
            if (report.marked > 0) FeelingCard(report, hidden)

            if (report.merchants.isNotEmpty()) {
                app.leftover.ui.components.Section {
                    Text("Top places", style = Type.title, color = c.ink)
                    Spacer(Modifier.height(6.dp))
                    report.merchants.forEachIndexed { i, m ->
                        if (i > 0) Divider()
                        val sample = report.entries.first { it.merchant.trim().equals(m.name, true) }
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            app.leftover.ui.components.EntryTile(m.name, UiFormat.iconKey(sample, snapshot.ledger), UiFormat.colorKey(sample, snapshot.ledger))
                            Column(Modifier.weight(1f)) {
                                Text(m.name, style = Type.bodyStrong, color = c.ink, maxLines = 1)
                                Text("${m.count} ${if (m.count == 1) "time" else "times"}", style = Type.small, color = c.muted)
                            }
                            Text(Money.display(m.spent, hidden), style = Type.bodyExtra, color = c.ink)
                        }
                    }
                }
            }

            if (now) CycleExtras(snapshot, hidden)

            app.leftover.ui.components.Section {
                Text("Export this report", style = Type.title, color = c.ink)
                Text(
                    "A PDF to read or print, an Excel file with every entry, totals and a sheet for each account, or a plain CSV. Files are made on this phone and only go where you send them." +
                        if (hidden) " Exports show amounts even while Hide balances is on." else "",
                    style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                )
                ToggleRow("Include notes in the PDF", "Off by default: notes are often the most personal part.", includeNotes, { includeNotes = it })
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LButton(if (busy) "Making…" else "PDF", {
                        if (!busy) scope.launch {
                            busy = true
                            val file = withContext(Dispatchers.IO) { ReportPdf.write(context, snapshot.ledger, report, includeNotes) }
                            busy = false
                            share(file, "application/pdf", "Share report")
                        }
                    }, modifier = Modifier.weight(1f), height = 48.dp)
                    LButton("Excel", {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) { File(context.cacheDir, "leftover-export.xlsx").apply { writeBytes(app.leftover.domain.XlsxExport.build(snapshot.ledger, span)) } }
                            share(file, app.leftover.domain.XlsxExport.MIME, "Export to Excel")
                        }
                    }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
                    LButton("CSV", {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) { File(context.cacheDir, "leftover-export.csv").apply { writeText(ReportCsv.build(snapshot.ledger, span)) } }
                            share(file, "text/csv", "Export transactions")
                        }
                    }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
                }
            }
        }

    DateRangeSheet(
        picking, "Pick the days", customStart?.let(LocalDate::ofEpochDay) ?: span.start, customEnd?.let(LocalDate::ofEpochDay) ?: minOf(span.end, snapshot.today), snapshot.today, latest = snapshot.today,
        confirm = { "Show ${UiFormat.count(it, "day")}" },
        onPicked = { start, end -> customStart = start.toEpochDay(); customEnd = end.toEpochDay(); preset = RangePreset.CUSTOM },
        onDismiss = { picking = false },
    )
}


private fun comparison(r: RangeReport, hidden: Boolean): String {
    if (r.previousSpent <= 0 || hidden) return ""
    val diff = r.spent - r.previousSpent
    val pct = (kotlin.math.abs(diff) * 100 / r.previousSpent)
    return " · $pct% ${if (diff <= 0) "less" else "more"} than the ${r.span.days} days before"
}

@Composable
private fun SummaryGrid(r: RangeReport, hidden: Boolean) {
    val c = Leftover.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Stat("Daily average", Money.display(r.perDay, hidden), Modifier.weight(1f), Alignment.Start)
            // With no income logged, spending isn't "over" anything yet.
            val nothingIn = r.income <= 0L
            Stat("Money in", if (nothingIn) "Not logged" else Money.display(r.income, hidden), Modifier.weight(1f), Alignment.CenterHorizontally)
            Stat(if (r.net < 0 && !nothingIn) "Over" else "Kept", if (nothingIn) "—" else Money.display(kotlin.math.abs(r.net), hidden), Modifier.weight(1f), Alignment.End, if (r.net < 0 && !nothingIn) c.emberText else c.ink)
        }
        val spent = r.spendRate; val kept = r.savingsRate
        if (spent != null && kept != null) Text(if (kept >= 0) "You spent $spent% of what came in and kept $kept%." else "You spent $spent% of what came in.", style = Type.caption, color = c.muted)
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, align: Alignment.Horizontal, color: Color = Leftover.colors.ink) = Column(modifier, horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Text(label, style = Type.caption, color = Leftover.colors.muted)
    Text(value, style = Type.title, color = color, maxLines = 1)
}

@Composable
private fun InOutChart(r: RangeReport, hidden: Boolean) {
    val c = Leftover.colors
    val max = r.buckets.maxOfOrNull { maxOf(it.income, it.spent) }?.coerceAtLeast(1L)?.toFloat() ?: 1f
    val description = r.buckets.joinToString("; ") { "${it.label}: in ${Money.display(it.income, hidden)}, out ${Money.display(it.spent, hidden)}" }
    val sight = rememberGrowOnSight()
    Column(Modifier.semantics { contentDescription = "Money in and out. $description" }) {
        Row(sight.modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            r.buckets.forEachIndexed { i, b ->
                val grows = Modifier.graphicsLayer { scaleY = Motion.barProgress(sight.progress.value, i, r.buckets.size); transformOrigin = TransformOrigin(0.5f, 1f) }
                Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                    // A bar stays a bar: a month with one or two days in it would otherwise be drawn as solid blocks.
                    val bar = Modifier.weight(1f, fill = false).widthIn(max = 32.dp).fillMaxWidth()
                    Box(bar.fillMaxHeight((b.income / max).coerceAtLeast(0.01f)).then(grows).clip(Radius.xs).background(c.second))
                    Box(bar.fillMaxHeight((b.spent / max).coerceAtLeast(0.01f)).then(grows).clip(Radius.xs).background(c.ink))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // Label every bar when there are few, otherwise the first, the middle and the last.
        val labelled = if (r.buckets.size <= 8) r.buckets.indices.toSet() else setOf(0, r.buckets.size / 2, r.buckets.lastIndex)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            r.buckets.forEachIndexed { i, b -> Text(if (i in labelled) b.label else "", style = Type.small, color = c.muted, maxLines = 1, modifier = Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Legend(c.second, "In ${Money.display(r.income, hidden)}")
            Legend(c.ink, "Out ${Money.display(r.spent, hidden)}")
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    val c = Leftover.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(Radius.pill).background(color))
        Text(label, style = Type.small, color = c.ink)
    }
}

@Composable
private fun InOutTable(r: RangeReport, hidden: Boolean) {
    val c = Leftover.colors
    Column {
        TableRow(listOf("Period", "In", "Out", "Net"), header = true)
        r.buckets.forEach { b ->
            Divider()
            TableRow(listOf(b.label, Money.display(b.income, hidden), Money.display(b.spent, hidden), Money.display(b.income - b.spent, hidden)))
        }
        Divider()
        TableRow(listOf("Total", Money.display(r.income, hidden), Money.display(r.spent, hidden), Money.display(r.net, hidden)), header = true)
        if (r.buckets.isEmpty()) Text("Nothing in this period.", style = Type.caption, color = c.muted)
    }
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean = false) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        cells.forEachIndexed { i, s ->
            Text(
                s, style = if (header) Type.smallBold else Type.caption, color = if (header) c.muted else c.ink, maxLines = 1,
                modifier = Modifier.weight(if (i == 0) 1.2f else 1f),
                textAlign = if (i == 0) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

@Composable
private fun CategoryTable(r: RangeReport, hidden: Boolean) {
    val total = r.categories.sumOf { it.spent }.coerceAtLeast(1L)
    Column {
        TableRow(listOf("Category", "Share", "Spent"), header = true)
        r.categories.forEach { cat ->
            Divider()
            TableRow(listOf(cat.category.name, "${app.leftover.domain.sharePercent(cat.spent, total)}%", Money.display(cat.spent, hidden)))
        }
    }
}

/** Needed, worth it or regret: what you said about each spend, added up. */
@Composable
private fun FeelingCard(r: RangeReport, hidden: Boolean) {
    val c = Leftover.colors
    val colors = mapOf(TxFeeling.NEEDED to c.ink, TxFeeling.WORTH_IT to c.second, TxFeeling.REGRET to c.ember, null to c.ink.copy(alpha = 0.18f))
    val total = r.feelings.values.sum().coerceAtLeast(1L).toFloat()
    app.leftover.ui.components.Section {
        if (r.regret == 0L) app.leftover.ui.components.SceneBuddy(app.leftover.domain.Scene.NO_REGRETS, 72.dp)
        Text(
            when {
                r.regret == 0L -> "No regrets in this period."
                hidden -> "Some of this period's spending was a regret."
                else -> "${Money.format(r.regret)} you'd rather not have spent."
            },
            style = Type.title, color = c.ink,
        )
        Spacer(Modifier.height(6.dp))
        Text("Based on the spends you've marked. Unmarked spends are grey.", style = Type.small, color = c.muted)
        Spacer(Modifier.height(12.dp))
        val order = listOf(TxFeeling.NEEDED, TxFeeling.WORTH_IT, TxFeeling.REGRET, null)
        Row(Modifier.fillMaxWidth().height(14.dp).clip(Radius.pill).semantics {
            contentDescription = order.mapNotNull { f -> r.feelings[f]?.let { "${f?.label ?: "Not marked"} ${(it * 100 / total.toLong())}%" } }.joinToString("; ")
        }) {
            order.forEach { f -> r.feelings[f]?.takeIf { it > 0 }?.let { Box(Modifier.weight(it / total).fillMaxHeight().background(colors.getValue(f))) } }
        }
        Spacer(Modifier.height(12.dp))
        order.forEach { f ->
            val amount = r.feelings[f] ?: return@forEach
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).clip(Radius.pill).background(colors.getValue(f)))
                Text(f?.label ?: "Not marked", style = Type.caption, color = c.ink, modifier = Modifier.weight(1f))
                Text(Money.display(amount, hidden), style = Type.captionBold, color = c.ink)
            }
        }
    }
}
