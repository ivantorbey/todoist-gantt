# Todoist Gantt

Application Android native qui affiche vos projets **Todoist** sous forme de diagramme de Gantt,
et permet de replanifier les tâches au doigt (ou à la souris sur Chromebook).

- Kotlin, Jetpack Compose (Material 3), minSdk 26, targetSdk 35
- Ktor + kotlinx.serialization (API Todoist v1), Room (cache hors ligne)
- Token chiffré (AES-GCM, clé Android Keystore) stocké dans DataStore
- WorkManager : rafraîchissement automatique toutes les 30 min
- Gantt dessiné à la main sur Canvas Compose

## Installation

### Avec Obtainium (recommandé, mises à jour automatiques)

1. Installez [Obtainium](https://github.com/ImranR98/Obtainium).
2. *Ajouter une application* → collez l'URL de ce dépôt GitHub.
3. Obtainium télécharge l'APK de la dernière *Release* et vous prévient à chaque nouvelle version.

### APK manuel

Téléchargez `todoist-gantt-X.Y.Z.apk` dans la page **Releases** du dépôt, ouvrez-le sur l'appareil
et autorisez l'installation depuis cette source. Sur Chromebook, activez d'abord les applications
Android (Paramètres › Applications › Google Play Store) ; pour un APK hors Play Store il faut
activer le débogage ADB (Paramètres › Développeurs › Android).

### Par adb

```bash
adb install -r todoist-gantt-1.0.0.apk
```

## Créer le token Todoist

1. Ouvrez Todoist (web ou app) › **Paramètres** › **Intégrations** › onglet **Développeur**.
2. Copiez le **Token API**.
3. Dans l'app : écran **Réglages** › collez le token › **Tester** › **Enregistrer**.

Le token ne quitte l'appareil que vers `api.todoist.com` ; il est chiffré au repos.

## Utilisation

| Action | Tactile | Souris / trackpad (Chromebook) |
|---|---|---|
| Défiler | glisser (avec inertie) | molette = horizontal, Maj+molette = vertical ; molette sur la colonne gauche = vertical |
| Zoomer (jour ↔ mois) | pincer | Ctrl + molette |
| Déplacer une tâche | appui long sur la barre puis glisser | glisser la barre |
| Changer début / fin | appui long sur une extrémité puis glisser | glisser une extrémité |
| Détails | toucher la barre ou le nom | clic |

Boutons **Aujourd'hui / Jour / Semaine / Mois** au-dessus du Gantt. Toucher un projet ou une section
dans la colonne gauche le replie ou le déplie.

### Règles de dates

- **Tâche** : début = balise `[start=YYYY-MM-DD]` dans la description, sinon date d'échéance (*due*) ;
  fin = *deadline*, sinon *due*. Si le début dépasse la fin, début = fin.
- **Section** : du début min au fin max de ses tâches (lecture seule, barre fine hachurée).
- **Projet** : enveloppe de ses sections et tâches hors section (lecture seule).
- Tâches sans date : liste **Non planifié** sous le Gantt.
- Tâches récurrentes : prochaine occurrence, affichées atténuées (↻), non éditables.

Quand vous lâchez une barre, l'app envoie `POST /api/v1/tasks/{id}` : la balise `[start=…]` est
remplacée (ou ajoutée en fin de description, sans toucher au reste du texte) et `deadline_date`
est mise à jour. L'affichage est mis à jour immédiatement ; en cas d'erreur, la modification est
annulée et un message s'affiche.

## Compiler

Prérequis : Android Studio récent (JDK 17+ fourni), SDK Android 37.

```bash
./gradlew :app:testDebugUnitTest   # tests unitaires
./gradlew :app:assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug        # installe sur l'appareil connecté
```

### Build release signé

Créez `keystore.properties` à la racine (ignoré par git) :

```properties
storeFile=/chemin/vers/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

puis `./gradlew :app:assembleRelease`. En CI, les mêmes valeurs passent par les variables
`SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.

### Publier une version

Le workflow `.github/workflows/release.yml` construit, signe et publie l'APK à chaque tag :

```bash
git tag v1.1.0 && git push origin v1.1.0
```

Secrets GitHub requis : `KEYSTORE_BASE64` (keystore encodé en base64), `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`. Gardez toujours la même clé : Android refuse une mise à jour signée
avec une autre clé.

## Architecture

```
domain/   règles pures, testées : StartTag, DateRules, RollUp, GanttLayout (TimeScale, DragMath)
data/     TodoistApi (Ktor, pagination next_cursor), Room, SettingsStore + TokenCrypto, RefreshWorker
ui/       AppViewModel, GanttScreen, SettingsScreen, gantt/GanttChart (Canvas + gestes), GanttState
```
