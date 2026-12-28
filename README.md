# TimeCheck

**TimeCheck** is a privacy-first Android app built with Kotlin and Jetpack Compose that prints your daily screen time as an itemized thermal restaurant receipt.

## Features

- **Itemized Daily Check:** Reads live on-device `UsageStatsManager` sessions to display app usage with open counts (`QTY`), dot-leader rows, course grouping, quick-peek bundling, proportional ink bars, and session breakdown tickets.
- **1-Year Local History & Filters:** Archives daily totals on-device in Room for up to 365 days with **Weekly**, **Monthly (30 days)**, and **1 Year (12 months)** charts and receipt stubs.
- **Week-over-Week Comparison:** Shows percentage changes compared to the same weekday last week directly on your receipt, ledger banner, and exported PNG.
- **6 Themed Receipts + Dark/Light Modes:** Switch between **Classic**, **Espresso**, **Sakura**, **Matcha**, **Blueprint**, and **Golden** thermal styles, paired with **System**, **Light**, **Dark**, or **Local Time** (6 AM–6 PM light) mode for both the app and widgets.
- **Daily Alerts & Per-App Limits:** Optional nightly 22:00 bill alert (with reboot persistence and test button) plus per-app daily time caps with receipt/widget `OVER` highlights and once-a-day soft nudge notifications.
- **Home Screen Widgets:** Includes 15 freely resizable widgets with scrollable app lists — compact ticker, itemized mini check, retro diner, 8 styled 4×2 cards (**Liquid Glass**, **Material 3**, **Gaming HUD**, **Cyberpunk**, **Terminal CRT**, **Newspaper**, **Blueprint**, **Pastel Bento**), and 4 compact **2×2** tiles (Glass, Material 3, Gaming, Retro).
- **Receipt Image Sharing:** Export and share high-resolution PNG receipts straight from your device with zero storage permissions.

## Privacy

All screen time data and history are processed and stored 100% locally on your device. No accounts, analytics, or network uploads are used.

## Permissions

- `PACKAGE_USAGE_STATS` — required to read daily foreground app usage locally.
- `POST_NOTIFICATIONS` — optional (Android 13+) for nightly 22:00 bill alerts.
- `RECEIVE_BOOT_COMPLETED` — reschedules the nightly alert after a reboot.

## Version

- **v1.0.6** — Moved the theme picker to Register, added the dedicated Streaks & Insights page (longest streak, highest/lowest screen time, average heavy usage hour and day), added 4 wallpaper-based Material You themes (Tonal, Expressive, Vibrant, Mono) for the app and widgets, and added Suggestions & Feedback.
- **v1.0.5** — Added per-app daily limits with soft alert notifications and On-Budget Streaks with stamped badges on today's receipt and in the Ledger.
- **v1.0.4** — Added scrollable app lists to all itemized widgets, 4 new 2×2 widgets (Glass, Material 3, Gaming, Retro), System/Light/Dark/Local Time theme modes across the app, shared receipts, and widgets, and R8 widget keep rules.
- **v1.0.3** — Added 8 new resizable home screen widgets (Liquid Glass, Material 3, Gaming HUD, Cyberpunk, Terminal CRT, Newspaper, Blueprint, and Pastel Bento) across frosted card, telemetry HUD, and editorial layouts.
- **v1.0.2** — Added the retro diner widget, made all widgets freely resizable with dynamic row counts, removed unused dependencies, enabled release shrinking, and optimized rendering and usage queries.
- **v1.0.1** — Added theme-matched home screen widgets, filtered out raw `com.xxx` system packages, fixed multi-activity/System UI usage mismatches, and enabled counting TimeCheck itself by default.
- **v1.0.0** — Initial release.
