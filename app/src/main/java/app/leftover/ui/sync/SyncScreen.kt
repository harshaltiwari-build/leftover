package app.leftover.ui.sync

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.domain.Scene
import app.leftover.domain.SyncPassword
import app.leftover.sync.SyncAccount
import app.leftover.sync.SyncDevice
import app.leftover.sync.SyncException
import app.leftover.sync.SyncState
import app.leftover.sync.SyncView
import app.leftover.sync.WrongPassword
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.SheetTitle
import app.leftover.ui.components.TitledPage
import app.leftover.ui.components.WindowSheet
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

internal fun SyncView.label() = when (state) {
    SyncState.OFF -> "Off"; SyncState.CHOOSE -> "Choose what to keep"; SyncState.SYNCING -> "Syncing"; SyncState.SYNCED -> "Synced"
    SyncState.OFFLINE -> "Offline"; SyncState.SIGNED_OUT -> "Sign in again"; SyncState.PROBLEM -> "Sync problem"
}

/** Runs one thing at a time and keeps what went wrong, in words that can be shown. */
private class Work(private val sync: SyncAccount) {
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)
    fun run(work: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        sync.go {
            try { work() } catch (e: SyncException) { error = e.message } catch (e: WrongPassword) { error = e.message } finally { busy = false }
        }
    }
}
@Composable private fun rememberWork(sync: SyncAccount) = remember { Work(sync) }

private enum class Doing { NEW, IN, FORGOT }
private enum class Asking { PASSWORD, CODE, FORGOT, STOP, DELETE }

/** One email and password on every device. Off until someone signs in, and nothing goes online before that. */
@Composable
fun SyncScreen(sync: SyncAccount, view: SyncView, onBack: () -> Unit, onUseSynced: suspend () -> Unit, startWithSignIn: Boolean = false, onSignedIn: () -> Unit = {}) {
    val c = Leftover.colors
    val code by sync.code.collectAsState()
    var asking by rememberSaveable { mutableStateOf<Asking?>(null) }
    LaunchedEffect(view.state, code) { if (view.on && view.last > 0 && code == null) onSignedIn() }

    TitledPage("Sync", onBack, if (view.state == SyncState.OFF) "The same entries on your phone, iPhone and computer." else view.email, scene = Scene.SYNC, spacing = 20.dp) {
        if (view.state != SyncState.OFF) Status(view)
        when {
            view.state == SyncState.CHOOSE -> Choose(sync, onUseSynced)
            view.state == SyncState.SIGNED_OUT -> {
                Text("Your password was changed, or this phone was removed. Your entries here are safe. Sign in to carry on syncing.", style = Type.body, color = c.ink)
                SignIn(sync, Doing.IN)
            }
            view.on -> Syncing(sync, view) { asking = it }
            else -> {
                Text("One email and password on every device, and Leftover keeps them all the same by itself.", style = Type.body, color = c.ink)
                SignIn(sync, if (startWithSignIn) Doing.IN else Doing.NEW)
                Card(color = c.lavender, bordered = false, padding = PaddingValues(16.dp)) {
                    Text("Sync is optional", style = Type.bodyExtra, color = c.lavenderInk)
                    Text("Without it, your entries stay on this phone. With it, your password locks your entries before they leave this phone, so nobody else can read them, not even Leftover.", style = Type.caption, color = c.lavenderMuted, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        if (view.state == SyncState.OFF || view.on) WebApp(view.on)
        if (view.state != SyncState.CHOOSE) Kept()
    }

    WindowSheet(code != null, onDismiss = { }) { code?.let { CodeCard(it) { sync.code.value = null } } }
    val close = { asking = null }
    WindowSheet(asking == Asking.PASSWORD, close) { ChangePassword(sync, view.email, close) }
    WindowSheet(asking == Asking.CODE, close) { NewCode(sync, close) }
    WindowSheet(asking == Asking.FORGOT, close) { Forgot(sync, view.email, close) }
    WindowSheet(asking == Asking.STOP, close) { Stop(sync, view, close) }
    WindowSheet(asking == Asking.DELETE, close) { DeleteSynced(sync, close) }
}

@Composable
private fun Status(view: SyncView) {
    val c = Leftover.colors
    val dot = when (view.state) { SyncState.SYNCED -> c.lime; SyncState.SYNCING -> c.lavender; else -> c.emberText }
    val now = System.currentTimeMillis()
    Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Text(view.label() + if (view.on && view.last > 0) " · ${SyncPassword.ago(view.last, now)}" else "", style = Type.bodyStrong, color = c.ink)
    }
}

@Composable
private fun Problem(text: String?) { if (text != null) Text(text, style = Type.captionBold, color = Leftover.colors.emberText, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }) }

/** The password as typed, with a way to see it, and what it still needs when it's a new one. */
@Composable
private fun Password(label: String, value: String, onChange: (String) -> Unit, fresh: Boolean = false, email: String = "") {
    val c = Leftover.colors
    var shown by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LabeledField(label, value, "", { onChange(it.take(200)) }, KeyboardType.Password, password = !shown, fill = if (fresh) ContentType.NewPassword else ContentType.Password)
        Row(verticalAlignment = Alignment.Top) {
            if (fresh) { val bad = SyncPassword.problem(value, email); Text(bad ?: "Good password.", style = Type.caption, color = if (bad != null && value.length >= SyncPassword.MIN) c.emberText else c.muted, modifier = Modifier.weight(1f).padding(vertical = 8.dp)) }
            else Box(Modifier.weight(1f))
            Text(if (shown) "Hide" else "Show", style = Type.captionBold, color = c.ink, modifier = Modifier.clip(Radius.sm).clickable(role = Role.Button, onClickLabel = if (shown) "Hide password" else "Show password") { shown = !shown }.padding(horizontal = 10.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun Quiet(text: String, onClick: () -> Unit) = Text(text, style = Type.captionBold, color = Leftover.colors.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(Radius.sm).clickable(role = Role.Button, onClick = onClick).padding(14.dp))

@Composable
private fun SignIn(sync: SyncAccount, start: Doing) {
    val c = Leftover.colors
    var doing by rememberSaveable { mutableStateOf(start) }
    var email by rememberSaveable { mutableStateOf(sync.view.value.email) }
    // Not saved with the page: a password shouldn't be written to the phone.
    var password by remember { mutableStateOf("") }
    var recovery by remember { mutableStateOf("") }
    val work = rememberWork(sync)
    val fresh = doing != Doing.IN
    val ready = SyncPassword.isEmail(email) && password.isNotEmpty() && (!fresh || SyncPassword.problem(password, email) == null) && (doing != Doing.FORGOT || SyncPassword.isCode(recovery))
    fun pick(d: Doing) { doing = d; password = ""; work.error = null }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (doing != Doing.FORGOT) Segmented(listOf("Create account", "Sign in"), if (doing == Doing.NEW) "Create account" else "Sign in", { pick(if (it == "Sign in") Doing.IN else Doing.NEW) }, Modifier.fillMaxWidth())
        else Text("Enter the recovery code you saved when you made your account, and choose a new password.", style = Type.body, color = c.ink)
        LabeledField("Email", email, "", { email = it.trimStart().take(254) }, KeyboardType.Email, fill = ContentType.Username)
        if (doing == Doing.FORGOT) LabeledField("Recovery code", recovery, "XXXXX-XXXXX-XXXXX-XXXXX-XXXXX", { recovery = it.uppercase().take(40) }, KeyboardType.Ascii)
        Password(if (doing == Doing.FORGOT) "New password" else "Password", password, { password = it }, fresh, email)
        Problem(work.error)
        LButton(
            when { work.busy -> "One moment…"; doing == Doing.NEW -> "Create account and sync"; doing == Doing.IN -> "Sign in and sync"; else -> "Set new password" },
            { work.run { when (doing) { Doing.NEW -> sync.create(email, password); Doing.IN -> sync.signIn(email, password); Doing.FORGOT -> sync.recover(email, recovery, password) } } },
            enabled = ready && !work.busy,
        )
        when (doing) {
            Doing.IN -> Quiet("I forgot my password") { pick(Doing.FORGOT) }
            Doing.FORGOT -> { Quiet("Back to sign in") { pick(Doing.IN) }; Text("No code? If any device is still syncing, open Sync there and choose \"I forgot my password\".", style = Type.caption, color = c.muted) }
            Doing.NEW -> Unit
        }
    }
}

/** When this phone and the account both have entries. */
@Composable
private fun Choose(sync: SyncAccount, onUseSynced: suspend () -> Unit) {
    val c = Leftover.colors
    val work = rememberWork(sync)
    var sure by rememberSaveable { mutableStateOf(false) }
    Text("Both have entries", style = Type.h2, color = c.ink, modifier = Modifier.semantics { heading() })
    Text("This phone already has entries, and so does your account.", style = Type.body, color = c.ink)
    Problem(work.error)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LButton(if (work.busy) "One moment…" else "Keep both", { work.run { sync.choose(true) } }, enabled = !work.busy)
        Text("Puts them together everywhere. If you added the same entry on both, you'll see it twice.", style = Type.caption, color = c.muted)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LButton(if (sure) "Yes, replace this phone's entries" else "Use the synced copy here", { if (sure) work.run { sync.choose(false); onUseSynced() } else sure = true }, kind = ButtonKind.Outline, enabled = !work.busy)
        Text(if (sure) "This phone's own entries and receipt photos are removed for good. Back up first if you might want them." else "This phone's own entries are replaced.", style = Type.caption, color = if (sure) c.emberText else c.muted)
    }
    Quiet("Not now") { work.run { sync.dontChoose() } }
}

@Composable
private fun Syncing(sync: SyncAccount, view: SyncView, onAsk: (Asking) -> Unit) {
    val c = Leftover.colors
    val work = rememberWork(sync)
    view.message?.let { Problem(it) }
    if (view.waiting > 0) Text(
        "${if (view.waiting == 1) "1 change" else "${view.waiting} changes"} waiting to sync." + if (view.state == SyncState.OFFLINE) " They're safe here and will go when you're back online." else "",
        style = Type.body, color = c.ink,
    )
    LButton(if (work.busy) "Syncing…" else "Sync now", { work.run { sync.run() } }, kind = ButtonKind.Outline, enabled = !work.busy, height = 48.dp)

    var devices by remember { mutableStateOf<List<SyncDevice>?>(null) }
    var removed by remember { mutableStateOf(0) }
    LaunchedEffect(removed) { runCatching { devices = sync.devices() } }
    devices?.let { list ->
        Column {
            Text("Your devices", style = Type.title, color = c.ink, modifier = Modifier.semantics { heading() })
            list.forEachIndexed { i, d ->
                if (i > 0) Divider()
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.label, style = Type.bodyStrong, color = c.ink)
                        Text(if (d.here) "This one" else "Last seen ${SyncPassword.ago(d.seen, System.currentTimeMillis())}", style = Type.caption, color = c.muted)
                    }
                    if (!d.here) Text("Remove", style = Type.captionBold, color = c.ink, modifier = Modifier.clip(Radius.sm).clickable(role = Role.Button, onClickLabel = "Remove ${d.label}") { work.run { sync.removeDevice(d.id); removed++ } }.padding(12.dp))
                }
            }
        }
    }
    Problem(work.error)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LButton("Change password", { onAsk(Asking.PASSWORD) }, kind = ButtonKind.Outline, height = 48.dp)
        LButton("Get a new recovery code", { onAsk(Asking.CODE) }, kind = ButtonKind.Outline, height = 48.dp)
        LButton("I forgot my password", { onAsk(Asking.FORGOT) }, kind = ButtonKind.Outline, height = 48.dp)
        LButton("Stop syncing this phone", { onAsk(Asking.STOP) }, kind = ButtonKind.Outline, height = 48.dp)
        LButton("Delete my synced copy", { onAsk(Asking.DELETE) }, kind = ButtonKind.Quiet, height = 48.dp)
    }
}

/** The same Leftover in a browser: open it here, or send its address to the device you want it on. */
@Composable
private fun WebApp(on: Boolean) {
    val c = Leftover.colors
    val context = LocalContext.current
    Card(padding = PaddingValues(16.dp)) {
        Text("Leftover on a computer or iPhone", style = Type.bodyExtra, color = c.ink)
        Text(
            if (on) "Open the web app there and sign in with the same email and password." else "Open the web app there. Sign in with the same email and password on both to see the same entries.",
            style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 4.dp),
        )
        Text(app.leftover.ui.settings.WEB_APP, style = Type.captionBold, color = c.ink, modifier = Modifier.padding(top = 8.dp, bottom = 14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LButton("Open web app", { app.leftover.ui.settings.openWebApp(context) }, modifier = Modifier.weight(1f), height = 48.dp)
            LButton("Share link", { app.leftover.ui.settings.shareWebApp(context) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
        }
    }
}

@Composable
private fun Kept() {
    val c = Leftover.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("What the sync server keeps", style = Type.captionBold, color = c.ink)
        Text("Your email address, the names of your devices and when each was last used, and your entries in locked form. It never gets your password, and can't see amounts, shops or notes. Receipt photos stay on this phone.", style = Type.caption, color = c.muted)
    }
}

@Composable
private fun SheetColumn(content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }

@Composable
private fun CodeCard(code: String, onDone: () -> Unit) {
    val c = Leftover.colors
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    Text("Save your recovery code", style = Type.h2, color = c.ink, modifier = Modifier.semantics { heading() })
    SheetColumn {
        Text("If you forget your password, this code is the only way to get your synced entries back. Nobody can send you a new one, not even Leftover.", style = Type.body, color = c.ink)
        Text(code, style = Type.title.copy(fontFamily = FontFamily.Monospace), color = c.lavenderInk, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(Radius.md).background(c.lavender).padding(16.dp))
        LButton(if (copied) "Copied" else "Copy the code", { copyPrivately(context, code); copied = true }, kind = ButtonKind.Outline, height = 48.dp)
        Text("Keep it in a password manager, or write it down. It's shown only now.", style = Type.caption, color = c.muted)
        LButton("I've saved it", onDone)
    }
}

/** Copied without showing it in the keyboard's or the system's preview. */
private fun copyPrivately(context: Context, code: String) {
    val clip = ClipData.newPlainText("Leftover recovery code", code)
    clip.description.extras = PersistableBundle().apply { putBoolean(if (android.os.Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE", true) }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}

@Composable
private fun ChangePassword(sync: SyncAccount, email: String, onClose: () -> Unit) {
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    val work = rememberWork(sync)
    SheetTitle("Change password", onClose)
    SheetColumn {
        Password("Password now", old, { old = it })
        Password("New password", new, { new = it }, fresh = true, email = email)
        Problem(work.error)
        LButton(if (work.busy) "One moment…" else "Save new password", { work.run { sync.newPassword(old, new); onClose() } }, enabled = old.isNotEmpty() && SyncPassword.problem(new, email) == null && !work.busy)
        Text("Your other devices will ask for the new one. Their entries stay safe. Your recovery code still works.", style = Type.caption, color = Leftover.colors.muted)
    }
}

@Composable
private fun NewCode(sync: SyncAccount, onClose: () -> Unit) {
    var password by remember { mutableStateOf("") }
    val work = rememberWork(sync)
    SheetTitle("New recovery code", onClose)
    SheetColumn {
        Text("The old code stops working.", style = Type.body, color = Leftover.colors.ink)
        Password("Your password", password, { password = it })
        Problem(work.error)
        LButton(if (work.busy) "One moment…" else "Get a new code", { work.run { sync.newRecoveryCode(password); onClose() } }, enabled = password.isNotEmpty() && !work.busy)
    }
}

@Composable
private fun Forgot(sync: SyncAccount, email: String, onClose: () -> Unit) {
    val c = Leftover.colors
    var password by remember { mutableStateOf("") }
    val work = rememberWork(sync)
    SheetTitle("Set a new password", onClose)
    SheetColumn {
        Text("This phone is still in, so you can start sync again from here with a new password.", style = Type.body, color = c.ink)
        Text("The synced copy is replaced by what's on this phone. If another device has changes that haven't synced, open Leftover there first.", style = Type.captionBold, color = c.emberText)
        Password("New password", password, { password = it }, fresh = true, email = email)
        Problem(work.error)
        LButton(if (work.busy) "One moment…" else "Set it and start again", { work.run { sync.startAgain(password); onClose() } }, enabled = SyncPassword.problem(password, email) == null && !work.busy)
    }
}

@Composable
private fun Stop(sync: SyncAccount, view: SyncView, onClose: () -> Unit) {
    val c = Leftover.colors
    val work = rememberWork(sync)
    SheetTitle("Stop syncing here?", onClose)
    SheetColumn {
        Text("Everything stays on this phone. Your synced copy and other devices aren't touched.", style = Type.body, color = c.ink)
        if (view.waiting > 0) Text("${if (view.waiting == 1) "1 change" else "${view.waiting} changes"} here haven't synced yet.", style = Type.captionBold, color = c.emberText)
        LButton(if (work.busy) "One moment…" else "Stop syncing", { work.run { sync.signOut(); onClose() } }, enabled = !work.busy)
    }
}

@Composable
private fun DeleteSynced(sync: SyncAccount, onClose: () -> Unit) {
    val work = rememberWork(sync)
    SheetTitle("Delete your synced copy?", onClose)
    SheetColumn {
        Text("This removes your account and everything on the server, for good. Entries stay on each of your devices, but they stop syncing.", style = Type.body, color = Leftover.colors.ink)
        Problem(work.error)
        LButton(if (work.busy) "One moment…" else "Delete it for good", { work.run { sync.deleteSynced(); onClose() } }, enabled = !work.busy)
    }
}
