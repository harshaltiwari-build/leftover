package app.leftover.ui.plan

import app.leftover.domain.EmiSchedule
import app.leftover.domain.Scene
import app.leftover.domain.BillCalendar
import app.leftover.ui.components.ProgressBar
import app.leftover.data.db.canSpend
import app.leftover.ui.components.RollingAmount
import app.leftover.ui.components.BrandTile
import app.leftover.domain.Brands
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import app.leftover.notify.OneShotReminders
import app.leftover.ui.components.rememberNotificationGate
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import app.leftover.ui.components.TileGrid
import app.leftover.ui.components.TintedIcon
import app.leftover.ui.components.TitledPage
import app.leftover.ui.components.HeroForm
import app.leftover.ui.components.SearchPill
import app.leftover.ui.components.PageFooter
import app.leftover.ui.components.IconTile
import app.leftover.ui.components.GridTile
import app.leftover.domain.BillIdea
import app.leftover.domain.BillDrafts
import app.leftover.domain.BillCatalog
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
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
import app.leftover.data.LeftoverRepository
import app.leftover.data.Snapshot
import app.leftover.data.db.AccountType
import app.leftover.data.db.BillEntity
import app.leftover.domain.Money
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.LocalDate

@Composable
fun BillsScreen(
    snapshot: Snapshot, onSelectTab: (String) -> Unit, onAddBill: (String?) -> Unit, onMarkPaid: (BillEntity, LocalDate) -> Unit,
    onOpenEmi: (Long) -> Unit, onAddEmi: () -> Unit, onMarkEmiPaid: (app.leftover.data.db.EmiEntity, LocalDate) -> Unit,
    onKeepSubscription: (Long) -> Unit, onOpenBill: (Long) -> Unit,
) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val hidden = snapshot.settings.hideBalances
    var tab by rememberSaveable { mutableStateOf("Upcoming") }
    val upcoming = snapshot.bills.map { it to ledger.billNextDue(it) }.sortedBy { it.second }
    val beforePayday = upcoming.filter { !it.second.isAfter(snapshot.cycle.nextPayday) }
    val emisBeforePayday = EmiSchedule.dueBy(snapshot.emis, snapshot.today, snapshot.cycle.nextPayday)
    val payments = beforePayday.size + emisBeforePayday.size
    val subscriptions = snapshot.bills.filter { it.isSubscription }
    val monthly = subscriptions.sumOf { it.amount }

    if (snapshot.bills.isEmpty() && snapshot.emis.isEmpty()) {
        androidx.activity.compose.BackHandler { onSelectTab(Routes.PLAN) }
        TitledPage(
            "What do you pay for, month after month?", { onSelectTab(Routes.PLAN) }, "Tap one. Leftover reminds you before it's due, and keeps the money aside.", label = "Recurring", spacing = 26.dp,
        ) {
            BillGrid(BillCatalog.popular) { onAddBill(it.name) }
            LButton("See all, or add your own", { onAddBill(null) }, kind = ButtonKind.Outline)
        }
        return
    }

    PlanScaffold(current = Routes.BILLS, onSelectTab = onSelectTab, action = { IconTile(LeftoverIcons.Plus, { onAddBill(null) }, "Add a bill", filled = true) }, headline = {
        val c = Leftover.colors
        Text("Before payday", style = Type.body, color = c.muted)
        RollingAmount(beforePayday.sumOf { it.first.amount } + emisBeforePayday.sumOf { it.first.monthlyAmount }, hidden, Type.display48, color = c.heroNumber)
        Text(
            (if (payments == 0) "Nothing due before payday" else "${UiFormat.count(payments, "payment")} in ${UiFormat.count(snapshot.cycle.daysUntilPayday(snapshot.today), "day")}") + " · ${Money.display(snapshot.bills.sumOf { it.amount } + EmiSchedule.monthly(snapshot.emis), hidden)} a month in all",
            style = Type.caption, color = c.muted,
        )
        val (paid, all) = remember(snapshot) { BillCalendar.paidOf(snapshot.bills, snapshot.emis, snapshot.cycle, snapshot.today) }
        if (all > 0) {
            ProgressBar(paid.toFloat() / all, Modifier.padding(top = 8.dp), color = c.heroNumber, height = 10.dp)
            Text("$paid of $all paid this cycle", style = Type.captionBold, color = c.ink)
        }
    }) {
        Segmented(listOf("Upcoming", "Subscriptions", "EMIs"), tab, { tab = it })

        if (tab == "Upcoming") {
            BillCalendarCard(snapshot)
            if (upcoming.isEmpty()) EmptyCard(Scene.BILLS, "No bills yet", "Add rent, recharges and EMIs so they never surprise you.")
            upcoming.forEach { (bill, due) ->
                val soon = !due.isAfter(snapshot.today.plusDays(1))
                val from = snapshot.accounts.firstOrNull { it.id == bill.accountId } ?: snapshot.accounts.firstOrNull { it.type == AccountType.BANK }
                val canPay = from != null && !due.isAfter(snapshot.today.plusDays(7))
                val remind = if (bill.remindDaysBefore == 0) "Reminds same day" else "Reminds ${bill.remindDaysBefore}d before"
                Card(Modifier.clip(Radius.lg).clickable(onClickLabel = "Change this bill", role = Role.Button) { onOpenBill(bill.id) }, padding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        BillPicture(bill.name, bill.icon, 48.dp)
                        Column(Modifier.weight(1f)) {
                            Text(bill.name, style = Type.bodyStrong, color = c.ink, maxLines = 1)
                            Text("${app.leftover.domain.TodayNeeds.whenDue(due, snapshot.today)} · ${UiFormat.dayMonth(due)}", style = Type.smallBold, color = if (soon) c.emberText else c.muted)
                            Text(remind, style = Type.small, color = c.muted)
                        }
                        Amount(bill.amount, hidden, Type.bodyExtra, color = c.ink)
                    }
                    if (canPay) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(Radius.pill).background(c.track).clickable(role = Role.Button) { onMarkPaid(bill, due) },
                            contentAlignment = Alignment.Center,
                        ) { Text("Mark as paid", style = Type.captionBold, color = c.ink) }
                    }
                }
            }
        } else if (tab == "EMIs") {
            EmiList(snapshot, onOpenEmi, onAddEmi, onMarkEmiPaid)
        } else {
            Column(Modifier.fillMaxWidth().clip(Radius.lg).background(c.lavender).padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("Subscriptions", style = Type.captionBold, color = c.lavenderInk)
                Text("${Money.display(monthly, hidden)} / month", style = Type.h2, color = c.lavenderInk)
                Text("${Money.display(monthly * 12, hidden)} a year", style = Type.caption, color = c.lavenderMuted)
            }
            val context = LocalContext.current
            var nudgeMessage by rememberSaveable { mutableStateOf<String?>(null) }
            val gate = rememberNotificationGate(onDenied = { nudgeMessage = "Notifications are off, so a reminder can't show. Turn them on in Android settings." })
            val nudge = subscriptions
                .filter { it.id.toString() !in snapshot.settings.keptSubscriptions && !ledger.billNextDue(it).isAfter(snapshot.today.plusDays(10)) }
                .minByOrNull { ledger.billNextDue(it) }
            if (nudge != null) {
                val renews = ledger.billNextDue(nudge)
                val days = java.time.temporal.ChronoUnit.DAYS.between(snapshot.today, renews).toInt()
                Card(padding = PaddingValues(16.dp), modifier = Modifier.border(1.5.dp, c.ink, Radius.lg)) {
                    Text(if (days <= 0) "Renews today" else "Renews in ${UiFormat.count(days, "day")}", style = Type.label, color = c.muted)
                    Text("${nudge.name} · ${Money.display(nudge.amount, hidden)} / month", style = Type.bodyExtra, color = c.ink, modifier = Modifier.padding(top = 4.dp))
                    Text("Still using it? Cancelling would save ${Money.display(nudge.amount * 12, hidden)} a year.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 2.dp))
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LButton("Keep it", { onKeepSubscription(nudge.id) }, modifier = Modifier.weight(1f), height = 48.dp)
                        LButton("Remind me to cancel", {
                            gate {
                                OneShotReminders.schedule(context, "cancel-${nudge.id}", "Cancel ${nudge.name}?", "It renews ${UiFormat.dayMonth(renews)}. This is your reminder to cancel it if you don't need it.", "bills", OneShotReminders.nineAm(maxOf(renews.minusDays(1), snapshot.today)))
                                nudgeMessage = "Okay. Leftover will remind you before ${nudge.name} renews."
                                onKeepSubscription(nudge.id)
                            }
                        }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
                    }
                }
            }
            nudgeMessage?.let { Text(it, style = Type.caption, color = c.muted) }
            if (subscriptions.isEmpty()) EmptyCard(Scene.SUBSCRIPTIONS, "No subscriptions tracked", "Mark a bill as a subscription when you add it and it'll show up here.")
            Card(padding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                subscriptions.forEachIndexed { index, bill ->
                    if (index > 0) Divider()
                    val due = ledger.billNextDue(bill)
                    Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Change this bill", role = Role.Button) { onOpenBill(bill.id) }.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BillPicture(bill.name, bill.icon, 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text(bill.name, style = Type.bodyStrong, color = c.ink)
                            Text("Renews ${UiFormat.dayMonth(due)}", style = Type.small, color = c.muted)
                        }
                        Amount(bill.amount, hidden, Type.bodyExtra, color = c.ink)
                    }
                }
            }
        }
        val more = remember(snapshot.bills) { BillCatalog.notTracked(snapshot.bills.map { it.name }) }
        if (tab != "EMIs") Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Add another", style = Type.title, color = c.ink, modifier = Modifier.weight(1f))
                Box(Modifier.heightIn(min = 44.dp).clip(Radius.pill).clickable(role = Role.Button) { onAddBill(null) }.padding(start = 10.dp), contentAlignment = Alignment.Center) { Text("See all", style = Type.captionBold, color = c.ink) }
            }
            Card(padding = PaddingValues(horizontal = 8.dp, vertical = 14.dp)) { BillGrid(more.take(8)) { onAddBill(it.name) } }
        }
    }
}


@Composable
private fun EmptyCard(scene: Scene, title: String, body: String) {
    val c = Leftover.colors
    Card(padding = PaddingValues(20.dp)) {
        app.leftover.ui.components.SceneBuddy(scene)
        Text(title, style = Type.bodyExtra, color = c.ink)
        Text(body, style = Type.caption, color = c.muted)
    }
}

/** A bill's logo, or its line icon on a soft tile. */
@Composable
fun BillPicture(name: String, icon: String, size: Dp) {
    val brand = remember(name) { Brands.find(name) }
    if (brand != null) BrandTile(brand, size = size)
    else TintedIcon(LeftoverIcons.forKey(icon.ifEmpty { LeftoverRepository.billIcon(name) }), size)
}

@Composable
private fun BillGrid(ideas: List<BillIdea>, onPick: (BillIdea) -> Unit) = TileGrid(ideas, rowGap = 18.dp) { idea ->
    GridTile(idea.name, { onPick(idea) }, Modifier.weight(1f), bare = true) { BillPicture(idea.name, idea.icon, 58.dp) }
}

/** Pick what it is, or name your own, then say how much and when. [pick] skips straight to the second part. */
@Composable
fun AddBillScreen(snapshot: Snapshot, onClose: () -> Unit, onSave: (BillEntity) -> Unit, pick: String? = null, onAddEmi: () -> Unit = {}) {
    // Null while choosing; an empty name is one of your own.
    var picked by rememberSaveable { mutableStateOf(pick) }
    val chosen = picked
    if (chosen == null) BillCatalogPage(onClose) { idea -> if (idea.name == BillCatalog.EMI) onAddEmi() else picked = idea.name }
    else {
        val fromCatalog = pick == null
        if (fromCatalog) androidx.activity.compose.BackHandler { picked = null }
        BillDetails(snapshot, BillCatalog.find(chosen), onBack = { if (fromCatalog) picked = null else onClose() }, onSave = { onSave(it); onClose() })
    }
}

/** Change a bill's name, amount or day, or take it off the list. What was already paid stays where it is. */
@Composable
fun EditBillScreen(snapshot: Snapshot, id: Long, onClose: () -> Unit, onSave: (BillEntity) -> Unit) {
    val bill = snapshot.bills.firstOrNull { it.id == id }
    if (bill == null) TitledPage("This bill is gone", onClose) { app.leftover.ui.components.SceneHint(Scene.GONE, "It was removed from your list.") }
    else BillDetails(snapshot, BillIdea(bill.name), onBack = onClose, onSave = { onSave(it); onClose() }, bill = bill)
}

@Composable
private fun BillCatalogPage(onBack: () -> Unit, onPick: (BillIdea) -> Unit) {
    val c = Leftover.colors
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(query) { BillCatalog.search(query) }
    val own = query.trim().take(BillDrafts.MAX_NAME)
    TitledPage(
        "What do you pay for?", onBack, head = { SearchPill(query, { query = it }, "Netflix, rent, gym…", Modifier.padding(top = 14.dp)) },
        footer = { LButton(if (own.isEmpty()) "Add your own" else "Add “$own”", { onPick(BillIdea(own.replaceFirstChar(Char::titlecase))) }, kind = ButtonKind.Outline) }, spacing = 28.dp,
    ) {
        if (found.isEmpty()) app.leftover.ui.components.SceneHint(Scene.NO_MATCH, "Nothing called “$own” here. Add it as your own below.")
        found.forEach { (title, ideas) ->
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(title, style = Type.title, color = c.ink, modifier = Modifier.semantics { heading() })
                BillGrid(ideas, onPick)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BillDetails(snapshot: Snapshot, idea: BillIdea, onBack: () -> Unit, onSave: (BillEntity) -> Unit, bill: BillEntity? = null) {
    val c = Leftover.colors
    var name by rememberSaveable { mutableStateOf(idea.name) }
    var amountDigits by rememberSaveable { mutableStateOf((bill?.let { it.amount / 100 } ?: idea.usual).takeIf { it > 0 }?.toString().orEmpty()) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var dueDay by rememberSaveable { mutableStateOf((bill?.dueDay ?: 5).toString()) }
    var remind by rememberSaveable { mutableStateOf(bill?.remindDaysBefore ?: 3) }
    var subscription by rememberSaveable { mutableStateOf(bill?.isSubscription ?: idea.subscription) }
    val payFrom = snapshot.accounts.filter { !it.archived && it.type.canSpend }
    var accountId by rememberSaveable { mutableStateOf(bill?.accountId?.takeIf { id -> payFrom.any { it.id == id } } ?: payFrom.firstOrNull { it.type == AccountType.BANK }?.id ?: payFrom.firstOrNull()?.id) }
    val amount = amountDigits.toLongOrNull() ?: 0L
    val day = dueDay.toIntOrNull()?.takeIf { it in 1..31 }

    app.leftover.ui.components.SheetPage({ app.leftover.ui.components.PageHead(if (bill == null) "Add a bill" else "Change this bill", onBack) }) {
        Column(Modifier.weight(1f).imePadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                HeroForm(
                    name, { name = it.take(BillDrafts.MAX_NAME) }, "Name", "Name this bill", amountDigits, { amountDigits = it.filter(Char::isDigit).trimStart('0').take(7) },
                    "Amount", if (idea.usual > 0 && amount == idea.usual) "A usual amount. Change it to yours." else "How much each month?",
                ) { BillPicture(name, if (name == idea.name) bill?.icon ?: idea.icon else "", 44.dp) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    app.leftover.ui.components.LabeledField("Due on day", dueDay, "5", { dueDay = it.filter(Char::isDigit).take(2) }, KeyboardType.Number)
                    Text(if (day == null) "Pick a day from 1 to 31" else "Every month. Short months use their last day.", style = Type.small, color = if (day == null) c.emberText else c.muted)
                }
                if (payFrom.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("Paid from")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            payFrom.forEach { account -> Chip(account.name, accountId == account.id, { accountId = account.id }) }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Remind me")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Same day" to 0, "1 day" to 1, "3 days" to 3, "7 days" to 7).forEach { (label, days) -> Chip(label, remind == days, { remind = days }) }
                    }
                }
                ToggleRow("It's a subscription", "Shows up under Subscriptions with a yearly total", subscription, { subscription = it })
                if (bill != null) {
                    if (!removing) LButton("Remove bill", { removing = true }, kind = ButtonKind.Outline)
                    else Card(padding = PaddingValues(16.dp)) {
                        Text("Remove ${bill.name}?", style = Type.bodyExtra, color = c.ink)
                        Text("Leftover stops setting money aside for it. Payments you've logged stay.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 2.dp))
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LButton("Keep it", { removing = false }, modifier = Modifier.weight(1f), height = 48.dp)
                            LButton("Remove", { onSave(bill.copy(archived = true)) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
                        }
                    }
                }
            }
            PageFooter {
                val clean = name.trim()
                LButton(
                    if (bill == null) "Add ${clean.ifEmpty { "bill" }}" else "Save changes", enabled = amount > 0 && clean.isNotEmpty() && day != null,
                    onClick = {
                        if (bill != null) onSave(bill.changed(clean, if (amount == bill.amount / 100) bill.amount else rupees(amount), day ?: bill.dueDay, accountId, remind, subscription))
                        else onSave(BillEntity(name = clean, amount = rupees(amount), dueDay = day ?: 1, icon = LeftoverRepository.billIcon(clean), accountId = accountId, remindDaysBefore = remind, isSubscription = subscription))
                    },
                )
            }
        }
    }
}

/** The same bill with new details. A month that was paid stays paid when the due day moves, so it isn't asked for twice. */
internal fun BillEntity.changed(name: String, amount: Long, dueDay: Int, accountId: Long?, remindDaysBefore: Int, isSubscription: Boolean): BillEntity = copy(
    name = name, amount = amount, dueDay = dueDay, accountId = accountId, remindDaysBefore = remindDaysBefore, isSubscription = isSubscription,
    icon = if (name == this.name) icon else LeftoverRepository.billIcon(name),
    paidThroughEpochDay = paidThroughEpochDay?.let {
        if (dueDay == this.dueDay) it else app.leftover.domain.DueDates.occurrence(dueDay, java.time.YearMonth.from(LocalDate.ofEpochDay(it))).toEpochDay()
    },
)
