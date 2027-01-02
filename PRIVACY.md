# Privacy

Leftover is designed so that nobody but you can read your financial data.

- **An account is optional.** Leftover works without one. An email and password are needed only for Sync, which keeps your devices the same.
- **Online for two things.** Sync, only after you sign in to it. And updates: once a day, when you open it, the app asks GitHub for the newest version number. It sends nothing about you, your phone or your money; GitHub sees your IP address, as any website does. Switch it off in **Settings → Updates**. Nothing is downloaded until you tap, and a file is only used if it comes from this project's page, matches the checksum in the release notes and is signed with the same key as the app you have.
- **No tracking.** No analytics, advertising IDs or third-party SDKs.
- **Stored on your phone.** Transactions, accounts, goals, bills and settings are kept in an on-device database. Automatic cloud backup is turned off (`android:allowBackup="false"`).
- **The database file is encrypted.** It uses SQLCipher (AES-256) with a random passphrase made on your phone. That passphrase is stored only wrapped by a key that never leaves the Android Keystore, so a copy of the file taken off the phone can't be read. An older, unencrypted database is converted the first time the new version opens it, and the plain file is removed only after the encrypted copy has been checked row by row.
- **You control your data.** Export everything as CSV from Settings, or delete everything with one tap.

## Permissions the app holds

| Permission | Why |
|---|---|
| `RECORD_AUDIO` | Voice entry, requested only when you tap the mic |
| `POST_NOTIFICATIONS` | The reminders you switch on. Requested the first time you switch one on (Android 13+) |
| `INTERNET` | Sync, only after you sign in to it, and looking for and downloading new versions of Leftover. Android grants it without asking |
| `REQUEST_INSTALL_PACKAGES` | Hands a downloaded update to Android's installer. You allow it once in Android's settings, and Android still asks before every install |
| `USE_BIOMETRIC`, `USE_FINGERPRINT` | App lock, through Android's own prompt. Added by the AndroidX Biometric library. Leftover never sees your fingerprint or face, only whether Android said yes |
| `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `ACCESS_NETWORK_STATE` | Added automatically by AndroidX WorkManager, which refreshes the home-screen widgets and, if you use Sync, syncs about once an hour in the background. Leftover also uses `RECEIVE_BOOT_COMPLETED` to put your reminders back after the phone restarts. `ACCESS_NETWORK_STATE` only lets Android's scheduler know whether the phone is online. |

**Leftover can't read your SMS or other apps' notifications.** Versions up to 0.11.1 could, if you turned it on. Since v0.12 the app doesn't have those permissions at all, so Android would refuse even if it tried.

You can check this yourself: build the app and run `aapt2 dump permissions app-debug.apk`.

## Sync and the web app (v0.12)

Sync is off until you create an account or sign in, on Android in **Settings → Sync** or on the web app at leftover.harshaltiwari.xyz. It keeps the same entries on every device you sign in on.

- **Locked before it leaves.** Each entry is encrypted on your device with AES-256-GCM. The key is random and is itself locked with a key made from your password (PBKDF2-HMAC-SHA256, 600,000 rounds). The server never receives your password or that key, so it can't read amounts, shops, names or notes, and neither can the people who run it.
- **What the server keeps:** your email address, the names of your devices (such as "Motorola edge 40 neo") and when each was last used, how many records you have and when they changed, and the records in locked form. It also stores a scrambled value made from your password, to check that it's you.
- **What isn't synced:** receipt photos, your profile photo, waiting items in the review queue, voice, app lock, and switches that belong to one phone.
- **No emails.** Leftover doesn't send any and doesn't check that the address is yours. It is only the name of your account.
- **If you forget your password,** the recovery code you were given is the way back in. Or, on a device that is still syncing, you can start again with a new password. With neither, the synced copy can't be opened by anyone. What's on your devices stays there.
- **You can leave.** *Stop syncing this phone* keeps your entries on the phone and leaves the server copy. *Delete my synced copy* removes the account and everything the server held for it. Cloudflare's own recovery history can hold the locked records for up to 30 days after that.
- **Where it runs.** The server is a Cloudflare Worker, so Cloudflare handles the connection and sees your IP address, as any website host does. Leftover adds no analytics or tracking to it. The code is in `web/`, and the check on repeated wrong passwords uses your IP address for about a minute.
- **On the web app,** entries are also kept in your browser's storage on that device so it works offline. That copy isn't encrypted by Leftover, so use it on your own devices, and sign out and delete the data on a shared one.

## Voice entry (v0.2)

Voice entry is optional and only asks for the **microphone** permission when you tap the mic. You can always type the sentence instead, and that works without any permission.

Leftover never records, stores or sends audio itself. The words are turned into text by **your phone's speech recognition service**, which is outside Leftover's control:

- On Android 13+ with an on-device recognizer, Leftover uses it, and audio stays on the phone.
- Otherwise Leftover asks the system recognizer to prefer offline mode, but whether audio is processed online depends on your phone's speech service (usually Google's) and its settings. If that matters to you, use the typed option or install an offline speech pack.

Only the recognised *text* reaches Leftover, and it is parsed on the device. Nothing is saved until you confirm the review screen.

## Brand logos

Entries and bills show a shop's or service's logo when Leftover knows its name. The logos are built into the app. For a fixed list of well-known apps, Leftover also asks Android whether that app is on your phone, only to draw its own icon. The answer isn't saved, and nothing leaves the phone. The list is in `AndroidManifest.xml`, under `<queries>`.

## Home-screen widgets (v0.2)

Widgets read the same on-device data. Amounts follow **Hide balances**: when it's on, widgets show `₹ ••••` for your balance, budgets and bills. Quick log's buttons still name the amount each one saves. Number pad, Tap and save and Quick log write an entry only when you tap to save it, and offer Undo for ten minutes. Their taps can only come from the widgets themselves, not from another app. With **App lock** on, Number pad and Tap and save show plain categories instead of the places you use.

## Split and friends (v0.3)

Friends' names, their optional UPI ids, groups, split bills and settle-up records are stored in the same on-device database as everything else. They leave the phone only if you use Sync, encrypted like everything else, and Leftover never reads your contacts: you type each name yourself.

**Settle up** draws a UPI QR on your phone with the friend's name, UPI id, the amount and a short note, and lets you copy the UPI id. The QR is saved to your gallery (`Pictures/Leftover`) only when you tap *Save QR*; like any picture there, other apps you've given photo access, or a gallery backup you use, can then see it, so delete it once you've paid. You pay in your own UPI app, outside Leftover's control. Leftover cannot see whether it succeeded, so it asks you before recording anything. This needs no extra permission.

**Remind** writes a message with the friend's name, what they owe, up to a few bill names and, if you've added it, your own UPI id. You can edit it. Leftover then opens WhatsApp or the app you pick with that message (and a UPI QR, if you attach one); nothing is sent until you choose the chat and send it there. Your UPI id is kept on the phone with your other settings, in your backups, and in your synced copy if you use Sync.

## Payment texts you share

Leftover never opens your messages. If you select a payment text and share it to Leftover, or share a payment screenshot, it reads the amount and the place from that one item on your phone and fills in an entry for you to check. The text itself isn't kept.

**If you used bank-text tracking in an older version:** the payments it saved stay as ordinary entries, and anything still waiting stays in the review queue. The names of the banks that texted you, and short fingerprints of texts already read, may still be in the database on your phone; they aren't used for anything now. To remove all of it, use **Settings → Rules and other apps → Delete payments from texts and apps**. Entries you typed yourself are never touched.

## Reminders

Bills due, payday, budget limits and a backup nudge are each off until you switch them on, and they are worked out on the phone by Android's WorkManager. On the lock screen a reminder only says that something is waiting. Amounts are left out of reminders when Hide balances is on.

## App lock and the app switcher

**App lock** uses your phone's own fingerprint, face or screen lock, through Android's biometric prompt. You can also set a **Leftover PIN** (4–6 digits): only a salted PBKDF2-HMAC-SHA256 hash of it is stored, never the PIN, along with a count of wrong tries so the pad can make you wait after five. The PIN is not part of backups. **Hide in the app switcher** blanks the preview in recent apps (on Android 12 and older it does this by blocking screenshots).

## Entries from other apps

If you switch on **Accept entries from other apps**, a `leftover://capture` link can hand Leftover an amount and merchant. Such an entry only ever lands in the review queue; nothing is added without you.

## Backup and restore

**Back up to a file** (Settings → Storage and backup) saves everything you entered (accounts, transactions, goals, bills, EMIs, friends, groups, tags, rules and settings) as one file in a place you choose, using Android's own file picker. Leftover doesn't upload it anywhere. If you use Sync, restoring a file also replaces what's on your other synced devices.

- **Passphrase protection.** If you set a passphrase, the file is encrypted with AES-256-GCM, with a key derived from your passphrase (PBKDF2-HMAC-SHA256, 310,000 rounds). Leftover cannot recover a lost passphrase, because it never leaves your head: the app stores only a key wrapped by the Android Keystore so scheduled backups can run. Without a passphrase the file is plain text that anyone can read, and the screen says so before you save.
- **Automatic backups.** You can pick a folder and a schedule. Leftover writes dated files there and keeps the newest five.
- **Restore** replaces what is on the phone. If the file can't be read or the passphrase is wrong, nothing changes.
- Not included: waiting items in the review queue, and phone-specific settings (app lock, reminders).

## Importing from a file

**Import** reads a CSV or Excel file you choose (a bank statement, or an export from Splitwise or Money Manager), on the phone, shows a preview, and saves nothing until you tap Import. A Splitwise file brings in the names of the people in that group. Leftover remembers the file's name and when you imported it, so you can undo that import later; the file itself isn't kept.

## Payment screenshots and receipt photos (v0.6)

- **Sharing a screenshot to Leftover** (from Google Pay, PhonePe, Paytm, your gallery or anywhere with a Share button) reads its text **on the phone** with Tesseract, an open-source text recogniser built into the app with its English model. Nothing is uploaded; the reading happens on the phone. Leftover picks out the amount, who was paid, the date and time and the UPI reference, and opens Quick add for you to check. **Nothing is saved until you tap Add** on the screen that shows what was read (unless you've switched on skipping the check, which is off by default).
- The recognised text itself is not stored, only the fields you save. A temporary full-size copy used for reading is deleted straight after.
- The screenshot is kept as the entry's **receipt photo**, shrunk, in the app's private folder, where other apps can't see it. Remove it from Quick add or the transaction's page. Photos you remove, or that belong to deleted entries, are cleaned up the next time the app opens.
- Receipt photos are **not part of backup files or Sync**, and **Delete everything** removes them.
- Taking a receipt photo uses your camera app through Android's own "take a picture" screen, so Leftover doesn't hold the camera permission.
