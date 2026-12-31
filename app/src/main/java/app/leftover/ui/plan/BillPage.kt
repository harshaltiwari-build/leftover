package app.leftover.ui.plan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.leftover.data.LeftoverRepository
import app.leftover.data.Snapshot
import app.leftover.data.db.AccountType
import app.leftover.data.db.BillEntity
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.canSpend
import app.leftover.domain.AmountCalculator
import app.leftover.domain.BillDrafts
import app.leftover.domain.BillEvery
import app.leftover.domain.BillIdea
import app.leftover.domain.CategoryGuess
import app.leftover.domain.CategoryPick
import app.leftover.domain.CategoryShelf
import app.leftover.domain.DueDates
import app.leftover.domain.KeypadInput
import app.leftover.domain.Money
import app.leftover.ui.UiFormat
import app.leftover.ui.add.CategoryPicker
import app.leftover.ui.add.DiscardSheet
import app.leftover.ui.components.AmountDisplay
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Chip
import app.leftover.ui.components.FutureDateSheet
import app.leftover.ui.components.HoldButton
import app.leftover.ui.components.InkGround
import app.leftover.ui.components.InkTops
import app.leftover.ui.components.Keypad
import app.leftover.ui.components.LButton
import app.leftover.ui.components.NewCategorySheet
import app.leftover.ui.components.SheetHandle
import app.leftover.ui.components.SheetWhile
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.components.sheet
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.OnTop
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.LocalDate

private const val EVERY = "every"
private const val DAY = "day"
private const val FROM = "from"
private const val KIND = "kind"

private val reminders = listOf(0 to "On the day", 1 to "1 day before", 3 to "3 days before", 7 to "7 days before")

/**
 * A bill, new or saved: how much on ink at the top, and the rest as one sentence you read and tap, over the same keypad as the add
 * page. What's rarely wanted is on the keypad's other side.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BillDetails(snapshot: Snapshot, idea: BillIdea, onBack: () -> Unit, onSave: (BillEntity) -> Unit, bill: BillEntity? = null, onAddCategory: (CategoryEntity) -> Unit = {}) {
    val firstTyped = bill?.let { Money.toInput(it.amount) }.orEmpty()
    var typed by rememberSaveable { mutableStateOf(firstTyped) }
    val digits = AmountCalculator.digits(typed)
    val amount = KeypadInput.toPaise(digits)
    var name by rememberSaveable { mutableStateOf(idea.name) }
    val clean = name.trim()
    val firstDay = bill?.dueDay ?: snapshot.today.dayOfMonth
    var day by rememberSaveable { mutableStateOf(firstDay) }
    var every by rememberSaveable { mutableStateOf(bill?.everyMonths ?: 1) }
    // A bill that skips months has a next date of its own, not only a day.
    val firstNext = bill?.takeIf { it.everyMonths > 1 }?.let { DueDates.nextUnpaid(it, snapshot.today).toEpochDay() }
    var next by rememberSaveable { mutableStateOf(firstNext) }
    var remind by rememberSaveable { mutableStateOf(bill?.remindDaysBefore ?: 3) }
    var subscription by rememberSaveable { mutableStateOf(bill?.isSubscription ?: idea.subscription) }
    // A bill keeps the account it has, even one you've since hidden.
    val payFrom = (snapshot.accounts.filter { !it.archived && it.type.canSpend } + (snapshot.accounts + snapshot.hiddenAccounts).filter { it.id == bill?.accountId }).distinctBy { it.id }
    val firstAccount = bill?.accountId ?: payFrom.firstOrNull { it.type == AccountType.BANK }?.id ?: payFrom.firstOrNull()?.id
    var accountId by rememberSaveable { mutableStateOf(firstAccount) }

    // Until you choose one yourself, the category follows the name.
    val categories = snapshot.categories.filter { it.kind == CategoryKind.EXPENSE && (!it.hidden || it.id == bill?.categoryId) }
    var chosen by rememberSaveable { mutableStateOf(bill?.categoryId) }
    var awaited by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(snapshot.categories) { awaited?.let { n -> snapshot.categories.firstOrNull { it.name.equals(n, true) }?.let { chosen = it.id; awaited = null } } }
    val ideas = remember(snapshot.categories) { CategoryShelf.ideas(snapshot.categories) }
    val guess = remember(clean, snapshot.categories) { CategoryGuess.ofBill(clean, snapshot.categories, ideas, snapshot.transactions) }
    val category = categories.firstOrNull { it.id == chosen } ?: guess
    var nudged by rememberSaveable { mutableStateOf(false) }

    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var newCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var more by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    val touched = typed != firstTyped || name != idea.name || (bill != null && (day != firstDay || every != bill.everyMonths || next != firstNext || remind != bill.remindDaysBefore || subscription != bill.isSubscription || accountId != firstAccount || chosen != bill.categoryId))
    val leave = { if (touched) asking = true else onBack() }
    androidx.activity.compose.BackHandler(enabled = !asking) { leave() }

    fun pick(p: CategoryPick) {
        if (p.category.id != 0L) chosen = p.category.id else { onAddCategory(p.category); awaited = p.category.name }
        open = null
    }

    val due = next?.takeIf { every > 1 }?.let(LocalDate::ofEpochDay) ?: DueDates.nextUnpaid(day, bill?.paidThroughEpochDay?.takeIf { day == firstDay }?.let(LocalDate::ofEpochDay), snapshot.today)
    fun save(categoryId: Long?) {
        // The date it already had stays the one the others are counted from.
        val first = if (every <= 1) null else if (bill != null && every == bill.everyMonths && next == firstNext) bill.firstDueEpochDay else due.toEpochDay()
        val onDay = if (every > 1 && first != bill?.firstDueEpochDay) due.dayOfMonth else day
        if (bill != null) onSave(bill.changed(clean, amount, onDay, accountId, remind, subscription, every, first).copy(categoryId = categoryId))
        else onSave(BillEntity(name = clean, amount = amount, dueDay = onDay, icon = LeftoverRepository.billIcon(clean), categoryId = categoryId, accountId = accountId, remindDaysBefore = remind, isSubscription = subscription, everyMonths = every, firstDueEpochDay = first))
    }
    // A category that isn't one of yours yet is added first, and the bill is saved once it's there.
    var saving by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(snapshot.categories, saving) { saving?.let { n -> snapshot.categories.firstOrNull { it.name.equals(n, true) }?.let { saving = null; save(it.id) } } }

    val typing = WindowInsets.isImeVisible
    val screen = LocalConfiguration.current
    val tall = screen.screenHeightDp
    val keyHeight = if (tall >= 880) 70.dp else if (tall >= 800) 62.dp else if (tall >= 700) 54.dp else if (tall >= 640) 46.dp else 38.dp
    val short = tall < 640 || tall / screen.fontScale < 520

    InkTops.Here()
    Box(Modifier.fillMaxSize()) {
        InkGround()
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            OnTop {
                val c = Leftover.colors
                Column(Modifier.weight(1f).padding(horizontal = 20.dp).padding(top = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BackButton(leave)
                        BillPicture(name, if (name == idea.name) bill?.icon ?: idea.icon else "", 40.dp)
                        Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                            if (name.isEmpty()) Text("Name this bill", style = Type.h2, color = c.muted)
                            BasicTextField(
                                name, { name = it.take(BillDrafts.MAX_NAME) }, textStyle = Type.h2.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Name" },
                            )
                        }
                    }
                    BoxWithConstraints(Modifier.weight(1f)) {
                        val room = maxHeight
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = room).padding(vertical = 8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            AmountDisplay(digits, sum = if (AmountCalculator.isSum(typed)) AmountCalculator.display(typed) else "", big = if (short) Type.display36 else Type.addAmount)
                            val hidden = snapshot.settings.hideBalances
                            // A usual amount is only an offer, so an empty page stays empty until you say.
                            if (idea.usual > 0 && typed.isEmpty()) Chip("Use ₹${KeypadInput.display(idea.usual.toString())}, a usual amount", false, { typed = idea.usual.toString() }, Modifier.padding(top = 10.dp), role = Role.Button)
                            else Text(
                                if (amount <= 0) (if (nudged) "Enter an amount first" else "How much is it?") else if (hidden || every == 12) "" else "${Money.format(amount * 12 / every)} a year",
                                style = if (nudged && amount <= 0) Type.captionBold else Type.caption, color = if (nudged && amount <= 0) c.ink else c.muted, modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
            }
            val c = Leftover.colors
            Column(Modifier.fillMaxWidth().sheet().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 14.dp)) {
                SheetHandle(Modifier.align(Alignment.CenterHorizontally).padding(bottom = if (short) 4.dp else 10.dp))
                CompositionLocalProvider(LocalWords provides if (short) Type.bodyStrong to 32.dp else Type.h2 to 38.dp) {
                FlowRow(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                    Tapped(BillEvery.words(every), "How often", if (every in 2..11) "," else "") { open = EVERY }
                    Plain(if (every in 2..11) "next on " else "on ")
                    Tapped(if (every > 1) UiFormat.dayMonth(due) else "the ${UiFormat.ordinal(day)}", "Due on", ",") { open = DAY }
                    if (payFrom.isNotEmpty()) { Plain("from "); Tapped(payFrom.firstOrNull { it.id == accountId }?.name ?: "any account", "Paid from", ",") { open = FROM } }
                    if (category != null) { Plain("in "); Tapped(category.name, "Category", ".") { open = KIND } }
                }
                }
                if (!typing && !short) Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = c.ink, fontWeight = Type.captionBold.fontWeight)) { append(if (due == snapshot.today) "Due today." else if (due == snapshot.today.plusDays(1)) "Due tomorrow." else "Next on ${UiFormat.dayMonth(due)}.") }
                        append(" Leftover asks when you open it. Nothing is added until you say you paid.")
                    },
                    style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                )
                AnimatedVisibility(!typing) {
                    AnimatedContent(more, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(110)) }, label = "keypad") { turned ->
                        if (!turned) Keypad({ typed = AmountCalculator.press(typed, it) }, Modifier.padding(bottom = 12.dp), keyHeight = keyHeight, calculator = true, canSum = typed.isNotEmpty(), style = Type.addKey)
                        else Column(Modifier.fillMaxWidth().heightIn(min = keyHeight * 4, max = maxOf(keyHeight * 4, 240.dp)).verticalScroll(rememberScrollState()).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("Remind me", style = Type.bodyStrong, color = c.ink)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                (reminders + (remind to "${UiFormat.count(remind, "day")} before")).distinctBy { it.first }.forEach { (days, says) -> Chip(says, days == remind, { remind = days }, role = Role.RadioButton) }
                            }
                            ToggleRow("It's a subscription", "Shows up under Subscriptions with a yearly total", subscription, { subscription = it })
                            if (bill != null) {
                                HoldButton("Hold to remove this bill", onHeld = { onSave(bill.copy(archived = true)) }, onAsk = { removing = true })
                                Text("Leftover stops setting money aside for it. Payments you've logged stay.", style = Type.small, color = c.muted)
                            }
                        }
                    }
                }
                val focus = LocalFocusManager.current
                val keyboard = LocalSoftwareKeyboardController.current
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val turn = animateFloatAsState(if (more && !typing) 180f else 0f, tween(Motion.ENTER_MS, easing = Motion.settle), label = "turn")
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(c.track).clickable(role = Role.Button) { if (typing) { focus.clearFocus(); keyboard?.hide() } else more = !more }
                            .semantics { contentDescription = if (typing) "Hide keyboard" else if (more) "Back to the keypad" else "More options" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(LeftoverIcons.ChevronDown, null, tint = c.ink, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = turn.value }) }
                    LButton(
                        if (bill == null) "Add ${clean.ifEmpty { "bill" }}" else "Save changes",
                        {
                            if (amount <= 0) nudged = true
                            else if (category != null && category.id == 0L) { if (saving == null) { saving = category.name; onAddCategory(category) } }
                            else save(category?.id)
                        },
                        modifier = Modifier.weight(1f).semantics { if (amount <= 0) stateDescription = "Enter an amount first" else if (clean.isEmpty()) stateDescription = "Name this bill first" },
                        enabled = clean.isNotEmpty(), style = Type.addSave,
                    )
                }
            }
        }

        SheetWhile(open == EVERY, { open = null }, "How often do you pay it?") {
            Choices("How often do you pay it?") { BillEvery.choices.forEach { n -> Choice(BillEvery.words(n), n == every) { every = n; if (n > 1 && next == null) next = due.toEpochDay(); open = null } } }
        }
        FutureDateSheet(open == DAY && every > 1, "When is the next one?", due, snapshot.today, onPick = { next = it.toEpochDay(); open = null }, onDismiss = { open = null })
        SheetWhile(open == DAY && every == 1, { open = null }, "Which day is it due?") {
            Choices("Which day is it due?") {
                BoxWithConstraints {
                    val cell = maxWidth / 7
                    Column {
                        (1..31).chunked(7).forEach { week -> Row { week.forEach { d -> DayCell(d, d == day, Modifier.size(cell, maxOf(cell, 44.dp).coerceAtMost(52.dp))) { day = d; open = null } } } }
                    }
                }
                Text("Short months use their last day.", style = Type.caption, color = c().muted, modifier = Modifier.padding(top = 10.dp))
            }
        }
        SheetWhile(open == FROM, { open = null }, "Where is it paid from?") {
            Choices("Where is it paid from?") { payFrom.forEach { a -> Choice(a.name, a.id == accountId) { accountId = a.id; open = null } } }
        }
        CategoryPicker(open == KIND, categories, snapshot.transactions, ideas, category?.let { CategoryPick(it) }, onPick = ::pick, onNew = { open = null; newCategory = it }, onDismiss = { open = null })
        NewCategorySheet(newCategory != null, CategoryKind.EXPENSE, snapshot.categories, startName = newCategory.orEmpty(), onAdd = { pick(CategoryPick(it)); newCategory = null }, onDismiss = { newCategory = null })
        if (bill != null) SheetWhile(removing, { removing = false }, "Remove ${bill.name}?") {
            Choices("Remove ${bill.name}?") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LButton("Remove", { onSave(bill.copy(archived = true)) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 52.dp)
                    LButton("Keep it", { removing = false }, modifier = Modifier.weight(1f), height = 52.dp)
                }
            }
        }
        DiscardSheet(asking, onKeep = { asking = false }, onDiscard = onBack, editing = bill != null)
    }
}

@Composable
private fun c() = Leftover.colors

/** How the sentence is written, and how tall its lines are: smaller where a small screen has to keep the amount in view. */
private val LocalWords = compositionLocalOf { Type.h2 to 38.dp }

/** The words in between, which only read. */
@Composable
private fun Plain(text: String) = Box(Modifier.heightIn(min = LocalWords.current.second), contentAlignment = Alignment.CenterStart) { Text(text, style = LocalWords.current.first.copy(fontWeight = FontWeight(500)), color = Leftover.colors.muted) }

/** A word in the sentence you can tap to change, with a line under it that says so. */
@Composable
private fun Tapped(text: String, says: String, after: String, onClick: () -> Unit) {
    val c = Leftover.colors
    val (style, high) = LocalWords.current
    Row(Modifier.heightIn(min = high).clip(Radius.sm).clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = "$says $text" }, verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(text, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(90)) }, label = "word", modifier = Modifier.weight(1f, fill = false)) { word ->
            // The line sits just under the letters, in the accent, so the words you can change stand out from the ones you can't.
            Text(word, style = style, color = c.ink, modifier = Modifier.drawBehind { (size.height + 1.dp.toPx()).let { y -> drawLine(c.limeDeep, Offset(1.5.dp.toPx(), y), Offset(size.width - 1.5.dp.toPx(), y), 3.dp.toPx(), StrokeCap.Round) } })
        }
        Text("$after ", style = style.copy(fontWeight = FontWeight(500)), color = c.muted)
    }
}

@Composable
private fun Choices(title: String, content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 18.dp)) {
    Text(title, style = Type.h2, color = Leftover.colors.ink)
    Spacer(Modifier.height(12.dp))
    content()
}

@Composable
private fun Choice(text: String, on: Boolean, onPick: () -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth().clip(Radius.md).selectable(on, role = Role.RadioButton, onClick = onPick).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
        if (on) Icon(LeftoverIcons.Check, null, tint = c.ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun DayCell(day: Int, on: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val c = Leftover.colors
    Box(
        modifier.padding(2.dp).clip(Radius.md).background(if (on) c.chipSelected else Color.Transparent).selectable(on, role = Role.RadioButton, onClick = onPick).semantics { contentDescription = UiFormat.ordinal(day) },
        contentAlignment = Alignment.Center,
    ) { Text("$day", style = Type.bodyStrong, color = if (on) c.onChipSelected else c.ink) }
}
