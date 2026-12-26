# TimeCheck

**TimeCheck** is a privacy-first Android app built with Kotlin and Jetpack Compose that prints your daily screen time as an itemized thermal restaurant receipt.

## Features

- **Itemized Daily Check:** Reads live on-device `UsageStatsManager` sessions to display app usage with open counts (`QTY`), dot-leader rows, course grouping, quick-peek bundling, proportional ink bars, and session breakdown tickets.
- **1-Year Local History & Filters:** Archives daily totals on-device in Room for up to 365 days with **Weekly**, **Monthly (30 days)**, and **1 Year (12 months)** charts and receipt stubs.
- **Week-over-Week Comparison:** Shows percentage changes compared to the same weekday last week directly on your receipt, ledger banner, and exported PNG.
- **6 Themed Receipts:** Switch between **Classic**, **Espresso**, **Sakura**, **Matcha**, **Blueprint**, and **Golden** thermal styles.
- **Daily 22:00 Bill Alert:** Optional nightly notification at 10:00 PM with today's total, top apps, and weekly comparison (with reboot persistence and an instant test button).
- **Home Screen Widgets:** Includes 11 freely resizable widgets — compact ticker, itemized mini check, retro diner, **Liquid Glass**, **Material 3**, **Gaming HUD**, **Cyberpunk**, **Terminal CRT**, **Newspaper**, **Blueprint**, and **Pastel Bento** — responsive to width and height.
- **Receipt Image Sharing:** Export and share high-resolution PNG receipts straight from your device with zero storage permissions.

## Privacy

All screen time data and history are processed and stored 100% locally on your device. No accounts, analytics, or network uploads are used.

## Permissions

- `PACKAGE_USAGE_STATS` — required to read daily foreground app usage locally.
- `POST_NOTIFICATIONS` — optional (Android 13+) for nightly 22:00 bill alerts.
- `RECEIVE_BOOT_COMPLETED` — reschedules the nightly alert after a reboot.

## Version

- **v1.0.3** — Added 8 new resizable home screen widgets (Liquid Glass, Material 3, Gaming HUD, Cyberpunk, Terminal CRT, Newspaper, Blueprint, and Pastel Bento) across frosted card, telemetry HUD, and editorial layouts.
- **v1.0.2** — Added the retro diner widget, made all widgets freely resizable with dynamic row counts, removed unused dependencies, enabled release shrinking, and optimized rendering and usage queries.
- **v1.0.1** — Added theme-matched home screen widgets, filtered out raw `com.xxx` system packages, fixed multi-activity/System UI usage mismatches, and enabled counting TimeCheck itself by default.
- **v1.0.0** — Initial release.
