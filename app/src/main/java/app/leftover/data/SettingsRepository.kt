package app.leftover.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** The brand highlight colour, picked in Settings → Appearance. */
enum class Accent(val label: String) { LIME("Lime"), LAVENDER("Lavender"), PEACH("Peach"), SKY("Sky") }

data class Settings(
    val onboarded: Boolean = false,
    val name: String = "",
    /** Your own UPI id, put in reminders to friends who owe you. */
    val upiId: String? = null,
    val paydayDay: Int = 1,
    val incomeType: String = "Salary",
    val usualIncome: Long = 0,
    val hideBalances: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLock: Boolean = false,
    /** Keeps the app out of the recent-apps preview. On Android 12 and older this also blocks screenshots. */
    val hideInSwitcher: Boolean = false,
    /** Reminders are all off until switched on, and each one asks for the notification permission when it is. */
    val billReminders: Boolean = false,
    val paydayReminder: Boolean = false,
    val budgetAlerts: Boolean = false,
    /** Master switch for reading bank texts. Off until the user turns it on. */
    val smsTracking: Boolean = false,
    /** After a restore: bank texts from this time on haven't been read yet. 0 when there's nothing to catch up on. */
    val smsCatchUpSince: Long = 0,
    /** Backup protection: the salt and the key (wrapped by Android Keystore). Null when backups are not passphrase-protected. */
    /** Plan on the leanest recent month and treat the rest as a buffer. */
    val irregularIncome: Boolean = false,
    /** Language the voice recogniser listens for: "en-IN" or "hi-IN". */
    val voiceLanguage: String = "en-IN",
    /** How the Budgets page counts: by pay cycle, week or calendar month. */
    val budgetView: app.leftover.domain.BudgetView = app.leftover.domain.BudgetView.PAYDAY,
    /** Lets other apps hand entries to Leftover through a link. They only ever land in the review queue. */
    val acceptLinks: Boolean = false,
    /** Reads payment-app notifications from the apps in [notificationApps]. Needs Notification access in Android settings. */
    val captureNotifications: Boolean = false,
    /** Save a payment without asking when its account and merchant are known. Off means every payment waits for review. */
    val smsAutoSave: Boolean = true,
    val smsNotify: Boolean = true,
    /** Counts only, never text: how many one-time-password and promotional texts were set aside. */
    val smsSkippedOtp: Int = 0,
    val smsSkippedPromo: Int = 0,
    /** Subscriptions the user said they still use, so Leftover stops asking about them. */
    val keptSubscriptions: Set<String> = emptySet(),
    val notificationApps: Set<String> = emptySet(),
    val backupSalt: String? = null,
    val backupWrappedKey: String? = null,
    val autoBackup: Boolean = false,
    val backupFolder: String? = null,
    val backupEveryDays: Int = 7,
    val lastBackupAt: Long = 0,
    /** Look for a new version once a day. Off until you switch it on: Leftover goes online only when asked. */
    val lastBackupError: String? = null,
    /** True black behind dark mode, for OLED screens. */
    val pureBlack: Boolean = false,
    /** An evening nudge on days with nothing logged. */
    val dailyLog: Boolean = false,
    /** A nudge when there's been no backup for 30 days. */
    val backupReminder: Boolean = false,
    /** Optional app-only PIN, stored as a salted PBKDF2 hash. */
    val pinHash: String? = null,
    val pinSalt: String? = null,
    /** Wrong PIN tries in a row, and when the pad opens again. Kept on disk so closing the app doesn't reset them. */
    val pinFailures: Int = 0,
    val pinLockedUntil: Long = 0,
    val accent: Accent = Accent.LIME,
    /** Day-to-day spending you mean to keep to each cycle, in paise. 0 means "add up my category limits". */
    val spendingBudget: Long = 0,
    /** What you want in your accounts at the end of [yearTargetYear]; 0 is none. */
    val yearTarget: Long = 0,
    val yearTargetYear: Int = 0,
    /** File name of your profile photo in the app's private folder, or null for your initial. */
    val profilePhoto: String? = null,
    /** Add a clearly read, successful payment screenshot without showing the confirm screen first (with Undo). Off by default. */
    val autoSaveScreenshots: Boolean = false,
    /** Which of Leftover's characters keeps you company, and where. */
    val company: app.leftover.domain.BuddyChoice = app.leftover.domain.BuddyChoice(),
    /** Pages that still have to explain themselves, by [app.leftover.domain.TipPage] name. Filled when setup ends, or when you ask for the tips again. */
    val tipsLeft: Set<String> = emptySet(),
) {
    val hasPin: Boolean get() = pinHash != null && pinSalt != null
    val backupProtected: Boolean get() = backupSalt != null && backupWrappedKey != null
}

class SettingsRepository(context: Context, private val store: DataStore<Preferences> = context.dataStore) {
    companion object {
        /** ₹1 crore: anything higher is a typo, not a budget. */
        const val MAX_BUDGET = app.leftover.domain.MonthlyBudget.MAX
        private const val NO_BUDDY = "NONE"
    }

    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val name = stringPreferencesKey("name")
        val upiId = stringPreferencesKey("upi_id")
        val paydayDay = intPreferencesKey("payday_day")
        val incomeType = stringPreferencesKey("income_type")
        val usualIncome = longPreferencesKey("usual_income")
        val hideBalances = booleanPreferencesKey("hide_balances")
        val themeMode = stringPreferencesKey("theme_mode")
        val appLock = booleanPreferencesKey("app_lock")
        val hideInSwitcher = booleanPreferencesKey("hide_in_switcher")
        val billReminders = booleanPreferencesKey("bill_reminders")
        val paydayReminder = booleanPreferencesKey("payday_reminder")
        val budgetAlerts = booleanPreferencesKey("budget_alerts")
        val reminderSent = stringSetPreferencesKey("reminder_sent")
        val smsTracking = booleanPreferencesKey("sms_tracking")
        val smsCatchUpSince = longPreferencesKey("sms_catch_up_since")
        val acceptLinks = booleanPreferencesKey("accept_links")
        val captureNotifications = booleanPreferencesKey("capture_notifications")
        val smsAutoSave = booleanPreferencesKey("sms_auto_save")
        val smsNotify = booleanPreferencesKey("sms_notify")
        val smsSkippedOtp = intPreferencesKey("sms_skipped_otp")
        val smsSkippedPromo = intPreferencesKey("sms_skipped_promo")
        val keptSubscriptions = stringSetPreferencesKey("kept_subscriptions")
        val notificationApps = stringSetPreferencesKey("notification_apps")
        val irregularIncome = booleanPreferencesKey("irregular_income")
        val voiceLanguage = stringPreferencesKey("voice_language")
        val budgetView = stringPreferencesKey("budget_view")
        val backupSalt = stringPreferencesKey("backup_salt")
        val backupWrappedKey = stringPreferencesKey("backup_wrapped_key")
        val autoBackup = booleanPreferencesKey("auto_backup")
        val backupFolder = stringPreferencesKey("backup_folder")
        val backupEveryDays = intPreferencesKey("backup_every_days")
        val lastBackupAt = longPreferencesKey("last_backup_at")
        val lastBackupError = stringPreferencesKey("last_backup_error")
        val pureBlack = booleanPreferencesKey("pure_black")
        val buddy = stringPreferencesKey("buddy")
        val buddyPeeks = booleanPreferencesKey("buddy_peeks")
        val buddyEmpty = booleanPreferencesKey("buddy_empty")
        val buddyOthers = booleanPreferencesKey("buddy_others")
        val buddyPicture = booleanPreferencesKey("buddy_picture")
        val tipsLeft = stringSetPreferencesKey("tips_left")
        val dailyLog = booleanPreferencesKey("daily_log")
        val backupReminder = booleanPreferencesKey("backup_reminder")
        val pinHash = stringPreferencesKey("pin_hash")
        val pinSalt = stringPreferencesKey("pin_salt")
        val pinFailures = intPreferencesKey("pin_failures")
        val pinLockedUntil = longPreferencesKey("pin_locked_until")
        val accent = stringPreferencesKey("accent")
        val spendingBudget = longPreferencesKey("spending_budget")
        val yearTarget = longPreferencesKey("year_target")
        val yearTargetYear = androidx.datastore.preferences.core.intPreferencesKey("year_target_year")
        val profilePhoto = stringPreferencesKey("profile_photo")
        val autoSaveScreenshots = booleanPreferencesKey("auto_save_screenshots")
    }

    val settings: Flow<Settings> = store.data.map { it.toSettings() }

    private fun Preferences.toSettings() = Settings(
        onboarded = this[Keys.onboarded] ?: false,
        name = this[Keys.name] ?: "",
        upiId = this[Keys.upiId],
        paydayDay = this[Keys.paydayDay] ?: 1,
        incomeType = this[Keys.incomeType] ?: "Salary",
        usualIncome = this[Keys.usualIncome] ?: 0,
        hideBalances = this[Keys.hideBalances] ?: false,
        themeMode = this[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        appLock = this[Keys.appLock] ?: false,
        hideInSwitcher = this[Keys.hideInSwitcher] ?: false,
        billReminders = this[Keys.billReminders] ?: false,
        paydayReminder = this[Keys.paydayReminder] ?: false,
        budgetAlerts = this[Keys.budgetAlerts] ?: false,
        smsTracking = this[Keys.smsTracking] ?: false,
        smsCatchUpSince = this[Keys.smsCatchUpSince] ?: 0L,
        acceptLinks = this[Keys.acceptLinks] ?: false,
        captureNotifications = this[Keys.captureNotifications] ?: false,
        smsAutoSave = this[Keys.smsAutoSave] ?: true,
        smsNotify = this[Keys.smsNotify] ?: true,
        smsSkippedOtp = this[Keys.smsSkippedOtp] ?: 0,
        smsSkippedPromo = this[Keys.smsSkippedPromo] ?: 0,
        keptSubscriptions = this[Keys.keptSubscriptions] ?: emptySet(),
        notificationApps = this[Keys.notificationApps] ?: emptySet(),
        irregularIncome = this[Keys.irregularIncome] ?: false,
        voiceLanguage = this[Keys.voiceLanguage] ?: "en-IN",
        budgetView = app.leftover.domain.BudgetPeriod.parse(this[Keys.budgetView]),
        backupSalt = this[Keys.backupSalt],
        backupWrappedKey = this[Keys.backupWrappedKey],
        autoBackup = this[Keys.autoBackup] ?: false,
        backupFolder = this[Keys.backupFolder],
        backupEveryDays = this[Keys.backupEveryDays] ?: 7,
        lastBackupAt = this[Keys.lastBackupAt] ?: 0L,
        lastBackupError = this[Keys.lastBackupError],
        pureBlack = this[Keys.pureBlack] ?: false,
        company = app.leftover.domain.BuddyChoice(
            buddy = when (val name = this[Keys.buddy]) {
                null -> app.leftover.domain.Buddy.PENNY
                NO_BUDDY -> null
                else -> app.leftover.domain.Buddy.entries.firstOrNull { it.name == name } ?: app.leftover.domain.Buddy.PENNY
            },
            peeks = this[Keys.buddyPeeks] ?: true, onEmptyPages = this[Keys.buddyEmpty] ?: true, asPicture = this[Keys.buddyPicture] ?: false, others = this[Keys.buddyOthers] ?: true,
        ),
        tipsLeft = this[Keys.tipsLeft].orEmpty(),
        dailyLog = this[Keys.dailyLog] ?: false,
        backupReminder = this[Keys.backupReminder] ?: false,
        pinHash = this[Keys.pinHash],
        pinSalt = this[Keys.pinSalt],
        pinFailures = this[Keys.pinFailures] ?: 0,
        pinLockedUntil = this[Keys.pinLockedUntil] ?: 0L,
        spendingBudget = (this[Keys.spendingBudget] ?: 0L).coerceAtLeast(0),
        yearTarget = (this[Keys.yearTarget] ?: 0L).coerceAtLeast(0),
        yearTargetYear = this[Keys.yearTargetYear] ?: 0,
        accent = this[Keys.accent]?.let { runCatching { Accent.valueOf(it) }.getOrNull() } ?: Accent.LIME,
        profilePhoto = this[Keys.profilePhoto]?.takeIf(ProfilePhotoStore::isSafeName),
        autoSaveScreenshots = this[Keys.autoSaveScreenshots] ?: false,
    )

    suspend fun completeOnboarding(paydayDay: Int, incomeType: String, usualIncome: Long) {
        store.edit {
            it[Keys.paydayDay] = paydayDay
            it[Keys.incomeType] = incomeType
            it[Keys.usualIncome] = usualIncome
            it[Keys.onboarded] = true
        }
    }

    /** Applies the settings from a backup and marks setup as done, so the app opens straight to Home. */
    suspend fun restore(backup: BackupSettings) {
        store.edit {
            it[Keys.name] = backup.name
            if (backup.upiId == null) it.remove(Keys.upiId) else it[Keys.upiId] = backup.upiId
            it[Keys.paydayDay] = backup.paydayDay
            it[Keys.incomeType] = backup.incomeType
            it[Keys.usualIncome] = backup.usualIncome
            it[Keys.hideBalances] = backup.hideBalances
            it[Keys.themeMode] = backup.themeMode.name
            it[Keys.billReminders] = backup.billReminders
            it[Keys.irregularIncome] = backup.irregularIncome
            it[Keys.yearTarget] = backup.yearTarget
            it[Keys.yearTargetYear] = backup.yearTargetYear
            it[Keys.voiceLanguage] = backup.voiceLanguage
            it[Keys.onboarded] = true
        }
    }

    /** The settings every synced device shares. Theme, reminders, bank texts and app lock belong to this phone and stay out. */
    suspend fun shared(): org.json.JSONObject {
        val s = settings.first()
        return org.json.JSONObject().put("name", s.name).put("paydayDay", s.paydayDay).put("incomeType", s.incomeType).put("usualIncome", s.usualIncome).put("monthlyBudget", s.spendingBudget)
            .put("hideBalances", s.hideBalances).put("irregularIncome", s.irregularIncome).putOpt("upiId", s.upiId).put("yearTarget", s.yearTarget).put("yearTargetYear", s.yearTargetYear)
    }

    /** Takes them from another device. Being set up there means being set up here too. */
    suspend fun takeShared(o: org.json.JSONObject) = store.edit {
        it[Keys.name] = o.optString("name")
        val upi = o.optString("upiId"); if (upi.isBlank()) it.remove(Keys.upiId) else it[Keys.upiId] = upi
        it[Keys.paydayDay] = o.optInt("paydayDay", 1).coerceIn(1, 31)
        it[Keys.incomeType] = o.optString("incomeType").ifBlank { "Salary" }
        it[Keys.usualIncome] = o.optLong("usualIncome").coerceAtLeast(0)
        it[Keys.spendingBudget] = o.optLong("monthlyBudget").coerceIn(0, MAX_BUDGET)
        it[Keys.hideBalances] = o.optBoolean("hideBalances")
        it[Keys.irregularIncome] = o.optBoolean("irregularIncome")
        it[Keys.yearTarget] = o.optLong("yearTarget").coerceAtLeast(0)
        it[Keys.yearTargetYear] = o.optInt("yearTargetYear")
    }

    suspend fun setOnboarded() = store.edit { it[Keys.onboarded] = true }

    suspend fun clear() = store.edit { it.clear() }

    suspend fun setAutoSaveScreenshots(value: Boolean) = store.edit { it[Keys.autoSaveScreenshots] = value }

    /** Only names the photo store made are kept; anything else clears the photo. */
    suspend fun setProfilePhoto(name: String?) = store.edit {
        if (name != null && ProfilePhotoStore.isSafeName(name)) it[Keys.profilePhoto] = name else it.remove(Keys.profilePhoto)
    }
    suspend fun setHideBalances(value: Boolean) = store.edit { it[Keys.hideBalances] = value }
    suspend fun setThemeMode(value: ThemeMode) = store.edit { it[Keys.themeMode] = value.name }
    suspend fun setAppLock(value: Boolean) = store.edit { it[Keys.appLock] = value }
    suspend fun setHideInSwitcher(value: Boolean) = store.edit { it[Keys.hideInSwitcher] = value }
    suspend fun setBillReminders(value: Boolean) = store.edit { it[Keys.billReminders] = value }
    suspend fun setPaydayReminder(value: Boolean) = store.edit { it[Keys.paydayReminder] = value }
    suspend fun setBudgetAlerts(value: Boolean) = store.edit { it[Keys.budgetAlerts] = value }
    suspend fun reminderSent(): Set<String> = store.data.first()[Keys.reminderSent] ?: emptySet()
    suspend fun setReminderSent(keys: Set<String>) = store.edit { it[Keys.reminderSent] = keys }
    suspend fun setBackupKey(salt: String?, wrappedKey: String?) = store.edit {
        if (salt == null || wrappedKey == null) { it.remove(Keys.backupSalt); it.remove(Keys.backupWrappedKey) } else { it[Keys.backupSalt] = salt; it[Keys.backupWrappedKey] = wrappedKey }
    }
    suspend fun setAutoBackup(on: Boolean, folder: String?, everyDays: Int) = store.edit {
        it[Keys.autoBackup] = on
        if (folder == null) it.remove(Keys.backupFolder) else it[Keys.backupFolder] = folder
        it[Keys.backupEveryDays] = everyDays
    }
    suspend fun recordBackup(at: Long?, error: String?) = store.edit {
        if (at != null) it[Keys.lastBackupAt] = at
        if (error == null) it.remove(Keys.lastBackupError) else it[Keys.lastBackupError] = error
    }
    suspend fun setIrregularIncome(value: Boolean) = store.edit { it[Keys.irregularIncome] = value }
    suspend fun setVoiceLanguage(value: String) = store.edit { it[Keys.voiceLanguage] = value }
    suspend fun setBudgetView(value: app.leftover.domain.BudgetView) = store.edit { it[Keys.budgetView] = value.name }
    suspend fun setIncome(incomeType: String, usualIncome: Long) = store.edit { it[Keys.incomeType] = incomeType; it[Keys.usualIncome] = usualIncome }
    suspend fun setAcceptLinks(value: Boolean) = store.edit { it[Keys.acceptLinks] = value }
    suspend fun keepSubscription(id: Long) = store.edit { it[Keys.keptSubscriptions] = (it[Keys.keptSubscriptions] ?: emptySet()) + id.toString() }
    suspend fun setSmsAutoSave(value: Boolean) = store.edit { it[Keys.smsAutoSave] = value }
    suspend fun setSmsNotify(value: Boolean) = store.edit { it[Keys.smsNotify] = value }
    suspend fun addSmsSkipped(otp: Int, promo: Int) = store.edit {
        it[Keys.smsSkippedOtp] = (it[Keys.smsSkippedOtp] ?: 0) + otp
        it[Keys.smsSkippedPromo] = (it[Keys.smsSkippedPromo] ?: 0) + promo
    }
    suspend fun setCaptureNotifications(value: Boolean) = store.edit { it[Keys.captureNotifications] = value }
    suspend fun setNotificationApp(packageName: String, allowed: Boolean) = store.edit {
        val current = it[Keys.notificationApps] ?: emptySet()
        it[Keys.notificationApps] = if (allowed) current + packageName else current - packageName
    }
    suspend fun setSmsTracking(value: Boolean) = store.edit { it[Keys.smsTracking] = value }
    suspend fun setSmsCatchUpSince(at: Long) = store.edit { it[Keys.smsCatchUpSince] = at }
    suspend fun setPaydayDay(value: Int) = store.edit { it[Keys.paydayDay] = value }
    suspend fun setUpiId(value: String?) = store.edit { if (value == null) it.remove(Keys.upiId) else it[Keys.upiId] = value }
    suspend fun setName(value: String) = store.edit { it[Keys.name] = value }
    suspend fun setYearTarget(paise: Long, year: Int) = store.edit { it[Keys.yearTarget] = paise.coerceIn(0, MAX_BUDGET * 100); it[Keys.yearTargetYear] = year }
    suspend fun setSpendingBudget(paise: Long) = store.edit { it[Keys.spendingBudget] = paise.coerceIn(0, MAX_BUDGET) }
    suspend fun setAccent(value: Accent) = store.edit { it[Keys.accent] = value.name }
    suspend fun setCompany(value: app.leftover.domain.BuddyChoice) = store.edit {
        it[Keys.buddy] = value.buddy?.name ?: NO_BUDDY
        it[Keys.buddyPeeks] = value.peeks
        it[Keys.buddyEmpty] = value.onEmptyPages
        it[Keys.buddyPicture] = value.asPicture
        it[Keys.buddyOthers] = value.others
    }
    suspend fun setTipsLeft(pages: Set<String>) = store.edit { it[Keys.tipsLeft] = pages }
    suspend fun finishTips(page: String) = store.edit { it[Keys.tipsLeft] = it[Keys.tipsLeft].orEmpty() - page }
    suspend fun setPureBlack(value: Boolean) = store.edit { it[Keys.pureBlack] = value }
    suspend fun setDailyLog(value: Boolean) = store.edit { it[Keys.dailyLog] = value }
    suspend fun setBackupReminder(value: Boolean) = store.edit { it[Keys.backupReminder] = value }
    suspend fun setPin(hash: String?, salt: String?) = store.edit {
        if (hash == null || salt == null) { it.remove(Keys.pinHash); it.remove(Keys.pinSalt) } else { it[Keys.pinHash] = hash; it[Keys.pinSalt] = salt }
        it[Keys.pinFailures] = 0
        it[Keys.pinLockedUntil] = 0L
    }
    suspend fun setPinFailures(failures: Int, lockedUntil: Long) = store.edit { it[Keys.pinFailures] = failures; it[Keys.pinLockedUntil] = lockedUntil }
}
