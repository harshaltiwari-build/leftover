package app.leftover

import android.app.Application
import app.leftover.data.LeftoverRepository
import app.leftover.data.SettingsRepository
import app.leftover.data.db.LeftoverDatabase
import app.leftover.domain.ReminderPrefs
import app.leftover.notify.DailyLogScheduler
import app.leftover.notify.ReminderScheduler
import app.leftover.widget.WidgetModel
import app.leftover.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Manual dependency container: small enough that a DI framework would only add ceremony. */
open class LeftoverApp : Application() {
    val settings by lazy { SettingsRepository(this) }
    val database by lazy { LeftoverDatabase.create(this) }
    val repository by lazy { LeftoverRepository(database, settings) }

    /** Where the web app and the sync service live. Tests point this at a server on the same computer. */
    protected open val syncAddress get() = "https://${app.leftover.ui.settings.WEB_APP}"
    val sync by lazy { app.leftover.sync.SyncAccount(this, database, app.leftover.sync.SyncBook(database, repository, settings), app.leftover.sync.SyncServer({ syncAddress }, "Leftover-Android/${BuildConfig.VERSION_NAME}"), settings, appScope) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Where new versions are looked for: GitHub. Replaceable, so tests never touch the network. */
    var updateSource: app.leftover.update.UpdateSource = app.leftover.update.HttpUpdateSource()

    /** Checks that a downloaded update is Leftover, newer and signed with the same key. Says what's wrong, or null when it's fine. */
    var updateVerify: (java.io.File, app.leftover.update.ReleaseInfo) -> String? = { file, info -> app.leftover.update.UpdateVerifier.check(this, file, info) }

    /** Belongs to the app, not a page, so a download goes on while you look around. */
    val updates by lazy {
        app.leftover.update.UpdateManager(
            source = { updateSource }, installedVersion = BuildConfig.VERSION_NAME, dir = java.io.File(cacheDir, "updates"),
            verify = { file, info -> updateVerify(file, info) }, scope = appScope, onAnswer = { settings.setUpdateWaiting(it) },
        )
    }

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        // With this on, Compose crashes if the app closes while a finger is still dragging a page that folds or stretches (see HeldPageJourneyTest).
        @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
        androidx.compose.ui.ComposeUiFlags.isClearNestedScrollCoroutineScopeFixEnabled = false
        // Reminders run on a daily schedule while any of them is switched on.
        appScope.launch {
            settings.settings.map { ReminderPrefs(it.billReminders, it.paydayReminder, it.budgetAlerts, it.backupReminder) }.distinctUntilChanged()
                .collect { ReminderScheduler.sync(this@LeftoverApp, it) }
        }
        appScope.launch {
            settings.settings.map { it.dailyLog }.distinctUntilChanged().collect { DailyLogScheduler.sync(this@LeftoverApp, it) }
        }
        Shortcuts.publish(this)
        // Left over from versions that read bank texts, up to 0.11.1.
        androidx.core.app.NotificationManagerCompat.from(this).deleteNotificationChannel("tracked_transactions")
        sync.begin()
        appScope.launch(Dispatchers.IO) { updates.sweep() }
        // Keep the home-screen widgets in step with the data: redraw whenever what they show changes.
        appScope.launch {
            repository.snapshot.map { Triple(WidgetModel.from(it), app.leftover.widget.BillsWidgetModel.from(it), app.leftover.widget.PadModel.from(it)) }.distinctUntilChanged().debounce(400).collect { Widgets.refreshAll(this@LeftoverApp) }
        }
    }
}
