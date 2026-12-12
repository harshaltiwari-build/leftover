package app.leftover.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.domain.CategoryPart
import app.leftover.domain.CategoryParts
import app.leftover.domain.Money
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

private class PartDraft(amount: String, categoryId: Long?) {
    var amount by mutableStateOf(amount)
    var categoryId by mutableStateOf(categoryId)
}

/** Divides one payment across categories. Starts with two parts: the whole amount in the current category, and an empty one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DivideCard(tx: TransactionEntity, categories: List<CategoryEntity>, hidden: Boolean, onDivide: (List<CategoryPart>) -> Unit) {
    val c = Leftover.colors
    var open by remember(tx.id) { mutableStateOf(false) }
    if (!open) {
        Card(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), modifier = Modifier.clickable(role = Role.Button) { open = true }) {
            Text("Divide across categories", style = Type.bodyExtra, color = c.ink)
            Text("For one bill that was partly groceries and partly household, say. Each part counts in its own budget.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 2.dp))
        }
        return
    }
    val drafts = remember(tx.id) { mutableStateListOf(PartDraft(CategoryParts.plain(tx.amount), tx.categoryId), PartDraft("", null)) }
    var active by remember(tx.id) { mutableStateOf(1) }
    val parts = drafts.map { CategoryPart(it.categoryId, CategoryParts.parseRupees(it.amount) ?: 0L) }
    val problem = CategoryParts.problem(tx.amount, parts)
    val left = CategoryParts.remaining(tx.amount, parts)

    Card(padding = PaddingValues(16.dp)) {
        Text("Divide ${if (hidden) Money.HIDDEN else Money.format(tx.amount, showPaise = true)}", style = Type.bodyExtra, color = c.ink)
        Text("Tap a part, then pick its category.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        drafts.forEachIndexed { i, d ->
            if (i > 0) Divider()
            val name = categories.firstOrNull { it.id == d.categoryId }?.name ?: "Pick a category"
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(Radius.md).background(if (active == i) c.track else c.surface).clickable(role = Role.Button) { active = i }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(name, style = Type.bodyStrong, color = if (d.categoryId == null) c.subtle else c.ink, modifier = Modifier.weight(1f), maxLines = 1)
                Text("₹", style = Type.bodyStrong, color = c.muted)
                BasicTextField(
                    d.amount, { v -> d.amount = v.filter { it.isDigit() || it == '.' }.take(11); active = i },
                    textStyle = Type.bodyStrong.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(96.dp).border(1.dp, c.border, Radius.sm).padding(horizontal = 8.dp, vertical = 6.dp).semantics { contentDescription = "Part ${i + 1} amount" },
                )
                if (drafts.size > 2) {
                    Text("✕", style = Type.bodyStrong, color = c.muted, modifier = Modifier.clickable(role = Role.Button) {
                        drafts.removeAt(i); active = active.coerceAtMost(drafts.lastIndex)
                    }.padding(6.dp).semantics { contentDescription = "Remove part ${i + 1}" })
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { cat ->
                Chip(cat.name, drafts.getOrNull(active)?.categoryId == cat.id, { drafts.getOrNull(active)?.categoryId = cat.id }, icon = LeftoverIcons.forKey(cat.icon))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (drafts.size < CategoryParts.MAX_PARTS) {
                LButton("Add a part", {
                    drafts.add(PartDraft(if (left > 0) CategoryParts.plain(left) else "", null)); active = drafts.lastIndex
                }, Modifier.weight(1f), kind = ButtonKind.Outline, height = 44.dp)
            }
            if (left > 0 && drafts.isNotEmpty()) {
                LButton("Fill the rest", {
                    val d = drafts[active]
                    d.amount = CategoryParts.plain((CategoryParts.parseRupees(d.amount) ?: 0L) + left)
                }, Modifier.weight(1f), kind = ButtonKind.Outline, height = 44.dp)
            }
        }
        Text(problem ?: "Adds up to ${Money.format(tx.amount, showPaise = true)}", style = Type.caption, color = if (problem == null) c.ink else c.emberText, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LButton("Cancel", { open = false }, Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
            LButton("Divide", { onDivide(parts) }, Modifier.weight(1f), kind = ButtonKind.Lime, enabled = problem == null, height = 48.dp)
        }
    }
}

/** Shown on each part of a divided payment: the other parts, and a way to put them back together. */
@Composable
fun PartsCard(tx: TransactionEntity, family: List<TransactionEntity>, categories: List<CategoryEntity>, hidden: Boolean, onOpen: (Long) -> Unit, onJoin: () -> Unit) {
    val c = Leftover.colors
    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Text("Part of a ${Money.display(family.sumOf { it.amount }, hidden)} payment", style = Type.bodyExtra, color = c.ink)
        Text("Divided into ${family.size} categories. Deleting one part deletes the whole payment.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
        family.forEach { part ->
            Divider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 46.dp).let { if (part.id != tx.id) it.clickable(role = Role.Button) { onOpen(part.id) } else it },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(categories.firstOrNull { it.id == part.categoryId }?.name ?: "No category", style = if (part.id == tx.id) Type.bodyExtra else Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                Text(Money.display(part.amount, hidden), style = Type.bodyStrong, color = c.ink)
            }
        }
        Spacer(Modifier.height(8.dp))
        LButton("Join back into one", onJoin, Modifier.fillMaxWidth(), kind = ButtonKind.Outline, height = 44.dp)
    }
}
