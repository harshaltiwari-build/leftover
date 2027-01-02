package app.leftover.ui.plan

import app.leftover.domain.Scene
import app.leftover.ui.components.SceneHint
import app.leftover.ui.components.Travels
import app.leftover.ui.components.travels
import app.leftover.ui.components.travelsAsTitle
import app.leftover.ui.components.PinnedNumber
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import app.leftover.ui.components.RollingAmount
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.GroupKind
import app.leftover.data.db.TagEntity
import app.leftover.domain.TagTotals
import app.leftover.domain.rupees
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.ProgressBar
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.home.TransactionRow
import app.leftover.ui.theme.CategoryPalette
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

private val tagColors = listOf("lavender", "sky", "mint", "peach", "rose", "butter")

/**
 * Trips, weddings and projects: spending that cuts across categories, with a total and an optional budget for each. Ones shared
 * with friends are groups in People; they're listed here too, so every trip is in one place.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsScreen(snapshot: Snapshot, onBack: () -> Unit, onOpen: (Long) -> Unit, onAdd: (String, String, Long?) -> Unit, onOpenGroup: (Long) -> Unit = {}, onAddGroup: () -> Unit = {}) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    var name by rememberSaveable { mutableStateOf("") }
    var budget by rememberSaveable { mutableStateOf("") }
    var color by rememberSaveable { mutableStateOf("lavender") }
    val taken = snapshot.tags.any { it.name.equals(name.trim(), true) }

    app.leftover.ui.components.InkPage(
        onBack = onBack,
        pinned = { c -> Text("Trips", style = Type.title, color = c.ink, modifier = Modifier.travels(Travels.LABEL)) }, bottom = 40.dp, spacing = 16.dp,
        head = { c ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                BackButton(onBack)
                Text("Trips", style = Type.h2, color = c.ink, modifier = Modifier.weight(1f).semantics { heading() }.travelsAsTitle())
                app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.ALL_TRIPS)
            }
            Text("A trip, a wedding, a house move: put it on any spend and see what it really cost, across every category.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 12.dp))
        },
    ) {
            val shared = snapshot.shared.groups.filter { it.kind == GroupKind.TRIP || it.kind == GroupKind.EVENT }
            if (snapshot.tags.isEmpty() && shared.isEmpty()) {
                Card(padding = PaddingValues(20.dp)) { app.leftover.ui.components.SceneHint(Scene.TRIPS, "No trips yet. Add one below, or while you add an expense.") }
            }
            snapshot.tags.forEach { tag ->
                val spent = TagTotals.spent(tag.id, snapshot.transactions, snapshot.txTags)
                val over = tag.budget != null && spent > tag.budget
                Card(modifier = Modifier.clickable(role = Role.Button) { onOpen(tag.id) }, padding = PaddingValues(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(8.dp, 40.dp).clip(Radius.pill).background(CategoryPalette.of(tag.color)))
                        Column(Modifier.weight(1f)) {
                            Text(tag.name, style = Type.bodyStrong, color = c.ink, maxLines = 1)
                            Text("${UiFormat.count(TagTotals.transactionsOf(tag.id, snapshot.transactions, snapshot.txTags).size, "entry", "entries")}", style = Type.small, color = c.muted)
                        }
                        Amount(spent, hidden, Type.bodyExtra, color = if (over) c.emberText else c.ink)
                    }
                    if (tag.budget != null && tag.budget > 0) {
                        Spacer(Modifier.height(10.dp))
                        ProgressBar(spent.toFloat() / tag.budget, color = if (over) c.ember else c.limeDeep, track = if (over) c.emberBg else c.track)
                    }
                }
            }
            if (shared.isNotEmpty()) SectionLabel("With friends")
            shared.forEach { group ->
                val total = snapshot.shared.expensesOf(group.id).sumOf { it.total }
                val limit = group.budget?.takeIf { it > 0 }
                val over = limit != null && total > limit
                Card(modifier = Modifier.clickable(role = Role.Button) { onOpenGroup(group.id) }, padding = PaddingValues(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        app.leftover.ui.components.FeatureIcon(app.leftover.ui.theme.LeftoverIcons.People, c.muted, 22.dp)
                        Column(Modifier.weight(1f)) {
                            Text(group.name, style = Type.bodyStrong, color = c.ink, maxLines = 1)
                            Text(UiFormat.count(snapshot.shared.members.count { it.groupId == group.id } + 1, "person", "people") + " · the whole group's spending", style = Type.small, color = c.muted)
                        }
                        Amount(total, hidden, Type.bodyExtra, color = if (over) c.emberText else c.ink)
                    }
                    if (limit != null) {
                        Spacer(Modifier.height(10.dp))
                        ProgressBar(total.toFloat() / limit, color = if (over) c.ember else c.limeDeep, track = if (over) c.emberBg else c.track)
                    }
                }
            }
            SectionLabel("New trip")
            Card(padding = PaddingValues(16.dp)) {
                LabeledField("Name", name, "Goa trip", { name = it.filter { ch -> ch.isLetterOrDigit() || ch == ' ' }.take(20) }, KeyboardType.Text, capitalize = true, error = if (taken) "You already have one with that name" else null)
                Spacer(Modifier.height(12.dp))
                LabeledField("Budget (optional)", budget, "0", { budget = it.filter(Char::isDigit).take(8) }, KeyboardType.Number, prefix = "₹")
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tagColors.forEach { key ->
                        Column(
                            Modifier.size(44.dp).clip(Radius.pill).background(CategoryPalette.of(key))
                                .let { if (color == key) it.then(Modifier.padding(0.dp)) else it }
                                .clickable(role = Role.RadioButton) { color = key },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) { if (color == key) Text("✓", style = Type.bodyExtra, color = c.onLime) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                LButton("Add trip", enabled = name.isNotBlank() && !taken, height = 48.dp, onClick = {
                    onAdd(name.trim(), color, budget.toLongOrNull()?.takeIf { it > 0 }?.let(::rupees))
                    name = ""; budget = ""
                })
            }
            LButton("Going with friends? Make a group", onAddGroup, kind = ButtonKind.Outline, icon = app.leftover.ui.theme.LeftoverIcons.People, height = 48.dp)
    }
}

@Composable
fun TagDetailScreen(snapshot: Snapshot, id: Long, onBack: () -> Unit, onUpdate: (TagEntity) -> Unit, onDelete: (Long) -> Unit, onOpenTransaction: (Long) -> Unit) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val tag = snapshot.tags.firstOrNull { it.id == id }
    var budget by rememberSaveable(id) { mutableStateOf(tag?.budget?.let { (it / 100).toString() }.orEmpty()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (tag == null) {
        Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().padding(20.dp)) {
            BackButton(onBack)
        SceneHint(Scene.GONE, "This trip was deleted.")
        }
        return
    }
    val spent = TagTotals.spent(tag.id, snapshot.transactions, snapshot.txTags)
    val entries = TagTotals.transactionsOf(tag.id, snapshot.transactions, snapshot.txTags)
    val limit = tag.budget
    val over = limit != null && spent > limit
    val newBudget = budget.toLongOrNull()?.takeIf { it > 0 }?.let(::rupees)

    app.leftover.ui.components.InkPage(
        onBack = onBack,
        pinned = { PinnedNumber(tag.name, spent, hidden) }, bottom = 40.dp, spacing = 20.dp,
        head = { c ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            BackButton(onBack)
            Text(tag.name, style = Type.h2, color = c.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() }.travelsAsTitle())
            app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.TRIP)
            app.leftover.ui.components.RenameButton(tag.name, max = 20, others = (snapshot.tags - tag).map { it.name }) { onUpdate(tag.copy(name = it)) }
        }
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Spent so far", style = Type.caption, color = c.onHeroMuted)
            RollingAmount(spent, hidden, Type.display48, color = c.heroNumber)
            if (limit != null && limit > 0) {
                ProgressBar(spent.toFloat() / limit, color = if (over) c.ember else c.heroNumber, track = c.onHeroMuted.copy(alpha = 0.35f))
                Row {
                    Amount(kotlin.math.abs(limit - spent), hidden, Type.captionBold, color = c.onHero)
                    Text(if (over) " over the budget" else " left of the budget", style = Type.caption, color = c.onHeroMuted)
                }
            }
            Text("Your share only, after refunds. Your friends' parts of split bills aren't counted.", style = Type.small, color = c.onHeroMuted)}
        },
    ) {
            
            Card(padding = PaddingValues(16.dp)) {
                LabeledField("Budget (optional)", budget, "0", { budget = it.filter(Char::isDigit).take(8) }, KeyboardType.Number, prefix = "₹")
                if (newBudget != tag.budget) {
                    Spacer(Modifier.height(12.dp))
                    LButton("Save budget", { onUpdate(tag.copy(budget = newBudget)) }, height = 48.dp)
                }
            }
            SectionLabel("Entries")
            if (entries.isEmpty()) Card { SceneHint(Scene.TRIPS, "Nothing on ${tag.name} yet. Pick it when you save a spend.") }
            else Card {
                entries.forEachIndexed { index, tx ->
                    if (index > 0) Divider()
                    TransactionRow(tx, snapshot.ledger, hidden) { onOpenTransaction(tx.id) }
                }
            }
            if (confirmDelete) {
                Card(padding = PaddingValues(16.dp)) {
                    Text("Delete this trip?", style = Type.bodyExtra, color = c.ink)
                    Text("The entries stay. They just lose this name.", style = Type.caption, color = c.muted)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LButton("Keep it", { confirmDelete = false }, modifier = Modifier.weight(1f), height = 48.dp)
                        LButton("Delete", { onDelete(tag.id); onBack() }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
                    }
                }
            } else {
                Text(
                    "Delete this trip", style = Type.bodyStrong, color = c.emberText,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { confirmDelete = true }.padding(vertical = 12.dp),
                )
            }
        }
}
