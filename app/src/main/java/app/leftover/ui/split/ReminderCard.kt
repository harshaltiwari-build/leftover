package app.leftover.ui.split

import app.leftover.ui.theme.rise
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.leftover.data.Settings
import app.leftover.data.db.PersonEntity
import app.leftover.domain.Paise
import app.leftover.domain.ReminderText
import app.leftover.domain.SharedBook
import app.leftover.domain.UpiLink
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.io.File

/**
 * Writes a reminder for what a friend owes and hands it to WhatsApp (or any other app) ready to send. Leftover sends
 * nothing itself: the person picks the chat and taps send.
 */
@Composable
fun ReminderCard(person: PersonEntity, owed: Paise, book: SharedBook, settings: Settings, onSaveUpi: (String?) -> Unit, onClose: () -> Unit, groupId: Long? = null) {
    val c = Leftover.colors
    val context = LocalContext.current
    val myUpi = settings.upiId
    fun written(upi: String?) = ReminderText.of(person.name, owed, ReminderText.openBills(book, person.id, owed, groupId).map { it.title }, upi)
    // Rewritten when the amount or your UPI id changes; otherwise your own wording stays.
    var message by rememberSaveable(person.id, owed, myUpi) { mutableStateOf(written(myUpi)) }
    var editingUpi by rememberSaveable { mutableStateOf(false) }
    var upi by rememberSaveable { mutableStateOf(myUpi.orEmpty()) }
    var attach by rememberSaveable { mutableStateOf(false) }
    val upiError = if (upi.isNotBlank() && !UpiLink.isValidId(upi)) "That doesn't look like a UPI id, for example name@bank" else null
    val canAttach = myUpi != null && UpiLink.fitsGalleryQr(owed)

    fun share(whatsApp: Boolean) {
        val link = if (attach && canAttach) UpiLink.build(myUpi!!, settings.name, owed, "From ${person.name}") else null
        shareReminder(context, message.trim(), link?.let { it to settings.name.ifBlank { myUpi!! } }, whatsApp)
    }

    Card(modifier = Modifier.rise(), padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Remind ${person.name}", style = Type.title, color = c.ink, modifier = Modifier.weight(1f))
                Chip("Close", false, onClose)
            }
            if (settings.hideBalances) {
                Text("Balances are hidden, so the message isn't shown here. It still includes the amount.", style = Type.caption, color = c.muted)
            } else {
                Box(Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(Radius.md).background(c.surfaceAlt).border(1.dp, c.hairline, Radius.md).padding(14.dp)) {
                    BasicTextField(
                        message, { message = it.take(500) }, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Reminder message" },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Your UPI id", style = Type.bodyStrong, color = c.ink)
                    Text(myUpi ?: "Add it so they know where to pay", style = Type.small, color = c.muted)
                }
                Chip(if (myUpi == null) "Add" else "Edit", editingUpi, { editingUpi = !editingUpi })
            }
            if (editingUpi) {
                LabeledField("Your UPI id", upi, "name@bank", { upi = it.trim().take(60) }, KeyboardType.Email, error = upiError)
                LButton("Save", { onSaveUpi(upi.ifBlank { null }); editingUpi = false }, enabled = upiError == null, kind = ButtonKind.Outline, height = 44.dp)
            }
            if (canAttach) ToggleRow("Attach a UPI QR", "A picture they can open in any UPI app, with the amount filled in", attach, { attach = it })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LButton("WhatsApp", { share(true) }, modifier = Modifier.weight(1f), enabled = message.isNotBlank(), icon = LeftoverIcons.Message, height = 48.dp)
                LButton("Another app", { share(false) }, modifier = Modifier.weight(1f), enabled = message.isNotBlank(), kind = ButtonKind.Outline, height = 48.dp)
            }
            Text("The app opens with this message ready. You choose the chat and send it.", style = Type.small, color = c.muted)
        }
    }
}

/** Opens WhatsApp (or WhatsApp Business) with the message, and falls back to the share sheet when neither is installed. */
private fun shareReminder(context: Context, message: String, qr: Pair<String, String>?, whatsApp: Boolean) {
    val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, message) }
    if (qr != null) {
        val file = File(context.cacheDir, "reminder-qr.png")
        val drawn = runCatching { file.outputStream().use { UpiQrImage.draw(qr.first, qr.second).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }.getOrDefault(false)
        if (drawn) intent.apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, "${context.packageName}.files", file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    if (whatsApp) for (app in listOf("com.whatsapp", "com.whatsapp.w4b")) {
        try { context.startActivity(Intent(intent).setPackage(app)); return } catch (_: ActivityNotFoundException) { }
    }
    context.startActivity(Intent.createChooser(intent, "Send a reminder"))
}
