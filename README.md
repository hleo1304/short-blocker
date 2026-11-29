# Short Blocker

Minimalist, battery-friendly Android app that blocks **Instagram Reels** and **YouTube Shorts**.

## Overview

Short Blocker is designed with a single focus: eliminating short-form video distractions without draining your battery or cluttering your phone.

- **Sober Black & White UI** — Just two toggles: **Insta Reels** and **YouTube Shorts**.
- **Direct Home Redirect** — Automatically sends you back to the Instagram or YouTube home feed whenever Reels or Shorts are opened (via tab, feed suggestion, or a link shared by a friend).
- **Ultra-Low Battery Usage** — Powered by a scoped Android `AccessibilityService` listening strictly to `com.instagram.android` and `com.google.android.youtube` (zero background activity in other apps or while the screen is off).

## Status

- [x] Design & technical specifications ([`NOTES.md`](NOTES.md))
- [ ] Android project scaffolding (Kotlin + Material 3)
- [ ] AccessibilityService implementation (Reels & Shorts detection + Home redirect)
- [ ] Release APK build

## License

MIT — see [LICENSE](LICENSE).
