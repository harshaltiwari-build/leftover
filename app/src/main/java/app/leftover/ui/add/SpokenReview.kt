package app.leftover.ui.add

import app.leftover.data.db.canSpend
import app.leftover.ui.components.EntryTile
import app.leftover.ui.theme.rise
import androidx.compose.foundation.background
import app.leftover.domain.SpokenFix
import app.leftover.domain.CategoryGuess
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.domain.EntryKind
import app.leftover.domain.Money
import app.leftover.domain.Paise
import app.leftover.domain.ParsedEntry
import app.leftover.domain.rupees
import app.leftover.ui.Toast
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.sheet
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.remember
import app.leftover.ui.components.LButton
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** One entry heard in a sentence, as the person has it on screen now. [guessed] marks a category that's only a place to start. */
data class SpokenDraft(
    val income: Boolean, val digits: String, val categoryId: Long?, val title: String, val daysAgo: Int, val keep: Boolean = true,
    val accountId: Long? = null, val guessed: Boolean = false,
) : java.io.Serializable {
    val amount: Paise get() = rupees(digits.toLongOrNull() ?: 0L)
    val ready: Boolean get() = amount > 0 && categoryId != null

    companion object {
        /** Fills in a category from what it was, so an entry never arrives as a blank question. */
        fun of(entry: ParsedEntry, snapshot: Snapshot): SpokenDraft {
            val income = entry.kind == EntryKind.INCOME
            val title = entry.title.orEmpty()
            val guess = CategoryGuess.of(title, income, snapshot.categories, snapshot.transactions, entry.category)
            return SpokenDraft(income, digitsOf(entry.amount), guess?.category?.id, title, entry.daysAgo, accountId = entry.accountId, guessed = guess?.sure == false)
        }

        internal fun digitsOf(amount: Paise?) = amount?.let { (it / 100).toString() }.orEmpty()
    }
}

/** The entries after a spoken correction, and a line saying what changed. */
fun SpokenFix.applyTo(drafts: List<SpokenDraft>, snapshot: Snapshot): Pair<List<SpokenDraft>, String> {
    if (remove && entries.size < drafts.size) return drafts.filterIndexed { i, _ -> i !in entries } to "Took out ${entries.joinToString(", ") { drafts[it].name(snapshot, it) }}"
    val changed = drafts.mapIndexed { i, draft ->
        if (i !in entries) draft else {
            var to = draft.copy(
                digits = amount?.let { SpokenDraft.digitsOf(it) } ?: draft.digits, title = title ?: draft.title, daysAgo = daysAgo ?: draft.daysAgo,
                accountId = accountId ?: draft.accountId, keep = !remove,
            )
            val picked = category
            if (picked != null) to = to.copy(categoryId = picked.id, income = picked.kind == CategoryKind.INCOME, guessed = false)
            else if (title != null) CategoryGuess.of(title!!, draft.income, snapshot.categories, snapshot.transactions)?.takeIf { it.sure }?.let { to = to.copy(categoryId = it.category.id, guessed = false) }
            to
        }
    }
    val first = changed[entries.first()]
    val what = listOfNotNull(
        amount?.let(Money::format), title, category?.name?.takeIf { title == null }, accountId?.let { id -> snapshot.accounts.firstOrNull { it.id == id }?.name }, daysAgo?.let(::dayText),
    ).joinToString(", ")
    return changed to when {
        remove -> "Left out"
        entries.size > 1 -> "All of them: $what"
        drafts.size == 1 -> "Changed to $what"
        else -> "Entry ${entries.first() + 1} is now ${if (title == null) "${first.name(snapshot, entries.first())}, " else ""}$what"
    }
}

private fun SpokenDraft.name(snapshot: Snapshot, index: Int) = title.ifBlank { snapshot.categories.firstOrNull { it.id == categoryId }?.name ?: "Entry ${index + 1}" }

private fun dayText(daysAgo: Int) = when (daysAgo) { 0 -> "Today"; 1 -> "Yesterday"; else -> "$daysAgo days ago" }

/** The entries heard so far, under the live words, so you can see each one land with its logo while you're still talking. */
@Composable
fun HeardSoFar(entries: List<SpokenDraft>, snapshot: Snapshot) {
    val c = Leftover.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(if (entries.size == 1) "1 entry so far" else "${entries.size} entries so far")
        Card(padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
            entries.forEachIndexed { index, entry ->
                if (index > 0) Divider()
                val category = snapshot.categories.firstOrNull { it.id == entry.categoryId }
                Row(Modifier.rise().fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EntryTile(entry.title, category?.icon ?: "other", category?.color ?: "grey")
                    Column(Modifier.weight(1f)) {
                        Text(entry.name(snapshot, index), style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (category != null && !entry.guessed) Text(category.name, style = Type.small, color = c.muted, maxLines = 1)
                    }
                    Text(if (entry.amount > 0) Money.format(entry.amount) else "—", style = Type.bodyExtra, color = c.ink)
                }
            }
        }
    }
}

/**
 * Everything found in what you said, one short row each: its logo, the account, the category Leftover picked and the price. Tap a
 * row to change it, or tap the mic and say what's wrong, "entry one, ten rupees". Nothing is saved until you press Save.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpokenReview(
    snapshot: Snapshot, heard: String, drafts: List<SpokenDraft>, onChange: (List<SpokenDraft>) -> Unit, onSave: (List<TransactionEntity>, Toast) -> Unit, modifier: Modifier = Modifier,
    listening: Boolean = false, hearing: String = "", note: String? = null, onSpeak: () -> Unit = {}, onStop: () -> Unit = {}, onDiscard: () -> Unit = {}, above: @Composable () -> Unit = {},
) {
    val c = Leftover.colors
    val accounts = snapshot.accounts.filter { it.type.canSpend && !it.archived }
    val usual = accounts.firstOrNull()
    fun accountOf(draft: SpokenDraft) = accounts.firstOrNull { it.id == draft.accountId } ?: usual
    var open by rememberSaveable(drafts.size) { mutableStateOf<Int?>(null) }
    val kept = drafts.filter { it.keep }
    val spent = kept.filter { !it.income }.sumOf { it.amount }
    val income = kept.filter { it.income }.sumOf { it.amount }
    val toFix = kept.count { !it.ready }
    fun change(index: Int, to: SpokenDraft) = onChange(drafts.toMutableList().also { it[index] = to })

    Column(modifier) {
        // What you said, large on the ink, with the prices picked out.
        app.leftover.ui.theme.OnTop {
            val c = Leftover.colors
            Text(
                remember(heard, c) { pricesIn(heard, c.heroNumber) }, style = if (heard.length > 60) Type.h2 else Type.h1, color = c.ink, maxLines = 5, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.rise().fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 24.dp).semantics { contentDescription = "You said: $heard" },
            )
        }
        Column(Modifier.weight(1f).sheet().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            above()
            note?.let {
                Text(it, style = Type.captionBold, color = c.lavenderInk, modifier = Modifier.fillMaxWidth().clip(Radius.md).background(c.lavender).padding(horizontal = 14.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (drafts.size == 1) "Found 1 entry" else "Found ${drafts.size} entries", style = Type.h2, color = c.ink)
                    // One entry says its price in its own row.
                    if (drafts.size > 1 && spent + income > 0) Text(listOfNotNull("${Money.format(spent)} spent".takeIf { spent > 0 }, "${Money.format(income)} came in".takeIf { income > 0 }).joinToString(" · "), style = Type.caption, color = c.muted)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (toFix > 0) DashedRing(16.dp) else Icon(LeftoverIcons.Check, null, tint = c.positive, modifier = Modifier.size(16.dp))
                    Text(if (toFix == 0) "All set" else "$toFix to check", style = Type.caption, color = if (toFix == 0) c.positive else c.muted)
                }
            }
            Column {
                drafts.forEachIndexed { index, draft ->
                    if (index > 0) Divider()
                    val category = snapshot.categories.firstOrNull { it.id == draft.categoryId }
                    val name = draft.name(snapshot, index)
                    Row(Modifier.rise(index + 1).fillMaxWidth().heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (drafts.size > 1) KeepTick(draft.keep, "Keep $name") { change(index, draft.copy(keep = it)) }
                        Row(
                            Modifier.weight(1f).heightIn(min = 68.dp).clip(Radius.sm).clickable(role = Role.Button, onClickLabel = if (open == index) "Close" else "Change") { open = if (open == index) null else index }.alpha(if (draft.keep) 1f else 0.45f),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(Modifier.size(48.dp).then(if (draft.ready && !draft.guessed) Modifier else Modifier.dashed(c.muted, 15.dp)), contentAlignment = Alignment.Center) { EntryTile(draft.title, category?.icon ?: "other", category?.color ?: "grey") }
                            Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(name, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(listOfNotNull(dayText(draft.daysAgo), accountOf(draft)?.name).joinToString(" · "), style = Type.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                CategoryTag(category?.name, draft.guessed)
                            }
                            Text(if (draft.amount > 0) (if (draft.income) "+" else "") + Money.format(draft.amount) else "₹ ?", style = Type.bodyExtra, color = if (draft.amount <= 0) c.muted else if (draft.income) c.positive else c.ink)
                            if (draft.amount <= 0) DashedRing(20.dp) else Icon(LeftoverIcons.ChevronDown, null, tint = c.subtle, modifier = Modifier.size(16.dp))
                        }
                    }
                    // Says what's missing, with the two things to do about it.
                    if (open != index && draft.keep && draft.amount <= 0) Column(Modifier.fillMaxWidth().padding(start = 60.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(LeftoverIcons.Info, null, tint = c.emberText, modifier = Modifier.size(16.dp))
                            Text("No amount heard", style = Type.caption, color = c.emberText)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LButton("Discard", { if (drafts.size == 1) onDiscard() else onChange(drafts.filterIndexed { i, _ -> i != index }) }, Modifier.weight(1f), kind = app.leftover.ui.components.ButtonKind.Outline, height = 46.dp)
                            LButton("Add amount", { open = index }, Modifier.weight(1.4f), height = 46.dp)
                        }
                    }
                    if (open == index) Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (draft.amount <= 0) Text("No price heard. Type it, or tap the mic and say it.", style = Type.small, color = c.emberText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallField("₹", draft.digits, "Amount", "Amount for $name", Modifier.width(120.dp), number = true) { change(index, draft.copy(digits = it.filter(Char::isDigit).take(7))) }
                            SmallField("", draft.title, "What was it?", "Name", Modifier.weight(1f)) { change(index, draft.copy(title = it.take(30))) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            fun turn(income: Boolean) {
                                val guess = CategoryGuess.of(draft.title, income, snapshot.categories, snapshot.transactions)
                                change(index, draft.copy(income = income, categoryId = guess?.category?.id, guessed = guess?.sure == false))
                            }
                            Chip("Expense", !draft.income, { if (draft.income) turn(false) })
                            Chip("Income", draft.income, { if (!draft.income) turn(true) })
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            snapshot.categories.filter { !it.hidden && it.kind == if (draft.income) CategoryKind.INCOME else CategoryKind.EXPENSE }
                                .forEach { cat -> Chip(cat.name, cat.id == draft.categoryId, { change(index, draft.copy(categoryId = cat.id, guessed = false)) }) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (0..2).forEach { days -> Chip(dayText(days), draft.daysAgo == days, { change(index, draft.copy(daysAgo = days)) }) }
                        }
                        if (drafts.size > 1 && accounts.size > 1) {
                            Text(if (draft.income) "Received in" else "Paid with", style = Type.captionBold, color = c.muted)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                accounts.forEach { a -> Chip(a.name, a.id == accountOf(draft)?.id, { change(index, draft.copy(accountId = a.id)) }) }
                            }
                        }
                    }
                }
            }
            if (accounts.size > 1) {
                val used = drafts.mapNotNull { accountOf(it)?.id }.toSet()
                SectionLabel(if (drafts.size > 1) "Account for all" else if (drafts.first().income) "Received in" else "Paid with")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { a -> Chip(a.name, used.size == 1 && a.id in used, { onChange(drafts.map { it.copy(accountId = a.id) }) }) }
                }
            }
        }
        if (listening) {
            Row(
                Modifier.fillMaxWidth().clip(Radius.xl).background(c.chipSelected).padding(start = 20.dp, top = 10.dp, bottom = 10.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    hearing.ifBlank { if (drafts.size > 1) "Say “entry one, ten rupees”" else "Say “make it 150” or “cash”" }, style = Type.bodyStrong, color = c.onChipSelected.copy(alpha = if (hearing.isBlank()) 0.7f else 1f),
                    modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Box(Modifier.size(48.dp).clip(CircleShape).background(c.onChipSelected).clickable(role = Role.Button, onClick = onStop).semantics { contentDescription = "Stop listening" }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(16.dp).background(c.chipSelected, RoundedCornerShape(4.dp)))
                }
            }
            return@Column
        }
        Divider()
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(c.track).clickable(role = Role.Button, onClick = onSpeak).semantics { contentDescription = "Fix it by voice" }, contentAlignment = Alignment.Center,
            ) { Icon(LeftoverIcons.Mic, null, tint = c.ink, modifier = Modifier.size(22.dp)) }
            val only = drafts.singleOrNull()
            LButton(
                text = when {
                    kept.isNotEmpty() && kept.none { it.ready } && kept.all { it.amount <= 0 } -> "Nothing ready to save yet"
                    only != null && only.categoryId == null -> "Pick a category"
                    only != null -> if (only.income) "Save income ${Money.format(only.amount)}" else "Save ${Money.format(only.amount)}"
                    kept.isEmpty() -> "Nothing ticked"
                    toFix > 0 -> "$toFix to fix"
                    kept.size == 1 -> "Save 1 entry"
                    else -> "Save ${kept.size} entries"
                },
                enabled = kept.isNotEmpty() && toFix == 0 && usual != null, modifier = Modifier.weight(1f),
                onClick = {
                    val now = LocalTime.now()
                    val txs = kept.map { d ->
                        TransactionEntity(
                            type = if (d.income) TxType.INCOME else TxType.EXPENSE, amount = d.amount, accountId = accountOf(d)!!.id, categoryId = d.categoryId, merchant = d.title.trim(),
                            occurredAt = LocalDate.now().minusDays(d.daysAgo.toLong()).atTime(now).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), source = TxSource.VOICE,
                        )
                    }
                    val left = snapshot.ledger.leftToSpend.left - spent + income
                    val said = if (only != null) (if (only.income) "Saved income ${Money.format(only.amount)}" else "Saved ${Money.format(only.amount)} · ${snapshot.categories.firstOrNull { it.id == only.categoryId }?.name.orEmpty()}")
                        else if (kept.size == 1) "Saved 1 entry" else "Saved ${kept.size} entries"
                    onSave(txs, Toast(said, if (snapshot.ledger.needsBalance) "Add your balance to see what's left" else "${Money.format(left)} left to spend"))
                },
            )
        }
        }
    }
}

/** A ring of dashes: something here still needs you. */
@Composable
private fun DashedRing(size: androidx.compose.ui.unit.Dp) = Box(Modifier.size(size).dashed(Leftover.colors.muted, size / 2))

private fun Modifier.dashed(color: Color, corner: androidx.compose.ui.unit.Dp) = drawBehind {
    drawRoundRect(color, style = Stroke(1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))), cornerRadius = CornerRadius(corner.toPx()))
}

/** What was heard, with every number in [accent] and underlined. */
internal fun pricesIn(heard: String, accent: Color) = androidx.compose.ui.text.buildAnnotatedString {
    append(heard)
    Regex("₹?\\d+(,\\d+)*(\\.\\d+)?").findAll(heard).forEach { addStyle(androidx.compose.ui.text.SpanStyle(color = accent, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline), it.range.first, it.range.last + 1) }
}

/** The category Leftover picked. A question mark and a dashed edge mean it's a guess worth a look. */
@Composable
private fun CategoryTag(name: String?, guessed: Boolean) {
    val c = Leftover.colors
    val unsure = name == null || guessed
    Text(
        when { name == null -> "Pick a category"; guessed -> "$name?"; else -> name }, style = Type.smallBold, color = if (name == null) c.emberText else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 3.dp).then(
            if (!unsure) Modifier.clip(Radius.pill).background(c.surfaceAlt)
            else Modifier.drawBehind {
                drawRoundRect(c.muted, style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))), cornerRadius = CornerRadius(size.height / 2))
            },
        ).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
private fun KeepTick(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val c = Leftover.colors
    Box(
        Modifier.size(44.dp).toggleable(on, role = Role.Checkbox, onValueChange = onChange).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(26.dp).clip(Radius.xs).background(if (on) c.chipSelected else Color.Transparent).border(1.5.dp, if (on) Color.Transparent else c.muted, Radius.xs), contentAlignment = Alignment.Center) {
            if (on) Icon(LeftoverIcons.Check, null, tint = c.onChipSelected, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SmallField(prefix: String, value: String, hint: String, label: String, modifier: Modifier, number: Boolean = false, onChange: (String) -> Unit) {
    val c = Leftover.colors
    Row(modifier.heightIn(min = 48.dp).clip(Radius.sm).border(1.dp, c.border, Radius.sm).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (prefix.isNotEmpty()) Text(prefix, style = Type.bodyStrong, color = c.muted, modifier = Modifier.padding(end = 4.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, style = Type.body, color = c.subtle, maxLines = 1)
            BasicTextField(
                value, onChange, textStyle = Type.bodyStrong.copy(color = c.ink, textAlign = TextAlign.Start), cursorBrush = SolidColor(c.ink), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text), modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
        }
    }
}
