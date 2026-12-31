package app.leftover.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.data.OnboardingAnswers
import app.leftover.domain.KeypadInput
import app.leftover.domain.BillDraft
import app.leftover.domain.BillDrafts
import app.leftover.ui.components.IconBadge
import androidx.compose.foundation.layout.heightIn
import app.leftover.domain.PayCycle
import app.leftover.ui.Routes
import app.leftover.ui.UiFormat
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.RollingAmount
import app.leftover.ui.components.SettingsRow
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.leftover.domain.Money
import app.leftover.domain.rupees
import app.leftover.ui.components.AmountDisplay
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Keypad
import app.leftover.ui.components.LButton
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.land
import app.leftover.ui.theme.rise
import java.time.LocalDate

/** What the user has told us so far; kept across the onboarding screens and committed at the end. */
class OnboardingDraft {
    var name by mutableStateOf("")
    var firstDigits by mutableStateOf("")
    var firstCategory by mutableStateOf<String?>(null)
    var incomeType by mutableStateOf("Salary")
    var incomeDigits by mutableStateOf("")
    var paydayLabel by mutableStateOf("")
    var balanceDigits by mutableStateOf("")
    /** Bills offered on the "two quick numbers" step; any can be switched on, edited or removed. */
    var bills by mutableStateOf(BillDrafts.suggested())

    /** The day of the month chosen, e.g. "5th" is 5. "It varies" is treated as the 1st. */
    val paydayDay: Int get() = paydayLabel.takeWhile { it.isDigit() }.toIntOrNull() ?: if (paydayLabel == "Last working day") app.leftover.domain.Payday.LAST_WORKING else 1

    val billsTotalRupees: Long get() = bills.rupeesBeforePayday(paydayDay, LocalDate.now())
    val balanceRupees: Long get() = balanceDigits.toLongOrNull() ?: 0L

    fun toAnswers() = OnboardingAnswers(
        firstExpenseAmount = KeypadInput.toPaise(firstDigits).takeIf { it > 0 },
        firstExpenseCategory = firstCategory,
        incomeType = incomeType,
        usualIncome = rupees(incomeDigits.toLongOrNull() ?: 0L),
        paydayDay = paydayDay,
        balanceNow = rupees(balanceRupees),
        bills = bills.answers(),
    )
}

@Composable
private fun ProgressDots(step: Int, total: Int = 4) {
    val c = Leftover.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { index ->
            // The step you've just reached fills as the page comes in.
            val fill = if (index == step - 1) app.leftover.ui.theme.rememberGrow(520, 160, app.leftover.ui.theme.Motion.settle) else null
            Box(Modifier.size(width = 24.dp, height = 6.dp).clip(Radius.pill).background(c.border).drawBehind { if (index < step) drawRect(c.ink, size = size.copy(width = size.width * (fill?.value ?: 1f))) })
        }
    }
}

@Composable
internal fun OnboardingFrame(step: Int, onBack: (() -> Unit)?, onSkip: (() -> Unit)?, skipLabel: String = "Skip", content: @Composable ColumnScope.() -> Unit) {
    val c = Leftover.colors
    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding()) {
        val colors = Leftover.colors
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            if (onBack != null) BackButton(onBack) else Spacer(Modifier.size(44.dp))
            ProgressDots(step)
            if (onSkip != null) {
                Box(Modifier.height(44.dp).clip(Radius.sm).clickable(role = Role.Button, onClick = onSkip), contentAlignment = Alignment.Center) {
                    Text(skipLabel, style = Type.bodyStrong, color = colors.muted, modifier = Modifier.padding(horizontal = 6.dp))
                }
            } else Spacer(Modifier.width(44.dp))
        }
        Column(Modifier.weight(1f).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), content = content)
    }
}


@Composable
fun FirstExpenseScreen(draft: OnboardingDraft, onBack: () -> Unit, onNext: () -> Unit) {
    val c = Leftover.colors
    val categories = listOf("Coffee", "Eating out", "Groceries", "Transport", "Shopping", "Other")
    val ready = draft.firstDigits.isNotEmpty() && draft.firstDigits != "0" && draft.firstCategory != null
    // A short phone, or large text: smaller keys, so the amount above them is never cut.
    val short = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp / androidx.compose.ui.platform.LocalDensity.current.fontScale < 780
    // Tall enough to show the entry you've just made, under the amount.
    val roomy = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp / androidx.compose.ui.platform.LocalDensity.current.fontScale >= 860
    OnboardingFrame(step = 2, onBack = onBack, onSkip = onNext) {
        Column(Modifier.weight(1f)) {
        Column(Modifier.fillMaxWidth().padding(top = if (short) 8.dp else 20.dp)) {
            SetupQuestion("What did you last spend on?", "Try it. This is how fast every entry is.", SetupCast.FIRST, if (short) 60.dp else 72.dp)
        }
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(Radius.xl).background(c.surface).border(1.dp, c.hairline, Radius.xl).springsCoins(draft.firstDigits.ifEmpty { null }).padding(horizontal = 16.dp, vertical = if (short) 6.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            AmountDisplay(draft.firstDigits)
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    draft.firstDigits.isEmpty() -> "Tap the keypad to enter an amount"
                    draft.firstCategory == null -> "Now pick what it was for"
                    else -> "That's all it takes"
                },
                style = Type.caption, color = c.muted, textAlign = TextAlign.Center,
            )
            if (roomy) androidx.compose.animation.AnimatedVisibility(
                ready, enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.spring(0.7f, 420f)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(0.5f, 380f), 0.7f) + androidx.compose.animation.fadeIn(),
            ) { FirstEntry(draft.firstCategory ?: categories.first(), draft.firstDigits) }
        }
        }
        Spacer(Modifier.height(16.dp))
        CategoryGrid(categories, draft.firstCategory, waiting = draft.firstCategory == null && draft.firstDigits.isNotEmpty() && draft.firstDigits != "0") { draft.firstCategory = it }
        Spacer(Modifier.height(16.dp))
        Keypad({ draft.firstDigits = KeypadInput.press(draft.firstDigits, it) }, keyHeight = if (short) 46.dp else 60.dp)
        Spacer(Modifier.height(16.dp))
        LButton(
            text = when {
                draft.firstDigits.isEmpty() || draft.firstDigits == "0" -> "Enter an amount"
                draft.firstCategory == null -> "Pick a category"
                else -> "Save ₹${KeypadInput.display(draft.firstDigits)} · ${draft.firstCategory}"
            },
            onClick = onNext, enabled = ready, modifier = Modifier.readies(ready),
        )
    }
}

/** The entry as it will look, the moment it has an amount and a category. The button under it says the same, so a screen reader gets that. */
@Composable
private fun FirstEntry(category: String, digits: String) {
    val c = Leftover.colors
    Row(
        Modifier.padding(top = 14.dp).clip(Radius.lg).background(c.track).padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp).clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        androidx.compose.animation.AnimatedContent(category, label = "entry", transitionSpec = { (androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(0.45f, 420f), 0.4f)) togetherWith androidx.compose.animation.fadeOut() }) { name ->
            app.leftover.ui.plan.BillPicture(name, if (name == "Eating out") "food" else name.lowercase(), 34.dp)
        }
        Column {
            Text(category, style = Type.captionBold, color = c.ink)
            Text("Just now", style = Type.small, color = c.muted)
        }
        Text("₹${KeypadInput.display(digits)}", style = Type.bodyExtra, color = c.ink)
    }
}

/** Three equal chips per row, labels centred, so the grid lines up with the keypad below it. */
@Composable
private fun CategoryGrid(items: List<String>, selected: String?, waiting: Boolean, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { name -> Chip(name, selected == name, { onSelect(name) }, modifier = Modifier.weight(1f).waits(waiting, items.indexOf(name)).readies(selected == name), center = true) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RhythmScreen(draft: OnboardingDraft, onBack: () -> Unit, onNext: () -> Unit) {
    val c = Leftover.colors
    val types = listOf("Salary" to "Fixed monthly", "Pocket money" to "From family", "Freelance" to "Irregular", "A mix" to "Salary + side gigs")
    val days = listOf("1st", "5th", "7th", "10th", "15th", "20th", "25th", "28th", "Last working day", "It varies")
    OnboardingFrame(step = 3, onBack = onBack, onSkip = onNext) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            SetupQuestion("What's your money rhythm?", "We use this to work out what you can spend before your next payday. You can change it any time.", SetupCast.RHYTHM)
            Column(Modifier.rise(1), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Money comes from")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2) {
                    types.forEach { (name, sub) ->
                        val on = draft.incomeType == name
                        val turn = rememberPlay(on.takeIf { it }, 620)
                        Row(
                            Modifier.weight(1f).readies(on).height(72.dp).clip(Radius.md)
                                .background(if (on) c.chipSelected else c.surface)
                                .border(1.dp, if (on) Color.Transparent else c.border, Radius.md)
                                .clickable(role = Role.Button) { draft.incomeType = name }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(name, style = Type.bodyStrong, color = if (on) c.onChipSelected else c.ink)
                                Text(sub, style = Type.small, color = if (on) c.onChipSelected else c.muted)
                            }
                            Icon(incomeIcon(name), null, tint = if (on) c.onChipSelected else c.muted, modifier = Modifier.size(20.dp).graphicsLayer { rotationY = turn() * 360f })
                        }
                    }
                }
            }
            Column(Modifier.rise(3), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Usual amount each month")
                Row(
                    Modifier.fillMaxWidth().height(64.dp).clip(Radius.md).background(c.surface).border(1.dp, c.border, Radius.md).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("₹", style = Type.h1, color = c.muted)
                    Spacer(Modifier.width(6.dp))
                    AmountField(draft.incomeDigits, { draft.incomeDigits = it }, hint = "42,000")
                }
                Text("Freelance income can be added separately when it arrives.", style = Type.caption, color = c.muted)
            }
            Column(Modifier.rise(5), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Payday")
                val dates = days.filter { it.first().isDigit() }
                val others = days - dates.toSet()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dates.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { day -> Chip(day, draft.paydayLabel == day, { draft.paydayLabel = day }, modifier = Modifier.weight(1f).waits(draft.paydayLabel.isEmpty(), dates.indexOf(day)).readies(draft.paydayLabel == day), center = true) }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        others.forEach { day -> Chip(day, draft.paydayLabel == day, { draft.paydayLabel = day }, modifier = Modifier.weight(1f), center = true) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(color = c.lavender, bordered = false, padding = PaddingValues(14.dp)) {
            val today = LocalDate.now()
            val varies = draft.paydayLabel == "It varies"
            val next = PayCycle.forPayday(draft.paydayDay, today).nextPayday
            PaydayPath(
                if (draft.paydayLabel.isEmpty()) null else if (varies) 30 else java.time.temporal.ChronoUnit.DAYS.between(today, next).toInt(),
                if (draft.paydayLabel.isEmpty()) "Payday" else if (varies) "30 days" else UiFormat.dayMonth(next),
            )
            Spacer(Modifier.height(8.dp))
            Text(paydaySummary(draft), style = Type.caption, color = c.lavenderInk)
        }
        Spacer(Modifier.height(12.dp))
        LButton("Continue", onNext, enabled = draft.paydayLabel.isNotEmpty(), modifier = Modifier.readies(draft.paydayLabel.isNotEmpty()))
    }
}

private fun incomeIcon(type: String) = when (type) { "Salary" -> LeftoverIcons.Building; "Pocket money" -> LeftoverIcons.Wallet; "Freelance" -> LeftoverIcons.Pencil; else -> LeftoverIcons.Pie }

private fun paydaySummary(draft: OnboardingDraft): String = when (draft.paydayLabel) {
    "" -> "Pick your payday and we'll work out your month."
    "It varies" -> "We'll count in 30-day stretches and use the average of your last 3 incomes."
    else -> {
        val next = app.leftover.domain.PayCycle.forPayday(draft.paydayDay, LocalDate.now()).nextPayday
        val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), next)
        if (draft.paydayDay == app.leftover.domain.Payday.LAST_WORKING) return "We find the last Monday to Friday of every month for you. The next one is ${UiFormat.weekdayDate(next)}, in ${UiFormat.count(days.toInt(), "day")}."
        "Your month runs ${draft.paydayDay}${ordinal(draft.paydayDay)} to the day before. Next payday is ${next.dayOfMonth} ${next.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)} — in $days days."
    }
}

private fun ordinal(day: Int) = if (day in 11..13) "th" else when (day % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }

@Composable
private fun AmountField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "") {
    val c = Leftover.colors
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty() && hint.isNotEmpty()) Text(hint, style = Type.h1, color = c.subtle)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.filter(Char::isDigit).take(7)) },
            textStyle = Type.h1.copy(color = c.ink),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            cursorBrush = SolidColor(c.ink),
            singleLine = true,
            visualTransformation = app.leftover.ui.components.GroupedAmount,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BalanceScreen(draft: OnboardingDraft, onBack: () -> Unit, onNext: () -> Unit) {
    val c = Leftover.colors
    val left = draft.balanceRupees - draft.billsTotalRupees
    /** The bill being edited: its id, [NEW] for "Other", or null. */
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    val today = LocalDate.now()
    val cycle = PayCycle.forPayday(draft.paydayDay, today)
    OnboardingFrame(step = 4, onBack = onBack, onSkip = onNext, skipLabel = "Later") {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            SetupQuestion("Two quick numbers", "Without these we can't tell you what's safe to spend. Rough is fine.", SetupCast.BALANCE)
            Column(Modifier.rise(1), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Money you have right now")
                Row(
                    Modifier.fillMaxWidth().height(60.dp).clip(Radius.md).background(c.surface).border(1.dp, c.border, Radius.md).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("₹", style = Type.h1, color = c.muted)
                    Spacer(Modifier.width(6.dp))
                    AmountField(draft.balanceDigits, { draft.balanceDigits = it }, hint = "12,000")
                }
                Text("Bank + cash together. You can split it into accounts later.", style = Type.caption, color = c.muted)
            }
            Column(Modifier.rise(3), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Bills before ${UiFormat.dayMonth(cycle.nextPayday)}")
                Text("Tap to add one. Tap Edit to change its name, amount or day, or to remove it.", style = Type.caption, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    draft.bills.items.forEach { bill ->
                        Chip(
                            text = "${bill.name} ${Money.format(rupees(bill.rupees))}",
                            selected = bill.on,
                            onClick = { draft.bills = draft.bills.toggle(bill.id) },
                            icon = if (bill.on) LeftoverIcons.Check else LeftoverIcons.Plus,
                            onLongClick = { editing = bill.id },
                            role = Role.Checkbox,
                            modifier = Modifier.waits(draft.balanceRupees > 0 && draft.bills.selected.isEmpty(), draft.bills.items.indexOf(bill)).readies(bill.on),
                        )
                    }
                    Chip(text = "Other", selected = false, onClick = { editing = if (editing == NEW) null else NEW }, icon = LeftoverIcons.Plus, dashed = true, role = Role.Button)
                }
                if (editing == NEW) BillEditor(null, draft, beforePayday = cycle.nextPayday.minusDays(1).dayOfMonth) { editing = null }
                val chosen = draft.bills.selected
                if (chosen.isNotEmpty()) {
                    Card(padding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                        chosen.forEachIndexed { i, bill ->
                            if (i > 0) Divider()
                            Row(
                                Modifier.rise(0).fillMaxWidth().heightIn(min = 56.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IconBadge(LeftoverIcons.forKey(app.leftover.data.LeftoverRepository.billIcon(bill.name)), c.track, c.ink, size = 34.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(bill.name, style = Type.bodyStrong, color = c.ink, maxLines = 1)
                                    Text(bill.dueDay?.let { "Due on the $it${ordinal(it)}" + if (bill.afterPayday(draft.paydayDay, today)) ", after payday" else "" } ?: if (draft.paydayDay == app.leftover.domain.Payday.LAST_WORKING) "Due on the 25th, before payday" else "Due the day before payday", style = Type.small, color = c.muted)
                                }
                                Text(Money.format(rupees(bill.rupees)), style = Type.captionBold, color = c.ink)
                                Text(
                                    "Edit ${bill.name}", style = Type.captionBold, color = c.ink,
                                    modifier = Modifier.clip(Radius.sm).clickable(role = Role.Button) { editing = if (editing == bill.id) null else bill.id }
                                        .padding(horizontal = 8.dp, vertical = 12.dp),
                                    maxLines = 1,
                                )
                            }
                            if (editing == bill.id) {
                                BillEditor(bill, draft, beforePayday = cycle.nextPayday.minusDays(1).dayOfMonth) { editing = null }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
                // Editing a chip that's off opens its editor here.
                draft.bills.items.firstOrNull { it.id == editing && !it.on }?.let { bill ->
                    BillEditor(bill, draft, beforePayday = cycle.nextPayday.minusDays(1).dayOfMonth) { editing = null }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().clip(Radius.lg).background(c.surface).border(1.dp, c.hairline, Radius.lg).padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Your left to spend would be", style = Type.caption, color = c.muted)
            RollingAmount(rupees(left), false, Type.display36, color = c.ink)
            LeftBar(draft.balanceRupees, draft.billsTotalRupees)
            Text("${Money.format(rupees(draft.balanceRupees))} − ${Money.format(rupees(draft.billsTotalRupees))} in bills", style = Type.caption, color = c.muted)
            if (left > 0) Text("About ${Money.format(rupees(left / cycle.daysUntilPayday(today)))} a day until ${UiFormat.dayMonth(cycle.nextPayday)}", style = Type.captionBold, color = c.ink)
        }
        Spacer(Modifier.height(12.dp))
        LButton("Looks right", onNext)
    }
}

private const val NEW = -1

/**
 * Name, amount and day of the month for one bill. With [bill] null it adds a new one. A reason shows under the fields
 * when something doesn't make sense, and nothing is saved until it does.
 */
@Composable
private fun BillEditor(bill: BillDraft?, draft: OnboardingDraft, beforePayday: Int, onDone: () -> Unit) {
    var name by rememberSaveable(bill?.id) { mutableStateOf(bill?.name.orEmpty()) }
    var amount by rememberSaveable(bill?.id) { mutableStateOf(bill?.rupees?.toString().orEmpty()) }
    var day by rememberSaveable(bill?.id) { mutableStateOf(bill?.dueDay?.toString().orEmpty()) }
    var problem by rememberSaveable(bill?.id) { mutableStateOf<String?>(null) }
    // Opened below the fold, behind the summary: bring the whole editor into view as soon as it appears.
    val requester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(bill?.id) {
        androidx.compose.runtime.withFrameNanos { }
        requester.bringIntoView()
    }
    Card(padding = PaddingValues(14.dp), modifier = Modifier.bringIntoViewRequester(requester)) {
        Text(if (bill == null) "Add a bill" else "Edit ${bill.name}", style = Type.bodyExtra, color = Leftover.colors.ink)
        Spacer(Modifier.height(10.dp))
        LabeledField("Name", name, "Wi-Fi", { name = it.take(BillDrafts.MAX_NAME); problem = null }, KeyboardType.Text, capitalize = true)
        Spacer(Modifier.height(10.dp))
        LabeledField("Amount", amount, "0", { amount = it.filter(Char::isDigit).take(8); problem = null }, KeyboardType.Number, prefix = "₹")
        Spacer(Modifier.height(10.dp))
        LabeledField("Due on", day, "$beforePayday", { day = it.filter(Char::isDigit).take(2); problem = null }, KeyboardType.Number)
        Text("Day of the month. Leave it empty for the day before payday.", style = Type.small, color = Leftover.colors.muted, modifier = Modifier.padding(top = 4.dp))
        problem?.let { Text(it, style = Type.captionBold, color = Leftover.colors.emberText, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (bill != null) LButton("Remove bill", { draft.bills = draft.bills.remove(bill.id); onDone() }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
            LButton(if (bill == null) "Add bill" else "Save bill", {
                when (val result = if (bill == null) draft.bills.add(name, amount, day) else draft.bills.edit(bill.id, name, amount, day)) {
                    is BillDrafts.Change.Ok -> { draft.bills = result.bills; onDone() }
                    is BillDrafts.Change.Invalid -> problem = result.message
                }
            }, modifier = Modifier.weight(1f), height = 48.dp)
        }
    }
}

@Composable
fun SetupDoneScreen(draft: OnboardingDraft, onFinish: (next: String?) -> Unit) {
    val c = Leftover.colors
    val left = draft.balanceRupees - draft.billsTotalRupees
    val today = LocalDate.now()
    val payday = PayCycle.forPayday(draft.paydayDay, today).nextPayday
    val firstAmount = KeypadInput.toPaise(draft.firstDigits).takeIf { it > 0 }
    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().celebrates(100.dp).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(28.dp))
        val buddy = app.leftover.ui.components.LocalBuddy.current.buddy
        if (buddy != null) app.leftover.ui.components.BuddyView(buddy, 112.dp, Modifier.land(0.5f), mood = app.leftover.domain.Mood.CHEERING, calm = true)
        else Box(Modifier.size(72.dp).clip(Radius.xl).background(c.lime), contentAlignment = Alignment.Center) {
            Icon(LeftoverIcons.Check, null, tint = c.onLime, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text((if (firstAmount != null) "First one, done" else "You're set") + (draft.name.trim().substringBefore(' ').takeIf { it.isNotEmpty() }?.let { ", $it" }.orEmpty()) + ".", style = Type.h1, color = c.ink)
        Spacer(Modifier.height(8.dp))
        Text(
            if (firstAmount != null) "${Money.format(firstAmount)}${draft.firstCategory?.let { " · $it" }.orEmpty()}, saved. That's how fast every entry should feel."
            else if (draft.balanceRupees > 0) "Here's what's safe to spend until payday, built only from what you told us." else "Add a spend whenever you like. Leftover keeps count from here.",
            style = Type.body, color = c.muted, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        // A skipped balance isn't a balance of zero, so there's no number to show yet.
        if (draft.balanceRupees > 0) Column(Modifier.rise(4).fillMaxWidth().clip(Radius.xl).background(c.hero).fillsWithCoins().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your left to spend until ${UiFormat.dayMonth(payday)}", style = Type.caption, color = c.onHeroMuted)
            RollingAmount(rupees(left), false, Type.display48, color = c.heroNumber)
            Text(
                "${Money.format(rupees(draft.balanceRupees))} you have − ${Money.format(rupees(draft.billsTotalRupees))} in bills you added. Start a goal and we'll set money aside for it.",
                style = Type.caption, color = c.onHeroMuted,
            )
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, payday).toInt()
            if (days >= 3 && left > 0) {
                DaysAhead(days)
                Text("About ${Money.format(rupees(left / days))} a day for $days days", style = Type.captionBold, color = c.heroNumber)
            }
        }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.rise(7).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Optional next steps")
            Card(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
                SettingsRow("Start a savings goal", "A phone, a trip, an emergency fund", { onFinish(Routes.addGoal()) })
                Divider()
                SettingsRow("Add rent and recharges", "So they never surprise you", { onFinish(Routes.addBill()) })
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    LButton("Go to home", { onFinish(null) })
    }
}
