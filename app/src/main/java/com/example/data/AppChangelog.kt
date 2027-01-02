package com.example.data

import androidx.compose.runtime.Immutable

@Immutable
data class ChangelogRelease(
    val versionName: String,
    val versionCode: Int,
    val dateLabel: String,
    val highlights: List<String>,
)

object AppChangelog {
    val releases: List<ChangelogRelease> = listOf(
        ChangelogRelease(
            versionName = "1.1.0",
            versionCode = 11,
            dateLabel = "Latest Release",
            highlights = listOf(
                "First-install privacy pledge highlighting No Ads, No Analytics, and No Spying",
                "Personalized welcome step that saves your name locally for the homepage greeting and receipt GUEST line",
                "Updated app package ID to com.timecheck.app",
                "Editable name preference inside Register settings",
            ),
        ),
        ChangelogRelease(
            versionName = "1.0.9",
            versionCode = 10,
            dateLabel = "Previous Release",
            highlights = listOf(
                "Scheduled Auto-Backup to your chosen folder (Daily, Weekly, Bi-Weekly, or Monthly) in JSON or CSV",
                "Cold Check Streak Freeze tasks — complete 60s Box Breathing, 5m Unplugged Pause, or a Mindful Check-In to freeze today without breaking your streak",
                "Frost-blue FROZEN indicators across the Check receipt, top bar, Ledger, and Streak insights",
                "Prominent version badge and full interactive changelog in the Register tab",
            ),
        ),
        ChangelogRelease(
            versionName = "1.0.8",
            versionCode = 9,
            dateLabel = "Previous Release",
            highlights = listOf(
                "24-Hour Usage Breakdown chart highlighting peak hour, longest unplugged stretch, and late-night screen time",
                "Weekly & Monthly Closing Statement PNG summary receipts with top 5 apps, best/heaviest day, and period comparison",
                "Interactive Widget View Switcher — tap the mode pill to cycle Top Apps, Budget Left, and Yesterday vs. Today",
            ),
        ),
        ChangelogRelease(
            versionName = "1.0.6",
            versionCode = 7,
            dateLabel = "Archive Update",
            highlights = listOf(
                "Local JSON & CSV Backup and Restore via the system file picker",
                "Export and migrate up to 365 days of history across devices",
            ),
        ),
        ChangelogRelease(
            versionName = "1.0.5",
            versionCode = 6,
            dateLabel = "Polish & Feedback",
            highlights = listOf(
                "Suggestions & Feedback composer wired to your default mail app",
                "Material You dynamic wallpaper themes (Tonal, Expressive, Vibrant, Monochrome) synced with widgets",
            ),
        ),
        ChangelogRelease(
            versionName = "1.0.4",
            versionCode = 5,
            dateLabel = "Insights Update",
            highlights = listOf(
                "Dedicated Streak & Insights screen with longest streak, highest/lowest day, and peak usage day & hour",
                "Quick streak shortcut in the Check tab top bar",
            ),
        ),
        ChangelogRelease(
            versionName = "1.0.0",
            versionCode = 1,
            dateLabel = "Initial Launch",
            highlights = listOf(
                "Thermal receipt daily screen time tracker with 1-year local history ledger",
                "Per-app daily limits, soft alerts, nightly 22:00 bill notification, and PNG receipt sharing",
                "15 resizable home screen widgets with scrollable app lists and light/dark/system/local-time themes",
            ),
        ),
    )

    val latest: ChangelogRelease get() = releases.first()
}
