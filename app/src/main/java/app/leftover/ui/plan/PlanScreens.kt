package app.leftover.ui.plan

import app.leftover.domain.setAside
import app.leftover.domain.EmiSchedule
import app.leftover.ui.components.Travels
import app.leftover.ui.components.travels
import app.leftover.ui.components.travelsAsTitle
import androidx.compose.foundation.shape.RoundedCornerShape
import app.leftover.ui.components.HeroCard
import app.leftover.ui.components.Amount
import app.leftover.ui.components.RollingAmount
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.domain.Money
import app.leftover.ui.theme.FeatureIcons
import androidx.compose.ui.text.input.KeyboardType
import app.leftover.ui.components.LabeledField
import app.leftover.domain.BudgetPace
import app.leftover.domain.MonthlyBudget
import app.leftover.domain.PayCycle
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.CategoryTile
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.LButton
import app.leftover.ui.components.ProgressBar
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.UiFormat
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.LocalDate

/** The four sections under the Plan tab. */
@Composable
fun PlanTabs(current: String, onSelect: (String) -> Unit) {
    val entries = listOf("Budgets" to Routes.PLAN, "Goals" to Routes.GOALS, "Bills" to Routes.BILLS)
    val c = Leftover.colors
    // Four equal tabs, icon over label, so all four fit on a phone without scrolling.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.forEach { (label, route) ->
            val on = current == route
            Column(
                Modifier.weight(1f).heightIn(min = 60.dp).clip(Radius.md).background(if (on) c.chipSelected else c.surface)
                    .border(1.dp, if (on) androidx.compose.ui.graphics.Color.Transparent else c.border, Radius.md)
                    .clickable(role = androidx.compose.ui.semantics.Role.Tab) { if (route != current) onSelect(route) }
                    .semantics { selected = on }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                FeatureIcons.planTabs[label]?.let { app.leftover.ui.components.FeatureIcon(it, if (on) c.onChipSelected else c.ink, 18.dp) }
                Text(label, style = Type.smallBold, color = if (on) c.onChipSelected else c.ink, maxLines = 1)
            }
        }
    }
}

@Composable
fun PlanScaffold(title: String = "Plan", current: String, onSelectTab: (String) -> Unit, action: (@Composable () -> Unit)? = null, headline: (@Composable () -> Unit)? = null, small: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val c = Leftover.colors
    // The phone's own Back does what the arrow does: a full list goes back to Plan, not Home.
    androidx.activity.compose.BackHandler(enabled = current != Routes.PLAN) { onSelectTab(Routes.PLAN) }
    val name = when (current) { Routes.PLAN -> title; Routes.GOALS -> "Goals"; else -> "Recurring" }
    app.leftover.ui.components.InkPage(
        onBack = if (current == Routes.PLAN) null else ({ onSelectTab(Routes.PLAN) }),
        pinned = { c -> if (small != null) small() else Text(name, style = Type.title, color = c.ink, modifier = Modifier.travels(Travels.LABEL)) }, spacing = 20.dp, peek = current == Routes.PLAN, scene = app.leftover.domain.Scene.PLAN, end = "That's your whole plan".takeIf { current == Routes.PLAN },
        head = { c ->
            // Plan is one page; Goals and Bills open from it as full lists with a way back.
            if (current == Routes.PLAN) Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { app.leftover.ui.components.InkTitle(name, travels = small == null) }; app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.PLAN) }
            else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                BackButton({ onSelectTab(Routes.PLAN) })
                Text(name, style = Type.h2, color = c.ink, modifier = Modifier.weight(1f).travelsAsTitle())
                app.leftover.ui.components.TitleBuddy(if (current == Routes.GOALS) app.leftover.domain.Scene.ALL_GOALS else app.leftover.domain.Scene.RECURRING)
                action?.invoke()
            }
            // The page's one big number.
            if (headline != null) Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { headline() }
        },
    ) { content() }
}

private fun PayCycle.back(count: Int): PayCycle {
    var cycle = this
    repeat(count) { cycle = cycle.previous() }
    return cycle
}

/** Asks for one spending number for the cycle, offering last cycle's spending as a start. */
@Composable
private fun BudgetForm(snapshot: Snapshot, first: Boolean, hidden: Boolean, onSetBudget: (Long) -> Unit, onEditLimits: () -> Unit, onDone: () -> Unit) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    var input by rememberSaveable { mutableStateOf("") }
    val suggestion = remember(ledger) { MonthlyBudget.suggestion(ledger) }
    val typed = MonthlyBudget.parseInput(input) ?: 0L
    val tooBig = typed == 0L && input.trimStart('0').isNotEmpty()
    Card(shape = Radius.xl, padding = PaddingValues(18.dp)) {
        Text(if (first) "How much do you want to spend this month?" else "Change your spending budget", style = Type.h2, color = c.ink)
        Text("Day-to-day spending only: food, travel, shopping. Bills and rent are already taken care of.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(12.dp))
        LabeledField(
            "Spending budget", input, suggestion?.takeIf { !hidden }?.let { (it / 100).toString() } ?: "12000", { input = it.filter(Char::isDigit).take(9) }, KeyboardType.Number,
            prefix = "₹", error = if (tooBig) "Up to ${Money.format(MonthlyBudget.MAX)} a month" else null,
        )
        if (suggestion != null && !hidden) {
            Spacer(Modifier.height(8.dp))
            Chip("Last month: ${Money.format(suggestion)}", false, { input = (suggestion / 100).toString() }, role = Role.Button)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!first) LButton("Cancel", onDone, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
            LButton(if (typed > 0) "Set ${Money.format(typed)}" else "Enter an amount", { onSetBudget(typed); onDone() }, modifier = Modifier.weight(1f), enabled = typed > 0, height = 48.dp)
        }
        if (first) {
            Text(
                "Or set limits per category", style = Type.captionBold, color = c.muted,
                modifier = Modifier.padding(top = 6.dp).clip(Radius.sm).clickable(role = Role.Button, onClick = onEditLimits).padding(vertical = 10.dp),
            )
        }
    }
}

/** What's gone from the spending budget: the number, how far along it is, and one line about what's left. */
@Composable
private fun BudgetHeadline(label: String, budget: MonthlyBudget, daysLeft: Int, hidden: Boolean, onChange: () -> Unit) {
    val c = Leftover.colors
    Text(label, style = Type.body, color = c.muted, modifier = Modifier.travels(Travels.LABEL))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RollingAmount(budget.spent, hidden, Type.display48, Modifier.weight(1f), if (budget.left < 0) c.emberText else c.heroNumber)
        Box(
            Modifier.heightIn(min = 44.dp).clip(Radius.pill).background(c.ink.copy(alpha = 0.07f)).clickable(role = Role.Button, onClickLabel = "Change the spending budget", onClick = onChange).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Change", style = Type.captionBold, color = c.ink) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("of ${Money.display(budget.budget, hidden)}", style = Type.body, color = c.muted)
        Text("${UiFormat.count(daysLeft, "day")} left", style = Type.caption, color = c.muted)
    }
    Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), contentAlignment = Alignment.CenterStart) {
        ProgressBar(budget.used, height = 10.dp, color = if (budget.status == BudgetPace.OVER) c.ember else c.heroNumber, track = c.track)
        // Where an even pace would have you by today.
        Box(Modifier.fillMaxWidth(budget.pace).height(18.dp), contentAlignment = Alignment.CenterEnd) { Box(Modifier.width(2.dp).height(18.dp).background(c.muted)) }
    }
    val fine = budget.left >= 0 && budget.status == BudgetPace.ON_PACE
    Text(
        when {
            budget.left < 0 -> if (hidden) "Over budget this month." else "${Money.format(-budget.left)} over budget this month."
            fine -> if (hidden) "On pace." else "${Money.format(budget.left)} left, about ${Money.format(budget.perDayLeft)} a day until payday."
            else -> if (hidden) "Ahead of pace: worth easing off." else "At this pace you'd finish about ${Money.format(budget.projectedOver)} over. ${Money.format(budget.perDayLeft)} a day holds it."
        },
        style = Type.caption, color = if (fine) c.muted else c.emberText,
    )
}

/** With no budget set, just what's been spent. The colours are the page top's own, which is dark in both themes. */
@Composable
private fun SpentHeadline(label: String, spent: Long, hidden: Boolean) {
    val c = Leftover.colors
    Text(label, style = Type.body, color = c.muted, modifier = Modifier.travels(Travels.LABEL))
    RollingAmount(spent, hidden, Type.display48, Modifier.fillMaxWidth(), c.heroNumber)
}

/** How much of a month's income is already promised: bills, EMIs and goal money, and what that leaves to spend. */
@Composable
private fun SpokenFor(snapshot: Snapshot, hidden: Boolean, onOpen: () -> Unit) {
    val c = Leftover.colors
    val bills = snapshot.bills.filter { !it.archived }.sumOf { it.amount }
    val emis = EmiSchedule.monthly(snapshot.emis)
    val goals = snapshot.goals.filter { !it.archived }.sumOf { it.setAside }
    val committed = bills + emis + goals
    if (committed <= 0) return
    val income = snapshot.settings.usualIncome.takeIf { it > 0 } ?: snapshot.ledger.income()
    val free = (income - committed).coerceAtLeast(0)
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            when {
                hidden -> "Part of your income is already spoken for"
                income > 0 -> "${Money.format(committed)} of your ${Money.format(income)} is spoken for"
                else -> "${Money.format(committed)} a month is spoken for"
            },
            style = Type.bodyExtra, color = c.ink,
        )
        val parts = listOf(bills to c.shades[0], emis to c.shades[2], goals to c.shades[1], free to c.lime)
        Row(Modifier.fillMaxWidth().height(10.dp).clip(Radius.pill), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            parts.filter { it.first > 0 }.forEach { (amount, color) -> Box(Modifier.weight(amount.toFloat()).height(10.dp).background(color)) }
        }
        Text(
            if (hidden) "Bills, EMIs and goals come out first" else listOfNotNull(
                bills.takeIf { it > 0 }?.let { "Bills ${Money.format(it)}" }, emis.takeIf { it > 0 }?.let { "EMIs ${Money.format(it)}" },
                goals.takeIf { it > 0 }?.let { "Goals ${Money.format(it)}" }, if (income > 0) "${Money.format(free)} yours to spend" else null,
            ).joinToString(" · "),
            style = Type.small, color = c.muted,
        )
    }
}

@Composable
fun BudgetsScreen(snapshot: Snapshot, onSelectTab: (String) -> Unit, onOpenEmi: (Long) -> Unit, onEditLimits: () -> Unit, onCategories: () -> Unit, onOpenMandates: () -> Unit, onOpenBreakdown: () -> Unit, onToggleRollover: (CategoryEntity) -> Unit, onOpenSplit: () -> Unit = {}, onSetBudget: (Long) -> Unit = {}, onSetView: (app.leftover.domain.BudgetView) -> Unit = {}, onOpenBill: (Long) -> Unit, onOpenGoal: (Long) -> Unit = {}) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val hidden = snapshot.settings.hideBalances
    val cycle = snapshot.cycle
    val budgeted = snapshot.categories.filter { it.kind == CategoryKind.EXPENSE && !it.hidden && (it.budgetLimit ?: 0L) > 0 }
    val totalLimit = budgeted.sumOf { it.budgetLimit ?: 0L }
    val totalSpent = budgeted.sumOf { ledger.spent(it.id).coerceAtLeast(0) }
    val daysLeft = cycle.daysUntilPayday(snapshot.today)
    val pace = cycle.dayOfCycle(snapshot.today).toFloat() / cycle.totalDays
    val usedFraction = if (totalLimit > 0) totalSpent.toFloat() / totalLimit else 0f
    var open by rememberSaveable { mutableStateOf<Long?>(null) }

    val budget = remember(ledger, snapshot.settings.spendingBudget) { MonthlyBudget.of(ledger, snapshot.settings.spendingBudget) }
    val spent = remember(ledger) { ledger.totalSpent(cycle).coerceAtLeast(0) }
    var changing by rememberSaveable { mutableStateOf(false) }
    PlanScaffold(
        current = Routes.PLAN, onSelectTab = onSelectTab,
        headline = {
            if (budget != null) BudgetHeadline(UiFormat.spentSince(snapshot.cycle), budget, daysLeft, hidden) { changing = !changing } else SpentHeadline(UiFormat.spentSince(snapshot.cycle), spent, hidden)
        },
        // Scrolled, the top keeps the amount, like Today and Money.
        small = {
            Text(UiFormat.spentSince(snapshot.cycle), style = Type.small, color = Leftover.colors.muted, modifier = Modifier.travels(Travels.LABEL))
            Amount(spent, hidden, Type.h2, Modifier.travels(Travels.NUMBER), color = if (budget != null && budget.left < 0) Leftover.colors.emberText else Leftover.colors.heroNumber)
        },
    ) {
        val view = snapshot.settings.budgetView
        val period = app.leftover.domain.BudgetPeriod.of(view, snapshot.today, cycle)
        val periodDaysLeft = (java.time.temporal.ChronoUnit.DAYS.between(snapshot.today, period.end) + 1).toInt().coerceAtLeast(1)
        if (budget == null || changing) BudgetForm(snapshot, first = budget == null, hidden, onSetBudget, onEditLimits) { changing = false }
        SpokenFor(snapshot, hidden, onOpenBreakdown)

        // What's coming first, then what each category has left.
        PlanSection("Bills and EMIs", "All bills", { onSelectTab(Routes.BILLS) }) {
            val upcoming = (
                snapshot.bills.filter { !it.archived }.map { DueLine(it.name, it.icon, null, it.amount, ledger.billNextDue(it), "Change this bill") { onOpenBill(it.id) } } +
                    EmiSchedule.running(snapshot.emis).mapNotNull { e ->
                        EmiSchedule.summary(e, snapshot.today).nextDue?.let { DueLine(e.name, "bank", "EMI, ${e.paidMonths} of ${e.totalMonths} paid", e.monthlyAmount, it, "Open this EMI") { onOpenEmi(e.id) } }
                    }
                ).sortedBy { it.due }.take(3)
            if (upcoming.isEmpty()) Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) { listOf("Netflix", "Spotify", "Airtel").forEach { app.leftover.ui.components.BrandTile(app.leftover.domain.Brands.find(it)!!, Modifier.border(2.dp, c.surface, RoundedCornerShape(11.dp)), 40.dp) } }
                Text("No bills yet. Add rent, Wi-Fi or a phone plan so they're set aside each month.", style = Type.caption, color = c.muted, modifier = Modifier.weight(1f))
            }
            upcoming.forEachIndexed { i, line ->
                val due = line.due
                if (i > 0) Divider()
                Row(Modifier.fillMaxWidth().clickable(onClickLabel = line.action, role = Role.Button, onClick = line.open).heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BillPicture(line.name, line.icon, 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(line.name, style = Type.bodyStrong, color = c.ink)
                        Text(app.leftover.domain.TodayNeeds.whenDue(due, snapshot.today).let { if (it.startsWith("In ")) "${UiRange.format(due)} · ${it.lowercase()}" else it }.let { if (line.kind != null) "$it · ${line.kind}" else it }, style = Type.small, color = if (due <= snapshot.today.plusDays(1)) c.emberText else c.muted)
                    }
                    Text(Money.display(line.amount, hidden), style = Type.bodyExtra, color = c.ink)
                }
            }
            // Found in bank texts by versions up to 0.11.1. Kept for anyone who still has some to track.
            if (snapshot.mandates.isNotEmpty()) {
                val fresh = snapshot.mandates.count { it.status == app.leftover.data.db.MandateStatus.NEW }
                Divider()
                app.leftover.ui.components.SettingsRow("UPI AutoPay", "Recurring debits found earlier", onOpenMandates, value = if (fresh > 0) "$fresh new" else null, warning = fresh > 0)
            }
        }

        PlanSection("Goals", "All goals", { onSelectTab(Routes.GOALS) }) {
            if (snapshot.goals.isEmpty()) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                app.leftover.ui.components.SceneBuddy(app.leftover.domain.Scene.GOALS, 72.dp)
                Text("Nothing saved for yet. A trip, a phone or an emergency fund, set aside each payday.", style = Type.caption, color = c.muted, modifier = Modifier.weight(1f))
            }
            snapshot.goals.take(3).forEachIndexed { i, goal ->
                if (i > 0) Divider()
                val progress = progressOf(snapshot, goal)
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenGoal(goal.id) }.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(goal.name, style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                        Text("${progress.percent}%", style = Type.bodyExtra, color = c.ink)
                    }
                    ProgressBar(progress.percent / 100f, color = c.limeDeep, track = c.track)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Categories", style = Type.title, color = c.ink)
            Row {
                Box(Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onCategories).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text("Manage", style = Type.captionBold, color = c.muted)
                }
                Box(Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onEditLimits).padding(start = 8.dp), contentAlignment = Alignment.Center) {
                    Text("Edit limits", style = Type.captionBold, color = c.ink)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Budgets run payday to payday. Someone who chose weeks or months before keeps them, and the way back.
            if (view != app.leftover.domain.BudgetView.PAYDAY) app.leftover.ui.components.Segmented(app.leftover.domain.BudgetView.entries.map { it.label }, view.label, { picked ->
                app.leftover.domain.BudgetView.entries.firstOrNull { it.label == picked }?.let(onSetView)
            })
            Text(
                "${app.leftover.domain.BudgetPeriod.title(view)} · ${UiRange.format(period.start)} – ${UiRange.format(period.end)} · $periodDaysLeft ${if (periodDaysLeft == 1) "day" else "days"} left" +
                    if (view != app.leftover.domain.BudgetView.PAYDAY) ". Limits run from payday to payday, scaled to these days." else "",
                style = Type.small, color = c.muted,
            )
        }

        Column {
            snapshot.categories.filter { it.kind == CategoryKind.EXPENSE && !it.hidden }.forEachIndexed { index, cat ->
                if (index > 0) Divider()
                val spent = ledger.spent(cat.id, period).coerceAtLeast(0)
                val limit = cat.budgetLimit?.let { app.leftover.domain.BudgetPeriod.scaledLimit(it, period, cycle) }
                val over = limit != null && spent > limit
                val expanded = open == cat.id
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = if (expanded) null else cat.id }.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategoryTile(cat.icon, cat.color, size = 40.dp, name = cat.name)
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, style = Type.bodyStrong, color = c.ink)
                            Text(if (limit != null) "${Money.display(spent, hidden)} of ${Money.display(limit, hidden)}" else "${Money.display(spent, hidden)} spent · no limit", style = Type.small, color = c.muted)
                        }
                        if (limit != null) {
                            Text(
                                if (over) "${Money.display(spent - limit, hidden)} over" else "${Money.display(limit - spent, hidden)} left",
                                style = Type.bodyExtra, color = if (over) c.emberText else c.ink,
                            )
                        }
                    }
                    if (limit != null && limit > 0) {
                        ProgressBar(spent.toFloat() / limit, color = if (over) c.ember else c.limeDeep, track = if (over) c.emberBg else c.track)
                    }
                    if (expanded) {
                        val average = (1..3).map { ledger.spent(cat.id, app.leftover.domain.BudgetPeriod.of(view, snapshot.today, cycle, back = it)).coerceAtLeast(0) }.average().toLong()
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfoPill(app.leftover.domain.BudgetPeriod.averageLabel(view), Money.display(average, hidden), Modifier.weight(1f))
                            InfoPill("Per day now", if (limit != null && !over) Money.display((limit - spent) / periodDaysLeft, hidden) else "₹0", Modifier.weight(1f))
                        }
                        ToggleRow("Roll unspent into next month", null, cat.rollover, { onToggleRollover(cat) })
                    }
                }
            }
        }
    }
}

private object UiRange {
    fun format(date: LocalDate): String = "${date.dayOfMonth} ${date.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)}"
}

@Composable
private fun InfoPill(label: String, value: String, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    Column(modifier.clip(Radius.sm).background(c.surfaceAlt).padding(10.dp)) {
        Text(label, style = Type.smallBold, color = c.muted)
        Text(value, style = Type.bodyExtra, color = c.ink)
    }
}

@Composable
fun EditLimitsScreen(snapshot: Snapshot, onClose: () -> Unit, onSave: (List<CategoryEntity>) -> Unit) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val categories = snapshot.categories.filter { it.kind == CategoryKind.EXPENSE && !it.hidden }
    var limits by remember { mutableStateOf(categories.associate { it.id to (it.budgetLimit ?: 0L) }) }
    val total = limits.values.sum()
    val smoothed = if (snapshot.settings.irregularIncome) ledger.incomePlan else null
    val income = smoothed?.floor ?: if (snapshot.settings.usualIncome > 0) snapshot.settings.usualIncome else ledger.income()
    val fixed = snapshot.bills.sumOf { it.perMonth } + EmiSchedule.monthly(snapshot.emis) + snapshot.goals.sumOf { it.setAside }
    val room = income - fixed
    val over = total > room && income > 0

    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().clipToBounds().imePadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BackButton(onClose, "Close", close = true)
        Text("Budget limits", style = Type.h2, color = c.ink, modifier = Modifier.weight(1f))
        app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.LIMITS, scrolled = { scroll.value })
    }
    Column(Modifier.padding(horizontal = 20.dp)) {
        HeroCard(spacing = 10.dp) { c ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text("Budgeted per month", style = Type.caption, color = c.onHeroMuted)
                Text(Money.format(total), style = Type.h2, color = if (over) c.ember else c.heroNumber)
            }
            ProgressBar(if (room > 0) total.toFloat() / room else 0f, color = if (over) c.ember else c.heroNumber, track = c.onHeroMuted.copy(alpha = 0.3f))
            Text(
                when {
                    income <= 0 -> "Add your usual income in Settings, under Payday and income, to see how much room you have."
                    over -> "${Money.format(total - room)} more than you have after bills and goals (${Money.format(room)}). Lower a limit or a goal."
                    else -> "${Money.format(room - total)} unbudgeted after ${Money.format(income)} ${if (smoothed != null) "in your leanest month" else "income"} − ${Money.format(fixed)} bills & goals."
                },
                style = Type.small, color = c.onHeroMuted,
            )
        }
    }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 12.dp)) {
            Card(padding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                categories.forEachIndexed { index, cat ->
                    if (index > 0) Divider()
                    val average = (1..3).map { ledger.spent(cat.id, snapshot.cycle.back(it)).coerceAtLeast(0) }.average().toLong()
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, style = Type.bodyStrong, color = c.ink)
                            Text("Usually ${Money.format(average)}", style = Type.small, color = c.muted)
                        }
                        Stepper("−", "Lower ${cat.name} by ₹500") { limits = limits + (cat.id to (((limits[cat.id] ?: 0L) - rupees(500)).coerceAtLeast(0))) }
                        Text(Money.format(limits[cat.id] ?: 0L), style = Type.bodyExtra, color = c.ink, modifier = Modifier.width(66.dp), maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                        Stepper("+", "Raise ${cat.name} by ₹500") { limits = limits + (cat.id to ((limits[cat.id] ?: 0L) + rupees(500))) }
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 16.dp)) {
            LButton("Save limits · from next month", {
                onSave(categories.map { it.copy(budgetLimit = (limits[it.id] ?: 0L).takeIf { v -> v > 0 }) })
                onClose()
            })
        }
    }
}

@Composable
private fun Stepper(symbol: String, description: String, onClick: () -> Unit) {
    val c = Leftover.colors
    Box(
        Modifier.size(44.dp).clip(Radius.sm).background(c.ground).border(1.dp, c.border, Radius.sm)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(symbol, style = Type.title, color = c.ink) }
}

/** A bill or EMI as Plan lists it. */
private class DueLine(val name: String, val icon: String, val kind: String?, val amount: Long, val due: java.time.LocalDate, val action: String, val open: () -> Unit)

/** A titled part of the Plan page with a link to the full list. */
@Composable
private fun PlanSection(title: String, linkLabel: String, onLink: () -> Unit, content: @Composable () -> Unit) {
    val c = Leftover.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Type.title, color = c.ink, modifier = Modifier.weight(1f))
            Box(Modifier.heightIn(min = 44.dp).clip(Radius.sm).clickable(role = Role.Button, onClick = onLink).padding(start = 8.dp), contentAlignment = Alignment.Center) {
                Text(linkLabel, style = Type.captionBold, color = c.ink)
            }
        }
        content()
    }
}
