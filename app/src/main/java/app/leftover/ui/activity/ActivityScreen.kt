package app.leftover.ui.activity

import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import app.leftover.ui.components.SheetTitle
import app.leftover.ui.components.WindowSheet
import app.leftover.domain.CyclePages
import app.leftover.data.db.owes
import androidx.compose.material3.ExperimentalMaterial3Api
import app.leftover.ui.components.Travels
import app.leftover.ui.components.travels
import app.leftover.ui.theme.Motion
import app.leftover.ui.components.RollingAmount
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.heightIn
import app.leftover.domain.FilterPeriod
import app.leftover.domain.MoreFilters
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.domain.ActivityFilter
import app.leftover.domain.ActivityGroup
import app.leftover.domain.Money
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.Card
import app.leftover.ui.components.Banner
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.IconTile
import app.leftover.ui.home.TransactionRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.ticking
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    snapshot: Snapshot,
    onOpenTransaction: (Long) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenReview: () -> Unit,
    onDelete: (app.leftover.data.db.TransactionEntity) -> Unit,
    onRecategorize: (app.leftover.data.db.TransactionEntity, Long) -> Unit = { _, _ -> },
    onOpenAccount: (app.leftover.data.db.AccountEntity) -> Unit = { onOpenAccounts() },
    onAdd: () -> Unit = {},
) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val hidden = snapshot.settings.hideBalances
    var group by rememberSaveable { mutableStateOf(ActivityGroup.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var more by rememberSaveable(stateSaver = MoreFiltersSaver) { mutableStateOf(MoreFilters()) }
    var searching by rememberSaveable { mutableStateOf(false) }
    // Only a tap on Search brings up the keyboard, not coming back to a page that was left searching.
    var typeNow by remember { mutableStateOf(false) }
    val closeSearch = { searching = false; query = "" }
    androidx.activity.compose.BackHandler(enabled = searching) { closeSearch() }
    var showMore by rememberSaveable { mutableStateOf(false) }
    var moving by rememberSaveable { mutableStateOf<Long?>(null) }

    // 0 is the cycle you're in; higher numbers are the ones before it.
    var cyclesBack by rememberSaveable { mutableStateOf(0) }
    var pickingCycle by rememberSaveable { mutableStateOf(false) }
    val cycle = remember(snapshot.cycle, cyclesBack) { CyclePages.of(snapshot.cycle, snapshot.settings.paydayDay, cyclesBack) }
    val within = remember(snapshot.transactions, cycle) { if (cyclesBack == 0) snapshot.transactions else snapshot.transactions.filter { cycle.contains(UiFormat.date(it)) } }

    LaunchedEffect(ledger) { more.prunedTo(ledger).let { if (it != more) more = it } }
    val shown = remember(within, group, query, more) { ActivityFilter.apply(within, group, query, ledger, more) }
    val byDay = remember(shown) { shown.groupBy { UiFormat.date(it) }.toList().sortedByDescending { it.first } }
    // Entries that belong to a split bill or a settle-up are only deleted from their detail screen, so the split stays whole.
    val linked = remember(snapshot.shared) { (snapshot.shared.expenses.mapNotNull { it.transactionId } + snapshot.shared.settlements.mapNotNull { it.transactionId }).toSet() }

    val spentLabel = if (cyclesBack == 0) UiFormat.spentSince(cycle) else "Spent ${UiFormat.cycle(cycle)}"
    val spentAll = remember(ledger, cycle) { ledger.totalSpent(cycle) }
    app.leftover.ui.components.InkListPage(
        end = "That's every entry here", scene = app.leftover.domain.Scene.MONEY,
        pinned = { c -> Text(spentLabel, style = Type.small, color = c.muted, modifier = Modifier.travels(Travels.LABEL)); Amount(spentAll, hidden, Type.h2, Modifier.travels(Travels.NUMBER), color = c.heroNumber) },
        head = { c ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.heightIn(min = 44.dp).clip(Radius.sm).clickable(role = Role.Button, onClickLabel = "Choose a month") { pickingCycle = true },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(spentLabel, style = Type.body, color = c.muted, modifier = Modifier.travels(Travels.LABEL))
                    Icon(LeftoverIcons.ChevronDown, null, tint = c.muted, modifier = Modifier.size(14.dp))
                }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.MONEY)
                // With nothing here yet, there's nothing to search or narrow down.
                if (snapshot.transactions.isNotEmpty()) IconTile(if (searching) LeftoverIcons.Close else LeftoverIcons.Search, { if (searching) closeSearch() else { searching = true; typeNow = true } }, if (searching) "Close search" else "Search entries")
            }
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RollingAmount(spentAll, hidden, Type.display48, Modifier.weight(1f), c.heroNumber)
                    CycleArrow("Earlier month", back = true, enabled = true) { cyclesBack++; more = more.copy(period = FilterPeriod.ANY, fromDay = null, toDay = null) }
                    CycleArrow("Later month", back = false, enabled = cyclesBack > 0) { cyclesBack-- }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    val income = remember(ledger, cycle) { ledger.income(cycle) }
                    // The card is about one cycle, but the list under it goes back further, so the two aren't mixed up.
                    val narrowed = query.isNotBlank() || group != ActivityGroup.ALL || more.count > 0
                    val inCycle = remember(snapshot.transactions, cycle) { snapshot.transactions.count { cycle.contains(UiFormat.date(it)) } }
                    Text((if (narrowed) UiFormat.count(shown.size, "match", "matches") else UiFormat.count(inCycle, "entry", "entries")) + if (income > 0) " · ${Money.display(income, hidden)} came in" else "", style = Type.caption, color = c.muted, modifier = Modifier.weight(1f))
                    Text(
                        if (cyclesBack == 0) "See reports →" else "Back to now", style = Type.captionBold, color = c.ink,
                        modifier = Modifier.clip(Radius.pill).clickable(role = Role.Button) { if (cyclesBack == 0) onOpenInsights() else cyclesBack = 0 }.padding(vertical = 12.dp),
                    )
                }
            }
            AnimatedVisibility(searching, enter = fadeIn(tween(200)) + expandVertically(tween(Motion.ENTER_MS, easing = Motion.settle)), exit = fadeOut(tween(100)) + shrinkVertically(tween(260, easing = Motion.settle))) {
                Box(Modifier.padding(top = 4.dp)) { SearchField(query, typeNow, { typeNow = false }) { query = it } }
            }
        },
    ) {
            if (snapshot.pendingSms.isNotEmpty()) item {
                Box(side.padding(bottom = 14.dp)) {
                    Banner(
                        "${UiFormat.count(snapshot.pendingSms.size, "payment")} ${if (snapshot.pendingSms.size == 1) "needs" else "need"} a look",
                        c.lavender, c.lavenderInk, trailing = "Review →", onClick = onOpenReview,
                    )
                }
            }
            item { AccountsRow(snapshot, hidden, onOpenAccount, onOpenAccounts) }
            item {
                Row(side.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Shortcut("Reports", "Trends, any dates, PDF", LeftoverIcons.Bars, onOpenReports, Modifier.weight(1f))
                    Shortcut("Trips", "What each one cost", LeftoverIcons.Flag, onOpenTags, Modifier.weight(1f))
                }
            }
            if (snapshot.transactions.isNotEmpty()) item {
                Column(Modifier.padding(top = 14.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Chip(if (more.count > 0) "Filters · ${more.count}" else "Filters", more.count > 0, { showMore = !showMore }, icon = LeftoverIcons.Filters, role = Role.Button)
                        }
                        items(ActivityGroup.entries) { entry -> Chip(entry.label, group == entry, { group = entry }) }
                    }
                }
            }
            if (byDay.isEmpty()) {
                item {
                    Column(side.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val quiet = snapshot.transactions.isNotEmpty() && within.isEmpty()
                        if (app.leftover.ui.components.LocalBuddy.current.keeping != null) app.leftover.ui.components.SceneBuddy(if (quiet) app.leftover.domain.Scene.QUIET_CYCLE else if (snapshot.transactions.isEmpty()) app.leftover.domain.Scene.NO_ENTRIES else app.leftover.domain.Scene.NO_MATCH, 78.dp)
                        else app.leftover.ui.components.IconBadge(if (quiet) LeftoverIcons.Calendar else LeftoverIcons.Receipt, c.track, c.muted, 56.dp)
                        Text(if (snapshot.transactions.isEmpty()) "Nothing here yet" else if (quiet) "No entries ${UiFormat.cycle(cycle)}" else "No matches", style = Type.title, color = c.ink)
                        if (quiet) app.leftover.ui.components.LButton("Back to this month", { cyclesBack = 0 }, Modifier.padding(top = 8.dp).width(220.dp), kind = app.leftover.ui.components.ButtonKind.Outline, height = 48.dp, icon = LeftoverIcons.Calendar)
                        else
                        Text(
                            if (snapshot.transactions.isEmpty()) "Every spend you add shows up here, day by day." else "Try a different search or filter.",
                            style = Type.caption, color = c.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        if (snapshot.transactions.isEmpty()) app.leftover.ui.components.LButton("Add your first spend", onAdd, Modifier.padding(top = 12.dp).width(240.dp), height = 48.dp)
                    }
                }
            }
            byDay.forEach { (date, list) ->
                item(key = "day-${date.toEpochDay()}") {
                    Row(Modifier.animateItem(tween(220), tween(Motion.ENTER_MS, easing = Motion.settle), tween(140)).then(side).fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(UiFormat.dayHeader(date, snapshot.today), style = Type.bodyStrong, color = c.ink)
                        val spend = ActivityFilter.daySpend(list)
                        Text(
                            when {
                                hidden -> ""
                                spend > 0 -> "−${Money.format(spend)}"
                                list.any { it.type == app.leftover.data.db.TxType.REFUND } -> "${Money.format(-spend)} back"
                                else -> "No spending"
                            },
                            style = if (spend > 0) Type.captionBold else Type.caption, color = if (spend > 0) c.emberText else c.muted,
                        )
                    }
                }
                itemsIndexed(list, key = { _, tx -> tx.id }) { index, tx ->
                    val locked = tx.id in linked
                    Column(Modifier.animateItem(tween(220), tween(Motion.ENTER_MS, easing = Motion.settle), tween(140)).padding(bottom = if (index == list.lastIndex) 14.dp else 0.dp)) {
                        val canMove = tx.type == app.leftover.data.db.TxType.EXPENSE || tx.type == app.leftover.data.db.TxType.INCOME
                        SwipeRow(canDelete = !locked, onDelete = { onDelete(tx) }, onSwipeRight = if (canMove) ({ moving = tx.id }) else null, shape = androidx.compose.ui.graphics.RectangleShape) {
                            // The rows sit straight on the sheet, with a line between them that starts after the logo.
                            Column(Modifier.fillMaxWidth().background(c.ground)) {
                                if (index > 0) Divider(Modifier.padding(start = 72.dp, end = 20.dp))
                                TransactionRow(tx, ledger, hidden, inset = 20.dp, day = false) { onOpenTransaction(tx.id) }
                            }
                        }
                    }
                }
            }
            if (byDay.isNotEmpty()) {
                item {
                    Text("Swipe an entry right to change its category, or left to delete it. Split bills and settle-ups are deleted from their own page.", style = Type.small, color = c.muted, modifier = side)
                }
            }
    }
    FiltersSheet(showMore, snapshot, more, group, within = cycle.takeIf { cyclesBack > 0 }, count = { filters, kind -> ActivityFilter.apply(if (filters.setsDays) snapshot.transactions else within, kind, query, ledger, filters).size }, onApply = { filters, kind -> more = filters; group = kind; if (filters.setsDays) cyclesBack = 0 }, onClose = { showMore = false })
    CycleSheet(pickingCycle, snapshot, cyclesBack, onPick = { cyclesBack = it; more = more.copy(period = FilterPeriod.ANY, fromDay = null, toDay = null); pickingCycle = false }, onDismiss = { pickingCycle = false })
    snapshot.transactions.firstOrNull { it.id == moving }?.let { tx ->
        MoveCategoryDialog(snapshot, tx, onPick = { onRecategorize(tx, it); moving = null }, onDismiss = { moving = null })
    }
}

/**
 * Drag a row left past a third of its width to delete it, or right to change its category; anything shorter springs
 * back. Screen readers get "Delete" and "Change category" actions instead of the gestures.
 */
@Composable
private fun SwipeRow(canDelete: Boolean, onDelete: () -> Unit, onSwipeRight: (() -> Unit)?, shape: androidx.compose.ui.graphics.Shape, content: @Composable () -> Unit) {
    val c = Leftover.colors
    if (!canDelete && onSwipeRight == null) { content(); return }
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var width by remember { mutableFloatStateOf(1f) }
    val actions = buildList {
        if (onSwipeRight != null) add(CustomAccessibilityAction("Change category") { onSwipeRight(); true })
        if (canDelete) add(CustomAccessibilityAction("Delete") { onDelete(); true })
    }
    Box(Modifier.fillMaxWidth().onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }.semantics { customActions = actions }) {
        if (offset.value < 0f) {
            Box(Modifier.matchParentSize().clip(shape).background(c.emberBg).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                Text(if (-offset.value > width / 3) "Release to delete" else "Delete", style = Type.captionBold, color = c.emberText)
            }
        }
        if (offset.value > 0f) {
            Box(Modifier.matchParentSize().clip(shape).background(c.lavender).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                Text(if (offset.value > width / 3) "Release to change category" else "Category", style = Type.captionBold, color = c.lavenderInk)
            }
        }
        Box(
            Modifier.offset { IntOffset(offset.value.roundToInt(), 0) }.pointerInput(canDelete, onSwipeRight != null) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            when {
                                canDelete && -offset.value > width / 3 -> { offset.animateTo(-width, tween(160)); onDelete(); offset.snapTo(0f) }
                                onSwipeRight != null && offset.value > width / 3 -> { offset.animateTo(0f, spring()); onSwipeRight() }
                                else -> offset.animateTo(0f, spring())
                            }
                        }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f, spring()) } },
                ) { change, drag ->
                    change.consume()
                    val min = if (canDelete) -width else 0f
                    val max = if (onSwipeRight != null) width else 0f
                    scope.launch { offset.snapTo((offset.value + drag).coerceIn(min, max)) }
                }
            },
        ) { content() }
    }
}

/** The space at the sides of the sheet. */
private val side = Modifier.padding(horizontal = 20.dp)

/** A small round arrow beside the number, to page through cycles. */
@Composable
internal fun CycleArrow(name: String, back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = Leftover.colors
    Box(Modifier.size(44.dp).clip(Radius.pill).clickable(enabled = enabled, onClickLabel = name, role = Role.Button, onClick = ticking(onClick)).semantics { contentDescription = name }, contentAlignment = Alignment.Center) {
        Icon(LeftoverIcons.Chevron, null, tint = c.ink.copy(alpha = if (enabled) 1f else 0.3f), modifier = Modifier.size(18.dp).graphicsLayer { if (back) rotationZ = 180f })
    }
}

/** Picks a new category for one entry, from the same kind (spending or income). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MoveCategoryDialog(snapshot: Snapshot, tx: app.leftover.data.db.TransactionEntity, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val c = Leftover.colors
    val kind = if (tx.type == app.leftover.data.db.TxType.INCOME) app.leftover.data.db.CategoryKind.INCOME else app.leftover.data.db.CategoryKind.EXPENSE
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(Radius.xl).background(c.surface).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Move ${tx.merchant.ifBlank { tx.note }.ifBlank { "this entry" }} to", style = Type.h2, color = c.ink)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                snapshot.categories.filter { it.kind == kind && !it.hidden }.forEach { cat ->
                    Chip(cat.name, cat.id == tx.categoryId, { if (cat.id != tx.categoryId) onPick(cat.id) else onDismiss() }, icon = LeftoverIcons.forKey(cat.icon))
                }
            }
            Text("Cancel", style = Type.bodyStrong, color = c.muted, modifier = Modifier.align(Alignment.End).clip(Radius.sm).clickable(role = Role.Button, onClick = onDismiss).padding(12.dp))
        }
    }
}

/** What kind, when, which categories and account, and how much. The button counts what you'd see; nothing changes until it's tapped. [within] is the earlier cycle on screen, if there is one. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FiltersSheet(
    open: Boolean, snapshot: Snapshot, current: MoreFilters, group: ActivityGroup, within: app.leftover.domain.PayCycle?,
    count: (MoreFilters, ActivityGroup) -> Int, onApply: (MoreFilters, ActivityGroup) -> Unit, onClose: () -> Unit,
) {
    val c = Leftover.colors
    var draft by remember(current, open) { mutableStateOf(current) }
    var kind by remember(group, open) { mutableStateOf(group) }
    var min by remember(current, open) { mutableStateOf(current.minRupees?.toString().orEmpty()) }
    var max by remember(current, open) { mutableStateOf(current.maxRupees?.toString().orEmpty()) }
    var pickingDays by remember { mutableStateOf(false) }
    var pickingCategories by remember { mutableStateOf(false) }
    val now = draft.copy(minRupees = min.toLongOrNull(), maxRupees = max.toLongOrNull())
    val found = remember(now, kind, open) { if (open) count(now, kind) else 0 }
    val show = if (found == 0) "No entries match" else "Show ${UiFormat.count(found, "entry", "entries")}"
    WindowSheet(open, onClose, footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (now.count > 0 || kind != ActivityGroup.ALL) app.leftover.ui.components.LButton("Clear", { onApply(MoreFilters(), ActivityGroup.ALL); onClose() }, modifier = Modifier.weight(1f), kind = app.leftover.ui.components.ButtonKind.Outline)
            app.leftover.ui.components.LButton(show, { onApply(now, kind); onClose() }, modifier = Modifier.weight(2f), enabled = found > 0)
        }
    }) {
        SheetTitle("Filters", onClose)
        app.leftover.ui.components.Segmented(ActivityGroup.main.map { it.label }, kind.label, { label -> kind = ActivityGroup.main.first { it.label == label } }, Modifier.padding(top = 14.dp), round = true, style = Type.captionBold)
        Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val days = draft.days(snapshot.cycle, snapshot.today) ?: within?.let { it.start..it.end }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("When", style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
                AnimatedContent(days, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(90)) }, label = "days") { Text(if (it == null) "Every entry" else "${UiFormat.dayMonth(it.start)} – ${UiFormat.dayMonthYear(it.endInclusive)}", style = Type.body, color = c.ink) }
            }
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPeriod.entries.forEach { p ->
                    val label = if (p == FilterPeriod.ANY && within != null) "The one on screen" else p.label
                    Chip(label, draft.fromDay == null && draft.period == p, { draft = draft.copy(period = p, fromDay = null, toDay = null) })
                }
                Chip("Pick dates", draft.fromDay != null, { pickingDays = true }, icon = LeftoverIcons.Calendar, role = Role.Button)
            }
            Text("Categories", style = Type.body, color = c.muted, modifier = Modifier.padding(top = 10.dp))
            val chosen = snapshot.categories.filter { it.id in draft.categoryIds }
            Row(
                Modifier.fillMaxWidth().clip(Radius.lg).background(c.ink.copy(alpha = 0.06f)).clickable(role = Role.Button, onClickLabel = "Choose categories") { pickingCategories = true }.heightIn(min = 62.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val first = chosen.firstOrNull()
                if (first != null) app.leftover.ui.add.PickPicture(app.leftover.domain.CategoryPick(first), 42.dp)
                else Box(Modifier.size(42.dp).clip(Radius.md).background(c.surface), contentAlignment = Alignment.Center) { Icon(LeftoverIcons.Grid, null, tint = c.ink, modifier = Modifier.size(20.dp)) }
                Text(when (chosen.size) { 0 -> "Any category"; 1, 2 -> chosen.joinToString(", ") { it.name }; else -> "${chosen[0].name} and ${chosen.size - 1} more" }, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(LeftoverIcons.Chevron, null, tint = c.muted, modifier = Modifier.size(18.dp))
            }
            Text("Accounts", style = Type.body, color = c.muted, modifier = Modifier.padding(top = 10.dp))
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Tap the one that's on to let it go again.
                snapshot.accounts.forEach { a ->
                    val on = draft.accountId == a.id
                    Chip(a.name, on, { draft = draft.copy(accountId = if (on) null else a.id) }, icon = LeftoverIcons.forKey(when (a.type) { app.leftover.data.db.AccountType.CASH -> "cash"; app.leftover.data.db.AccountType.CARD -> "card"; else -> "bank" }), role = Role.Checkbox)
                }
            }
            Text("Amount", style = Type.body, color = c.muted, modifier = Modifier.padding(top = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                app.leftover.ui.components.LabeledField("From", min, "0", { min = it.filter(Char::isDigit).take(7) }, androidx.compose.ui.text.input.KeyboardType.Number, modifier = Modifier.weight(1f), prefix = "₹")
                app.leftover.ui.components.LabeledField("To", max, "Any", { max = it.filter(Char::isDigit).take(7) }, androidx.compose.ui.text.input.KeyboardType.Number, modifier = Modifier.weight(1f), prefix = "₹")
            }
        }
    }
    app.leftover.ui.components.DateRangeSheet(
        pickingDays, "Pick the days", draft.fromDay?.let(java.time.LocalDate::ofEpochDay), draft.toDay?.let(java.time.LocalDate::ofEpochDay), snapshot.today, latest = snapshot.today, confirm = { "Use ${UiFormat.count(it, "day")}" },
        onPicked = { a, b -> draft = draft.copy(period = FilterPeriod.ANY, fromDay = a.toEpochDay(), toDay = b.toEpochDay()) }, onDismiss = { pickingDays = false },
    )
    WindowSheet(pickingCategories, { pickingCategories = false }, footer = { app.leftover.ui.components.LButton("Done", { pickingCategories = false }) }) {
        SheetTitle("Categories", { pickingCategories = false })
        Text("Pick as many as you like.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 2.dp, bottom = 16.dp))
        val columns = if (androidx.compose.ui.platform.LocalConfiguration.current.run { screenWidthDp / fontScale } < 330) 3 else 4
        // Only the ones that can match: what you spend on, what comes in, or both.
        val offered = snapshot.categories.filter { (!it.hidden || it.id in draft.categoryIds) && (kind != ActivityGroup.EXPENSES || it.kind == app.leftover.data.db.CategoryKind.EXPENSE) }
        app.leftover.ui.components.TileGrid(offered, columns) { cat ->
            val on = cat.id in draft.categoryIds
            app.leftover.ui.components.PickTile(cat.name, on, { draft = draft.copy(categoryIds = if (on) draft.categoryIds - cat.id else draft.categoryIds + cat.id) }, Modifier.weight(1f), role = Role.Checkbox) { app.leftover.ui.add.PickPicture(app.leftover.domain.CategoryPick(cat), it) }
        }
    }
}

/** Jump to an earlier pay cycle, by the month it starts in, with what you spent in each. */
@Composable
internal fun CycleSheet(open: Boolean, snapshot: Snapshot, back: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) = WindowSheet(open, onDismiss) {
    val c = Leftover.colors
    val now = snapshot.cycle
    val payday = snapshot.settings.paydayDay
    val shown = java.time.YearMonth.from(CyclePages.of(now, payday, back).start)
    var year by remember { mutableStateOf(shown.year) }
    val spent = remember(snapshot.ledger, year) {
        (1..12).associateWith { m -> CyclePages.backTo(java.time.YearMonth.of(year, m), now)?.let { snapshot.ledger.totalSpent(CyclePages.of(now, payday, it)) } }
    }
    SheetTitle("Choose a month", onDismiss)
    if (payday > 1) Text("Each one runs from payday to payday, starting on the ${if (payday >= 29) app.leftover.domain.Payday.name(payday).lowercase() + " of the month" else UiFormat.ordinal(payday)}.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 2.dp))
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        app.leftover.ui.components.MonthArrow("Earlier year", back = true, enabled = true) { year-- }
        Text("$year", style = Type.bodyStrong, color = c.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
        app.leftover.ui.components.MonthArrow("Later year", back = false, enabled = year < now.start.year) { year++ }
    }
    app.leftover.ui.components.MonthChoices(
        year, { java.time.YearMonth.of(year, it) == shown }, { spent[it] != null },
        note = { m -> spent[m]?.takeIf { it > 0 && !snapshot.settings.hideBalances }?.let(Money::compact) },
    ) { m -> CyclePages.backTo(java.time.YearMonth.of(year, m), now)?.let(onPick) }
    if (back > 0) app.leftover.ui.components.LButton("Back to this month", { onPick(0) }, Modifier.padding(top = 12.dp), kind = app.leftover.ui.components.ButtonKind.Outline, height = 52.dp)
}

/** Keeps the filters across rotation and process death. */
private val MoreFiltersSaver = androidx.compose.runtime.saveable.listSaver<MoreFilters, Any>(
    save = { listOf(it.categoryIds.toLongArray(), it.accountId ?: -1L, it.period.name, it.minRupees ?: -1L, it.maxRupees ?: -1L, it.fromDay ?: -1L, it.toDay ?: -1L) },
    restore = {
        MoreFilters(
            (it[0] as LongArray).toSet(), (it[1] as Long).takeIf { id -> id >= 0 }, FilterPeriod.valueOf(it[2] as String),
            (it[3] as Long).takeIf { v -> v >= 0 }, (it[4] as Long).takeIf { v -> v >= 0 },
            (it[5] as Long).takeIf { v -> v >= 0 }, (it[6] as Long).takeIf { v -> v >= 0 },
        )
    },
)

@Composable
private fun SearchField(value: String, focus: Boolean, onFocused: () -> Unit, onChange: (String) -> Unit) {
    val c = Leftover.colors
    val requester = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(focus) { if (focus) { requester.requestFocus(); onFocused() } }
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LeftoverIcons.Search, null, tint = c.muted, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Search merchant, note or amount", style = Type.body, color = c.muted)
            BasicTextField(value, onChange, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth().focusRequester(requester))
        }
    }
}

/** Every account at a glance, on top of Activity: banks, cash and cards, each one tap from its own page. */
@Composable
private fun Shortcut(title: String, helper: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier) {
    val c = Leftover.colors
    Row(
        modifier.clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md).clickable(role = Role.Button, onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        app.leftover.ui.components.FeatureIcon(icon, c.ink, 20.dp)
        Column {
            Text(title, style = Type.captionBold, color = c.ink)
            Text(helper, style = Type.small, color = c.muted)
        }
    }
}

@Composable
private fun AccountsRow(snapshot: Snapshot, hidden: Boolean, onOpen: (app.leftover.data.db.AccountEntity) -> Unit, onAll: () -> Unit) {
    val c = Leftover.colors
    val accounts = snapshot.accounts.filter { !it.archived }
    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(accounts, key = { it.id }) { account ->
            val balance = snapshot.ledger.balance(account.id)
            val owes = account.type.owes
            Column(
                Modifier.width(132.dp).clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md)
                    .clickable(role = Role.Button, onClickLabel = "Open ${account.name}") { onOpen(account) }.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(account.name, style = Type.smallBold, color = c.muted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                val unsaid = snapshot.ledger.needsBalance && account.includeInLeft && !owes
                if (unsaid) Text("Add balance", style = Type.bodyExtra, color = c.ink, maxLines = 1)
                else Text(
                    if (owes) Money.display(-balance, hidden) else Money.display(balance, hidden),
                    style = Type.bodyExtra, color = if (!owes && balance < 0) c.emberText else c.ink, maxLines = 1,
                )
                Text(if (unsaid) "To see what's left" else if (!owes) "Balance" else if (account.type == app.leftover.data.db.AccountType.LOAN) "Loan left" else "Card due", style = Type.small, color = c.muted)
            }
        }
        item {
            Column(
                Modifier.width(108.dp).clip(Radius.md).background(c.track).clickable(role = Role.Button, onClick = onAll).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("All", style = Type.smallBold, color = c.ink)
                Text("Accounts", style = Type.bodyExtra, color = c.ink, maxLines = 1)
                // A third line, like the cards beside it, so they're all one height.
                Text("Add or edit", style = Type.small, color = c.muted, maxLines = 1)
            }
        }
    }
}
