# Prominent Disclosure Text (FR / EN) - AccessibilityService Consent Dialog

Google Play requires a **Prominent Disclosure** modal/screen inside the app **immediately before** opening `Settings.ACTION_ACCESSIBILITY_SETTINGS` whenever the user taps to enable the service (both during onboarding and from the Blocker tab status banner).

---

## 1. Version française (`values-fr`)

### Titre du dialogue
```text
Autorisation du service d'accessibilité
```

### Corps du message (prêt à afficher)
```text
Short Blocker utilise l'API AccessibilityService d'Android pour fonctionner.

Pourquoi cette autorisation est nécessaire :
L'application détecte en temps réel lorsque vous ouvrez un flux de vidéos courtes (Instagram Reels, YouTube Shorts, TikTok) ou un jeu mobile sélectionné, afin de vous rediriger automatiquement hors du contenu bloqué.

Ce que l'application analyse et garanties de confidentialité :
- L'analyse est strictement limitée aux applications que vous avez activées dans Short Blocker.
- La détection se fait uniquement en mémoire vive (RAM), sans aucun enregistrement d'écran ni journalisation.
- Short Blocker ne collecte, ne stocke et ne transmet aucune donnée personnelle, aucun message privé, aucun mot de passe et ne fonctionne avec aucun serveur externe (traitement 100 % local et hors-ligne).
- Vous pouvez suspendre les cibles dans l'application ou désactiver le service à tout moment dans les paramètres Android.

En appuyant sur « Accepter et continuer », vous ouvrirez les paramètres d'accessibilité Android pour activer Short Blocker.
```

### Lien optionnel vers la politique de confidentialité
```text
Politique de confidentialité : https://hleo1304.github.io/short-blocker/privacy.html
```

### Boutons d'action (équilibrés)
- **Bouton secondaire :** `Refuser` (ferme la fenêtre sans ouvrir les paramètres)
- **Bouton principal :** `Accepter et continuer` (ouvre `Settings.ACTION_ACCESSIBILITY_SETTINGS`)

---

## 2. English Version (`values` / default)

### Dialog Title
```text
Accessibility Service Disclosure
```

### Message Body (ready to display)
```text
Short Blocker uses Android's AccessibilityService API to operate.

Why this permission is needed:
The app detects in real time when you open a supported short-video feed (Instagram Reels, YouTube Shorts, TikTok) or a selected mobile game, so it can automatically redirect you away from blocked content.

What is checked and privacy guarantees:
- Inspection is strictly limited to the specific apps you have turned on inside Short Blocker.
- Detection runs transiently in RAM only, with zero screen recording and zero activity logs.
- Short Blocker does not collect, store, or transmit any personal data, private messages, or passwords, and operates with zero external servers (100% local and offline).
- You can pause targets in the app or turn off the Accessibility service at any time in Android Settings.

By tapping "Accept and continue", you will be taken to Android Accessibility Settings to enable Short Blocker.
```

### Optional Privacy Policy Link
```text
Privacy Policy: https://hleo1304.github.io/short-blocker/privacy.html
```

### Action Buttons (balanced)
- **Secondary button:** `Decline` (dismisses the dialog without opening system settings)
- **Primary button:** `Accept and continue` (opens `Settings.ACTION_ACCESSIBILITY_SETTINGS`)

---

## 3. Compliance Implementation Notes (For Phase 1.3 Code Integration)

1. **No bypass:** Never call `AccessibilityServiceUtils.openAccessibilitySettings(context)` directly from a button without first showing this Prominent Disclosure and receiving an explicit tap on **Accept and continue** (`Accepter et continuer`).
2. **Every entry point covered:** Both `AccessibilityStatusBanner` (in `BlockerTab` / `MainActivity`) and `OnboardingScreen` must enforce this explicit consent step before launching Android Accessibility Settings.
3. **Clear visual hierarchy:** The dialog must be fully readable without hidden scroll traps on small screens (wrap body in `verticalScroll(rememberScrollState())` if needed) and both buttons must have clear, non-deceptive labels.
