# Roadmap

The full design has 45+ screens. v0.1 shipped the core, v0.2 added widgets and voice, and v0.3 added Split, v0.4 added automatic tracking from bank texts, v0.5 added the money-you-owe tools, reminders, app lock and encrypted backups, and v0.6 adds reports, Ask and most of the remaining design; the rest is staged so each release is usable and honest: **nothing appears in the app until it works.**


## Removed in the cleanup (v0.9.2)

Six features that saw little use were taken out to keep the app focused. Their stored data (wishlist items, challenges, reward points) is left in the database and backups untouched, so nothing is lost:

- Weekly check-in and challenges, and its Sunday reminder
- Wishlist and its cooldown (and the "Kept by waiting" stats)
- Card reward points and their expiry (credit limit and fee waiver stay)
- EMI prepayment what-ifs (EMI tracking stays)
- Ask about your money
- The in-app updater: the app no longer has the internet or install-apps permission

## v0.1: core (shipped)

Opening animation, onboarding, Home, Quick add, Activity, Accounts, Budgets, Goals, Bills, Wishlist, "Can I afford this?", Insights, Recap, Settings, CSV export.

## v0.2: capture without opening the app

- [x] **Home-screen widgets** (Jetpack Glance): *Left to spend* in small, medium and large layouts with "− Expense" / "+ Income" buttons, and a *Quick log* widget with one-tap buttons built from your own repeat spends plus a real Undo. Both respect *Hide balances* and follow light/dark.
- [x] **Voice entry**: Android `SpeechRecognizer` (on-device when available) plus a typed fallback; understands amounts like "1,250", "2k", "1.5 lakh" and "twelve hundred", dates like "yesterday", and always shows an editable review before saving.
- [ ] Lock-screen widgets (only Android 14+ tablets support them) and a widget configuration screen.
- [x] **Hindi speech and Hinglish.** Pick English or Hindi in Settings → Appearance and language; the parser knows Hindi number words and Devanagari digits.
- [x] **UPI-screenshot capture** (v0.6): share a screenshot to Leftover and it's read on the phone with Tesseract (open source). Item-by-item receipt splitting is still to come.
- [x] **Statement import (CSV)**: column mapping, date format, preview, duplicate flags, nothing saved until you tap Import.
- [ ] PDF statements, automatic transfer detection on import, and per-row duplicate decisions.

## v0.3: Split and shared money

- [x] **People, groups and shared expenses**, with a *Friends owe you / You owe* summary on the new Split tab (it replaces Insights in the bottom bar; Insights is now opened from Home and Split).
- [x] **Split a bill** equally, by exact amounts or by shares. Nothing saves until the parts add up to the total (largest-remainder rounding, so no paise are lost). Only your share counts toward your budgets, whether you or a friend paid.
- [x] **Settle up** with a UPI QR to save and pick in your UPI app (up to ₹2,000, UPI's limit for a saved QR) or the UPI id to copy, then asking "Did the payment go through?". The app never assumes a payment succeeded. Cash and "paid another way" are recorded directly, and a friend paying you is recorded by hand (Android has no way to request money).
- [x] **Groups** for flatmates, trips and events: group total and your share, an optional budget for trips and events, spending by category, who owes whom, and the fewest payments to settle.
- [x] Money friends owe you shows as *Coming back* and is **not** counted in Left to spend until they pay.
- [x] Trip and event dates, archiving a group (v0.6), and **deleting a group**: its bills and payments stay on each friend's page, so balances never change.
- [x] **Editing a split bill**: tap a bill on a friend or group screen. It keeps its transaction, so receipts, tags and Needed / Worth it / Regret survive.
- [x] **Repeating shared bills** such as rent: turn on "Repeat every month" when splitting equally and Leftover adds the split again on its day.
- [ ] Settling a group payment that doesn't involve you. Only your own payments are tracked.
- [ ] Remove the unused `shared` column from bills (needs a database migration).

## v0.4: automatic tracking (Android only)

**Removed in v0.12.** Google Play Protect blocks a downloaded app that lists SMS or notification access, so people couldn't install Leftover from the website. Sharing a payment text or screenshot, capture rules and the review queue stay. What was built:

- [x] Opt-in **bank SMS** reading, parsed on the device. Only named senders (`AX-HDFCBK`) are read, never phone numbers; any text mentioning an OTP is discarded; the text is never stored, only amount, merchant, date, direction and the last four digits.
- [x] **Notification** for each tracked item, with one-tap category buttons for new merchants and an Undo for items saved on their own. The lock screen shows no amounts.
- [x] **Review queue** (also reachable from a Home banner) for new merchants, new accounts, money coming in, possible transfers and card payments, possible duplicates of something you typed, and texts the reader isn't sure about.
- [x] **Per-sender control**, an optional one-time **scan of the last 30 days**, and **Turn off and delete SMS data**.
- [x] **UPI-app notifications** as a second source, from an allow-list of apps you tick, with a separate Notification-access switch and de-duplication against bank texts.
- [ ] More bank formats for texts you share. The reader is tested on common shapes only; reports of texts it misreads (with the numbers and names removed) are welcome.
- [x] **Linking an account to its digits** from the account screen (Edit account → last digits), not only from the review queue.
- [x] **Catch up after a restore or reinstall**: a restored backup remembers when it was made, and the bank texts that arrived since then are read once the SMS permission is there (automatically if it already is; otherwise a note on Home leads to it). It never reaches back before the backup, so nothing is added twice.

## v0.5: money you owe, reminders and safety

- [x] **EMIs**: schedule, outstanding balance, prepay what-if with the interest it saves, and an EMI line in Left to spend.
- [x] **Credit-card statement cycle**: statement and due days, billed vs unbilled, interest-free days for a purchase today, and only the billed part set aside in Left to spend. Record a bill payment as a transfer.
- [x] **Card extras**: credit-limit use, annual-fee waiver progress, reward points and their expiry, and a fees-and-charges card in Insights. A fee detector labels bank-charge texts.
- [x] **Cash wallet** with ATM withdrawals and a "count your cash" fix-up.
- [x] **Irregular-income mode**, **tags and events**, **quick-add templates**, **festival funds**.
- [x] **Weekly check-in and challenges**, with no streaks.
- [x] **Reminders**: bills due, payday, budget limits and the weekly check-in, each switched on by you, plus one-off "remind me on payday" and "remind me to cancel".
- [x] **App lock** with the phone's own biometric or screen lock, and **hide in the app switcher**.
- [x] **Backup**: passphrase-encrypted files, scheduled backups to a folder, restore from the welcome screen.
- [x] **Settings** regrouped into Your money, Add entries automatically, Reminders, Keep your data safe and Look and language, with sub-screens for Money rhythm, Appearance and language, Privacy and permissions, About and Delete.
- [x] Large-text pass on shared components (buttons, list rows, chips and segmented controls wrap instead of clipping).

## v0.6: reports, ask, and the rest of the design

- [x] **Reports for any period** with presets and a date picker, money in vs out, a category donut, a table view for every chart, and **PDF / CSV export**.
- [x] **Needed · Worth it · Regret** on each spend, added up in Reports, with a Regrets filter on Activity.
- [x] **Ask about your money**, on-device and rule-based, always showing the transactions behind each answer.
- [x] **Share a payment screenshot to add an expense**: read on the phone with Tesseract (Apache-2.0), amount, payee, date, time and UPI ref filled in, category guessed from past spends, failed / pending payments and likely duplicates flagged. Also from "Read a payment screenshot" in Quick add.
- [x] **Receipt photo attachment** (camera or gallery) and a "Has receipt" filter.
- [x] **Swipe to delete with Undo** and sticky day headers on Activity.
- [x] **Recap shared as an image**, respecting "Hide amounts when sharing".
- [x] **Leftover PIN** with lockout, usable on phones without a screen lock.
- [x] **Trip and event dates**, a **My share / Whole group** toggle and **archiving** on group screens.
- [x] **Widget quick-entry sheet** over the launcher and a **today-spent line** on the Left to spend widget.
- [x] **Launcher shortcuts**, **pure black** dark mode, **"log today"** and **backup** reminders.

## v0.7: the redesign

- [x] **Safe to spend today** with feedback for tomorrow, and a pace warning on Home.
- [x] **Home** rebuilt around three numbers: left until payday, safe today, and money set aside for goals.
- [x] **Insights tab** with Week · Month · Year and budget vs actual. Split moves into Plan and Home.
- [x] **Accent colour and font** pickers in Settings → Appearance.
- [x] **Profile** screen.
- [x] **Quick add** date strip, recent categories first, safe-today impact.
- [x] **Category picker**: a grid that opens to the brands and places in each category, search over both, more categories to add, and a new-category sheet with emoji and brand logos. Paise on the keypad and a month calendar for the date.
- [x] **Excel export** of everything or any period: a summary, every entry, and category totals.
- [x] **Investment and loan accounts**, counted in net worth and never in Left to spend.
- [x] **Card cashback**: an estimate from a rate you set, and recording what arrives.
- [x] **Which bills a repayment covers**, ticked while settling up and shown on both.
- [x] **Plan** "spoken for" card; soft-shadow cards and a floating tab bar.

## v0.8: built test-first

- [x] **One monthly spending budget** with pace and status on Plan.
- [x] **Money timeline**: day by day until payday, ending on Left to spend.
- [x] **"Can I afford this?"** in today's terms, with every number it changes and a typed price.
- [x] **Payment screenshots save themselves** when clear (with Undo, limits and a switch).
- [x] **Edit and hide accounts**; **editable setup bills**; **profile photo**; **icons** across the app.
- [x] **Activity**: swipe right to change category, More filters. **Entry page**: read fields, payee stats, similar spends.
- [x] **Goals behind their date** strip; **Home states** for no balance, over until payday and payday.
- [x] **Bank-text notifications** and the widget in safe-today terms; counting numbers and a sweeping ring, off with "Remove animations".
- [x] **Instrumented journey tests** that run on the JVM and on a phone.
- [ ] Four-question onboarding with a saving target, and a lock-screen redesign.

## Next version (not released yet)

- [x] **Opens about two seconds faster** from cold: the encrypted database is unlocked once instead of five times.
- [x] **New look**: each page has one big number in lime on ink that reaches the top edge, and its details on a pale sheet with round corners below. Scrolling slides the sheet up and keeps a small copy of the number at the top. Rows sit straight on the sheet, with lighter text and round buttons. Every category and feature has its own soft tint. Lavender, peach and sky are there as accents.
- [x] **Settings rebuilt** as tinted tiles and cards: accounts with a total you can switch (have, to spend, owe, net worth), bank SMS explained on a sample text, bills picked from a catalog, and categories as cards with what each took this cycle and the logos of its places, with one sheet to rename, restyle, hide or merge.
- [x] **One bottom bar**: Add and voice joined side by side in the middle, with Today, Money, Plan and People around them.
- [x] **One calendar everywhere**: swipe or tap the name to change month, a ring on today, and a first and last day on one page with a band between them, for reports, trips and filters.
- [x] **Browse by month on Money**: arrows or a month grid with what you spent in each, a filter button that counts what you'll see, and the places each category's money went to in Reports.
- [x] **A target for the year**: what you want in your accounts on 31 December and what that takes each month.
- [x] **Four named tabs, each answering one question**: Today (can I spend?), Money (where did it go?), Plan (what's coming?) and People (who owes whom?), with Add and voice in the middle. Reports, accounts and trips are in Money; Settings open from your photo on Today, with your profile at the top.
- [x] **Brand logos** on entries, bills, categories and the places in them, **Again** to repeat an entry, and entries that open as a sheet with the changes behind Edit.
- [x] **Group pages** with Expenses, Settle up and Totals tabs, search, and "you lent / you borrowed" on each bill. **Split by percent.**
- [x] **Reminders to friends**, sent by you from your own messaging app, with your UPI id and an optional QR.
- [x] **Several entries in one sentence**, reviewed and undone together. **Sums on the Quick add keypad.**
- [x] **Bill calendar** for the cycle, and "Did you pay it?" on Today when a bill is due.
- [x] **Spending so far against last cycle** in Insights, and **month by month** on each goal.
- [x] **Import from Splitwise and Money Manager**, and statements as .xlsx. Built from the formats as described publicly and not yet checked against many real exports; reports of files it misreads are welcome.
- [x] **Voice picks the category and logo** for every entry, understands the account ("auto 120 cash"), and takes corrections ("sorry, entry one, ten rupees").
- [x] **Splitting explains itself**: before you add anyone, People shows a dinner for friends you can try with more or fewer people.
- [x] **Undo a whole import**, straight after it or later, without touching anything else.
- [x] **A statement sheet for each account** in the Excel export, with a running balance.
- [x] **Fewer things in the way**: Insights and Reports are one page; tags are now Trips, listed with the ones you share; budgets count payday to payday (weekly and monthly stay for anyone already using them); capture rules and entries from other apps are under Advanced; irregular income shows for freelance or mixed income; one font instead of four. Nothing you saved is removed.
- [x] **Goals one question at a time**: what for, how much, by when, with each payday's share stacking up to the price. The date can be a number of paydays, a day from the calendar, or none.
- [x] **Reports by month**: 3 months, 6 months and this year as a point for each month, the last seven days, biggest spends and totals by account for any period.
- [x] **A clearer payday**: slide to your day on a sheet in Settings and see how far through the cycle you are.
- [x] **Calmer Settings, Reports and Categories**: four tiles and plain rows, where it went as bars with their share, categories as a grid with their logos, and "Saved · Undo" as a small pill at the top.
- [x] **Bank texts name the place**: more banks' wording, billing names turned into the shop you know, a category to start from for a new place (it still asks first), and a bank text shared to Leftover is read with no SMS permission.
- [x] **Real logos for 211 of the 215 brands**: 43 more now show the brand's own app icon (IRCTC, AJIO, DMart, Lenskart and others), and **Figtree** as the app's font.
- [x] **Motion**: one soft-landing feel for screens, tabs, lists, digits and charts, off with "Remove animations".
- [x] **Motion on scroll**: a page's number and title shrink into the bar as you scroll, the chart falls back behind the sheet, charts and sections wait until you reach them, and the report line reshapes between dates.
- [x] **Characters, a tour and first-time tips**: 32 characters of Leftover's own that blink, wave, cheer and sleep, a page to choose one or none and where it shows, a five-page tour before setup, and each main page explaining itself once. "How Leftover works" in Settings plays it all again.
- [x] **Characters around the app**: all 32 have a place, on empty pages, beside page titles in Settings, and when something is saved, settled, imported or can't be found. Pages full of numbers stay clear, and one switch leaves it all to the one you picked.
- [x] **Everyday, weekly and monthly categories**: milk and dairy, auto and cab, quick delivery, vegetables and fruit, recharge and Wi-Fi, electricity and gas, house help, EMI and SIP, each with its own apps and things, and used by voice and bank texts once you have them.
- [x] **Clearer first days**: a spend before any balance asks for the balance instead of showing red, empty pages have a button, Money has one Filters button, and "month" and "since payday" replace "cycle".
- [x] **Bills that skip months**: every 2, 3 or 6 months, or every year, counted from a day you pick, on Android and the web.
- [x] **All 44 characters redrawn**, each with four animations (own move, hello, cheer, sleepy). Leftover picks who shows from your own figures, on the phone, and Settings says why.
- [x] **A page for each friend**: what's owed, what each of you covered, and the groups you share.
- [x] **A way to the web app from the Android app**: a row in Settings, and Open and Share link buttons on the Sync page.
- [x] **One character on every main page**, going up with the page as you scroll, and drawn from a saved picture so it stays smooth.
- [x] **A real last working day**: payday can be the last weekday of each month, worked out month by month, on Android and the web. Bank holidays aren't counted.
- [x] **Your own names and the right time**: rename cards, accounts, cash, EMIs, trips, groups and templates, and put a time on every entry and split, on Android and the web.
- [x] **Updates inside the app**: Today says when a new version is out. It's downloaded on a tap, checked for size, checksum and signing key, and Android asks before installing.

## Not built, on purpose or not yet

- [ ] **Reading shop receipts line by line** and splitting their items across categories. Payment screenshots are read since v0.6 (Tesseract, on the phone); paper receipts are harder to read reliably.
- [x] **Divide one payment across categories**: from an entry's page, split one bill into up to six parts, each in its own category, that always add up to what was paid. Parts stay linked: join them back into one, or delete them together.
- [x] **Encrypting the database itself**: SQLCipher (AES-256) with a random passphrase wrapped by an Android Keystore key. An existing plain file is converted on first open and removed only after the encrypted copy is checked.
- [x] **Cycle switch** (payday / weekly / monthly) on Budgets: count categories by pay cycle, by week (Monday to Sunday) or by calendar month. Limits stay per pay cycle and are scaled to the days shown; the choice is remembered.
- [ ] **A linked goal** on trip screens.
- [x] **Bill-reminder widget**: a "Bills due" home-screen widget lists the next unpaid bills, overdue first, with what's due this week; tapping opens Bills.
- [x] **Widgets that save on the home screen**: *Number pad* and *Tap and save* add an expense without opening the app, with Undo. An *Add bar* for a quick add or voice, real logos on *Quick log*, a bar for each day on *Left to spend*, and Figtree in all of them.
- [ ] Lock-screen widgets.
- [x] Remind a friend: Leftover writes the message and opens WhatsApp or another app; you choose the chat and send it. It still can't contact anyone itself.

## Also planned

- [x] Backup to a file and restore from it. Restoring replaces everything; there is no merge.
- [x] Encrypt the backup file with a passphrase.
- [ ] Android 360 dp layout pass on every screen, and a full 200% font-size pass screen by screen.
- [ ] Hindi and other Indian-language UI.
- [x] Instrumented (device) tests for the Compose screens.

Ideas and votes welcome in the issue tracker.
