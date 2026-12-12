# Checklist Administrative Finale - Short Blocker (Google Play Store)

## 1. Déjà fait (Documents prêts)

- [x] `PRIVACY.md` mis à jour (couvre TikTok, usage 100 % local RAM de `AccessibilityService`, note de transition hors-ligne pour le retrait de `INTERNET`, section suppression locale, non-affiliation des 4 titulaires, placeholder `[EMAIL_DE_CONTACT]`).
- [x] `LICENSE` audité et mis à jour (Copyright 2026 hleo1304, clause "AS IS", couverture APK + AAB, restrictions de redistribution, clause de non-affiliation complète).
- [x] `THIRD_PARTY_NOTICES.md` aligné avec `gradle/libs.versions.toml`, `app/build.gradle.kts` et `gradle-wrapper.properties` (+ mention 0 SDK tiers de tracking/pub).
- [x] `PLAY_STORE_PLAN.md` audité (ajout ByteDance/TikTok + `ic_tiktok_mono.xml`, typographie nettoyée).
- [x] `play-store/PLAY_STORE_LISTING.md` créé (fiches FR et EN prêtes à copier-coller).
- [x] `play-store/ACCESSIBILITY_DECLARATION.md` créé (déclaration officielle Play Console en anglais + script vidéo YouTube 30-60 s).
- [x] `play-store/DATA_SAFETY_AND_CONTENT.md` créé (réponses exactes Data Safety, Public cible, Annonces, Accès, IARC/PEGI, Catégorie).
- [x] `play-store/PROMINENT_DISCLOSURE.md` créé (textes FR et EN prêts pour le dialogue de consentement obligatoire).

---

## 2. Champs `[A_REMPLIR]` à compléter manuellement

- `[EMAIL_DE_CONTACT]` : adresse email de support dédiée à renseigner dans :
  - `PRIVACY.md` (Section 5)
  - `website/privacy.html` (avant déploiement GitHub Pages pour le Play Store)
  - `play-store/PLAY_STORE_LISTING.md` (Métadonnées Play Console)
  - Google Play Console -> *Paramètres du Store / Fiche Play Store*
- `[LIEN_VIDEO_YOUTUBE_UNLISTED]` : lien de la vidéo de démo YouTube non répertoriée (30 à 60 s) à renseigner dans :
  - `play-store/ACCESSIBILITY_DECLARATION.md`
  - Google Play Console -> *Contenu de l'application -> API AccessibilityService*

---

## 3. Étapes restantes avant soumission et mise en production

### Compte & Identité
- [ ] Créer le compte développeur personnel sur [Google Play Console](https://play.google.com/console) (**25 $ USD** paiement unique) et valider la vérification d'identité.
- [ ] Configurer l'adresse email support publique (`[EMAIL_DE_CONTACT]`).
- [ ] Vérifier que l'ID `com.shortblocker.app` est disponible à la création de l'app dans la Play Console.

### Modifications code préalables au build `.aab` (Phase 1 du plan)
- [ ] Supprimer `UpdateChecker.kt`, `UpdateCheckerTest.kt` et `<uses-permission android:name="android.permission.INTERNET" />` de `AndroidManifest.xml` (+ nettoyer `UpdateReminderDialog` / chaînes `update_*` dans `MainActivity.kt` et `strings.xml`).
- [ ] Supprimer l'aide *Paramètres restreints* (sideloading) de `MainActivity.kt`, `AccessibilityServiceUtils.kt` et `strings.xml`.
- [ ] Intégrer le dialogue **Prominent Disclosure** (textes dans `play-store/PROMINENT_DISCLOSURE.md`) avant tout appel à `Settings.ACTION_ACCESSIBILITY_SETTINGS`.
- [ ] Remplacer l'overlay `TYPE_ACCESSIBILITY_OVERLAY` dans `ShortBlockerAccessibilityService.kt` par un `Toast` standard.
- [ ] Vérifier `targetSdk` exigé par Google Play au moment du premier upload et vérifier/remplacer les icônes vectorielles tierces (`ic_*_mono.xml`) si nécessaire pour éviter tout blocage IP/marques.

### Confidentialité en ligne & Assets
- [ ] Mettre à jour `PRIVACY.md` (retirer la section `INTERNET` une fois le code nettoyé) et `website/privacy.html` (avec `[EMAIL_DE_CONTACT]` et version 100 % hors-ligne) puis déployer sur `https://hleo1304.github.io/short-blocker/privacy.html`.
- [ ] Créer l'icône haute résolution **`512 x 512 px`** (PNG 32-bit, max 1 Mo, sans logo tiers).
- [ ] Créer la bannière Feature Graphic **`1024 x 500 px`** (PNG/JPG, sans logo tiers).
- [ ] Capturer **2 à 4 screenshots téléphone (`9:16`, min 1080 px)** (Bloqueur, Stats, Focus, Prominent Disclosure).
- [ ] Tourner et uploader la vidéo YouTube **Non répertoriée** (30-60 s) selon `play-store/ACCESSIBILITY_DECLARATION.md`.

### Build AAB, Signature & Test Fermé (12 testeurs x 14 jours)
- [ ] Générer l'Android App Bundle signé : `./gradlew bundleRelease` (`app-release.aab` + `mapping.txt`).
- [ ] Activer **Play App Signing** (utiliser `release.jks` comme *Upload Key* et sauvegarder `release.jks` + mots de passe hors ligne).
- [ ] Publier sur la piste **Test fermé** (*Closed Testing*), recruter **au moins 12 testeurs** (viser 15-18) inscrits pendant **14 jours continus**, puis demander l'accès **Production**.
