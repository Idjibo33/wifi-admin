# WiFi Admin

Application Android native (Kotlin / Jetpack Compose) d'administration locale et de surveillance pour routeurs **ZLT** (validée sur **ZLT W304VA PRO / X17M**, firmware `6.07.0`), accompagnée d'une bibliothèque protocole JVM (`:router-core`) et d'un outil CLI de diagnostic en lecture seule (`:poc-cli`).

> **Document produit de référence (PRD)** : [`docs/PRODUCT_REQUIREMENTS_DOCUMENT.md`](docs/PRODUCT_REQUIREMENTS_DOCUMENT.md)  
> **Dossier de cadrage pour la future refonte UI/UX** : [`docs/APP_REDESIGN_HANDOFF.md`](docs/APP_REDESIGN_HANDOFF.md)

---

## Fonctionnalités principales

- **Authentification locale sécurisée** : détection automatique de la passerelle Wi-Fi, challenge-response `SHA-256` (`cmd 232` + `cmd 100`), gestion du verrouillage 180 s, mot de passe conservé uniquement en mémoire le temps de la connexion.
- **Tableau de bord et liste des appareils** : fusion déterministe des baux DHCP (`cmd 223`) et associations Wi-Fi 2,4 GHz (`cmd 224`) et 5 GHz (`cmd 225`), recherche locale, filtrage par bande/filaire, tri persistant, renommage local par routeur et dernière observation.
- **Résilience réseau & Android 17+** : polling unique coordonné (`30 s`, fraîcheur `25 s`, backoff), cache local sécurisé (`noBackupFilesDir`), détection des changements de réseau Wi-Fi et VPN, gestion native de la permission runtime `ACCESS_LOCAL_NETWORK` (API 37+).
- **Module SpeedTest LibreSpeed (`READY WITH LIMITATIONS`)** : mesure manuelle Latence/Jitter, Download (`20 Mio` max, warm-up `256 Kio`) et Upload (`10 Mio` max, streaming sans `Content-Length`), durée globale plafonnée à `30 s`, routage Wi-Fi exclusif (zéro repli cellulaire), consentement explicite, historique local borné (20 entrées / 30 jours). **Désactivé par défaut en Release** (`SPEEDTEST_BASE_URL = ""`).
- **Lecture seule stricte sur le routeur** : aucune commande d'écriture n'est envoyée par l'application Android.

---

## Architecture du dépôt

```text
wifi-admin-app/
├── router-core/     # Bibliothèque JVM pure : protocole ZLT, parsers, fusion appareils, diagnostics MAC
├── poc-cli/         # Outil CLI JVM de diagnostic lecture seule (console, json, diagnostic anonymisé)
├── app/             # Application Android Jetpack Compose (MVVM, repositories, SpeedTest, stores)
├── infra/           # Banc LibreSpeed + Caddy local (Docker) pour validation Debug uniquement
├── tools/           # Faux routeurs Python et scénarios de validation hors ligne
└── docs/            # PRD, architecture, protocole routeur, analyses firmware et rapports de missions
```

---

## Prérequis et compilation

- **JDK 17** (Temurin recommandé)
- **Android SDK** avec `platforms;android-37.0` (`compileSdk = 37`, `targetSdk = 37`, `minSdk = 26`)
- Gradle Wrapper (`./gradlew`, Gradle `9.7.1`, AGP `9.4.1`, Kotlin `2.4.0`)

### Builds hors ligne

```bash
# Compilation Debug APK + vérification Kotlin Release
./gradlew assembleDebug compileReleaseKotlin --offline --rerun-tasks
```

### Configuration Debug du SpeedTest

En **Release**, `BuildConfig.SPEEDTEST_BASE_URL` est vide (`DisabledSpeedTestEngine`, zéro requête externe).  
En **Debug**, l'URL peut être surchargée au build (jamais committée) :

```bash
./gradlew assembleDebug -Pwifiadmin.speedtestBaseUrl=https://<hote-local>:8443 --offline
```

Les plafonds de production (`20 Mio` DL / `10 Mio` UL / `30 s`) sont la source de vérité unique (`SpeedTestPolicy` + `SpeedTestBudget.fromCaps`) et ne peuvent jamais être élargis par propriété Gradle.

---

## Tests et validation

### Tests unitaires JVM (hors ligne)

```bash
./gradlew :router-core:test :poc-cli:test :app:testDebugUnitTest --offline --rerun-tasks
```

### Scénarios faux routeur Python (hors ligne)

```bash
./gradlew :poc-cli:installDist --offline
python3 tools/fake_router_scenarios.py
python3 tools/fake_router_expiry_scenarios.py
```

---

## Sécurité et confidentialité

- Mot de passe administrateur et `sessionId` jamais persistés ni journalisés.
- `android:allowBackup="false"`, snapshots et noms personnalisés stockés dans `noBackupFilesDir`.
- Seules 3 permissions déclarées : `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_LOCAL_NETWORK`.
- Zéro télémétrie, zéro appel `getIP.php` / `telemetry.php`, redirections HTTP/HTTPS désactivées sur le SpeedTest, CA locale de développement isolée dans `app/src/debug/`.

---

## Limites connues et dépannage

- **Filtrage MAC indisponible sur ZLT W304VA PRO (firmware `6.07.0`)** : le filtrage MAC Wi-Fi (`cmd 278`) renvoie `LIMITED_ACCESS` et le filtrage MAC du pare-feu (`cmd 23` / `30`) renvoie une réponse vide sans `datas` (confirmé y compris depuis l'interface web officielle du routeur). Voir [`docs/MAC_FILTER_ANALYSIS.md`](docs/MAC_FILTER_ANALYSIS.md) et [`docs/FIREWALL_ANALYSIS.md`](docs/FIREWALL_ANALYSIS.md).
- **Verrouillage 180 s du routeur** : après un échec d'authentification, le routeur ZLT refuse toute connexion pendant 180 secondes ; l'application affiche le temps restant et suspend le polling automatiquement.
- **Android 17+ (`ACCESS_LOCAL_NETWORK`)** : si la connexion à `192.168.1.1` échoue avec une erreur de permission, autoriser l'accès au réseau local depuis le bandeau dédié ou les réglages Android.
- **VPN actif** : un VPN peut détourner le trafic LAN et empêcher l'accès au routeur ; désactiver temporairement le VPN ou exclure l'application en split-tunneling.
- **SpeedTest plafonné sur liens rapides** : sur des connexions rapides (> ~15 Mbps DL / ~7,5 Mbps UL), les plafonds de sécurité (`20 Mio` / `10 Mio`) peuvent être atteints avant la fenêtre de stabilisation de `11 s` ; le résultat est alors affiché comme mesure plancher (`VOLUME_CAP`).

---

## Documentation détaillée

| Document | Contenu |
|---|---|
| [`docs/PRODUCT_REQUIREMENTS_DOCUMENT.md`](docs/PRODUCT_REQUIREMENTS_DOCUMENT.md) | Spécification produit complète (PRD), exigences `FR`/`NFR` et matrice de traçabilité |
| [`docs/APP_REDESIGN_HANDOFF.md`](docs/APP_REDESIGN_HANDOFF.md) | Inventaire UI/UX actuel et cadrage de la future refonte |
| [`docs/ANDROID_ARCHITECTURE.md`](docs/ANDROID_ARCHITECTURE.md) | Architecture Android détaillée |
| [`docs/ANDROID_BUILD.md`](docs/ANDROID_BUILD.md) | Guide de build Android |
| [`docs/ROUTER_PROTOCOL.md`](docs/ROUTER_PROTOCOL.md) | Protocole JSON/HTTP du routeur ZLT |
| [`docs/SPEEDTEST_MISSIONS_16_18_TECHNICAL_REVIEW.md`](docs/SPEEDTEST_MISSIONS_16_18_TECHNICAL_REVIEW.md) | Bilan technique et métrologique du module SpeedTest (Missions 16–18) |
| [`docs/MISSION_18_LIBRESPEED_FIELD_VALIDATION_REPORT.md`](docs/MISSION_18_LIBRESPEED_FIELD_VALIDATION_REPORT.md) | Rapport de validation terrain Pixel 7 Pro / LibreSpeed 6.3.1 |
