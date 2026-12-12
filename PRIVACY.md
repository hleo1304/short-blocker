# Privacy Policy - Short Blocker

- **Last updated:** 2026
- **Application ID:** `com.shortblocker.app`
- **Developer:** `hleo1304`

Short Blocker is built with a strict **privacy-by-design** and **local-first** architecture. Your personal data never leaves your device.

## 1. Zero Data Collection

Short Blocker does **not** collect, store remotely, transmit, share, or sell any personal or usage data:

- **0 data collection** - No user accounts, no advertising IDs, no device identifiers, and no browsing or viewing history exported.
- **0 telemetry or analytics** - No crash reporters, no tracking SDKs, no measurement tools, and no ads.
- **0 external servers** - Short Blocker operates no backend, cloud sync, or analytics server.

## 2. Strictly Local Use of Android `AccessibilityService`

Short Blocker uses Android's [`AccessibilityService`](app/src/main/java/com/shortblocker/app/service/ShortBlockerAccessibilityService.kt) API exclusively on-device to:

1. Detect when you open a blocked short-form video feed (**Instagram Reels**, **YouTube Shorts**, or **TikTok**) or launch a blocked game (**Brawl Stars**, **Clash of Clans**, or **Clash Royale**) that you explicitly enabled (manually, by daily quota expiry, by a Focus routine, or by a Pomodoro lock).
2. Immediately redirect you away (switch to the Home tab in-place, perform `GLOBAL_ACTION_BACK`, or return to the device Home screen via `GLOBAL_ACTION_HOME`).

Specifically:

- **Strict package and event scoping** - The service dynamically restricts `serviceInfo.packageNames` and `eventTypes` strictly to the apps you have toggled on (at most 8 explicit package IDs: `com.instagram.android`, `com.google.android.youtube`, `com.zhiliaoapp.musically`, `com.ss.android.ugc.trill`, `com.zhiliaoapp.musically.go`, `com.supercell.brawlstars`, `com.supercell.clashofclans`, and `com.supercell.clashroyale`, never a wildcard).
- **100% local in-RAM inspection** - UI node checks are transient, performed purely in RAM, and recycled immediately (`AccessibilityNodeInfo`). **Nothing is logged, screen-recorded, persisted, or read from personal messages, passwords, banking apps, or unrelated apps.**
- **Local-only state** - Your toggle states, daily quotas, Focus Pomodoro/routine schedules, and 7-day blocking statistics are stored solely in local `SharedPreferences` on your device (`android:allowBackup="false"`).
- **Zero network or background bloat** - The `AccessibilityService` performs **zero** network activity and creates **zero** background alarms or persistent timers.
- **Full user control** - You can pause any target inside the app or disable the `AccessibilityService` at any time in Android Settings.

## 3. Transparent Use of the `INTERNET` Permission (Current GitHub APK Build & Google Play Transition)

In the current standalone GitHub APK release, [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) declares `android.permission.INTERNET` for **one single purpose**:

- **Version check on launch and periodic background check (every 12 hours)** - On app launch (`LaunchedEffect(Unit)`) and via a lightweight Android `WorkManager` task ([`UpdateCheckWorker.kt`](app/src/main/java/com/shortblocker/app/data/UpdateCheckWorker.kt), every 12 hours only when the device is connected to a network), [`UpdateChecker.kt`](app/src/main/java/com/shortblocker/app/data/UpdateChecker.kt) performs a read-only `GET` request (3-second timeout) to GitHub Releases (`https://github.com/hleo1304/short-blocker/releases/latest/download/version.json`) to compare the latest `versionCode` with the installed version.
- **Zero personal data sent** - No device ID, no user data, no usage stats, and no query parameters are transmitted.
- **Discreet local update notification (`POST_NOTIFICATIONS`)** - If a newer version is found and notification permission is granted on Android 13+, a single local notification is posted per new version (tracked locally via `SharedPreferences`) to open the app. No push server or Firebase Cloud Messaging is used.
- **No `REQUEST_INSTALL_PACKAGES` permission** - If an update is available, tapping the update link simply opens the official GitHub Releases APK URL in your system browser via Android's standard `Intent.ACTION_VIEW`.

> **Important note for the Google Play Store build (`.aab`):**
> Before submitting Short Blocker to the Google Play Store, `UpdateChecker.kt`, `UpdateCheckWorker.kt`, `UpdateNotificationManager.kt`, WorkManager, `<uses-permission android:name="android.permission.INTERNET" />`, and `<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />` will be completely removed. The Play Store release will be **100% offline** with zero network permissions, and this section (along with `website/privacy.html`) must be updated accordingly before submission.

## 4. Local Data Deletion & User Control

Because no data is ever sent off your device, you retain full control at all times:

- You can reset your 7-day local statistics at any time from the **Stats** tab inside the app.
- You can erase all local preferences, schedules, and counters by clearing app data in Android Settings or uninstalling Short Blocker.

## 5. Contact

If you have questions about this Privacy Policy or how Short Blocker handles privacy:

- **Support email:** `[EMAIL_DE_CONTACT]`
- **GitHub Issues:** [github.com/hleo1304/short-blocker/issues](https://github.com/hleo1304/short-blocker/issues)

## 6. Trademarks & Non-Affiliation

Short Blocker is an independent project and is **not affiliated with, endorsed by, sponsored by, or connected to**:

- **Meta Platforms, Inc.** (Instagram, Reels),
- **Google LLC** (YouTube, YouTube Shorts, Android),
- **ByteDance Ltd.** (TikTok), or
- **Supercell Oy** (Brawl Stars, Clash of Clans, Clash Royale).

All product names, logos, and brands are the property of their respective owners and are referenced solely for identification and compatibility purposes.
