package app.leftover.ui.plan

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.domain.CategoryPick
import app.leftover.domain.CategoryShelf
import app.leftover.domain.Money
import app.leftover.ui.UiFormat
import app.leftover.ui.add.PickPicture
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Chip
import app.leftover.ui.components.DashedTile
import app.leftover.ui.components.GridTile
import app.leftover.ui.components.IconTile
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LogoRow
import app.leftover.ui.components.NewCategorySheet
import app.leftover.ui.components.SearchPill
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.TileGrid
import app.leftover.ui.components.TitledPage
import app.leftover.ui.components.rememberLogos
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

/** Every category in a grid, each with the logos of its places. Tap one to rename it, change its picture or colour, hide it, or fold it into another. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(snapshot: Snapshot, onBack: () -> Unit, onUpdate: (CategoryEntity) -> Unit, onAdd: (CategoryEntity) -> Unit, onMerge: (Long, Long) -> Unit) {
    val c = Leftover.colors
    var income by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var byName by rememberSaveable { mutableStateOf(true) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Kept while the sheet slides away, so it doesn't empty first.
    var lastId by rememberSaveable { mutableStateOf<Long?>(null) }
    val kind = if (income) CategoryKind.INCOME else CategoryKind.EXPENSE
    val categories = snapshot.categories.filter { it.kind == kind }
    val counts = remember(snapshot.transactions) { snapshot.transactions.groupingBy { it.categoryId }.eachCount() }
    val yours = remember(snapshot.transactions) { CategoryShelf.yours(snapshot.transactions) }
    val sorted = if (byName) categories.sortedWith(compareBy({ it.hidden }, { it.name.startsWith("Other", true) }, { it.name.lowercase() })) else categories.sortedWith(compareBy({ it.hidden }, { -(counts[it.id] ?: 0) }, { it.sortOrder }))
    // Four across, or three when the names wouldn't fit under them.
    val columns = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 330) 3 else 4
    val shown = if (query.isBlank()) sorted.map { CategoryPick(it) } else CategoryShelf.search(query, sorted, emptyList(), yours).take(24)

    Box(Modifier.fillMaxSize()) {
        TitledPage(
            "Categories", onBack, scene = app.leftover.domain.Scene.CATEGORIES, action = { IconTile(LeftoverIcons.Plus, { adding = true }, "New category", filled = true) },
            head = { Segmented(listOf("Expense", "Income"), if (income) "Income" else "Expense", { income = it == "Income"; query = "" }, Modifier.padding(top = 14.dp).width(248.dp)) },
        ) {
            SearchPill(query, { query = it }, "Find a category or brand")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (query.isBlank()) "All categories" else "Found ${shown.size}", style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
                if (query.isBlank()) Row(
                    Modifier.heightIn(min = 44.dp).clip(Radius.pill).clickable(onClickLabel = "Change the order", role = Role.Button) { byName = !byName }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(LeftoverIcons.Sort, null, tint = c.muted, modifier = Modifier.size(16.dp))
                    Text(if (byName) "A to Z" else "Most used", style = Type.captionBold, color = c.ink)
                }
            }
            if (query.isBlank()) {
                TileGrid<CategoryEntity?>(sorted + listOf(null), columns = columns, rowGap = 12.dp) { cat ->
                    if (cat == null) GridTile("New", { adding = true }, Modifier.weight(1f), muted = true, bare = true) { DashedTile(58.dp) }
                    else CategoryCell(cat, yours[cat.id].orEmpty(), Modifier.weight(1f)) { editingId = cat.id; lastId = cat.id }
                }
                val ideas = remember(snapshot.categories) { CategoryShelf.grouped(CategoryShelf.ideas(snapshot.categories)) }
                if (!income && ideas.isNotEmpty()) {
                    Column(Modifier.padding(top = 10.dp)) {
                        Text("More you can add", style = Type.bodyExtra, color = c.ink, modifier = Modifier.semantics { heading() })
                        Text("Tap one and it joins your list.", style = Type.caption, color = c.muted)
                    }
                    ideas.forEach { (title, list) ->
                        Text(title, style = Type.caption, color = c.muted)
                        TileGrid(list, columns = columns, rowGap = 12.dp) { idea -> CategoryCell(idea, emptyList(), Modifier.weight(1f), "Add") { onAdd(idea) } }
                    }
                }
            } else TileGrid(shown, rowGap = 16.dp) { pick ->
                GridTile(
                    pick.place.ifEmpty { pick.category.name + if (pick.category.hidden) " (hidden)" else "" }, { editingId = pick.category.id; lastId = pick.category.id },
                    Modifier.weight(1f).alpha(if (pick.category.hidden) 0.5f else 1f), bare = true,
                ) { PickPicture(pick, 58.dp) }
            }
            if (query.isNotBlank() && shown.isNotEmpty() && shown.any { it.place.isNotEmpty() }) Text("Tapping a place opens the category it's in.", style = Type.caption, color = c.muted)
        }

        NewCategorySheet(adding, kind, snapshot.categories, onAdd = { onAdd(it); adding = false }, onDismiss = { adding = false })
        val editing = snapshot.categories.firstOrNull { it.id == lastId }
        if (editing != null) key(editing.id) {
            val entries = counts[editing.id] ?: 0
            NewCategorySheet(
                editingId != null, editing.kind, snapshot.categories, onAdd = { onUpdate(it); editingId = null }, onDismiss = { editingId = null }, editing = editing,
                note = UiFormat.count(entries, "entry", "entries") + (editing.budgetLimit?.let { " · budget ${Money.display(it, snapshot.settings.hideBalances)}" } ?: ""),
            ) { EditExtras(editing, categories, yours[editing.id].orEmpty(), entries, { onUpdate(editing.copy(hidden = !editing.hidden)); editingId = null }, { to -> onMerge(editing.id, to); editingId = null }) }
        }
    }
}

/** One category: its picture, its name, and the logos of places in it, yours first. */
@Composable
private fun CategoryCell(category: CategoryEntity, yours: List<String>, modifier: Modifier, does: String = "Edit", onClick: () -> Unit) {
    val c = Leftover.colors
    val logos = rememberLogos(remember(category, yours) { yours + CategoryShelf.places(category) })
    Column(
        modifier.clip(Radius.md).alpha(if (category.hidden) 0.5f else 1f).clickable(onClickLabel = does, role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PickPicture(CategoryPick(category), 58.dp)
        Text(category.name + if (category.hidden) " (hidden)" else "", style = Type.caption, color = c.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2, modifier = Modifier.fillMaxWidth())
        if (logos.isNotEmpty()) LogoRow(logos, 18.dp, 3)
    }
}

/** What else you can do with a category you have: see the places in it, hide it, or fold it into another. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditExtras(category: CategoryEntity, others: List<CategoryEntity>, yours: List<String>, entries: Int, onHide: () -> Unit, onMerge: (Long) -> Unit) {
    val c = Leftover.colors
    // The category you've picked to fold this one into, waiting for a yes.
    var merging by rememberSaveable { mutableStateOf(false) }
    var target by rememberSaveable { mutableStateOf<Long?>(null) }
    val places = remember(category, yours) { (yours + CategoryShelf.places(category)).distinctBy { it.lowercase() }.take(8) }
    Column(Modifier.padding(top = 18.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (places.isNotEmpty()) {
            Text("Places in it", style = Type.caption, color = c.muted)
            TileGrid(places) { place -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PickPicture(CategoryPick(category, place), 46.dp)
                Text(place, style = Type.small, color = c.ink, maxLines = 1)
            } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            LButton(if (category.hidden) "Show again" else "Hide", onHide, Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
            if (others.size > 1) LButton(if (merging) "Keep it" else "Merge…", { merging = !merging; target = null }, Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
        }
        if (merging) {
            Text("Move ${UiFormat.count(entries, "entry", "entries")} from ${category.name} into:", style = Type.captionBold, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                others.filter { it.id != category.id }.forEach { other -> Chip(other.name, target == other.id, { target = other.id }) }
            }
            Text("${category.name} is removed after this. It can't be undone.", style = Type.small, color = c.muted)
            others.firstOrNull { it.id == target }?.let { to -> LButton("Merge into ${to.name}", { onMerge(to.id) }, height = 48.dp) }
        }
    }
}
