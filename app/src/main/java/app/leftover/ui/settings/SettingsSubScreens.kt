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
import androidx.compose.runtime.LaunchedEffect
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
    SubPage("Payday and income", onBack, "When you're paid, and what Left to spend is worked out from.", Scene.PAYDAY) {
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
                LabeledField("Usual amount each month", income, "0", { income = it.filter(Char::isDigit).take(8) }, KeyboardType.Number, prefix = "₹")
                if (typed != s.usualIncome) {
                    Spacer(Modifier.height(12.dp))
                    LButton("Save amount", { onSetIncome(s.incomeType, typed) }, height = 48.dp)
                }
                Text("Used to suggest budget limits. It isn't counted as money you have.", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 10.dp))
            }
        }
        // Only for income that changes month to month, or when it's already on.
        if (s.irregularIncome || s.incomeType in listOf("Freelance", "A mix")) Column {
            ToggleRow("Irregular income", "Plan on your leanest recent month and treat the rest as a buffer.", s.irregularIncome, onSetIrregular)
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
        val lastWorking = app.leftover.domain.Payday.LAST_WORKING
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = side).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 25, 31, lastWorking).forEach { d -> Chip(app.leftover.domain.Payday.name(d), if (d == 31) day in 29..31 else day == d, { onPick(d) }) }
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
            "The next month starts ${UiFormat.weekdayDate(cycle.nextPayday)}, in ${UiFormat.count(cycle.daysUntilPayday(today), "day")}. " + if (day == lastWorking) "It's the last Monday to Friday of each month. Bank holidays aren't counted." else "Short months use their last day.",
            style = Type.small, color = c.muted, modifier = Modifier.padding(horizontal = side).padding(top = 10.dp),
        )
    }
}

/** "When does your cycle start?", from the Payday row. Nothing changes until Save. */
@Composable
internal fun PaydaySheet(open: Boolean, snapshot: Snapshot, onSave: (Int) -> Unit, onDismiss: () -> Unit) =
    app.leftover.ui.components.SheetWhile(open, onDismiss, "When does your month start?") {
        val c = Leftover.colors
        var day by rememberSaveable(open) { mutableStateOf(snapshot.settings.paydayDay) }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 10.dp, bottom = 16.dp)) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                app.leftover.ui.components.SheetTitle("When does your month start?", onDismiss)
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

/**
 * New versions, from Leftover's page on GitHub. Opening this looks for one. A file is only offered for installing once its
 * size, checksum and signature are right, and Android asks before anything is installed.
 */
@Composable
fun UpdatesScreen(
    update: app.leftover.update.UpdateState, autoCheck: Boolean, onBack: () -> Unit,
    onCheck: () -> Unit, onDownload: () -> Unit, onCancel: () -> Unit, onInstall: () -> Unit, onAutoCheck: (Boolean) -> Unit,
) {
    val c = Leftover.colors
    val context = LocalContext.current
    LaunchedEffect(Unit) { if (update is app.leftover.update.UpdateState.UpToDate) onCheck() }
    // Also when the quiet daily check was already running as this opened: it ends without a word, so ask again for an answer.
    LaunchedEffect(update is app.leftover.update.UpdateState.Idle) { if (update is app.leftover.update.UpdateState.Idle) onCheck() }
    fun mb(bytes: Long) = "%.1f".format(java.util.Locale.ENGLISH, bytes / 1_000_000.0)
    SubPage("Updates", onBack, "You have Leftover ${BuildConfig.VERSION_NAME}.", Scene.UPDATES) {
        Card(padding = PaddingValues(16.dp)) {
            when (update) {
                is app.leftover.update.UpdateState.Idle, is app.leftover.update.UpdateState.Checking -> Text("Looking for a newer version…", style = Type.bodyExtra, color = c.ink)
                is app.leftover.update.UpdateState.UpToDate -> {
                    Text("You have the newest version", style = Type.bodyExtra, color = c.ink)
                    LButton("Check again", onCheck, Modifier.padding(top = 14.dp), kind = ButtonKind.Outline, height = 48.dp)
                }
                is app.leftover.update.UpdateState.Available -> {
                    Text("Leftover ${update.info.version} is out", style = Type.bodyExtra, color = c.ink)
                    WhatsNew(update.info.notes)
                    LButton("Download · ${mb(update.info.sizeBytes)} MB", onDownload, Modifier.padding(top = 14.dp))
                }
                is app.leftover.update.UpdateState.Downloading -> {
                    Text("Downloading Leftover ${update.info.version}", style = Type.bodyExtra, color = c.ink)
                    app.leftover.ui.components.ProgressBar(if (update.total > 0) update.done.toFloat() / update.total else 0f, Modifier.padding(top = 14.dp), color = c.lime)
                    Text("${mb(update.done)} of ${mb(update.total)} MB", style = Type.small, color = c.muted, modifier = Modifier.padding(top = 8.dp))
                    LButton("Cancel", onCancel, Modifier.padding(top = 14.dp), kind = ButtonKind.Outline, height = 48.dp)
                }
                is app.leftover.update.UpdateState.Ready -> {
                    Text("Leftover ${update.info.version} is ready", style = Type.bodyExtra, color = c.ink)
                    Text("It was downloaded and checked. Android asks you to confirm, then Leftover closes for a moment. Your entries stay as they are.", style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 6.dp))
                    WhatsNew(update.info.notes)
                    LButton("Install", onInstall, Modifier.padding(top = 14.dp))
                }
                is app.leftover.update.UpdateState.Failed -> {
                    Text(if (update.canRetryDownload) "The download didn't finish" else "Couldn't look for updates", style = Type.bodyExtra, color = c.ink)
                    Text(update.message, style = Type.caption, color = c.emberText, modifier = Modifier.padding(top = 6.dp))
                    LButton("Try again", if (update.canRetryDownload) onDownload else onCheck, Modifier.padding(top = 14.dp))
                }
            }
        }
        Column {
            app.leftover.ui.components.ToggleRow("Look for updates once a day", "Shows a line on Today when there's a new version. Nothing is downloaded until you tap.", autoCheck, onAutoCheck)
            Divider()
            About("Where they come from", "Leftover's own page on GitHub. Only the version number is asked for; nothing about you or your money is sent. Tap to see the website.") { openWebsite(context) }
        }
    }
}

@Composable
private fun WhatsNew(notes: String) {
    val c = Leftover.colors
    val lines = remember(notes) { app.leftover.update.AppUpdate.highlights(notes) }
    if (lines.isNotEmpty()) Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("•", style = Type.caption, color = c.muted)
                Text(line, style = Type.caption, color = c.ink, modifier = Modifier.weight(1f))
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
    var notifications by remember { mutableStateOf(Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)) }
    var installs by remember { mutableStateOf(app.leftover.update.UpdateInstaller.allowed(context)) }
    LifecycleResumeEffect(Unit) {
        installs = app.leftover.update.UpdateInstaller.allowed(context)
        mic = granted(Manifest.permission.RECORD_AUDIO)
        notifications = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)
        onPauseOrDispose { }
    }
    SubPage("Permissions", onBack, "What Leftover can and can't access.", Scene.PERMISSIONS) {
        Card(color = c.lavender, bordered = false, padding = PaddingValues(16.dp)) {
            Text("Your entries stay on this phone unless you sync", style = Type.bodyExtra, color = c.lavenderInk)
            Text(
                "Leftover goes online for two things. Sync, only after you sign in to it. And updates: once a day it asks GitHub for the newest version number, and sends nothing about you or your money. You can switch that off in Settings → Updates. The file your entries are kept in is encrypted, and synced entries are locked before they leave the phone. You can take any permission back in Android settings.",
                style = Type.caption, color = c.lavenderMuted, modifier = Modifier.padding(top = 6.dp),
            )
        }
        Column {
            Perm("Microphone", "Only while you tap Voice, to hear a spend you say aloud.", if (mic) "Allowed" else "Not allowed", mic)
            Divider()
            Perm("Internet", "For Sync once you've signed in, and to look for a new version of Leftover. Android gives this to every app that asks, without a question.", "Sync and updates", true)
            Divider()
            Perm("Install updates", "Only to hand a new version of Leftover to Android. Android asks you every time.", if (installs) "Allowed" else "Not allowed", installs)
            Divider()
            Perm("Notifications", "Shows the reminders you switch on.", if (notifications) "Allowed" else "Not allowed", notifications)
            Divider()
            Perm("Text messages", "Leftover can't read your SMS or other apps' notifications. Share a payment text or screenshot to Leftover instead.", "Never", true)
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
            About("Website", "$WEBSITE. Opens in your browser.") { openWebsite(context) }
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
const val WEB_APP = "leftover.harshaltiwari.xyz"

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

