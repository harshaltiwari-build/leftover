package app.leftover.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.leftover.data.Snapshot
import app.leftover.notify.ReminderNotifier
import app.leftover.ui.components.Banner
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type

/**
 * Six reminders, each off until switched on. Turning one on is the moment Android's notification permission is asked for,
 * with the reason on screen first.
 */
@Composable
fun RemindersScreen(
    snapshot: Snapshot,
    onBack: () -> Unit,
    onBills: (Boolean) -> Unit,
    onPayday: (Boolean) -> Unit,
    onBudgets: (Boolean) -> Unit,
    onDaily: (Boolean) -> Unit,
    onBackup: (Boolean) -> Unit,
) {
    val c = Leftover.colors
    val context = LocalContext.current
    val s = snapshot.settings
    var allowed by remember { mutableStateOf(ReminderNotifier.allowed(context)) }
    var denied by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    LifecycleResumeEffect(Unit) {
        allowed = ReminderNotifier.allowed(context)
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = ReminderNotifier.allowed(context)
        denied = !granted
        if (granted) waiting?.invoke()
        waiting = null
    }

    fun switch(current: Boolean, set: (Boolean) -> Unit): (Boolean) -> Unit = { wanted ->
        when {
            !wanted -> set(false)
            allowed -> { denied = false; set(true) }
            Build.VERSION.SDK_INT >= 33 && !denied -> { waiting = { set(true) }; ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
            else -> denied = true
        }
    }

    app.leftover.ui.components.SheetPage({ app.leftover.ui.components.PageHead("Notifications", onBack, "Only the nudges you pick.", scene = app.leftover.domain.Scene.REMINDERS) }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card(color = c.lavender, bordered = false, padding = PaddingValues(16.dp)) {
                Text(
                    "Everything here is worked out on this phone, so reminders work without internet. No marketing, ever. Android asks you to confirm notifications the first time you switch one on.",
                    style = Type.caption, color = c.lavenderMuted,
                )
            }
            if (denied || ((s.billReminders || s.paydayReminder || s.budgetAlerts || s.dailyLog || s.backupReminder) && !allowed)) {
                Banner(
                    "Notifications are off for Leftover, so reminders can't show. Turn them on in Android settings.", c.emberBg, c.emberText,
                    trailing = "Settings",
                    onClick = { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                )
            }
            Column {
                ToggleRow("Bills due", "A day before, or whatever you set on each bill", s.billReminders, switch(s.billReminders, onBills))
                Divider()
                ToggleRow("Payday", "A note on the day your cycle starts", s.paydayReminder, switch(s.paydayReminder, onPayday))
                Divider()
                ToggleRow("Close to a budget limit", "Once per category per cycle, at 90% used", s.budgetAlerts, switch(s.budgetAlerts, onBudgets))
                Divider()
                ToggleRow("Log today", "9 pm, only on days with nothing added yet", s.dailyLog, switch(s.dailyLog, onDaily))
                Divider()
                ToggleRow("Backup reminder", "Once a week after 30 days without a backup", s.backupReminder, switch(s.backupReminder, onBackup))
            }
            Text(
                "On the lock screen a reminder only says that something is waiting. Amounts also stay out of reminders when Hide balances is on.",
                style = Type.small, color = c.muted,
            )
        }
    }
}
