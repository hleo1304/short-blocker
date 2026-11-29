# Privacy Policy — Short Blocker

**Last updated:** 2026

Short Blocker is built with a strict **privacy-by-design** and **local-first** architecture. Your personal data never leaves your device.

## 1. Zero Data Collection

Short Blocker does **not** collect, store, transmit, share, or sell any personal or usage data:

- **0 data collection** — No accounts, no identifiers, no browsing or viewing history.
- **0 telemetry or analytics** — No crash reporters, no tracking SDKs, no ads.
- **0 custom servers** — Short Blocker operates no backend or analytics server.

## 2. Strictly Local Use of Android `AccessibilityService`

Short Blocker uses Android's [`AccessibilityService`](app/src/main/java/com/shortblocker/app/service/ShortBlockerAccessibilityService.kt) API exclusively on-device to:

1. Detect when you open a short-form video feed (**Instagram Reels** or **YouTube Shorts**) or launch a blocked game (**Brawl Stars**, **Clash of Clans**, or **Clash Royale**) that you explicitly enabled.
2. Immediately redirect you away (switch to the Home tab, perform a Back action, or return to the device Home screen).

Specifically:

- The service dynamically restricts `packageNames` and `eventTypes` to only the apps you have toggled on.
- UI node checks are transient, performed purely in RAM, and recycled immediately — **nothing is logged, persisted, or read from personal messages, passwords, or unrelated apps**.
- Your toggle states, Focus Pomodoro/routine schedules, and blocking statistics are stored solely in local `SharedPreferences` on your device.
- The `AccessibilityService` performs **zero** network activity and creates **zero** background alarms or persistent timers.

## 3. Transparent Use of the `INTERNET` Permission

[`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) declares `android.permission.INTERNET` for **one single purpose**:

- **On-demand version check when you open the app** — Once per screen launch (`LaunchedEffect(Unit)`), [`UpdateChecker.kt`](app/src/main/java/com/shortblocker/app/data/UpdateChecker.kt) performs a read-only `GET` request (3-second timeout) to GitHub Releases (`https://github.com/hleo1304/short-blocker/releases/latest/download/version.json`) to compare the latest `versionCode` with the installed version.
- **Zero personal data sent** — No device ID, no user data, no usage stats, and no query parameters are transmitted.
- **Zero background network tasks** — No WorkManager, no JobScheduler, no background polling, and zero battery impact when the app is closed.
- **No `REQUEST_INSTALL_PACKAGES` permission** — If an update is available, tapping the update link simply opens the official GitHub Releases APK URL in your system browser via Android's standard `Intent.ACTION_VIEW`.

## 4. Contact

If you have questions about this Privacy Policy, you can open an issue on the [GitHub repository](https://github.com/hleo1304/short-blocker).
