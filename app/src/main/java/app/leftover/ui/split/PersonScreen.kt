package app.leftover.ui.split

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.PersonEntity
import app.leftover.data.db.SettleDirection
import app.leftover.data.db.SettleMethod
import app.leftover.domain.FriendPage
import app.leftover.domain.Scene
import app.leftover.domain.UpiLink
import app.leftover.domain.toLocalDate
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.EntryTile
import app.leftover.ui.components.IconBadge
import app.leftover.ui.components.IconTile
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.PinnedNumber
import app.leftover.ui.components.SceneHint
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.components.SheetTitle
import app.leftover.ui.components.SheetWhile
import app.leftover.ui.components.TitleBuddy
import app.leftover.ui.components.Travels
import app.leftover.ui.components.travels
import app.leftover.ui.components.travelsAsTitle
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import kotlin.math.abs

/** One entry in a friend's history: a split bill or a payment between you. */
private data class HistoryEntry(
    val key: String,
    val title: String,
    val whenMillis: Long,
    val caption: String,
    /** Positive: they owe you more because of this. Negative: you owe them more. */
    val effect: Long,
    val iconKey: String,
    val colorKey: String,
) {
    val isBill get() = key.startsWith("e")
    val id get() = key.drop(1).toLong()
}

/**
 * A friend's page: who they are and where you stand on top, what you can do about it, what each of you has paid, the
 * groups you share, and everything between you by month.
 */
@Composable
fun PersonScreen(
    snapshot: Snapshot,
    personId: Long,
    onBack: () -> Unit,
    onSettle: () -> Unit,
    onSplitBill: () -> Unit,
    onUpdatePerson: (PersonEntity) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onEditExpense: (Long) -> Unit = {},
    onDeleteSettlement: (Long) -> Unit,
    onSaveMyUpi: (String?) -> Unit = {},
    onOpenGroup: (Long) -> Unit = {},
) {
    val book = snapshot.shared
    val hidden = snapshot.settings.hideBalances
    val person = book.person(personId)
    if (person == null) {
        Column(Modifier.fillMaxSize().background(Leftover.colors.ground).statusBarsPadding().padding(20.dp)) {
            BackButton(onBack)
            SceneHint(Scene.GONE, "This friend isn't here any more.")
        }
        return
    }
    val page = remember(book, personId) { FriendPage.of(book, personId) }
    val balance = page.balance
    var reminding by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    // The row that was tapped shows what can be done with it.
    var opened by rememberSaveable { mutableStateOf<String?>(null) }

    val paidBack = book.paidBackWith(personId)
    val history = buildList {
        book.expensesWith(personId).forEach { expense ->
            val theyOweYou = expense.paidBy != personId
            val amount = if (theyOweYou) book.shareOf(expense.id, personId) else book.shareOf(expense.id, 0L)
            val category = snapshot.ledger.category(expense.categoryId)
            add(
                HistoryEntry(
                    key = "e${expense.id}", title = expense.title, whenMillis = expense.occurredAt,
                    caption = (if (theyOweYou) "You paid" else "${person.name} paid") + if (expense.id in paidBack) " · paid back" else "",
                    effect = if (theyOweYou) amount else -amount, iconKey = category?.icon ?: "receipt", colorKey = category?.color ?: "grey",
                ),
            )
        }
        book.settlements.filter { it.personId == personId }.forEach { s ->
            val theyPaid = s.direction == SettleDirection.THEY_PAID
            add(
                HistoryEntry(
                    key = "s${s.id}", title = if (theyPaid) "${person.name} paid you" else "You paid ${person.name}", whenMillis = s.occurredAt,
                    caption = (if (s.method == SettleMethod.UPI) "By UPI" else "In cash") + book.coveredTitles(s).let { if (it.isEmpty()) "" else " · for $it" },
                    effect = if (theyPaid) -s.amount else s.amount, iconKey = "moneyback", colorKey = "grey",
                ),
            )
        }
    }.sortedByDescending { it.whenMillis }

    app.leftover.ui.components.InkPage(
        onBack = onBack,
        pinned = { PinnedNumber(person.name, abs(balance), hidden, showPaise = true) }, bottom = 40.dp, spacing = 24.dp,
        head = { c ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                BackButton(onBack)
                Spacer(Modifier.weight(1f))
                IconTile(LeftoverIcons.Pencil, { editing = true }, "Edit ${person.name}")
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                PersonAvatar(person, size = 60.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(person.name, style = Type.h1, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }.travelsAsTitle())
                    Text(
                        page.since?.let { "${UiFormat.count(page.bills, "bill")} together since ${UiFormat.dayMonthYear(it)}" } ?: "Nothing shared yet",
                        style = Type.small, color = c.muted,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (balance > 0) "Owes you" else if (balance < 0) "You owe" else "All settled up", style = Type.body, color = c.muted)
                Amount(abs(balance), hidden, Type.display48, Modifier.travels(Travels.NUMBER), color = c.heroNumber, showPaise = true)
            }; app.leftover.ui.components.TitleBuddy(Scene.PERSON, 72.dp) }
        },
    ) {
        Row(Modifier.fillMaxWidth()) {
            val part = Modifier.weight(1f)
            // The one that moves things on is lime: settling when there's something to settle, else sharing a bill.
            if (balance != 0L) RoundAction("Settle up", LeftoverIcons.CheckCircle, true, part, onSettle)
            RoundAction("Split a bill", LeftoverIcons.Receipt, balance == 0L, part, onSplitBill)
            if (balance > 0) RoundAction("Remind", LeftoverIcons.Bell, false, part) { reminding = !reminding }
            if (balance <= 0) RoundAction(if (person.upiId == null) "Add UPI id" else "UPI id", LeftoverIcons.Pencil, false, part) { editing = true }
        }
        if (reminding && balance > 0) ReminderCard(person, balance, book, snapshot.settings, onSaveMyUpi, onClose = { reminding = false })

        if (history.isEmpty()) Card { SceneHint(Scene.NOTHING_SHARED, "Split a bill with ${person.name} and it shows up here.", title = "Nothing shared yet") }
        else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("Between you")
            Card {
                PaidRow("You paid for ${person.name}", page.youCovered, hidden)
                Divider(Modifier.padding(horizontal = 16.dp))
                PaidRow("${person.name} paid for you", page.theyCovered, hidden)
                if (page.settled != 0L) {
                    Divider(Modifier.padding(horizontal = 16.dp))
                    PaidRow(if (page.settled > 0) "${person.name} paid you back" else "You paid back", abs(page.settled), hidden)
                }
            }
        }

        if (page.groups.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel(if (page.groups.size == 1) "Group you share" else "Groups you share")
            Card {
                page.groups.forEachIndexed { index, group ->
                    if (index > 0) Divider(Modifier.padding(start = 68.dp, end = 16.dp))
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open ${group.name}") { onOpenGroup(group.id) }.heightIn(min = 64.dp).padding(horizontal = 16.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        val c = Leftover.colors
                        IconBadge(group.kind.icon(), c.track, c.ink, 40.dp)
                        Text(group.name, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(LeftoverIcons.Chevron, null, tint = c.muted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        history.groupBy { UiFormat.month(it.whenMillis.toLocalDate(), snapshot.today) }.forEach { (month, entries) ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(month)
                Card {
                    entries.forEachIndexed { index, entry ->
                        if (index > 0) Divider(Modifier.padding(start = 68.dp, end = 16.dp))
                        HistoryRow(
                            entry, "${UiFormat.pastDay(entry.whenMillis.toLocalDate(), snapshot.today)} · ${entry.caption}", hidden, opened == entry.key,
                            onOpen = { opened = if (opened == entry.key) null else entry.key },
                            onEdit = { onEditExpense(entry.id) },
                            onDelete = { opened = null; if (entry.isBill) onDeleteExpense(entry.id) else onDeleteSettlement(entry.id) },
                        )
                    }
                }
            }
        }
    }
    EditFriendSheet(editing, person, onSave = { onUpdatePerson(it); editing = false }, onDismiss = { editing = false })
}

/** A round button with its name under it, as wide as its share of the row. */
@Composable
private fun RoundAction(label: String, icon: ImageVector, main: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Leftover.colors
    Column(
        modifier.clip(Radius.md).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(56.dp).clip(Radius.pill).background(if (main) c.lime else c.surface).border(1.dp, if (main) c.lime else c.border, Radius.pill),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (main) c.onLime else c.ink, modifier = Modifier.size(22.dp)) }
        Text(label, style = Type.captionBold, color = c.ink, maxLines = 1)
    }
}

@Composable
private fun PaidRow(label: String, amount: Long, hidden: Boolean) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(label, style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
        Amount(amount, hidden, Type.bodyExtra, color = c.ink, showPaise = true)
    }
}

/** A bill or a payment. A tap shows Edit and Delete under it, and Delete asks once more. */
@Composable
private fun HistoryRow(entry: HistoryEntry, caption: String, hidden: Boolean, open: Boolean, onOpen: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val c = Leftover.colors
    var sure by remember(open) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) "Close" else "Edit or delete", onClick = onOpen).heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            EntryTile(if (entry.isBill) entry.title else null, entry.iconKey, entry.colorKey)
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(caption, style = Type.small, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                Amount(abs(entry.effect), hidden, Type.bodyExtra, color = if (!entry.isBill) c.ink else if (entry.effect > 0) c.positive else c.emberText, showPaise = true)
                if (entry.isBill) Text(if (entry.effect > 0) "their share" else "your share", style = Type.small, color = c.muted)
            }
        }
        AnimatedVisibility(open, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sure) Text(if (entry.isBill) "Delete this bill for everyone in it?" else "Delete this payment?", style = Type.caption, color = c.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val part = Modifier.weight(1f)
                    if (sure) {
                        LButton("Keep", { sure = false }, part, ButtonKind.Outline, height = 44.dp)
                        LButton("Yes, delete", onDelete, part, height = 44.dp)
                    } else {
                        if (entry.isBill) LButton("Edit", onEdit, part, ButtonKind.Outline, height = 44.dp)
                        LButton("Delete", { sure = true }, part, ButtonKind.Outline, height = 44.dp)
                    }
                }
            }
        }
    }
}

/** Their name and UPI id. Nothing changes until Save. */
@Composable
private fun EditFriendSheet(open: Boolean, person: PersonEntity, onSave: (PersonEntity) -> Unit, onDismiss: () -> Unit) = SheetWhile(open, onDismiss, "Edit friend") {
    var name by rememberSaveable(open) { mutableStateOf(person.name) }
    var upi by rememberSaveable(open) { mutableStateOf(person.upiId.orEmpty()) }
    val upiError = if (upi.isNotBlank() && !UpiLink.isValidId(upi.trim())) "That doesn't look like a UPI id, for example name@bank" else null
    Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SheetTitle("Edit friend", onDismiss)
        LabeledField("Name", name, "Rohan", { name = it.take(30) }, KeyboardType.Text, capitalize = true)
        LabeledField("UPI id (optional)", upi, "rohan@okhdfc", { upi = it.trim().take(60) }, KeyboardType.Email, error = upiError)
        Text("Only you see this. With a UPI id, Settle up can make a QR with the amount filled in.", style = Type.small, color = Leftover.colors.muted)
        LButton("Save", { onSave(person.copy(name = name.trim(), upiId = upi.trim().ifBlank { null })) }, enabled = name.isNotBlank() && upiError == null)
    }
}
