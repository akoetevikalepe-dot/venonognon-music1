# DualWave — Lecteur Audio Local Double Bluetooth (Android)

Application Android native développée en **Kotlin**, **Jetpack Compose (Material 3)**, **Media3 (ExoPlayer)** et **Room**, conçue pour lire la musique locale et orchestrer la sortie audio simultanée vers **deux appareils Bluetooth connectés**.

## Fonctionnalités incluses

- **Scan local automatique** via `MediaStore` (MP3, WAV, AAC, FLAC, M4A, OGG, OPUS) avec pochettes d'albums.
- **Barre de recherche instantanée** en haut de l'écran principal (filtrage en temps réel par titre, artiste et album).
- **Playlists obligatoires** :
  - **Likés** : synchronisée instantanément via le bouton cœur dans la liste et le lecteur.
  - **Plus joués (Top 20)** : suivi automatique persistant dans Room avec affichage explicite du nombre de lectures pour chaque morceau.
- **Playlists personnalisées** : création, suppression, ajout et retrait de morceaux.
- **Contrôles de lecture complets** : Lecture / Pause, Suivant, Précédent, Aléatoire (Shuffle), Boucle (Désactivée / Liste / Morceau).
- **Barre de progression interactive (Seekbar)** : affichage exact (`01:30 / 02:00`) et déplacement direct au doigt/glissement à n'importe quelle position.
- **Gestion dédiée Double Bluetooth** : détection via `BluetoothManager`, `BluetoothA2dp`, `AudioManager` et `AudioDeviceCallback`, bascule claire et diagnostic des capacités matérielles/OS.

## Compiler automatiquement via GitHub Actions

Ce dépôt ne nécessite aucun fichier binaire `gradle-wrapper.jar` : le workflow `.github/workflows/build.yml` installe automatiquement **JDK 17**, **Android SDK 35** et **Gradle 8.10.2**.

1. Décompressez l'archive `DualWave-Android.zip`.
2. Initialisez un dépôt Git et poussez les fichiers sur GitHub (`main`).
3. Ouvrez l'onglet **Actions** sur GitHub : la compilation démarre automatiquement.
4. Une fois le workflow terminé, téléchargez l'artefact **`dualwave-debug-apk`** (directement installable sur Android) ou **`dualwave-release-apk`**.

```bash
git init
git add .
git commit -m "Initial commit: DualWave Android Player"
git branch -M main
git remote add origin https://github.com/VOTRE_COMPTE/dualwave-android.git
git push -u origin main
```

## Permissions Android requises

| Permission | Usage | Version Android |
| --- | --- | --- |
| `READ_MEDIA_AUDIO` | Scan des fichiers musicaux locaux | Android 13+ (API 33+) |
| `READ_EXTERNAL_STORAGE` | Scan des fichiers musicaux locaux | Android 8 à 12 (API 26–32) |
| `BLUETOOTH_CONNECT` | Lecture des périphériques audio Bluetooth appairés/connectés | Android 12+ (API 31+) |
| `BLUETOOTH_SCAN` | Découverte des flux Bluetooth compatibles (`neverForLocation`) | Android 12+ (API 31+) |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Lecture continue en arrière-plan | Android 14+ (API 34+) |
| `POST_NOTIFICATIONS` | Notification des contrôles média | Android 13+ (API 33+) |

## Fonctionnement et limites techniques du Double Bluetooth

Sur Android, envoyer un flux audio **simultanément** sur deux enceintes ou casques Bluetooth dépend de la pile Bluetooth matérielle et logicielle de l'appareil :

1. **Bluetooth Classique (A2DP standard)** : la spécification AOSP stock n'autorise qu'un seul appareil A2DP actif à la fois au niveau d'`AudioFlinger`. Une application tierce sans privilèges système (`MODIFY_AUDIO_ROUTING`) ne peut pas forcer deux flux A2DP parallèles sur un firmware stock qui bloque le multiplexage.
2. **Extensions constructeurs (ex. Samsung Dual Audio)** : certains constructeurs (Samsung One UI, certains firmwares Qualcomm/MediaTek) exposent la lecture simultanée sur 2 périphériques A2DP au niveau système. `DualBluetoothManager.kt` détecte la présence simultanée de 2 périphériques A2DP actifs et s'adapte automatiquement lorsque le firmware le prend en charge.
3. **Bluetooth LE Audio / Auracast (Android 13+ / API 33+)** : standard officiel permettant de diffuser un même flux audio vers plusieurs récepteurs compatibles sans limite matérielle propriétaire. `DualBluetoothManager` vérifie la prise en charge matériel (`isLeAudioSupported` et `isLeAudioBroadcastSourceSupported`) et expose les périphériques `TYPE_BLE_HEADSET`, `TYPE_BLE_SPEAKER` et `TYPE_BLE_BROADCAST`.
4. **Gestion propre des replis** : lorsqu'une restriction OS/matérielle empêche le double flux, DualWave n'échoue pas silencieusement — il affiche un diagnostic clair, indique le périphérique actif, propose une bascule instantanée entre les deux appareils connectés et permet d'ouvrir directement les paramètres Bluetooth système (Dual Audio / Auracast).
