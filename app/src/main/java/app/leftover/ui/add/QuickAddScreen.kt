package app.leftover.ui.add

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import app.leftover.data.db.TxSource
import app.leftover.domain.SmsPolicy
import app.leftover.domain.toLocalDate
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.asImageBitmap
import app.leftover.data.db.TemplateEntity
import androidx.compose.foundation.background
import app.leftover.ui.components.Divider
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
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

private val kinds = listOf("Expense", "Income", "Transfer", "Split")

/**
 * The fast-entry screen: amount first on a custom keypad, then a category, then Save.
 * It also serves as the "Income" entry from the home-screen widget by passing [initialKind].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddScreen(
    snapshot: Snapshot,
    onClose: () -> Unit,
    onSave: (TransactionEntity, Toast, Set<Long>) -> Unit,
    onAddTag: (String) -> Unit,
    onAddCategory: (String, CategoryKind) -> Unit,
    onSaveTemplate: (TemplateEntity) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    initialKind: String = "Expense",
    draft: EntryDraft? = null,
    onOpenVoice: () -> Unit = {},
    onOpenSplit: () -> Unit = {},
) {
    val c = Leftover.colors
    val ledger = snapshot.ledger
    var kind by rememberSaveable { mutableStateOf(initialKind) }
    var digits by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var toAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var daysAgo by rememberSaveable { mutableStateOf(0) }
    var merchant by rememberSaveable { mutableStateOf("") }
    var receipt by rememberSaveable { mutableStateOf<String?>(null) }
    // Set when the entry came from a screenshot: what was read, and the time the payment was made.
    var scanned by remember { mutableStateOf<EntryDraft?>(null) }
    var scannedTime by rememberSaveable { mutableStateOf<Int?>(null) }
    var reading by remember { mutableStateOf(false) }

    /** Fills the form from a read screenshot. The person checks everything before saving. */
    fun apply(d: EntryDraft) {
        scanned = d
        receipt = d.receipt ?: receipt
        if (d.income) kind = "Income"
        // Quick add keeps whole rupees, so ₹1,250.50 comes in as 1,251.
        d.amount?.let { digits = ((it + 50) / 100).coerceAtMost(9_999_999).toString() }
        if (d.merchant.isNotBlank()) merchant = d.merchant
        if (d.note.isNotBlank() && note.isBlank()) note = d.note
        d.date?.let { daysAgo = java.time.temporal.ChronoUnit.DAYS.between(it, LocalDate.now()).toInt().coerceAtLeast(0) }
        scannedTime = d.time?.toSecondOfDay()
        if (!d.income && d.merchant.isNotBlank()) {
            categoryId = SmsPolicy.categoryFor(d.merchant, snapshot.transactions)
                ?: SmsPolicy.ruleCategory(d.merchant, snapshot.rules.map { it.pattern to it.categoryId })
                ?: categoryId
        }
    }
    var draftApplied by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(draft) { if (draft != null && !draftApplied) { apply(draft); draftApplied = true } }
    var tagIds by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    var newTag by rememberSaveable { mutableStateOf<String?>(null) }
    var waitingForTag by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var savedAsTemplate by rememberSaveable { mutableStateOf(false) }
    var newCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var waitingForCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(snapshot.categories) {
        waitingForCategory?.let { name -> snapshot.categories.firstOrNull { it.name.equals(name, true) }?.let { categoryId = it.id; waitingForCategory = null } }
    }
    // A tag made here appears in the list a moment later; pick it as soon as it does.
    LaunchedEffect(snapshot.tags) {
        waitingForTag?.let { name -> snapshot.tags.firstOrNull { it.name.equals(name, true) }?.let { tagIds = tagIds + it.id; waitingForTag = null } }
    }

    val spendAccounts = snapshot.accounts.filter { it.type != app.leftover.data.db.AccountType.SAVINGS && !it.archived }
    val fromAccount = spendAccounts.firstOrNull { it.id == accountId } ?: spendAccounts.firstOrNull()
    val toAccount = spendAccounts.firstOrNull { it.id == toAccountId && it.id != fromAccount?.id } ?: spendAccounts.firstOrNull { it.id != fromAccount?.id }
    // Categories you used most recently come first, so the usual one is a tap away.
    val lastUsed = remember(snapshot.transactions) {
        val order = HashMap<Long, Int>()
        snapshot.transactions.sortedByDescending { it.occurredAt }.forEachIndexed { i, tx -> tx.categoryId?.let { order.putIfAbsent(it, i) } }
        order
    }
    val categories = snapshot.categories.filter { !it.hidden && it.kind == if (kind == "Income") CategoryKind.INCOME else CategoryKind.EXPENSE }
        .sortedWith(compareBy({ lastUsed[it.id] ?: Int.MAX_VALUE }, { it.sortOrder }))
    val selectedCategory = categories.firstOrNull { it.id == categoryId }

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

    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BackButton(onClose, "Close", close = true)
            Text("Add", style = Type.h2, color = c.ink, modifier = Modifier.weight(1f))
            app.leftover.ui.components.IconTile(LeftoverIcons.Mic, onOpenVoice, "Say it instead")
        }
        Spacer(Modifier.height(10.dp))
        // Split hands over to the split-bill page, where the people and shares are chosen.
        Segmented(kinds, kind, { if (it == "Split") onOpenSplit() else { kind = it; categoryId = null } }, Modifier.fillMaxWidth())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(10.dp))
            AmountDisplay(digits, sign = if (kind == "Income") "+" else if (kind == "Expense" && digits.isNotEmpty()) "−" else "", signColor = if (kind == "Income") c.positive else c.muted)
            Spacer(Modifier.height(8.dp))
            val hidden = snapshot.settings.hideBalances
            val over = kind == "Expense" && if (daysAgo == 0) app.leftover.domain.SafeTodayCopy.goesOver(safe, amount) else after < 0
            Text(
                text = when {
                    kind == "Transfer" -> "Transfers don't change what you can spend"
                    kind == "Expense" && daysAgo == 0 -> app.leftover.domain.SafeTodayCopy.impact(safe, amount, hidden)
                    hidden -> "Left to spend updates when you save"
                    else -> "Left to spend: ${Money.format(before)} → ${Money.format(after)}"
                },
                style = Type.captionBold, color = if (over) c.emberText else c.ink,
                modifier = Modifier.align(Alignment.CenterHorizontally).clip(Radius.pill).background(if (over) c.emberBg else c.track).padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Spacer(Modifier.height(14.dp))
            if (kind == "Expense" && snapshot.templates.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(snapshot.templates, key = { it.id }) { t ->
                        Chip("${t.name} · ${Money.format(t.amount)}", false, {
                            digits = (t.amount / 100).toString(); categoryId = t.categoryId; merchant = t.merchant; t.accountId?.let { accountId = it }; if (note.isBlank()) note = ""
                        }, icon = LeftoverIcons.Plus, onLongClick = { deleting = t.id })
                    }
                }
                deleting?.let { id ->
                    val t = snapshot.templates.firstOrNull { it.id == id }
                    if (t != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth().clip(Radius.md).background(c.emberBg).padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Delete “${t.name}”?", style = Type.captionBold, color = c.emberText, modifier = Modifier.weight(1f))
                            Chip("Keep", false, { deleting = null })
                            Chip("Delete", true, { onDeleteTemplate(id); deleting = null })
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (needsCategory) {
                // One line you swipe along, instead of four wrapped lines: the whole form then fits above the keypad.
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat -> Chip(cat.name, categoryId == cat.id, { categoryId = cat.id }, icon = LeftoverIcons.forKey(cat.icon)) }
                    Chip("New", false, { newCategory = if (newCategory == null) "" else null }, icon = LeftoverIcons.Plus, dashed = true)
                }
                newCategory?.let { name ->
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { NoteField(name, hint = "Name this category") { newCategory = it.take(20) } }
                        Chip("Add", true, {
                            if (name.isNotBlank() && categories.none { it.name.equals(name.trim(), true) }) {
                                onAddCategory(name.trim(), if (kind == "Income") CategoryKind.INCOME else CategoryKind.EXPENSE)
                                waitingForCategory = name.trim(); newCategory = null
                            }
                        })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // Account and date share one card: a label column on the left, the same edges as the fields below.
            Column(Modifier.fillMaxWidth().clip(Radius.lg).background(c.surface).border(1.dp, c.hairline, Radius.lg).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AccountRow(if (kind == "Transfer") "From" else if (kind == "Income") "Received in" else "Paid from", spendAccounts.map { it.id to it.name }, fromAccount?.id) { accountId = it }
                if (kind == "Transfer") {
                    AccountRow("To", spendAccounts.filter { it.id != fromAccount?.id }.map { it.id to it.name }, toAccount?.id) { toAccountId = it }
                }
                Divider()
                DateStrip(daysAgo, onPick = { daysAgo = it }, onOther = { pickingDate = true })
            }
            if (pickingDate) {
                val todayUtc = LocalDate.now().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                val state = androidx.compose.material3.rememberDatePickerState(
                    initialSelectedDateMillis = LocalDate.now().minusDays(daysAgo.toLong()).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                    selectableDates = object : androidx.compose.material3.SelectableDates {
                        override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
                    },
                )
                androidx.compose.material3.DatePickerDialog(
                    onDismissRequest = { pickingDate = false },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            state.selectedDateMillis?.let { ms ->
                                val picked = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                                daysAgo = java.time.temporal.ChronoUnit.DAYS.between(picked, LocalDate.now()).toInt().coerceAtLeast(0)
                            }
                            pickingDate = false
                        }) { Text("Done") }
                    },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
                ) { androidx.compose.material3.DatePicker(state = state) }
            }
            Spacer(Modifier.height(12.dp))
            NoteField(note) { note = it }
            // Receipt, tags and templates are used now and then: one row opens them, so the usual spend is amount, category, save.
            var more by rememberSaveable { mutableStateOf(false) }
            val showMore = more || receipt != null || scanned != null || tagIds.isNotEmpty() || newTag != null || deleting != null
            if (kind != "Transfer" && !showMore) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(Radius.md).clickable(role = androidx.compose.ui.semantics.Role.Button) { more = true }.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(LeftoverIcons.Plus, null, tint = c.muted, modifier = Modifier.size(16.dp))
                    Text("Receipt, tags or a template", style = Type.captionBold, color = c.muted)
                }
            }
            if (kind != "Transfer" && showMore) {
                Spacer(Modifier.height(12.dp))
                ScreenshotRow(
                    receipt, scanned, reading, amount, ledger,
                    onReading = { reading = it }, onRead = ::apply,
                    onRemove = { receipt = null; scanned = null; scannedTime = null },
                )
            }
            if (kind != "Transfer" && showMore) {
                Spacer(Modifier.height(8.dp))
                // Label and chips on one line, with the label in the same column as "Paid from".
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tags", style = Type.captionBold, color = c.muted, modifier = Modifier.width(78.dp).padding(start = 4.dp))
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.tags.forEach { tag -> Chip("#${tag.name}", tag.id in tagIds, { tagIds = if (tag.id in tagIds) tagIds - tag.id else tagIds + tag.id }, role = androidx.compose.ui.semantics.Role.Checkbox) }
                    Chip(if (newTag == null) "New tag" else "Cancel", false, { newTag = if (newTag == null) "" else null }, icon = if (newTag == null) LeftoverIcons.Plus else null)
                }
                }
                newTag?.let { name ->
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().height(48.dp).clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md).padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            if (name.isEmpty()) Text("goa, wedding, birthday", style = Type.body, color = c.muted)
                            BasicTextField(name, { newTag = it.filter { ch -> ch.isLetterOrDigit() || ch == ' ' }.take(20) }, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Chip("Add", true, { if (name.isNotBlank()) { onAddTag(name.trim()); waitingForTag = name.trim(); newTag = null } })
                    }
                }
            }
            if (showMore && kind == "Expense" && amount > 0 && selectedCategory != null && !savedAsTemplate) {
                Spacer(Modifier.height(12.dp))
                Chip("Save as a template", false, {
                    onSaveTemplate(TemplateEntity(name = note.trim().ifBlank { selectedCategory.name }.take(20), amount = amount, categoryId = selectedCategory.id, merchant = merchant.ifBlank { note.trim() }, accountId = fromAccount?.id))
                    savedAsTemplate = true
                }, icon = LeftoverIcons.Plus)
            } else if (savedAsTemplate) {
                Spacer(Modifier.height(12.dp))
                Text("Saved. Tap it any time from the row at the top.", style = Type.small, color = c.muted)
            }
        }
        Spacer(Modifier.height(10.dp))
        Keypad({ digits = KeypadInput.press(digits, it) }, keyHeight = 50.dp)
        Spacer(Modifier.height(12.dp))
        LButton(
            kind = app.leftover.ui.components.ButtonKind.Lime,
            text = when {
                amount <= 0 -> "Enter an amount"
                needsCategory && selectedCategory == null -> "Pick a category"
                kind == "Expense" -> "Save ${Money.format(amount)} · ${selectedCategory?.name}"
                kind == "Income" -> "Save income ${Money.format(amount)}"
                else -> "Save transfer ${Money.format(amount)}"
            },
            enabled = ready,
            onClick = {
                val zone = ZoneId.systemDefault()
                val at = scannedTime?.let { java.time.LocalTime.ofSecondOfDay(it.toLong()) } ?: java.time.LocalTime.now()
                val moment = LocalDate.now().minusDays(daysAgo.toLong()).atTime(at).atZone(zone).toInstant().toEpochMilli()
                val type = when (kind) { "Income" -> TxType.INCOME; "Transfer" -> TxType.TRANSFER; else -> TxType.EXPENSE }
                val tx = TransactionEntity(
                    type = type, amount = amount, accountId = fromAccount!!.id,
                    toAccountId = if (type == TxType.TRANSFER) toAccount?.id else null,
                    categoryId = selectedCategory?.id, merchant = merchant, note = note.trim(), occurredAt = moment,
                    receiptFile = receipt, source = if (scanned?.read == true) TxSource.SCAN else TxSource.MANUAL,
                )
                val title = when (type) {
                    TxType.EXPENSE -> "Saved ${Money.format(amount)} · ${selectedCategory?.name}"
                    TxType.INCOME -> "Saved income ${Money.format(amount)}"
                    else -> "Saved transfer ${Money.format(amount)}"
                }
                val sub = if (type == TxType.TRANSFER) "Left to spend unchanged" else "${Money.format(after)} left to spend"
                onSave(tx, Toast(title, sub), tagIds)
            },
        )
    }
}

@Composable
private fun AccountRow(label: String, options: List<Pair<Long, String>>, selectedId: Long?, onSelect: (Long) -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = Type.captionBold, color = c.muted, modifier = Modifier.width(78.dp))
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (id, name) -> Chip(name, id == selectedId, { onSelect(id) }, icon = LeftoverIcons.forKey(if (name.contains("cash", true)) "cash" else if (name.contains("card", true)) "card" else "bank")) }
        }
    }
}

/**
 * "Read a payment screenshot": pick one, and its amount, payee, date and reference fill the form. Once read, shows the
 * screenshot with what was found, any warning (a failed payment, a possible duplicate), and a way to remove it.
 */
@Composable
private fun ScreenshotRow(
    receipt: String?, scanned: EntryDraft?, reading: Boolean, amount: Long, ledger: app.leftover.domain.Ledger,
    onReading: (Boolean) -> Unit, onRead: (EntryDraft) -> Unit, onRemove: () -> Unit,
) {
    val c = Leftover.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var preview by androidx.compose.runtime.remember(receipt) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(receipt) {
        preview = receipt?.let { name -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.leftover.data.ReceiptStore.thumbnail(context, name, side = 240)?.asImageBitmap() } }
    }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            onReading(true)
            val d = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { ScreenshotIntake.read(context, uri, null) }
            onReading(false)
            onRead(d)
        }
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
        // Same amount within a day of this one already in the books, most likely from a bank text.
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
                            !d.read -> "Couldn't read this screenshot"
                            d.app.isNotBlank() -> "Read from your ${d.app} screenshot"
                            else -> "Read from your screenshot"
                        },
                        style = Type.captionBold, color = c.ink,
                    )
                    Text(
                        when {
                            d == null -> "Kept with this entry as its receipt."
                            !d.read -> "Type the amount and pick a category. The screenshot stays as the receipt."
                            else -> listOfNotNull(
                                d.amount?.let { "amount" }, d.merchant.takeIf { it.isNotBlank() }?.let { "who you paid" },
                                d.date?.let { "date" }, d.note.takeIf { it.isNotBlank() }?.let { "UPI ref" },
                            ).joinToString(", ").replaceFirstChar(Char::titlecase) + " filled in. Check them before saving."
                        },
                        style = Type.small, color = c.muted,
                    )
                }
                Text("Remove", style = Type.captionBold, color = c.emberText, modifier = Modifier.clip(Radius.sm).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onRemove).padding(8.dp))
            }
            when {
                d?.status == app.leftover.domain.ScreenshotStatus.FAILED -> Warning("This screenshot says the payment failed. Only save it if money actually left your account.")
                d?.status == app.leftover.domain.ScreenshotStatus.PENDING -> Warning("This payment was still pending. Save it once it goes through.")
                duplicate -> Warning("You already have an entry for this amount around this date, maybe from a bank text. Check it isn't the same payment.")
                d?.income == true -> Text("Marked as income. If a friend paid you back, record it in Split instead.", style = Type.small, color = c.muted)
            }
        }
    } else {
        Chip("Read a payment screenshot", false, {
            picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
        }, icon = LeftoverIcons.Plus, role = androidx.compose.ui.semantics.Role.Button)
    }
}

@Composable
private fun Warning(text: String) {
    val c = Leftover.colors
    Text(text, style = Type.small, color = c.emberText, modifier = Modifier.fillMaxWidth().clip(Radius.sm).background(c.emberBg).padding(10.dp))
}

/** The last six days as one row of taps, today on the right, plus a calendar for anything older. */
@Composable
private fun DateStrip(daysAgo: Int, onPick: (Int) -> Unit, onOther: () -> Unit) {
    val c = Leftover.colors
    val today = LocalDate.now()
    val dayName = java.time.format.DateTimeFormatter.ofPattern("EEE", java.util.Locale.ENGLISH)
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (5 downTo 0).forEach { back ->
            val date = today.minusDays(back.toLong())
            val selected = daysAgo == back
            Column(
                Modifier.weight(1f).heightIn(min = 56.dp).clip(Radius.md).background(if (selected) c.chipSelected else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { onPick(back) }
                    .semantics { contentDescription = if (back == 0) "Today" else if (back == 1) "Yesterday" else "${dayName.format(date)} ${date.dayOfMonth}" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(date.dayOfMonth.toString(), style = Type.bodyExtra, color = if (selected) c.onChipSelected else c.ink)
                Text(if (back == 0) "today" else dayName.format(date).lowercase(), style = Type.small, color = if (selected) c.onChipSelected else c.muted)
            }
        }
        val older = daysAgo > 5
        Box(
            Modifier.size(width = 52.dp, height = 56.dp).clip(Radius.md).background(if (older) c.chipSelected else c.surfaceAlt)
                .clickable(role = Role.Button, onClickLabel = "Pick an older date", onClick = onOther),
            contentAlignment = Alignment.Center,
        ) {
            if (older) Text(UiFormat.dayMonth(today.minusDays(daysAgo.toLong())), style = Type.smallBold, color = c.onChipSelected, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            else Icon(LeftoverIcons.Calendar, "Pick an older date", tint = c.ink, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun NoteField(value: String, hint: String = "Add a note (optional)", onChange: (String) -> Unit) {
    val c = Leftover.colors
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LeftoverIcons.List, null, tint = c.muted, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, style = Type.body, color = c.muted)
            BasicTextField(value, onChange, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }
}
