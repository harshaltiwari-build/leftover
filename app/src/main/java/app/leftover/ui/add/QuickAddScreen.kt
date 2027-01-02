package app.leftover.ui.add

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.stateDescription
import app.leftover.data.db.CategoryEntity
import app.leftover.domain.CategoryPick
import app.leftover.domain.CategoryShelf
import app.leftover.domain.QuickPicks
import app.leftover.ui.components.DateSheet
import app.leftover.ui.components.NewCategorySheet
import app.leftover.ui.components.PickTile
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import app.leftover.data.db.canSpend
import androidx.activity.compose.BackHandler
import app.leftover.ui.components.SheetHandle
import app.leftover.ui.components.sheet
import app.leftover.ui.components.RisingSheet
import app.leftover.ui.theme.Motion
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.semantics.selected
import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import app.leftover.data.db.TxSource
import app.leftover.domain.SmsPolicy
import app.leftover.domain.toLocalDate
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.asImageBitmap
import app.leftover.data.db.TemplateEntity
import app.leftover.domain.EntryTime
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.CategoryKind
import app.leftover.ui.UiFormat
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.AmountCalculator
import app.leftover.domain.KeypadInput
import app.leftover.domain.Money
import app.leftover.ui.Toast
import app.leftover.ui.components.AmountDisplay
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Keypad
import app.leftover.ui.components.LButton
import app.leftover.ui.components.Segmented
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.LocalDate
import java.time.ZoneId

private val kinds = listOf("Expense", "Income", "Transfer")

/**
 * The fast-entry screen: amount first on a custom keypad, then a category, then Save.
 * It also serves as the "Income" entry from the home-screen widget by passing [initialKind], and corrects a saved entry when
 * that is passed as [editing].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddScreen(
    snapshot: Snapshot,
    onClose: () -> Unit,
    onSave: (TransactionEntity, Toast, Set<Long>) -> Unit,
    onAddTag: (String) -> Unit,
    onAddCategory: (CategoryEntity) -> Unit,
    onSaveTemplate: (TemplateEntity) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onUpdateTemplate: (TemplateEntity) -> Unit = {},
    initialKind: String = "Expense",
    draft: EntryDraft? = null,
    onOpenVoice: () -> Unit = {},
    onOpenImport: () -> Unit = {},
    editing: TransactionEntity? = null,
    onAddAccount: (() -> Unit)? = null,
) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    val firstKind = when (editing?.type) { null -> initialKind; TxType.INCOME -> "Income"; TxType.TRANSFER -> "Transfer"; else -> "Expense" }
    var kind by rememberSaveable { mutableStateOf(firstKind) }
    // What was typed, which can be a sum ("450+36"); [digits] is the amount it comes to.
    val firstTyped = editing?.let { Money.toInput(it.amount) }.orEmpty()
    var typed by rememberSaveable { mutableStateOf(firstTyped) }
    val digits = AmountCalculator.digits(typed)
    var categoryId by rememberSaveable { mutableStateOf(editing?.categoryId) }
    var accountId by rememberSaveable { mutableStateOf(editing?.accountId) }
    var toAccountId by rememberSaveable { mutableStateOf(editing?.toAccountId) }
    var note by rememberSaveable { mutableStateOf(editing?.note.orEmpty()) }
    val firstDaysAgo = remember(editing) { editing?.let { java.time.temporal.ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(it.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate(), LocalDate.now()).toInt() } ?: 0 }
    var daysAgo by rememberSaveable { mutableStateOf(firstDaysAgo) }
    var merchant by rememberSaveable { mutableStateOf(editing?.merchant.orEmpty()) }
    var receipt by rememberSaveable { mutableStateOf<String?>(null) }
    // The second of the day it happened: read from a screenshot, or picked. Null is now.
    val firstClock = remember(editing) { editing?.let { EntryTime.timeOf(it.occurredAt).toSecondOfDay() } }
    var clock by rememberSaveable { mutableStateOf(firstClock) }
    // What was read, when the entry came from a screenshot.
    var scanned by remember { mutableStateOf<EntryDraft?>(null) }
    var reading by remember { mutableStateOf(false) }
    // The keypad gives way to the things used now and then: other ways in, receipt, tags, templates.
    var details by rememberSaveable { mutableStateOf(false) }

    /** Fills the form from a read screenshot. The person checks everything before saving. */
    fun apply(d: EntryDraft) {
        scanned = d
        receipt = d.receipt ?: receipt
        if (d.income) kind = "Income"
        d.amount?.let { typed = Money.toInput(it.coerceAtMost(999_999_999)); details = true }
        if (d.merchant.isNotBlank()) merchant = d.merchant
        if (d.note.isNotBlank() && note.isBlank()) note = d.note
        d.date?.let { daysAgo = java.time.temporal.ChronoUnit.DAYS.between(it, LocalDate.now()).toInt().coerceAtLeast(0) }
        clock = d.time?.toSecondOfDay()
        if (!d.income && d.merchant.isNotBlank()) {
            categoryId = SmsPolicy.categoryFor(d.merchant, snapshot.transactions)
                ?: SmsPolicy.ruleCategory(d.merchant, snapshot.rules.map { it.pattern to it.categoryId })
                // A place Leftover knows, like Swiggy. Anything it would only be guessing at is left for you to pick.
                ?: app.leftover.domain.CategoryGuess.of(d.merchant, false, snapshot.categories, snapshot.transactions)?.takeIf { it.sure }?.category?.id
                ?: categoryId
        }
    }
    val pickScreenshot = rememberScreenshotPicker(onReading = { reading = it; if (it) details = true }, onRead = ::apply)
    var draftApplied by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(draft) { if (draft != null && !draftApplied) { apply(draft); draftApplied = true } }
    val firstTags = remember(editing) { snapshot.txTags.filter { it.transactionId == editing?.id }.map { it.tagId }.toSet() }
    var tagIds by rememberSaveable { mutableStateOf(firstTags) }
    var newTag by rememberSaveable { mutableStateOf<String?>(null) }
    var waitingForTag by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var savedAsTemplate by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var newCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var waitingForCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(snapshot.categories) {
        waitingForCategory?.let { name -> snapshot.categories.firstOrNull { it.name.equals(name, true) }?.let { categoryId = it.id; waitingForCategory = null } }
    }
    // A tag made here appears in the list a moment later; pick it as soon as it does.
    LaunchedEffect(snapshot.tags) {
        waitingForTag?.let { name -> snapshot.tags.firstOrNull { it.name.equals(name, true) }?.let { tagIds = tagIds + it.id; waitingForTag = null } }
    }

    // An entry being corrected keeps the account and category it has, even ones you've since hidden.
    val spendAccounts = snapshot.accounts.filter { !it.archived && (it.type.canSpend || (kind == "Transfer" && it.type != app.leftover.data.db.AccountType.SAVINGS)) }.let { usual ->
        usual + (snapshot.accounts + snapshot.hiddenAccounts).filter { a -> editing != null && (a.id == editing.accountId || a.id == editing.toAccountId) && usual.none { it.id == a.id } }
    }
    val fromAccount = spendAccounts.firstOrNull { it.id == accountId } ?: spendAccounts.firstOrNull()
    val toAccount = spendAccounts.firstOrNull { it.id == toAccountId && it.id != fromAccount?.id } ?: spendAccounts.firstOrNull { it.id != fromAccount?.id }
    val categories = snapshot.categories.filter { (!it.hidden || it.id == editing?.categoryId) && it.kind == if (kind == "Income") CategoryKind.INCOME else CategoryKind.EXPENSE }
    val selectedCategory = categories.firstOrNull { it.id == categoryId }

    val ideas = remember(snapshot.categories, kind) { if (kind == "Income") emptyList() else CategoryShelf.ideas(snapshot.categories) }
    // What's picked now, and the four tiles, which always include it.
    val picked = selectedCategory?.let { CategoryPick(it, merchant) }
    val usual = remember(snapshot.transactions, categories) { QuickPicks.of(snapshot.transactions, categories) }
    val tiles = if (picked == null || picked in usual) usual else usual.take(3) + picked
    /** A place also names the entry. What a screenshot read stays unless you pick another place. */
    fun pick(p: CategoryPick) {
        if (p.category.id != 0L) categoryId = p.category.id
        else { onAddCategory(p.category); waitingForCategory = p.category.name }
        if (p.place.isNotEmpty()) merchant = p.place else if (scanned == null) merchant = ""
        choosing = false
    }

    val amount = KeypadInput.toPaise(digits)
    val safe = remember(ledger) { app.leftover.domain.SafeToday.of(ledger) }
    val before = ledger.leftToSpend.left
    val after = when (kind) {
        "Expense" -> before - amount
        "Income" -> before + amount
        else -> before
    }
    val needsCategory = kind != "Transfer"
    val ready = amount > 0 && fromAccount != null && (!needsCategory || selectedCategory != null) && (kind != "Transfer" || toAccount != null)

    // The keypad's other side: other ways to add, and what's only wanted now and then.
    val detailsPanel = @Composable {
        Column(Modifier.fillMaxWidth().heightIn(min = 232.dp, max = 300.dp).verticalScroll(rememberScrollState()).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (editing != null) Unit
            else if (receipt == null && scanned == null && !reading) {
                Text("Other ways to add", style = Type.caption, color = c.muted)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Say it", false, onOpenVoice, icon = LeftoverIcons.Mic, role = Role.Button)
                    Chip("Screenshot", false, pickScreenshot, icon = LeftoverIcons.Image, role = Role.Button)
                    Chip("Statement", false, onOpenImport, icon = LeftoverIcons.Import, role = Role.Button)
                }
            } else if (kind != "Transfer") {
                ScreenshotRow(
                    receipt, scanned, reading, amount, ledger,
                    onPick = pickScreenshot,
                    onRemove = { receipt = null; scanned = null; clock = firstClock },
                )
            }
            if (kind != "Transfer") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Trip", style = Type.captionBold, color = c.muted, modifier = Modifier.padding(end = 4.dp))
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.tags.forEach { tag -> Chip(tag.name, tag.id in tagIds, { tagIds = if (tag.id in tagIds) tagIds - tag.id else tagIds + tag.id }, role = androidx.compose.ui.semantics.Role.Checkbox) }
                    Chip(if (newTag == null) "New trip" else "Cancel", false, { newTag = if (newTag == null) "" else null }, icon = if (newTag == null) LeftoverIcons.Plus else null)
                }
                }
                newTag?.let { name ->
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().height(48.dp).clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md).padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            if (name.isEmpty()) Text("Goa, wedding, house move", style = Type.body, color = c.muted)
                            BasicTextField(name, { newTag = it.filter { ch -> ch.isLetterOrDigit() || ch == ' ' }.take(20) }, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Chip("Add", true, { if (name.isNotBlank()) { onAddTag(name.trim()); waitingForTag = name.trim(); newTag = null } })
                    }
                }
            }
            if (editing == null && kind == "Expense" && amount > 0 && selectedCategory != null && !savedAsTemplate) {
                Chip("Save as a template", false, {
                    onSaveTemplate(TemplateEntity(name = note.trim().ifBlank { selectedCategory.name }.take(20), amount = amount, categoryId = selectedCategory.id, merchant = merchant.ifBlank { note.trim() }, accountId = fromAccount?.id))
                    savedAsTemplate = true
                }, icon = LeftoverIcons.Plus)
            } else if (savedAsTemplate) Text("Saved. Tap it any time from the row under the amount.", style = Type.small, color = c.muted)
        }
    }

    // Which of account or second account is open for picking.
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val typing = WindowInsets.isImeVisible
    // Big keys where the phone is tall enough to leave the amount its room.
    val tall = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val keyHeight = if (tall >= 880) 70.dp else if (tall >= 800) 66.dp else if (tall >= 700) 58.dp else if (tall >= 640) 52.dp else 39.dp
    // Little room, or text made so large that there might as well be: a smaller amount keeps the account and date in view.
    val short = androidx.compose.ui.platform.LocalConfiguration.current.run { tall < 680 || tall / fontScale < 520 }
    // The three kinds are written large unless a narrow screen or large text would break "Transfer" in two.
    val roomy = androidx.compose.ui.platform.LocalConfiguration.current.run { screenWidthDp / fontScale >= 340 }
    // Leaving with something typed asks first; an empty page just closes.
    var asking by rememberSaveable { mutableStateOf(false) }
    val touched = if (editing == null) typed.isNotEmpty() || note.isNotBlank()
    else typed != firstTyped || kind != firstKind || note != editing.note || merchant != editing.merchant || categoryId != editing.categoryId || accountId != editing.accountId || toAccountId != editing.toAccountId || daysAgo != firstDaysAgo || clock != firstClock || tagIds != firstTags
    val leave = { if (touched) asking = true else onClose() }
    val focus = LocalFocusManager.current
    BackHandler(enabled = !asking && touched) { asking = true }
    app.leftover.ui.components.InkTops.Here()
    Box(Modifier.fillMaxSize()) {
    app.leftover.ui.components.InkGround()
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        // The amount is on ink; what it was for, and the keypad, are on the sheet under it.
        app.leftover.ui.theme.OnTop {
        val c = Leftover.colors
        Column(Modifier.weight(1f).padding(horizontal = 20.dp).padding(top = 12.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BackButton(leave, "Close", close = true)
        // As much room after it as the close button takes before it, so it sits in the middle. A narrow phone needs that room for the words.
        Segmented(kinds, kind, { kind = it; categoryId = null; picking = null; if (scanned == null) merchant = "" }, Modifier.weight(1f).padding(end = if (roomy && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 380) 54.dp else 0.dp), round = true, style = if (roomy) Type.addTab else Type.captionBold)
    }
    // The amount sits in the middle of the room there is, and scrolls when there isn't enough.
    BoxWithConstraints(Modifier.weight(1f)) {
    val room = maxHeight
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = room).padding(vertical = if (short) 2.dp else 12.dp), verticalArrangement = Arrangement.Center) {
        AmountDisplay(digits, sum = if (AmountCalculator.isSum(typed)) AmountCalculator.display(typed) else "", sign = if (kind == "Income") "+" else "", signColor = c.positive, big = if (short) Type.display36 else Type.addAmount)
        Spacer(Modifier.height(if (short) 0.dp else 10.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            PickPill(if (kind == "Transfer") "From" else null, fromAccount?.name ?: "No account", picking == "from", says = if (kind == "Income") "Received in" else "Paid from") { focus.clearFocus(); picking = "from" }
            if (kind == "Transfer") PickPill("To", toAccount?.name ?: "Pick one", picking == "to") { focus.clearFocus(); picking = "to" }
            val day = when (daysAgo) { 0 -> "Today"; 1 -> "Yesterday"; else -> UiFormat.dayMonth(LocalDate.now().minusDays(daysAgo.toLong())) }
            PickPill(null, day, false, says = "Date") { focus.clearFocus(); pickingDate = true }
            val at = clock?.let { java.time.LocalTime.ofSecondOfDay(it.toLong()) }
            PickPill(null, if (at != null) UiFormat.clock(at) else if (daysAgo == 0) "Now" else UiFormat.clock(java.time.LocalTime.now()), false, says = "Time") { focus.clearFocus(); pickingTime = true }
        }
        Spacer(Modifier.height(10.dp))
        val hidden = snapshot.settings.hideBalances
        val over = !ledger.needsBalance && editing == null && kind == "Expense" && if (daysAgo == 0) app.leftover.domain.SafeTodayCopy.goesOver(safe, amount) else after < 0
        // What it does to today comes up once there's an amount. Its line is kept free so nothing jumps.
        val says = animateFloatAsState(if (amount > 0) 1f else 0f, tween(220), label = "says")
        Text(
            text = when {
                amount <= 0 -> ""
                editing != null -> if (hidden || amount == editing.amount) "" else "It was ${Money.format(editing.amount, showPaise = true)}"
                kind == "Transfer" -> "Transfers don't change what you can spend"
                ledger.needsBalance -> ""
                kind == "Expense" && daysAgo == 0 -> app.leftover.domain.SafeTodayCopy.impact(safe, amount, hidden)
                hidden -> "Left to spend updates when you save"
                else -> "Left to spend: ${Money.format(before)} → ${Money.format(after)}"
            },
            style = Type.captionBold, color = if (over) c.emberText else c.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp).graphicsLayer { alpha = says.value },
        )
        if (editing == null && kind == "Expense" && snapshot.templates.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(snapshot.templates, key = { it.id }) { t ->
                    Chip("${t.name} · ${Money.format(t.amount)}", false, {
                        typed = Money.toInput(t.amount); categoryId = t.categoryId; merchant = t.merchant; t.accountId?.let { accountId = it }; if (note.isBlank()) note = ""
                    }, icon = LeftoverIcons.Plus, onLongClick = { deleting = t.id })
                }
            }
            deleting?.let { id ->
                val t = snapshot.templates.firstOrNull { it.id == id }
                if (t != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().clip(Radius.md).background(c.emberBg).padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("“${t.name}”", style = Type.captionBold, color = c.emberText, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Chip("Keep", false, { deleting = null })
                        Chip("Rename", false, { deleting = null; renaming = id })
                        Chip("Delete", true, { onDeleteTemplate(id); deleting = null })
                    }
                }
            }
        }
    }
    }
    // Always in reach, just above the sheet.
    NoteField(note, Modifier.padding(top = 4.dp, bottom = 14.dp)) { note = it }
}
        }
    Column(Modifier.fillMaxWidth().sheet().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 14.dp)) {
        SheetHandle(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp))
        if (needsCategory) {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                tiles.forEach { t -> PickTile(t.place.ifEmpty { t.category.name }, t == picked, { pick(t) }, Modifier.weight(1f), size = 50.dp, quiet = t != picked) { PickPicture(t, it) } }
                PickTile("All", false, { choosing = true }, Modifier.weight(1f), size = 50.dp, quiet = true, role = Role.Button) { size ->
                    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(c.track).semantics { contentDescription = "All categories" }, contentAlignment = Alignment.Center) {
                        Icon(LeftoverIcons.Grid, null, tint = c.ink, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        // The phone's own keyboard needs the room while you write a note. A new tag is typed in here, so then it stays.
        AnimatedVisibility(!typing || (details && newTag != null)) {
            AnimatedContent(details, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(110)) }, label = "keypad") { more ->
                if (more) detailsPanel()
                else Keypad({ typed = AmountCalculator.press(typed, it) }, Modifier.padding(bottom = 12.dp), keyHeight = keyHeight, calculator = true, canSum = typed.isNotEmpty(), style = Type.addKey)
            }
        }
        val keyboard = LocalSoftwareKeyboardController.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        // Turns the keypad over. While you write a note it puts the phone's keyboard away instead.
        val turn = animateFloatAsState(if (details && !typing) 180f else 0f, tween(Motion.ENTER_MS, easing = Motion.settle), label = "turn")
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(c.track).clickable(role = Role.Button) { if (typing) { focus.clearFocus(); keyboard?.hide() } else details = !details }
                .semantics { contentDescription = if (typing) "Hide keyboard" else if (details) "Back to the keypad" else "More options" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(LeftoverIcons.ChevronDown, null, tint = c.ink, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = turn.value })
            // Something is attached that the keypad is hiding.
            if (!details && (receipt != null || tagIds.isNotEmpty())) Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(8.dp).clip(CircleShape).background(c.ember))
        }
        LButton(
            // Says why it's faint to someone who can't see the ₹0.
            modifier = Modifier.weight(1f).semantics { if (amount <= 0) stateDescription = "Enter an amount first" },
            text = when {
                amount <= 0 -> if (AmountCalculator.isSum(typed)) "That sum isn't an amount" else "Save"
                needsCategory && selectedCategory == null -> "Pick a category"
                editing != null -> "Save changes"
                kind == "Expense" -> "Save ${Money.format(amount, showPaise = true)} · ${selectedCategory?.name}"
                kind == "Income" -> "Save income ${Money.format(amount, showPaise = true)}"
                else -> "Save transfer ${Money.format(amount, showPaise = true)}"
            },
            enabled = ready || (amount > 0 && needsCategory && selectedCategory == null),
            style = Type.addSave,
            onClick = {
                if (!ready) { choosing = true; return@LButton }
                if (editing != null && !touched) { onClose(); return@LButton }
                val now = java.time.LocalDateTime.now()
                val on = now.toLocalDate().minusDays(daysAgo.toLong())
                val at = clock?.let { java.time.LocalTime.ofSecondOfDay(it.toLong()) }
                val type = when (kind) { "Income" -> TxType.INCOME; "Transfer" -> TxType.TRANSFER; else -> TxType.EXPENSE }
                val tx = editing?.copy(
                    type = type, amount = amount, accountId = fromAccount!!.id, toAccountId = if (type == TxType.TRANSFER) toAccount?.id else null,
                    // Choosing another category or place lets go of the one it had.
                    categoryId = if (type == TxType.TRANSFER) null else selectedCategory?.id, merchant = if (type == TxType.TRANSFER) "" else merchant, note = note.trim(),
                    // The same day and minute keep the moment it had.
                    occurredAt = EntryTime.moved(editing.occurredAt, on, at ?: now.toLocalTime(), now),
                ) ?: TransactionEntity(
                    type = type, amount = amount, accountId = fromAccount!!.id,
                    toAccountId = if (type == TxType.TRANSFER) toAccount?.id else null,
                    categoryId = selectedCategory?.id, merchant = merchant, note = note.trim(), occurredAt = EntryTime.moment(on, at, now),
                    receiptFile = receipt, source = if (scanned?.read != true) TxSource.MANUAL else if (scanned?.fromText == true) TxSource.SMS else TxSource.SCAN,
                )
                val title = when (type) {
                    TxType.EXPENSE -> "Saved ${Money.format(amount, showPaise = true)} · ${selectedCategory?.name}"
                    TxType.INCOME -> "Saved income ${Money.format(amount, showPaise = true)}"
                    else -> "Saved transfer ${Money.format(amount, showPaise = true)}"
                }
                val sub = if (type == TxType.TRANSFER) "Left to spend unchanged" else if (ledger.needsBalance) "Add your balance to see what's left" else "${Money.format(after)} left to spend"
                onSave(tx, Toast(title, sub), tagIds)
            },
        )
        }
    }
    }
    val today = LocalDate.now()
    DateSheet(pickingDate, today.minusDays(daysAgo.toLong()), today, onPick = {
        daysAgo = java.time.temporal.ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0); pickingDate = false
        // Brought to today, a time still to come goes back to now.
        if (clock?.let { at -> EntryTime.ahead(it, java.time.LocalTime.ofSecondOfDay(at.toLong()), java.time.LocalDateTime.now()) } == true) clock = null
    }, onDismiss = { pickingDate = false })
    app.leftover.ui.components.TimeSheet(
        pickingTime, today.minusDays(daysAgo.toLong()), clock?.let { java.time.LocalTime.ofSecondOfDay(it.toLong()) } ?: java.time.LocalTime.now(),
        onPick = { clock = it.toSecondOfDay(); pickingTime = false }, onDismiss = { pickingTime = false },
    )
    snapshot.templates.firstOrNull { it.id == renaming }.let { t ->
        app.leftover.ui.components.RenameSheet(t != null, t?.name.orEmpty(), max = 20, others = snapshot.templates.filter { it.id != t?.id }.map { it.name }, onRename = { t?.let { old -> onUpdateTemplate(old.copy(name = it)) } }) { renaming = null }
    }
    val listed = remember { mutableStateOf("from") }
    // Kept while the sheet goes down, so its list doesn't change on the way.
    picking?.let { listed.value = it }
    val to = listed.value == "to"
    AccountSheet(
        picking != null, if (to) "To" else if (kind == "Income") "Received in" else if (kind == "Transfer") "From" else "Paid from", if (to) spendAccounts.filter { it.id != fromAccount?.id } else spendAccounts,
        (if (to) toAccount else fromAccount)?.id, ledger, snapshot.settings.hideBalances, onPick = { if (to) toAccountId = it else accountId = it; picking = null },
        onAdd = onAddAccount?.let { add -> { picking = null; add() } }, onDismiss = { picking = null },
    )
    CategoryPicker(choosing, categories, snapshot.transactions, ideas, picked, onPick = ::pick, onNew = { newCategory = it }, onDismiss = { choosing = false })
    NewCategorySheet(
        newCategory != null, if (kind == "Income") CategoryKind.INCOME else CategoryKind.EXPENSE, snapshot.categories, startName = newCategory.orEmpty(),
        onAdd = { pick(CategoryPick(it)); newCategory = null }, onDismiss = { newCategory = null },
    )
    DiscardSheet(asking, onKeep = { asking = false }, onDiscard = onClose, editing = editing != null)
    }
}

@Composable
internal fun DiscardSheet(asking: Boolean, onKeep: () -> Unit, onDiscard: () -> Unit, editing: Boolean = false) {
    val question = if (editing) "Discard your changes?" else "Discard what you entered?"
    var drawn by remember { mutableStateOf(asking) }
    if (asking) drawn = true
    if (!drawn) return
    val c = Leftover.colors
    RisingSheet(asking, onKeep, onGone = { drawn = false }, title = question) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(question, style = Type.h2, color = c.ink)
            Text(if (editing) "The entry stays as it was." else "Nothing has been saved yet.", style = Type.body, color = c.muted)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LButton("Discard", onDiscard, modifier = Modifier.weight(1f), kind = app.leftover.ui.components.ButtonKind.Outline, height = 52.dp)
                LButton("Keep editing", onKeep, modifier = Modifier.weight(1.4f), height = 52.dp)
            }
        }
    }
}

/** "Cash ⌄": a quiet word you tap to change. [says] tells a screen reader what it's for when there's no [label]. */
@Composable
private fun PickPill(label: String?, value: String, open: Boolean, says: String = "", onClick: () -> Unit) {
    val c = Leftover.colors
    val turn = animateFloatAsState(if (open) 180f else 0f, tween(Motion.ENTER_MS, easing = Motion.settle), label = "pick")
    Row(
        Modifier.heightIn(min = 44.dp).clip(Radius.pill).background(if (open) c.ink.copy(alpha = 0.07f) else Color.Transparent).clickable(role = Role.Button, onClick = onClick)
            .let { if (label == null) it.semantics { contentDescription = "$says $value" } else it }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (label != null) Text(label, style = Type.addPick, color = c.muted, maxLines = 1)
        Text(value, style = Type.addPick.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.ink, maxLines = 1)
        Icon(LeftoverIcons.ChevronDown, null, tint = c.muted, modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = turn.value })
    }
}

/** Where the money comes from or goes: every account with its balance, a tick on the one in use, and a way to add another. */
@Composable
private fun AccountSheet(open: Boolean, title: String, accounts: List<AccountEntity>, selectedId: Long?, ledger: app.leftover.domain.Ledger, hidden: Boolean, onPick: (Long) -> Unit, onAdd: (() -> Unit)?, onDismiss: () -> Unit) {
    app.leftover.ui.components.SheetWhile(open, onDismiss, title) {
        val c = Leftover.colors
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 12.dp)) {
            app.leftover.ui.components.SheetTitle(title, onDismiss)
            Spacer(Modifier.height(8.dp))
            accounts.forEach { account ->
                val on = account.id == selectedId
                AccountLine(LeftoverIcons.forKey(when (account.type) { AccountType.CASH -> "cash"; AccountType.CARD -> "card"; else -> "bank" }), account.name, Money.display(ledger.balance(account.id), hidden), on, { onPick(account.id) }) {
                    if (on) Icon(LeftoverIcons.Check, null, tint = c.onLime, modifier = Modifier.size(26.dp).clip(CircleShape).background(c.lime).padding(5.dp))
                }
            }
            if (onAdd != null) AccountLine(LeftoverIcons.Plus, "Add another account", "A bank, cash or a card", null, onAdd) {}
        }
    }
}

@Composable
private fun AccountLine(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, under: String, on: Boolean?, onClick: () -> Unit, end: @Composable () -> Unit) {
    val c = Leftover.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(Radius.md).clickable(role = if (on == null) Role.Button else Role.RadioButton, onClick = app.leftover.ui.theme.ticking(onClick))
            .semantics(mergeDescendants = true) { if (on != null) selected = on }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = c.ink, modifier = Modifier.size(44.dp).clip(Radius.sm).background(c.track).padding(11.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = Type.bodyExtra, color = c.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(under, style = Type.caption, color = c.muted)
        }
        end()
    }
}

/** Opens the photo picker; the screenshot you choose is read on the phone and handed to [onRead]. */
@Composable
private fun rememberScreenshotPicker(onReading: (Boolean) -> Unit, onRead: (EntryDraft) -> Unit): () -> Unit {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            onReading(true)
            val d = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { ScreenshotIntake.read(context, uri, null) }
            onReading(false)
            onRead(d)
        }
    }
    return { picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

/**
 * "Read a payment screenshot": pick one, and its amount, payee, date and reference fill the form. Once read, shows the
 * screenshot with what was found, any warning (a failed payment, a possible duplicate), and a way to remove it.
 */
@Composable
private fun ScreenshotRow(
    receipt: String?, scanned: EntryDraft?, reading: Boolean, amount: Long, ledger: app.leftover.domain.Ledger,
    onPick: () -> Unit, onRemove: () -> Unit,
) {
    val c = Leftover.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    var preview by androidx.compose.runtime.remember(receipt) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(receipt) {
        preview = receipt?.let { name -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.leftover.data.ReceiptStore.thumbnail(context, name, side = 240)?.asImageBitmap() } }
    }
    if (reading) {
        Row(Modifier.fillMaxWidth().clip(Radius.md).background(c.lavender).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = c.lavenderInk, strokeWidth = 2.dp)
            Column {
                Text("Reading your screenshot…", style = Type.captionBold, color = c.lavenderInk)
                Text("On your phone · usually a second or two", style = Type.small, color = c.lavenderMuted)
            }
        }
        return
    }
    val image = preview
    if (scanned != null || (receipt != null && image != null)) {
        val d = scanned
        // Same amount within a day of this one already in the books.
        val duplicate = d?.amount != null && amount > 0 && ledger.transactions.any { tx ->
            tx.amount == amount && tx.receiptFile != receipt && kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(tx.occurredAt.toLocalDate(), d.date ?: LocalDate.now())) <= 1
        }
        Column(Modifier.fillMaxWidth().clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (image != null) androidx.compose.foundation.Image(image, "Payment screenshot", modifier = Modifier.size(56.dp).clip(Radius.sm), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            d == null -> "Screenshot attached"
                            d.fromText -> if (d.read) "Read from the text you shared" else "No payment found in that text"
                            !d.read -> "Couldn't read this screenshot"
                            d.app.isNotBlank() -> "Read from your ${d.app} screenshot"
                            else -> "Read from your screenshot"
                        },
                        style = Type.captionBold, color = c.ink,
                    )
                    Text(
                        when {
                            d == null -> "Kept with this entry as its receipt."
                            !d.read -> "Type the amount and pick a category." + if (d.fromText) "" else " The screenshot stays as the receipt."
                            else -> app.leftover.domain.FilledIn.says(d.amount, d.merchant, d.income)
                        },
                        style = Type.small, color = c.muted,
                    )
                }
                Text("Remove", style = Type.captionBold, color = c.emberText, modifier = Modifier.clip(Radius.sm).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onRemove).padding(8.dp))
            }
            when {
                d?.status == app.leftover.domain.ScreenshotStatus.FAILED -> Warning("This screenshot says the payment failed. Only save it if money actually left your account.")
                d?.status == app.leftover.domain.ScreenshotStatus.PENDING -> Warning("This payment was still pending. Save it once it goes through.")
                duplicate -> Warning("You already have an entry for this amount around this date. Check it isn't the same payment.")
                d?.income == true -> Text("Marked as income. If a friend paid you back, record it in People instead.", style = Type.small, color = c.muted)
            }
        }
    } else {
        Chip("Read a payment screenshot", false, onPick, icon = LeftoverIcons.Plus, role = androidx.compose.ui.semantics.Role.Button)
    }
}

@Composable
private fun Warning(text: String) {
    val c = Leftover.colors
    Text(text, style = Type.small, color = c.emberText, modifier = Modifier.fillMaxWidth().clip(Radius.sm).background(c.emberBg).padding(10.dp))
}

@Composable
private fun NoteField(value: String, modifier: Modifier = Modifier, hint: String = "Add a note, like lunch with Riya", onChange: (String) -> Unit) {
    val c = Leftover.colors
    Box(modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Radius.pill).background(c.ink.copy(alpha = 0.07f)).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        // The picture follows the words: type "chai" and the cup appears.
        Box(Modifier.align(Alignment.CenterStart)) { app.leftover.ui.components.WordIcon(value, 22.dp) }
        if (value.isEmpty()) Text(hint, style = Type.addNote, color = c.muted, maxLines = 1)
        BasicTextField(
            value, onChange, textStyle = Type.addNote.copy(color = c.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, textAlign = TextAlign.Center), cursorBrush = SolidColor(c.ink), singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp),
        )
    }
}
