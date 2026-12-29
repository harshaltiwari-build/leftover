package app.leftover.ui.sms

import app.leftover.domain.Scene
import app.leftover.ui.components.SceneHint
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.leftover.ui.theme.Radius
import app.leftover.ui.components.TitledPage
import app.leftover.ui.components.PlainToggle
import app.leftover.ui.components.PlainRow
import app.leftover.ui.components.FeatureIcon
import app.leftover.ui.components.BrandTile
import app.leftover.domain.Brands
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.leftover.data.Snapshot
import app.leftover.data.db.TxSource
import app.leftover.domain.UpiApps
import app.leftover.domain.toLocalDate
import app.leftover.sms.ScanResult
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Banner
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Type

private val SCAN_CHOICES = listOf(30, 90)

/** Where automatic tracking is switched on or off, and where each sender and the scan are controlled. */
@Composable
fun SmsScreen(
    snapshot: Snapshot,
    onBack: () -> Unit,
    onSetTracking: (Boolean) -> Unit,
    onSetTrusted: (String, Boolean) -> Unit,
    onScan: (days: Int, onDone: (ScanResult?) -> Unit) -> Unit,
    onOpenReview: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenMandates: () -> Unit,
    onSetIgnored: (String, Boolean) -> Unit,
    onAcceptLinks: (Boolean) -> Unit,
    onSetAutoSave: (Boolean) -> Unit,
    onSetNotify: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetNotificationApp: (String, Boolean) -> Unit,
    onDeleteData: () -> Unit,
    onCatchUp: (onDone: (ScanResult?) -> Unit) -> Unit = {},
) {
    val c = Leftover.colors
    val context = LocalContext.current
    fun has(permission: String) = ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED

    var smsGranted by remember { mutableStateOf(has(Manifest.permission.RECEIVE_SMS)) }
    var notificationsGranted by remember { mutableStateOf(Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS)) }
    LifecycleResumeEffect(Unit) {
        smsGranted = has(Manifest.permission.RECEIVE_SMS)
        notificationsGranted = Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS)
        onPauseOrDispose { }
    }
    var listenerAllowed by remember { mutableStateOf(listenerAccess(context)) }
    LifecycleResumeEffect(Unit) {
        listenerAllowed = listenerAccess(context)
        onPauseOrDispose { }
    }
    var denied by rememberSaveable { mutableStateOf(false) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    var scanDays by rememberSaveable { mutableStateOf(30) }
    var scanMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val on = snapshot.settings.smsTracking && smsGranted
    val smsCount = snapshot.transactions.count { it.source == TxSource.SMS }
    val waiting = snapshot.pendingSms.size

    fun startScan() {
        scanning = true
        scanMessage = null
        onScan(scanDays) { result ->
            scanning = false
            scanMessage = when {
                result == null -> "The SMS permission wasn't granted, so nothing was read."
                result.saved + result.queued == 0 -> "Nothing new found in the last $scanDays days."
                else -> "Found ${result.saved + result.queued}: ${result.saved} added, ${result.queued} waiting for review."
            }
        }
    }

    val askToTrack = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        smsGranted = result[Manifest.permission.RECEIVE_SMS] == true || has(Manifest.permission.RECEIVE_SMS)
        notificationsGranted = Build.VERSION.SDK_INT < 33 || result[Manifest.permission.POST_NOTIFICATIONS] == true || has(Manifest.permission.POST_NOTIFICATIONS)
        denied = !smsGranted
        if (smsGranted) onSetTracking(true)
    }
    val askToRead = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startScan() else scanMessage = "The SMS permission wasn't granted, so nothing was read."
    }
    var catchingUp by rememberSaveable { mutableStateOf(false) }
    var catchUpMessage by rememberSaveable { mutableStateOf<String?>(null) }
    fun startCatchUp() {
        catchingUp = true
        onCatchUp { result ->
            catchingUp = false
            catchUpMessage = if (result == null) "The SMS permission wasn't granted, so nothing was read." else null
        }
    }
    val askToCatchUp = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCatchUp() else catchUpMessage = "The SMS permission wasn't granted, so nothing was read."
    }

    fun turnOn() {
        if (smsGranted && notificationsGranted) onSetTracking(true)
        else askToTrack.launch(
            buildList {
                add(Manifest.permission.RECEIVE_SMS)
                if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            }.toTypedArray(),
        )
    }

    TitledPage(
        "Bank SMS", onBack, "Pay anywhere. Leftover notes it for you.",
        footer = if (on) null else ({
            Text("Leftover reads bank texts on this phone, even when the app is closed. The texts themselves are never saved and never leave the phone.", style = Type.caption, color = c.muted)
            LButton("Agree and turn on", ::turnOn, modifier = Modifier.padding(top = 4.dp))
            LButton("Not now", onBack, kind = ButtonKind.Quiet, height = 44.dp)
        }), spacing = 22.dp, scene = Scene.BANK_SMS,
    ) {
            if (!on) SmsIntro()
            if (snapshot.settings.smsCatchUpSince > 0) {
                val since = java.time.Instant.ofEpochMilli(snapshot.settings.smsCatchUpSince).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                Card(padding = PaddingValues(16.dp)) {
                    Text("Catch up since your backup", style = Type.bodyExtra, color = c.ink)
                    Text(
                        "Your restored backup is from ${UiFormat.dayMonth(since)}. Leftover can read the bank texts that arrived since then, the same way as Scan now.",
                        style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 6.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    LButton(if (catchingUp) "Reading texts…" else "Catch up now", enabled = !catchingUp, height = 48.dp, onClick = {
                        if (has(Manifest.permission.READ_SMS)) startCatchUp() else askToCatchUp.launch(Manifest.permission.READ_SMS)
                    })
                    catchUpMessage?.let { Text(it, style = Type.caption, color = c.emberText, modifier = Modifier.padding(top = 10.dp)) }
                }
            }
            if (on) Column {
                PlainToggle(LeftoverIcons.Message, "Track from bank texts", "Only senders like HDFCBK, never phone numbers. Anything with an OTP is skipped.", true, { wanted -> if (!wanted) onSetTracking(false) })
                Divider(Modifier.padding(start = 38.dp))
                PlainRow(LeftoverIcons.CheckCircle, "Review queue", onOpenReview, value = if (waiting == 0) "Nothing waiting" else "$waiting waiting")
            }
            if (snapshot.settings.smsTracking && !smsGranted) {
                Banner("The SMS permission was turned off in Android settings, so tracking is paused.", c.emberBg, c.emberText)
            }
            if (denied) {
                Banner("Leftover needs the SMS permission to see new bank texts.", c.emberBg, c.emberText, trailing = "Settings", onClick = { openAppSettings(context) })
            }
            if (on && !notificationsGranted) {
                Banner("Notifications are off, so new items only show up inside the app.", c.emberBg, c.emberText, trailing = "Settings", onClick = { openAppSettings(context) })
            }

            if (on) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("How it behaves")
                    Column {
                        ToggleRow("Save when confident", "A clear spend from a known account and merchant is saved without asking. Off means every payment waits for you.", snapshot.settings.smsAutoSave, onSetAutoSave)
                        Divider()
                        ToggleRow("Notify for each payment", "A notification when a payment is saved or needs your help.", snapshot.settings.smsNotify, onSetNotify)
                    }
                    Card(padding = PaddingValues(16.dp)) {
                        Text("What was set aside", style = Type.bodyStrong, color = c.ink)
                        Text("${snapshot.settings.smsSkippedOtp} one-time-password texts ignored · ${snapshot.settings.smsSkippedPromo} promotional texts ignored · 0 texts uploaded", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 2.dp))
                    }
                }

                Column {
                    val newMandates = snapshot.mandates.count { it.status == app.leftover.data.db.MandateStatus.NEW }
                    PlainRow(LeftoverIcons.Repeat, "UPI AutoPay", onOpenMandates, helper = "Recurring debits found in your texts", value = if (newMandates > 0) "$newMandates new" else null, warning = newMandates > 0)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Look back")
                    Card(padding = PaddingValues(16.dp)) {
                        Text("Scan the last $scanDays days", style = Type.bodyStrong, color = c.ink)
                        Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SCAN_CHOICES.forEach { days -> app.leftover.ui.components.Chip("$days days", scanDays == days, { scanDays = days }) }
                        }
                        Text(
                            "Reads your inbox once, now. It opens only texts from bank-style senders and skips every text from a phone number. Needs the SMS read permission, asked when you tap.",
                            style = Type.small, color = c.muted,
                        )
                        Spacer(Modifier.height(12.dp))
                        LButton(if (scanning) "Scanning…" else "Scan now", enabled = !scanning, kind = ButtonKind.Outline, height = 48.dp, onClick = {
                            if (has(Manifest.permission.READ_SMS)) startScan() else askToRead.launch(Manifest.permission.READ_SMS)
                        })
                        scanMessage?.let { Text(it, style = Type.caption, color = c.ink, modifier = Modifier.padding(top = 10.dp)) }
                    }
                }
            }

            if (on || snapshot.smsSenders.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Senders")
                if (snapshot.smsSenders.isEmpty()) {
                    Card { SceneHint(Scene.BANK_TEXTS, "Senders appear here after their first bank text arrives.") }
                } else {
                    Column {
                        snapshot.smsSenders.forEachIndexed { index, sender ->
                            if (index > 0) Divider()
                            ToggleRow(
                                title = sender.sender,
                                subtitle = "${sender.seen} ${if (sender.seen == 1) "text" else "texts"} · last ${UiFormat.pastDay(sender.lastSeen.toLocalDate(), snapshot.today)} · " +
                                    if (sender.trusted) "saves clean spends on its own" else "everything waits for review",
                                checked = sender.trusted,
                                onChange = { onSetTrusted(sender.sender, it) },
                            )
                            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button) { onSetIgnored(sender.sender, !sender.ignored) }, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (sender.ignored) "Ignored. Texts from this sender are skipped. Listen again" else "Ignore this sender",
                                    style = Type.captionBold, color = if (sender.ignored) c.emberText else c.muted,
                                )
                            }
                        }
                    }
                    Text(
                        "Even when a sender is allowed, a spend is only saved without asking if its account and merchant are already known. Money coming in always waits for you.",
                        style = Type.small, color = c.muted,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Payment app notifications")
                Column {
                    ToggleRow(
                        "Read UPI app notifications",
                        "Reads \"Paid ₹250 to…\" notices, only from the apps you tick below. Nothing is saved without your say-so until you trust an app.",
                        snapshot.settings.captureNotifications && listenerAllowed,
                        { wanted ->
                            if (!wanted) onSetNotifications(false)
                            else if (listenerAllowed) onSetNotifications(true)
                            else { onSetNotifications(true); openListenerSettings(context) }
                        },
                    )
                }
                if (snapshot.settings.captureNotifications && !listenerAllowed) {
                    Banner("Android hasn't given Leftover Notification access yet. Turn Leftover on in the list that opens.", c.emberBg, c.emberText, trailing = "Open", onClick = { openListenerSettings(context) })
                }
                if (snapshot.settings.captureNotifications) {
                    Column {
                        UpiApps.known.forEachIndexed { index, upi ->
                            if (index > 0) Divider()
                            ToggleRow(upi.label, if (isInstalled(context, upi.packageName)) "Installed" else "Not installed", upi.packageName in snapshot.settings.notificationApps, { onSetNotificationApp(upi.packageName, it) })
                        }
                    }
                    Text(
                        "Leftover can't see notifications from any app you leave off. For apps you tick, it reads the notification once, keeps only the amount, who it was and the time, and drops the text. If your bank also texts the same payment, you get one entry, not two.",
                        style = Type.small, color = c.muted,
                    )
                }
            }

            var advanced by rememberSaveable { mutableStateOf(false) }
            Column {
                PlainRow(
                    LeftoverIcons.Settings, "Advanced", { advanced = !advanced }, helper = "Capture rules, and entries from other apps",
                    trailing = if (advanced) LeftoverIcons.ChevronDown else LeftoverIcons.Chevron,
                )
                if (advanced) {
                    Divider(Modifier.padding(start = 38.dp))
                    PlainRow(LeftoverIcons.List, "Capture rules", onOpenRules, helper = "Always file a merchant under a category", value = snapshot.rules.size.takeIf { it > 0 }?.toString())
                    Divider(Modifier.padding(start = 38.dp))
                    ToggleRow(
                        "Accept entries from other apps",
                        "Tasker, Automate and similar apps can send a spend to Leftover. It waits in your review queue; nothing is added without you.",
                        snapshot.settings.acceptLinks, onAcceptLinks,
                    )
                    if (snapshot.settings.acceptLinks) {
                        Text("Link: leftover://capture?amount=180&merchant=Blue%20Tokai&kind=expense", style = Type.small, color = c.muted)
                    }
                }
            }

            if (confirmDelete) {
                Card(padding = PaddingValues(16.dp)) {
                    Text("Turn off and delete SMS data?", style = Type.bodyExtra, color = c.ink)
                    Text(
                        "This turns tracking off and removes $smsCount ${if (smsCount == 1) "transaction" else "transactions"} that came from texts, $waiting waiting ${if (waiting == 1) "item" else "items"} and every sender setting. Entries you added yourself stay. This can't be undone.",
                        style = Type.caption, color = c.muted,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LButton("Keep", { confirmDelete = false }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
                        LButton("Delete", { confirmDelete = false; onDeleteData() }, modifier = Modifier.weight(1f), height = 48.dp)
                    }
                }
            } else if (snapshot.smsSenders.isNotEmpty() || smsCount > 0 || waiting > 0 || snapshot.settings.smsTracking) {
                DeleteLink(onClick = { confirmDelete = true })
            }

            Text(
                "Android lets you take the SMS permission back at any time in the phone's settings. Google Play restricts the SMS permission, so this feature is meant for builds you install yourself, such as from GitHub or F-Droid.",
                style = Type.small, color = c.muted,
            )
    }
}

/** What it does, shown on a made-up text, and the three things worth knowing before you say yes. */
@Composable
private fun SmsIntro() {
    val c = Leftover.colors
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.fillMaxWidth().clip(Radius.lg).background(c.track).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val mark = SpanStyle(background = c.ink, color = c.ground, fontWeight = FontWeight.SemiBold)
            Text(
                buildAnnotatedString {
                    append("Spent "); withStyle(mark) { append(" Rs.450.00 ") }; append(" on HDFC Bank Card x2204 at "); withStyle(mark) { append(" SWIGGY ") }
                    append(" on 22-12-26. Not you? Call the number on your card.")
                },
                style = Type.body, color = c.ink,
            )
            Row(Modifier.fillMaxWidth().clip(Radius.md).background(c.surface).padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BrandTile(Brands.of("swiggy"), size = 44.dp)
                Column(Modifier.weight(1f)) {
                    Text("Swiggy", style = Type.bodyStrong, color = c.ink)
                    Text("Food, HDFC card", style = Type.caption, color = c.muted)
                }
                Text("₹450", style = Type.body, color = c.ink, modifier = Modifier.padding(end = 6.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Point(LeftoverIcons.Phone, "Read on this phone only", "Leftover has no internet permission, so no message can leave")
            Point(LeftoverIcons.CheckCircle, "New places ask you first", "Clear spends at places you know are saved, with a note. You can make every one ask")
            Point(LeftoverIcons.EyeOff, "Only bank payments", "Codes, offers and chats are skipped")
        }
        Text("Android will ask about “send and view SMS”. That's its wording for all SMS apps. Leftover only reads, it never sends.", style = Type.caption, color = c.muted)
        Text("Other ways to track", style = Type.title, color = c.ink, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Point(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String) {
    val c = Leftover.colors
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        FeatureIcon(icon, c.ink, 24.dp)
        Column {
            Text(title, style = Type.body, color = c.ink)
            Text(detail, style = Type.caption, color = c.muted)
        }
    }
}

@Composable
private fun DeleteLink(onClick: () -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth().height(48.dp).clickable(role = Role.Button, onClick = onClick), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text("Turn off and delete SMS data", style = Type.bodyStrong, color = c.emberText)
    }
}

private fun listenerAccess(context: android.content.Context): Boolean =
    androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

private fun openListenerSettings(context: android.content.Context) {
    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun isInstalled(context: android.content.Context, packageName: String): Boolean =
    runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess

private fun openAppSettings(context: android.content.Context) {
    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
