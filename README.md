![Téléchargements APK](https://img.shields.io/github/downloads/hleo1304/short-blocker/latest/short-blocker.apk?label=T%C3%A9l%C3%A9chargements%20APK&color=blue)

# Short Blocker

<p align="center">
  <strong>A minimalist, battery-first Android app that blocks Instagram Reels, YouTube Shorts, and selected mobile games.</strong>
</p>

<p align="center">
  <a href="https://hleo1304.github.io/short-blocker/"><strong>Website</strong></a>
  |
  <a href="https://hleo1304.github.io/short-blocker/privacy.html"><strong>Privacy Policy</strong></a>
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-000000?style=flat-square" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-000000?style=flat-square" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-000000?style=flat-square" />
  <img alt="Privacy" src="https://img.shields.io/badge/Privacy-0%20Telemetry%20%7C%20100%25%20Local-000000?style=flat-square" />
  <img alt="License" src="https://img.shields.io/badge/License-All%20Rights%20Reserved-000000?style=flat-square" />
</p>

<p align="center">
  <img src="docs/Preview.jpg" alt="Short Blocker Preview" width="720" />
</p>

---

## Download & Installation

<p align="center">
  <a href="https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk">
    <img src="docs/qr-download.png" alt="Scan to download short-blocker.apk" width="210" />
  </a>
</p>

<p align="center">
  <a href="https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk">
    <img alt="Download APK" src="https://img.shields.io/badge/Download%20Latest%20APK-short--blocker.apk-000000?style=for-the-badge&logo=android&logoColor=white" />
  </a>
</p>

<p align="center">
  <sub>Scan the QR code with your phone camera or click the button above (<a href="https://github.com/hleo1304/short-blocker/releases/latest">all releases</a>).</sub>
</p>

### Installation Steps

1. **Download the APK** — Scan the QR code above or tap [**`short-blocker.apk`**](https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk).
2. **Install on Android** — Open the downloaded `.apk` file and allow installation from your browser or Files app if prompted.
3. **Enable the Accessibility Service** — Open **Short Blocker**, tap the accessibility banner at the top, and enable **Short Blocker** under *Installed apps*.

> **Android 13+ / Samsung One UI — *Paramètres restreints* (*Restricted settings*)**  
> Because Short Blocker is sideloaded outside the Play Store, Android may initially grey out the Accessibility toggle with a *Paramètres restreints* / *Restricted setting* warning.  
> To unlock it: open **Paramètres → Applications → Short Blocker → ⋮ (top right) → Autoriser les paramètres restreints** *(Settings → Apps → Short Blocker → ⋮ → Allow restricted settings)*, then return to Accessibility settings and enable **Short Blocker**.

4. **Updates** — When you open the app, Short Blocker checks `version.json` on GitHub Releases once on demand (3 s timeout, zero background tasks, no `REQUEST_INSTALL_PACKAGES`). If a newer version is available, a discreet **Mise à jour dispo** link appears at the bottom and opens the direct APK download in your browser.

---

## Overview

**Short Blocker** is a distraction-free Android utility built without root access, ads, analytics, or background bloat.  
It intercepts short-form video feeds on **Instagram** and **YouTube** before audio blasts, and optionally blocks **Brawl Stars**, **Clash of Clans**, and **Clash Royale**.

### Key Features

- **Strict Black & White Minimalist UI** — Clean Material 3 interface across **Bloqueur**, **Stats**, and **Focus** tabs with transparent edge-to-edge bars and a fine monochrome adaptive launcher icon compatible with Samsung One UI Glass mode.
- **Pomodoro & Multi-Slot Routines (`Focus` Tab)** — Lock all targets for a quick Pomodoro (`25 min`, `60 min`, `90 min`) or configure multiple daily schedules per app (including midnight-crossing slots) with zero background timers or system notifications.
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
├── MainActivity.kt                          # Minimalist B&W Blocker, Stats & Focus screens, on-demand update indicator
├── data/
│   ├── BlockerPreferences.kt                # SharedPreferences persistence for toggles
│   ├── BlockerStatsPreferences.kt           # Local-only stats & 7-day Reels/Shorts history
│   ├── FocusSchedulePreferences.kt          # Zero-timer Pomodoro & multi-slot routine engine
│   └── UpdateChecker.kt                     # On-demand version.json check (HttpURLConnection, 3s timeout)
├── service/
│   ├── AccessibilityServiceUtils.kt         # Service status check & Settings intent
│   ├── BlockerSelectors.kt                  # Centralized view IDs, dynamic filters & cooldown logic
│   └── ShortBlockerAccessibilityService.kt  # Dynamic scoped listener, smooth redirect & game blocker
└── ui/theme/
    └── Theme.kt                             # Strict monochrome Material 3 theme
```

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

## Showcase Website & GitHub Pages Deployment

The static showcase website (`website/`) is deployed automatically to GitHub Pages via [`.github/workflows/deploy-pages.yml`](.github/workflows/deploy-pages.yml) on every push to `main` touching `website/**`:

- **Website**: [`https://hleo1304.github.io/short-blocker/`](https://hleo1304.github.io/short-blocker/)
- **Privacy Policy**: [`https://hleo1304.github.io/short-blocker/privacy.html`](https://hleo1304.github.io/short-blocker/privacy.html)

To enable GitHub Pages on the repository (2 clicks):

1. Open **Settings -> Pages** on GitHub.
2. Under **Build and deployment**, set **Source** to **GitHub Actions**.

---

## Legal, Privacy & Trademarks

- **Copyright & License**: Copyright © 2026 **hleo1304**. All Rights Reserved. See [`LICENSE`](LICENSE) — source code is visible for inspection and the APK is provided strictly for personal, non-commercial use. Redistribution or commercial use without prior written consent is prohibited.
- **Privacy**: Short Blocker operates locally with zero data collection, zero telemetry, and zero background network activity (`INTERNET` is used solely on app launch to read `version.json` from GitHub Releases). See [`PRIVACY.md`](PRIVACY.md) or the [online Privacy Policy](https://hleo1304.github.io/short-blocker/privacy.html) ([Website](https://hleo1304.github.io/short-blocker/)).
- **Third-Party Notices**: Open-source libraries used in this project (Kotlin, Jetpack Compose, AndroidX, Material 3) are listed with their licenses in [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
- **Trademarks & Non-Affiliation**: Short Blocker is an independent project and is **not affiliated with, endorsed by, sponsored by, or connected to**:
  - **Meta Platforms, Inc.** (Instagram, Reels),
  - **Google LLC** (YouTube, YouTube Shorts, Android), or
  - **Supercell Oy** (Brawl Stars, Clash of Clans, Clash Royale).  
  All product names, logos, and brands are the property of their respective owners and are referenced solely for identification and compatibility purposes.
- **Disclaimer ("AS IS")**: This software is provided **"AS IS"**, without warranty of any kind, express or implied. Use at your own discretion.
