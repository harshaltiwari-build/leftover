package app.leftover.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.domain.Brands
import app.leftover.domain.EntryPictures
import app.leftover.domain.IconKeys
import app.leftover.ui.theme.CategoryPalette
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type

private val pictures = listOf(
    "🍜", "☕", "🛒", "🚕", "⛽", "🏠", "🧾", "📱", "🎬", "🎁", "👕", "💄", "🧘", "💊", "📚", "✈️", "🐶", "👶", "📈", "🏏", "🎉", "🪔", "🔧",
)

/** Name a category and give it a picture, a brand's logo or any emoji, and a colour. Until you choose, the picture follows the name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewCategorySheet(
    open: Boolean, kind: CategoryKind, existing: List<CategoryEntity>, startName: String = "", onAdd: (CategoryEntity) -> Unit, onDismiss: () -> Unit,
    editing: CategoryEntity? = null, note: String? = null, extra: (@Composable () -> Unit)? = null,
) {
    val title = if (editing != null) "Edit category" else if (kind == CategoryKind.INCOME) "New income category" else "New expense category"
    SheetWhile(open, onDismiss, title) {
        val c = Leftover.colors
        var name by rememberSaveable { mutableStateOf(editing?.name ?: startName) }
        var chosen by rememberSaveable { mutableStateOf(editing?.icon) }
        var colour by rememberSaveable { mutableStateOf(editing?.color ?: if (kind == CategoryKind.INCOME) "lime" else "lavender") }
        var tab by rememberSaveable { mutableStateOf("Emoji") }
        var typing by rememberSaveable { mutableStateOf(false) }
        val suggested = remember(name) { Brands.find(name)?.let { Brands.ICON + it.key } ?: drawable(EntryPictures.find(name)) ?: IconKeys.guess(name) }
        val icon = chosen ?: suggested
        val taken = existing.any { it.id != editing?.id && it.kind == kind && it.name.equals(name.trim(), ignoreCase = true) }
        val inset = Modifier.padding(horizontal = 20.dp)

        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 10.dp, bottom = 12.dp)) {
            Box(inset) { SheetTitle(title, onDismiss) }
            // The brands are a long list, so only the ones on screen are drawn.
            LazyColumn(Modifier.weight(1f, fill = false).padding(top = 14.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp)) {
                // An old icon key isn't in the grid, so it isn't ringed there until you change it.
                item(key = "name") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        CategoryTile(icon, colour, size = 60.dp, name = name)
                        Column(Modifier.weight(1f)) {
                            Box(Modifier.fillMaxWidth().drawBehind { drawRect(c.ink.copy(alpha = 0.2f), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1.5.dp.toPx())) }.padding(vertical = 12.dp)) {
                                if (name.isEmpty()) Text("Category name", style = Type.title, color = c.muted)
                                BasicTextField(name, { name = it.take(24) }, textStyle = Type.title.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Category name" })
                            }
                            if (note != null && !taken) Text(note, style = Type.small, color = c.muted, modifier = Modifier.padding(top = 4.dp))
                            if (taken) Text("You already have this one", style = Type.small, color = c.emberText, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Segmented(listOf("Emoji", "Brands"), tab, { tab = it })
                    Spacer(Modifier.height(12.dp))
                }
                if (tab == "Emoji") {
                    items((pictures.filter { drawable(it) != null } + "").chunked(6)) { row ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                            row.forEach { emoji ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    if (emoji.isEmpty()) Box(Modifier.clickable(role = Role.Button) { typing = !typing }.padding(4.dp).semantics { contentDescription = "Use any emoji" }) { DashedTile(46.dp) }
                                    else {
                                        val on = icon == emoji
                                        Box(
                                            Modifier.border(2.dp, if (on) c.ink else Color.Transparent, RoundedCornerShape(16.dp)).selectable(on, role = Role.RadioButton) { chosen = emoji }.padding(4.dp).semantics { contentDescription = "$emoji picture" },
                                        ) { PictureTile(emoji, size = 46.dp) }
                                    }
                                }
                            }
                            repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    if (typing) item(key = "any") {
                        LabeledField("Any emoji from your keyboard", chosen?.takeIf { it !in pictures && !it.startsWith(Brands.ICON) }.orEmpty(), "🙂", { text ->
                            // The last emoji typed replaces the one before.
                            val last = java.text.BreakIterator.getCharacterInstance().run { setText(text); val end = last(); val start = previous(); if (start < 0) "" else text.substring(start, end) }
                            chosen = last.takeIf { it.isNotBlank() && it[0].code > 0x2000 }
                        }, androidx.compose.ui.text.input.KeyboardType.Text)
                    }
                    item(key = "colour") {
                        Text("Colour in charts and budgets", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            CategoryPalette.keys.forEach { key ->
                                Box(Modifier.border(2.dp, if (key == colour) c.ink else Color.Transparent, RoundedCornerShape(14.dp)).selectable(key == colour, role = Role.RadioButton) { colour = key }.padding(6.dp).semantics { contentDescription = "$key colour" }) {
                                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(CategoryPalette.of(key)))
                                }
                            }
                        }
                    }
                    if (extra != null) item(key = "extra") { extra() }
                } else {
                    items(Brands.all.chunked(4), key = { it.first().key }) { row ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { brand ->
                                val key = Brands.ICON + brand.key
                                PickTile(brand.name, icon == key, { chosen = key; if (name.isBlank()) name = brand.name }, Modifier.weight(1f), size = 52.dp) { BrandTile(brand, size = it) }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    item(key = "owners") { Text("Brand names and logos belong to their owners. Leftover isn't affiliated with them.", style = Type.small, color = c.muted) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(inset) {
                LButton(if (editing != null) "Save changes" else "Add category", enabled = name.isNotBlank() && !taken, onClick = {
                    if (editing != null) onAdd(editing.copy(name = name.trim(), icon = icon, color = colour))
                    else onAdd(CategoryEntity(name = name.trim(), icon = icon, color = colour, kind = kind, sortOrder = (if (kind == CategoryKind.INCOME) 30 else 10) + existing.count { it.kind == kind }))
                })
            }
        }
    }
}
