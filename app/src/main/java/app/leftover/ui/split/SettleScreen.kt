package app.leftover.ui.split

import app.leftover.domain.Scene
import app.leftover.ui.components.SceneHint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import app.leftover.domain.toLocalDate
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import app.leftover.ui.components.HeroCard
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.AccountType
import app.leftover.data.db.PersonEntity
import app.leftover.data.db.SettleDirection
import app.leftover.data.db.SettleMethod
import app.leftover.domain.Money
import app.leftover.domain.UpiLink
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.Banner
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type
import kotlin.math.abs

/**
 * Squares a balance with one friend. Paying by UPI shows a QR to save and pick in your UPI app, and the UPI id to copy.
 * Leftover can't see whether the payment went through, so it asks you before recording anything.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettleScreen(
    snapshot: Snapshot,
    personId: Long,
    suggested: Long?,
    onClose: () -> Unit,
    onUpdatePerson: (PersonEntity) -> Unit,
    groupId: Long? = null,
    onRecord: (amount: Long, direction: SettleDirection, method: SettleMethod, accountId: Long, covers: Set<Long>) -> Unit,
) {
    val c = Leftover.colors
    val context = LocalContext.current
    val book = snapshot.shared
    val hidden = snapshot.settings.hideBalances
    val person = book.person(personId)
    val balance = book.balanceWith(personId)
    val accounts = snapshot.accounts.filter { !it.archived && (it.type == AccountType.BANK || it.type == AccountType.CASH) }
    // Set once a payment is recorded, so the screen can say what happened instead of just closing.
    var recorded by rememberSaveable { mutableStateOf<Long?>(null) }

    if (person != null && recorded != null) {
        Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().navigationBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
        if (app.leftover.ui.components.LocalBuddy.current.keeping != null) app.leftover.ui.components.SceneBuddy(Scene.SETTLED, 130.dp)
        else Box(Modifier.size(84.dp).clip(Radius.xl).background(c.lime), contentAlignment = Alignment.Center) {
            Icon(LeftoverIcons.Check, null, tint = c.onLime, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(if (balance == 0L) "You and ${person.name} are settled" else "Recorded", style = Type.h1, color = c.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            (if (hidden) "The payment is saved." else "${Money.format(recorded ?: 0L, showPaise = true)} is saved.") +
                if (balance != 0L) " ${if (hidden) "Some is" else Money.format(abs(balance), showPaise = true) + " is"} still ${if (balance < 0) "owed to ${person.name}" else "owed to you"}." else "",
            style = Type.body, color = c.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        LButton("Done", onClose)
        }
        return
    }

    if (person == null || balance == 0L) {
        Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().padding(20.dp)) {
            BackButton(onClose, "Close", close = true)
        SceneHint(if (person == null) Scene.GONE else Scene.SETTLED, if (person == null) "This friend isn't here any more." else "You and ${person.name} are all settled up.")
        }
        return
    }

    val youPay = balance < 0
    val owed = abs(balance)
    var amountText by rememberSaveable(personId) { mutableStateOf(Money.toInput(suggested?.coerceAtMost(owed) ?: owed)) }
    var accountId by rememberSaveable { mutableStateOf(accounts.firstOrNull { it.type == AccountType.BANK }?.id ?: accounts.firstOrNull()?.id ?: -1L) }
    var method by rememberSaveable { mutableStateOf(SettleMethod.UPI) }
    var paying by rememberSaveable { mutableStateOf(false) }
    var upiDraft by rememberSaveable(personId) { mutableStateOf("") }

    // The bills this payment is for, if you say so. Ticking them fills in the amount.
    val bills = remember(book, personId, groupId) { book.billsToCover(personId, groupId) }
    var ticked by rememberSaveable(personId) { mutableStateOf(listOf<Long>()) }
    var showBills by rememberSaveable { mutableStateOf(false) }
    val tickedTotal = bills.filter { it.id in ticked }.sumOf { it.share }.coerceAtMost(owed)

    val amount = Money.parse(amountText) ?: 0L
    val amountError = when {
        ticked.isNotEmpty() && amount in 1 until tickedTotal -> "The bills you ticked come to ${Money.format(tickedTotal, showPaise = true)}. Untick one, or raise the amount."
        amountText.isNotBlank() && amount <= 0 -> "Enter an amount above zero"
        amount > owed -> "That's more than the ${Money.format(owed, showPaise = true)} owed"
        else -> null
    }
    val valid = amount in 1..owed && amount >= tickedTotal && accountId >= 0
    val direction = if (youPay) SettleDirection.YOU_PAID else SettleDirection.THEY_PAID
    val upiDraftError = if (upiDraft.isNotBlank() && !UpiLink.isValidId(upiDraft)) "That doesn't look like a UPI id, for example name@bank" else null

    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().clipToBounds().imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BackButton(onClose, "Close", close = true)
        Text("Settle up", style = Type.h2, color = c.ink, modifier = Modifier.weight(1f))
        app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.SETTLING, scrolled = { scroll.value })
    }
        Column(Modifier.weight(1f).padding(top = 12.dp).verticalScroll(scroll).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            HeroCard(spacing = 0.dp) { c ->
                Text(if (youPay) "You owe ${person.name}" else "${person.name} owes you", style = Type.caption, color = c.muted)
                Text(if (hidden) Money.HIDDEN else Money.format(owed, showPaise = true), style = Type.display36, color = c.heroNumber)
            }

            LabeledField(
                if (youPay) "Amount you're paying" else "Amount you received", amountText,
                "0", { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(10) }, KeyboardType.Decimal, prefix = "₹", error = amountError,
            )

            if (bills.isNotEmpty() && !paying) CoverBills(bills, ticked.toSet(), hidden, snapshot.today, open = showBills || ticked.isNotEmpty(), onOpen = { showBills = true }) { id ->
                ticked = if (id in ticked) ticked - id else ticked + id
                val sum = bills.filter { it.id in ticked }.sumOf { it.share }.coerceAtMost(owed)
                amountText = Money.toInput(if (ticked.isEmpty()) suggested?.coerceAtMost(owed) ?: owed else sum)
            }

            if (accounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(if (youPay) "Paid from" else "Received in")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        accounts.forEach { account -> Chip(account.name, accountId == account.id, { accountId = account.id }) }
                    }
                }
            }

            if (paying) {
                PayByUpi(person, amount, valid)
                Card(color = c.lavender, bordered = false, padding = PaddingValues(16.dp)) {
                    Text("Did the payment go through?", style = Type.bodyExtra, color = c.lavenderInk)
                    Text("Leftover can't see inside your UPI app, so it only records the payment once you confirm.", style = Type.small, color = c.lavenderMuted)
                }
                LButton("Yes, record it", enabled = valid, onClick = {
                    onRecord(amount, direction, SettleMethod.UPI, accountId, ticked.toSet())
                    recorded = amount
                })
                LButton("No, go back", kind = ButtonKind.Outline, height = 48.dp, onClick = { paying = false })
            } else if (youPay) {
                if (person.upiId == null) {
                    LabeledField("${person.name}'s UPI id", upiDraft, "name@bank", { upiDraft = it.trim().take(60) }, KeyboardType.Email, error = upiDraftError)
                    LButton("Save UPI id", enabled = upiDraft.isNotBlank() && upiDraftError == null, kind = ButtonKind.Outline, height = 48.dp, onClick = {
                        onUpdatePerson(person.copy(upiId = upiDraft.trim()))
                    })
                } else {
                    LButton("Pay ${Money.format(amount, showPaise = true)} with UPI", enabled = valid, onClick = { paying = true })
                }
                LButton("I paid another way", enabled = valid, kind = ButtonKind.Outline, height = 48.dp, onClick = {
                    onRecord(amount, direction, SettleMethod.CASH, accountId, ticked.toSet())
                    recorded = amount
                })
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("How did ${person.name} pay?")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("UPI", method == SettleMethod.UPI, { method = SettleMethod.UPI })
                        Chip("Cash", method == SettleMethod.CASH, { method = SettleMethod.CASH })
                    }
                }
                LButton("Record ${Money.format(amount, showPaise = true)} received", enabled = valid, onClick = {
                    onRecord(amount, direction, method, accountId, ticked.toSet())
                    recorded = amount
                })
                Text("Leftover can't ask a friend for money. Once they've paid you, record it here.", style = Type.small, color = c.muted)
            }
        }
    }
}

/** Ticks for the bills a payment is for. Folded away until asked for, because most people settle the whole balance. */
@Composable
private fun CoverBills(
    bills: List<app.leftover.domain.CoverableBill>, ticked: Set<Long>, hidden: Boolean, today: java.time.LocalDate,
    open: Boolean, onOpen: () -> Unit, onTick: (Long) -> Unit,
) {
    val c = Leftover.colors
    if (!open) {
        LButton("Choose which bills this covers", onOpen, kind = ButtonKind.Outline, height = 48.dp)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Which bills is this for?")
        Card(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
            bills.forEachIndexed { index, bill ->
                if (index > 0) app.leftover.ui.components.Divider()
                val on = bill.id in ticked
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(on, role = Role.Checkbox) { onTick(bill.id) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(24.dp).clip(Radius.xs).background(if (on) c.ink else Color.Transparent).border(1.5.dp, if (on) c.ink else c.muted, Radius.xs),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(LeftoverIcons.Check, null, tint = c.surface, modifier = Modifier.size(16.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(bill.title, style = Type.bodyStrong, color = c.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(app.leftover.ui.UiFormat.pastDay(bill.at.toLocalDate(), today), style = Type.small, color = c.muted)
                    }
                    Text(Money.display(bill.share, hidden), style = Type.bodyExtra, color = c.ink)
                }
            }
        }
        Text("Ticked bills are marked as paid back.", style = Type.small, color = c.muted)
    }
}

/**
 * The two ways to pay a friend from any UPI app: a QR to save and pick from the gallery, up to the limit UPI sets for those,
 * and the UPI id to copy, for any amount.
 */
@Composable
private fun PayByUpi(person: PersonEntity, amount: Long, valid: Boolean) {
    val c = Leftover.colors
    val context = LocalContext.current
    val upiId = person.upiId.orEmpty()
    val link = if (valid) UpiLink.build(upiId, person.name, amount, "Leftover settle up") else null
    val qr = remember(link) { link?.takeIf { UpiLink.fitsGalleryQr(amount) }?.let { UpiQrImage.draw(it, person.name) } }
    // Tied to the link, so changing the amount asks for a fresh QR instead of vouching for the old one.
    var saved by rememberSaveable(link) { mutableStateOf<Boolean?>(null) }
    var copied by rememberSaveable { mutableStateOf(false) }
    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null && qr != null) saved = UpiQrImage.write(context, qr, uri)
    }

    Card(padding = PaddingValues(16.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (qr != null) {
                Image(
                    qr.asImageBitmap(), "UPI QR to pay ${person.name}",
                    Modifier.widthIn(max = 220.dp).fillMaxWidth().aspectRatio(qr.width.toFloat() / qr.height).clip(Radius.md).background(Color.White),
                )
                Text(
                    "Save the QR, open your UPI app, tap Scan and choose it from your gallery. The amount is filled in.",
                    style = Type.small, color = c.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                LButton(if (saved == true) "Saved" else "Save QR", height = 48.dp, icon = if (saved == true) LeftoverIcons.Check else LeftoverIcons.Download, onClick = {
                    if (UpiQrImage.canSaveToGallery) saved = UpiQrImage.saveToGallery(context, qr, person.name)
                    else runCatching { saveAs.launch(UpiQrImage.fileName(person.name)) }.onFailure { saved = false }
                })
                if (saved == false) Banner("The QR couldn't be saved. Copy the UPI id instead.", c.emberBg, c.emberText)
            } else if (valid && link != null) {
                Text(
                    "UPI apps take a saved QR only up to ${Money.format(UpiLink.GALLERY_QR_LIMIT)}. Copy the UPI id and enter the amount in your UPI app.",
                    style = Type.small, color = c.muted,
                )
            } else if (valid) {
                Banner("${person.name}'s UPI id doesn't look right. Fix it on their page.", c.emberBg, c.emberText)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("UPI id", style = Type.caption, color = c.muted)
                    Text(upiId, style = Type.bodyStrong, color = c.ink)
                }
                Chip(if (copied) "Copied" else "Copy", copied, {
                    context.getSystemService(Context.CLIPBOARD_SERVICE).let { it as ClipboardManager }.setPrimaryClip(ClipData.newPlainText("UPI id", upiId))
                    copied = true
                }, role = Role.Button)
            }
        }
    }
}
