# Google Play AccessibilityService Declaration & Demo Video Script

Use this document when completing **Google Play Console -> App Content -> Sensitive permissions and APIs -> AccessibilityService API**.

---

## 1. Official Declaration Text (Copy-Paste in English)

Paste the text below into the Play Console *AccessibilityService* justification field:

```text
Short Blocker is a digital-wellbeing and focus utility that helps users prevent compulsive consumption of short-form vertical video feeds (Instagram Reels, YouTube Shorts, TikTok) and user-selected mobile games (Brawl Stars, Clash of Clans, Clash Royale) through manual toggles, daily time quotas, scheduled Focus routines, and Pomodoro focus locks.

1. Why AccessibilityService is strictly required (Core Functionality)
The core purpose of Short Blocker is selective, in-app feed blocking rather than blocking entire social apps. When a user enables protection for Instagram or YouTube, Short Blocker uses AccessibilityService to detect when the user enters the Reels tab/viewer inside Instagram (com.instagram.android) or the Shorts tab/player inside YouTube (com.google.android.youtube), and immediately performs an in-place switch to the Home tab or GLOBAL_ACTION_BACK (or GLOBAL_ACTION_HOME for external links, TikTok, and blocked games). This preserves access to Instagram DMs, Stories, feeds, and search, as well as YouTube subscriptions, search, and long-form videos.

2. Why no alternative Android API can achieve this
Standard APIs such as UsageStatsManager only report coarse package-level foreground app switches with polling latency and provide no visibility into which tab, screen, or UI feed is active inside an application, nor any way to navigate back out of a specific feed (e.g., Reels vs. Instagram DMs, or Shorts vs. YouTube long-form videos). AccessibilityService (with flagReportViewIds and scoped window/content/scroll events) is the only Android API capable of distinguishing specific short-video surfaces inside host apps and redirecting the user cleanly in real time.

3. Strict Privacy, Minimal Scope & Offline Architecture
- android:isAccessibilityTool is NOT set to true (Short Blocker does not claim to be an assistive tool for disabilities).
- Service scope is dynamically restricted via serviceInfo.packageNames exclusively to the specific target packages enabled by the user (at most 8 explicit package IDs; never a wildcard).
- Event masks (TYPE_WINDOW_STATE_CHANGED, TYPE_WINDOW_CONTENT_CHANGED, and TYPE_VIEW_SCROLLED when short-video scroll tracking is active) are evaluated transiently in RAM only, with immediate AccessibilityNodeInfo recycling.
- Zero screen content, private messages, passwords, or unrelated apps are read, logged, or stored.
- The Google Play release removes android.permission.INTERNET completely and includes zero analytics, advertising, or crash-reporting SDKs. All settings, schedules, quotas, and 7-day counters stay locally on-device in SharedPreferences (android:allowBackup="false").
- Before redirecting to Android Accessibility Settings, the app presents a mandatory Prominent Disclosure dialog explaining what AccessibilityService does, confirming 100% local processing and zero data collection, and requiring explicit user consent ("Accept and continue").
```

### Demo Video Link Field (Play Console)

- **YouTube Unlisted Video URL:** `[LIEN_VIDEO_YOUTUBE_UNLISTED]`

---

## 2. Exact Script for the Unlisted YouTube Demo Video (30 to 60 Seconds)

Google Play reviewers require a clear, unedited screen recording (30 to 60 seconds, portrait 1080p) showing the exact user flow from in-app Prominent Disclosure to live feature behavior.

### Pre-Recording Checklist

- Install the clean Play Store build (no "Restricted Settings" sideloading notice, `INTERNET` removed).
- Set the phone system language to **English** (fastest review turnaround).
- Enable **Show taps** in Android Developer Options so reviewers clearly see every click.
- Ensure Short Blocker AccessibilityService is **OFF** before starting the recording, and Instagram/YouTube are already signed in and ready.
- Target duration: **45 to 55 seconds** (no cuts, no music, no overlays).

### Timed Shot-by-Shot Script

| Time | Action on Screen | What the Reviewer Must Clearly See |
| :--- | :--- | :--- |
| **0:00 - 0:08** | Open **Short Blocker**. Briefly scroll the Blocker tab showing Instagram Reels and YouTube Shorts toggles ON, and the status banner showing **Inactive**. | Clean app launch, targets enabled, AccessibilityService currently off. |
| **0:08 - 0:20** | Tap **Enable** on the status banner. Pause **6 to 8 seconds** on the **Prominent Disclosure** dialog without scrolling too fast. | Full disclosure text visible: why `AccessibilityService` is needed, 100% local in-RAM processing, zero data collection, and balanced **Decline** / **Accept and continue** buttons. |
| **0:20 - 0:30** | Tap **Accept and continue**. Android **Accessibility Settings** opens -> tap **Installed apps** -> **Short Blocker** -> switch **ON** -> confirm system prompt -> tap Back to return to Short Blocker. | Service status in Short Blocker immediately changes to **Active**. |
| **0:30 - 0:40** | Switch to **Instagram**: show the Home feed working normally for 2 seconds, then tap the **Reels** icon. | Short Blocker immediately redirects out of Reels back to the Instagram Home tab (with brief block toast). |
| **0:40 - 0:49** | Switch to **YouTube**: show Home / Search working for 2 seconds, then tap **Shorts**. *(Optional: open TikTok or Brawl Stars for 3 seconds to show immediate Home screen redirect.)* | Short Blocker immediately exits Shorts back to YouTube Home. |
| **0:49 - 0:55** | Return to **Short Blocker** -> tap **Stats** tab (show incremented local block counter) and **Blocker** tab (briefly toggle a switch to demonstrate instant user control). | Real local value delivered to the user and full user control to pause/disable anytime. |

### YouTube Upload Settings

- **Visibility:** **Unlisted** (*Non répertoriée*) - NEVER Private (reviewers cannot watch Private videos).
- **Title:** `Short Blocker - AccessibilityService Disclosure & Demo (Play Store Review)`
- **Audience:** Not made for kids (standard setting, no age restriction).
- **URL check:** Test the link in an incognito browser tab before pasting `[LIEN_VIDEO_YOUTUBE_UNLISTED]` into the Play Console.
