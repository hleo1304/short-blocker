# Privacy Policy — Short Blocker

**Last updated:** 2026

Short Blocker is built with a strict **privacy-by-design** and **offline-first** architecture. Your data never leaves your device.

## 1. Zero Data Collection

Short Blocker does **not** collect, store, transmit, share, or sell any personal or usage data:

- **0 data collection** — No accounts, no identifiers, no browsing or viewing history.
- **0 telemetry or analytics** — No crash reporters, no tracking SDKs, no ads.
- **0 external servers** — The app does not communicate with any backend or third-party service.
- **0 `INTERNET` permission** — `android.permission.INTERNET` is intentionally absent from [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml). The app is technically incapable of making network requests.

## 2. Strictly Local Use of Android `AccessibilityService`

Short Blocker uses Android's [`AccessibilityService`](app/src/main/java/com/shortblocker/app/service/ShortBlockerAccessibilityService.kt) API exclusively on-device to:

1. Detect when you open a short-form video feed (**Instagram Reels** or **YouTube Shorts**) or launch a blocked game (**Brawl Stars**, **Clash of Clans**, or **Clash Royale**) that you explicitly enabled.
2. Immediately redirect you away (switch to the Home tab, perform a Back action, or return to the device Home screen).

Specifically:

- The service dynamically restricts `packageNames` and `eventTypes` to only the apps you have toggled on.
- UI node checks are transient, performed purely in RAM, and recycled immediately — **nothing is logged, persisted, or read from personal messages, passwords, or unrelated apps**.
- Your toggle states are stored solely in local `SharedPreferences` on your device.

## 3. Manual Update Link

The optional **"Mettre à jour"** link at the bottom of the app simply hands off the official GitHub Releases download URL to your system browser via Android's standard `Intent.ACTION_VIEW`. Short Blocker itself never checks for updates in the background and performs no network activity.

## 4. Contact

If you have questions about this Privacy Policy, you can open an issue on the [GitHub repository](https://github.com/hleo1304/short-blocker).
