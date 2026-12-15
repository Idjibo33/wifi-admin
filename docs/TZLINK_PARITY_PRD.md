# PRD — Parité Fonctionnelle TZLink (WiFi Admin v2.x)

---

## 1. Informations générales

| Champ | Valeur |
|---|---|
| **Produit** | WiFi Admin (`dev.wifiadmin.app`) |
| **Document** | PRD d'extension — Parité avec l'application officielle **TZLink** (`com.tozed.TZLink`) |
| **Version** | 1.1.0 |
| **Date** | 2026-12-13 |
| **Document parent** | [`PRODUCT_REQUIREMENTS_DOCUMENT.md`](PRODUCT_REQUIREMENTS_DOCUMENT.md) (v1.1.0, fonctionnalités `F-01` à `F-14`, exigences `FR-001` à `FR-022`, `NFR-001` à `NFR-015`) |
| **Routeur cible** | ZLT W304VA PRO (IDU) / ZLT X17M (interface) — firmware `6.07.0` — passerelle `192.168.1.1` |
| **Statut REA** | **Analysé via REA MCP + extraction APK `com.tozed.TZLink`** (SHA-256 `62c1c1182732d2b31889b4fb3587901a9f6c28f9f68063bd19e9be68563327f7`, Cordova + Vue.js avec source maps complètes `.js.map` — 338 fichiers sources récupérés) |
| **Décision produit** | **Validé pour Phase 1 (lecture seule) + Phase 2 (écritures encadrées : Wi-Fi, Reboot, Ping/Traceroute)** |

---

## 2. Résultats de l'analyse REA (Reverse Engineering Anything) sur `com.tozed.TZLink`

### Constats factuels (vérifiés sur l'APK extrait du téléphone)

1. **Architecture de TZLink** : `com.tozed.TZLink` est une application **Cordova + Vue.js** (`assets/www/cordova.js`, `assets/www/js/*.js`).
2. **Source maps embarquées** : l'APK distribué contient les fichiers `.js.map` complets, permettant une récupération exacte (sans approximation) des **338 fichiers sources** dont les 11 modules API (`src/api/*.js` et `src/api/tool/*.js`) et le routeur Vue (`src/router.js`).
3. **Protocole identique** : TZLink utilise exactement le même endpoint `POST http://<gateway>/cgi-bin/http.cgi` avec `cmd`, `method`, `sessionId`, `token` (`cmd 232` challenge login, `cmd 233` token CSRF d'écriture).
4. **Double validation** :
   - **Niveau A — Vérifié sur le firmware `6.07.0` (ZLT W304VA PRO / X17M)** : commandes confirmées à la fois dans `TZLink` et dans `reference-zlt` / tests terrain.
   - **Niveau B — Vérifié dans le code source de `TZLink` (à tester sur fw `6.07.0` compte `admin`)** : commandes `cmd N` exactes extraites de `TZLink`, mais dont l'accès sur ton firmware spécifique `6.07.0` (certains endpoints pouvant renvoyer `LIMITED_ACCESS` ou une réponse creuse comme `cmd 278` / `cmd 23`) devra être vérifié par sonde avant exposition UI.

---

## 3. Matrice comparative : TZLink / Protocole ZLT vs WiFi Admin actuel

### 3.1 Fonctionnalités déjà couvertes par WiFi Admin (`F-01` à `F-12`)

| Domaine | WiFi Admin actuel | Protocole ZLT utilisé | Écart / Notes |
|---|---|---|---|
| **Authentification & Session** | `F-01`, `F-02` (`IMPLEMENTED`) | `GET 232` (challenge + cooldown 180 s), `POST 100` (`SHA-256(token + password)`) | Parité atteinte. Gestion cooldown supérieure à l'interface web. |
| **Appareils connectés** | `F-03`, `F-04`, `F-05` (`IMPLEMENTED`) | `GET 223` (DHCP), `GET 224` (Wi-Fi 2,4 GHz), `GET 225` (Wi-Fi 5 GHz) | Parité atteinte + valeur ajoutée (renommage local persistant, cache, tri/filtre). |
| **Diagnostic Wi-Fi local** | `F-11` (`IMPLEMENTED`) | API Android `WifiInfo` + 5 sondes TCP vers passerelle | 100 % local (supérieur à TZLink sur la mesure locale sans serveur tiers). |
| **Résilience & Sécurité** | `F-06`..`F-10` (`IMPLEMENTED`) | Polling coordonné, `ACCESS_LOCAL_NETWORK` (API 37+), détection VPN, `noBackupFilesDir` | Socle solide à préserver lors de l'ajout des écritures. |

### 3.2 Fonctionnalités manquantes — Niveau A (Vérifiées par `reference-zlt` / protocole ZLT)

| ID | Fonctionnalité | Niveau | État WiFi Admin | Implémentation protocole ZLT (`POST /cgi-bin/http.cgi`) | Auth / Risques |
|---|---|---|---|---|---|
| **F-15** | **Débit WAN temps réel & consommation** | **A — Vérifié** | `MISSING` | `GET 18` (`rxBytes`, `txBytes` → delta/dt) + `GET 401` (`flow_dl`, `flow_ul`, `mon_total_flow`) | Lecture seule. `receiveSpeed`/`sentSpeed` de `cmd 401` sont vides sur fw `6.07.0` : utiliser obligatoirement le delta de `cmd 18`. |
| **F-16** | **État cellulaire 4G/5G & santé matérielle routeur** | **A — Vérifié** | `MISSING` | `GET 113` (`network_type_str`, `signal_lvl`, `board_type`, `idu_dev_type`) + `GET 1018` (`rsrp_5g`, `sinr_5g`, `rsrp_4g`, `sinr_4g`, `nr_cqi`, `lte_cqi`, `cpu_usage`, `temperature`, `memory`) | Lecture seule. **Attention** : `cmd 1018` pèse ~210 Ko → polling lent obligatoire (≥ 20–30 s). |
| **F-17** | **Configuration Wi-Fi 2,4 GHz & 5 GHz (lecture + édition)** | **A — Vérifié** | `MISSING` | `GET`/`POST 2` (2,4 GHz, `subcmd: 0`) et `GET`/`POST 211` (5 GHz, `subcmd: 0`) + token CSRF `GET 233`. Champs : `wifiOpen`, `broadcast`, `ssid` (**Base64**), `key`, `authenticationType`, `wifiSames`, `wifi24Channel`/`wifi5Channel`. | **Écriture**. Garde-fou critique : interdire de couper les 2 bandes simultanément (perte d'accès totale). Le sous-système Wi-Fi redémarre 5–10 s : confirmer par relecture. |
| **F-18** | **Redémarrage du routeur (Reboot)** | **A — Vérifié** | `MISSING` | `POST 6` avec `rebootType: 1` (`NORMAL_REBOOT`) | **Écriture**. Coupe le réseau 1–2 min. Confirmation modale obligatoire, **jamais de retry automatique**. |
| **F-19** | **Configuration DNS LAN / DHCP** | **A — Vérifié** | `MISSING` | `GET`/`POST 3` + `GET 233` (token) + garde `GET 80` (`network_mode == "7"`). Doit renvoyer l'objet LAN complet (`lanIp`, `netMask`, `dhcpServer`, `main_dns`, `vice_dns`, `ipBegin`, `ipEnd`, `expireTime`, champs IPv6) pour ne pas écraser le pool DHCP. | **Écriture**. Redémarre le serveur DHCP. Relecture de confirmation obligatoire. |
| **F-20** | **Contrôles réseau cellulaire (Données mobiles & Mode Avion)** | **A — Vérifié** | `MISSING` | Lecture : `GET 218`. Écriture : `POST 222` (`dialMode` + token `233`), `POST 226` (`flightMode` + token `233`). | **Écriture**. Peut couper l'accès Internet WAN (pas le LAN Wi-Fi). |
| **F-21** | **Diagnostic réseau depuis le routeur (Ping & Traceroute)** | **A — Vérifié** | `MISSING` | `POST 168` (`subcmd: 0` Ping, `subcmd: 2` Traceroute) + lecture flux `GET 204` (`url: "/tmp/tzwww/pingrt"` ou `"/tmp/tzwww/tracepathrt"`, `subcmd: 168`). | **Écriture légère** (lance un process sur le routeur). Arrêt explicite via `POST 168` (`pingTimes: 0` ou `stopped: "1"`). |
| **F-22** | **Verrouillage Cellule / Bande 4G-5G (lecture seule)** | **A — Vérifié** | `MISSING` | `GET 160` (Cell-Lock : PCI/FREQ 4G & 5G, bandes actives) + `GET 161` (Band-Lock bitmask). | Lecture seule recommandée sur fw `6.07.0` (l'écriture `POST 160/161` est signalée instable/restreinte ou nécessite `root`). |
| **F-13 / F-14** | **Filtrage MAC (Wi-Fi & Pare-feu)** | **A — Bloqué** | `BLOCKED` | `cmd 278` → `LIMITED_ACCESS` ; `cmd 23`/`30` → succès creux sans `datas` même depuis la web UI officielle. | **Hors périmètre** tant que le firmware `6.07.0` ne change pas. |

### 3.3 Fonctionnalités extraites de TZLink — Niveau B (Vérifiées dans l'APK TZLink, à valider sur fw `6.07.0`)

| ID | Fonctionnalité TZLink | Module source TZLink | Commandes `cmd N` exactes extraites | Notes / Risque fw `6.07.0` |
|---|---|---|---|---|
| **F-23** | **Partage Wi-Fi par QR Code** | Local (via `F-17`) | Aucun `cmd` supplémentaire (`WIFI:T:WPA;S:<ssid>;P:<key>;;`) | 100 % local, livrable dès Phase 1. |
| **F-24** | **Réseau Wi-Fi Invité / Multi-SSID & Canaux & WPS** | `tool/wifiApi.js`, `tool/channelApi.js` | Multi-SSID : `cmd 417` (`setMultiWifi`) ; Canaux : `cmd 230`/`231` (GET), `cmd 288`/`290` (POST) ; WPS : `cmd 490` (GET), `cmd 314` (POST) | Vérifier l'accès `admin` sur fw `6.07.0`. |
| **F-25** | **Gestion des SMS de la carte SIM** | `tool/sms.js` | `cmd 12`, `cmd 13`, `cmd 14`, `cmd 16` (`getSmsSetting`), `cmd 394` (`deleteSms`) | Très utile sur routeur 4G/5G ; vérifier accès `admin`. |
| **F-26** | **Contrôle parental & Limitation de débit par appareil** | `tool/firewallApi.js`, `deviceApi.js` | Contrôle parental : `cmd 383`/`385` (URL), `cmd 391` (horaires), `cmd 397`/`367` ; Limite débit : `cmd 382` / `cmd 309` | **Risque élevé de `LIMITED_ACCESS`** sur fw `6.07.0` (comme `cmd 25` et `cmd 23`). |
| **F-27** | **Gestion APN, Code PIN SIM, Quota Data, Mot de passe Admin, FOTA** | `tool/internetApi.js`, `commom.js` | APN : `cmd 248`, `163`, `444` ; PIN : `cmd 134`, `20000` ; Quota : `cmd 337`, `422` ; Mot de passe : `cmd 113`/`415` ; FOTA : `cmd 238`/`239`/`240`/`416`/`417`/`106` ; Mesh : `cmd 447`/`448` | FOTA et PIN à manipuler avec précaution ; à valider par sonde `poc-cli` avant UI. |

---

## 4. Décision architecturale majeure : levée contrôlée du mode « Lecture seule stricte »

Le PRD v1.1.0 (`NFR-003`) impose une allowlist strictement en lecture seule (`223, 224, 225, 23, 28, 30`). Pour atteindre la parité TZLink, ce principe doit évoluer vers une **sécurité d'écriture encadrée** :

1. **Séparation stricte Lecture / Écriture dans `:router-core`** :
   - Conserver l'allowlist de lecture (`READ_ALLOWLIST`) et introduire une allowlist d'écriture explicite (`WRITE_ALLOWLIST`) activée par phase.
   - **Zéro retry automatique sur les écritures** (`POST` métier) : un échec réseau sur une écriture ne doit **jamais** être rejoué automatiquement (règle déjà documentée dans `ROUTER_PROTOCOL.md` §2.5).
2. **Protocole d'écriture sécurisé** :
   - Acquisition systématique du jeton CSRF via `GET 233` juste avant tout `POST` d'écriture qui l'exige (`cmd 2`, `211`, `3`, `222`, `226`).
   - **Read-Modify-Write** obligatoire pour `cmd 2`, `cmd 211` et `cmd 3` (relire l'objet complet avant d'écrire pour ne jamais écraser un champ non édité).
   - **Confirmation par relecture** après écriture (polling court avec délai sur changement Wi-Fi/DHCP).
3. **Garde-fous UX** :
   - Dialogue de confirmation explicite avant toute action disruptive (Reboot, coupure d'une bande Wi-Fi, modification SSID/mot de passe, coupure données mobiles/mode avion).
   - Blocage côté client de la désactivation de la dernière bande Wi-Fi active.
4. **Gestion des privilèges (`admin` vs `root`)** :
   - Certaines écritures sur fw `6.07.0` peuvent renvoyer `LIMITED_ACCESS` avec le compte `admin` standard. L'app doit détecter `LIMITED_ACCESS` proprement, afficher un état « Non autorisé par ce compte/firmware » sans crasher ni corrompre la session.

---

## 5. Phasage proposé (Roadmap)

### Phase 1 — Télémétrie enrichie (100 % Lecture seule, zéro risque)
- **Contenu** : `F-15` (Débit WAN temps réel + consommation), `F-16` (Signal 4G/5G RSRP/SINR + CPU/Température/RAM routeur), `F-22` (Cell/Band Lock en lecture seule), lecture seule de `F-17` (affichage SSID, canal, état 2,4/5 GHz) + `F-23` (QR Code Wi-Fi local).
- **Avantage** : enrichit immédiatement le Tableau de bord et l'écran Diagnostic **sans lever `NFR-003`**.

### Phase 2 — Administration Wi-Fi & Actions essentielles (Écritures encadrées)
- **Contenu** : `F-17` (édition SSID, mot de passe, visibilité, on/off 2,4 & 5 GHz avec garde-fou anti-lockout), `F-18` (Reboot routeur), `F-21` (Ping & Traceroute depuis le routeur).
- **Prérequis** : validation utilisateur sur la levée contrôlée de `NFR-003` + tests sur routeur réel avec compte `admin`.

### Phase 3 — Réseau avancé & Contrôles cellulaires
- **Contenu** : `F-19` (DNS LAN/DHCP), `F-20` (Données mobiles & Mode Avion).

### Phase 4 — Parité TZLink complète (post-analyse REA)
- **Contenu** : `F-24` (Guest Wi-Fi), `F-25` (SMS), `F-26` (Contrôle parental), `F-27` (APN / mot de passe admin / FOTA) — **uniquement après décompilation REA de l'APK `com.tozed.TZLink`** et validation des `cmd N` sur firmware `6.07.0`.

---

## 6. Exigences additionnelles (FR / NFR)

| ID | Type | Exigence vérifiable | Phase |
|---|---|---|---|
| **FR-023** | Fonctionnelle | Afficher sur le Tableau de bord le débit WAN temps réel (DL/UL en Mbps, calculé par delta sur `cmd 18`) et la consommation (`cmd 401`), en ignorant les deltas négatifs (reboot/wrap). | Phase 1 |
| **FR-024** | Fonctionnelle | Afficher l'état cellulaire (4G/5G, opérateur, barres, RSRP, SINR) et matériel routeur (CPU, RAM, température) via `cmd 113` et `cmd 1018` (polling lent ≥ 20 s pour `cmd 1018`). | Phase 1 |
| **FR-025** | Fonctionnelle | Afficher la configuration Wi-Fi 2,4 GHz (`cmd 2`) et 5 GHz (`cmd 211`) avec décodage Base64 du SSID, et permettre le partage par QR Code généré localement. | Phase 1 |
| **FR-026** | Fonctionnelle | Permettre la modification des paramètres Wi-Fi 2,4/5 GHz (activation, SSID encodé Base64, mot de passe, diffusion) via Read-Modify-Write + token `cmd 233`, en empêchant la coupure simultanée des deux bandes. | Phase 2 |
| **FR-027** | Fonctionnelle | Permettre le redémarrage du routeur (`POST 6`, `rebootType: 1`) après confirmation explicite, avec état UI « Redémarrage en cours » et reprise automatique. | Phase 2 |
| **FR-028** | Fonctionnelle | Permettre l'exécution de Ping et Traceroute depuis le routeur (`cmd 168` + `cmd 204`) avec arrêt manuel et arrêt automatique à la fermeture de l'écran. | Phase 2 |
| **FR-029** | Fonctionnelle | Permettre la lecture et modification des serveurs DNS LAN (`cmd 3` + `cmd 233`) avec validation IPv4, garde `cmd 80` (`network_mode != "7"`), Read-Modify-Write complet et relecture de confirmation. | Phase 3 |
| **NFR-016** | Sécurité | Aucune commande d'écriture (`POST` métier) ne doit être rejouée automatiquement après une erreur réseau ou un timeout. | Phase 2 |
| **NFR-017** | Sécurité | Le mot de passe Wi-Fi (`key`) lu depuis `cmd 2`/`211` ne doit jamais être loggué, mis en cache sur disque (`SnapshotStore`), ni affiché en clair par défaut (masqué avec bouton « Afficher »). | Phase 1 |
| **NFR-018** | Performance | `cmd 1018` (~210 Ko) doit être isolé sur une cadence lente (≥ 20 s) et ne jamais bloquer le rafraîchissement rapide des appareils/débits. | Phase 1 |

---

## 7. Critères d'acceptation globaux

- Tous les tests JVM existants (`:router-core:test`, `:poc-cli:test`, `:app:testDebugUnitTest`) restent verts.
- Chaque nouvelle commande `cmd N` est couverte par des tests unitaires `MockWebServer` (succès, `NO_AUTH`, `LIMITED_ACCESS`, réponse creuse, échec réseau sans retry sur écriture).
- Aucune régression sur les règles de sécurité (`NFR-001` à `NFR-018`) : zéro secret sur disque, zéro appel serveur externe, respect de `ACCESS_LOCAL_NETWORK`.

---

## 8. Prochaines étapes immédiates

1. **Démarrer l'implémentation de la Phase 1 (100 % lecture seule)** dans `:router-core` et `:app` :
   - `F-15` (débit WAN temps réel `cmd 18` + consommation `cmd 401`)
   - `F-16` (signal 4G/5G + CPU/RAM/Température `cmd 113`/`1018`)
   - `F-17` lecture seule (SSID 2,4/5 GHz Base64, canal, état `cmd 2`/`211`) + `F-23` (QR Code Wi-Fi local)
   - `F-22` (Cell/Band Lock lecture seule `cmd 160`/`161`)
2. **Enchaîner avec la Phase 2 (écritures encadrées)** :
   - Allowlist d'écriture séparée + `GET 233` (CSRF) + zéro retry sur écriture (`NFR-016`)
   - `F-17` édition Wi-Fi 2,4/5 GHz (avec garde-fou anti-lockout), `F-18` Reboot (`POST 6`), `F-21` Ping/Traceroute (`cmd 168`/`204`).
3. **Valider sur le routeur réel les commandes Niveau B** (SMS `cmd 12/13/14/16/394`, Guest Wi-Fi `cmd 417`, Canaux `cmd 230/231`, Quota `cmd 337`) avant la Phase 4.
