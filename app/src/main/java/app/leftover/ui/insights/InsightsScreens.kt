package app.leftover.ui.insights

import app.leftover.ui.theme.rememberGrowOnSight
import androidx.compose.ui.graphics.drawscope.clipRect
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.TxType
import app.leftover.domain.CategoryDrivers
import app.leftover.domain.CategoryPlaces
import app.leftover.domain.CategorySpend
import app.leftover.domain.FeeDetector
import app.leftover.domain.InsightText
import app.leftover.domain.Insights
import app.leftover.domain.Money
import app.leftover.domain.RangeReport
import app.leftover.domain.toLocalDate
import app.leftover.ui.UiFormat
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.CategoryTile
import app.leftover.ui.components.EntryTile
import app.leftover.ui.components.LButton
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.CategoryPalette
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.format.TextStyle
import java.util.Locale

/** How this cycle is going: the pace, each budget against it, and how it compares with your usual. */
@Composable
internal fun CycleProgress(snapshot: Snapshot, hidden: Boolean) {
    val c = Leftover.colors
    val insights = remember(snapshot.ledger) { Insights.build(snapshot.ledger) }
    BudgetVsActual(snapshot, hidden)
    app.leftover.ui.components.Section {
        Text(InsightText.comparison(insights.comparison, hidden), style = Type.title, color = c.ink)
        if (insights.comparison.hasHistory && insights.averageSpent > 0 && !hidden) {
            Spacer(Modifier.height(6.dp))
            Text("Your usual full cycle is about ${Money.format(insights.averageSpent)}.", style = Type.caption, color = c.muted)
        }
        Spacer(Modifier.height(14.dp))
        // A line of zeros says nothing; the chart appears once two cycles have spending in them.
        if (insights.trend.count { it.spent > 0 } >= 2) TrendChart(insights, hidden)
        else Text("Your trend appears here after your second cycle.", style = Type.caption, color = c.muted)
    }
}

/** What each category took, as a bar on its share. This cycle's open to show the places in them and why they moved. */
@Composable
internal fun WhereItWent(snapshot: Snapshot, report: app.leftover.domain.RangeReport, hidden: Boolean, opens: Boolean) {
    val c = Leftover.colors
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }
    val top = report.categories.first().spent
    val total = report.categories.sumOf { it.spent }.coerceAtLeast(1L)
    app.leftover.ui.components.Section {
        Text("Where it went", style = Type.title, color = c.ink, modifier = Modifier.padding(bottom = 6.dp))
        report.categories.take(if (all) report.categories.size else 6).forEach { entry ->
            val open = opens && entry.category.id == selected
            CategoryBar(entry, top, app.leftover.domain.sharePercent(entry.spent, total), hidden, open, if (opens) ({ selected = if (open) null else entry.category.id }) else null)
            if (opens) AnimatedVisibility(open, enter = expandVertically(tween(Motion.ENTER_MS, easing = Motion.settle)) + fadeIn(tween(200)), exit = shrinkVertically(tween(220)) + fadeOut(tween(120))) {
                Column {
                    WentOn(snapshot, entry, hidden)
                    val change = remember(snapshot.ledger) { CategoryDrivers.changes(snapshot.ledger) }.firstOrNull { it.category.id == entry.category.id }
                    if (change != null) Text(
                        CategoryDrivers.explain(change, hidden), style = Type.caption, color = c.lavenderInk,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(Radius.md).background(c.lavender).padding(12.dp),
                    )
                }
            }
        }
        if (report.categories.size > 6 && !all) Box(
            Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 48.dp).clip(Radius.pill).background(c.track).clickable(role = Role.Button) { all = true }, contentAlignment = Alignment.Center,
        ) { Text("Show all ${report.categories.size}", style = Type.captionBold, color = c.ink) }
    }
}

/** Things only worth showing when there's something in them: what the bank took, and income that changes month to month. */
@Composable
internal fun CycleExtras(snapshot: Snapshot, hidden: Boolean) {
    val c = Leftover.colors
    val (fees, feeTotal) = FeeDetector.feesIn(snapshot.transactions, snapshot.cycle)
    if (fees.isNotEmpty()) {
        app.leftover.ui.components.Section {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Fees and charges", style = Type.title, color = c.ink)
                Text(Money.display(feeTotal, hidden), style = Type.bodyExtra, color = c.ink)
            }
            Text("Money that went to the bank this cycle, not to anything you bought.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            fees.take(5).forEach { fee ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fee.merchant.ifBlank { fee.note }, style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(Money.display(fee.amount, hidden), style = Type.body, color = c.ink)
                }
            }
            Text("Worth asking the bank to waive an annual or late fee. They often do the first time.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 6.dp))
        }
    }
    val plan = if (snapshot.settings.irregularIncome) snapshot.ledger.incomePlan else null
    if (snapshot.settings.irregularIncome) {
        Card(shape = Radius.xl, padding = PaddingValues(18.dp), color = c.lavender, bordered = false) {
            Text("Your income, smoothed", style = Type.title, color = c.lavenderInk)
            Spacer(Modifier.height(6.dp))
            if (plan == null) {
                Text("Log your income for a couple of cycles and Leftover will find your leanest month to plan on.", style = Type.caption, color = c.lavenderMuted)
            } else {
                Text(
                    if (hidden) "Plan on your leanest recent month, and keep anything above it as a buffer for slow months."
                    else "Plan on ${Money.format(plan.floor)} a cycle, your leanest of the last ${plan.cyclesUsed}. Your average is ${Money.format(plan.average)}. " +
                        if (plan.extra > 0) "This cycle you're ${Money.format(plan.extra)} above the floor: set that aside as a buffer." else "This cycle hasn't passed the floor yet.",
                    style = Type.caption, color = c.lavenderMuted,
                )
            }
        }
    }
}

/** Each budget against how far through the cycle you are: over pace, worth watching, or on pace. */
@Composable
private fun BudgetVsActual(snapshot: Snapshot, hidden: Boolean) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val pace = snapshot.cycle.dayOfCycle(snapshot.today).toFloat() / snapshot.cycle.totalDays
    val rows = ledger.categories.filter { it.kind == app.leftover.data.db.CategoryKind.EXPENSE && !it.hidden && (it.budgetLimit ?: 0) > 0 }
        .map { it to ledger.spent(it.id).coerceAtLeast(0) }.sortedByDescending { it.second.toFloat() / it.first.budgetLimit!! }
    if (rows.isEmpty()) return
    app.leftover.ui.components.Section {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Budget vs actual", style = Type.title, color = c.ink)
            Text("${(pace * 100).toInt()}% of the cycle gone", style = Type.smallBold, color = c.muted)
        }
        Spacer(Modifier.height(10.dp))
        rows.forEach { (cat, spent) ->
            val limit = cat.budgetLimit!!
            val used = spent.toFloat() / limit
            val (tag, bg, fg) = when {
                spent > limit || used > pace + 0.15f -> Triple("Over pace", c.emberBg, c.emberText)
                used > pace -> Triple("Watch", c.track, c.ink)
                else -> Triple("On pace", c.track, c.positive)
            }
            val palette = CategoryPalette.of(cat.color)
            Column(Modifier.padding(vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(10.dp).clip(Radius.pill).background(palette))
                    Text(cat.name, style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(if (hidden) Money.HIDDEN else "${Money.format(spent)} / ${Money.format(limit)}", style = Type.captionBold, color = c.ink)
                    Text(tag, style = Type.smallBold, color = fg, modifier = Modifier.clip(Radius.pill).background(bg).padding(horizontal = 8.dp, vertical = 3.dp))
                }
                Box(Modifier.fillMaxWidth().height(8.dp)) {
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(Radius.pill).background(c.track))
                    Box(Modifier.fillMaxWidth(used.coerceIn(0.02f, 1f)).height(8.dp).clip(Radius.pill).background(if (spent > limit) c.ember else palette))
                    Box(Modifier.fillMaxWidth(pace.coerceIn(0f, 1f)).height(8.dp), contentAlignment = Alignment.CenterEnd) {
                        Box(Modifier.width(2.dp).height(14.dp).background(c.muted))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendChart(insights: Insights, hidden: Boolean) {
    val c = Leftover.colors
    val trend = insights.trend
    val sight = rememberGrowOnSight(easing = Motion.settle)
    val max = (trend.maxOfOrNull { it.spent } ?: 0L).coerceAtLeast(1L).toFloat()
    val description = trend.joinToString("; ") { "${it.cycle.start.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${if (hidden) "hidden" else Money.format(it.spent)}" }
    Column(Modifier.semantics { contentDescription = "Spending per cycle: $description" }) {
        Canvas(sight.modifier.fillMaxWidth().height(110.dp)) {
            val stepX = if (trend.size > 1) size.width / (trend.size - 1) else size.width
            val points = trend.mapIndexed { i, t -> Offset(i * stepX, size.height - 8.dp.toPx() - (t.spent / max) * (size.height - 20.dp.toPx())) }
            val path = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
            if (insights.averageSpent > 0) {
                val y = size.height - 8.dp.toPx() - (insights.averageSpent / max) * (size.height - 20.dp.toPx())
                drawLine(c.muted, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
            }
            val reached = size.width * sight.progress.value
            clipRect(left = -8.dp.toPx(), right = if (sight.progress.value >= 1f) size.width + 8.dp.toPx() else reached) { drawPath(path, c.ink, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
            points.forEachIndexed { i, p ->
                if (p.x > reached) return@forEachIndexed
                if (trend[i].isCurrent) {
                    drawCircle(c.ink, 7.dp.toPx(), p)
                    drawCircle(c.lime, 4.5.dp.toPx(), p)
                } else drawCircle(c.ink, 3.5.dp.toPx(), p)
            }
        }
        Spacer(Modifier.height(6.dp))
        val current = trend.firstOrNull { it.isCurrent }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (current != null) Text("● this cycle ${Money.display(current.spent, hidden)} so far", style = Type.small, color = c.ink)
            if (insights.averageSpent > 0) Text("┄ usual ${Money.display(insights.averageSpent, hidden)}", style = Type.small, color = c.muted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            trend.forEach { t ->
                Text(t.cycle.start.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), style = if (t.isCurrent) Type.smallBold else Type.small, color = if (t.isCurrent) c.ink else c.muted)
            }
        }
    }
}

/** The places one category's money went, with their logos, how often, and each one's share of the category. */
@Composable
private fun WentOn(snapshot: Snapshot, entry: CategorySpend, hidden: Boolean) {
    val c = Leftover.colors
    val places = remember(snapshot.ledger, entry.category.id) { CategoryPlaces.of(snapshot.ledger, entry.category.id) }
    if (places.isEmpty() || (places.size == 1 && places[0].name.isBlank())) return
    val top = places.first().spent.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        places.take(6).forEach { place ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EntryTile(place.name, entry.category.icon, entry.category.color, size = 34.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(place.name.ifBlank { "No name" }, style = Type.captionBold, color = c.ink, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(Money.display(place.spent, hidden), style = Type.captionBold, color = c.ink)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { if (!hidden) Box(Modifier.fillMaxWidth((place.spent.toFloat() / top).coerceIn(0.03f, 1f)).height(5.dp).clip(Radius.pill).background(CategoryPalette.of(entry.category.color))) }
                        Text(when (place.times) { 1 -> "Once"; 2 -> "Twice"; else -> "${place.times} times" }, style = Type.small, color = c.muted)
                    }
                }
            }
        }
        if (places.size > 6) Text("and ${UiFormat.count(places.size - 6, "more place")}", style = Type.small, color = c.muted)
    }
}

@Composable
private fun CategoryBar(entry: CategorySpend, top: Long, percent: Int, hidden: Boolean, open: Boolean, onClick: (() -> Unit)?) {
    val c = Leftover.colors
    Row(
        Modifier.fillMaxWidth().clip(Radius.sm).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryTile(entry.category.icon, entry.category.color, size = 42.dp, name = entry.category.name)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry.category.name, style = Type.bodyStrong, color = c.ink, maxLines = 1)
                if (onClick != null) Icon(LeftoverIcons.ChevronDown, null, tint = c.subtle, modifier = Modifier.size(13.dp).graphicsLayer { if (open) rotationZ = 180f })
            }
            app.leftover.ui.components.ProgressBar((entry.spent.toFloat() / top).coerceIn(0.02f, 1f), color = c.limeDeep, track = Color.Transparent, height = 5.dp)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(Money.display(entry.spent, hidden), style = Type.bodyExtra, color = c.ink)
            Text(if (percent < 1) "Under 1%" else "$percent%", style = Type.small, color = c.muted)
        }
    }
}

private data class RecapCard(val kicker: String, val big: String, val line: String, val sub: String, val dark: Boolean, val accent: Boolean = false)

@Composable
fun RecapScreen(snapshot: Snapshot, onClose: () -> Unit) {
    val c = Leftover.colors
    val context = LocalContext.current
    val ledger = snapshot.ledger
    val cycle = snapshot.cycle.previous()
    val before = cycle.previous()
    var index by rememberSaveable { mutableIntStateOf(0) }
    var hideAmounts by rememberSaveable { mutableStateOf(true) }

    val spent = ledger.totalSpent(cycle)
    val spentBefore = ledger.totalSpent(before)
    val top = ledger.categories.map { it to ledger.spent(it.id, cycle) }.filter { it.second > 0 }.maxByOrNull { it.second }
    val saved = snapshot.transactions.filter { it.type == TxType.GOAL_SAVE && cycle.contains(it.occurredAt.toLocalDate()) }.sumOf { it.amount }
    val monthName = cycle.start.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

    val hasData = spent > 0 || saved > 0
    val cards = listOf(
        RecapCard("${cycle.start.dayOfMonth} ${cycle.start.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} – ${cycle.end.dayOfMonth} ${cycle.end.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}", "$monthName.", "Your cycle in money, in four cards.", "Tap through. Nothing is shared unless you choose to.", true),
        RecapCard("You spent", if (hideAmounts) "—" else Money.format(spent), when {
            !hasData -> "Not enough data for a recap yet."
            spentBefore <= 0 -> "Your first tracked cycle."
            spent <= spentBefore -> if (hideAmounts) "Less than the cycle before." else "${Money.format(spentBefore - spent)} less than the cycle before."
            else -> if (hideAmounts) "More than the cycle before." else "${Money.format(spent - spentBefore)} more than the cycle before."
        }, "Recaps appear once you have a full cycle of entries.", false, accent = true),
        RecapCard("Biggest category", top?.first?.name ?: "—", if (top == null) "No spending recorded." else if (hideAmounts) "${app.leftover.domain.sharePercent(top.second, spent)}% of spending" else "${Money.format(top.second)} · ${app.leftover.domain.sharePercent(top.second, spent)}% of spending", "", true),
        RecapCard("Into your goals", if (hideAmounts) "—" else "+${Money.format(saved)}", if (saved > 0) "You moved money into goals this cycle." else "Nothing moved into goals this cycle.", if (hideAmounts) "Sharing shows percentages and counts only." else "Amounts will be visible to anyone you share with.", true),
    )
    val card = cards[index]
    val background = if (card.dark) c.hero else if (card.accent) c.lime else c.ground
    val foreground = if (card.dark) c.onHero else if (card.accent) c.onLime else c.ink
    val numberColor = if (card.dark) c.heroNumber else foreground
    // A lime button can't be seen on a lime card.
    val main = if (background == c.lime) ButtonKind.Outline else ButtonKind.Primary

    Column(Modifier.fillMaxSize().background(background).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            cards.indices.forEach { i -> Box(Modifier.weight(1f).height(4.dp).clip(Radius.pill).background(if (i <= index) foreground else foreground.copy(alpha = 0.2f))) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Leftover · recap", style = Type.captionBold, color = foreground.copy(alpha = 0.8f))
            BackButton(onClose, "Close recap", close = true)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            if (index == 0) app.leftover.ui.components.SceneBuddy(app.leftover.domain.Scene.RECAP, 122.dp, Modifier.padding(bottom = 20.dp))
            Text(card.kicker, style = Type.bodyStrong, color = foreground.copy(alpha = 0.85f))
            Spacer(Modifier.height(16.dp))
            Text(card.big, style = if (card.big.length > 8) Type.display48 else Type.display64, color = numberColor)
            Spacer(Modifier.height(16.dp))
            Text(card.line, style = Type.h2, color = foreground)
            Spacer(Modifier.height(8.dp))
            Text(card.sub, style = Type.body, color = foreground.copy(alpha = 0.8f))
        }
        if (index == cards.lastIndex) {
            Card(bordered = false, padding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                ToggleRow("Hide amounts when sharing", null, hideAmounts, { hideAmounts = it })
            }
            Spacer(Modifier.height(10.dp))
            LButton("Share my recap", {
                val change = if (spentBefore > 0) ((spentBefore - spent) * 100 / spentBefore).toInt() else null
                val text = "My Leftover recap for $monthName: " + when {
                    hideAmounts && change != null -> "${kotlin.math.abs(change)}% ${if (change >= 0) "below" else "above"} the cycle before."
                    hideAmounts -> "my first tracked cycle."
                    else -> "spent ${Money.format(spent)}, ${Money.format(saved)} into goals."
                }
                val share = app.leftover.domain.sharePercent(top?.second ?: 0L, spent)
                val stats = listOf(
                    RecapStat(
                        "You spent",
                        when { !hideAmounts -> Money.format(spent); change != null -> "${kotlin.math.abs(change)}% ${if (change >= 0) "less" else "more"}"; else -> "First cycle" },
                        if (change == null) "My first tracked cycle" else if (change >= 0) "Less than the cycle before" else "More than the cycle before",
                    ),
                    RecapStat("Biggest category", top?.first?.name ?: "—", if (top == null) "No spending recorded" else "$share% of spending"),
                    RecapStat("Into my goals", if (hideAmounts) (if (saved > 0) "Saved" else "Not yet") else "+${Money.format(saved)}", if (saved > 0) "Moved money on payday" else "Next cycle"),
                )
                val period = "${cycle.start.dayOfMonth} ${cycle.start.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} – ${cycle.end.dayOfMonth} ${cycle.end.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}"
                val image = runCatching { RecapImage.write(context, monthName, period, stats) }.getOrNull()
                val intent = Intent(Intent.ACTION_SEND).apply {
                    putExtra(Intent.EXTRA_TEXT, text)
                    if (image != null) {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", image))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } else type = "text/plain"
                }
                context.startActivity(Intent.createChooser(intent, "Share recap"))
            }, kind = main)
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LButton("Back", { index = (index - 1).coerceAtLeast(0) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, enabled = index > 0, height = 52.dp)
            LButton(if (index == cards.lastIndex) "Start over" else "Next", { index = if (index == cards.lastIndex) 0 else index + 1 }, modifier = Modifier.weight(2f), kind = main, height = 52.dp)
        }
    }
}
