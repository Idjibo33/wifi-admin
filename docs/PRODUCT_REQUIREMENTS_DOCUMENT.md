# Product Requirements Document (PRD) — WiFi Admin

---

## 1. Informations générales

| Champ | Valeur |
|---|---|
| **Nom du produit** | WiFi Admin (`dev.wifiadmin.app`) |
| **Version de la PRD** | 1.1.0 |
| **Version applicative** | `0.1.0` (`versionCode = 1`) |
| **Statut du document** | Référence produit — Clôture du développement fonctionnel (Mission 19) |
| **Objectif du document** | Spécifier de façon exhaustive, vérifiable et traçable le produit réellement implémenté, ses exigences fonctionnelles et non fonctionnelles, son architecture, ses limites matérielles/firmware et ses critères de clôture, afin de permettre la maintenance, l'évolution et la future refonte UI/UX sans reconstruire l'historique du projet. |
| **Dépôt** | `https://github.com/Idjibo33/wifi-admin` |
| **Routeur cible validé** | ZLT W304VA PRO / X17M — opérateur Airtel Niger — firmware `6.07.0` (interface web du 17 avril 2025) |

### Historique des versions

| Version | Date | Auteur / Mission | Résumé |
|---|---|---|---|
| 1.0.0 | 2026-12-12 | Mission 19 | Création de la PRD complète consolidant les Missions 01 à 18 et la clôture fonctionnelle. |
| 1.1.0 | 2026-12-12 | Mission 19 | Décision produit : suppression du module SpeedTest LibreSpeed (dépendance serveur externe) et remplacement par **Diagnostic Wi-Fi & Santé du réseau local** (100 % local, zéro serveur tiers). |

### Sources utilisées (sources de vérité)

1. Code source effectif des trois modules Gradle : `:router-core`, `:poc-cli`, `:app`.
2. Configuration Gradle et manifestes : `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, `app/src/debug/AndroidManifest.xml`, `app/src/debug/res/xml/network_security_config.xml`.
3. Documentation technique validée du dépôt :
   - `docs/ROUTER_PROTOCOL.md`
   - `docs/ANDROID_ARCHITECTURE.md`
   - `docs/ANDROID_BUILD.md`
   - `docs/MAC_FILTER_ANALYSIS.md`
   - `docs/FIREWALL_ANALYSIS.md`
   - `docs/MISSION_08_REPORT.md` à `docs/MISSION_18_LIBRESPEED_FIELD_VALIDATION_REPORT.md`
   - `docs/SPEEDTEST_MISSIONS_16_18_TECHNICAL_REVIEW.md`
4. Suites de tests JVM (`:router-core:test`, `:poc-cli:test`, `:app:testDebugUnitTest`), tests instrumentés Android (`app/src/androidTest/`), et scénarios Python hors ligne (`tools/fake_router_scenarios.py`, `tools/fake_router_expiry_scenarios.py`).

---

## 2. Vision du produit

### Problème résolu

L'interface web embarquée des routeurs ZLT (ex. ZLT W304VA PRO) est peu ergonomique sur mobile, impose des manipulations répétitives, expose un verrouillage pénalisant de 180 secondes après échec d'authentification et ne fournit aucune visibilité consolidée ni nommage persistant des équipements du réseau domestique.

### Vision

Fournir une application Android native, sobre, 100 % locale et sécurisée permettant à un administrateur domestique de surveiller son réseau Wi-Fi ZLT, d'identifier clairement les appareils présents (actifs Wi-Fi, filaires, vus précédemment) et de diagnostiquer localement la santé de son réseau Wi-Fi (qualité du lien téléphone, latence locale vers le routeur, appareils à signal faible) sans aucun serveur externe.

### Proposition de valeur

- **Lecture fiable et honnête du routeur** : fusion déterministe des baux DHCP (`cmd 223`) et des associations Wi-Fi 2,4 GHz (`cmd 224`) et 5 GHz (`cmd 225`), sans inventer d'états ni confondre une absence de réponse avec un réseau vide.
- **Zéro écriture accidentelle sur le routeur** : l'application Android est strictement en lecture seule vis-à-vis du routeur ZLT.
- **Résilience terrain** : cache local sécurisé (`noBackupFilesDir`), détection des changements de réseau Wi-Fi, gestion explicite du verrouillage 180 s, gestion native d'Android 17+ (`ACCESS_LOCAL_NETWORK`), avertissement VPN non intrusif.
- **Diagnostic Wi-Fi & Santé 100 % local** : qualité de la liaison Wi-Fi du téléphone (RSSI, bande, norme Wi-Fi, débits PHY), latence locale TCP vers le routeur (routée strictement sur Wi-Fi, zéro repli cellulaire) et identification automatique des appareils à signal faible (`RSSI < -75 dBm`), sans aucun serveur externe ni coût d'hébergement.

### Objectifs principaux

1. Permettre une authentification locale sécurisée au routeur ZLT sans stockage du mot de passe.
2. Offrir une vue synthétique (Tableau de bord) et détaillée (Appareils) des équipements réseau avec recherche, filtrage par bande, tri, renommage local et dernière observation.
3. Assurer la fraîcheur des données avec un polling unique, coordonné et économe (anti-verrouillage).
4. Fournir un diagnostic Wi-Fi & santé du réseau 100 % local (lien téléphone, latence routeur, appareils à signal faible) sans dépendance serveur externe.
5. Garantir la transparence totale sur les capacités non disponibles du firmware ZLT.

### Limites du produit

- **Lecture seule sur le routeur** : l'application ne modifie aucune configuration du routeur (pas de blocage MAC, pas de modification SSID/mot de passe Wi-Fi, pas de redémarrage).
- **Filtrage MAC bloqué par le firmware cible** : sur ZLT W304VA PRO / X17M Airtel Niger (firmware `6.07.0`), le filtrage MAC Wi-Fi (`cmd 278`) retourne `LIMITED_ACCESS` et le filtrage MAC du pare-feu (`cmd 23` / `30`) retourne une réponse creuse sans `datas` (confirmé y compris depuis l'interface web officielle du routeur).
- **Application strictement locale (pas de test de débit Internet)** : aucun serveur externe n'est contacté par l'application (le module SpeedTest LibreSpeed a été retiré par décision produit).
- **Plafonnement métrologique sur liens rapides** : les plafonds de sécurité (`20 Mio` DL / `10 Mio` UL) peuvent être atteints avant la fenêtre de stabilisation de `11 s` ; le résultat est alors qualifié de plancher (`VOLUME_CAP`, `capped = true`).

---

## 3. Utilisateurs cibles

| Profil | Besoins principaux | Cas d'utilisation clés | Niveau technique attendu |
|---|---|---|---|
| **Administrateur domestique (principal)** | Savoir qui est connecté au Wi-Fi, repérer les appareils inconnus, renommer ses propres appareils, vérifier la qualité du signal et la latence locale. | Connexion rapide au routeur local, consultation du tableau de bord, recherche/filtrage d'un appareil, renommage local, diagnostic Wi-Fi & latence routeur. | Débutant à intermédiaire (connaît le mot de passe admin de son routeur). |
| **Utilisateur avancé / technicien réseau** | Diagnostiquer les anomalies firmware, vérifier le protocole, tester des scénarios de verrouillage ou de filtrage en lecture seule. | Utilisation de `:poc-cli` (`console`, `json`, `diagnostic`, `--wifi-filter`, `--firewall-filter`), scénarios faux routeur Python. | Avancé (CLI, réseau local). |

---

## 4. Périmètre fonctionnel (Inventaire complet)

### Légende des statuts

- `IMPLEMENTED` : implémentée, fonctionnelle et couverte par des tests.
- `PARTIAL` : partiellement implémentée.
- `BROKEN` : présente mais défectueuse.
- `MISSING` : prévue mais absente.
- `BLOCKED` : impossible sur le firmware cible ou contrainte externe.
- `DEPRECATED` : ancienne fonctionnalité à retirer.

### Tableau récapitulatif de l'inventaire fonctionnel

| ID | Fonctionnalité | Module / Emplacement | Priorité | Statut |
|---|---|---|---|---|
| **F-01** | Authentification locale au routeur ZLT et détection de passerelle | `:app` (`LoginScreen`, `LoginViewModel`, `RouterAddressResolver`), `:router-core` (`ZltRouterClient`) | P0 | `IMPLEMENTED` |
| **F-02** | Gestion du cycle de vie de session (renouvellement, expiration, déconnexion, cooldown 180 s) | `:app` (`RouterRepository`, `SessionNavigation`, `WifiAdminNavHost`), `:router-core` (`ZltRouterClient`) | P0 | `IMPLEMENTED` |
| **F-03** | Tableau de bord synthétique des appareils | `:app` (`DashboardScreen`, `DashboardViewModel`) | P0 | `IMPLEMENTED` |
| **F-04** | Liste des appareils, recherche, filtrage par bande, tri et persistance des préférences d'affichage | `:app` (`DevicesScreen`, `DevicesViewModel`, `DevicePresentation`, `DeviceListPreferencesStore`) | P0 | `IMPLEMENTED` |
| **F-05** | Détail d'un appareil, renommage local persistant et dernière observation | `:app` (`DevicesScreen`, `DeviceMetadataStore`, `DeviceIdentity`, `RouterRepository`) | P1 | `IMPLEMENTED` |
| **F-06** | Rafraîchissement automatique coordonné (polling unique, single-flight, backoff, fraîcheur) | `:app` (`RefreshCoordinator`, `ReadCoordinator`, `RouterRepository`) | P0 | `IMPLEMENTED` |
| **F-07** | Cache local des snapshots par identité réseau/compte | `:app` (`SnapshotStore`, `RouterRepository`) | P1 | `IMPLEMENTED` |
| **F-08** | Surveillance réseau Wi-Fi, changement de réseau et détection VPN | `:app` (`AndroidNetworkMonitor`, `NetworkDiagnostics`, `NetworkAssessment`) | P1 | `IMPLEMENTED` |
| **F-09** | Gestion de la permission `ACCESS_LOCAL_NETWORK` (Android 17+ / API 37+) | `:app` (`MainActivity`, `LocalNetworkPermission`, `AndroidLocalNetworkPermissionGateway`) | P0 | `IMPLEMENTED` |
| **F-10** | Réglages (nom d'utilisateur persistant, déconnexion, informations techniques) | `:app` (`SettingsScreen`, `SettingsViewModel`, `SettingsStore`, `LoginViewModel`) | P1 | `IMPLEMENTED` |
| **F-11** | Module Diagnostic Wi-Fi & Santé du réseau local (lien téléphone, latence routeur TCP, appareils faibles, conseils) | `:app` (`data/diagnostics/*`, `ui/diagnostics/*`) | P1 | `IMPLEMENTED` |
| **F-12** | Outil CLI de diagnostic lecture seule (`poc-cli`) | `:poc-cli` (`Main.kt`, renderers, `CommandJournal`) | P2 | `IMPLEMENTED` |
| **F-13** | Filtrage MAC Wi-Fi (`cmd 278`) | `:router-core` (`WifiMacFilterClient`), `:poc-cli` (`--wifi-filter`) — non exposé dans `:app` | Hors périmètre UI | `BLOCKED` (firmware `LIMITED_ACCESS`) |
| **F-14** | Filtrage MAC pare-feu (`cmd 23`, `28`, `30`) | `:router-core` (`FirewallMacFilterClient`), `:poc-cli` (`--firewall-filter`) — non exposé dans `:app` | Hors périmètre UI | `BLOCKED` (firmware `UNAVAILABLE`) |

### Fiches détaillées des fonctionnalités retenues

#### F-01 — Authentification locale au routeur ZLT et détection de passerelle
- **Description** : Détecte automatiquement l'adresse IPv4 de la passerelle Wi-Fi courante (repli non éditable `192.168.1.1`), pré-remplit le nom d'utilisateur enregistré (`SettingsStore`, défaut `admin`), accepte le mot de passe en mémoire locale Compose uniquement, et authentifie via `cmd 232` (challenge) + `cmd 100` (`SHA-256(token + password)`).
- **Objectif utilisateur** : Se connecter rapidement et sans erreur de saisie IP au routeur du Wi-Fi courant.
- **Préconditions** : Téléphone connecté au Wi-Fi du routeur ZLT ; sur Android 17+, `ACCESS_LOCAL_NETWORK` accordée.
- **Parcours utilisateur** : Ouverture app → vérification de l'adresse détectée → saisie du mot de passe → appui sur « Se connecter » → navigation vers Tableau de bord (mot de passe effacé de l'état local).
- **Règles métier** : L'adresse IP n'est jamais éditable manuellement ; le mot de passe n'est jamais stocké dans `LoginUiState`, DataStore ou les logs ; une tentative pendant le cooldown de 180 s est bloquée dès `cmd 232` pour ne pas prolonger la pénalité.
- **Données manipulées** : `host` (IPv4 passerelle), `username` (DataStore `wifi_admin_settings`), `password` (mémoire composable éphémère), `sessionId` (mémoire `ZltRouterClient`).
- **États possibles** : `None`, `Connecting`, `Success`, `InvalidCredentials`, `NetworkError`, `Timeout`, `UnexpectedResponse`, `LocalNetworkPermissionDenied`, `SessionExpired`, `Cooldown(retryAfterSeconds)`.
- **Erreurs possibles** : Identifiants refusés, routeur injoignable, timeout réseau, réponse malformée, verrouillage 180 s, permission réseau local refusée.
- **Critères d'acceptation** : Un mauvais mot de passe ne navigue jamais vers le tableau de bord ; le nom d'utilisateur sauvegardé dans Réglages est rechargé à l'ouverture de Login sans écraser une saisie manuelle ; un VPN actif affiche un avertissement explicatif.
- **Priorité / Statut** : P0 — `IMPLEMENTED`.

#### F-02 — Gestion du cycle de vie de session
- **Description** : Renouvellement transparent d'une session expirée (`NO_AUTH` / `LOGIN_TIMEOUT`) une seule fois côté client ; si le renouvellement échoue, transition vers `ConnectionState.SessionExpired`, purge immédiate des données authentifiées dans les ViewModels et retour automatique à `Route.Login` avec vidage complet de la pile de navigation (`popUpTo(graph.id) { inclusive = true }`).
- **Règles métier** : Une erreur réseau, un timeout, un changement de réseau ou un cooldown ne déconnectent **jamais** l'utilisateur. Seules la déconnexion explicite (`disconnect`) et l'expiration confirmée (`SessionExpired`) purgent la session.
- **Priorité / Statut** : P0 — `IMPLEMENTED`.

#### F-03 — Tableau de bord synthétique
- **Description** : Affiche le résumé du dernier snapshot (total, actifs Wi-Fi, filaires, vus précédemment / inconnus, répartition 2,4 GHz et 5 GHz), le bandeau de fraîcheur/cache/erreur/réseau/permission, l'accès rapide vers la liste des appareils, l'accès vers le Diagnostic Wi-Fi & Santé, et une note repliable sur les limites firmware.
- **Règles métier** : Tous les compteurs proviennent exclusivement du snapshot runtime (aucune constante) ; les comptes 2,4 GHz et 5 GHz ne sont pas additionnés car un appareil bi-bande peut apparaître dans les deux ensembles.
- **États possibles** : `isFirstLoad`, `isFatalError`, contenu live, contenu stale (`PERMISSION_DENIED` > `NETWORK_CHANGED` > `CACHE` > `INCOMPLETE_REPLY` > `SYNC_FAILED`).
- **Priorité / Statut** : P0 — `IMPLEMENTED`.

#### F-04 — Liste des appareils, recherche, filtrage et tri
- **Description** : Liste groupée par statut de présence (*Actifs*, *Filaires*, *Vus précédemment*), avec recherche plein texte locale (nom personnalisé, nom routeur, IP, MAC), filtre par bande (`ALL`, `BAND_2_4`, `BAND_5`, `CABLED`) et tri (`NAME`, `IP`, `SIGNAL`, `STATUS`).
- **Règles métier** : Recherche, filtrage et tri sont purement locaux (zéro requête routeur). Le tri et le filtre de bande sont persistés dans DataStore (`DeviceListPreferencesStore`). Six raisons d'état vide distinctes (`NO_REPLY`, `NO_DEVICE_CACHED`, `NO_DEVICE`, `NO_MATCH_QUERY`, `NO_MATCH_FILTER`, `NO_MATCH_BOTH`).
- **Priorité / Statut** : P0 — `IMPLEMENTED`.

#### F-05 — Détail d'un appareil, renommage local et dernière observation
- **Description** : Feuille modale (`ModalBottomSheet`) détaillant MAC, IPv4, IPv6, interface, bandes, RSSI/barres de signal, débits TX/RX, SSID, expiration de bail, dernière observation confirmée ; dialogue de renommage local (`AlertDialog`) attaché à la MAC canonique de l'appareil.
- **Règles métier** : Les noms personnalisés et dates de dernière observation sont stockés localement par identité de routeur dans `noBackupFilesDir/device-metadata/` ; le routeur n'est jamais modifié ; un appareil sans MAC valide ne peut pas être renommé ; le nom routeur reste visible à côté du nom personnalisé.
- **Priorité / Statut** : P1 — `IMPLEMENTED`.

#### F-06 — Rafraîchissement automatique coordonné
- **Description** : Un unique `RefreshCoordinator` (portée `applicationScope`) pilote un polling périodique de `30 s` lorsque Dashboard ou Devices est au premier plan (`LifecycleStartEffect`), avec fenêtre de fraîcheur de `25 s`, déduplication single-flight (`ReadCoordinator`), backoff sur échecs consécutifs (`30 s`, `60 s`, `120 s`, `300 s`), et respect exact du temps de cooldown routeur.
- **Priorité / Statut** : P0 — `IMPLEMENTED`.

#### F-07 — Cache local des snapshots
- **Description** : Sauvegarde atomique du dernier snapshot complet dans `noBackupFilesDir/router-snapshot.json`, lié au contexte `(host, account, networkId)`. Restauré uniquement **après** authentification réussie pour le même routeur et compte, jamais avant. Un cache d'un autre routeur/compte est supprimé.
- **Priorité / Statut** : P1 — `IMPLEMENTED`.

#### F-08 — Surveillance réseau et détection VPN
- **Description** : `AndroidNetworkMonitor` observe les `ConnectivityManager.NetworkCallback` (instance unique) pour détecter la perte Wi-Fi, le changement d'identité réseau `(gateway, localAddress, prefixLength)` et la présence d'un transport VPN (`TRANSPORT_VPN`).
- **Règles métier** : Un changement de réseau suspend les lectures (`ConnectionState.NetworkChanged`) sans purger la session et annule immédiatement une sonde de latence locale en cours ; le retour sur le réseau d'origine réinitialise le compteur d'échecs (`resetFailures()`). La présence d'un VPN affiche un indice informatif sans bloquer l'utilisation.
- **Priorité / Statut** : P1 — `IMPLEMENTED`.

#### F-09 — Permission `ACCESS_LOCAL_NETWORK` (Android 17+ / API 37+)
- **Description** : Gate synchrone via `LocalNetworkPermissionGateway` unique dans `AppContainer` et pont Android unique dans `MainActivity` (launcher, `onResume`, rationale).
- **Règles métier** : Exigée uniquement si `sdkInt >= 37 && targetSdk >= 37` (`NotRequired` sur API < 37). Aucune demande automatique au lancement : uniquement sur geste utilisateur explicite. La révocation détectée au retour des réglages suspend le polling et bloque toute nouvelle sonde LAN ; le réaccord réactive le polling sans action automatique intrusive.
- **Priorité / Statut** : P0 — `IMPLEMENTED`.

#### F-10 — Réglages
- **Description** : Modification et persistance du nom d'utilisateur administrateur (`SettingsStore`), déconnexion explicite avec dialogue de confirmation, affichage du modèle de routeur, de la version d'application, du mode lecture seule et de la notice sur le filtrage MAC.
- **Priorité / Statut** : P1 — `IMPLEMENTED`.

#### F-11 — Module Diagnostic Wi-Fi & Santé du réseau local
- **Description** : Diagnostic 100 % local combinant la qualité de la liaison Wi-Fi du téléphone (`WifiLinkInfoProvider`), une mesure manuelle de latence TCP locale vers la passerelle routeur (`TcpRouterLatencyProber`, 5 sondes, médiane, min/max, jitter), l'état VPN/passerelle et l'analyse de santé des appareils Wi-Fi (`NetworkHealthAnalyzer` : répartition 2,4/5 GHz, détection et tri des appareils actifs à signal faible `RSSI < -75 dBm`, points d'attention).
- **Priorité / Statut** : P1 — `IMPLEMENTED` (voir §9).

#### F-12 — Outil CLI de diagnostic (`poc-cli`)
- **Description** : Binaire JVM permettant d'interroger le routeur en lecture seule (`console`, `json`, `diagnostic` anonymisé), avec options `--wifi-filter` et `--firewall-filter` (`default`, `getfun`, `cmd28`), saisie interactive du mot de passe (jamais en argument CLI) et journal exact des commandes réellement envoyées (`CommandJournal`).
- **Priorité / Statut** : P2 — `IMPLEMENTED`.

---

## 5. Exigences fonctionnelles

| ID | Exigence vérifiable | Priorité | Statut |
|---|---|---|---|
| **FR-001** | L'application doit détecter automatiquement l'adresse IPv4 de la passerelle du réseau Wi-Fi courant et l'utiliser comme cible de connexion sans permettre sa saisie libre, avec `192.168.1.1` comme valeur de repli indiquée comme non détectée. | P0 | `IMPLEMENTED` |
| **FR-002** | L'application doit authentifier l'utilisateur sur le routeur ZLT via `cmd 232` (challenge) puis `cmd 100` (`SHA-256(token + password)`), et refuser toute tentative dès `cmd 232` lorsqu'un cooldown (`buffer == "0"`) est actif en exposant le délai restant. | P0 | `IMPLEMENTED` |
| **FR-003** | L'application ne doit jamais naviguer vers un écran authentifié suite à des identifiants refusés et doit effacer le mot de passe de la mémoire locale dès la connexion réussie. | P0 | `IMPLEMENTED` |
| **FR-004** | L'application doit pré-remplir le champ nom d'utilisateur de l'écran de connexion avec la valeur enregistrée dans `SettingsStore` tant que l'utilisateur n'a pas modifié le champ manuellement. | P1 | `IMPLEMENTED` |
| **FR-005** | L'application doit consulter les appareils connus du routeur en fusionnant `cmd 223` (DHCP), `cmd 224` (Wi-Fi 2,4 GHz) et `cmd 225` (Wi-Fi 5 GHz) et classer chaque appareil en `ACTIVE`, `CABLED`, `STALE` ou `UNKNOWN`. | P0 | `IMPLEMENTED` |
| **FR-006** | L'application doit distinguer une absence de payload (`payloadAbsent = true`) d'un réseau vide et ne jamais afficher « Aucun appareil connecté » lorsque le routeur n'a livré aucune liste. | P0 | `IMPLEMENTED` |
| **FR-007** | L'application doit afficher sur le tableau de bord les compteurs dynamiques issus du dernier snapshot (actifs, filaires, autres, 2,4 GHz, 5 GHz) ainsi que l'horodatage et la nature (en direct / en cache / périmé) des données. | P0 | `IMPLEMENTED` |
| **FR-008** | L'application doit permettre la recherche locale (nom personnalisé, nom routeur, IP, MAC), le filtrage par bande/filaire et le tri des appareils sans déclencher de requête réseau, et persister les préférences de tri et de filtre. | P0 | `IMPLEMENTED` |
| **FR-009** | L'application doit permettre d'attribuer et de supprimer un nom personnalisé local à tout appareil disposant d'une adresse MAC canonique valide, persisté par identité de routeur, tout en conservant le nom routeur visible et en enregistrant la date de dernière observation confirmée. | P1 | `IMPLEMENTED` |
| **FR-010** | L'application doit coordonner un unique cycle de rafraîchissement automatique (30 s, fraîcheur 25 s, single-flight, backoff 30/60/120/300 s) actif uniquement lorsque Dashboard ou Devices est au premier plan et suspendu en arrière-plan ou pendant un cooldown. | P0 | `IMPLEMENTED` |
| **FR-011** | L'application doit renouveler automatiquement une session expirée (`NO_AUTH` / `LOGIN_TIMEOUT`) une seule fois ; en cas d'échec, elle doit purger immédiatement les données authentifiées en mémoire et ramener l'utilisateur à l'écran de connexion avec le message d'expiration fixe et vidage de la pile de navigation. | P0 | `IMPLEMENTED` |
| **FR-012** | L'application doit persister le dernier snapshot complet par contexte `(host, account, networkId)` et ne le restaurer qu'après une authentification réussie sur le même contexte, en marquant explicitement les données comme issues du cache. | P1 | `IMPLEMENTED` |
| **FR-013** | L'application doit détecter le changement ou la perte du réseau Wi-Fi d'origine, suspendre les lectures routeur en conservant les dernières données affichées avec un bandeau explicite, et reprendre sans délai de backoff au retour sur le réseau d'origine. | P1 | `IMPLEMENTED` |
| **FR-014** | Sur Android 17+ (`sdkInt >= 37 && targetSdk >= 37`), l'application doit bloquer toute ouverture de socket LAN (routeur et sonde de latence locale) tant que `ACCESS_LOCAL_NETWORK` n'est pas accordée, ne solliciter la permission que sur action utilisateur, et suspendre le polling en cas de révocation. | P0 | `IMPLEMENTED` |
| **FR-015** | L'application doit détecter la présence d'un VPN actif et afficher un avertissement informatif sur Login, Dashboard, Devices et Diagnostic sans bloquer l'utilisateur. | P2 | `IMPLEMENTED` |
| **FR-016** | L'application doit permettre de modifier et sauvegarder le nom d'utilisateur administrateur et de se déconnecter explicitement avec confirmation, purge mémoire et retour à l'écran de connexion. | P1 | `IMPLEMENTED` |
| **FR-017** | L'application doit fournir un écran Diagnostic Wi-Fi & Santé affichant les caractéristiques locales de la liaison Wi-Fi du téléphone (RSSI, bande `2,4/5/6 GHz`, norme Wi-Fi, débits PHY Rx/Tx), l'adresse passerelle et l'état VPN sans aucune permission de localisation. | P1 | `IMPLEMENTED` |
| **FR-018** | L'application doit permettre de lancer manuellement une mesure de latence locale (5 sondes TCP) vers la passerelle routeur, calculant médiane, min, max et jitter, épinglée sur le réseau Wi-Fi actif (zéro repli cellulaire) et protégée par `ACCESS_LOCAL_NETWORK`. | P1 | `IMPLEMENTED` |
| **FR-019** | L'application doit analyser le dernier snapshot routeur pour présenter la répartition 2,4 GHz / 5 GHz / filaires, identifier et trier du plus faible au moins faible les appareils Wi-Fi actifs dont le signal est faible (`RSSI < -75 dBm`, en affichant leur nom personnalisé) et formuler des points d'attention factuels. | P1 | `IMPLEMENTED` |
| **FR-020** | L'application doit exécuter une seule mesure de latence locale à la fois (single-flight), permettre son annulation manuelle, et l'annuler automatiquement en cas de perte/changement de Wi-Fi, d'expiration de session ou de fermeture de l'écran. | P1 | `IMPLEMENTED` |
| **FR-021** | L'application doit afficher de manière transparente sur le Tableau de bord et dans les Réglages que le filtrage MAC (Wi-Fi `cmd 278` et pare-feu `cmd 23`) n'est pas exposé en raison des limitations du firmware ZLT, et n'envoyer aucune commande d'écriture au routeur. | P1 | `IMPLEMENTED` |
| **FR-022** | Le module `:poc-cli` doit permettre la lecture en ligne de commande des appareils (`console`, `json`, `diagnostic` anonymisé) ainsi que la lecture diagnostique des filtres MAC (`--wifi-filter`, `--firewall-filter`) en lecture seule stricte. | P2 | `IMPLEMENTED` |

---

## 6. Exigences non fonctionnelles

| ID | Catégorie | Exigence vérifiable | Statut |
|---|---|---|---|
| **NFR-001** | **Sécurité — Secrets** | Le mot de passe administrateur, le `sessionId` et le token de challenge ne doivent jamais être persistés sur disque, ni apparaître dans les logs, les messages d'exception ou les états UI sérialisés. | `IMPLEMENTED` |
| **NFR-002** | **Sécurité — Sauvegardes** | `android:allowBackup="false"` doit être activé ; les caches de snapshots et métadonnées personnelles d'appareils doivent résider exclusivement dans `noBackupFilesDir`. | `IMPLEMENTED` |
| **NFR-003** | **Sécurité — Lecture seule** | `ZltRouterClient` doit appliquer une allowlist stricte de commandes de lecture (`223`, `224`, `225`, `23`, `28`, `30`) et rejeter toute autre commande avant construction de la requête ; aucune commande d'écriture (`20`, `233`) n'est accessible depuis `:app`. | `IMPLEMENTED` |
| **NFR-004** | **Sécurité — Zéro serveur externe** | Aucune URL distante (`https://`) ni aucun serveur tiers n'est contacté par `:app` ; tout le trafic reste confiné au réseau local Wi-Fi (routeur ZLT). | `IMPLEMENTED` |
| **NFR-005** | **Confidentialité & Routage** | La sonde de latence locale vers le routeur est épinglée sur la `socketFactory` et le DNS du réseau Wi-Fi actif (`AndroidWifiNetworkRouteProvider`) avec échec `NoWifi` sans jamais basculer sur les données cellulaires. | `IMPLEMENTED` |
| **NFR-006** | **Consommation réseau** | La sonde locale est strictement bornée à 5 handshakes TCP (`1,5 s` max par sonde, budget total `8 s`), zéro payload applicatif envoyé, zéro polling en arrière-plan. | `IMPLEMENTED` |
| **NFR-007** | **Performance & UI** | Toutes les opérations réseau bloquantes (OkHttp / sockets TCP) doivent s'exécuter sur `Dispatchers.IO` (jamais sur le thread principal) ; le filtrage/tri de la liste d'appareils et l'analyse de santé s'exécutent en mémoire sans I/O. | `IMPLEMENTED` |
| **NFR-008** | **Fiabilité & Concurrence** | Les lectures routeur (`ReadCoordinator`), les écritures de session (`Mutex` + `generation`) et les états ViewModel (`MutableStateFlow.update`) doivent être exempts de conditions de course et rejeter toute émission périmée. | `IMPLEMENTED` |
| **NFR-009** | **Résilience aux interruptions** | L'horloge des intervalles de polling et cooldown doit être monotone (`SystemClock.elapsedRealtime()`) afin qu'un changement d'heure système ne perturbe pas les délais. Les fichiers de cache/métadonnées corrompus doivent être ignorés/supprimés gracieusement. | `IMPLEMENTED` |
| **NFR-010** | **Utilisation hors ligne / Dégradée** | En cas d'échec de synchronisation ou de changement de réseau après authentification, le dernier snapshot connu reste consultable avec un bandeau d'avertissement explicite. | `IMPLEMENTED` |
| **NFR-011** | **Compatibilité Android** | `minSdk = 26` (Android 8.0), `compileSdk = 37`, `targetSdk = 37` (Android 17), Java 17, Kotlin 2.4.0, AGP 9.4.1, Jetpack Compose BOM `2026.02.01`. | `IMPLEMENTED` |
| **NFR-012** | **Accessibilité** | Cibles tactiles minimales de `48 dp` (`WifiDims.TouchMin`), `liveRegion` pour les annonces d'erreurs et états critiques, descriptions sémantiques sur les cartes statistiques et barres de signal, respect des préférences d'animation système (`rememberAnimationEnabled`). | `IMPLEMENTED` |
| **NFR-013** | **Permissions minimales** | Seules 3 permissions déclarées dans le manifeste : `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_LOCAL_NETWORK`. Aucune permission de localisation (`ACCESS_FINE_LOCATION`) n'est demandée. | `IMPLEMENTED` |
| **NFR-014** | **Maintenabilité & Testabilité** | Le protocole routeur réside exclusivement dans `:router-core` (JVM pur, sans Android) ; injection manuelle explicite via `AppContainer` ; logique métier et formatage séparés de Compose pour un test unitaire JVM rapide et hors ligne. | `IMPLEMENTED` |
| **NFR-015** | **Builds Debug et Release** | Release compilé avec `isMinifyEnabled = true` (R8 + `proguard-rules.pro`), sans aucun endpoint externe ni configuration de debug embarquée. | `IMPLEMENTED` |

---

## 7. Architecture technique

### Stack technique

| Composant | Technologie / Version |
|---|---|
| Langage | Kotlin `2.4.0` (JVM target 17) |
| Build | Gradle `9.7.1`, AGP `9.4.1`, Version Catalog (`gradle/libs.versions.toml`) |
| UI | Jetpack Compose (BOM `2026.02.01`), Material 3, Navigation Compose `2.9.0` |
| Concurrence & États | Kotlin Coroutines `1.9.0`, `StateFlow` / `Flow`, `LifecycleStartEffect` |
| Réseau | OkHttp `4.12.0` (`MockWebServer` en tests) |
| Persistance | Jetpack DataStore Preferences `1.1.7` + fichiers JSON atomiques (`org.json`) dans `noBackupFilesDir` |
| Tests | JUnit `4.13.2`, `kotlinx-coroutines-test`, Compose UI Test `1.10.4`, Espresso `3.7.0`, Python 3 (`fake_router*.py`) |

### Structure multi-modules

```mermaid
graph TD
    subgraph "Gradle Multi-Module"
        RC[":router-core<br/>(Kotlin JVM pur)<br/>Protocole ZLT, parsers, DeviceMerger,<br/>FirewallMacFilterClient, WifiMacFilterClient"]
        CLI[":poc-cli<br/>(Kotlin JVM)<br/>CLI lecture seule + diagnostics anonymisés"]
        APP[":app<br/>(Android / Compose)<br/>UI, ViewModels, Repositories,<br/>SpeedTest LibreSpeed, Stores"]
    end

    CLI --> RC
    APP --> RC
```

### Architecture interne de `:app`

```mermaid
flowchart LR
    UI["Écrans Compose<br/>Login / Dashboard / Devices / Settings / SpeedTest"]
    VM["ViewModels<br/>StateFlow Unidirectionnel"]
    COORD["RefreshCoordinator<br/>+ ReadCoordinator"]
    REPO["RouterRepository<br/>+ SpeedTestRepository"]
    ADAPT["ZltRouterAdapter<br/>+ LibreSpeedEngine"]
    STORE["Persistance<br/>DataStore + noBackupFilesDir"]
    SYS["Passerelles Android<br/>AndroidNetworkMonitor<br/>AndroidLocalNetworkPermissionGateway<br/>AndroidWifiNetworkRouteProvider<br/>AndroidWifiLinkInfoProvider"]

    UI <--> VM
    VM --> COORD
    VM --> REPO
    COORD --> REPO
    REPO --> ADAPT
    REPO --> STORE
    REPO --> SYS
    VM --> STORE
```

### Persistance et fichiers locaux

| Donnée | Mécanisme | Emplacement | Sauvegarde cloud |
|---|---|---|---|
| Nom d'utilisateur administrateur | DataStore Preferences | `wifi_admin_settings` | Exclu (`allowBackup=false`) |
| Préférences tri / filtre liste appareils | DataStore Preferences | `device_list_preferences` | Exclu |
| Consentement & historique SpeedTest (max 20, 30 j) | DataStore Preferences | `wifi_admin_speedtest` | Exclu |
| Dernier snapshot d'appareils | Fichier JSON atomique | `noBackupFilesDir/router-snapshot.json` | Exclu nativement |
| Noms personnalisés & dernière observation (par routeur) | Fichiers JSON par hash routeur | `noBackupFilesDir/device-metadata/` | Exclu nativement |
| Mot de passe administrateur / `sessionId` | Mémoire uniquement | Jamais écrit sur disque | N/A |

### CI/CD (`.github/workflows/ci.yml`)

Deux jobs exécutés sur `push` et `pull_request` vers `develop` et `main` :
1. **`jvm-tests`** (`ubuntu-latest`, Temurin JDK 17, Android SDK `platforms;android-37.0`) : `./gradlew :router-core:test :poc-cli:test :app:testDebugUnitTest --stacktrace` puis `./gradlew :app:assembleDebug` + upload des rapports de tests.
2. **`router-scenarios`** (`ubuntu-latest`, Temurin JDK 17) : `./gradlew :poc-cli:installDist`, puis exécution de `python3 tools/fake_router_scenarios.py` et `python3 tools/fake_router_expiry_scenarios.py` contre un faux routeur sur `127.0.0.1`.

---

## 8. Intégration routeur et firmware

### Mécanisme de connexion et protocole

- **Endpoint unique** : `POST http://<gateway_ipv4>/cgi-bin/http.cgi` (HTTP LAN uniquement, pas de TLS sur le routeur ZLT).
- **Enveloppe JSON** : `{ "cmd": <int>, "method": "GET"|"POST", "sessionId": "<id>", "language": "fr", ... }`.
- **Authentification** :
  1. `GET cmd 232` (`sessionId = ""`) → retourne `token` (challenge) et, en cas de pénalité, `buffer: "0"` + `netx_login_time` (secondes écoulées sur les `180 s` de verrouillage ; temps restant = `180 - netx_login_time`).
  2. `POST cmd 100` avec `sessionId` généré (64 hex chars), `username`, `passwd = sha256Hex(token + password)`, `isAutoUpgrade: "0"`, `subcmd: 0`.
  3. Validation positive : présence de `sessionId` non vide ou `message == "success"`, ET absence de `success: false` ou `login_fail` non faux (`"fail"`).

### Commandes effectivement utilisées vs capacités firmware

| Commande | Méthode | Usage | Utilisée par `:app` | Utilisée par `:poc-cli` | Statut sur ZLT W304VA PRO (fw 6.07.0) |
|---|---|---|---|---|---|
| `232` | `GET` | Challenge token + état cooldown 180 s | Oui | Oui | **Confirmé opérationnel** |
| `100` | `POST` | Login SHA-256 | Oui | Oui | **Confirmé opérationnel** |
| `223` | `GET` | Liste des baux DHCP | Oui | Oui | **Confirmé opérationnel** |
| `224` | `GET` | Associations Wi-Fi 2,4 GHz | Oui | Oui | **Confirmé opérationnel** |
| `225` | `GET` | Associations Wi-Fi 5 GHz | Oui | Oui | **Confirmé opérationnel** |
| `278` | `GET` / `POST` | Filtrage MAC Wi-Fi (association par bande) | **Non** | `GET` uniquement (`--wifi-filter`) | **Refusé par le firmware (`LIMITED_ACCESS`)** |
| `23` / `30` / `28` | `GET` | Filtrage MAC pare-feu (trafic) | **Non** | `GET` uniquement (`--firewall-filter`) | **Indisponible (`UNAVAILABLE` — réponse creuse sans `datas` même depuis la web UI officielle)** |
| `132` / `417` / `233` / `20` | `GET` / `POST` | WPS, état init Wi-Fi, token CSRF d'écriture, apply pare-feu | **Non** | **Non** | Capacités théoriques (présentes dans `WifiMacFilterClient` uniquement pour un éventuel autre firmware/opérateur, jamais appelées en production) |

### Comportement en cas de déconnexion ou d'anomalie

- **Erreur réseau transitoire** : 1 retry automatique sur lecture seule dans `ZltRouterClient`, puis propagation `RouterNetworkException` → maintien de la session et affichage du cache/dernier snapshot + backoff progressif (`30 s` → `60 s` → `120 s` → `300 s`).
- **Session expirée (`NO_AUTH` / `LOGIN_TIMEOUT`)** : 1 re-login automatique + 1 relecture. En cas de nouvel échec → `SessionExpired` → purge mémoire + retour Login.
- **Verrouillage 180 s (`RouterCooldownException`)** : suspension immédiate du polling pour la durée exacte restante.
- **Changement de réseau Wi-Fi** : `ConnectionState.NetworkChanged`, arrêt des requêtes vers l'ancienne passerelle, conservation de la session et du dernier snapshot.

---

## 9. Module Diagnostic Wi-Fi & Santé du réseau local

> *Note d'évolution (v1.1.0)* : Le module SpeedTest LibreSpeed précédemment développé (Missions 12–18) a été retiré par décision produit afin de supprimer toute dépendance à un serveur Internet externe et de recentrer l'application sur des capacités 100 % locales et autonomes.

### Architecture du module

```mermaid
flowchart LR
    UI[NetworkDiagnosticsScreen] --> VM[NetworkDiagnosticsViewModel]
    VM --> REPO[RouterRepository]
    VM --> MON[NetworkMonitor]
    VM --> LINK[WifiLinkInfoProvider]
    VM --> PROBE[TcpRouterLatencyProber]
    VM --> ANA[NetworkHealthAnalyzer]
    PROBE --> ROUTE[AndroidWifiNetworkRouteProvider]
    PROBE --> PERM[LocalNetworkPermissionGateway]
    PROBE --> ZLT[(Passerelle ZLT LAN)]
```

### Composants et règles métier

1. **Liaison Wi-Fi du téléphone (`WifiLinkInfoProvider` / `AndroidWifiLinkInfoProvider`)** :
   - Lit sans aucune permission de localisation (`ACCESS_FINE_LOCATION` non demandée) les informations de liaison exposées par `ConnectivityManager` / `WifiInfo` : `RSSI (dBm)`, fréquence, bande (`2,4 GHz`, `5 GHz`, `6 GHz`), norme (`Wi-Fi 4` à `Wi-Fi 7`), débits PHY `Rx`/`Tx` (en distinguant explicitement une estimation `NetworkCapabilities` d'un débit PHY négocié).
   - Classification du signal (`NetworkHealthAnalyzer.classifySignal`) :
     - `>= -55 dBm` : **Excellent**
     - `-67..-56 dBm` : **Bon**
     - `-75..-68 dBm` : **Moyen**
     - `< -75 dBm` : **Faible**
2. **Latence locale vers le routeur (`TcpRouterLatencyProber` & `RouterLatencyStats`)** :
   - Déclenchement exclusivement manuel (single-flight, annulable par l'utilisateur, sur perte Wi-Fi, expiration de session ou sortie d'écran).
   - Gate `ACCESS_LOCAL_NETWORK` (Android 17+) vérifié avant toute ouverture de socket.
   - Routage épinglé sur le réseau Wi-Fi actif via `AndroidWifiNetworkRouteProvider` (`network.socketFactory` + `network.getAllByName`), échec `NoWifi` sans jamais basculer sur les données cellulaires.
   - Exécute **5 sondes TCP** vers la passerelle (timeout unitaire `1,5 s`, budget total `8 s`), aucune donnée d'authentification envoyée, aucun serveur externe.
   - Calcule médiane, min, max, gigue (jitter moyen des écarts consécutifs) et qualité (`<= 5 ms` Excellente, `6..20 ms` Bonne, `21..60 ms` Moyenne, `> 60 ms` Élevée).
3. **Santé des appareils Wi-Fi & points d'attention (`NetworkHealthAnalyzer`)** :
   - Analyse le dernier snapshot routeur : compteurs Wi-Fi actifs, `2,4 GHz`, `5 GHz`, filaires.
   - Détecte tous les appareils Wi-Fi actifs dont le signal est faible (`RSSI < -75 dBm`), en les triant du signal le plus faible au moins faible et en affichant leur nom personnalisé (`DeviceMetadataStore`).
   - Génère des points d'attention factuels : VPN actif, signal téléphone faible, latence routeur élevée (`> 60 ms`), appareils actifs à signal faible, téléphone en `2,4 GHz` alors que le routeur diffuse en `5 GHz`.

---

## 10. Sécurité et confidentialité

| Domaine | Mesure implémentée |
|---|---|
| **Authentification routeur** | Challenge-response `SHA-256(token + password)` ; respect du verrouillage 180 s ; jamais de retransmission de credentials ZLT vers un serveur externe. |
| **Gestion des identifiants** | Mot de passe conservé uniquement en état local Compose le temps de la soumission puis effacé ; `sessionId` uniquement en mémoire dans `ZltRouterClient`. Seul le nom d'utilisateur est persisté (`SettingsStore`). |
| **Stockage sensible** | `android:allowBackup="false"` ; snapshots et métadonnées personnelles d'appareils dans `noBackupFilesDir`, isolés par contexte/routeur. |
| **Communications** | LAN routeur en HTTP (`usesCleartextTraffic="true"`, contrainte matérielle du ZLT) et sondes TCP locales vers la passerelle ; zéro appel Internet externe. |
| **Permissions Android** | Minimalistes : `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_LOCAL_NETWORK` (runtime Android 17+ uniquement, déclenchée sur geste utilisateur). Aucune permission de localisation. |
| **Routage réseau** | Sonde de latence locale épinglée sur le réseau Wi-Fi (`network.socketFactory` + `network::getAllByName`), zéro repli cellulaire. |
| **Erreurs, logs & télémétrie** | Messages d'exception fermés et sanitizés (aucun secret, token, mot de passe ou texte libre routeur exposé) ; zéro SDK analytics, zéro crash reporter tiers, zéro appel réseau sortant. |

---

## 11. Interface et expérience utilisateur actuelles

> *Cette section documente l'existant factuel sans entreprendre de refonte. Le dossier complet de passation est disponible dans [`docs/APP_REDESIGN_HANDOFF.md`](APP_REDESIGN_HANDOFF.md).*

### Écrans et navigation

- **5 écrans** gérés par `WifiAdminNavHost` (`Navigation Compose`) :
  1. `Route.Login` (`"login"`) — hors barre de navigation basse.
  2. `Route.Dashboard` (`"dashboard"`) — onglet 1 (*Tableau de bord*).
  3. `Route.Devices` (`"devices"`) — onglet 2 (*Appareils*).
  4. `Route.Settings` (`"settings"`) — onglet 3 (*Réglages*).
  5. `Route.Diagnostics` (`"diagnostics"`) — écran secondaire ouvert depuis Dashboard (bouton retour dans la `TopAppBar`, sans barre basse).
- **Garde de session globale** : `LaunchedEffect(routerState.connection, currentRoute)` dans `WifiAdminNavHost` renvoie immédiatement vers `Login` en cas d'expiration confirmée ou d'accès à un écran protégé sans session.

### États et composants réutilisables

- **États transverses (`ScreenContent`)** : premier chargement (`LoadingState`), erreur fatale sans données (`ErrorState` avec bouton « Réessayer »), bandeau de fraîcheur (`CachedDataBanner` avec 5 raisons hiérarchisées), état vide contextualisé (`EmptyState`).
- **Composants partagés (`ui/components/CommonComponents.kt`)** : `AppTopBar`, `StatCard`, `LoadingState`, `ErrorState`, `EmptyState`, `CachedDataBanner`, `DetailRow`, `ScreenContent`, `SectionHeader`, `SignalBars`, `InfoNoticeCard`.
- **Thème (`ui/theme/`)** : Material 3 Light & Dark personnalisés (`dynamicColor = false` pour préserver les contrastes validés des badges de présence), grille de tokens 4 dp (`WifiDims`).

---

## 12. Tests et assurance qualité

### Inventaire des suites automatisées

| Couche | Emplacement | Contenu vérifié | Exécution |
|---|---|---|---|
| **Tests unitaires `:router-core`** | `router-core/src/test/` (15 fichiers) | Protocole ZLT, login/cooldown, renouvellement session, fusion appareils, `payloadAbsent`, redirections OkHttp, clients lecture seule Wi-Fi & pare-feu MAC. | `./gradlew :router-core:test --offline` |
| **Tests unitaires `:poc-cli`** | `poc-cli/src/test/` (8 fichiers) | Allowlist CLI, `CommandJournal`, renderers console/JSON/diagnostic anonymisé, filtres MAC. | `./gradlew :poc-cli:test --offline` |
| **Tests unitaires `:app`** | `app/src/test/` (44 fichiers) | `RouterRepository`, `RefreshCoordinator`, `ReadCoordinator`, `SnapshotStore`, `DeviceMetadataStore`, `RouterAddressResolver`, `NetworkMonitor`, `LocalNetworkPermission`, `LoginViewModel`, `DashboardViewModel`, `DevicesViewModel`, `SettingsViewModel`, `NetworkDiagnosticsViewModel`, `NetworkHealthAnalyzer`, `TcpRouterLatencyProber`, `WifiLinkInfoProvider`, sécurité, non-régression Missions 08–19. | `./gradlew :app:testDebugUnitTest --offline` |
| **Tests instrumentés Android** | `app/src/androidTest/` (12 fichiers) | Navigation, expiration session, rafraîchissement manuel/polling, changement réseau, permission locale, liste appareils, préférences, accessibilité. | Appareil physique / émulateur Android |
| **Scénarios faux routeur Python** | `tools/fake_router_scenarios.py`, `tools/fake_router_expiry_scenarios.py` | Scénarios end-to-end contre faux routeur HTTP `127.0.0.1` (pare-feu, réponses malformées, expiration session). | CI (`router-scenarios`) & local |

### Validations physiques réalisées

- **Missions 08 à 12** : validation sur appareil physique contre le routeur réel ZLT W304VA PRO (authentification, cache, expiration, renommage, UI).
- **Missions 14 à 16** : validation TLS locale, permissions Android 17 (`ACCESS_LOCAL_NETWORK`), VPN, premier benchmark réduit (`1 Mio` / `256 Kio`).
- **Mission 18** : validation réelle complète sur Pixel 7 Pro (Android 17, API 37) face à LibreSpeed `6.3.1` + Caddy `2.11.9` aux plafonds de production (`20 Mio` / `10 Mio` / `30 s`) + test instrumenté `SpeedTestHttpsPingInstrumentedTest` PASS.

### Ce qui reste hors périmètre des tests automatisés locaux

- Les tests instrumentés (`androidTest`) nécessitent un appareil Android ou un émulateur et ne sont pas exécutés sur le runner CI `ubuntu-latest`.
- Les serveurs LibreSpeed publics tiers ne sont pas testés en continu (hors périmètre de confidentialité et de stabilité CI).

---

## 13. Dépendances et contraintes externes

- **Firmware ZLT W304VA PRO / X17M (6.07.0, Airtel Niger)** : API propriétaire HTTP `/cgi-bin/http.cgi`, verrouillage 180 s sur échec de login, `LIMITED_ACCESS` sur `cmd 278`, réponse creuse sur `cmd 23`/`30`.
- **Android 17+ (API 37)** : nouvelle permission runtime `ACCESS_LOCAL_NETWORK` obligatoire pour ouvrir des sockets LAN lorsque `targetSdk >= 37`.
- **OkHttp 4.12.0** : requêtes synchrones sur `Dispatchers.IO` vers le routeur ZLT local.

---

## 14. Exigences et fonctionnalités hors périmètre

- **Refonte UI/UX globale** : reportée à une mission dédiée (voir [`docs/APP_REDESIGN_HANDOFF.md`](APP_REDESIGN_HANDOFF.md)).
- **Filtrage MAC Wi-Fi (`cmd 278`) et pare-feu (`cmd 23`) dans l'app Android** : bloqués par le firmware cible.
- **Administration en écriture du routeur** (modification SSID, mot de passe Wi-Fi, redémarrage, règles pare-feu) : non retenue pour cette version.
- **Stockage du mot de passe administrateur** (Keystore / biométrie) : délibérément non retenu (saisie par session).
- **Test de débit Internet (SpeedTest LibreSpeed)** : retiré par décision produit (v1.1.0) afin de maintenir l'application 100 % locale sans dépendance à un serveur distant ni coût d'hébergement.
- **Support de routeurs non-ZLT** : hors périmètre actuel (l'interface `RouterAdapter` prépare l'extensibilité sans autre implémentation).

---

## 15. Critères de clôture du développement fonctionnel

Le développement fonctionnel est considéré comme clôturé lorsque tous les critères suivants sont satisfaits :

1. La PRD complète (`docs/PRODUCT_REQUIREMENTS_DOCUMENT.md`) est rédigée et cohérente avec le code.
2. Toutes les fonctionnalités existantes sont inventoriées avec leur statut réel.
3. Toutes les exigences fonctionnelles (`FR-001` à `FR-022`) et non fonctionnelles (`NFR-001` à `NFR-015`) sont traçables.
4. Aucun défaut `P0` non résolu ne subsiste.
5. Aucun défaut `P1` non résolu ne subsiste.
6. Aucun défaut `P2` indispensable à l'utilisation normale ne subsiste.
7. Les limitations externes (firmware ZLT `6.07.0`) sont documentées honnêtement.
8. Tous les tests unitaires JVM (`:router-core`, `:poc-cli`, `:app`) et scénarios Python passent sans échec.
9. Les builds Debug (`assembleDebug`) et Release (`compileReleaseKotlin`) réussissent hors ligne.
10. La documentation technique (`README.md`, `docs/*`) est cohérente avec l'état final.
11. Le bilan de sécurité ne présente aucun risque bloquant.
12. Le document de préparation de la refonte (`docs/APP_REDESIGN_HANDOFF.md`) est disponible.

---

## 16. Matrice de traçabilité

| Exigence | Module | Fichier(s) principal(aux) | Test(s) de vérification | Statut |
|---|---|---|---|---|
| **FR-001** | `:app` | `RouterAddressResolver.kt`, `LoginViewModel.kt`, `LoginScreen.kt` | `RouterAddressResolverTest.kt`, `LoginViewModelTest.kt` | `IMPLEMENTED` |
| **FR-002** | `:router-core`, `:app` | `ZltRouterClient.kt`, `ZltRouterAdapter.kt`, `LoginViewModel.kt` | `ZltRouterClientTest.kt`, `LoginViewModelTest.kt`, `LoginMessageContractTest.kt` | `IMPLEMENTED` |
| **FR-003** | `:app` | `LoginScreen.kt`, `LoginViewModel.kt`, `WifiAdminNavHost.kt` | `LoginViewModelTest.kt`, `NavigationInstrumentedTest.kt` | `IMPLEMENTED` |
| **FR-004** | `:app` | `SettingsStore.kt`, `LoginViewModel.kt`, `WifiAdminViewModelFactory.kt` | `LoginViewModelTest.kt` | `IMPLEMENTED` |
| **FR-005** | `:router-core` | `ZltRouterClient.kt`, `RouterPayloadParser.kt`, `DeviceMerger.kt` | `DeviceMergerTest.kt`, `DevicePayloadPresenceTest.kt`, `ZltRouterClientTest.kt` | `IMPLEMENTED` |
| **FR-006** | `:router-core`, `:app` | `RouterPayloadParser.kt`, `DashboardViewModel.kt`, `DevicesViewModel.kt` | `DevicePayloadPresenceTest.kt`, `DevicesPayloadAbsenceTest.kt` | `IMPLEMENTED` |
| **FR-007** | `:app` | `DashboardScreen.kt`, `DashboardViewModel.kt`, `Presentation.kt` | `DashboardViewModelRefreshReuseTest.kt`, `CacheDisplayTest.kt`, `PresentationTest.kt` | `IMPLEMENTED` |
| **FR-008** | `:app` | `DevicesScreen.kt`, `DevicesViewModel.kt`, `DevicePresentation.kt`, `DeviceListPreferencesStore.kt` | `DevicesViewModelTest.kt`, `DeviceOrderingTest.kt`, `DeviceListPreferencesInstrumentedTest.kt` | `IMPLEMENTED` |
| **FR-009** | `:app` | `DeviceMetadataStore.kt`, `DeviceIdentity.kt`, `RouterRepository.kt`, `DevicesViewModel.kt` | `CustomNameViewModelTest.kt`, `DeviceMetadataStoreTest.kt`, `LastSeenPresentationTest.kt`, `Mission10BoundaryTest.kt` | `IMPLEMENTED` |
| **FR-010** | `:app` | `RefreshCoordinator.kt`, `ReadCoordinator.kt`, `RouterRepository.kt` | `RefreshCoordinatorTest.kt`, `ReadCoordinatorTest.kt`, `PollingCadenceInstrumentedTest.kt`, `ManualRefreshInstrumentedTest.kt` | `IMPLEMENTED` |
| **FR-011** | `:router-core`, `:app` | `ZltRouterClient.kt`, `RouterRepository.kt`, `SessionNavigation.kt`, `WifiAdminNavHost.kt` | `ZltRouterClientRenewalTest.kt`, `SessionExpiryFlowTest.kt`, `SessionNavigationTest.kt`, `SessionExpiryInstrumentedTest.kt`, `fake_router_expiry_scenarios.py` | `IMPLEMENTED` |
| **FR-012** | `:app` | `SnapshotStore.kt`, `RouterRepository.kt` | `SnapshotStoreTest.kt`, `CacheDisplayTest.kt`, `SnapshotStoreInstrumentedTest.kt` | `IMPLEMENTED` |
| **FR-013** | `:app` | `AndroidNetworkMonitor.kt`, `NetworkAssessment.kt`, `RouterRepository.kt` | `NetworkChangeTest.kt`, `NetworkObservationTest.kt`, `NetworkChangeInstrumentedTest.kt`, `Mission09BoundaryTest.kt` | `IMPLEMENTED` |
| **FR-014** | `:app` | `LocalNetworkPermission.kt`, `AndroidLocalNetworkPermissionGateway.kt`, `MainActivity.kt`, `RouterRepository.kt`, `RouterLatencyProber.kt` | `LocalNetworkPermissionTest.kt`, `LoginPermissionGateTest.kt`, `RouterLatencyProberTest.kt`, `LocalNetworkPermissionInstrumentedTest.kt` | `IMPLEMENTED` |
| **FR-015** | `:app` | `NetworkDiagnostics.kt`, `LoginScreen.kt`, `DashboardScreen.kt`, `DevicesScreen.kt`, `NetworkDiagnosticsScreen.kt` | `NetworkDiagnosticsTest.kt`, `LoginVpnHintContractTest.kt`, `NetworkHealthAnalyzerTest.kt` | `IMPLEMENTED` |
| **FR-016** | `:app` | `SettingsScreen.kt`, `SettingsViewModel.kt`, `SettingsStore.kt` | `SettingsViewModelTest.kt`, `NavigationInstrumentedTest.kt`, `Mission11ModernizationTest.kt` | `IMPLEMENTED` |
| **FR-017** | `:app` | `WifiLinkInfoProvider.kt`, `NetworkDiagnosticsViewModel.kt`, `NetworkDiagnosticsScreen.kt` | `WifiStandardLabelTest.kt`, `NetworkDiagnosticsViewModelTest.kt` | `IMPLEMENTED` |
| **FR-018** | `:app` | `RouterLatencyProber.kt`, `AndroidWifiNetworkRouteProvider.kt`, `NetworkDiagnosticsViewModel.kt` | `RouterLatencyProberTest.kt`, `NetworkDiagnosticsViewModelTest.kt` | `IMPLEMENTED` |
| **FR-019** | `:app` | `NetworkHealthAnalyzer.kt`, `NetworkDiagnosticsPresentation.kt`, `NetworkDiagnosticsScreen.kt` | `NetworkHealthAnalyzerTest.kt`, `NetworkDiagnosticsViewModelTest.kt` | `IMPLEMENTED` |
| **FR-020** | `:app` | `NetworkDiagnosticsViewModel.kt`, `SessionNavigation.kt` | `NetworkDiagnosticsViewModelTest.kt`, `SessionNavigationTest.kt` | `IMPLEMENTED` |
| **FR-021** | `:router-core`, `:app` | `ZltRouterClient.kt`, `DashboardScreen.kt`, `SettingsScreen.kt` | `WifiFilterReadOnlyBoundaryTest.kt`, `FirewallMacFilterClientTest.kt`, `Mission11BoundaryTest.kt` | `IMPLEMENTED` |
| **FR-022** | `:poc-cli` | `Main.kt`, `CommandJournal.kt`, `*Renderer.kt` | `CliAllowlistTest.kt`, `CommandJournalTest.kt`, `DiagnosticRendererTest.kt`, `RendererTest.kt`, `fake_router_scenarios.py` | `IMPLEMENTED` |
| **NFR-001..015** | Tous | `AndroidManifest.xml`, `app/build.gradle.kts`, `AndroidWifiNetworkRouteProvider.kt`, `WifiAdminApplication.kt` | `RouterLatencyProberTest.kt`, `Mission09BoundaryTest.kt`, `Mission10BoundaryTest.kt`, `AccessibilityPresentationTest.kt`, `DeviceAccessibilityInstrumentedTest.kt`, builds Debug & Release | `IMPLEMENTED` |
