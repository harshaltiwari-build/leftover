package app.leftover.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import app.leftover.BuildConfig
import app.leftover.data.Snapshot
import app.leftover.data.ThemeMode
import app.leftover.domain.Pin
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Avatar
import app.leftover.ui.components.Banner
import app.leftover.ui.components.Divider
import app.leftover.ui.components.FeatureIcon
import app.leftover.ui.components.GridTile
import app.leftover.ui.components.PageHead
import app.leftover.ui.components.PlainGroup
import app.leftover.ui.components.PlainRow
import app.leftover.ui.components.PlainToggle
import app.leftover.ui.components.RowsCard
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.SheetPage
import app.leftover.ui.components.TileGrid
import app.leftover.ui.components.TitledPage
import app.leftover.ui.lock.AppLock
import app.leftover.ui.sync.label
import app.leftover.ui.lock.PinDots
import app.leftover.ui.lock.PinPad
import app.leftover.ui.lock.PinSetupDialog
import app.leftover.ui.theme.FeatureIcons
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.Duration
import java.time.Instant

/** Type the current PIN to confirm a change, on phones where there's no screen lock to ask instead. */
@Composable
private fun PinConfirmDialog(onCheck: (String, (String?) -> Unit) -> Unit, onConfirmed: () -> Unit, onCancel: () -> Unit) {
    val c = Leftover.colors
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    fun submit() { if (Pin.valid(pin)) onCheck(pin) { e -> pin = ""; if (e == null) onConfirmed() else error = e } }
    androidx.compose.ui.window.Dialog(onDismissRequest = onCancel) {
        Column(Modifier.clip(Radius.xl).background(c.ground).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Enter your PIN", style = Type.h2, color = c.ink)
            PinDots(pin.length)
            error?.let { Text(it, style = Type.caption, color = c.emberText) }
            PinPad(onDigit = { d -> if (pin.length < Pin.MAX_LENGTH) pin += d }, onDelete = { pin = pin.dropLast(1) }, onDone = ::submit, doneEnabled = Pin.valid(pin))
            Text("Cancel", style = Type.captionBold, color = c.muted, modifier = Modifier.clip(Radius.sm).clickable(role = Role.Button, onClick = onCancel).padding(12.dp))
        }
    }
}

/** Where each Settings row goes. Kept together so the page itself stays readable. */
data class SettingsActions(
    val onBack: () -> Unit,
    val onSetHide: (Boolean) -> Unit,
    val onSetAutoSaveScreenshots: (Boolean) -> Unit = {},
    val onSetTheme: (ThemeMode) -> Unit = {},
    val onSetVoiceLanguage: (String) -> Unit = {},
    val onOpenProfile: () -> Unit = {},
    val onOpenAccounts: () -> Unit,
    val onOpenCharacters: () -> Unit = {},
    val onOpenTour: () -> Unit = {},
    val onOpenUpdates: () -> Unit = {},
    val onOpenRecurring: () -> Unit = {},
    val onOpenGoals: () -> Unit = {},
    val onOpenCategories: () -> Unit,
    val onSetPayday: (Int) -> Unit = {},
    val onOpenRhythm: () -> Unit,
    val onOpenSync: () -> Unit = {},
    val onOpenOtherApps: () -> Unit,
    val onOpenReminders: () -> Unit,
    val onOpenLock: () -> Unit = {},
    val onOpenBackup: () -> Unit,
    val onOpenImport: () -> Unit = {},
    val onOpenPrivacy: () -> Unit,
    val onOpenAppearance: () -> Unit,
    val onOpenAbout: () -> Unit,
    val onOpenDelete: () -> Unit,
)

/**
 * The Settings page: who you are, the pages you'd open most as tiles, then what you prefer, what stays private and what
 * happens to your data. Everything deeper lives on its own page, one tap away.
 */
@Composable
fun SettingsScreen(snapshot: Snapshot, actions: SettingsActions, sync: app.leftover.sync.SyncView = app.leftover.sync.SyncView()) {
    val c = Leftover.colors
    val context = LocalContext.current
    val s = snapshot.settings

    val reminders = listOf(s.billReminders, s.paydayReminder, s.budgetAlerts, s.dailyLog, s.backupReminder).count { it }
    val backupAgeDays = if (s.lastBackupAt == 0L) null else Duration.between(Instant.ofEpochMilli(s.lastBackupAt), Instant.now()).toDays()
    val icons = FeatureIcons.settings

    var payday by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
    SheetPage({
        PageHead("Settings", actions.onBack, scene = app.leftover.domain.Scene.SETTINGS, folds = {
            val c = Leftover.colors
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp).clip(Radius.lg).clickable(role = Role.Button, onClickLabel = "Edit your profile", onClick = actions.onOpenProfile).padding(vertical = 4.dp),
                Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
            ) {
                Avatar(s.name, s.profilePhoto, 54.dp, Type.h2)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.name.ifBlank { "You" }, style = Type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Icon(LeftoverIcons.Pencil, null, tint = c.muted, modifier = Modifier.size(15.dp))
                    }
                    Text(if (sync.state == app.leftover.sync.SyncState.OFF) "Everything stays on this phone" else "Synced with ${sync.email}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = Type.caption, color = c.muted)
                }
            }
        })
    }) {
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(top = 22.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        FeatureTiles(actions)

        PlainGroup(
            "Preferences",
            { PlainRow(icons.getValue("Payday and income"), "Payday", { payday = true }, value = app.leftover.domain.Payday.name(s.paydayDay)) },
            { PlainRow(LeftoverIcons.Income, "Income", actions.onOpenRhythm, value = if (s.usualIncome > 0) app.leftover.domain.Money.display(s.usualIncome, s.hideBalances) else "Not set") },
            {
                // Three choices beside the row's name, unless large text needs the room.
                val big = LocalDensity.current.fontScale >= 1.3f
                PlainRow(icons.getValue("Theme"), "Theme") { if (!big) ThemeChoice(s.themeMode, actions.onSetTheme, Modifier.width(206.dp)) }
                if (big) ThemeChoice(s.themeMode, actions.onSetTheme, Modifier.padding(bottom = 10.dp))
            },
            { PlainRow(icons.getValue("Colours"), "Colours", actions.onOpenAppearance, value = s.accent.label) },
            { PlainRow(icons.getValue("Characters"), "Characters", actions.onOpenCharacters, value = s.company.buddy?.label ?: "None") },
            { PlainRow(icons.getValue("Notifications"), "Notifications", actions.onOpenReminders, value = if (reminders == 0) "Reminders off" else "$reminders on") },
            {
                PlainRow(icons.getValue("Voice language"), "Voice language") {
                    Segmented(listOf("English", "हिन्दी"), if (s.voiceLanguage == "hi-IN") "हिन्दी" else "English", { actions.onSetVoiceLanguage(if (it == "English") "en-IN" else "hi-IN") }, Modifier.width(166.dp))
                }
            },
        )

        PlainGroup(
            "Privacy",
            { PlainRow(icons.getValue("App lock"), "App lock", actions.onOpenLock, value = if (s.appLock) "On" else "Off") },
            { PlainToggle(icons.getValue("Hide balance"), "Hide balance", "Shows ₹ •••• instead of amounts in the app, widgets, reminders and shared recaps.", s.hideBalances, actions.onSetHide) },
            { PlainRow(icons.getValue("Permissions"), "Permissions", actions.onOpenPrivacy, helper = "What Leftover can and can't access") },
        )

        PlainGroup(
            "Your data",
            {
                val trouble = sync.state == app.leftover.sync.SyncState.SIGNED_OUT || sync.state == app.leftover.sync.SyncState.PROBLEM
                PlainRow(icons.getValue("Sync"), "Sync", actions.onOpenSync, helper = if (sync.state == app.leftover.sync.SyncState.OFF) "The same entries on your iPhone, computer or another phone. Optional." else null, value = sync.label(), warning = trouble)
            },
            {
                PlainRow(
                    icons.getValue("Web app"), "Web app", { openWebApp(context) }, trailing = LeftoverIcons.Out,
                    helper = if (sync.on) "Your entries on a computer or iPhone. Opens in your browser" else "Leftover on a computer or iPhone. Turn on Sync to share entries",
                )
            },
            {
                val waiting = snapshot.pendingSms.size
                PlainRow(icons.getValue("Rules and other apps"), "Rules and other apps", actions.onOpenOtherApps, helper = "Always file a place under a category", value = if (waiting > 0) "$waiting to review" else null, warning = waiting > 0)
            },
            {
                PlainToggle(
                    icons.getValue("Payment screenshots"), "Add clear screenshots straight away",
                    "A clear, successful payment is saved without asking, with Undo. Anything unclear, large or received still asks first.", s.autoSaveScreenshots, actions.onSetAutoSaveScreenshots,
                )
            },
            {
                PlainRow(
                    icons.getValue("Storage and backup"), "Storage and backup", actions.onOpenBackup,
                    helper = when {
                        backupAgeDays == null -> "No backup yet. If this phone is lost, so is your data."
                        backupAgeDays > 30 -> "Your last backup is $backupAgeDays days old."
                        else -> null
                    },
                    value = when { backupAgeDays == null -> "This phone"; backupAgeDays == 0L -> "Today"; else -> "${backupAgeDays}d ago" }, warning = backupAgeDays == null || backupAgeDays > 30,
                )
            },
            { PlainRow(icons.getValue("Bring in your history"), "Bring in your history", actions.onOpenImport, helper = "From a bank statement, Splitwise or another app") },
            { PlainRow(icons.getValue("Delete all data"), "Delete all data", actions.onOpenDelete, helper = "Removes everything from this phone") },
        )

        Column {
            RowsCard(
                { PlainRow(icons.getValue("How Leftover works"), "How Leftover works", actions.onOpenTour, helper = "The tour, and the tips on each page") },
                { PlainRow(icons.getValue("Updates"), "Updates", actions.onOpenUpdates, helper = s.newVersion?.let { "Leftover $it is out" } ?: "You have ${BuildConfig.VERSION_NAME}", value = if (s.newVersion != null) "New" else null) },
                { PlainRow(icons.getValue("Website"), "Website", { openWebsite(context) }, helper = "Opens in your browser", trailing = LeftoverIcons.Out) },
                { PlainRow(icons.getValue("About Leftover"), "About Leftover", actions.onOpenAbout, helper = "Licence, source code and credits") },
            )
            Text(
                "Leftover ${BuildConfig.VERSION_NAME}\nFree and open source", style = Type.caption, color = c.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
            )
        }
    }
    }
    PaydaySheet(payday, snapshot, onSave = { actions.onSetPayday(it); payday = false }, onDismiss = { payday = false })
    }
}

/** The four pages you'd open most. Reports and Trips are a tap away on Money. */
@Composable
private fun FeatureTiles(actions: SettingsActions) {
    val tiles = listOf("Accounts" to actions.onOpenAccounts, "Recurring" to actions.onOpenRecurring, "Goals" to actions.onOpenGoals, "Categories" to actions.onOpenCategories)
    TileGrid(tiles, columns = if (LocalDensity.current.fontScale >= 1.6f) 2 else 4) { (label, open) ->
        GridTile(label, open, Modifier.weight(1f)) { FeatureIcon(FeatureIcons.settingsTiles.getValue(label), Leftover.colors.ink, 24.dp) }
    }
}

@Composable
private fun ThemeChoice(mode: ThemeMode, onPick: (ThemeMode) -> Unit, modifier: Modifier = Modifier) =
    Segmented(listOf("Auto", "Light", "Dark"), mode.label(), { picked -> onPick(ThemeMode.entries.first { it.label() == picked }) }, modifier)

/** App lock and what goes with it: Leftover's own PIN, and the blank preview in recent apps. */
@Composable
fun LockScreen(
    snapshot: Snapshot, onBack: () -> Unit, onSetAppLock: (Boolean) -> Unit, onSetHideInSwitcher: (Boolean) -> Unit,
    onSetPin: (String, () -> Unit) -> Unit, onClearPin: (Boolean) -> Unit, onCheckPin: (String, (String?) -> Unit) -> Unit,
) {
    val c = Leftover.colors
    val context = LocalContext.current
    val activity = LocalActivity.current as? FragmentActivity
    val s = snapshot.settings
    var lockMessage by remember { mutableStateOf<String?>(null) }
    var settingPin by remember { mutableStateOf(false) }
    // What to do once the current PIN is typed correctly, when the phone has no lock of its own to confirm with.
    var confirmWithPin by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun confirm(title: String, then: () -> Unit) {
        val host = activity ?: return
        when {
            AppLock.available(context) -> AppLock.prompt(host, title, "Confirm it's you", onSuccess = then, onFailure = { lockMessage = it })
            s.hasPin -> confirmWithPin = then
            else -> then()
        }
    }

    fun toggleLock(wanted: Boolean) {
        lockMessage = null
        when {
            wanted && !AppLock.available(context) && !s.hasPin -> settingPin = true
            else -> confirm(if (wanted) "Turn on app lock" else "Turn off app lock") { onSetAppLock(wanted) }
        }
    }

    fun togglePin(wanted: Boolean) {
        lockMessage = null
        if (wanted) settingPin = true
        else confirm("Remove your Leftover PIN") { onClearPin(AppLock.available(context)) }
    }

    if (settingPin) PinSetupDialog(onSet = { pin -> onSetPin(pin) { settingPin = false } }, onCancel = { settingPin = false })
    confirmWithPin?.let { then -> PinConfirmDialog(onCheck = onCheckPin, onConfirmed = { confirmWithPin = null; then() }, onCancel = { confirmWithPin = null }) }

    TitledPage("App lock", onBack, "Keep your numbers to yourself.", scene = app.leftover.domain.Scene.APP_LOCK) {
        Column {
            PlainToggle(LeftoverIcons.Lock, "Lock Leftover", if (s.hasPin) "Asks for your Leftover PIN when you open the app." else "Asks for your fingerprint, face or screen lock when you open the app.", s.appLock, ::toggleLock)
            Divider(Modifier.padding(start = 38.dp))
            PlainToggle(LeftoverIcons.Hash, "Leftover PIN", "4 to 6 digits just for this app. Works on phones without a screen lock. Locks for a while after 5 wrong tries.", s.hasPin, ::togglePin)
            Divider(Modifier.padding(start = 38.dp))
            PlainToggle(LeftoverIcons.EyeOff, "Hide in the app switcher", "Blank preview in recent apps. On Android 12 and older this also blocks screenshots.", s.hideInSwitcher, onSetHideInSwitcher)
        }
        lockMessage?.let {
            Banner(it, c.emberBg, c.emberText, trailing = "Settings", onClick = { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) })
        }
    }
}

/** Opens the website in your browser, never inside Leftover. */
internal fun openWebsite(context: android.content.Context) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://$WEBSITE/")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Opens the web app in your browser. It's the same Leftover, for a computer or an iPhone. */
internal fun openWebApp(context: android.content.Context) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://$WEB_APP/")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Hands the web app's address to whichever app you pick, to open on another device. */
internal fun shareWebApp(context: android.content.Context) {
    val link = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://$WEB_APP/")
    runCatching { context.startActivity(Intent.createChooser(link, "Leftover web app").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

internal fun ThemeMode.label() = when (this) { ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark"; ThemeMode.SYSTEM -> "Auto" }

private fun has(context: android.content.Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
