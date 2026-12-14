# WiFi Admin

Application Android native (Kotlin / Jetpack Compose) d'administration locale et de surveillance pour routeurs **ZLT** (validée sur **ZLT W304VA PRO / X17M**, firmware `6.07.0`), accompagnée d'une bibliothèque protocole JVM (`:router-core`) et d'un outil CLI de diagnostic en lecture seule (`:poc-cli`).

> **Document produit de référence (PRD)** : [`docs/PRODUCT_REQUIREMENTS_DOCUMENT.md`](docs/PRODUCT_REQUIREMENTS_DOCUMENT.md)  
> **PRD de parité TZLink** : [`docs/TZLINK_PARITY_PRD.md`](docs/TZLINK_PARITY_PRD.md)

---

## Aperçu

### Écrans principaux

| Accueil | Appareils | Routeur | Réglages |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/dashboard.png" alt="Accueil" width="200"/> | <img src="docs/screenshots/devices.png" alt="Appareils" width="200"/> | <img src="docs/screenshots/router.png" alt="Routeur" width="200"/> | <img src="docs/screenshots/settings.png" alt="Réglages" width="200"/> |

### Détails, Diagnostic & Contrôles (Bottom Sheets / Modales)

| Détails d'un appareil | Santé Wi-Fi (Diagnostic) | Édition Wi-Fi 2,4 / 5 GHz |
| :---: | :---: | :---: |
| <img src="docs/screenshots/device-detail-sheet.png" alt="Détails d'un appareil" width="200"/> | <img src="docs/screenshots/diagnostics.png" alt="Santé Wi-Fi" width="200"/> | <img src="docs/screenshots/wifi-edit-sheet.png" alt="Édition Wi-Fi" width="200"/> |

---

## Fonctionnalités principales

- **Authentification locale sécurisée** : détection automatique de la passerelle Wi-Fi, challenge-response `SHA-256` (`cmd 232` + `cmd 100`), gestion du verrouillage 180 s, mot de passe conservé uniquement en mémoire le temps de la connexion.
- **Tableau de bord et liste des appareils** : fusion déterministe des baux DHCP (`cmd 223`) et associations Wi-Fi 2,4 GHz (`cmd 224`) et 5 GHz (`cmd 225`), recherche locale, filtrage par bande/filaire, tri persistant, renommage local par routeur et dernière observation.
- **Administration du routeur (contrôles encadrés)** : télémétrie WAN / 4G-5G en temps réel, santé matérielle (CPU, température, RAM), édition Wi-Fi 2,4 GHz / 5 GHz (SSID / mot de passe avec garde anti-lockout), Ping intégré et redémarrage sécurisé avec confirmation.
- **Résilience réseau & Android 17+** : polling unique coordonné (`30 s`, fraîcheur `25 s`, backoff), cache local sécurisé (`noBackupFilesDir`), détection des changements de réseau Wi-Fi et VPN, gestion native de la permission runtime `ACCESS_LOCAL_NETWORK` (API 37+).
- **Diagnostic Wi-Fi & Santé du réseau local (100 % local)** : qualité en temps réel de la liaison Wi-Fi du téléphone (RSSI, bande `2,4/5/6 GHz`, norme `Wi-Fi 4/5/6/6E/7`, débits PHY Rx/Tx), mesure manuelle de la **latence locale (RTT TCP) vers le routeur** (5 sondes, médiane, min/max, jitter, routage Wi-Fi exclusif sans repli cellulaire, zéro serveur externe), détection VPN et bilan des appareils Wi-Fi à signal faible (`RSSI < -75 dBm`).

---

## Architecture du dépôt

```text
wifi-admin-app/
├── router-core/     # Bibliothèque JVM pure : protocole ZLT, parsers, fusion appareils, diagnostics MAC
├── poc-cli/         # Outil CLI JVM de diagnostic lecture seule (console, json, diagnostic anonymisé)
├── app/             # Application Android Jetpack Compose (MVVM, repositories, diagnostics Wi-Fi, stores)
├── tools/           # Faux routeurs Python et scénarios de validation hors ligne
└── docs/            # PRD, architecture, protocole routeur, analyses firmware et captures d'écran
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
- Zéro serveur externe, zéro télémétrie, aucun appel Internet sortant ; l'application communique uniquement avec le routeur sur le réseau local Wi-Fi.

---

## Limites connues et dépannage

- **Filtrage MAC indisponible sur ZLT W304VA PRO (firmware `6.07.0`)** : le filtrage MAC Wi-Fi (`cmd 278`) renvoie `LIMITED_ACCESS` et le filtrage MAC du pare-feu (`cmd 23` / `30`) renvoie une réponse vide sans `datas` (confirmé y compris depuis l'interface web officielle du routeur). Voir [`docs/MAC_FILTER_ANALYSIS.md`](docs/MAC_FILTER_ANALYSIS.md) et [`docs/FIREWALL_ANALYSIS.md`](docs/FIREWALL_ANALYSIS.md).
- **Verrouillage 180 s du routeur** : après un échec d'authentification, le routeur ZLT refuse toute connexion pendant 180 secondes ; l'application affiche le temps restant et suspend le polling automatiquement.
- **Android 17+ (`ACCESS_LOCAL_NETWORK`)** : si la connexion à `192.168.1.1` échoue avec une erreur de permission, autoriser l'accès au réseau local depuis le bandeau dédié ou les réglages Android.
- **VPN actif** : un VPN peut détourner le trafic LAN et empêcher l'accès au routeur ; désactiver temporairement le VPN ou exclure l'application en split-tunneling.

---

## Documentation détaillée

| Document | Contenu |
|---|---|
| [`docs/PRODUCT_REQUIREMENTS_DOCUMENT.md`](docs/PRODUCT_REQUIREMENTS_DOCUMENT.md) | Spécification produit complète (PRD), exigences `FR`/`NFR` et matrice de traçabilité |
| [`docs/TZLINK_PARITY_PRD.md`](docs/TZLINK_PARITY_PRD.md) | PRD de parité TZLink et contrôles encadrés du routeur |
| [`docs/ANDROID_ARCHITECTURE.md`](docs/ANDROID_ARCHITECTURE.md) | Architecture Android détaillée |
| [`docs/ANDROID_BUILD.md`](docs/ANDROID_BUILD.md) | Guide de build Android |
| [`docs/ROUTER_PROTOCOL.md`](docs/ROUTER_PROTOCOL.md) | Protocole JSON/HTTP du routeur ZLT |
| [`docs/MAC_FILTER_ANALYSIS.md`](docs/MAC_FILTER_ANALYSIS.md) | Analyse du filtrage MAC Wi-Fi (`cmd 278`) |
| [`docs/FIREWALL_ANALYSIS.md`](docs/FIREWALL_ANALYSIS.md) | Analyse du pare-feu et filtrage MAC (`cmd 23`/`30`) |
