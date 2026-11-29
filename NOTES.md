# Notes de conception — Bloqueur Reels & Shorts (Android APK)

## 1. Objectif du projet
Application Android (`.apk`) dédiée uniquement à **deux fonctionnalités** pour l'instant :
1. Bloquer les **Instagram Reels**
2. Bloquer les **YouTube Shorts**

---

## 2. Design & Interface utilisateur (UI)
- **Style** : sobre, minimaliste, palette **noir et blanc** (fond blanc / noir, contraste net, sans superflu).
- **Éléments de l'écran principal** :
  - **Insta Reels** : logo Instagram + libellé *Insta Reels* + un interrupteur (*switch* / *slider* à glisser).
  - **YouTube Shorts** : logo YouTube + libellé *YouTube Shorts* + un interrupteur (*switch* / *slider* à glisser).
  - *(Technique Android)* : un bandeau ou bouton discret d'état pour activer le **Service d'accessibilité** dans les paramètres Android (indispensable sans root).

---

## 3. Comportement attendu & Cas limites
Quand un contenu bloqué est détecté, l'utilisateur doit être **renvoyé directement vers la page d'accueil** de l'application concernée :
- **Instagram Reels** → retour à l'accueil Instagram (`Home` / fil principal).
- **YouTube Shorts** → retour à l'accueil YouTube (`Accueil` / `Home`).

### Cas d'accès à gérer impérativement
1. **Via l'onglet dédié** (clic sur l'icône Reels ou Shorts dans la barre de navigation).
2. **Via le fil d'actualité** (clic sur un Reel ou un Short suggéré dans le feed / la recherche).
3. **Via un lien partagé par un ami** (Reel envoyé en DM / message externe, ou lien YouTube Shorts ouvert directement).

---

## 4. Contrainte majeure : très faible consommation de batterie
- **Filtrage strict par package** (`android:packageNames="com.instagram.android,com.google.android.youtube"`) : le service d'accessibilité reste **totalement inactif** (0 % CPU / batterie) dans toutes les autres applications et lorsque l'écran est éteint.
- **Événements ciblés + délai (`notificationTimeout`)** : écouter uniquement les changements de fenêtre/contenu nécessaires avec un léger délai (ex. 100–150 ms) pour ne pas réagir à chaque image lors du défilement.
- **Recherche ciblée des vues** : éviter de parcourir tout l'arbre UI à chaque événement ; cibler les identifiants/descriptions connus de Reels et Shorts et recycler les nœuds (`AccessibilityNodeInfo`).
- **Cooldown anti-boucle** : appliquer un court délai (ex. ~600 ms) après une redirection pour éviter de déclencher plusieurs retours d'affilée.

---

## 5. Notes techniques (build `.apk`)
- Langage recommandé : **Kotlin** (Android SDK, Material 3).
- Environnement détecté sur la machine : Java 25 installé, pas de SDK Android trouvé dans `%LOCALAPPDATA%\Android\Sdk` (prévoir soit l'installation des Android Command Line Tools / Android Studio, soit un workflow GitHub Actions pour compiler l'`.apk` automatiquement).
