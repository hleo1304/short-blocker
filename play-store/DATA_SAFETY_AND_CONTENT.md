# Google Play Console - App Content, Data Safety & Rating Answers

> **Prerequisite:** All answers below apply to the **Google Play Store release (`.aab`)** AFTER removing `UpdateChecker.kt`, `UpdateCheckerTest.kt`, and `<uses-permission android:name="android.permission.INTERNET" />` from `AndroidManifest.xml`, and after updating `PRIVACY.md` / `website/privacy.html` to reflect the 100% offline Play Store build with `[EMAIL_DE_CONTACT]`.

---

## 1. Privacy Policy (*Politique de confidentialité*)

- **URL to enter:** `https://hleo1304.github.io/short-blocker/privacy.html`
- **Verification before submission:**
  - Page loads over HTTPS without login or errors.
  - Explicitly names the app (**Short Blocker**) and developer (**hleo1304**).
  - Displays a valid support email (`[EMAIL_DE_CONTACT]`).
  - Explains `AccessibilityService` usage, zero collection/sharing, and local-only storage.

---

## 2. Data Safety (*Sécurité des données*)

- **Does your app collect or share any of the required user data types?**
  - Answer: **No**
- **Justification (consistent with code):**
  - Zero `INTERNET` permission in the Play Store `.aab`.
  - Zero analytics, crash-reporting, ad, or third-party tracking SDKs.
  - All preferences, Focus schedules, quotas, and 7-day stats are stored exclusively in local `SharedPreferences` (`android:allowBackup="false"`).
  - `AccessibilityService` inspects UI nodes transiently in RAM only and never persists or transmits screen content.
- **Note:** When you answer **No** to data collection and sharing, Google Play does not ask the follow-up encryption/deletion/data-type sub-questions (still confirm any summary checkbox if displayed).

---

## 3. App Access (*Accès à l'application*)

- **Are all parts of your app restricted based on login credentials, memberships, location, or other forms of authentication?**
  - Answer: **All functionality in my app is available without any access restrictions** (*Toutes les fonctionnalités sont disponibles sans restriction d'accès*).
- No test username or password is needed.

---

## 4. Ads (*Annonces*)

- **Does your app contain ads?**
  - Answer: **No, my app does not contain ads** (*Non, mon application ne contient pas d'annonces*).

---

## 5. Target Audience & Content (*Public cible et contenu*)

- **Target age groups:**
  - Select: **13-15**, **16-17**, and **18 and over** (or strictly **18 and over**).
  - **IMPORTANT:** Do **NOT** select any age group under 13 (0-5, 6-8, 9-12). Selecting under 13 triggers the strict *Google Play Families Policy* and extra compliance reviews.
- **Could your store listing unintentionally appeal to children?**
  - Answer: **No** (minimalist monochrome productivity/digital-wellbeing utility for social media users).

---

## 6. Content Rating (*Classification du contenu - IARC / PEGI*)

- **Questionnaire category:** **Utility, Productivity, Communication, or Other** (*Utilitaire, Productivité, Communication ou Autre*).
- **Suggested responses to questionnaire items:**
  - Violence / Fear / Gore: **No**
  - Sexuality / Nudity: **No**
  - Profanity / Crude Humor: **No**
  - Controlled Substances (alcohol, tobacco, drugs): **No**
  - Gambling / Simulated Gambling: **No**
  - User-to-User Interaction / Online Social Sharing: **No** (the app blocks feeds locally and has no social or chat features)
  - Shares User Personal Info or Physical Location with Third Parties: **No**
  - Digital Purchases / Loot Boxes: **No**
  - Unrestricted Web Browser / Search Engine: **No**
- **Expected rating:** **PEGI 3** / **ESRB Everyone** / **USK 0**.

---

## 7. Store Category & Additional Declarations

- **App or Game:** **App**
- **Store Category:** **Productivity** (*Productivité*) - recommended (alternative: *Tools / Outils*).
- **News app:** **No**
- **COVID-19 contact tracing / status app:** **No**
- **Government app:** **No**
- **Financial features:** **No** (my app does not provide any financial features)
- **Health features:** **No** (digital wellbeing / screen-time blocker, not medical or clinical health software)
- **Advertising ID (`AD_ID`):** **No** (app does not use an Advertising ID; Manifest does not declare `com.google.android.gms.permission.AD_ID`).
