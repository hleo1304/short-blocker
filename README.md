# Short Blocker

<p align="center">
  <strong>A minimalist, battery-first Android app that blocks Instagram Reels, YouTube Shorts, and selected mobile games.</strong>
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-000000?style=flat-square" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-000000?style=flat-square" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-000000?style=flat-square" />
  <img alt="License" src="https://img.shields.io/badge/License-MIT-000000?style=flat-square" />
</p>

---

## Overview

**Short Blocker** is a distraction-free Android utility built without root access, ads, analytics, or background bloat.  
It intercepts short-form video feeds on **Instagram** and **YouTube** before audio blasts, and optionally blocks **Brawl Stars**, **Clash of Clans**, and **Clash Royale**.

### Key Features

- **Strict Black & White Minimalist UI** — Clean Material 3 interface with transparent edge-to-edge bars and a fine monochrome adaptive launcher icon compatible with Samsung One UI Glass mode.
- **Smooth, Instant Redirection (`35 ms`)** — Context-aware navigation for Reels & Shorts:
  - Dedicated navigation tab → instant in-place switch to the Home tab,
  - Feed, Search, or DM suggestion → native `GLOBAL_ACTION_BACK` preserving scroll position with zero visual flash,
  - External shared link → direct Home jump (`NO_ANIMATION`).
- **Instant Game Blocker** — Optional toggles for **Brawl Stars**, **Clash of Clans**, and **Clash Royale** returning immediately to the phone's home screen (`GLOBAL_ACTION_HOME`) on launch without inspecting the UI tree.
- **Battery-First Architecture** — Engineered for near-zero battery impact:
  - Dynamic `serviceInfo.packageNames` & `eventTypes` updated live per toggle — disabled apps generate **zero** Binder events or wakeups (with an idle sentinel package when all switches are off).
  - Games listen strictly to `TYPE_WINDOW_STATE_CHANGED` and never call `rootInActiveWindow`.
  - Targeted root-container view-ID lookups (`flagReportViewIds`), zero-allocation bounded tab traversal, deterministic `AccessibilityNodeInfo` recycling, and a `550 ms` anti-loop cooldown.

---

## Tech Stack & Architecture

- **Language**: Kotlin (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)
- **UI**: Jetpack Compose, Material 3 (`Theme.kt`, `MainActivity.kt`)
- **Core Service**: Android `AccessibilityService` (`ShortBlockerAccessibilityService.kt`)
- **Selectors & Persistence**: Centralized view selectors (`BlockerSelectors.kt`) and `SharedPreferences` (`BlockerPreferences.kt`)
- **Build**: Gradle `9.3.1` / Android Gradle Plugin `9.1.0`

```text
app/src/main/java/com/shortblocker/app/
├── MainActivity.kt                          # Minimalist B&W control screen & lifecycle sync
├── data/
│   └── BlockerPreferences.kt                # SharedPreferences persistence for toggles
├── service/
│   ├── AccessibilityServiceUtils.kt         # Service status check & Settings intent
│   ├── BlockerSelectors.kt                  # Centralized view IDs, dynamic filters & cooldown logic
│   └── ShortBlockerAccessibilityService.kt  # Dynamic scoped listener, smooth redirect & game blocker
└── ui/theme/
    └── Theme.kt                             # Strict monochrome Material 3 theme
```

---

## Installation (APK)

<p align="center">
  <a href="https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk">
    <img src="docs/qr-download.png" alt="Scan to download short-blocker.apk" width="180" />
  </a>
</p>

1. Scan the QR code above or download [**`short-blocker.apk`**](https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk) from [**Releases**](https://github.com/hleo1304/short-blocker/releases/latest) *(or build from source below)*.
2. Open the `.apk` file on your Android device and allow installation from your browser/files app if prompted.
3. Open **Short Blocker**, tap the accessibility banner at the top, and enable **Short Blocker** under *Installed apps*.
   > **Android 13+ / Samsung One UI note:** If the toggle is greyed out as a *Restricted setting*, go to **Settings → Apps → Short Blocker → ⋮ (top right) → Allow restricted settings**, then return to Accessibility settings.

---

## Build from Source

```bash
git clone https://github.com/hleo1304/short-blocker.git
cd short-blocker
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

---

## License

Released under the [MIT License](LICENSE).
