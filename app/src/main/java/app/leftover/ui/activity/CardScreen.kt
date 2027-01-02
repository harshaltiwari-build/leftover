package app.leftover.ui.activity

import app.leftover.domain.Scene
import app.leftover.ui.components.SceneHint
import app.leftover.ui.components.travelsAsTitle
import app.leftover.ui.components.PinnedNumber
import app.leftover.ui.components.RollingAmount
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.CardPerkEntity
import app.leftover.domain.CardRewards
import app.leftover.ui.components.ProgressBar
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.rupees
import app.leftover.ui.components.Chip
import app.leftover.domain.Money
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

@OptIn(ExperimentalLayoutApi::class)
/** One credit card: what is billed and when it is due, what has been spent since, and how long a purchase today stays interest-free. */
@Composable
fun CardScreen(snapshot: Snapshot, id: Long, onBack: () -> Unit, onSave: (AccountEntity) -> Unit, onAddTransaction: (TransactionEntity) -> Unit, onSavePerk: (CardPerkEntity) -> Unit) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val card = snapshot.accounts.firstOrNull { it.id == id }
    if (card == null) {
        Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().padding(20.dp)) {
            BackButton(onBack)
        SceneHint(Scene.GONE, "This card isn't here any more.")
        }
        return
    }
    var statement by rememberSaveable(card.id) { mutableStateOf(card.statementDay?.toString().orEmpty()) }
    var due by rememberSaveable(card.id) { mutableStateOf(card.dueDay?.toString().orEmpty()) }
    val cycle = snapshot.ledger.cardCycle(card)
    val owed = snapshot.ledger.cardOwed(card)
    val statementDay = statement.toIntOrNull()?.takeIf { it in 1..31 }
    val dueDay = due.toIntOrNull()?.takeIf { it in 1..31 }
    val changed = statementDay != card.statementDay || dueDay != card.dueDay
    val valid = statement.isBlank() == (statementDay == null) && due.isBlank() == (dueDay == null) && (statementDay == null || dueDay != null)

    app.leftover.ui.components.InkPage(
        onBack = onBack,
        pinned = { PinnedNumber(card.name, owed, hidden) }, bottom = 40.dp, spacing = 16.dp,
        head = { c ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BackButton(onBack)
                Text(card.name, style = Type.h2, color = c.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() }.travelsAsTitle())
                app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.CARD)
                app.leftover.ui.components.RenameButton(card.name, others = (snapshot.accounts - card).map { it.name }) { onSave(card.copy(name = it)) }
            }
            Text("Owed on this card", style = Type.caption, color = c.onHeroMuted, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            RollingAmount(owed, hidden, Type.display48, color = c.heroNumber)
        },
    ) {
            if (cycle != null) {
                Card(padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                    Line("On the last statement", Money.display(cycle.billed, hidden), "${UiFormat.dayMonth(cycle.lastStatement)} statement")
                    Divider()
                    Line("Due", UiFormat.dayMonth(cycle.billDue), UiFormat.shortDay(cycle.billDue, snapshot.today), emphasise = !cycle.billDue.isAfter(snapshot.today.plusDays(3)) && cycle.billed > 0)
                    Divider()
                    Line("Spent since the statement", Money.display(cycle.unbilled, hidden), "Goes on the ${UiFormat.dayMonth(cycle.nextStatement)} statement")
                }
                Column(Modifier.fillMaxWidth().clip(Radius.md).background(c.lavender).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("A purchase today is interest-free for ${UiFormat.count(cycle.interestFreeDays, "day")}", style = Type.bodyExtra, color = c.lavenderInk)
                    Text("It lands on the ${UiFormat.dayMonth(cycle.nextStatement)} statement and is due on ${UiFormat.dayMonth(cycle.nextBillDue)}. Buying just after a statement gives the longest wait.", style = Type.caption, color = c.lavenderMuted)
                }
            } else {
                Column(Modifier.fillMaxWidth().clip(Radius.md).background(c.surfaceAlt).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Add the statement and due days", style = Type.bodyExtra, color = c.ink)
                    Text("Then Leftover can show what is billed, what is due and how long a purchase stays interest-free, and only sets aside the billed part in Left to spend.", style = Type.caption, color = c.muted)
                }
            }

            val banks = snapshot.accounts.filter { it.type == AccountType.BANK && !it.archived }
            if (banks.isNotEmpty() && owed > 0) {
                var payFrom by rememberSaveable(card.id) { mutableStateOf(banks.first().id) }
                var payAmount by rememberSaveable(card.id) { mutableStateOf("") }
                var paid by rememberSaveable(card.id) { mutableStateOf(false) }
                val suggested = (cycle?.billed?.takeIf { it > 0 } ?: owed) / 100
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Record a bill payment")
                    Card(padding = PaddingValues(16.dp)) {
                        LabeledField("Amount paid", payAmount, suggested.toString(), { payAmount = it.filter(Char::isDigit).take(8); paid = false }, KeyboardType.Number, prefix = "₹")
                        Spacer(Modifier.height(12.dp))
                        Text("Paid from", style = Type.captionBold, color = c.muted)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            banks.forEach { bank -> Chip(bank.name, payFrom == bank.id, { payFrom = bank.id }) }
                        }
                        Text("Saved as a transfer, so your purchases aren't counted twice.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 10.dp))
                        Spacer(Modifier.height(12.dp))
                        val value = payAmount.toLongOrNull() ?: suggested
                        LButton(if (paid) "Saved" else "Record ${Money.display(rupees(value), hidden)} paid", enabled = value > 0 && !paid, height = 48.dp, onClick = {
                            onAddTransaction(TransactionEntity(type = TxType.TRANSFER, amount = rupees(value), accountId = payFrom, toAccountId = card.id, merchant = "${card.name} bill", occurredAt = System.currentTimeMillis()))
                            paid = true
                        })
                    }
                }
            }

            RewardsSection(snapshot, card, onSavePerk, onAddTransaction)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Billing days")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledField("Statement day", statement, "12", { statement = it.filter(Char::isDigit).take(2) }, KeyboardType.Number, modifier = Modifier.weight(1f))
                    LabeledField("Due day", due, "1", { due = it.filter(Char::isDigit).take(2) }, KeyboardType.Number, modifier = Modifier.weight(1f))
                }
                Text("Both are on your card statement or in your bank's app. Day of the month, 1 to 31.", style = Type.small, color = c.muted)
                LButton("Save", enabled = changed && valid, height = 52.dp, onClick = { onSave(card.copy(statementDay = statementDay, dueDay = dueDay)) })
            }
    }
}

@Composable
private fun Line(label: String, value: String, note: String, emphasise: Boolean = false) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = Type.bodyStrong, color = c.ink)
            Text(note, style = Type.small, color = if (emphasise) c.emberText else c.muted)
        }
        Spacer(Modifier.height(1.dp))
        Text(value, style = Type.bodyExtra, color = if (emphasise) c.emberText else c.ink)
    }
}

/** Cashback, credit limit and annual-fee waiver progress: what a card gives back and what it quietly costs. */
@Composable
private fun RewardsSection(snapshot: Snapshot, card: AccountEntity, onSavePerk: (CardPerkEntity) -> Unit, onAddTransaction: (TransactionEntity) -> Unit) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val perk = snapshot.perks.firstOrNull { it.accountId == card.id }
    val today = snapshot.today
    fun rupeesText(paise: Long?) = paise?.let { (it / 100).toString() }.orEmpty()
    var limit by rememberSaveable(card.id) { mutableStateOf(rupeesText(perk?.creditLimit)) }
    var fee by rememberSaveable(card.id) { mutableStateOf(rupeesText(perk?.annualFee)) }
    var rate by rememberSaveable(card.id) { mutableStateOf(CardRewards.rateText(perk?.cashbackBps)) }
    val rateValue = CardRewards.parseRate(rate)
    val rateValid = rate.isBlank() || rateValue != null
    var waiver by rememberSaveable(card.id) { mutableStateOf(rupeesText(perk?.waiverSpend)) }
    val start = perk?.yearStartEpochDay?.let(java.time.LocalDate::ofEpochDay)
    var startDay by rememberSaveable(card.id) { mutableStateOf(start?.dayOfMonth?.toString().orEmpty()) }
    var startMonth by rememberSaveable(card.id) { mutableStateOf(start?.monthValue?.toString().orEmpty()) }

    val waiverInfo = CardRewards.waiver(perk, card.id, snapshot.transactions, today)
    val usedFraction = CardRewards.limitUsed(perk, snapshot.ledger.cardOwed(card))

    val startValue = startDay.toIntOrNull()?.takeIf { it in 1..31 }?.let { d -> startMonth.toIntOrNull()?.takeIf { it in 1..12 }?.let { m -> CardRewards.yearStart(d, m, today) } }
    val feeValid = (startDay.isBlank() && startMonth.isBlank()) || startValue != null
    val next = CardPerkEntity(
        accountId = card.id,
        annualFee = fee.toLongOrNull()?.let(::rupees),
        waiverSpend = waiver.toLongOrNull()?.let(::rupees),
        yearStartEpochDay = startValue?.toEpochDay(),
        // Reward points are no longer tracked; whatever was stored before is kept as it was.
        points = perk?.points ?: 0,
        pointsExpiryEpochDay = perk?.pointsExpiryEpochDay,
        creditLimit = limit.toLongOrNull()?.takeIf { it > 0 }?.let(::rupees),
        cashbackBps = rateValue?.takeIf { it > 0 },
    )
    val changed = next != (perk ?: CardPerkEntity(card.id))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Cashback, limit and fee")
        CashbackCard(snapshot, card, perk, onAddTransaction)
        if (usedFraction != null) {
            Card(padding = PaddingValues(16.dp)) {
                Text("${(usedFraction * 100).toInt()}% of your limit is in use", style = Type.bodyStrong, color = c.ink)
                Spacer(Modifier.height(8.dp))
                ProgressBar(usedFraction.coerceAtMost(1f), color = if (usedFraction >= 0.7f) c.ember else c.ink, track = c.track)
                Text("Using under about 30% of the limit tends to be kinder to your credit score.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 8.dp))
            }
        }
        if (waiverInfo != null) {
            Card(padding = PaddingValues(16.dp)) {
                Text(if (waiverInfo.met) "Fee waiver reached" else "Towards the annual-fee waiver", style = Type.bodyStrong, color = c.ink)
                Spacer(Modifier.height(8.dp))
                ProgressBar((waiverInfo.spent.toFloat() / waiverInfo.target).coerceAtMost(1f), color = if (waiverInfo.met) c.positive else c.ink, track = c.track)
                Text(
                    if (waiverInfo.met) "You've spent ${Money.display(waiverInfo.spent, hidden)} this card year, which is enough."
                    else "${Money.display(waiverInfo.spent, hidden)} of ${Money.display(waiverInfo.target, hidden)} since ${UiFormat.dayMonth(waiverInfo.windowStart)}. ${UiFormat.count(waiverInfo.daysLeft, "day")} left" +
                        if (waiverInfo.perDayNeeded > 0 && !hidden) ", about ${Money.format(waiverInfo.perDayNeeded)} a day on the card." else ".",
                    style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        // Most cards never need this, so the form waits until it's asked for.
        var editing by rememberSaveable(card.id) { mutableStateOf(false) }
        if (!editing) {
            LButton(if (perk == null) "Add cashback, limit or fee" else "Change cashback, limit or fee", { editing = true }, kind = ButtonKind.Outline, height = 48.dp)
            return@Column
        }
        Card(padding = PaddingValues(16.dp)) {
            LabeledField("Cashback %", rate, "1.5", { rate = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) }, KeyboardType.Decimal, error = if (rateValid) null else "Enter a percentage up to 25")
            Spacer(Modifier.height(12.dp))
            LabeledField("Credit limit", limit, "50000", { limit = it.filter(Char::isDigit).take(8) }, KeyboardType.Number, prefix = "₹")
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LabeledField("Annual fee", fee, "500", { fee = it.filter(Char::isDigit).take(7) }, KeyboardType.Number, prefix = "₹", modifier = Modifier.weight(1f))
                LabeledField("Waived above", waiver, "100000", { waiver = it.filter(Char::isDigit).take(8) }, KeyboardType.Number, prefix = "₹", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text("Card year starts on (day and month of your card's anniversary)", style = Type.captionBold, color = c.muted)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LabeledField("Day", startDay, "15", { startDay = it.filter(Char::isDigit).take(2) }, KeyboardType.Number, modifier = Modifier.weight(1f))
                LabeledField("Month", startMonth, "3", { startMonth = it.filter(Char::isDigit).take(2) }, KeyboardType.Number, modifier = Modifier.weight(1f))
            }
            if (!feeValid) {
                Text("Enter a real day (1 to 31) and month (1 to 12) for the card year.", style = Type.small, color = c.emberText, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(14.dp))
            LButton("Save", enabled = changed && feeValid && rateValid, height = 48.dp, onClick = { onSavePerk(next); editing = false })
        }
    }
}

/** What the card has earned back so far, and a button for when last period's cashback arrives. */
@Composable
private fun CashbackCard(snapshot: Snapshot, card: AccountEntity, perk: CardPerkEntity?, onAddTransaction: (TransactionEntity) -> Unit) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val today = snapshot.today
    // By statement when the card's statement day is known, by pay cycle otherwise.
    val statement = card.statementDay?.let { app.leftover.domain.CardCycle.lastStatement(it, today) }
    val start = statement?.plusDays(1) ?: snapshot.cycle.start
    val beforeStart = statement?.let { app.leftover.domain.CardCycle.lastStatement(card.statementDay!!, it.minusDays(1)).plusDays(1) } ?: snapshot.cycle.previous().start
    val now = CardRewards.cashback(perk, card.id, snapshot.transactions, start, today) ?: return
    val last = CardRewards.cashback(perk, card.id, snapshot.transactions, beforeStart, start.minusDays(1)) ?: 0L
    val received = CardRewards.cashbackRecordedSince(card.id, snapshot.transactions, start)
    Card(padding = PaddingValues(16.dp)) {
        Text("About ${Money.display(now, hidden)} cashback so far", style = Type.bodyStrong, color = c.ink)
        Text(
            "${CardRewards.rateText(perk?.cashbackBps)}% of what you've bought since ${UiFormat.dayMonth(start)}. Your bank's own rules decide the final amount.",
            style = Type.small, color = c.muted, modifier = Modifier.padding(top = 4.dp),
        )
        if (received) Text("Cashback received is recorded.", style = Type.captionBold, color = c.positive, modifier = Modifier.padding(top = 10.dp))
        else if (last > 0) {
            Spacer(Modifier.height(12.dp))
            Text("Last ${if (statement != null) "statement" else "month"} earned about ${Money.display(last, hidden)}. Record it when it arrives; it comes off what you owe.", style = Type.caption, color = c.muted)
            Spacer(Modifier.height(10.dp))
            var typed by rememberSaveable(card.id) { mutableStateOf("") }
            LabeledField("Cashback received", typed, (last / 100).toString(), { typed = it.filter(Char::isDigit).take(6) }, KeyboardType.Number, prefix = "₹")
            Spacer(Modifier.height(10.dp))
            val value = typed.toLongOrNull() ?: (last / 100)
            LButton("Record ${Money.display(rupees(value), hidden)} cashback", enabled = value > 0, kind = ButtonKind.Outline, height = 48.dp, onClick = {
                onAddTransaction(TransactionEntity(type = TxType.REFUND, amount = rupees(value), accountId = card.id, merchant = "${card.name} ${CardRewards.CASHBACK}", occurredAt = System.currentTimeMillis()))
            })
        }
    }
}
