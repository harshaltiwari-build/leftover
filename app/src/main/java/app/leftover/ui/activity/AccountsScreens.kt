package app.leftover.ui.activity

import app.leftover.ui.components.travelsAsTitle
import app.leftover.ui.components.PinnedNumber
import app.leftover.ui.components.RollingAmount
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.leftover.ui.components.PageFooter
import app.leftover.ui.components.HeroForm
import app.leftover.ui.components.IconTile
import app.leftover.ui.components.IconBadge
import app.leftover.ui.components.FeatureIcon
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.owes
import app.leftover.domain.Money
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.LButton
import app.leftover.ui.components.SettingsRow
import app.leftover.ui.components.ButtonKind
import app.leftover.domain.AccountForm
import app.leftover.ui.components.ListRow
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

@Composable
fun AccountsScreen(snapshot: Snapshot, onBack: () -> Unit, onAdd: () -> Unit, onAddCash: () -> Unit, onOpenCard: (Long) -> Unit, onOpenCash: (Long) -> Unit, onOpenGoals: () -> Unit, onEdit: (Long) -> Unit = {}) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val hidden = snapshot.settings.hideBalances
    val totals = remember(ledger, snapshot.accounts) { app.leftover.domain.AccountTotals.of(snapshot.accounts, ledger::balance, ledger.leftToSpend.inAccounts) }
    val netWorth = snapshot.accounts.sumOf { ledger.balance(it.id) }
    val views = listOf("Money you have" to totals.have, "Money to spend" to totals.toSpend, "What you owe" to totals.owe, "Net worth" to netWorth)
    var view by rememberSaveable { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf(false) }

    val page = c
    app.leftover.ui.components.InkPage(
        onBack = onBack,
        pinned = { c -> val total = views[view].second; PinnedNumber("Accounts", total, hidden, if (total < 0) c.emberText else c.heroNumber) }, bottom = 40.dp, spacing = 20.dp,
        head = { c ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            BackButton(onBack)
            Text("Accounts", style = Type.h2, color = c.ink, modifier = Modifier.weight(1f).semantics { heading() }.travelsAsTitle())
            app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.ACCOUNTS)
            IconTile(LeftoverIcons.Plus, onAdd, "Add account", filled = true)
        }
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                Row(
                    Modifier.heightIn(min = 44.dp).clip(Radius.sm).clickable(role = Role.DropdownList, onClickLabel = "Show another total") { choosing = true },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(views[view].first, style = Type.body, color = c.muted)
                    Icon(LeftoverIcons.ChevronDown, null, tint = c.muted, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(choosing, { choosing = false }, shape = Radius.md, containerColor = page.surface) {
                    views.forEachIndexed { index, (label, amount) ->
                        DropdownMenuItem(
                            text = {
                                Row(Modifier.widthIn(min = 220.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(label, style = if (index == view) Type.bodyStrong else Type.body, color = page.ink, modifier = Modifier.padding(end = 16.dp))
                                    Amount(amount, hidden, Type.caption, color = page.muted)
                                }
                            },
                            onClick = { view = index; choosing = false },
                        )
                    }
                }
            }
            val shownAmount = views[view].second
            RollingAmount(shownAmount, hidden, Type.display48, color = if (shownAmount < 0) c.emberText else c.heroNumber)}
        },
    ) {
            val shown = snapshot.accounts.filter { !it.archived }
            app.leftover.domain.AccountTotals.sections.forEach { (title, types) ->
                val inIt = shown.filter { it.type in types }.sortedBy { it.type.ordinal }
                val noCash = AccountType.CASH in types && inIt.none { it.type == AccountType.CASH }
                if (inIt.isNotEmpty() || noCash) AccountGroup(title, inIt, snapshot, hidden, onEdit, onAddCash.takeIf { noCash })
            }
            val archived = snapshot.hiddenAccounts
            if (archived.isNotEmpty()) {
                var showArchived by rememberSaveable { mutableStateOf(false) }
                Text(
                    "${UiFormat.count(archived.size, "hidden account")} · ${if (showArchived) "hide" else "show"}", style = Type.captionBold, color = c.muted,
                    modifier = Modifier.clip(Radius.sm).clickable(role = Role.Button) { showArchived = !showArchived }.padding(vertical = 10.dp, horizontal = 4.dp),
                )
                if (showArchived) AccountGroup("Hidden", archived, snapshot, hidden, onEdit)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(LeftoverIcons.Info, null, tint = c.muted, modifier = Modifier.size(18.dp))
                Text("Card bill payments are saved as transfers. Your purchases on the card were already counted, so they're never counted twice.", style = Type.caption, color = c.muted)
            }
        }
}

/** The picture for a kind of account. */
internal fun AccountType.icon() = when (this) {
    AccountType.BANK -> LeftoverIcons.Bank
    AccountType.CASH -> LeftoverIcons.Cash
    AccountType.CARD -> LeftoverIcons.Card
    AccountType.SAVINGS -> LeftoverIcons.Savings
    AccountType.INVESTMENT -> LeftoverIcons.Trend
    AccountType.LOAN -> LeftoverIcons.Receipt
}

@Composable
private fun AccountGroup(title: String, accounts: List<AccountEntity>, snapshot: Snapshot, hidden: Boolean, onEdit: (Long) -> Unit, onAddCash: (() -> Unit)? = null) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    Column {
        Text(title, style = Type.title, color = c.ink, modifier = Modifier.padding(bottom = 2.dp).semantics { heading() })
        Column {
            accounts.forEachIndexed { i, account ->
                if (i > 0) Divider(Modifier.padding(start = 52.dp))
                val balance = ledger.balance(account.id)
                ListRow(
                    inset = 0.dp,
                    onClick = { onEdit(account.id) },
                    leading = {
                        // A bank or card named after one we know shows its logo.
                        val bank = remember(account.name) { app.leftover.domain.Brands.find(account.name) }
                        if (bank != null) app.leftover.ui.components.BrandTile(bank, size = 40.dp) else IconBadge(account.type.icon(), c.track, c.ink, 40.dp)
                    },
                    title = account.name,
                    subtitle = when {
                        account.type == AccountType.CARD && ledger.cardCycle(account) != null -> ledger.cardCycle(account)!!.let { cycle ->
                            if (cycle.billed > 0) "Bill due ${UiFormat.dayMonth(cycle.billDue)} · ${UiFormat.count(cycle.interestFreeDays, "day")} interest-free" else "${UiFormat.count(cycle.interestFreeDays, "day")} interest-free today"
                        }
                        account.archived -> "Hidden · tap to show it again"
                        account.type == AccountType.CARD && account.dueDay != null -> "Due on the ${account.dueDay}${suffix(account.dueDay)} · tap to add the statement day"
                        account.type == AccountType.CARD -> "Tap to add the billing days"
                        account.type == AccountType.CASH -> "Cash in hand"
                        account.type == AccountType.SAVINGS -> "Holds ${UiFormat.count(snapshot.goals.size, "goal")} · not in Left to spend"
                        account.type == AccountType.INVESTMENT -> "In your net worth · not in Left to spend"
                        account.type == AccountType.LOAN -> if (balance >= 0) "Paid off" else "Still to pay"
                        !account.includeInLeft -> "Not counted in Left to spend"
                        else -> "Counted in Left to spend"
                    },
                    trailing = {
                        Column(horizontalAlignment = Alignment.End) {
                            Amount(if (account.type.owes) ledger.cardOwed(account) else balance, hidden, Type.body, color = if (!account.type.owes && balance < 0) c.emberText else c.ink)
                            if (account.type.owes) Text("owed", style = Type.small, color = c.muted)
                        }
                    },
                )
            }
            if (onAddCash != null && accounts.isNotEmpty()) Divider(Modifier.padding(start = 52.dp))
            if (onAddCash != null) ListRow(inset = 0.dp, onClick = onAddCash, leading = { IconBadge(LeftoverIcons.Cash, c.track, c.ink, 40.dp) }, title = "Add a cash wallet", subtitle = "Money in your pocket")
        }
    }
}

private fun suffix(day: Int) = if (day in 11..13) "th" else when (day % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }

/**
 * Adds an account, or edits one ([existing]). Editing sets today's balance without touching entries, can hide an empty
 * account, and links to the card, cash or goals screen for that account's own actions.
 */
@Composable
fun AddAccountScreen(
    onClose: () -> Unit, onSave: (AccountEntity) -> Unit, initialType: AccountType = AccountType.BANK,
    existing: AccountEntity? = null, currentBalance: Long = 0, accounts: List<AccountEntity> = emptyList(),
    onSetHidden: (AccountEntity, Boolean) -> Unit = { _, _ -> }, onOpenDetail: (() -> Unit)? = null,
    linkedDigits: String? = null, onSaveDigits: (String?) -> Unit = {},
) {
    val c = Leftover.colors
    var type by rememberSaveable { mutableStateOf(existing?.type ?: initialType) }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var balance by rememberSaveable { mutableStateOf(if (existing == null) "" else AccountForm.shownAmount(existing.type, currentBalance)) }
    var dueDay by rememberSaveable { mutableStateOf(existing?.dueDay?.toString().orEmpty()) }
    var statementDay by rememberSaveable { mutableStateOf(existing?.statementDay?.toString().orEmpty()) }
    var include by rememberSaveable { mutableStateOf(existing?.includeInLeft) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    var digits by rememberSaveable { mutableStateOf(linkedDigits.orEmpty()) }

    val defaults = mapOf(
        AccountType.BANK to ("Bank" to "Current balance"), AccountType.CASH to ("Cash" to "Cash in hand"), AccountType.CARD to ("Card" to "Amount owed now"),
        AccountType.SAVINGS to ("Savings" to "Saved so far"), AccountType.INVESTMENT to ("Investment" to "Worth today"), AccountType.LOAN to ("Loan" to "Still to pay"),
    )
    // Investments and loans are for your net worth. They're never money to spend before payday.
    val held = type == AccountType.INVESTMENT || type == AccountType.LOAN
    val counts = !held && (include ?: (type != AccountType.SAVINGS))

    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().imePadding()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BackButton(onClose, "Close", close = true)
                Text(if (existing == null) "Add an account" else "Edit account", style = Type.h2, color = c.ink, modifier = Modifier.weight(1f).semantics { heading() })
                app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.ACCOUNTS)
            }
            val label = defaults.getValue(type).second
            HeroForm(
                name, { name = it.take(AccountForm.MAX_NAME); problem = null }, "Name", "Name this account",
                balance, { balance = AccountForm.cleanAmount(it); problem = null }, label, if (balance.isEmpty()) "$label. Tap to set it." else label,
            ) {
                val bank = remember(name) { app.leftover.domain.Brands.find(name) }
                if (bank != null) app.leftover.ui.components.BrandTile(bank, size = 44.dp) else IconBadge(type.icon(), Leftover.colors.track, Leftover.colors.ink, 44.dp)
            }
        }
        Column(Modifier.weight(1f)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (existing == null) Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountType.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { option ->
                            val on = option == type
                            Column(
                                Modifier.weight(1f).heightIn(min = 78.dp).clip(Radius.md).background(if (on) c.chipSelected else c.track)
                                    .selectable(on, role = Role.RadioButton) { type = option; include = null }.padding(vertical = 12.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                            ) {
                                FeatureIcon(option.icon(), if (on) c.onChipSelected else c.ink, 22.dp)
                                Text(defaults.getValue(option).first, style = Type.caption, color = if (on) c.onChipSelected else c.ink, maxLines = 1)
                            }
                        }
                    }
                }
            }
            if (existing != null) Text(
                "Set what it holds today. Your entries stay as they are; the starting balance moves to match.",
                style = Type.small, color = c.muted,
            )
            if (type == AccountType.CARD) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledField("Statement day", statementDay, "12", { statementDay = it.filter(Char::isDigit).take(2); problem = null }, KeyboardType.Number, modifier = Modifier.weight(1f))
                    LabeledField("Bill due day", dueDay, "28", { dueDay = it.filter(Char::isDigit).take(2); problem = null }, KeyboardType.Number, modifier = Modifier.weight(1f))
                }
            }
            if (linkedDigits != null) {
                LabeledField(
                    if (type == AccountType.CARD) "Card's last 4 digits" else "Account's last digits", digits, "1234",
                    { digits = it.filter(Char::isDigit).take(4); problem = null }, KeyboardType.Number,
                )
                Text("Bank texts that mention these digits go straight to this account. Only the digits are kept.", style = Type.small, color = c.muted)
            }
            if (held) Text(
                if (type == AccountType.LOAN) "Pay it down with a transfer to this account, so a payment isn't counted as spending. It's part of your net worth, not Left to spend."
                else "Put money in with a transfer, so investing isn't counted as spending. When its value changes, edit the amount here.",
                style = Type.small, color = c.muted,
            )
            else {
                ToggleRow(
                    title = if (type == AccountType.CARD) "Subtract dues before payday" else "Count in Left to spend",
                    subtitle = when {
                        type == AccountType.CARD -> "Bills due before payday reduce Left to spend"
                        type == AccountType.SAVINGS -> "Off by default — goal money isn't for spending"
                        else -> "Money here is available to spend"
                    },
                    checked = counts, onChange = { include = it },
                )
            }
            if (existing != null && onOpenDetail != null) {
                SettingsRow(
                    when (existing.type) { AccountType.CARD -> "Card bills and payments"; AccountType.CASH -> "Take out cash or count it"; else -> "See goals" },
                    null, onOpenDetail, icon = null,
                )
            }
            problem?.let { Text(it, style = Type.captionBold, color = c.emberText) }
            if (existing != null) {
                val why = AccountForm.whyNotHide(existing, currentBalance, accounts)
                if (existing.archived) LButton("Show again", { onSetHidden(existing, false); onClose() }, kind = ButtonKind.Outline, height = 48.dp)
                else {
                    LButton("Hide account", { if (why == null) { onSetHidden(existing, true); onClose() } else problem = why }, kind = ButtonKind.Outline, height = 48.dp)
                    Text(
                        why ?: "Hidden accounts keep their past entries and can be shown again from the accounts list.",
                        style = Type.small, color = c.muted,
                    )
                }
            } else Text("We never ask for bank logins or card numbers. Balances update from your entries.", style = Type.small, color = c.muted)
        }
        PageFooter {
        LButton(if (existing == null) "Add account" else "Save changes", onClick = {
            val minDigits = if (type == AccountType.CARD) 4 else 3
            if (linkedDigits != null && digits.isNotEmpty() && digits.length < minDigits) {
                problem = if (minDigits == 4) "Type all 4 last digits of the card, or leave it empty." else "Type the last 3 or 4 digits, or leave it empty."
                return@LButton
            }
            when (val result = AccountForm.save(existing, type, currentBalance, name, balance, counts, dueDay, statementDay, accounts)) {
                is AccountForm.Result.Ok -> {
                    onSave(result.account)
                    if (linkedDigits != null && digits != linkedDigits) onSaveDigits(digits.ifEmpty { null })
                    onClose()
                }
                is AccountForm.Result.Invalid -> problem = result.message
            }
        })
        }
        }
    }
}
