# TimeCheck

**Version:** `v1.1.0` (Build `11`) · **Package ID:** `com.timecheck.app`  
**TimeCheck** is a privacy-first Android app built with Kotlin and Jetpack Compose that prints your daily screen time as an itemized thermal restaurant receipt.

## Features

- **First-Install Privacy Pledge & Personalization:** Opens with a clear **No Ads · No Analytics · No Spying** welcome receipt followed by an optional local name prompt displayed on your homepage greeting and daily receipt (`GUEST:`).
- **Itemized Daily Check:** Reads live on-device `UsageStatsManager` sessions to display app usage with open counts (`QTY`), dot-leader rows, course grouping, quick-peek bundling, proportional ink bars, and session breakdown tickets.
- **24-Hour Usage Breakdown:** Compact hourly bar chart beneath the daily receipt highlighting your peak hour, longest unplugged stretch, and late-night usage (10 PM–4 AM).
- **1-Year Local History & Closing Statements:** Archives daily totals on-device in Room for up to 365 days with **Weekly**, **Monthly (30 days)**, and **1 Year (12 months)** charts, receipt stubs, and shareable **Weekly & Monthly Closing Statement** PNG receipts.
- **On-Budget Streaks, Insights & Cold Check Freeze:** Tracks current and all-time streaks, highest/lowest screen time days, and peak usage hours/weekdays. Complete a **Cold Check** reset task (60s Box Breathing, persistent 5-minute Unplugged Pause, or Mindful Check-In) to freeze today without breaking your streak — marked clearly in frost-blue (`FROZEN`).
- **Manual & Scheduled Auto-Backup:** Export and restore your 1-year history as **JSON** or **CSV** via the system file picker, or configure automatic rolling backups to a chosen folder (**Daily**, **Weekly**, **Bi-Weekly**, or **Monthly**).
- **Week-over-Week Comparison:** Shows percentage changes compared to the same weekday last week directly on your receipt, ledger banner, and exported PNG.
- **Material You + Classic Receipt Themes:** 4 wallpaper-based Material You styles (**You Tonal**, **You Expressive**, **You Vibrant**, **You Mono**) and 6 classic paper themes (**Classic**, **Espresso**, **Sakura**, **Matcha**, **Blueprint**, **Golden**), paired with **System**, **Light**, **Dark**, or **Local Time** (6 AM–6 PM light) mode.
- **Daily Alerts & Per-App Limits:** Optional nightly 22:00 bill alert (with reboot persistence and test button) plus per-app daily time caps with receipt/widget `OVER` highlights and once-a-day soft nudge notifications.
- **15 Resizable Home Screen Widgets:** Scrollable app lists with an interactive **Widget View Switcher** (tap the mode badge to cycle Top Apps, Daily Budget Remaining, and Yesterday vs. Today) across compact ticker, mini check, retro diner, 8 styled cards (**Liquid Glass**, **Material 3**, **Gaming HUD**, **Cyberpunk**, **Terminal CRT**, **Newspaper**, **Blueprint**, **Pastel Bento**), and 4 compact **2×2** tiles.
- **Receipt Image Sharing & Changelog:** Share high-resolution PNG receipts straight from your device with zero storage permissions, plus a prominent version card and full changelog sheet inside the **Register** tab.

## Privacy

- **No Ads** — Zero banners, pop-ups, or sponsored apps.
- **No Analytics** — Zero telemetry, tracking SDKs, or cloud pings.
- **No Spying** — No accounts, no `INTERNET` permission, 100% on-device storage.

## Permissions

- `PACKAGE_USAGE_STATS` — required to read daily foreground app usage locally.
- `POST_NOTIFICATIONS` — optional (Android 13+) for nightly 22:00 bill alerts and per-app soft limit nudges.
- `RECEIVE_BOOT_COMPLETED` — reschedules the nightly alert and auto-backup alarm after a reboot.

## Update Log

### v1.1.0 (Build 11) — Latest Release
- Added a two-step first-install onboarding flow: **No Ads, No Analytics, No Spying** privacy pledge followed by an optional local name setup.
- Displayed your saved name in the Check homepage greeting and as a `GUEST:` line on the daily receipt (editable anytime in **Register → Receipt Format**).
- Changed the app package ID to `com.timecheck.app`.

### v1.0.9 (Build 10)
- Added **Scheduled Auto-Backup** to a chosen folder (**Daily**, **Weekly**, **Bi-Weekly**, or **Monthly**) in JSON or CSV using zero-permission SAF folder access, with a **Back Up Now** action and reboot rescheduling.
- Added **Cold Check · Streak Freeze** challenges (60s Box Breathing, persistent 5-minute Unplugged Pause, and Mindful Check-In; up to 2 passes per rolling 7 days) so you can freeze today without breaking your streak.
- Added frost-blue `FROZEN` indicators across the Check top bar, daily receipt, Ledger streak card, and Streak insights screen.
- Added a prominent **Version & Changelog** card and full interactive changelog bottom sheet in the **Register** tab.

### v1.0.8 (Build 9)
- Added **24-Hour Usage Breakdown** chart highlighting peak hour, longest unplugged stretch, and late-night usage (10 PM–4 AM).
- Added **Weekly & Monthly Closing Statement** shareable PNG summary receipts with top 5 apps, best/heaviest day, total pickups, and period comparison.
- Added an interactive **Widget View Switcher** to cycle widgets between Top Apps, Daily Budget Remaining, and Yesterday vs. Today with a tap.

### v1.0.6 (Build 7)
- Added local **JSON / CSV Backup & Restore** via the system file picker for migrating up to 365 days of history across devices.
- Moved the theme picker to **Register**, added the dedicated **Streaks & Insights** page, added 4 wallpaper-based **Material You** themes for app and widgets, and added **Suggestions & Feedback**.

### v1.0.5 (Build 6)
- Added per-app daily limits with soft alert notifications and **On-Budget Streaks** with stamped badges on today's receipt and in the Ledger.

### v1.0.4 (Build 5)
- Added scrollable app lists to all itemized widgets, 4 new 2×2 widgets (Glass, Material 3, Gaming, Retro), System/Light/Dark/Local Time theme modes across app, shared receipts, and widgets, and R8 widget keep rules.

### v1.0.3
- Added 8 new resizable home screen widgets (Liquid Glass, Material 3, Gaming HUD, Cyberpunk, Terminal CRT, Newspaper, Blueprint, and Pastel Bento).

### v1.0.2
- Added the retro diner widget, made all widgets freely resizable with dynamic row counts, removed unused dependencies, enabled release shrinking, and optimized rendering and usage queries.

### v1.0.1
- Added theme-matched home screen widgets, filtered out raw system packages, fixed multi-activity/System UI usage mismatches, and enabled counting TimeCheck itself by default.

### v1.0.0 (Build 1)
- Initial release.
