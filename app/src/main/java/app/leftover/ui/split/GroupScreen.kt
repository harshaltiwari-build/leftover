package app.leftover.ui.split

import app.leftover.domain.Scene
import app.leftover.ui.components.SceneHint
import app.leftover.ui.components.Travels
import app.leftover.ui.components.travels
import app.leftover.ui.components.PinnedNumber
import app.leftover.ui.components.EntryTile
import app.leftover.ui.theme.rise
import app.leftover.ui.theme.Motion
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.domain.ME
import app.leftover.domain.toLocalDate
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.IconTile
import app.leftover.ui.components.LButton
import app.leftover.ui.components.ProgressBar
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.theme.CategoryPalette
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.data.db.GroupEntity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import app.leftover.data.db.GroupKind
import app.leftover.domain.TripDates
import app.leftover.ui.components.DateRangeSheet
import app.leftover.ui.components.Segmented
import java.time.LocalDate
import app.leftover.ui.theme.Type
import kotlin.math.abs
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.leftover.data.db.SettleDirection
import app.leftover.data.db.SettleMethod
import app.leftover.domain.Transfer
import app.leftover.ui.components.CategoryTile

private const val EXPENSES = "Expenses"
private const val SETTLE = "Settle up"
private const val TOTALS = "Totals"

/**
 * One group. Your position is on top; below it, three tabs: the bills day by day, the fewest payments that square
 * everyone, and what it has cost so far against its budget.
 */
@Composable
fun GroupScreen(
    snapshot: Snapshot,
    groupId: Long,
    onBack: () -> Unit,
    onSplitBill: () -> Unit,
    onSettle: (personId: Long, amount: Long) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onEditExpense: (Long) -> Unit = {},
    onDeleteGroup: () -> Unit = {},
    onUpdateGroup: (GroupEntity) -> Unit = {},
    onDeleteSettlement: (Long) -> Unit = {},
    onSaveMyUpi: (String?) -> Unit = {},
) {
    val c = Leftover.colors
    val book = snapshot.shared
    val hidden = snapshot.settings.hideBalances
    val summary = book.summary(groupId)
    if (summary == null) {
        Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().padding(20.dp)) {
            BackButton(onBack)
        SceneHint(Scene.GONE, "This group isn't here any more.")
        }
        return
    }
    val group = summary.group
    fun nameOf(id: Long) = if (id == ME) "You" else book.person(id)?.name ?: "Friend"
    val members = listOf(ME) + book.groupMembers(groupId).map { it.id }
    val isTrip = group.kind == GroupKind.TRIP || group.kind == GroupKind.EVENT
    val start = group.startEpochDay?.let(LocalDate::ofEpochDay)
    val end = group.endEpochDay?.let(LocalDate::ofEpochDay)
    val yours = summary.nets[ME] ?: 0L
    var tab by rememberSaveable { mutableStateOf(EXPENSES) }
    var options by rememberSaveable { mutableStateOf(false) }
    var pickingDates by rememberSaveable { mutableStateOf(false) }

    app.leftover.ui.components.InkPage(
        onBack = onBack,
        pinned = { PinnedNumber(group.name, abs(yours), hidden, showPaise = true) }, bottom = 24.dp, spacing = 20.dp, footer = { LButton("Add an expense", onSplitBill, modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), icon = LeftoverIcons.Plus) },
        head = { c ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            BackButton(onBack)
        Column(Modifier.weight(1f)) {
            Text(group.name, style = Type.h2, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.travels(Travels.LABEL))
            Text(
                (if (start != null && end != null) TripDates.describe(start, end, snapshot.today) else group.kind.label()) + " · ${members.size} people",
                style = Type.small, color = c.muted,
            )
        }
        app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.GROUP)
        IconTile(LeftoverIcons.Settings, { options = !options }, "Group options")
        }
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (yours > 0) "You get back" else if (yours < 0) "You owe" else "All settled up", style = Type.caption, color = c.onHeroMuted)
                Amount(abs(yours), hidden, Type.display36, Modifier.travels(Travels.NUMBER), color = c.heroNumber, showPaise = true)
            }
            if (yours != 0L && tab != SETTLE) Text(
                SETTLE, style = Type.captionBold, color = c.onLime,
                modifier = Modifier.heightIn(min = 44.dp).clip(Radius.pill).background(c.lime).clickable(role = Role.Button, onClickLabel = "See who pays whom") { tab = SETTLE }.padding(horizontal = 18.dp, vertical = 13.dp),
            )
        }}
        },
    ) {
            
            if (options) GroupOptions(group, isTrip, start != null, onPickDates = { pickingDates = true }, onUpdateGroup, onDeleteGroup, onBack)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                members.forEach { id ->
                    val net = summary.nets[id] ?: 0L
                    Column(Modifier.widthIn(min = 60.dp, max = 96.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PersonAvatar(book.person(id), size = 44.dp)
                        Text(nameOf(id), style = Type.smallBold, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (net > 0) (if (id == ME) "get back" else "gets back") else if (net < 0) (if (id == ME) "owe" else "owes") else "settled", style = Type.small, color = c.muted, maxLines = 1)
                    }
                }
            }
            Segmented(listOf(EXPENSES, SETTLE, TOTALS), tab, { tab = it })
            AnimatedContent(
                tab, label = "group-tab",
                transitionSpec = { (fadeIn(tween(220, 60)) + slideInVertically(tween(Motion.ENTER_MS, easing = Motion.settle)) { 48 }) togetherWith fadeOut(tween(90)) using SizeTransform(clip = false) },
            ) { shown ->
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (shown) {
                        SETTLE -> SettleTab(snapshot, summary.plan, groupId, ::nameOf, onSettle, onSaveMyUpi)
                        TOTALS -> TotalsTab(snapshot, summary, members.size)
                        else -> ExpensesTab(snapshot, groupId, ::nameOf, onDeleteExpense, onEditExpense, onDeleteSettlement)
                    }
                }
            }
        }
    DateRangeSheet(
        pickingDates, "When is it?", start, end, snapshot.today, latest = null, confirm = { "Save ${UiFormat.count(it, "day")}" },
        onPicked = { a, b -> onUpdateGroup(group.copy(startEpochDay = a.toEpochDay(), endEpochDay = b.toEpochDay())) }, onDismiss = { pickingDates = false },
    )
}

/** Dates, archive and delete, out of the way until the options button is tapped. */
@Composable
private fun GroupOptions(group: GroupEntity, isTrip: Boolean, hasDates: Boolean, onPickDates: () -> Unit, onUpdateGroup: (GroupEntity) -> Unit, onDeleteGroup: () -> Unit, onBack: () -> Unit) {
    val c = Leftover.colors
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    app.leftover.ui.components.RenameSheet(renaming, group.name, onRename = { onUpdateGroup(group.copy(name = it)) }) { renaming = false }
    Card(modifier = Modifier.rise(), padding = PaddingValues(16.dp)) {
        when (confirm) {
            "archive" -> {
                Text("Archive ${group.name}?", style = Type.bodyExtra, color = c.ink)
                Text("It leaves the Split list. Bills and what people owe stay exactly as they are, so balances with friends don't change.", style = Type.caption, color = c.muted)
            }
            "delete" -> {
                Text("Delete ${group.name}?", style = Type.bodyExtra, color = c.ink)
                Text("The group goes away for good. Its bills and payments stay on each friend's page, so nobody's balance changes.", style = Type.caption, color = c.muted)
            }
            else -> Text("Group options", style = Type.bodyExtra, color = c.ink)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val part = Modifier.weight(1f)
            when (confirm) {
                null -> {
                    if (isTrip) LButton(if (hasDates) "Dates" else "Add dates", onPickDates, modifier = part, kind = ButtonKind.Outline, height = 44.dp)
                    LButton("Rename", { renaming = true }, modifier = part, kind = ButtonKind.Outline, height = 44.dp)
                    LButton(if (group.archived) "Unarchive" else "Archive", { if (group.archived) onUpdateGroup(group.copy(archived = false)) else confirm = "archive" }, modifier = part, kind = ButtonKind.Outline, height = 44.dp)
                    LButton("Delete", { confirm = "delete" }, modifier = part, kind = ButtonKind.Outline, height = 44.dp)
                }
                else -> {
                    LButton("Keep", { confirm = null }, modifier = part, kind = ButtonKind.Outline, height = 44.dp)
                    if (confirm == "archive") LButton("Archive", { onUpdateGroup(group.copy(archived = true)); onBack() }, modifier = part, height = 44.dp)
                    else LButton("Delete group", onDeleteGroup, modifier = part, height = 44.dp)
                }
            }
        }
    }
}

/** A bill or a payment on the group's timeline. */
private data class GroupLine(val key: String, val title: String, val at: Long, val caption: String, val iconKey: String, val colorKey: String, val side: String, val amount: Long)

@Composable
private fun ExpensesTab(snapshot: Snapshot, groupId: Long, nameOf: (Long) -> String, onDeleteExpense: (Long) -> Unit, onEditExpense: (Long) -> Unit, onDeleteSettlement: (Long) -> Unit) {
    val c = Leftover.colors
    val book = snapshot.shared
    val hidden = snapshot.settings.hideBalances
    var filter by rememberSaveable { mutableStateOf("All") }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var confirming by rememberSaveable { mutableStateOf<String?>(null) }

    val bills = if (filter == "Payments") emptyList() else book.expensesOf(groupId)
        .filter { filter == "All" || it.paidBy == ME || book.shareOf(it.id, ME) > 0 }
        .map { bill ->
            val mine = book.shareOf(bill.id, ME)
            val category = snapshot.ledger.category(bill.categoryId)
            val (side, amount) = when {
                bill.paidBy == ME -> "you lent" to bill.total - mine
                mine > 0 -> "you borrowed" to -mine
                else -> "not yours" to 0L
            }
            GroupLine("e${bill.id}", bill.title, bill.occurredAt, "${nameOf(bill.paidBy)} paid ${app.leftover.domain.Money.display(bill.total, hidden)}", category?.icon ?: "receipt", category?.color ?: "grey", side, amount)
        }
    val payments = if (filter == "Mine") emptyList() else book.settlements.filter { it.groupId == groupId }.map { s ->
        val youPaid = s.direction == SettleDirection.YOU_PAID
        GroupLine("s${s.id}", if (youPaid) "You paid ${nameOf(s.personId)}" else "${nameOf(s.personId)} paid you", s.occurredAt, (if (s.method == SettleMethod.UPI) "Payment by UPI" else "Payment in cash") + book.coveredTitles(s).let { if (it.isEmpty()) "" else " · for $it" }, "cash", "mint", if (youPaid) "you paid" else "you got", s.amount)
    }
    val lines = (bills + payments).filter { query.isNullOrBlank() || it.title.contains(query!!.trim(), true) || it.caption.contains(query!!.trim(), true) }.sortedByDescending { it.at }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("All", "Mine", "Payments").forEach { Chip(it, filter == it, { filter = it }) }
        Spacer(Modifier.weight(1f))
        IconTile(if (query == null) LeftoverIcons.Search else LeftoverIcons.Close, { query = if (query == null) "" else null }, if (query == null) "Search this group" else "Close search")
    }
    query?.let { text ->
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Radius.md).background(c.surface).border(1.dp, c.border, Radius.md).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) Text("Search bills and people", style = Type.body, color = c.subtle)
            BasicTextField(text, { query = it.take(40) }, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search this group" })
        }
    }
    if (lines.isEmpty()) {
        Card { SceneHint(if (!query.isNullOrBlank()) Scene.NO_MATCH else Scene.GROUP_BILLS, if (!query.isNullOrBlank()) "Nothing matches." else if (filter == "Payments") "No payments yet." else "No bills yet.") }
        return
    }
    lines.groupBy { it.at.toLocalDate() }.forEach { (date, ofDay) ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(UiFormat.dayHeader(date, snapshot.today))
            Card {
                ofDay.forEachIndexed { index, line ->
                    if (index > 0) Divider()
                    val isBill = line.key.startsWith("e")
                    val id = line.key.drop(1).toLong()
                    if (confirming == line.key) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isBill) "Delete this bill?" else "Delete this payment?", style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                            Chip("Keep", false, { confirming = null })
                            Chip("Delete", true, { confirming = null; if (isBill) onDeleteExpense(id) else onDeleteSettlement(id) })
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 72.dp).let { if (isBill) it.clickable(onClickLabel = "Edit") { onEditExpense(id) } else it }.padding(start = 14.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            EntryTile(line.title, line.iconKey, line.colorKey)
                            Column(Modifier.weight(1f)) {
                                Text(line.title, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(line.caption, style = Type.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(line.side, style = Type.small, color = c.muted)
                                if (line.amount != 0L) Amount(abs(line.amount), hidden, Type.bodyExtra, color = if (!isBill) c.ink else if (line.amount > 0) c.positive else c.emberText)
                            }
                            IconTile(LeftoverIcons.Trash, { confirming = line.key }, "Delete ${line.title}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettleTab(snapshot: Snapshot, plan: List<Transfer>, groupId: Long, nameOf: (Long) -> String, onSettle: (Long, Long) -> Unit, onSaveMyUpi: (String?) -> Unit) {
    val c = Leftover.colors
    val book = snapshot.shared
    val hidden = snapshot.settings.hideBalances
    var reminding by rememberSaveable { mutableStateOf<Long?>(null) }
    if (plan.isEmpty()) {
        Card { SceneHint(Scene.SETTLED, "Everyone's square. Nothing to pay.") }
        return
    }
    val pay = plan.filter { it.from == ME }
    val collect = plan.filter { it.to == ME }
    val others = plan - pay.toSet() - collect.toSet()

    @Composable fun Mine(transfer: Transfer, other: Long, actions: @Composable RowScope.() -> Unit) {
        Card(padding = PaddingValues(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PersonAvatar(book.person(other), size = 44.dp)
                Text(if (transfer.from == ME) "You pay ${nameOf(other)}" else "${nameOf(other)} pays you", style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                Amount(transfer.amount, hidden, Type.h2, color = if (transfer.from == ME) c.emberText else c.positive, showPaise = true)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { actions() }
        }
    }
    if (pay.isNotEmpty()) {
        SectionLabel("You owe")
        pay.forEach { t ->
            Mine(t, t.to) { LButton("Pay or record", { onSettle(t.to, t.amount) }, height = 48.dp) }
        }
    }
    if (collect.isNotEmpty()) {
        SectionLabel("You get back")
        collect.forEach { t ->
            Mine(t, t.from) {
                LButton("Remind", { reminding = if (reminding == t.from) null else t.from }, modifier = Modifier.weight(1f), height = 48.dp, icon = LeftoverIcons.Message)
                LButton("Got it", { onSettle(t.from, t.amount) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
            }
            val person = book.person(t.from)
            if (reminding == t.from && person != null) ReminderCard(person, t.amount, book, snapshot.settings, onSaveMyUpi, onClose = { reminding = null }, groupId = groupId)
        }
    }
    if (others.isNotEmpty()) {
        SectionLabel("Between others")
        Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            others.forEachIndexed { index, t ->
                if (index > 0) Divider()
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PersonAvatar(book.person(t.from), size = 32.dp)
                    Text("${nameOf(t.from)} pays ${nameOf(t.to)}", style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                    Amount(t.amount, hidden, Type.bodyExtra, showPaise = true)
                }
            }
        }
    }
    Text(
        "This is the fewest payments that settles the group." + if (others.isNotEmpty()) " Payments between other people aren't tracked here." else "",
        style = Type.small, color = c.muted,
    )
}

@Composable
private fun TotalsTab(snapshot: Snapshot, summary: app.leftover.domain.GroupSummary, people: Int) {
    val c = Leftover.colors
    val book = snapshot.shared
    val hidden = snapshot.settings.hideBalances
    val group = summary.group
    var mine by rememberSaveable { mutableStateOf(false) }
    // "My share" reads the budget as your part of the bills against your even slice of it.
    val budget = group.budget?.let { if (mine) TripDates.budgetShare(it, people) else it }
    val shown = if (mine) summary.yourShare else summary.total

    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
        listOf("Group total" to summary.total, "Your share" to summary.yourShare, "You paid" to book.expensesOf(group.id).filter { it.paidBy == ME }.sumOf { it.total }).forEachIndexed { index, (label, amount) ->
            if (index > 0) Divider()
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = Type.body, color = c.muted)
                Amount(amount, hidden, if (index == 0) Type.h2 else Type.bodyExtra)
            }
        }
    }
    if (budget != null && budget > 0) {
        Card(padding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Segmented(listOf("Whole group", "My share"), if (mine) "My share" else "Whole group", { mine = it == "My share" })
                ProgressBar(shown.toFloat() / budget, color = if (shown > budget) c.ember else c.ink)
                Row {
                    Amount(abs(budget - shown), hidden, Type.captionBold)
                    Text(if (shown > budget) " over " else " left of ", style = Type.caption, color = c.muted)
                    Text(if (mine) "your slice of the budget" else "the budget", style = Type.caption, color = c.muted)
                }
                if (mine) Text("Your slice is the budget split evenly between $people people.", style = Type.small, color = c.muted)
            }
        }
    }
    if (summary.byCategory.isNotEmpty()) {
        SectionLabel("Where it went")
        Card(padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            summary.byCategory.forEachIndexed { index, (categoryId, amount) ->
                if (index > 0) Divider()
                val category = snapshot.ledger.category(categoryId)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CategoryTile(category?.icon ?: "receipt", category?.color ?: "grey")
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(category?.name ?: "Other", style = Type.bodyStrong, color = c.ink)
                            Amount(amount, hidden, Type.bodyStrong)
                        }
                        ProgressBar(amount.toFloat() / summary.total, color = CategoryPalette.of(category?.color ?: "grey"))
                    }
                }
            }
        }
    } else Card { SceneHint(Scene.GROUP_TOTALS, "Totals appear once the group has a bill.") }
}
