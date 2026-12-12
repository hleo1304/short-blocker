# Short Blocker

<p align="center">
  <strong>A minimalist, battery-first Android app that blocks Instagram Reels, YouTube Shorts, TikTok, and selected mobile games, with daily quotas, multi-app routines, Pomodoro locks, and 7-day local stats.</strong>
</p>

<p align="center">
  <a href="https://hleo1304.github.io/short-blocker/"><strong>Website</strong></a>
  |
  <a href="https://hleo1304.github.io/short-blocker/privacy.html"><strong>Privacy Policy</strong></a>
  |
  <a href="https://github.com/hleo1304/short-blocker/releases"><strong>Releases</strong></a>
</p>

<p align="center">
  <a href="https://github.com/hleo1304/short-blocker/releases/latest"><img alt="Téléchargements APK" src="https://img.shields.io/github/downloads/hleo1304/short-blocker/latest/short-blocker.apk?label=T%C3%A9l%C3%A9chargements%20APK&color=000000&style=flat-square" /></a>
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026--35)-000000?style=flat-square" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2.10-000000?style=flat-square" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-000000?style=flat-square" />
  <img alt="Languages" src="https://img.shields.io/badge/i18n-FR%20%2F%20EN-000000?style=flat-square" />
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
    <img alt="Download Latest APK" src="https://img.shields.io/badge/Download%20Latest%20APK-short--blocker.apk-000000?style=flat-square&logo=android&logoColor=white" />
  </a>
</p>

<p align="center">
  <sub>Scan the QR code with your phone camera or click the button above (<a href="https://github.com/hleo1304/short-blocker/releases">all releases</a>).</sub>
</p>

### Installation Steps

1. **Download the APK**: Scan the QR code above or tap [`short-blocker.apk`](https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk).
2. **Install on Android**: Open the downloaded `.apk` file and allow installation from your browser or Files app if prompted.
3. **Complete the 3-step onboarding**: On first launch, `OnboardingScreen` walks through blocked targets, the local-only `AccessibilityService` privacy disclosure, and direct shortcuts to enable the service. Once enabled, onboarding completes automatically on return.

> **Android 13+ / Samsung One UI: Restricted settings (*Paramètres restreints*)**  
> Because Short Blocker is sideloaded outside the Play Store, Android may initially grey out the Accessibility toggle with a *Restricted setting* (*Paramètres restreints*) notice.  
> To unlock it: tap **Short Blocker** once in Accessibility, open **Settings -> Apps -> Short Blocker -> top-right menu (3 dots) -> Allow restricted settings** (*Paramètres -> Applications -> Short Blocker -> menu 3 points -> Autoriser les paramètres restreints*), then return to Accessibility settings under *Installed apps* and enable **Short Blocker**.

4. **On-demand updates**: When opened, Short Blocker checks `version.json` on GitHub Releases once (`UpdateChecker.kt`, 3 s timeout, zero background tasks, no `REQUEST_INSTALL_PACKAGES`). If a newer build exists, a discreet update link appears at the bottom of the Blocker tab (with a Samsung Auto Blocker reminder dialog) and opens the APK URL in your browser.

---

## Overview

**Short Blocker** is a distraction-free Android utility (`com.shortblocker.app`) built without root access, ads, analytics, accounts, or background bloat.  
It blocks vertical short-video feeds on **Instagram** and **YouTube** while keeping feeds, Stories, DMs, subscriptions, search, and long-form videos usable, and can also block **TikTok** and selected mobile games.

### Supported Apps & Exact Package Targets

| Category | App | Package ID(s) | Behavior When Blocked |
| :--- | :--- | :--- | :--- |
| **Short Videos** | **Instagram Reels** | `com.instagram.android` | Context-aware redirect: switches to Home tab in-place, pops stacked Reels with `GLOBAL_ACTION_BACK`, or jumps to Home (`NO_ANIMATION`) for external links |
| **Short Videos** | **YouTube Shorts** | `com.google.android.youtube` | Context-aware redirect: switches to Home tab in-place from the Shorts tab, or pops stacked Shorts with `GLOBAL_ACTION_BACK` |
| **Short Videos** | **TikTok** | `com.zhiliaoapp.musically`, `com.ss.android.ugc.trill`, `com.zhiliaoapp.musically.go` | Returns immediately to device Home (`GLOBAL_ACTION_HOME`); tracks session time and scrolls when allowed |
| **Mobile Games** | **Brawl Stars** | `com.supercell.brawlstars` | Instant return to device Home (`GLOBAL_ACTION_HOME`) on launch |
| **Mobile Games** | **Clash of Clans** | `com.supercell.clashofclans` | Instant return to device Home (`GLOBAL_ACTION_HOME`) on launch |
| **Mobile Games** | **Clash Royale** | `com.supercell.clashroyale` | Instant return to device Home (`GLOBAL_ACTION_HOME`) on launch |

### Key Features

- **Strict Black & White Studio UI (`Bloqueur / Blocker`, `Stats`, `Focus`)**: Pure `#000000` / `#FFFFFF` Material 3 interface (`Theme.kt`) with transparent edge-to-edge system bars, custom monochrome vector app icons, and a monochrome adaptive launcher icon compatible with Samsung One UI.
- **Bilingual FR / EN Support**: Complete localization across English defaults (`app/src/main/res/values/`) and French resources (`app/src/main/res/values-fr/`), covering the main tabs, onboarding, schedules, quotas, and stats.
- **3-Step Guided Onboarding (`OnboardingScreen.kt`)**: Introduces blocked targets vs preserved features, presents a clear `AccessibilityService` privacy disclosure, and provides one-tap shortcuts to App Info (for Restricted Settings) and Android Accessibility Settings.
- **Smart Daily Quotas (`DailyQuotaPreferences.kt`)**: Set per-app daily allowances using quick presets (`5`, `10`, `15`, `30`, `45`, `60 min`) or a custom value (`1` to `600 min`). Unblocked sessions are timed locally in real time, enforced via an exact expiry timer, displayed as remaining time on Blocker cards, and reset automatically at midnight.
- **Multi-App Routines & Pomodoro Mode (`FocusTab.kt`, `FocusSchedulePreferences.kt`)**:
  - **Multi-app routines**: Create named schedules targeting any selection of apps, specific days of the week (with Weekdays, Weekend, and Every day shortcuts), custom time windows including midnight-crossing slots (for example `22:30 - 07:00`), and 4 built-in presets (Work/Classes, Afternoon, Evening, Night).
  - **Pomodoro timer**: Lock all 6 targets for `25 min`, `60 min`, or `90 min` with zero background alarms or system notifications.
  - **Deterministic lock priority**: `POMODORO` -> `ROUTINE` -> `QUOTA_EXHAUSTED` -> `MANUAL`.
- **7-Day Local Multi-Metric Statistics (`StatsTab.kt`, `BlockerStatsPreferences.kt`)**:
  - Tracks **Blocked** (*Bloqués*), **Time** (*Temps*), and **Scrolls** locally over a 7-day rolling window (automatic pruning of older daily keys).
  - Interactive per-app filtering (**All / Insta / YouTube / TikTok**) with monochrome patterned grouped bars (solid black, diagonal hatch, outlined white) or single-app bars, tap-to-inspect daily details, peak hour, relative last activity timestamp, per-app breakdown across all 6 targets, and one-tap local reset.
- **Battery-First Accessibility Architecture (`ShortBlockerAccessibilityService.kt`, `BlockerSelectors.kt`)**:
  - Strict package scoping (`serviceInfo.packageNames` is limited exclusively to the 8 target package IDs; `IDLE_SENTINEL_PACKAGE` prevents wildcard fallback).
  - Minimal event mask: `TYPE_VIEW_SCROLLED` is subscribed only when at least one short-video target is unblocked and Pomodoro is inactive; games listen strictly to `TYPE_WINDOW_STATE_CHANGED` without reading `rootInActiveWindow`.
  - Low-overhead event handling: `35 ms` `notificationTimeout`, `550 ms` anti-loop redirect cooldown, `700 ms` scroll debounce, filtering of `ProgressBar` / `SeekBar` / text-only ticks, bounded depth-limited tree traversal, and deterministic pre-API 33 `AccessibilityNodeInfo` recycling.
  - Foreground-only session tracking: a 5 s watchdog and exact quota expiry callback run only while an unblocked target session is open, flushing immediately on `ACTION_SCREEN_OFF` and re-checking on `ACTION_USER_PRESENT`.

---

## Tech Stack & Architecture

- **Application ID**: `com.shortblocker.app`
- **Android SDK**: `minSdk = 26` (Android 8.0+), `targetSdk = 35`, `compileSdk = 35`
- **Language & Toolchain**: Kotlin `2.2.10` (JVM 17), Gradle `9.3.1`, Android Gradle Plugin `9.1.0`
- **UI**: Jetpack Compose (BOM `2025.10.00`) + Material 3
- **Persistence**: Local-only `SharedPreferences` (zero database, zero cloud sync, `android:allowBackup="false"`)
- **Release Optimization**: R8 minification and resource shrinking enabled (`isMinifyEnabled = true`, `isShrinkResources = true`)

### Verified Source Tree

```text
app/src/main/java/com/shortblocker/app/
├── MainActivity.kt                          # Edge-to-edge host, onboarding gate, tab navigation, dialogs
├── data/
│   ├── BlockerPreferences.kt                # Manual target switches & onboarding completion flag
│   ├── BlockerStatsPreferences.kt           # 7-day rolling local stats (Blocks, Time, Scrolls) & pruning
│   ├── DailyQuotaPreferences.kt             # Per-app daily time limits & consumed seconds tracking
│   ├── FocusSchedulePreferences.kt          # Pomodoro timer, multi-app routines & block evaluation engine
│   ├── UpdateChecker.kt                     # GitHub Releases version.json check (3 s timeout)
│   ├── UpdateCheckWorker.kt                 # Periodic 12 h WorkManager update check (network-constrained)
│   └── UpdateNotificationManager.kt         # Discreet local bilingual update notifications & anti-spam deduplication
├── service/
│   ├── AccessibilityServiceUtils.kt         # Service status check & system Settings intents
│   ├── BlockerSelectors.kt                  # Target packages, Reels/Shorts view IDs, event masks & cooldowns
│   └── ShortBlockerAccessibilityService.kt  # Scoped listener, smooth redirect, session/quota & scroll tracking
└── ui/
    ├── BlockerTab.kt                        # Target toggle cards, lock/quota subtitles & update footer
    ├── FocusTab.kt                          # Accordion sections for Routines, Daily Limits & Pomodoro
    ├── OnboardingScreen.kt                  # 3-step welcome, privacy disclosure & activation flow
    ├── StatsTab.kt                          # 7-day multi-metric charts, app filters & breakdown cards
    ├── UiCommon.kt                          # Target UI registry, monochrome switches, dividers & canvas icons
    └── theme/
        └── Theme.kt                         # Strict #000000 / #FFFFFF Material 3 color scheme
```

Localization and accessibility resources live under:
- `app/src/main/res/values/` (`strings.xml`, `strings_focus_blocker.xml`, `strings_onboarding.xml`, `strings_stats.xml`, `themes.xml`)
- `app/src/main/res/values-fr/` (`strings.xml`, `strings_focus_blocker.xml`, `strings_onboarding.xml`, `strings_stats.xml`)
- `app/src/main/res/xml/accessibility_service_config.xml`

---

## Build & Release

### Build from Source

```bash
git clone https://github.com/hleo1304/short-blocker.git
cd short-blocker
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Tagged Releases & Cumulative Download History

Signed release APKs (`short-blocker.apk`) and update metadata (`version.json`) are built and published automatically by [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml).

To publish a new version while preserving GitHub cumulative download counts across releases without any database, create and push an annotated or lightweight semantic version tag instead of relying solely on a mutable `latest` release:

```bash
git tag v1.1.0
git push origin v1.1.0
```

Each `vX.Y.Z` tag creates its own immutable GitHub Release marked as latest (`make_latest: true`), so `releases/latest/download/short-blocker.apk` always points to the newest APK while the cumulative download badge (`/downloads/hleo1304/short-blocker/total`) and the showcase site's release counter keep summing historical downloads across all versions.

---

## Showcase Website & GitHub Pages

The static showcase website (`website/`) is deployed automatically to GitHub Pages via [`.github/workflows/deploy-pages.yml`](.github/workflows/deploy-pages.yml) on every push to `main` touching `website/**`:

- **Website**: [`https://hleo1304.github.io/short-blocker/`](https://hleo1304.github.io/short-blocker/)
- **Privacy Policy**: [`https://hleo1304.github.io/short-blocker/privacy.html`](https://hleo1304.github.io/short-blocker/privacy.html)

To enable GitHub Pages on a fork or fresh repository:

1. Open **Settings -> Pages** on GitHub.
2. Under **Build and deployment**, set **Source** to **GitHub Actions**.

---

## Legal, Privacy & Trademarks

- **Copyright & License**: Copyright 2026 **hleo1304**. All Rights Reserved. See [`LICENSE`](LICENSE). Source code is visible for inspection and the APK is provided strictly for personal, non-commercial use. Redistribution or commercial use without prior written consent is prohibited.
- **Privacy**: Short Blocker operates 100% locally with zero data collection, zero telemetry, and zero analytics SDKs (`INTERNET` is declared solely for read-only `version.json` checks on launch and every 12 h via WorkManager when connected, with optional local `POST_NOTIFICATIONS` once per new release). See [`PRIVACY.md`](PRIVACY.md) or the online [Privacy Policy](https://hleo1304.github.io/short-blocker/privacy.html) ([Website](https://hleo1304.github.io/short-blocker/)).
- **Third-Party Notices**: Open-source libraries used in this project (Kotlin, Jetpack Compose, AndroidX, Material 3, JUnit) are listed with their versions and licenses in [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
- **Trademarks & Non-Affiliation**: Short Blocker is an independent project and is **not affiliated with, endorsed by, sponsored by, or connected to**:
  - **Meta Platforms, Inc.** (Instagram, Reels),
  - **Google LLC** (YouTube, YouTube Shorts, Android),
  - **ByteDance Ltd.** (TikTok), or
  - **Supercell Oy** (Brawl Stars, Clash of Clans, Clash Royale).  
  All product names, logos, and brands are the property of their respective owners and are referenced solely for identification and compatibility purposes.
- **Disclaimer ("AS IS")**: This software is provided **"AS IS"**, without warranty of any kind, express or implied. Use at your own discretion.
