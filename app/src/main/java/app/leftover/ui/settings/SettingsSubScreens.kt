package app.leftover.ui.settings

import app.leftover.domain.Scene
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.leftover.BuildConfig
import app.leftover.data.Accent
import app.leftover.data.Snapshot
import app.leftover.data.ThemeMode
import app.leftover.domain.rupees
import app.leftover.ui.UiFormat
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.TitledPage
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.accentOf

@Composable
private fun SubPage(title: String, onBack: () -> Unit, subtitle: String? = null, scene: Scene? = null, content: @Composable () -> Unit) = TitledPage(title, onBack, subtitle, scene = scene, spacing = 20.dp) { content() }

/** Payday, income type, usual income, and the irregular-income switch. These feed the budget and Left to spend. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoneyRhythmScreen(
    snapshot: Snapshot,
    onBack: () -> Unit,
    onSetPayday: (Int) -> Unit,
    onSetIncome: (String, Long) -> Unit,
    onSetIrregular: (Boolean) -> Unit,
) {
    val c = Leftover.colors
    val s = snapshot.settings
    var income by rememberSaveable(s.usualIncome) { mutableStateOf(if (s.usualIncome > 0) (s.usualIncome / 100).toString() else "") }
    val typed = income.toLongOrNull()?.let(::rupees) ?: 0L
    val types = listOf("Salary", "Pocket money", "Freelance", "A mix")
    SubPage("Payday and income", onBack, "Your cycle, and what Left to spend is worked out from.", Scene.PAYDAY) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Payday")
            Card(padding = PaddingValues(vertical = 16.dp)) { PaydayPicker(s.paydayDay, snapshot.today, side = 16.dp, onSetPayday) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Income")
            Card(padding = PaddingValues(16.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.forEach { type -> Chip(type, s.incomeType == type, { onSetIncome(type, s.usualIncome) }) }
                }
                Spacer(Modifier.height(14.dp))
                LabeledField("Usual amount each cycle", income, "0", { income = it.filter(Char::isDigit).take(8) }, KeyboardType.Number, prefix = "₹")
                if (typed != s.usualIncome) {
                    Spacer(Modifier.height(12.dp))
                    LButton("Save amount", { onSetIncome(s.incomeType, typed) }, height = 48.dp)
                }
                Text("Used to suggest budget limits. It isn't counted as money you have.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 10.dp))
            }
        }
        // Only for income that changes month to month, or when it's already on.
        if (s.irregularIncome || s.incomeType in listOf("Freelance", "A mix")) Column {
            ToggleRow("Irregular income", "Plan on your leanest recent cycle and treat the rest as a buffer.", s.irregularIncome, onSetIrregular)
        }
    }
}

/** The day the cycle starts: a strip of days to slide, the usual ones to tap, and how far through this cycle you are. */
@Composable
private fun PaydayPicker(day: Int, today: java.time.LocalDate, side: androidx.compose.ui.unit.Dp = 20.dp, onPick: (Int) -> Unit) {
    val c = Leftover.colors
    val cycle = app.leftover.domain.PayCycle.forPayday(day, today)
    val total = java.time.temporal.ChronoUnit.DAYS.between(cycle.start, cycle.nextPayday).toInt().coerceAtLeast(1)
    val now = (java.time.temporal.ChronoUnit.DAYS.between(cycle.start, today).toInt() + 1).coerceIn(1, total)
    val strip = androidx.compose.foundation.lazy.rememberLazyListState((day.coerceAtMost(28) - 3).coerceAtLeast(0))
    Column {
        androidx.compose.foundation.lazy.LazyRow(state = strip, contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(28) { i ->
                val on = day == i + 1
                Box(
                    Modifier.size(48.dp).clip(Radius.md).background(if (on) c.chipSelected else Color.Transparent).selectable(on, role = Role.RadioButton) { onPick(i + 1) }.semantics { contentDescription = UiFormat.ordinal(i + 1) },
                    contentAlignment = Alignment.Center,
                ) { Text("${i + 1}", style = Type.title, color = if (on) c.onChipSelected else c.muted) }
            }
        }
        Row(Modifier.padding(horizontal = side).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "1st", 25 to "25th", 31 to "Last day").forEach { (d, label) -> Chip(label, if (d == 31) day >= 29 else day == d, { onPick(d) }) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = side).padding(top = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${UiFormat.dayMonth(cycle.start)} to ${UiFormat.dayMonth(cycle.end)}", style = Type.bodyStrong, color = c.ink)
            Text("Day $now of $total", style = Type.caption, color = c.muted)
        }
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(horizontal = side).padding(top = 10.dp).height(16.dp)) {
            val slot = size.width / total
            repeat(total) { i ->
                drawRoundRect(if (i + 1 == now) c.limeDeep else if (i < now) c.ink else c.track, androidx.compose.ui.geometry.Offset(slot * i + slot * 0.15f, 0f), androidx.compose.ui.geometry.Size(slot * 0.7f, size.height), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            }
        }
        Text(
            "The next cycle starts ${UiFormat.dayMonth(cycle.nextPayday)}, in ${UiFormat.count(cycle.daysUntilPayday(today), "day")}. Short months use their last day.",
            style = Type.small, color = c.muted, modifier = Modifier.padding(horizontal = side).padding(top = 10.dp),
        )
    }
}

/** "When does your cycle start?", from the Payday row. Nothing changes until Save. */
@Composable
internal fun PaydaySheet(open: Boolean, snapshot: Snapshot, onSave: (Int) -> Unit, onDismiss: () -> Unit) =
    app.leftover.ui.components.SheetWhile(open, onDismiss, "When does your cycle start?") {
        val c = Leftover.colors
        var day by rememberSaveable(open) { mutableStateOf(snapshot.settings.paydayDay) }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 10.dp, bottom = 16.dp)) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                app.leftover.ui.components.SheetTitle("When does your cycle start?", onDismiss)
                Text("Pick the day you're paid, and every total runs from it. No fixed payday? The 1st works.", style = Type.body, color = c.muted, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
            }
            PaydayPicker(day, snapshot.today) { day = it }
            LButton("Save", { onSave(day) }, Modifier.padding(horizontal = 20.dp).padding(top = 22.dp), enabled = day != snapshot.settings.paydayDay)
        }
    }

@Composable
fun AppearanceScreen(
    snapshot: Snapshot, onBack: () -> Unit, onSetTheme: (ThemeMode) -> Unit, onSetVoiceLanguage: (String) -> Unit, onSetPureBlack: (Boolean) -> Unit,
    onSetAccent: (Accent) -> Unit,
) {
    val c = Leftover.colors
    val s = snapshot.settings
    SubPage("Colours", onBack, scene = Scene.COLOURS) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Theme")
            Card(padding = PaddingValues(16.dp)) {
                Segmented(listOf("Auto", "Light", "Dark"), s.themeMode.label(), { picked -> onSetTheme(ThemeMode.entries.first { it.label() == picked }) })
                Text("Auto follows your phone's setting.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 10.dp))
            }
            Column {
                ToggleRow("Pure black in dark mode", "True black behind everything. Easier on OLED screens and their batteries.", s.pureBlack, onSetPureBlack)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Accent colour")
            Card(padding = PaddingValues(16.dp)) {
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Accent.entries.forEach { accent ->
                        val selected = s.accent == accent
                        Column(
                            Modifier.weight(1f).clip(Radius.md).background(c.surfaceAlt)
                                .border(if (selected) 2.dp else 1.dp, if (selected) c.ink else c.hairline, Radius.md)
                                .selectable(selected, role = Role.RadioButton) { onSetAccent(accent) }.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(28.dp).clip(Radius.pill).background(accentOf(accent).fill).border(1.dp, c.hairline, Radius.pill))
                            Text(accent.label, style = Type.smallBold, color = c.ink)
                        }
                    }
                }
                Text(
                    "Lime is the Leftover colour. Your pick shows on the big number on Today, the + button, rings and main buttons. Category colours and warnings stay the same, so their meaning never changes. Home-screen widgets stay lime.",
                    style = Type.small, color = c.muted, modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Voice entry language")
            Card(padding = PaddingValues(16.dp)) {
                Segmented(listOf("English", "हिन्दी"), if (s.voiceLanguage == "hi-IN") "हिन्दी" else "English", { picked -> onSetVoiceLanguage(if (picked == "English") "en-IN" else "hi-IN") })
                Text(
                    "What Leftover listens for when you say a spend aloud. Hinglish works in both: \"chai pe bees rupaye\". Your phone's speech service does the listening.",
                    style = Type.small, color = c.muted, modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

/** What Leftover is and isn't allowed to do on this phone, read live from Android. */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val c = Leftover.colors
    val context = LocalContext.current
    fun granted(permission: String) = ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
    var mic by remember { mutableStateOf(granted(Manifest.permission.RECORD_AUDIO)) }
    var sms by remember { mutableStateOf(granted(Manifest.permission.RECEIVE_SMS)) }
    var readSms by remember { mutableStateOf(granted(Manifest.permission.READ_SMS)) }
    var notifications by remember { mutableStateOf(Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)) }
    var listener by remember { mutableStateOf(NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) }
    LifecycleResumeEffect(Unit) {
        mic = granted(Manifest.permission.RECORD_AUDIO)
        sms = granted(Manifest.permission.RECEIVE_SMS)
        readSms = granted(Manifest.permission.READ_SMS)
        notifications = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)
        listener = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        onPauseOrDispose { }
    }
    SubPage("Permissions", onBack, "What Leftover can and can't access.", Scene.PERMISSIONS) {
        Card(color = c.lavender, bordered = false, padding = PaddingValues(16.dp)) {
            Text("Your entries stay on this phone unless you sync", style = Type.bodyExtra, color = c.lavenderInk)
            Text(
                "Leftover goes online only for Sync, and only after you sign in to it. Until then it makes no connection at all. The file your entries are kept in is encrypted, and synced entries are locked before they leave the phone. You can take any permission back in Android settings.",
                style = Type.caption, color = c.lavenderMuted, modifier = Modifier.padding(top = 6.dp),
            )
        }
        Column {
            Perm("Microphone", "Only while you tap Voice, to hear a spend you say aloud.", if (mic) "Allowed" else "Not allowed", mic)
            Divider()
            Perm("Receive texts", "Sees new texts from bank-style senders only, never phone numbers. Used for automatic tracking.", if (sms) "Allowed" else "Not allowed", sms)
            Divider()
            Perm("Read texts", "Only when you tap Scan, or once after a restore to pick up bank texts since the backup.", if (readSms) "Allowed" else "Not allowed", readSms)
            Divider()
            Perm("Internet", "Only for Sync, once you've signed in. Android gives this to every app that asks, without a question.", "Only for Sync", true)
            Divider()
            Perm("Notifications", "Shows reminders and bank-text results.", if (notifications) "Allowed" else "Not allowed", notifications)
            Divider()
            Perm("Notification access", "Lets Leftover read notices from payment apps you choose. Off unless you turn it on.", if (listener) "On" else "Off", listener)
        }
        LButton("Open Android settings", {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }, kind = ButtonKind.Outline, height = 48.dp)
    }
}

@Composable
private fun Perm(title: String, detail: String, status: String, good: Boolean) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyStrong, color = c.ink)
            Text(detail, style = Type.small, color = c.muted)
        }
        Text(status, style = Type.captionBold, color = if (good) c.positive else c.muted)
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val c = Leftover.colors
    SubPage("About Leftover", onBack, scene = Scene.ABOUT) {
        Card(padding = PaddingValues(16.dp)) {
            Text("Leftover ${BuildConfig.VERSION_NAME}", style = Type.title, color = c.ink)
            Text("A money app that shows where your money goes, and what's left until payday. Built for people who earn once a month and want it to last.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 6.dp))
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        Column {
            // Opens in your browser, not inside Leftover.
            About("Website and updates", "New versions are on $WEBSITE. Install one over this app and your data stays. Opens in your browser.") { openWebsite(context) }
            Divider()
            About("Licence", "GNU GPL v3. You can read, change and share it. The full text is the LICENSE file in the project.")
            Divider()
            About("Source code", "Free and open source, with no closed-source libraries. Build it yourself from the project folder.")
            Divider()
            About("Font", "Figtree, under the SIL Open Font Licence.")
            Divider()
            About("Your data", "Never sold and never shared. It leaves this phone only if you turn on Sync, and then only in a form nobody else can open.")
        }
    }
}

/** Leftover's website, without the scheme. */
const val WEBSITE = "harshaltiwari-build.github.io/leftover"

@Composable
private fun About(title: String, text: String, onClick: (() -> Unit)? = null) {
    val c = Leftover.colors
    Column(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick) else it }.padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, style = Type.bodyStrong, color = c.ink)
        Text(text, style = Type.small, color = c.muted)
    }
}

/** A page of its own, with the safe choice first. A backup is one tap away before anything is removed. */
@Composable
fun DeleteDataScreen(snapshot: Snapshot, synced: Boolean = false, onBack: () -> Unit, onBackup: () -> Unit, onDelete: () -> Unit) {
    val c = Leftover.colors
    var understood by rememberSaveable { mutableStateOf(false) }
    val backedUp = snapshot.settings.lastBackupAt > 0
    SubPage("Delete all data", onBack, "It can't be undone.", Scene.DELETING) {
        Card(padding = PaddingValues(16.dp)) {
            Text("This removes every account, entry, goal and bill from this phone.", style = Type.bodyStrong, color = c.ink)
            Text(
                if (backedUp) "You have a backup from ${UiFormat.dayMonth(java.time.Instant.ofEpochMilli(snapshot.settings.lastBackupAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate())}. Anything since then would be lost."
                else "You haven't made a backup. Save one first if you might want this data again.",
                style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 8.dp),
            )
            if (synced) Text("This phone stops syncing first. Your synced copy and other devices keep everything. To remove the synced copy as well, delete it in Sync before this.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 8.dp))
        }
        LButton("Keep my data", onBack)
        LButton("Back up first", onBackup, kind = ButtonKind.Outline)
        Column {
            ToggleRow("I understand this can't be undone", null, understood, { understood = it })
        }
        LButton("Delete everything", onDelete, enabled = understood, kind = ButtonKind.Outline, height = 48.dp)
    }
}

