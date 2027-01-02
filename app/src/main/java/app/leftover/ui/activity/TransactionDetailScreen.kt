package app.leftover.ui.activity

import app.leftover.ui.theme.rise
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Icon
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.SizeTransform
import androidx.compose.ui.text.style.TextOverflow
import app.leftover.ui.theme.Motion
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import app.leftover.ui.components.EntryTile
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import app.leftover.data.ReceiptStore
import app.leftover.data.Snapshot
import app.leftover.data.db.TxFeeling
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.EntryChangeEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.Money
import app.leftover.ui.UiFormat
import app.leftover.ui.UiFormat.label
import app.leftover.ui.components.Amount
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.HoldButton
import app.leftover.ui.components.LButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

private val editableTypes = listOf(TxType.EXPENSE, TxType.TRANSFER, TxType.REFUND, TxType.REPAYMENT)

private fun explain(type: TxType) = when (type) {
    TxType.EXPENSE -> "Counts toward spending and your category budgets."
    TxType.TRANSFER -> "Money moved between your own accounts. Not spending."
    TxType.REFUND -> "Reduces spending in the original category."
    TxType.REPAYMENT -> "A friend paying you back. Not counted as income."
    TxType.SETTLE_OUT -> "You paying a friend back. Not counted as spending."
    TxType.INCOME -> "Money you earned. Counts as income, not spending."
    TxType.GOAL_SAVE -> "Money moved into a goal. It no longer counts toward Left to spend."
    TxType.GOAL_WITHDRAW -> "Money taken back out of a goal."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailScreen(
    snapshot: Snapshot, id: Long, onBack: () -> Unit, onUpdate: (TransactionEntity) -> Unit, onDelete: (Long) -> Unit, onSetTags: (Long, Set<Long>) -> Unit,
    onAttachReceipt: (TransactionEntity, String?) -> Unit, onOpenOther: (Long) -> Unit = {},
    onDivide: (Long, List<app.leftover.domain.CategoryPart>) -> Unit = { _, _ -> }, onJoin: (Long) -> Unit = {},
    onAgain: (TransactionEntity) -> Unit = {}, changes: List<EntryChangeEntity> = emptyList(), onEdit: (Long) -> Unit = {}, onEditSplit: (Long) -> Unit = {},
) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val live = snapshot.transactions.firstOrNull { it.id == id }
    // Once deleted here it still has to slide away, so the last version is kept for that moment.
    val last = remember(id) { arrayOfNulls<TransactionEntity>(1) }
    var deleted by remember(id) { mutableStateOf(false) }
    if (live != null) last[0] = live
    val tx = live ?: last[0].takeIf { deleted }
    var confirmDelete by remember { mutableStateOf(false) }
    var editing by rememberSaveable(id) { mutableStateOf(false) }
    var history by rememberSaveable(id) { mutableStateOf(false) }
    var pickingDate by rememberSaveable(id) { mutableStateOf(false) }
    var pickingTime by rememberSaveable(id) { mutableStateOf(false) }
    val hidden = snapshot.settings.hideBalances

    if (tx == null) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("This transaction was deleted.", style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
            BackButton(onBack, "Close", close = true)
        }
        return
    }

    val account = snapshot.ledger.account(tx.accountId)
    val toAccount = snapshot.ledger.account(tx.toAccountId)
    val categories = snapshot.categories.filter { !it.hidden && it.kind == if (tx.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE }
    var note by remember(tx.id) { mutableStateOf(tx.note) }
    val splitExpense = snapshot.shared.expenses.firstOrNull { it.transactionId == tx.id }
    val settlement = snapshot.shared.settlements.firstOrNull { it.transactionId == tx.id }
    val linkedPerson = settlement?.let { snapshot.shared.person(it.personId)?.name }

    // One amount in one place: these open on the add page to be corrected. The rest have parts that must stay in step.
    val plain = (tx.type == TxType.EXPENSE || tx.type == TxType.INCOME || tx.type == TxType.TRANSFER) && splitExpense == null && settlement == null && tx.partOf == null && tx.splitOthers == 0L
    val happened = java.time.Instant.ofEpochMilli(tx.occurredAt).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
    fun move(day: java.time.LocalDate, time: java.time.LocalTime) { val at = app.leftover.domain.EntryTime.moved(tx.occurredAt, day, time, java.time.LocalDateTime.now()); if (at != tx.occurredAt) onUpdate(tx.copy(occurredAt = at)) }
    app.leftover.ui.components.DateSheet(pickingDate, happened.toLocalDate(), snapshot.today, onPick = { move(it, happened.toLocalTime()); pickingDate = false }, onDismiss = { pickingDate = false })
    app.leftover.ui.components.TimeSheet(pickingTime, happened.toLocalDate(), happened.toLocalTime(), onPick = { move(happened.toLocalDate(), it); pickingTime = false }, onDismiss = { pickingTime = false })
    val delete = { if (!deleted) { deleted = true; onDelete(tx.id); onBack() } }

    AnimatedContent(
        history, label = "history",
        transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(90)) using SizeTransform { _, _ -> tween(Motion.ENTER_MS, easing = Motion.settle) } },
    ) { past ->
    if (past) HistoryPage(tx, changes, hidden, onBack = { history = false }, onClose = onBack)
    else Column(Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    EntryTile(UiFormat.title(tx, ledger), UiFormat.iconKey(tx, ledger), UiFormat.colorKey(tx, ledger), size = 56.dp, note = tx.note)
                    Text(UiFormat.title(tx, ledger), style = Type.h1, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    BackButton(onBack, "Close", close = true)
                }
                snapshot.categories.firstOrNull { it.id == tx.categoryId }?.name?.takeIf { it != UiFormat.title(tx, ledger) }?.let { Text(it, style = Type.body, color = c.muted) }
                Amount(UiFormat.signed(tx), hidden, Type.display48, color = c.ink, signed = tx.type != TxType.TRANSFER)
                if (tx.source == app.leftover.data.db.TxSource.SCAN) {
                    Text("From a screenshot", style = Type.smallBold, color = c.lavenderInk, modifier = Modifier.clip(Radius.pill).background(c.lavender).padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }

            Column(Modifier.fillMaxWidth()) {
                DetailRow(
                    when (tx.type) { TxType.INCOME, TxType.REFUND, TxType.REPAYMENT -> "Received in"; TxType.EXPENSE, TxType.SETTLE_OUT -> "Paid from"; else -> "Account" },
                    if (toAccount != null) "${account?.name} → ${toAccount.name}" else account?.name ?: "—",
                )
                Divider()
                // A split bill's day is changed with the bill, so both stay in step. A friend's payment keeps the moment it was made.
                val move: ((Boolean) -> Unit)? = when { splitExpense != null -> { _ -> onEditSplit(splitExpense.id) }; settlement != null -> null; else -> { time -> if (time) pickingTime = true else pickingDate = true } }
                DetailRow("Date", UiFormat.dayHeader(UiFormat.date(tx), snapshot.today).substringAfter(" · "), onClick = move?.let { { it(false) } })
                Divider()
                DetailRow("Time", if (app.leftover.domain.EntryTime.known(tx)) UiFormat.clock(tx.occurredAt) else "Not known", onClick = move?.let { { it(true) } })
                if (!editing) {
                    if (tx.note.isNotBlank()) { Divider(); DetailRow("Note", tx.note) }
                    val named = snapshot.tags.filter { it.id in app.leftover.domain.TagTotals.tagsOf(tx.id, snapshot.txTags) }
                    if (named.isNotEmpty()) { Divider(); DetailRow("Trip", named.joinToString(", ") { it.name }) }
                }
                Divider()
                val changed = changes.firstOrNull()
                DetailRow("History", if (changed == null) "Added ${UiFormat.dayMonth(day(tx.createdAt))}" else "Changed ${UiFormat.dayMonth(day(changed.at))}", onClick = { history = true })
                if (plain) {
                    Divider()
                    val turn = animateFloatAsState(if (editing) 180f else 0f, tween(Motion.ENTER_MS, easing = Motion.settle), label = "more")
                    DetailRow("More", if (tx.type == TxType.TRANSFER) "Type" else if (tx.type == TxType.INCOME) "Trip, receipt" else "Trip, receipt, divide", onClick = { editing = !editing }, down = { turn.value })
                }
            }

            AnimatedVisibility(
                editing, enter = fadeIn(tween(Motion.ENTER_MS)) + expandVertically(tween(Motion.ENTER_MS, easing = Motion.settle)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(Motion.ENTER_MS, easing = Motion.settle)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (tx.type in editableTypes && splitExpense == null && settlement == null && tx.partOf == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Segmented(editableTypes.map { it.label() }, tx.type.label(), { picked -> editableTypes.firstOrNull { it.label() == picked }?.let { onUpdate(tx.copy(type = it)) } })
                            Text(explain(tx.type), style = Type.caption, color = c.muted)
                        }
                    } else {
                        Text(explain(tx.type), style = Type.caption, color = c.muted)
                    }

                    if ((tx.type == TxType.EXPENSE || tx.type == TxType.REFUND || tx.type == TxType.INCOME) && splitExpense == null && !plain) {
                        Card(padding = PaddingValues(16.dp)) {
                            Text("Category", style = Type.bodyExtra, color = c.ink)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                categories.forEach { cat -> Chip(cat.name, tx.categoryId == cat.id, { onUpdate(tx.copy(categoryId = cat.id)) }, icon = app.leftover.ui.theme.LeftoverIcons.forKey(cat.icon)) }
                            }
                        }
                    }

                    if (!plain || tx.type == TxType.EXPENSE) Card(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
                        if (!plain) Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Note", style = Type.caption, color = c.muted, modifier = Modifier.width(90.dp))
                            Box(Modifier.weight(1f)) {
                                if (note.isEmpty()) Text("Add a note", style = Type.bodyStrong, color = c.subtle)
                                BasicTextField(
                                    note, { note = it }, textStyle = Type.bodyStrong.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (tx.type == TxType.EXPENSE) {
                            if (!plain) Divider()
                            ToggleRow("Leave out of budgets", null, tx.excludeFromBudgets, { onUpdate(tx.copy(excludeFromBudgets = it)) })
                        }
                    }

                    if (note != tx.note) LButton("Save note", { onUpdate(tx.copy(note = note.trim())) }, height = 48.dp)

                    if (tx.type == TxType.EXPENSE || tx.type == TxType.INCOME || tx.type == TxType.REFUND) {
                        val mine = app.leftover.domain.TagTotals.tagsOf(tx.id, snapshot.txTags)
                        Card(padding = PaddingValues(16.dp)) {
                            Text("Trip", style = Type.bodyExtra, color = c.ink)
                            Spacer(Modifier.height(10.dp))
                            if (snapshot.tags.isEmpty()) Text("No trips yet. Make one from Trips in Money, or when you add a spend.", style = Type.caption, color = c.muted)
                            else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                snapshot.tags.forEach { tag -> Chip(tag.name, tag.id in mine, { onSetTags(tx.id, if (tag.id in mine) mine - tag.id else mine + tag.id) }, role = androidx.compose.ui.semantics.Role.Checkbox) }
                            }
                        }
                    }

                    if (tx.receiptFile == null && (tx.type == TxType.EXPENSE || tx.type == TxType.REFUND || tx.type == TxType.INCOME)) {
                        ReceiptCard(tx, onAttach = { name -> onAttachReceipt(tx, name) })
                    }

                    if (tx.type == TxType.EXPENSE) {
                        Card(padding = PaddingValues(16.dp)) {
                            Text("Was it worth it?", style = Type.bodyExtra, color = c.ink)
                            Text("Only you see this. Reports add up what you mark.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 2.dp))
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TxFeeling.entries.forEach { f -> Chip(f.label, tx.feeling == f, { onUpdate(tx.copy(feeling = if (tx.feeling == f) null else f)) }, role = Role.RadioButton) }
                            }
                        }
                    }

                    if (tx.partOf == null && app.leftover.domain.CategoryParts.canDivide(tx, linkedToFriends = splitExpense != null || settlement != null)) {
                        DivideCard(tx, categories, hidden, onDivide = { parts -> onDivide(tx.id, parts) })
                    }
                }
            }

            if (tx.partOf != null) {
                val family = app.leftover.domain.CategoryParts.family(tx, snapshot.transactions)
                if (family.size > 1) PartsCard(tx, family, snapshot.categories, hidden, onOpen = onOpenOther, onJoin = { onJoin(tx.id) })
            }

            if (tx.receiptFile != null) ReceiptCard(tx, onAttach = { name -> onAttachReceipt(tx, name) })

            val read = remember(tx) { app.leftover.domain.MerchantStats.readFields(tx) }
            if (read.isNotEmpty()) {
                Card(padding = PaddingValues(16.dp)) {
                    Text("Read from your screenshot", style = Type.bodyExtra, color = c.ink)
                    Text("${UiFormat.count(read.size, "detail")} found. Read on this phone, never uploaded.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
                    read.forEachIndexed { i, (label, value) ->
                        if (i > 0) Divider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, style = Type.caption, color = c.muted)
                            Text(if (hidden && label == "Amount") Money.HIDDEN else value, style = Type.captionBold, color = c.ink, maxLines = 1)
                        }
                    }
                }
            }

            if (tx.type == TxType.EXPENSE) {
                val stats = remember(tx, ledger) { app.leftover.domain.MerchantStats.of(tx, ledger) }
                if (stats != null) {
                    Card(padding = PaddingValues(16.dp)) {
                        Text("You and ${stats.name}", style = Type.bodyExtra, color = c.ink)
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth()) {
                            StatCell(stats.count.toString(), "times this year", Modifier.weight(1f))
                            StatCell(Money.display(stats.total, hidden), "in total", Modifier.weight(1f))
                            StatCell(Money.display(stats.usual, hidden), "usual amount", Modifier.weight(1f))
                        }
                    }
                }
                val similar = remember(tx, ledger) { app.leftover.domain.MerchantStats.similar(tx, ledger) }
                if (similar.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Similar spends", style = Type.bodyExtra, color = c.ink)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            similar.forEach { other ->
                                Card(padding = PaddingValues(12.dp), modifier = Modifier.weight(1f).clickable(role = Role.Button) { onOpenOther(other.id) }) {
                                    Text(UiFormat.title(other, ledger), style = Type.captionBold, color = c.ink, maxLines = 1)
                                    Text(UiFormat.shortDay(UiFormat.date(other), snapshot.today), style = Type.small, color = c.muted, maxLines = 1)
                                    Spacer(Modifier.height(8.dp))
                                    Amount(other.amount, hidden, Type.bodyExtra, color = c.ink)
                                }
                            }
                            repeat(3 - similar.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            if (settlement != null) {
                Card(color = c.lavender, bordered = false, padding = PaddingValues(14.dp)) {
                    Text("Recorded from People", style = Type.bodyExtra, color = c.lavenderInk)
                    Text(
                        "This settles up with ${linkedPerson ?: "a friend"}. To change it, delete it here and record the payment again from their page.",
                        style = Type.caption, color = c.lavenderMuted,
                    )
                }
            }
            if (splitExpense != null) {
                Text("Type and category are locked because this bill is split. Delete it to start again.", style = Type.caption, color = c.muted)
            }
            if (tx.splitOthers > 0) {
                Card(color = c.lavender, bordered = false, padding = PaddingValues(14.dp)) {
                    Text("Shared expense", style = Type.bodyExtra, color = c.lavenderInk)
                    Text(
                        "Your share is ${Money.display(tx.amount - tx.splitOthers, hidden)}. ${Money.display(tx.splitOthers, hidden)} is coming back from friends and isn't counted in budgets.",
                        style = Type.caption, color = c.lavenderMuted,
                    )
                }
            }

        }
        // Always in reach, whatever part of the entry you've scrolled to.
        Column(Modifier.fillMaxWidth().background(c.ground).navigationBarsPadding()) {
            Divider()
            AnimatedContent(confirmDelete, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(90)) }, label = "delete") { asking ->
                if (asking) Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text("Delete this transaction?", style = Type.bodyExtra, color = c.ink)
                    Text(if (splitExpense != null || settlement != null) "The split or payment it belongs to is removed too, so balances stay in step. This can't be undone." else "Balances and budgets will update. This can't be undone.", style = Type.caption, color = c.muted)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LButton("Keep", { confirmDelete = false }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 52.dp)
                        LButton("Delete", { delete() }, modifier = Modifier.weight(1f), height = 52.dp)
                    }
                } else Column(Modifier.padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // The same spend or income once more, dated now. Split bills and divided entries have more to them than a copy.
                        if (plain && tx.type != TxType.TRANSFER) Row(
                            Modifier.weight(1f).height(52.dp).clip(Radius.pill).background(c.ink.copy(alpha = 0.07f)).clickable(role = Role.Button) { onAgain(tx) },
                            horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(app.leftover.ui.theme.LeftoverIcons.Repeat, null, tint = c.ink, modifier = Modifier.size(18.dp))
                            Text("Again", style = Type.bodyStrong, color = c.ink)
                        }
                        LButton(if (editing && !plain) "Done" else "Edit", {
                            if (plain) onEdit(tx.id)
                            else {
                                // Done keeps a note that was typed but not saved yet.
                                if (editing && note != tx.note) onUpdate(tx.copy(note = note.trim()))
                                editing = !editing
                            }
                        }, modifier = Modifier.weight(1f), height = 52.dp)
                    }
                    HoldButton("Hold to delete", onHeld = delete, onAsk = { confirmDelete = true })
                    if (splitExpense != null || settlement != null) Text("The split or payment it belongs to goes too.", style = Type.small, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
    }
}

private fun day(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

/** Everything that has happened to an entry, newest first, down to how it got here. */
@Composable
private fun HistoryPage(tx: TransactionEntity, changes: List<EntryChangeEntity>, hidden: Boolean, onBack: () -> Unit, onClose: () -> Unit) {
    val c = Leftover.colors
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BackButton(onBack)
            Text("Entry history", style = Type.h2, color = c.ink, modifier = Modifier.weight(1f))
            BackButton(onClose, "Close", close = true)
        }
        Spacer(Modifier.height(18.dp))
        val steps = changes.groupBy { it.at }.entries.sortedByDescending { it.key }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            steps.forEachIndexed { i, (at, parts) ->
                Step(moment(at), i, last = false) {
                    parts.forEach { p ->
                        val secret = hidden && p.what == app.leftover.domain.EntryHistory.AMOUNT
                        Text(p.what, style = Type.small, color = c.muted)
                        Text(if (secret) "Changed" else "${p.was} → ${p.now}", style = Type.bodyStrong, color = c.ink)
                    }
                }
            }
            Step(moment(tx.createdAt), steps.size, last = true) {
                Text("Added ${app.leftover.domain.EntryHistory.origin(tx.source)}", style = Type.bodyStrong, color = c.ink)
                if (steps.isEmpty()) Text("Nothing has changed since.", style = Type.caption, color = c.muted)
            }
        }
    }
}

private fun moment(at: Long) = "${UiFormat.dayMonthYear(day(at))}, ${UiFormat.clock(at)}"

/** One dot on the line, with what happened then beside it. Each comes up just after the one above. */
@Composable
private fun Step(at: String, index: Int, last: Boolean, what: @Composable () -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).rise(index), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.width(14.dp).fillMaxHeight().drawBehind {
            val x = size.width / 2; val y = 9.dp.toPx()
            if (!last) drawLine(c.border, androidx.compose.ui.geometry.Offset(x, y + 9.dp.toPx()), androidx.compose.ui.geometry.Offset(x, size.height + 1.dp.toPx()), 2.dp.toPx())
            drawCircle(if (index == 0) c.limeDeep else c.border, 5.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y))
        })
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(at, style = Type.caption, color = c.muted)
            what()
        }
    }
}

/** Attach a photo of the receipt from the camera or the gallery. The photo stays in the app's private folder. */
@Composable
private fun ReceiptCard(tx: TransactionEntity, onAttach: (String?) -> Unit) {
    val c = Leftover.colors
    val context = LocalContext.current
    var preview by remember(tx.receiptFile) { mutableStateOf<ImageBitmap?>(null) }
    var full by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingCamera by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tx.receiptFile) {
        preview = tx.receiptFile?.let { name -> withContext(Dispatchers.IO) { ReceiptStore.thumbnail(context, name)?.asImageBitmap() } }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val name = pendingCamera
        pendingCamera = null
        if (name != null) scope.launch {
            val saved = ok && withContext(Dispatchers.IO) { ReceiptStore.finishCamera(context, name) }
            if (saved) { error = null; onAttach(name) } else ReceiptStore.file(context, name).delete()
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { ReceiptStore.importFrom(context, uri) }
            if (name != null) { error = null; onAttach(name) } else error = "Couldn't read that image. Try another one."
        }
    }
    Card(padding = PaddingValues(16.dp)) {
        Text("Receipt", style = Type.bodyExtra, color = c.ink)
        Spacer(Modifier.height(10.dp))
        val image = preview
        if (tx.receiptFile != null && image != null) {
            Image(
                image, "Receipt photo. Double tap to view it full size.",
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(Radius.md).clickable(role = Role.Image) { full = true },
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LButton("Replace", { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 44.dp)
                LButton("Remove", { onAttach(null) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 44.dp)
            }
        } else {
            Text("Keep a photo of the bill for returns, warranties or splitting later. Only you can see it and isn't part of backups.", style = Type.caption, color = c.muted)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LButton("Take photo", {
                    val (name, uri) = ReceiptStore.cameraTarget(context)
                    pendingCamera = name
                    runCatching { camera.launch(uri) }.onFailure { pendingCamera = null; error = "No camera app found." }
                }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 44.dp)
                LButton("From gallery", { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 44.dp)
            }
        }
        error?.let { Text(it, style = Type.small, color = c.emberText, modifier = Modifier.padding(top = 8.dp)) }
    }
    if (full && tx.receiptFile != null) {
        var big by remember { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(tx.receiptFile) { big = withContext(Dispatchers.IO) { ReceiptStore.thumbnail(context, tx.receiptFile, side = 1600)?.asImageBitmap() } }
        Dialog(onDismissRequest = { full = false }) {
            Box(Modifier.fillMaxWidth().clip(Radius.lg).background(c.surface).clickable(role = Role.Button) { full = false }.padding(8.dp)) {
                big?.let { Image(it, "Receipt photo, full size. Tap to close.", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit) }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, onClick: (() -> Unit)? = null, down: (() -> Float)? = null) {
    val c = Leftover.colors
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(Radius.sm).clickable(role = Role.Button, onClick = onClick) else Modifier).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
        Row(Modifier.weight(2.2f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, style = Type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (onClick != null) Icon(
                if (down != null) app.leftover.ui.theme.LeftoverIcons.ChevronDown else app.leftover.ui.theme.LeftoverIcons.Chevron, null, tint = c.muted,
                modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = down?.invoke() ?: 0f },
            )
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = Type.title, color = c.ink, maxLines = 1)
        Text(label, style = Type.small, color = c.muted, textAlign = TextAlign.Center)
    }
}
