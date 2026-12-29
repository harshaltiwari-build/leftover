package app.leftover.ui.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.domain.CategoryPick
import app.leftover.domain.CategoryShelf
import app.leftover.ui.components.CategoryTile
import app.leftover.ui.components.Chip
import app.leftover.ui.components.DashedTile
import app.leftover.ui.components.EntryTile
import app.leftover.ui.components.PickTile
import app.leftover.ui.components.SheetWhile
import app.leftover.ui.theme.CategoryPalette
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

/** The picture for a pick: the place's logo when there is one, else the category's emoji. */
@Composable
fun PickPicture(pick: CategoryPick, size: Dp) {
    if (pick.place.isEmpty()) CategoryTile(pick.category.icon, pick.category.color, size = size, name = pick.category.name)
    else EntryTile(pick.place, pick.category.icon, pick.category.color, size = size)
}

/**
 * Every category as a row with the logos of its places. One with places opens them in a tray underneath, your own first;
 * the rest pick straight away. Categories you don't have yet are at the end, and are added when you pick them.
 */
@Composable
fun CategoryPicker(
    open: Boolean, categories: List<CategoryEntity>, transactions: List<TransactionEntity>, ideas: List<CategoryEntity>, selected: CategoryPick?,
    onPick: (CategoryPick) -> Unit, onNew: (String) -> Unit, onDismiss: () -> Unit,
) = SheetWhile(open, onDismiss, "What was it for?") {
    val c = Leftover.colors
    var query by rememberSaveable { mutableStateOf("") }
    var byName by rememberSaveable { mutableStateOf(true) }
    // The one whose places are showing.
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val yours = remember(transactions) { CategoryShelf.yours(transactions) }
    val counts = remember(transactions) { transactions.groupingBy { it.categoryId }.eachCount() }
    val sorted = if (byName) categories.sortedWith(compareBy({ it.name.equals("Other", true) }, { it.name.lowercase() })) else categories.sortedWith(compareBy({ -(counts[it.id] ?: 0) }, { it.sortOrder }))
    // Four across, or three when the names wouldn't fit under them.
    val columns = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 330) 3 else 4

    @Composable
    fun Rows(list: List<CategoryEntity>, withNew: Boolean) = Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        (if (withNew) list + listOf(null) else list).chunked(columns).forEach { row ->
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { cat ->
                        if (cat == null) PickTile("New", false, { onNew("") }, Modifier.weight(1f), quiet = true, faded = opened != null, role = Role.Button) { DashedTile(it) }
                        else {
                            val places = placesOf(cat, yours)
                            val on = selected != null && cat.id != 0L && selected.category.id == cat.id
                            PickTile(
                                cat.name, on || opened == cat.name, { if (places.isEmpty()) onPick(CategoryPick(cat)) else opened = if (opened == cat.name) null else cat.name }, Modifier.weight(1f),
                                faded = opened != null && opened != cat.name, opened = if (places.isEmpty()) null else opened == cat.name,
                            ) { PickPicture(CategoryPick(cat), it) }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
                val here = row.firstOrNull { it != null && it.name == opened }
                // Kept while the tray closes, so it doesn't empty first.
                var last by remember { mutableStateOf(here) }
                if (here != null) last = here
                AnimatedVisibility(
                    here != null, enter = expandVertically(tween(Motion.ENTER_MS, easing = Motion.settle)) + fadeIn(tween(200)), exit = shrinkVertically(tween(220)) + fadeOut(tween(120)),
                ) { last?.let { Tray(it, placesOf(it, yours), selected, columns, onPick) } }
            }
        }
    }

    Column(Modifier.fillMaxWidth().fillMaxHeight().padding(top = 8.dp)) {
        Text("What was it for?", style = Type.h2, color = c.ink, modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() })
        SearchBox(query, Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) { query = it }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(top = 10.dp).navigationBarsPadding().padding(bottom = 20.dp)) {
            if (query.isBlank()) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("All categories", style = Type.caption, color = c.muted, modifier = Modifier.weight(1f))
                    Row(
                        Modifier.heightIn(min = 44.dp).clip(Radius.pill).clickable(onClickLabel = "Change the order", role = Role.Button) { byName = !byName }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(LeftoverIcons.Sort, null, tint = c.muted, modifier = Modifier.size(16.dp))
                        Text(if (byName) "A to Z" else "Most used", style = Type.captionBold, color = c.ink)
                    }
                }
                Rows(sorted, withNew = true)
                if (ideas.isNotEmpty()) {
                    Text("More you can add", style = Type.bodyExtra, color = c.ink, modifier = Modifier.padding(start = 8.dp, top = 26.dp).semantics { heading() })
                    CategoryShelf.grouped(ideas).forEach { (title, list) ->
                        Text(title, style = Type.caption, color = c.muted, modifier = Modifier.padding(start = 8.dp, top = 14.dp))
                        Rows(list, withNew = false)
                    }
                }
            } else {
                val found = remember(query, categories, ideas, yours) { CategoryShelf.search(query, categories, ideas, yours) }
                if (found.isEmpty()) app.leftover.ui.components.SceneHint(app.leftover.domain.Scene.CATEGORIES, "Nothing called “${query.trim()}” yet. Make it a category below.")
                (found.take(23) + listOf(null)).chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { pick ->
                            if (pick == null) PickTile("New “${query.trim().take(12)}”", false, { onNew(query.trim().replaceFirstChar(Char::titlecase)) }, Modifier.weight(1f), quiet = true, role = Role.Button) { DashedTile(it) }
                            else PickTile(pick.place.ifEmpty { pick.category.name }, pick == selected, { onPick(pick) }, Modifier.weight(1f), caption = if (pick.place.isEmpty()) "" else pick.category.name) { PickPicture(pick, it) }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

private fun placesOf(category: CategoryEntity, yours: Map<Long, List<String>>): List<String> = (yours[category.id].orEmpty() + CategoryShelf.places(category)).distinctBy { it.lowercase() }

/** The places in [category], in a tray of its own tint. */
@Composable
private fun Tray(category: CategoryEntity, places: List<String>, selected: CategoryPick?, columns: Int, onPick: (CategoryPick) -> Unit) {
    val c = Leftover.colors
    var naming by rememberSaveable(category.name) { mutableStateOf<String?>(null) }
    // One that opens near the bottom scrolls up far enough to show its first rows and the category it belongs to.
    val intoView = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    LaunchedEffect(category.name) {
        kotlinx.coroutines.delay(Motion.ENTER_MS.toLong())
        with(density) { intoView.bringIntoView(Rect(0f, -84.dp.toPx(), 1f, 300.dp.toPx())) }
    }
    Column(
        Modifier.fillMaxWidth().bringIntoViewRequester(intoView).padding(top = 2.dp, bottom = 6.dp).clip(Radius.lg).background(CategoryPalette.tile(category.color, c.isDark)).padding(horizontal = 6.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        (listOf(CategoryPick(category)) + places.map { CategoryPick(category, it) } + listOf(null)).chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { pick ->
                    if (pick == null) PickTile("Somewhere else", false, { naming = if (naming == null) "" else null }, Modifier.weight(1f), quiet = true, role = Role.Button) { DashedTile(it) }
                    else PickTile(pick.place.ifEmpty { "Just ${category.name}" }, pick == selected, { onPick(pick) }, Modifier.weight(1f)) { size ->
                        // The usual tile colour is the tray's own, so these are on white.
                        androidx.compose.runtime.CompositionLocalProvider(app.leftover.ui.components.LocalTileColor provides c.surface) { PickPicture(pick, size) }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        naming?.let { name ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(48.dp).clip(Radius.pill).background(c.surface).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) Text("Where was it?", style = Type.body, color = c.muted)
                    BasicTextField(name, { naming = it.take(40) }, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Where was it?" })
                }
                Chip("Use", true, { if (name.isNotBlank()) onPick(CategoryPick(category, CategoryShelf.nameOf(name))) }, role = Role.Button)
            }
        }
    }
}

@Composable
private fun SearchBox(query: String, modifier: Modifier, onChange: (String) -> Unit) {
    val c = Leftover.colors
    Row(
        modifier.fillMaxWidth().height(50.dp).clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LeftoverIcons.Search, null, tint = c.muted, modifier = Modifier.size(19.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Find a category or brand", style = Type.body, color = c.muted)
            BasicTextField(query, { onChange(it.take(30)) }, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Find a category or brand" })
        }
        if (query.isNotEmpty()) Box(Modifier.size(44.dp).clip(Radius.pill).clickable(role = Role.Button) { onChange("") }.semantics { contentDescription = "Clear search" }, contentAlignment = Alignment.Center) {
            Icon(LeftoverIcons.Close, null, tint = c.muted, modifier = Modifier.size(16.dp))
        }
    }
}
