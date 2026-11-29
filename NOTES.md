# Notes de conception — Short Blocker (Android APK)

## 1. Objectif du projet
Application Android (`.apk`) minimaliste et économe en batterie dédiée au blocage :
1. **Vidéos courtes** :
   - **Instagram Reels** (`com.instagram.android`)
   - **YouTube Shorts** (`com.google.android.youtube`)
2. **Jeux mobiles** :
   - **Brawl Stars** (`com.supercell.brawlstars`)
   - **Clash of Clans** (`com.supercell.clashofclans`)
   - **Clash Royale** (`com.supercell.clashroyale`)

---

## 2. Design, Icône & Interface utilisateur (UI)
- **Style** : sobre, minimaliste, palette **Noir & Blanc** (contraste net, barres système transparentes *edge-to-edge*, aucune couche opaque superflue).
- **Icône adaptative (`ic_launcher`)** : symbole vectoriel fin « lecture barrée » sur canevas transparent avec couche `<monochrome>`, compatible avec le mode glace (*Glass*) et les thèmes système Samsung One UI.
- **Éléments de l'écran principal (`MainActivity.kt`)** :
  - Bandeau d'état discret en haut pour activer le **Service d'accessibilité** (`Settings.ACTION_ACCESSIBILITY_SETTINGS`).
  - Section *Vidéos courtes* : **Insta Reels** et **YouTube Shorts** (icône vectorielle monochrome + libellé + `Switch`).
  - Section *Jeux* : **Brawl Stars**, **Clash of Clans** et **Clash Royale** (icône vectorielle monochrome + libellé + `Switch`).

---

## 3. Comportement attendu & Fluidité des transitions
### Vidéos courtes (Reels & Shorts)
- Interception rapide (`android:notificationTimeout="35"`) avant le démarrage brutal du flux audio.
- Navigation contextuelle sans flash visuel ni double saut :
  1. **Via l'onglet dédié** (`clips_tab` / onglet `Shorts` sélectionné) : clic direct sur l'onglet `Accueil` / `Home` sur place (zéro animation d'activité).
  2. **Via le fil d'actualité, la recherche ou un DM** (lecteur empilé) : `GLOBAL_ACTION_BACK` immédiat pour fermer l'overlay, couper l'audio instantanément et préserver la position de défilement ou la conversation.
  3. **Via un lien externe** : clic sur l'onglet `Accueil` si présent, sinon relance de l'activité principale avec `CLEAR_TOP | SINGLE_TOP | NO_ANIMATION` (ou `GLOBAL_ACTION_BACK` en repli).

### Jeux bloqués
- Dès l'ouverture d'un jeu dont le switch est actif (`TYPE_WINDOW_STATE_CHANGED`), déclenchement immédiat de `performGlobalAction(GLOBAL_ACTION_HOME)` pour renvoyer vers l'écran d'accueil du téléphone, sans jamais inspecter `rootInActiveWindow`.

---

## 4. Architecture basse consommation (Batterie)
- **Filtrage dynamique des packages (`serviceInfo.packageNames`)** : mis à jour en temps réel à chaque changement de `Switch` via `OnSharedPreferenceChangeListener`. Les applications désactivées sont retirées de `packageNames` (zéro appel Binder ni réveil CPU). Si tous les switches sont désactivés, un package sentinelle inactif (`com.shortblocker.app.idle`) et `eventTypes = 0` bloquent toute écoute globale.
- **Souscription minimale aux événements (`serviceInfo.eventTypes`)** :
  - Si seuls des jeux sont activés : écoute limitée à `TYPE_WINDOW_STATE_CHANGED` (sans `TYPE_WINDOW_CONTENT_CHANGED` ni `FLAG_REPORT_VIEW_IDS`).
  - Ignorance immédiate des ticks non structurels (`ProgressBar`, `SeekBar`, mutations de texte pures).
- **Recherche ciblée & zéro allocation superflue** : uniquement les conteneurs racines de Reels/Shorts via `findAccessibilityNodeInfosByViewId`, parcours récursif borné sans allocation de collections sur la barre d'onglets, recyclage systématique (`safeRecycle()`) et cooldown anti-boucle de `550 ms`.

---

## 5. Stack technique & Build
- **Kotlin 2.2.10**, **Jetpack Compose + Material 3**, `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`.
- **Gradle 9.3.1** / **AGP 9.1.0** (compatible JDK 25).
- Commande de vérification et build : `.\gradlew.bat testDebugUnitTest assembleDebug`.
