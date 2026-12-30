<p align="center">
  <img src="docs/brand/logo.png" alt="Leftover" width="420">
</p>

<p align="center"><b>Know where your money goes. Track it quickly. Save for what matters.</b></p>

<p align="center"><a href="https://harshaltiwari-build.github.io/leftover/">Website</a> · <a href="https://github.com/harshaltiwari-build/leftover/releases/latest">Download for Android</a> · <a href="https://leftover.harshaltiwari.xyz">Web app for iPhone and computer</a></p>

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/app/home-dark.webp"><img src="docs/img/app/home-light.webp" alt="Today, with what you have spent this cycle and a bar for each day" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/app/add-dark.webp"><img src="docs/img/app/add-light.webp" alt="Adding an expense, with real logos" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/app/bills-dark.webp"><img src="docs/img/app/bills-light.webp" alt="Recurring bills on a calendar" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/app/insights-dark.webp"><img src="docs/img/app/insights-light.webp" alt="Reports" width="23%"></picture>
</p>

Leftover is a free, open-source money app for Android, iPhone and computer, made for students, first-job earners and freelancers in India. It shows **what you've spent**, day by day, and right under it **what's left until payday**: the money you can still use after bills, card dues and goal savings are set aside.

- **Offline-first and private.** Everything lives in a database on your phone. No bank login, no analytics, no ads.
- **On every device, if you want.** The [web app](https://leftover.harshaltiwari.xyz) installs on iPhone, Mac and Windows. Sign in with one email and password and the devices stay the same by themselves. Entries are encrypted on your device first, so the server can't read them.
- **Built around payday, not the calendar.** Budgets, goals and comparisons follow your pay cycle.
- **Trustworthy accounting.** Transfers between your accounts and credit-card repayments are never counted as spending; refunds reduce spending; money friends owe you isn't counted until it arrives.
- **Every number can show its maths.** Tap **How?** on Today to see exactly where the amount left until payday comes from.

**Website:** [harshaltiwari-build.github.io/leftover](https://harshaltiwari-build.github.io/leftover/)

> **Status: early (v0.12.0).** The core app works end to end. See the [roadmap](ROADMAP.md) for what's next.

## What's in v0.11

| Area | Features |
|---|---|
| Start | Animated opening, a five-page tour, onboarding that records a first expense, payday and balance set-up, bills you can rename, price, date or remove, then tips the first time you open each main page |
| Characters | 44 of our own, from a coin and a tiffin box to a lock and a ladder. Pick one, or none, to keep you company. **Each page has its own beside the title**: Ghadi with bills, Safar on trips, Naksha on Plan, Khoji in reports, Tala on the app lock, Laddu when you're settling up. Choose where they show: when you pull a page down, around the app, as your picture, or only the one you picked |
| Today | *What have I spent?* **Spent this cycle** over a bar for each day, with arrows to go back month by month; Came in and **Left until payday** under it, with the full breakdown under How?; recent entries, **"Did you pay it?"** for a bill that's due, a short list of what needs you, recurring payments, goals, **safe to spend today** with a ring and tomorrow's amount, **"Can I afford this?"** in today's terms, a **day-by-day timeline to payday**; calm states for no balance yet, over until payday and payday |
| Add | **Add and voice side by side** in the middle of the floating bar. The four things you add most as tiles, then **All**: every category opens to show its **brands and your own places** (about 215 brands), with search. **More to add, sorted by how often people pay**: every day (milk, auto and cab, quick delivery), every week (vegetables and fruit, fuel, movies), every month (rent, recharge and Wi-Fi, electricity and gas, house help, subscriptions, EMI and SIP). Icons that follow your words ("chai", "auto", "petrol"). Quick add (amount first, a keypad that does sums and paise, a calendar for any past date, new categories with an emoji or a logo), expense / income / transfer, undo; **voice entry** ("spent 180 on coffee today") with a review step and a typed fallback, **several entries in one sentence** ("dinner 840, auto 120"); **share a payment screenshot** to Leftover (or pick one in Add) and it reads the amount, payee, date and UPI ref on the phone, guesses the category from past spends, and warns about failed payments and likely duplicates; **clear, successful payments save themselves** with Undo (switch in Settings) |
| Widgets | **Number pad** (type an amount, tap where it went, saved, with Undo: the app never opens), **Tap and save** (₹10, ₹50, ₹100 and ₹500 add up, then tap a place), **Quick log** (one-tap repeat spends with their logos, Undo, and Other to add anything else), **Left to spend** (six layouts, with today's safe amount, a bar for each day of the cycle, budgets, and Expense and Income, which turn the widget into a small pad and back), **Add bar** (amounts, then places, in one row) and **Bills due** (the next unpaid bills, overdue first, with a tick to mark each one paid). The pad's tiles are the places you use most, with real logos; with app lock on they're plain categories. Everything happens on the home screen: once Leftover is set up, no widget opens the app. All follow dark mode, and Hide balances keeps your balance, budgets and bills off them. Launcher shortcuts for Expense, Income, voice and Reports |
| Money | *Where did it go?* Accounts, Reports and Trips from the top; a day-grouped list, search and filters (including Regrets and Has receipt), swipe left to delete or **right to change category** (both with Undo), **filters** (spent, money in or moved, dates, categories, account, amount), entries that open as a sheet over the page, with real brand logos, **Again** to repeat one, **Edit** to correct anything with Undo, **History** of what changed, **Hold to delete**, and more on each entry (**divide one payment across categories**, trip, Needed / Worth it / Regret, receipt photo, what a screenshot gave, how often you pay that payee, similar spends), accounts you can add, edit and hide |
| Plan | *What's coming?* **What you've spent out of one budget** for the cycle, with what's left and what that makes a day, per-category budgets with pace marker and rollover, editable limits, **bills you can change or remove**, **categories as a grid** you can rename, restyle, hide or merge, a **catalog of things people pay for each month** to pick bills from, **each bill written as one sentence** you tap to change, **a target for the year**, goals set up **one question at a time** with a chart of what each payday adds, a "what if I save…" slider and a strip for goals behind their date, month-by-month savings, bills and subscriptions with a **calendar of the cycle**, and UPI AutoPay debits found in your texts |
| Auto-tracking | Optional: reads bank texts from named senders (never from people), **names the shop or app you paid** (a bank's "BUNDL TECHNOLOGIES" is Swiggy) with its logo and category, adds clean spends, asks about the rest in a review queue, notifies with one-tap categories; off by default and deletable in one tap |
| People | *Who owes whom?* Friends and groups, split a bill equally / by amount / by percent / by shares, group pages with Expenses, Settle up and Totals, a **reminder you send yourself** on WhatsApp or any app, settle up with a UPI QR or a copied UPI id, **choose which bills a payment covers**, trip and event budgets with dates and a My share view, archiving, fewest payments to settle |
| Reports | One page for where it went. **This cycle**: spending so far drawn over last cycle's, each budget against it, trend with your usual level, categories you can open to see the places and why they moved, fees and charges, last-cycle recap shared as an image. **Any period** (3 or 6 months and this year with a **point for each month**, or picked dates): totals and money kept, money in vs out, the last seven days, category donut, top places, biggest spends, which account it left from, and Needed / Worth it / Regret once you mark one; every chart as a table; PDF, **Excel (with a statement sheet for each account)** and CSV export |
| Money you owe | EMI tracker, credit-card statement cycles with interest-free days, fee-waiver progress, credit-limit use and **cashback** (an estimate, and recording what arrives); **loan and investment accounts** for your net worth |
| Cash | A cash wallet with ATM withdrawals as transfers and a "count your cash" fix-up |
| Irregular income | For freelance or mixed income: plans on your leanest recent cycle and treats the rest as a buffer |
| Trips | Put a trip, a wedding or a project on any spend and see what it cost across categories, with an optional budget; trips shared with friends are listed beside them |
| Festival funds | Diwali, Eid, Raksha Bandhan and wedding-season goals with a monthly amount that gets you there |
| Reminders | Bills due, payday, budget limits, an evening "log today" nudge and a backup nudge. Off until you switch them on; "remind me on payday" and "remind me to cancel" |
| Automatic tracking | Bank texts, UPI AutoPay mandates, capture rules, optional payment-app notifications from apps you choose, entries from other apps by link |
| Import | Bank statements as CSV or Excel (.xlsx) with column mapping, duplicate flags and a preview; a **Splitwise** group with its balances; a **Money Manager** history with accounts and categories; **undo a whole import** later in one go |
| Privacy | **Encrypted database** (SQLCipher, Keystore-held key), hide balances everywhere, optional app lock with your phone's own lock and/or a Leftover PIN (hashed, with lockout), hide in the app switcher |
| Backup | Passphrase-encrypted backup files, scheduled backups to a folder you pick, restore from the welcome screen, then a **catch-up read of bank texts** that arrived since the backup |
| Voice | English and Hindi, including Hinglish ("chai pe bees rupaye"). Every entry arrives with a **category and logo already picked** (from your own past choices, the words, or the brand), and a guess is marked so you can check it. **Say the account** ("auto 120 cash") and **fix a mistake by voice** ("sorry, entry one, ten rupees"). The page stays open after saving, so you can say the next one or undo the last |
| Look | Light / dark / system theme, pure black for OLED and an **accent colour** (Lime by default, or Lavender, Peach, Sky) |
| Profile | **Profile photo**, entries, cycles tracked, moved to goals, money rhythm, your year so far, backup status |
| Data | Excel and CSV export, delete everything |

## Build it

You need **JDK 17 or newer** and the **Android SDK** (API 37). Android Studio includes both.

```bash
git clone https://github.com/harshaltiwari-build/leftover.git
cd leftover
./gradlew :app:assembleDebug     # APK in app/build/outputs/apk/debug/
./gradlew :app:testQaUnitTest    # unit, integration and journey tests on the JVM
./gradlew :app:connectedQaAndroidTest # the same journeys on a connected phone (separate .qa app)
```

Open the folder in Android Studio to run it on a device or emulator. On first launch Android Studio creates `local.properties` with your SDK path; the repository does not include it.

Before publishing your own build, change `applicationId` in [`app/build.gradle.kts`](app/build.gradle.kts).

## How it's organised

```
app/src/main/java/app/leftover/
  domain/   Pure Kotlin: money, pay cycles, Left to spend, ledger, goals, insights.
            No Android imports, fully unit-tested.
  data/     Room database, DataStore settings, the repository that joins them.
  sync/     Optional sync: encryption, the server's API, and working out what changed.
  ui/       Jetpack Compose screens, one package per area, plus the design system in ui/theme.
web/        The installable web app (React) and the sync server (a Cloudflare Worker). See web/README.md.
```

The accounting rules live in `domain/Ledger.kt` and are covered by `LedgerTest`. If you change how money is counted, change a test first.

## Design

The design lives in a Figma-style canvas with 45+ screens (foundations, onboarding, every feature, states, dark mode, Android, widgets and SMS tracking). Colours, type and spacing are mirrored in `ui/theme/Theme.kt`. The brand assets are in [`docs/brand`](docs/brand).

| Token | Value |
|---|---|
| Ground / ink | `#F8F8F2` / `#20251B`; soft tints for categories and features |
| Type | Figtree, tabular figures; scale 12 · 13 · 15 · 18 · 22 · 28 · 36 · 48 · 64 |
| Accent | lime `#D6F478` by default; lavender `#C9BEFA`, peach `#F6C2A0`, sky `#AFCFEA` in Settings |
| Corners | 8 · 12 · 16 · 22 · 28 · pill |
| Touch targets | at least 44 dp |

## Contributing

Contributions are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) first; the short version is: small focused pull requests, tests for any money logic, and keep the app private and working offline.

## Privacy

The Android app goes online only for Sync, and only after you sign in to it. Synced entries are encrypted on your device with a key made from your password, so the server can't read them. Without Sync, your entries leave the phone only if you export or back them up yourself. The full list of permissions and why each exists is in [PRIVACY.md](PRIVACY.md).

## License

GPL-3.0. See [LICENSE](LICENSE). The Figtree font is under the SIL Open Font License ([fonts/](fonts)). Brand logos come from [Simple Icons](https://simpleicons.org) (CC0) and [Wikimedia Commons](https://commons.wikimedia.org) ([every file and its licence](docs/LOGO_CREDITS.md)). 43 brands with no freely licensed file use the icon from their own app or website, which is **not** under a free licence; the names and logos are trademarks of their owners, shown only so you can recognise your own entries. UPI QRs are drawn with [ZXing](https://github.com/zxing/zxing) (Apache License 2.0). Screenshot reading uses [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) and the [Tesseract](https://github.com/tesseract-ocr/tesseract) English model from [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast), all under the Apache License 2.0.
