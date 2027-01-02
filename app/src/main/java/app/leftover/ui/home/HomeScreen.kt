package app.leftover.ui.home

import app.leftover.ui.components.bleed
import app.leftover.ui.components.tipSpot
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import app.leftover.domain.NeedKind
import app.leftover.ui.components.EntryTile
import kotlinx.coroutines.delay
import app.leftover.ui.components.Travels
import app.leftover.ui.components.travels
import app.leftover.ui.theme.rememberGrow
import app.leftover.ui.components.RollingAmount
import app.leftover.domain.SpendingPace
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.animation.core.animateFloatAsState
import app.leftover.ui.theme.rise
import app.leftover.ui.theme.land
import app.leftover.ui.theme.Motion
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import app.leftover.domain.SafeToday
import app.leftover.domain.SafeTodayCopy
import app.leftover.ui.theme.CategoryPalette
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.Ledger
import app.leftover.domain.LeftToSpend
import app.leftover.domain.Money
import app.leftover.domain.Runway
import app.leftover.domain.RunwayStatus
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.IconTile
import app.leftover.ui.components.ListRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.ticking
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    snapshot: Snapshot,
    onToggleHide: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenBreakdown: () -> Unit,
    onOpenAfford: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onOpenReview: () -> Unit,
    onOpenBackup: () -> Unit,
    onAddBalance: () -> Unit,
    onOpenProfile: () -> Unit = onOpenSettings,
    onOpenTimeline: () -> Unit = {},
    newVersion: String? = null,
    onOpenUpdates: () -> Unit = {},
    onOpenRecap: () -> Unit = {},
    onOpenSplit: () -> Unit = {},
    onOpenPlan: () -> Unit = onOpenBills,
    onOpenReminders: () -> Unit = {},
    onOpenMandates: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenGoal: (Long) -> Unit = {},
    onBillPaid: (app.leftover.data.db.BillEntity, java.time.LocalDate) -> Unit = { _, _ -> },
) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val hidden = snapshot.settings.hideBalances
    val left = ledger.leftToSpend
    val safe = remember(ledger) { SafeToday.of(ledger) }
    var showHow by rememberSaveable { mutableStateOf(false) }

    val noBalance = ledger.needsBalance
    val hero = remember(ledger, hidden) { app.leftover.domain.HeroState.of(ledger, snapshot.settings.usualIncome, hidden) }
    val scroll = rememberScrollState()
    val arrive = rememberGrow(ARRIVE_MS, easing = Motion.settle)

    // 0 is the cycle you're in; higher numbers are the ones before it, shown on the chart and in the headline.
    var cyclesBack by rememberSaveable(snapshot.cycle.start.toString()) { mutableStateOf(0) }
    var pickingCycle by rememberSaveable { mutableStateOf(false) }
    val cycle = remember(snapshot.cycle, snapshot.settings.paydayDay, cyclesBack) { app.leftover.domain.CyclePages.of(snapshot.cycle, snapshot.settings.paydayDay, cyclesBack) }
    val past = cyclesBack > 0
    val pace = remember(ledger, cycle, past) { if (past) SpendingPace.of(ledger, cycle) else SpendingPace.of(ledger) }
    // A day picked by dragging along the chart: its spending takes the headline's place, and its entries come first.
    var dragged by rememberSaveable(cycle.start.toString()) { mutableStateOf<Int?>(null) }
    val picked = dragged?.takeIf { !hidden && it < pace.day }
    val pickedDay = picked?.let { PickedDay(cycle.start.plusDays(it.toLong()), pace.daily[it]) }
    val spentAll = remember(ledger, cycle) { ledger.totalSpent(cycle) }
    val shown = pickedDay?.let { Looking(pickedName.format(it.date), it.spent, "Whole month") }
        ?: if (past) Looking("Spent ${UiFormat.cycle(cycle)}", spentAll, "This month") else Looking(UiFormat.spentSince(cycle), spentAll, null)
    androidx.activity.compose.BackHandler(enabled = shown.back != null) { if (dragged != null) dragged = null else cyclesBack = 0 }

    app.leftover.ui.components.InkPage(
        pinned = { PinnedAmount(shown, hidden) }, refresh = cyclesBack, scroll = scroll, peek = true, end = "That's all for today", scene = app.leftover.domain.Scene.TODAY,
        // The rest comes up a little after the headline.
        sheet = Modifier.graphicsLayer { translationY = (1f - arrive.value) * 56.dp.toPx() },
        head = {
            Header(snapshot, onToggleHide, onOpenProfile, onOpenReminders)
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val first = remember(snapshot.transactions) { snapshot.transactions.minOfOrNull { UiFormat.date(it) } }
                Headline(
                    snapshot, cycle, past, hidden, shown, earlier = first != null && first < cycle.start,
                    onEarlier = { cyclesBack++ }, onLater = { cyclesBack-- }, onChoose = { pickingCycle = true }, onBack = { if (dragged != null) dragged = null else cyclesBack = 0 },
                )
                // Each cycle's bars grow in afresh.
                androidx.compose.runtime.key(cyclesBack) { DailyBars(pace, cycle, hidden, onOpenInsights, picked = picked, over = past, onPick = { dragged = it }) }
            }
        },
    ) {
        if (past) PastStats(ledger, cycle, hidden) else CycleStats(snapshot, left, hidden, noBalance, showHow, onHow = { showHow = !showHow })
        // What's left, what needs you and what's coming belong to the cycle you're in.
        if (past) {
            if (pickedDay != null) DayEntries(snapshot, pickedDay.date, hidden, onOpenActivity, onOpenTransaction) else BiggestSpends(snapshot, cycle, hidden, onOpenTransaction)
            return@InkPage
        }
        AnimatedVisibility(
            showHow && !noBalance, enter = fadeIn(tween(Motion.ENTER_MS)) + expandVertically(tween(Motion.ENTER_MS, easing = Motion.settle)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(Motion.ENTER_MS, easing = Motion.settle)),
        ) {
            HowPanel(ledger, left, hidden, onOpenTimeline, onOpenBreakdown)
        }
        if (hero.line != null) StateCard(hero) {
            when (hero.kind) {
                app.leftover.domain.HeroKind.NO_BALANCE -> onAddBalance()
                app.leftover.domain.HeroKind.OVER -> onOpenTimeline()
                app.leftover.domain.HeroKind.PAYDAY -> onOpenRecap()
                app.leftover.domain.HeroKind.NORMAL -> Unit
            }
        }
        // "Not yet" puts the question away until the app is opened again.
        var notYet by rememberSaveable { mutableStateOf(emptySet<Long>()) }
        val asked = remember(snapshot, notYet) { if (snapshot.accounts.isEmpty()) null else app.leftover.domain.BillCalendar.toAsk(ledger, snapshot.bills, notYet) }
        // The bill just paid stays a moment for its stamp. It's already saved by then, so leaving early loses nothing.
        var stamped by remember { mutableStateOf<Pair<app.leftover.data.db.BillEntity, java.time.LocalDate>?>(null) }
        LaunchedEffect(stamped) { if (stamped != null) { delay(STAMP_MS); stamped = null } }
        val question = stamped ?: asked
        val showing = remember { MutableTransitionState(question != null) }.apply { targetState = question != null }
        var last by remember { mutableStateOf(question) }
        // The bill just answered. While its card is leaving, its buttons must not work again: a second tap would pay it twice.
        var lastPaid by remember { mutableStateOf<Pair<Long, java.time.LocalDate>?>(null) }
        LaunchedEffect(question) { if (question != null) last = question }
        if (showing.currentState || showing.targetState) Column {
            AnimatedVisibility(
                showing, enter = fadeIn(tween(Motion.ENTER_MS)) + expandVertically(tween(Motion.ENTER_MS, easing = Motion.settle), clip = false),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(Motion.ENTER_MS, easing = Motion.settle), clip = false),
            ) {
                (question ?: last)?.let { (bill, due) ->
                    key(bill.id, due) {
                        Box(Modifier.rise()) {
                            DidYouPay(bill, due, snapshot.today, hidden, open = question != null && stamped == null, paid = stamped != null || (question == null && lastPaid == bill.id to due), onPaid = { if (stamped == null) { lastPaid = bill.id to due; stamped = bill to due; onBillPaid(bill, due) } }, onNotYet = { notYet = notYet + bill.id })
                        }
                    }
                }
            }
        }
        if (pickedDay != null) DayEntries(snapshot, pickedDay.date, hidden, onOpenActivity, onOpenTransaction) else Recent(snapshot, hidden, onOpenActivity, onOpenTransaction)
        // Bills have a card of their own just below, so they aren't listed here as well.
        val needs = remember(snapshot, asked) {
            app.leftover.domain.TodayNeeds.of(
                app.leftover.domain.TodayNeeds.Inputs(
                    ledger = ledger, bills = emptyList(), waiting = snapshot.pendingSms.size,
                    newMandates = snapshot.mandates.count { it.status == app.leftover.data.db.MandateStatus.NEW },
                    backupFailed = snapshot.settings.lastBackupError != null, hidden = hidden, askedBill = asked?.first?.id,
                ),
            )
        }
        NeedsYou(needs, snapshot.bills, newVersion, onOpenUpdates) { need ->
            when (need.kind) {
                app.leftover.domain.NeedKind.BACKUP_FAILED -> onOpenBackup()
                app.leftover.domain.NeedKind.REVIEW -> onOpenReview()
                app.leftover.domain.NeedKind.BILL -> onOpenBills()
                app.leftover.domain.NeedKind.OVER_PACE -> onOpenPlan()
                app.leftover.domain.NeedKind.MANDATES -> onOpenMandates()
                app.leftover.domain.NeedKind.OWED -> onOpenSplit()
            }
        }
        RecurringCard(snapshot, left, hidden, onOpenBills)
        GoalLines(snapshot, hidden, onOpenGoals, onOpenGoal)
        if (!noBalance) SafeTodayCard(safe, hidden, onOpenAfford)
        if (!noBalance) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            ActionTile("Can I afford this?", LeftoverIcons.Tag, "lavender", Modifier.weight(1f), onOpenAfford)
            ActionTile("Day by day", LeftoverIcons.Calendar, "mint", Modifier.weight(1f), onOpenTimeline)
        }
    }
    app.leftover.ui.activity.CycleSheet(pickingCycle, snapshot, cyclesBack, onPick = { cyclesBack = it; pickingCycle = false }, onDismiss = { pickingCycle = false })
}

@Composable
private fun Header(snapshot: Snapshot, onToggleHide: () -> Unit, onOpenProfile: () -> Unit, onOpenReminders: () -> Unit) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val name = snapshot.settings.name
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.tipSpot("profile").size(44.dp).clip(Radius.pill)
                .clickable(role = Role.Button, onClick = onOpenProfile).semantics { contentDescription = "Your profile" },
            contentAlignment = Alignment.Center,
        ) { app.leftover.ui.components.Avatar(snapshot.settings.name, snapshot.settings.profilePhoto, 44.dp, Type.title) }
        Column(Modifier.weight(1f)) {
            val greeting = UiFormat.greeting(LocalTime.now().hour)
            // No name yet: the greeting stands on its own.
            if (name.isNotBlank()) Text("$greeting,", style = Type.caption, color = c.muted)
            Text(name.ifBlank { "Good ${greeting.lowercase()}" }, style = Type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconTile(if (hidden) LeftoverIcons.EyeOff else LeftoverIcons.Eye, onToggleHide, if (hidden) "Show balances" else "Hide balances")
        val dueSoon = snapshot.bills.count { snapshot.ledger.billNextDue(it) <= snapshot.today.plusDays(2) }
        Box {
            IconTile(LeftoverIcons.Bell, onOpenReminders, if (dueSoon > 0) "Reminders, ${app.leftover.ui.UiFormat.count(dueSoon, "bill")} due soon" else "Reminders")
            if (dueSoon > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 10.dp).size(9.dp).clip(Radius.pill).background(c.ember))
        }
    }
}

/** A question or page worth one tap, on its own soft tint. */
@Composable
private fun ActionTile(label: String, icon: ImageVector, tint: String, modifier: Modifier, onClick: () -> Unit) {
    val c = Leftover.colors
    Row(
        modifier.fillMaxHeight().heightIn(min = 52.dp).clip(Radius.md).background(CategoryPalette.tile(tint, c.isDark)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = c.ink, modifier = Modifier.size(20.dp))
        Text(label, style = Type.captionBold, color = c.ink)
    }
}

/** How long the page takes to come up when the app opens. */
private const val ARRIVE_MS = 520

/** What the headline is about: this cycle, an earlier one or a single day, what went out, and the button that goes [back] to where you were. */
private data class Looking(val title: String, val spent: Long, val back: String?)

/** A day picked on the chart, and what went out on it. */
private data class PickedDay(val date: java.time.LocalDate, val spent: Long)

/** The headline: what went out, big, with its month to choose from and an arrow each way. A day picked on the chart takes the same room, so the chart stays under the finger. */
@Composable
private fun Headline(
    snapshot: Snapshot, cycle: app.leftover.domain.PayCycle, past: Boolean, hidden: Boolean, shown: Looking, earlier: Boolean,
    onEarlier: () -> Unit, onLater: () -> Unit, onChoose: () -> Unit, onBack: () -> Unit,
) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val before = ledger.totalSpent(cycle.previous(), upToDayOfCycle = if (past) null else cycle.dayOfCycle(snapshot.today))
    val now = ledger.totalSpent(cycle)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.weight(1f, fill = false).heightIn(min = 44.dp).clip(Radius.sm).clickable(role = Role.Button, onClickLabel = "Choose a month", onClick = onChoose),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(shown.title, style = Type.body, color = c.muted, modifier = Modifier.weight(1f, fill = false).travels(Travels.LABEL))
                Icon(LeftoverIcons.ChevronDown, null, tint = c.muted, modifier = Modifier.size(14.dp))
            }
            Row {
                app.leftover.ui.activity.CycleArrow("Earlier month", back = true, enabled = earlier, onClick = onEarlier)
                app.leftover.ui.activity.CycleArrow("Later month", back = false, enabled = past, onClick = onLater)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RollingAmount(shown.spent, hidden, Type.display48, Modifier.weight(1f), if (shown.back != null) c.ink else c.heroNumber)
            // The way back takes its place while you're looking at another day or month.
            if (shown.back == null) app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.TODAY, 72.dp)
            if (shown.back != null) Row(
                Modifier.height(44.dp).clip(Radius.pill).background(c.ink.copy(alpha = 0.07f)).clickable(role = Role.Button, onClick = ticking(onBack)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(shown.back, style = Type.captionBold, color = c.ink)
                Icon(LeftoverIcons.Close, null, tint = c.ink, modifier = Modifier.size(14.dp))
            }
        }
        // It's about the whole cycle, so it waits out of sight while a day is picked.
        if (before > 0 && !hidden) Text(
            "${if (now <= before) "↓" else "↑"} ${Money.format(kotlin.math.abs(before - now))} ${if (now <= before) "less" else "more"} than ${if (past) "the month before" else "last month by today"}",
            style = Type.small, color = c.muted, modifier = if (shown.back == "Whole month") Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics {} else Modifier,
        )
    }
}

private val pickedName = DateTimeFormatter.ofPattern("'Spent on' EEE, d MMM", java.util.Locale.ENGLISH)

/** Once the headline has scrolled away, a small copy stays at the top. */
@Composable
private fun PinnedAmount(shown: Looking, hidden: Boolean) {
    val c = Leftover.colors
    Text(shown.title, style = Type.small, color = c.muted, modifier = Modifier.travels(Travels.LABEL))
    Amount(shown.spent, hidden, Type.h2, Modifier.travels(Travels.NUMBER), color = if (shown.back != null) c.ink else c.heroNumber)
}

/** Lets a tap area reach [by] past its place on every side, so its rounded corners don't cut the words that line up with the page's edge. */
private fun Modifier.reaching(by: androidx.compose.ui.unit.Dp): Modifier = layout { measurable, limits ->
    val out = by.roundToPx()
    val placed = measurable.measure(limits.offset(out * 2, out * 2))
    layout((placed.width - out * 2).coerceAtLeast(0), (placed.height - out * 2).coerceAtLeast(0)) { placed.place(-out, -out) }
}

/** What came in, and what's left until payday. "How?" opens the sum behind it. */
@Composable
private fun CycleStats(snapshot: Snapshot, left: LeftToSpend, hidden: Boolean, noBalance: Boolean, showHow: Boolean, onHow: () -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HeroStat("Came in", snapshot.ledger.income(), hidden, plus = true, modifier = Modifier.weight(1f), emptyText = "Not logged yet")
        val over = left.left < 0
        val turn = animateFloatAsState(if (showHow) 180f else 0f, tween(Motion.ENTER_MS, easing = Motion.settle), label = "how")
        Column(
            Modifier.tipSpot("left").reaching(10.dp).clip(Radius.sm).clickable(enabled = !noBalance, role = Role.Button, onClick = onHow).padding(10.dp).heightIn(min = 48.dp),
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(if (over && !noBalance) "Over until payday" else "Left until payday", style = Type.caption, color = c.muted)
            if (noBalance) Text("Needs a balance", style = Type.captionBold, color = c.muted, modifier = Modifier.padding(top = 2.dp))
            else {
                Amount(kotlin.math.abs(left.left), hidden, Type.title, color = if (over) c.emberText else c.ink)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${UiFormat.count(left.daysUntilPayday, "day")} ·", style = Type.small, color = c.muted)
                    Text("How?", style = Type.smallBold, color = c.ink)
                    Icon(LeftoverIcons.ChevronDown, null, tint = c.ink, modifier = Modifier.size(12.dp).graphicsLayer { rotationZ = turn.value })
                }
            }
        }
    }
}

/** No balance yet, over until payday, or payday itself: what happened, and one way forward. */
@Composable
private fun StateCard(hero: app.leftover.domain.HeroState, onAction: () -> Unit) {
    val c = Leftover.colors
    Card(shape = Radius.lg, padding = PaddingValues(16.dp)) {
        if (hero.kind == app.leftover.domain.HeroKind.PAYDAY) Text(hero.title, style = Type.title, color = c.ink)
        Text(hero.line.orEmpty(), style = Type.caption, color = c.muted)
        hero.action?.let { label ->
            Text(
                label, style = Type.captionBold, color = c.onLime,
                modifier = Modifier.padding(top = 12.dp).clip(Radius.pill).background(c.lime).clickable(role = Role.Button, onClick = onAction).heightIn(min = 44.dp).wrapContentHeight().padding(horizontal = 18.dp),
            )
        }
    }
}

/** Everything you pay again and again, behind one card: the next few by picture, which is due first, and what's still to go out. */
@Composable
private fun RecurringCard(snapshot: Snapshot, left: LeftToSpend, hidden: Boolean, onOpen: () -> Unit) {
    val c = Leftover.colors
    val coming = remember(snapshot) { snapshot.bills.filter { !it.archived }.map { it to snapshot.ledger.billNextDue(it) }.sortedBy { it.second } }
    Card(shape = Radius.lg, padding = PaddingValues(16.dp), modifier = Modifier.clickable(role = Role.Button, onClick = onOpen)) {
        Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val ring = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(13.dp)).background(c.surface).padding(2.dp)
            Row(horizontalArrangement = Arrangement.spacedBy((-16).dp)) {
                if (coming.isEmpty()) listOf("Netflix", "Spotify", "Airtel").forEach { Box(ring) { app.leftover.ui.plan.BillPicture(it, "", 40.dp) } }
                else coming.take(3).forEach { (bill, _) -> Box(ring) { app.leftover.ui.plan.BillPicture(bill.name, bill.icon, 40.dp) } }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Recurring payments", style = Type.bodyExtra, color = c.ink)
                val next = coming.firstOrNull()
                Text(
                    if (next == null) "Leftover can ask on the day they're due"
                    else "${next.first.name} ${app.leftover.domain.TodayNeeds.whenDue(next.second, snapshot.today).replaceFirstChar { it.lowercase() }}" + if (left.billsTotal > 0) " · ${Money.display(left.billsTotal, hidden)} to go" else "",
                    style = Type.small, color = if (next != null && next.second < snapshot.today) c.emberText else c.muted,
                )
            }
            Icon(LeftoverIcons.Chevron, null, tint = c.subtle, modifier = Modifier.size(18.dp))
        }
    }
}

/** What you're saving for, each with how far along it is. */
@Composable
private fun GoalLines(snapshot: Snapshot, hidden: Boolean, onSeeAll: () -> Unit, onOpen: (Long) -> Unit) {
    val c = Leftover.colors
    Column {
        SectionHead("Goals", null, "See all", onSeeAll)
        if (snapshot.goals.isEmpty()) Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onSeeAll).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(44.dp).clip(Radius.sm).background(c.track), contentAlignment = Alignment.Center) { app.leftover.ui.components.EmojiText("🎯", 24.dp) }
            Column(Modifier.weight(1f)) {
                Text("Saving for something?", style = Type.bodyStrong, color = c.ink)
                Text("Put a little aside each payday", style = Type.small, color = c.muted)
            }
            Icon(LeftoverIcons.Chevron, null, tint = c.subtle, modifier = Modifier.size(16.dp))
        }
        snapshot.goals.take(2).forEachIndexed { i, goal ->
            if (i > 0) Divider()
            val progress = app.leftover.ui.plan.progressOf(snapshot, goal)
            Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(goal.id) }.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(goal.name, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${progress.percent}% of ${Money.display(goal.target, hidden)}", style = Type.captionBold, color = c.muted)
                }
                app.leftover.ui.components.ProgressBar(progress.percent / 100f, color = c.limeDeep, track = c.track)
            }
        }
    }
}

/** An earlier cycle's three numbers. What didn't get spent is only known when income was logged. */
@Composable
private fun PastStats(ledger: Ledger, cycle: app.leftover.domain.PayCycle, hidden: Boolean) {
    val came = remember(ledger, cycle) { ledger.income(cycle) }
    val spent = remember(ledger, cycle) { ledger.totalSpent(cycle) }
    Row(Modifier.fillMaxWidth()) {
        HeroStat("Came in", came, hidden, plus = true, modifier = Modifier.weight(1f), emptyText = "Not logged")
        HeroStat("A day", (spent / cycle.totalDays).let { it - it % 100 }, hidden, modifier = Modifier.weight(1f), align = Alignment.CenterHorizontally)
        HeroStat(if (spent > came) "Spent over that" else "Not spent", if (came == 0L) 0L else kotlin.math.abs(came - spent), hidden, modifier = Modifier.weight(1f), emptyText = if (came == 0L) "—" else null, align = Alignment.End)
    }
}

/** How the headline was worked out, opened from "How?". */
@Composable
private fun HowPanel(ledger: Ledger, left: LeftToSpend, hidden: Boolean, onOpenTimeline: () -> Unit, onOpenBreakdown: () -> Unit) {
    val c = Leftover.colors
    Card(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (left.inAccounts > 0) {
                SplitBar(left)
                Legend(c.muted)
            }
            BreakdownLine("In your accounts", left.inAccounts, false, hidden)
            BreakdownLine("Bills before payday", left.billsTotal, true, hidden)
            BreakdownLine("Card dues", left.cardDuesTotal, true, hidden)
            BreakdownLine("Set aside for goals", left.goalsTotal, true, hidden)
            RunwayPill(ledger.runway)
            Text(
                "Day by day until payday →", style = Type.captionBold, color = c.ink,
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenTimeline).padding(vertical = 8.dp),
            )
            Text(
                "See full breakdown →", style = Type.captionBold, color = c.ink,
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenBreakdown).padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun HeroStat(label: String, amount: Long, hidden: Boolean, modifier: Modifier = Modifier, plus: Boolean = false, minus: Boolean = false, emptyText: String? = null, align: Alignment.Horizontal = Alignment.Start) {
    val c = Leftover.colors
    Column(modifier, horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = Type.caption, color = c.muted)
        // Income that hasn't been logged isn't "+₹0": say so.
        if (amount == 0L && emptyText != null) { Text(emptyText, style = Type.captionBold, color = c.muted, maxLines = 1, modifier = Modifier.padding(top = 2.dp)); return@Column }
        Text(
            if (hidden) Money.HIDDEN else (if (plus) "+" else if (minus) "−" else "") + Money.format(amount),
            style = Type.title, color = if (plus) c.positive else c.ink, maxLines = 1,
        )
    }
}

/** How long a paid bill's stamp stays before the card goes. */
private const val STAMP_MS = 1100L

/** On the day a bill is due (and after), one question instead of a trip to the bills page. */
@Composable
private fun DidYouPay(bill: app.leftover.data.db.BillEntity, due: java.time.LocalDate, today: java.time.LocalDate, hidden: Boolean, open: Boolean, paid: Boolean, onPaid: () -> Unit, onNotYet: () -> Unit) {
    val c = Leftover.colors
    val haptics = app.leftover.ui.theme.rememberHaptics()
    Card(shape = Radius.lg, padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            app.leftover.ui.plan.BillPicture(bill.name, bill.icon, 44.dp)
            Column(Modifier.weight(1f)) {
                Text("Did you pay ${bill.name}?", style = Type.bodyExtra, color = c.ink)
                Text(if (due == today) "Due today" else "Was due ${UiFormat.dayMonth(due)}", style = Type.small, color = if (due == today) c.muted else c.emberText)
            }
            Box(contentAlignment = Alignment.Center) {
                Amount(bill.amount, hidden, Type.title, color = c.ink)
                if (paid) Text(
                    "PAID", style = Type.captionBold, color = c.positive, maxLines = 1, softWrap = false,
                    modifier = Modifier.land().rotate(-9f).background(c.surface, Radius.xs).border(2.dp, c.positive, Radius.xs).padding(horizontal = 10.dp, vertical = 5.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            app.leftover.ui.components.LButton("Yes, paid", { haptics.play(app.leftover.ui.theme.Buzz.DONE); onPaid() }, enabled = open, modifier = Modifier.weight(1f), height = 44.dp, icon = LeftoverIcons.Check)
            app.leftover.ui.components.LButton("Not yet", onNotYet, enabled = open, modifier = Modifier.weight(1f), kind = app.leftover.ui.components.ButtonKind.Outline, height = 44.dp)
        }
    }
}

/** The daily target: a ring of how much of today's safe amount is used, and what tomorrow looks like. */
@Composable
private fun SafeTodayCard(safe: SafeToday, hidden: Boolean, onOpenAfford: () -> Unit) {
    val c = Leftover.colors
    val ringColor = if (safe.over || safe.leftNow <= 0) c.ember else c.limeDeep
    // The ring sweeps to its new size when you spend; with "Remove animations" on it just changes.
    val sweep by androidx.compose.animation.core.animateFloatAsState(
        if (safe.over || safe.leftNow <= 0) 1f else 1f - safe.fraction,
        androidx.compose.animation.core.tween(app.leftover.ui.theme.Motion.durationMs(app.leftover.ui.theme.rememberReduceMotion())), label = "safe-ring",
    )
    val track = c.track
    val copy = SafeTodayCopy.of(safe, hidden)
    val description = "${copy.title}. ${copy.amount} ${copy.of}. ${copy.line}"
    Card(shape = Radius.lg, padding = PaddingValues(16.dp), modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Can I afford something?", onClick = onOpenAfford)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
            Canvas(Modifier.size(56.dp)) {
                val stroke = 7.dp.toPx()
                val inset = stroke / 2
                drawArc(track, 0f, 360f, false, topLeft = Offset(inset, inset), size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                val remaining = sweep
                if (remaining > 0f) drawArc(ringColor, -90f, 360f * remaining, false, topLeft = Offset(inset, inset), size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(copy.title, style = Type.captionBold, color = c.muted)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(copy.amount, style = Type.h2, color = if (copy.warning) c.emberText else c.ink)
                    if (copy.of.isNotEmpty()) Text("  ${copy.of}", style = Type.caption, color = c.muted, modifier = Modifier.padding(bottom = 2.dp))
                }
                Text(copy.line, style = Type.small, color = c.muted)
            }
            Icon(LeftoverIcons.Chevron, null, tint = c.subtle, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun WarningLine(text: String, onOpen: () -> Unit) {
    val c = Leftover.colors
    Card(shape = Radius.lg, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), modifier = Modifier.clickable(role = Role.Button, onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(Radius.pill).background(c.hero), contentAlignment = Alignment.Center) {
                Icon(LeftoverIcons.Info, null, tint = c.heroNumber, modifier = Modifier.size(18.dp))
            }
            Text(text, style = Type.captionBold, color = c.ink, modifier = Modifier.weight(1f))
            Icon(LeftoverIcons.Chevron, null, tint = c.subtle, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SectionHead(title: String, extra: String?, action: String, onAction: () -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = Type.title, color = c.ink)
            if (extra != null) Text("  · $extra", style = Type.captionBold, color = c.muted, modifier = Modifier.padding(bottom = 2.dp))
        }
        Text(action, style = Type.captionBold, color = c.muted, modifier = Modifier.clip(Radius.sm).clickable(role = Role.Button, onClick = onAction).padding(start = 8.dp, top = 8.dp, bottom = 8.dp))
    }
}

/** Where the money went this cycle, as swipeable tiles with each category's share of its limit. */
@Composable
private fun CategoryTiles(snapshot: Snapshot, hidden: Boolean, onOpen: () -> Unit) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val cats = remember(ledger) {
        ledger.categories.filter { it.kind == app.leftover.data.db.CategoryKind.EXPENSE && !it.hidden }
            .map { it to ledger.spent(it.id).coerceAtLeast(0) }.filter { it.second > 0 }.sortedByDescending { it.second }.take(6)
    }
    if (cats.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHead("Spending by category", null, "See all", onOpen)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 4.dp), modifier = Modifier.padding(vertical = 2.dp)) {
            items(cats, key = { it.first.id }) { (cat, spent) ->
                val palette = CategoryPalette.of(cat.color)
                val limit = cat.budgetLimit
                Card(shape = Radius.lg, padding = PaddingValues(12.dp), modifier = Modifier.width(118.dp).clickable(role = Role.Button, onClick = onOpen)) {
                    Box(Modifier.fillMaxWidth().height(54.dp).clip(Radius.md).background(c.track), contentAlignment = Alignment.Center) {
                        app.leftover.ui.components.Emoji(cat.icon, 26.dp, cat.name)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(cat.name, style = Type.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Money.display(spent, hidden), style = Type.bodyExtra, color = c.ink, maxLines = 1)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(Radius.pill).background(c.track)) {
                        val share = if (limit != null && limit > 0) (spent.toFloat() / limit).coerceIn(0.03f, 1f) else 0f
                        if (share > 0f) Box(Modifier.fillMaxWidth(share).height(5.dp).clip(Radius.pill).background(if (limit != null && spent > limit) c.ember else palette))
                    }
                }
            }
        }
    }
}

/** Bills in the next 7 days as cards, with their total. They're already set aside in Left until payday. */
@Composable
private fun NextBills(snapshot: Snapshot, hidden: Boolean, onOpenBills: () -> Unit) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val upcoming = remember(ledger) {
        snapshot.bills.filter { !it.archived }.map { it to ledger.billNextDue(it) }
            .filter { !it.second.isAfter(snapshot.today.plusDays(7)) }.sortedBy { it.second }
    }
    if (upcoming.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHead("Next 7 days", Money.display(upcoming.sumOf { it.first.amount }, hidden), "All bills", onOpenBills)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 4.dp), modifier = Modifier.padding(vertical = 2.dp)) {
            items(upcoming, key = { it.first.id }) { (bill, due) ->
                val soon = !due.isAfter(snapshot.today.plusDays(1))
                Card(shape = Radius.lg, padding = PaddingValues(14.dp), modifier = Modifier.width(128.dp).clickable(role = Role.Button, onClick = onOpenBills)) {
                    Text(
                        UiFormat.shortDay(due, snapshot.today), style = Type.smallBold, color = if (soon) c.emberText else c.ink,
                        modifier = Modifier.clip(Radius.pill).background(if (soon) c.emberBg else c.surfaceAlt).padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(bill.name, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Amount(bill.amount, hidden, Type.title, color = c.ink)
                }
            }
        }
    }
}

/** One calm line about whether the money lasts at the recent pace. It says nothing until there are a few days of history. */
@Composable
private fun RunwayPill(runway: Runway) {
    val c = Leftover.colors
    val (text, tight) = when (runway.status) {
        RunwayStatus.NOT_ENOUGH_DATA -> return
        RunwayStatus.REACHES_PAYDAY -> "At your recent pace, this lasts until payday" to false
        RunwayStatus.RUNS_OUT -> "At your recent pace, this runs out ${runway.runsOutOn?.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM"))}" to true
    }
    Text(
        text, style = Type.smallBold, color = if (tight) c.emberText else c.ink,
        modifier = Modifier.clip(Radius.pill).background(if (tight) c.emberBg else c.ink.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun BreakdownLine(label: String, amount: Long, minus: Boolean, hidden: Boolean) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = Type.body, color = c.muted)
        Row {
            if (minus && !hidden && amount != 0L) Text("−", style = Type.bodyStrong, color = c.ink)
            Amount(amount, hidden, Type.bodyStrong, color = c.ink)
        }
    }
}

@Composable
private fun SplitBar(left: LeftToSpend) {
    val c = Leftover.colors
    val colors = c.shades + c.lime
    val slices = left.slices()
    Row(Modifier.fillMaxWidth().height(10.dp).clip(Radius.pill), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        slices.forEachIndexed { index, share ->
            if (share > 0f) Box(Modifier.weight(share).height(10.dp).background(colors[index]))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(textColor: Color) {
    val c = Leftover.colors
    val entries = listOf("Bills", "Card due", "Goals", "Left to spend").zip(c.shades + c.lime)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        entries.forEach { (name, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(Radius.xs).background(color))
                Text(name, style = Type.small, color = textColor)
            }
        }
    }
}

/** The five biggest spends of an earlier cycle, by your own share. */
@Composable
private fun BiggestSpends(snapshot: Snapshot, cycle: app.leftover.domain.PayCycle, hidden: Boolean, onOpen: (Long) -> Unit) {
    val top = remember(snapshot.transactions, cycle) {
        snapshot.transactions.filter { it.type == TxType.EXPENSE && !it.excludeFromBudgets && cycle.contains(UiFormat.date(it)) }.sortedByDescending { it.amount - it.splitOthers }.take(5)
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Biggest spends", style = Type.title, color = Leftover.colors.ink, modifier = Modifier.padding(bottom = 6.dp))
        if (top.isEmpty()) app.leftover.ui.components.SceneHint(app.leftover.domain.Scene.QUIET_CYCLE, "Nothing was spent in this one.")
        top.forEachIndexed { index, tx ->
            if (index > 0) Divider(Modifier.padding(start = 52.dp))
            Box(Modifier.bleed()) { TransactionRow(tx, snapshot.ledger, hidden, inset = 20.dp) { onOpen(tx.id) } }
        }
    }
}

/** What was saved on the day picked on the chart. */
@Composable
private fun DayEntries(snapshot: Snapshot, date: java.time.LocalDate, hidden: Boolean, onSeeAll: () -> Unit, onOpen: (Long) -> Unit) {
    val c = Leftover.colors
    val entries = remember(snapshot.transactions, date) { snapshot.transactions.filter { UiFormat.date(it) == date } }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHead(UiFormat.dayMonth(date), if (entries.isEmpty()) null else UiFormat.count(entries.size, "entry", "entries"), "See all", onSeeAll)
        if (entries.isEmpty()) Text("Nothing saved on this day", style = Type.body, color = c.muted, modifier = Modifier.padding(vertical = 8.dp))
        entries.forEachIndexed { index, tx ->
            if (index > 0) Divider(Modifier.padding(start = 52.dp))
            Box(Modifier.bleed()) { TransactionRow(tx, snapshot.ledger, hidden, inset = 20.dp, day = false) { onOpen(tx.id) } }
        }
    }
}

@Composable
private fun Recent(snapshot: Snapshot, hidden: Boolean, onSeeAll: () -> Unit, onOpen: (Long) -> Unit) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Recent entries", style = Type.title, color = c.ink)
            Text("See all", style = Type.captionBold, color = c.muted, modifier = Modifier.clickable(role = Role.Button, onClick = onSeeAll).padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
        }
        Column {
            val recent = snapshot.transactions.take(5)
            if (recent.isEmpty()) {
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    app.leftover.ui.components.EmptyBuddy(app.leftover.domain.Mood.HAPPY, 88.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("No spending yet", style = Type.bodyStrong, color = c.ink)
                        Text("Tap + to add your first one — it takes 5 seconds.", style = Type.caption, color = c.muted)
                    }
                }
            }
            recent.forEachIndexed { index, tx ->
                if (index > 0) Divider(Modifier.padding(start = 52.dp))
                Box(Modifier.bleed()) { TransactionRow(tx, ledger, hidden, inset = 20.dp) { onOpen(tx.id) } }
            }
        }
    }
}

@Composable
fun TransactionRow(tx: TransactionEntity, ledger: Ledger, hidden: Boolean, inset: androidx.compose.ui.unit.Dp = 16.dp, day: Boolean = true, onClick: () -> Unit) {
    val c = Leftover.colors
    val signed = UiFormat.signed(tx)
    val color = when {
        tx.type == TxType.TRANSFER -> c.muted
        signed > 0 -> c.positive
        else -> c.ink
    }
    ListRow(
        inset = inset,
        onClick = onClick,
        leading = { EntryTile(UiFormat.title(tx, ledger), UiFormat.iconKey(tx, ledger), UiFormat.colorKey(tx, ledger), note = tx.note) },
        title = UiFormat.title(tx, ledger),
        // Under a day's own heading the day isn't said again. Further back, the day says more than the time.
        subtitle = listOfNotNull(
            UiFormat.subtitle(tx, ledger).ifBlank { null },
            UiFormat.clock(tx.occurredAt).takeIf { app.leftover.domain.EntryTime.known(tx) && (!day || UiFormat.date(tx) == ledger.today) }.let { clock ->
                if (!day) clock else listOfNotNull(UiFormat.pastDay(UiFormat.date(tx), ledger.today), clock).joinToString(", ")
            },
        ).joinToString(" · "),
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                Amount(signed, hidden, Type.bodyExtra, color = color, signed = tx.type != TxType.TRANSFER)
                UiFormat.tag(tx, ledger)?.let { Text(it, style = Type.small, color = c.muted) }
            }
        },
    )
}

/** The few things that want a tap today, on one card. A filled tile is waiting on you; nothing shows when all is clear. */
@Composable
private fun NeedsYou(needs: List<app.leftover.domain.Need>, bills: List<app.leftover.data.db.BillEntity>, newVersion: String?, onUpdate: () -> Unit, onOpen: (app.leftover.domain.Need) -> Unit) {
    if (needs.isEmpty() && newVersion == null) return
    val c = Leftover.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Needs you", style = Type.title, color = c.ink)
        Column {
        needs.forEachIndexed { i, need ->
            if (i > 0) Divider(Modifier.padding(start = 52.dp))
            val bill = if (need.kind == NeedKind.BILL) bills.firstOrNull { it.name == need.label } else null
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button) { onOpen(need) }.semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (need.kind == NeedKind.BILL) app.leftover.ui.plan.BillPicture(need.label, bill?.icon ?: "receipt", 40.dp)
                else Box(Modifier.size(40.dp).clip(Radius.sm).background(if (need.highlighted) c.lime else c.track), contentAlignment = Alignment.Center) {
                    Icon(needIcon(need.kind), null, tint = if (need.highlighted) c.onLime else c.ink, modifier = Modifier.size(20.dp))
                }
                Text(need.label, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(need.headline, style = Type.captionBold, color = if (need.kind == NeedKind.OVER_PACE || need.headline == "Overdue") c.emberText else c.muted, maxLines = 1)
                Icon(LeftoverIcons.Chevron, null, tint = c.subtle, modifier = Modifier.size(16.dp))
            }
        }
        if (newVersion != null) {
            if (needs.isNotEmpty()) Divider(Modifier.padding(start = 52.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onUpdate).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(40.dp).clip(Radius.sm).background(c.lime), contentAlignment = Alignment.Center) { Icon(LeftoverIcons.Download, null, tint = c.onLime, modifier = Modifier.size(20.dp)) }
                Text("Leftover $newVersion is out", style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("Update", style = Type.captionBold, color = c.muted, maxLines = 1)
                Icon(LeftoverIcons.Chevron, null, tint = c.subtle, modifier = Modifier.size(16.dp))
            }
        }
        }
    }
}

private fun needIcon(kind: NeedKind): ImageVector = when (kind) {
    NeedKind.BACKUP_FAILED -> LeftoverIcons.Shield
    NeedKind.REVIEW -> LeftoverIcons.Message
    NeedKind.BILL -> LeftoverIcons.Receipt
    NeedKind.OVER_PACE -> LeftoverIcons.Pie
    NeedKind.MANDATES -> LeftoverIcons.Repeat
    NeedKind.OWED -> LeftoverIcons.People
}
