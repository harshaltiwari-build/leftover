package app.leftover.ui.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.AccountType
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.domain.DateStyle
import app.leftover.domain.HistoryKind
import app.leftover.domain.HistoryRow
import app.leftover.domain.ME
import app.leftover.domain.MoneyManagerImport
import app.leftover.domain.SplitwiseImport
import app.leftover.domain.SplitwisePlan
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type
import java.time.ZoneId
import kotlin.math.abs

/** What to save from a Splitwise file, once the person has said who's who. */
data class SplitwiseChoice(val name: String, val groupId: Long?, val members: List<String>, val me: Int, val people: Map<Int, Long>, val plan: SplitwisePlan)

/** "goa-trip_2026-10-10_export.csv" → "Goa trip". */
internal fun groupNameFrom(fileName: String): String = fileName.substringBeforeLast('.').replace(Regex("(?i)[_ -]*export.*$|[_ -]*\\d{4}-\\d{2}-\\d{2}.*$|\\s*\\(\\d+\\)$"), "")
    .replace(Regex("[-_]+"), " ").trim().replaceFirstChar { it.uppercase() }.take(30).ifBlank { "Splitwise group" }

private fun skipped(otherCurrency: Int, unreadable: Int): String? = listOfNotNull(
    if (otherCurrency > 0) "${UiFormat.count(otherCurrency, "line")} not in rupees" else null,
    if (unreadable > 0) "${UiFormat.count(unreadable, "line")} that couldn't be read" else null,
).takeIf { it.isNotEmpty() }?.joinToString(" and ", prefix = "Left out: ", postfix = ".")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitwisePanel(snapshot: Snapshot, table: List<List<String>>, fileName: String, working: Boolean, onImport: (SplitwiseChoice) -> Unit) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val book = snapshot.shared
    val file = remember(table) { SplitwiseImport.read(table) } ?: return
    val myName = snapshot.settings.name.trim()
    fun first(name: String) = name.trim().substringBefore(' ').lowercase()
    var me by rememberSaveable(fileName) { mutableStateOf(file.members.indexOfFirst { it.equals(myName, true) }.takeIf { it >= 0 } ?: file.members.indexOfFirst { myName.isNotEmpty() && first(it) == first(myName) }) }
    var name by rememberSaveable(fileName) { mutableStateOf(groupNameFrom(fileName)) }
    // Members kept apart from a friend of the same name.
    var separate by rememberSaveable(fileName) { mutableStateOf(emptySet<Int>()) }
    val group = book.groups.firstOrNull { !it.archived && it.name.equals(name.trim(), true) }
    val alike = file.members.indices.filter { it != me }.mapNotNull { i ->
        val exact = book.people.filter { it.name.equals(file.members[i], true) }
        (exact.singleOrNull() ?: book.people.filter { first(it.name) == first(file.members[i]) }.singleOrNull())?.let { i to it }
    }.distinctBy { it.second.id }.toMap()
    val people = alike.filterKeys { it !in separate }.mapValues { it.value.id }
    val whole = remember(file, me) { if (me >= 0) SplitwiseImport.plan(file, me) else null }
    val plan = remember(whole, group, people, book) { whole?.let { SplitwiseImport.fresh(it, book, group?.id) { i -> if (i == me) ME else people[i] } } }

    Card(padding = PaddingValues(16.dp)) {
        Text("A Splitwise group", style = Type.title, color = c.ink)
        Text("${UiFormat.count(file.rows.size, "line")} between ${UiFormat.count(file.members.size, "person", "people")}. Balances come out the same as in Splitwise, and your accounts don't move.", style = Type.caption, color = c.muted)
        skipped(file.otherCurrency, file.unreadable)?.let { Text(it, style = Type.captionBold, color = c.emberText, modifier = Modifier.padding(top = 8.dp)) }
    }
    LabeledField("Group name", name, "Goa trip", { name = it.take(30) }, KeyboardType.Text, capitalize = true)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Which one is you?")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            file.members.forEachIndexed { i, member -> Chip(member, me == i, { me = i }) }
        }
    }
    if (whole == null || plan == null) return

    SectionLabel("Where everyone stands")
    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
        file.members.indices.sortedBy { it != me }.forEachIndexed { index, i ->
            if (index > 0) Divider()
            val net = file.rows.sumOf { it.nets[i] }
            val friend = alike[i]
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(if (i == me) "You" else file.members[i], style = Type.bodyStrong, color = c.ink)
                    Text(
                        (if (net > 0) "gets back" else if (net < 0) "owes" else "settled up").let { if (i == me && net > 0) "get back" else if (i == me && net < 0) "owe" else it } +
                            if (i == me) "" else if (i in people) " · your friend ${friend!!.name}" else " · new friend",
                        style = Type.small, color = c.muted,
                    )
                }
                if (net != 0L) Amount(abs(net), hidden, Type.bodyExtra, color = if (net > 0) c.positive else c.emberText, showPaise = true)
                if (friend != null && i != me) Chip(if (i in people) "Not them" else "Same person", false, { separate = if (i in separate) separate - i else separate + i })
            }
        }
    }
    val had = whole.bills.size + whole.payments.size - plan.bills.size - plan.payments.size
    val notes = listOfNotNull(
        if (group != null) "Adds to your group ${group.name}." + (if (had > 0) " ${UiFormat.count(had, "line")} already there will be left out." else "") else null,
        if (whole.betweenOthers > 0) "${UiFormat.count(whole.betweenOthers, "payment")} between other people ${if (whole.betweenOthers == 1) "is" else "are"} added as bills, so who owes whom stays right." else null,
        if (whole.nothingOwed > 0) "${UiFormat.count(whole.nothingOwed, "line")} where nobody owed anything won't be added." else null,
    )
    notes.forEach { Text(it, style = Type.small, color = c.muted) }
    val count = plan.bills.size + plan.payments.size
    LButton(
        if (working) "Importing…" else if (count == 0) "Nothing new to add" else "Import ${UiFormat.count(plan.bills.size, "bill")}" + if (plan.payments.isNotEmpty()) " and ${UiFormat.count(plan.payments.size, "payment")}" else "",
        { onImport(SplitwiseChoice(name.trim(), group?.id, file.members, me, people, plan)) }, enabled = count > 0 && name.isNotBlank() && !working,
    )
}

/** What to save from another app's history. */
data class HistoryChoice(val rows: List<Pair<TransactionEntity, String?>>, val addCategories: Boolean, val keepBalances: Boolean)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryPanel(snapshot: Snapshot, table: List<List<String>>, working: Boolean, onImport: (HistoryChoice) -> Unit) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    var style by rememberSaveable { mutableStateOf<String?>(null) }
    val file = remember(table, style) { MoneyManagerImport.read(table, style?.let(DateStyle::valueOf)) } ?: return
    val accounts = snapshot.accounts.filter { !it.archived }
    val fallback = accounts.firstOrNull { it.type == AccountType.BANK } ?: accounts.firstOrNull()
    var chosen by rememberSaveable { mutableStateOf(emptyMap<String, Long>()) }
    fun accountFor(name: String): Long? = chosen[name] ?: accounts.firstOrNull { it.name.equals(name.trim(), true) }?.id ?: fallback?.id
    var addCategories by rememberSaveable { mutableStateOf(true) }
    var keepBalances by rememberSaveable { mutableStateOf(true) }
    var addDuplicates by rememberSaveable { mutableStateOf(false) }

    val duplicates = remember(file, snapshot.transactions) { MoneyManagerImport.duplicates(file.rows, snapshot.transactions) }
    // A transfer needs two different accounts here to mean anything.
    fun usable(row: HistoryRow) = accountFor(row.account) != null && (row.kind != HistoryKind.TRANSFER || accountFor(row.toAccount!!) != accountFor(row.account))
    val rows = file.rows.filterIndexed { i, row -> usable(row) && (addDuplicates || i !in duplicates) }
    val lostTransfers = file.rows.count { !usable(it) }
    val known = snapshot.categories.map { it.name.lowercase() to it.kind }.toSet()
    val missing = file.rows.filter { it.category != null && (it.category.lowercase() to if (it.kind == HistoryKind.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE) !in known }.mapNotNull { it.category }.distinct()

    Card(padding = PaddingValues(16.dp)) {
        Text("A Money Manager export", style = Type.title, color = c.ink)
        val dates = file.rows.map { it.date }
        Text(
            UiFormat.count(file.rows.size, "entry", "entries") + if (dates.isEmpty()) "" else ", ${UiFormat.dayMonth(dates.min())} ${dates.min().year} to ${UiFormat.dayMonth(dates.max())} ${dates.max().year}. Accounts and categories come across too.",
            style = Type.caption, color = c.muted,
        )
        skipped(file.otherCurrency, file.unreadable)?.let { Text(it, style = Type.captionBold, color = c.emberText, modifier = Modifier.padding(top = 8.dp)) }
    }
    if (file.styles.size > 1) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("How dates are written")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            file.styles.forEach { s -> Chip(s.label, file.style == s, { style = s.name }) }
        }
    }
    SectionLabel("Which account is which")
    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        file.accounts.forEachIndexed { index, name ->
            if (index > 0) Divider()
            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name.ifBlank { "No account" }, style = Type.bodyStrong, color = c.ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { a -> Chip(a.name, accountFor(name) == a.id, { chosen = chosen + (name to a.id) }) }
                }
            }
        }
    }
    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
        ToggleRow("Keep today's balances", "Only the history is added. Turn off if your balances here don't include this money yet.", keepBalances, { keepBalances = it })
        if (missing.isNotEmpty()) {
            Divider()
            ToggleRow("Add ${UiFormat.count(missing.size, "missing category", "missing categories")}", missing.take(4).joinToString() + if (missing.size > 4) " and ${missing.size - 4} more" else "", addCategories, { addCategories = it })
        }
        if (duplicates.isNotEmpty()) {
            Divider()
            ToggleRow("Add the possible duplicates too", "${duplicates.size} with the same day and amount as something already here.", addDuplicates, { addDuplicates = it })
        }
    }
    if (lostTransfers > 0) Text("${UiFormat.count(lostTransfers, "transfer")} won't be added, because both sides are the same account here.", style = Type.small, color = c.emberText)
    SectionLabel("Preview")
    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
        if (rows.isEmpty()) Text("Nothing to add.", style = Type.caption, color = c.muted, modifier = Modifier.padding(vertical = 16.dp))
        rows.take(5).forEachIndexed { index, r ->
            if (index > 0) Divider()
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(if (r.kind == HistoryKind.TRANSFER) "${r.account} to ${r.toAccount}" else r.title.ifBlank { r.category ?: "Entry" }, style = Type.bodyStrong, color = c.ink, maxLines = 1)
                    Text("${UiFormat.dayMonth(r.date)} ${r.date.year}" + (r.category?.let { " · $it" } ?: ""), style = Type.small, color = c.muted, maxLines = 1)
                }
                Amount(if (r.kind == HistoryKind.EXPENSE) -r.paise else r.paise, hidden, Type.bodyExtra, color = when (r.kind) { HistoryKind.INCOME -> c.positive; HistoryKind.TRANSFER -> c.muted; else -> c.ink }, signed = r.kind != HistoryKind.TRANSFER)
            }
        }
    }
    LButton(if (working) "Importing…" else "Import ${UiFormat.count(rows.size, "entry", "entries")}", enabled = rows.isNotEmpty() && !working, onClick = {
        val zone = ZoneId.systemDefault()
        onImport(HistoryChoice(rows.map { r ->
            TransactionEntity(
                type = when (r.kind) { HistoryKind.EXPENSE -> TxType.EXPENSE; HistoryKind.INCOME -> TxType.INCOME; HistoryKind.TRANSFER -> TxType.TRANSFER },
                amount = r.paise, accountId = accountFor(r.account)!!, toAccountId = r.toAccount?.let(::accountFor), merchant = if (r.kind == HistoryKind.TRANSFER) "" else r.title, note = if (r.kind == HistoryKind.TRANSFER) r.title else r.note,
                occurredAt = r.date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), source = TxSource.IMPORT,
            ) to r.category
        }, addCategories, keepBalances))
    })
}
