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
    onOpenRecap: () -> Unit = {},
    onOpenSplit: () -> Unit = {},
    onOpenPlan: () -> Unit = onOpenBills,
    onOpenReminders: () -> Unit = {},
    onOpenSms: () -> Unit = {},
    onBillPaid: (app.leftover.data.db.BillEntity, java.time.LocalDate) -> Unit = { _, _ -> },
) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val hidden = snapshot.settings.hideBalances
    val left = ledger.leftToSpend
    val safe = remember(ledger) { SafeToday.of(ledger) }
    var showHow by rememberSaveable { mutableStateOf(false) }

    val noBalance = snapshot.accounts.none { it.includeInLeft && it.type != app.leftover.data.db.AccountType.CARD }
    val hero = remember(ledger, hidden) { app.leftover.domain.HeroState.of(ledger, snapshot.settings.usualIncome, hidden) }
    val scroll = rememberScrollState()
    val arrive = rememberGrow(ARRIVE_MS, easing = Motion.settle)

    // 0 is the cycle you're in; higher numbers are the ones before it, shown on the chart and in the headline.
    var cyclesBack by rememberSaveable(snapshot.cycle.start.toString()) { mutableStateOf(0) }
    var pickingCycle by rememberSaveable { mutableStateOf(false) }
    val cycle = remember(snapshot.cycle, snapshot.settings.paydayDay, cyclesBack) { app.leftover.domain.CyclePages.of(snapshot.cycle, snapshot.settings.paydayDay, cyclesBack) }
    val past = cyclesBack > 0 && !noBalance
    val pace = remember(ledger, cycle, past) { if (past) SpendingPace.of(ledger, cycle) else SpendingPace.of(ledger) }
    // A day picked by dragging along the chart: its spending takes the headline's place, and its entries come first.
    var dragged by rememberSaveable(cycle.start.toString()) { mutableStateOf<Int?>(null) }
    val picked = dragged?.takeIf { !hidden && !noBalance && it < pace.day }
    val pickedDay = picked?.let { PickedDay(cycle.start.plusDays(it.toLong()), pace.daily[it]) }
    val shown = pickedDay?.let { Looking(pickedName.format(it.date), it.spent, "Whole cycle") }
        ?: if (past) Looking("Spent ${UiFormat.cycle(cycle)}", ledger.totalSpent(cycle), "This cycle") else null
    androidx.activity.compose.BackHandler(enabled = shown != null) { if (dragged != null) dragged = null else cyclesBack = 0 }

    app.leftover.ui.components.InkPage(
        pinned = { PinnedAmount(hero, left, hidden, shown) }, refresh = cyclesBack, scroll = scroll, peek = true, end = "That's all for today",
        // The rest comes up a little after the headline.
        sheet = Modifier.graphicsLayer { translationY = (1f - arrive.value) * 56.dp.toPx() },
        head = {
            Header(snapshot, onToggleHide, onOpenProfile, onOpenReminders)
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Headline(
                    snapshot, left, hidden, showHow, onToggleHow = { showHow = !showHow }, hero = hero, day = shown, cycle = cycle, onWholeCycle = { if (dragged != null) dragged = null else cyclesBack = 0 },
                    onHeroAction = {
                        when (hero.kind) {
                            app.leftover.domain.HeroKind.NO_BALANCE -> onAddBalance()
                            app.leftover.domain.HeroKind.OVER -> onOpenTimeline()
                            app.leftover.domain.HeroKind.PAYDAY -> onOpenRecap()
                            app.leftover.domain.HeroKind.NORMAL -> Unit
                        }
                    },
                )
                if (!noBalance) Column {
                    val first = remember(snapshot.transactions) { snapshot.transactions.minOfOrNull { UiFormat.date(it) } }
                    CyclePicker(cycle, past, earlier = first != null && first < cycle.start, onEarlier = { cyclesBack++ }, onLater = { cyclesBack-- }, onChoose = { pickingCycle = true })
                    // Each cycle's bars grow in afresh.
                    androidx.compose.runtime.key(cyclesBack) { DailyBars(pace, cycle, hidden, onOpenInsights, picked = picked, over = past, onPick = { dragged = it }) }
                }
            }
        },
    ) {
        if (past) PastStats(ledger, cycle, hidden) else if (!noBalance) CycleStats(snapshot, left, hidden)
        if (pickedDay != null) DayEntries(snapshot, pickedDay.date, hidden, onOpenActivity, onOpenTransaction)
        else if (past) BiggestSpends(snapshot, cycle, hidden, onOpenTransaction)
        // What's safe today, and what needs you, belong to the cycle you're in.
        if (past) return@InkPage
        AnimatedVisibility(
            showHow, enter = fadeIn(tween(Motion.ENTER_MS)) + expandVertically(tween(Motion.ENTER_MS, easing = Motion.settle)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(Motion.ENTER_MS, easing = Motion.settle)),
        ) {
            HowPanel(ledger, left, hidden, onOpenTimeline, onOpenBreakdown)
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
        if (!noBalance || showing.currentState || showing.targetState) Column {
            if (!noBalance) SafeTodayCard(safe, hidden, onOpenAfford)
            AnimatedVisibility(
                showing, enter = fadeIn(tween(Motion.ENTER_MS)) + expandVertically(tween(Motion.ENTER_MS, easing = Motion.settle), clip = false),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(Motion.ENTER_MS, easing = Motion.settle), clip = false),
            ) {
                (question ?: last)?.let { (bill, due) ->
                    key(bill.id, due) {
                        Box(Modifier.padding(top = if (noBalance) 0.dp else 18.dp).rise()) {
                            DidYouPay(bill, due, snapshot.today, hidden, open = question != null && stamped == null, paid = stamped != null || (question == null && lastPaid == bill.id to due), onPaid = { if (stamped == null) { lastPaid = bill.id to due; stamped = bill to due; onBillPaid(bill, due) } }, onNotYet = { notYet = notYet + bill.id })
                        }
                    }
                }
            }
        }
        val needs = remember(snapshot, asked) {
            app.leftover.domain.TodayNeeds.of(
                app.leftover.domain.TodayNeeds.Inputs(
                    ledger = ledger, bills = snapshot.bills, pendingTexts = snapshot.pendingSms.size,
                    newMandates = snapshot.mandates.count { it.status == app.leftover.data.db.MandateStatus.NEW },
                    catchUpSince = snapshot.settings.smsCatchUpSince.takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() },
                    backupFailed = snapshot.settings.lastBackupError != null, hidden = hidden, askedBill = asked?.first?.id,
                ),
            )
        }
        NeedsYou(needs, snapshot.bills) { need ->
            when (need.kind) {
                app.leftover.domain.NeedKind.BACKUP_FAILED -> onOpenBackup()
                app.leftover.domain.NeedKind.REVIEW -> onOpenReview()
                app.leftover.domain.NeedKind.BILL -> onOpenBills()
                app.leftover.domain.NeedKind.OVER_PACE -> onOpenPlan()
                app.leftover.domain.NeedKind.CATCH_UP, app.leftover.domain.NeedKind.MANDATES -> onOpenSms()
                app.leftover.domain.NeedKind.OWED -> onOpenSplit()
            }
        }
        if (pickedDay == null) Recent(snapshot, hidden, onOpenActivity, onOpenTransaction)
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

/** What the headline shows in place of what's left: a day or an earlier cycle, what went out, and the button that goes [back]. */
private data class Looking(val title: String, val spent: Long, val back: String)

/** Which cycle the chart is about, with a list to choose from and an arrow each way. */
@Composable
private fun CyclePicker(cycle: app.leftover.domain.PayCycle, past: Boolean, earlier: Boolean, onEarlier: () -> Unit, onLater: () -> Unit, onChoose: () -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.heightIn(min = 44.dp).clip(Radius.sm).clickable(role = Role.Button, onClickLabel = "Choose a month", onClick = onChoose),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(if (past) UiFormat.cycle(cycle).removePrefix("in ") else "This cycle", style = Type.captionBold, color = c.ink)
            Icon(LeftoverIcons.ChevronDown, null, tint = c.muted, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.weight(1f))
        app.leftover.ui.activity.CycleArrow("Earlier cycle", back = true, enabled = earlier, onClick = onEarlier)
        app.leftover.ui.activity.CycleArrow("Later cycle", back = false, enabled = past, onClick = onLater)
    }
}

/** A day picked on the chart, and what went out on it. */
private data class PickedDay(val date: java.time.LocalDate, val spent: Long)

/** The headline: what's left, big, on the page's ink card. While a [day] is picked it's that day instead, in the same room, so the chart stays under the finger. */
@Composable
private fun Headline(snapshot: Snapshot, left: LeftToSpend, hidden: Boolean, showHow: Boolean, onToggleHow: () -> Unit, hero: app.leftover.domain.HeroState, day: Looking?, cycle: app.leftover.domain.PayCycle, onWholeCycle: () -> Unit, onHeroAction: () -> Unit) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val past = cycle != snapshot.cycle
    val spentNow = ledger.totalSpent(cycle)
    val spentBefore = ledger.totalSpent(cycle.previous(), upToDayOfCycle = if (past) null else cycle.dayOfCycle(snapshot.today))
    val over = hero.kind == app.leftover.domain.HeroKind.OVER
    Column(Modifier.tipSpot("left").fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(day?.title ?: hero.title, style = Type.body, color = c.muted, modifier = Modifier.travels(Travels.LABEL))
            if (!past) Text("${left.daysUntilPayday} ${if (left.daysUntilPayday == 1) "day" else "days"} · ${UiFormat.dayMonth(snapshot.cycle.nextPayday)}", style = Type.caption, color = c.muted)
        }
        if (hero.kind != app.leftover.domain.HeroKind.NO_BALANCE) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Over until payday shows by how much, in the warm colour; the title already says it's over.
            RollingAmount(day?.spent ?: if (over) -left.left else left.left, hidden, Type.display48, Modifier.weight(1f), if (day != null) c.ink else if (over) c.emberText else c.heroNumber)
            val turn = animateFloatAsState(if (showHow) 180f else 0f, tween(Motion.ENTER_MS, easing = Motion.settle), label = "how")
            Row(
                Modifier.height(44.dp).clip(Radius.pill).background(c.ink.copy(alpha = 0.07f)).clickable(role = Role.Button, onClick = if (day != null) ticking(onWholeCycle) else onToggleHow).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(day?.back ?: "How?", style = Type.captionBold, color = c.ink)
                if (day != null) Icon(LeftoverIcons.Close, null, tint = c.ink, modifier = Modifier.size(14.dp))
                else Icon(LeftoverIcons.ChevronDown, null, tint = c.ink, modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = turn.value })
            }
        }
        // These are about the whole cycle, so they wait out of sight while a day is picked.
        val waits = if (day != null) Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics {} else Modifier
        hero.line?.let { Text(it, style = Type.caption, color = c.muted, modifier = waits) }
        hero.action?.let { label ->
            Text(
                label, style = Type.captionBold, color = c.onLime,
                modifier = waits.padding(top = 4.dp).clip(Radius.pill).background(c.lime).clickable(enabled = day == null, role = Role.Button, onClick = onHeroAction).heightIn(min = 44.dp).wrapContentHeight().padding(horizontal = 18.dp),
            )
        }
        if (spentBefore > 0 && !hidden) {
            val less = spentNow <= spentBefore
            Text(
                "${if (less) "↓" else "↑"} ${Money.format(kotlin.math.abs(spentBefore - spentNow))} ${if (less) "less" else "more"} spent than ${if (past) "the cycle before" else "last cycle by today"}",
                style = Type.small, color = c.muted, modifier = if (past && day?.back == "This cycle") Modifier else waits,
            )
        }
    }
}

private val pickedName = DateTimeFormatter.ofPattern("'Spent on' EEE, d MMM", java.util.Locale.ENGLISH)

/** Once the headline has scrolled away, a small copy stays at the top. */
@Composable
private fun PinnedAmount(hero: app.leftover.domain.HeroState, left: LeftToSpend, hidden: Boolean, day: Looking?) {
    val c = Leftover.colors
    val over = hero.kind == app.leftover.domain.HeroKind.OVER
    if (day != null) {
        Text(day.title, style = Type.small, color = c.muted, modifier = Modifier.travels(Travels.LABEL))
        Amount(day.spent, hidden, Type.h2, Modifier.travels(Travels.NUMBER), color = c.ink)
        return
    }
    Text(hero.title, style = Type.small, color = c.muted, modifier = Modifier.travels(Travels.LABEL))
    if (hero.kind != app.leftover.domain.HeroKind.NO_BALANCE) Amount(if (over) -left.left else left.left, hidden, Type.h2, Modifier.travels(Travels.NUMBER), color = if (over) c.emberText else c.heroNumber)
}

@Composable
private fun CycleStats(snapshot: Snapshot, left: LeftToSpend, hidden: Boolean) {
    val ledger = snapshot.ledger
    Row(Modifier.fillMaxWidth()) {
        HeroStat("Came in", ledger.income(), hidden, plus = true, modifier = Modifier.weight(1f), emptyText = "Not logged yet")
        HeroStat("Spent", ledger.totalSpent(snapshot.cycle), hidden, minus = true, modifier = Modifier.weight(1f), align = Alignment.CenterHorizontally)
        HeroStat("For goals", left.goalsTotal, hidden, modifier = Modifier.weight(1f), align = Alignment.End)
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
        Text(action, style = Type.captionBold, color = c.muted, modifier = Modifier.clip(Radius.sm).clickable(role = Role.Button, onClick = onAction).padding(8.dp))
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
        if (top.isEmpty()) app.leftover.ui.components.SceneHint(app.leftover.domain.Scene.QUIET_CYCLE, "Nothing was spent in this cycle.")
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
            Text("Recent", style = Type.title, color = c.ink)
            Text("See all", style = Type.captionBold, color = c.muted, modifier = Modifier.clickable(role = Role.Button, onClick = onSeeAll).padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
        }
        Column {
            val recent = snapshot.transactions.take(4)
            if (recent.isEmpty()) {
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    app.leftover.ui.components.EmptyBuddy(app.leftover.domain.Mood.HAPPY, 104.dp)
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
        // Under a day's own heading the day isn't said again.
        subtitle = listOfNotNull(UiFormat.subtitle(tx, ledger).ifBlank { null }, UiFormat.pastDay(UiFormat.date(tx), ledger.today).takeIf { day }).joinToString(" · "),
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
private fun NeedsYou(needs: List<app.leftover.domain.Need>, bills: List<app.leftover.data.db.BillEntity>, onOpen: (app.leftover.domain.Need) -> Unit) {
    if (needs.isEmpty()) return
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
        }
    }
}

private fun needIcon(kind: NeedKind): ImageVector = when (kind) {
    NeedKind.BACKUP_FAILED -> LeftoverIcons.Shield
    NeedKind.REVIEW, NeedKind.CATCH_UP -> LeftoverIcons.Message
    NeedKind.BILL -> LeftoverIcons.Receipt
    NeedKind.OVER_PACE -> LeftoverIcons.Pie
    NeedKind.MANDATES -> LeftoverIcons.Repeat
    NeedKind.OWED -> LeftoverIcons.People
}
