# Fiches Google Play Store - Short Blocker (FR / EN)

Ce document contient les textes prêts à copier-coller dans la **Google Play Console** (*Présence sur le Store -> Fiche Play Store principale* et *Paramètres du Store*).

## Métadonnées générales (Google Play Console)

- **Nom du package (`applicationId`) :** `com.shortblocker.app`
- **Catégorie :** Productivité (`Productivity`)
- **Email de contact public :** `[EMAIL_DE_CONTACT]`
- **Site web :** `https://hleo1304.github.io/short-blocker/`
- **Politique de confidentialité :** `https://hleo1304.github.io/short-blocker/privacy.html`

---

## 1. Fiche en français (`fr-FR`)

### Titre de l'application (26 / 30 caractères max)

```text
Short Blocker : Mode Focus
```

### Description courte (78 / 80 caractères max)

```text
Bloquez les vidéos courtes et jeux distrayants. Quotas, routines, 100 % local.
```

### Description complète (<= 4000 caractères)

```text
Reprenez le contrôle de votre attention sans sacrifier l'essentiel.

Short Blocker est un utilitaire Android minimaliste, sans publicité et 100 % local, conçu pour couper le défilement infini des vidéos courtes et limiter les distractions mobiles tout en préservant vos usages utiles.

CE QUE SHORT BLOCKER BLOQUE (AU CHOIX)
- Instagram Reels : quitte automatiquement le flux Reels et vous ramène à l'écran d'accueil Instagram, tout en laissant vos messages privés (DM), Stories, fil principal et recherche accessibles.
- YouTube Shorts : ferme les flux Shorts et les lecteurs empilés tout en conservant vos abonnements, votre recherche et les vidéos longues.
- TikTok : redirige immédiatement vers l'écran d'accueil de votre téléphone lorsque vous choisissez de le bloquer.
- Jeux mobiles ciblés : Brawl Stars, Clash of Clans et Clash Royale (retour instantané à l'écran d'accueil lorsque le blocage est actif).

FONCTIONNALITES PRINCIPALES
- Quotas quotidiens intelligents : définissez un temps autorisé par jour et par application (5, 10, 15, 30, 45, 60 min ou durée personnalisée de 1 à 600 min). Le temps restant est suivi en local et le blocage s'active dès que le quota est atteint.
- Routines Focus multi-applications : planifiez des plages horaires automatiques (Travail/Cours, Après-midi, Soir, Nuit, créneaux personnalisés même à cheval sur minuit, jours de semaine ou week-end).
- Verrouillage Pomodoro : bloquez toutes vos cibles d'un geste pendant 25, 60 ou 90 minutes pour rester concentré.
- Statistiques locales sur 7 jours : consultez le nombre de blocages, le temps passé lorsque les applications sont autorisées et le nombre de défilements par application, avec réinitialisation en un geste.
- Interface épurée noir et blanc : thème monochrome haute lisibilité, bilingue français / anglais, pensé pour économiser la batterie.

CONFIDENTIALITE ET USAGE DE L'API ACCESSIBILITYSERVICE
Short Blocker respecte une architecture strictement locale et hors-ligne :
- Zéro compte, zéro publicité, zéro outil d'analyse et zéro serveur externe.
- L'application utilise l'API Android AccessibilityService uniquement pour détecter à l'écran l'ouverture d'un flux de vidéos courtes (Instagram Reels, YouTube Shorts, TikTok) ou d'un jeu sélectionné afin d'effectuer une redirection automatique (retour à l'onglet Accueil ou à l'écran d'accueil).
- L'analyse est limitée exclusivement aux paquets des applications que vous avez activées et s'effectue en mémoire vive de façon instantanée.
- Aucune donnée personnelle, aucun message privé, aucun mot de passe ni aucun contenu d'écran n'est lu, enregistré ou transmis hors de votre appareil.
- Vous pouvez suspendre les cibles ou désactiver le service d'accessibilité à tout moment dans les paramètres Android.

CLAUSE DE NON-AFFILIATION ET MARQUES DEPOSEES
Short Blocker est une application indépendante. Elle n'est ni affiliée, ni approuvée, ni sponsorisée, ni liée à Meta Platforms, Inc. (Instagram, Reels), Google LLC (YouTube, YouTube Shorts, Android), ByteDance Ltd. (TikTok) ou Supercell Oy (Brawl Stars, Clash of Clans, Clash Royale). Tous les noms de produits et marques cités appartiennent à leurs propriétaires respectifs et sont mentionnés uniquement à des fins d'identification et de compatibilité.
```

---

## 2. Fiche en anglais (`en-US` / défaut)

### App Name (25 / 30 characters max)

```text
Short Blocker: Focus Mode
```

### Short Description (77 / 80 characters max)

```text
Block short videos and distracting games. Daily quotas, routines, 100% local.
```

### Full Description (<= 4000 characters)

```text
Take back control of your attention without giving up what actually matters.

Short Blocker is a minimalist, ad-free, 100% local Android utility built to stop infinite short-video scrolling and limit mobile distractions while keeping your everyday tools usable.

WHAT SHORT BLOCKER CAN BLOCK
- Instagram Reels: automatically leaves the Reels feed and returns to the Instagram Home tab, while keeping DMs, Stories, your main feed, and search working normally.
- YouTube Shorts: exits the Shorts tab and stacked Shorts players while preserving subscriptions, search, and long-form videos.
- TikTok: returns immediately to your device Home screen whenever blocking is active.
- Selected mobile games: Brawl Stars, Clash of Clans, and Clash Royale (instant return to your device Home screen while blocked).

KEY FEATURES
- Smart daily quotas: set a daily time allowance per app (5, 10, 15, 30, 45, 60 min or custom 1 to 600 min). Remaining time is tracked locally and blocking activates automatically once your daily limit is reached.
- Multi-app Focus routines: create automatic schedules for selected apps and weekdays (Work/Classes, Afternoon, Evening, Night, or custom windows including overnight slots).
- Pomodoro lock: lock all targets with one tap for 25, 60, or 90 minutes to stay focused.
- 7-day local statistics: view blocks, allowed session time, and scroll counts per app over the last 7 days, with one-tap local reset.
- Clean monochrome interface: pure black-and-white Material 3 design, bilingual English / French support, and battery-first background efficiency.

PRIVACY & ACCESSIBILITYSERVICE API DISCLOSURE
Short Blocker is built with a strict local-first, offline architecture:
- Zero accounts, zero ads, zero analytics SDKs, and zero external servers.
- This app uses Android's AccessibilityService API solely to detect when a supported short-video feed (Instagram Reels, YouTube Shorts, TikTok) or selected game opens on screen and immediately redirect you back (to the app Home tab or your device Home screen).
- Inspection is strictly scoped to the specific target packages you turn on and runs transiently in RAM only.
- No personal data, private messages, passwords, or screen content are ever read, logged, stored, or transmitted off your device.
- You can pause any target in the app or disable the Accessibility service at any time in Android Settings.

TRADEMARKS & NON-AFFILIATION DISCLAIMER
Short Blocker is an independent application and is not affiliated with, endorsed by, sponsored by, or connected to Meta Platforms, Inc. (Instagram, Reels), Google LLC (YouTube, YouTube Shorts, Android), ByteDance Ltd. (TikTok), or Supercell Oy (Brawl Stars, Clash of Clans, Clash Royale). All product names and trademarks belong to their respective owners and are referenced solely for identification and compatibility purposes.
```
