# Architecture UI/UX & Conception des Écrans — Refonte Glassmorphism

> **Version** : 2.0 (Refonte Glassmorphism)  
> **Mode Impeccable** : `Operate` (outil d'administration réseau Android natif Material 3)  
> **Plateforme** : Android (`minSdk = 26`, `targetSdk = 37`, Jetpack Compose + Material 3)

---

## 1. Contrat de Direction (Direction Contract)

- **THESIS** : Faire de WiFi Admin un tableau de bord réseau domestique en verre dépoli calme et lisible, refusant les cartes opaques génériques empilées et les thèmes néon-cyberpunk illisibles, où chaque couche translucide reflète une hiérarchie d'information réelle (fond atmosphérique → panneaux de contenu → surfaces interactives flottantes).
- **OWN-WORLD** : Fond atmosphérique bleu-nuit profond (Dark) ou nacre-glacier lumineux (Light) traversé par deux halos radiaux doux, panneaux vitrés à bordure lumineuse 1 dp (`GlassSurface`), barre de navigation flottante en pilule translucide (`GlassFloatingNavBar`), chiffres tabulaires `tnum` pour les métriques réseau (dBm, ms, IP, compteurs) et badges sémantiques contrastés ≥ 4,5:1.
- **STORY** : Dès l'ouverture, l'administrateur voit l'état de son réseau ZLT, accède en un geste aux 4 espaces (*Accueil*, *Appareils*, *Diagnostic*, *Réglages*), repère immédiatement les appareils faibles ou en cache, et mesure la latence locale de son routeur sans quitter l'application.
- **FIRST VIEWPORT** : Sur *Accueil*, en-tête épuré avec fraîcheur unique, carte Hero vitrée teintée affichant le compteur d'appareils actifs + statut temps réel/cache + accès rapide, suivie des 3 métriques compactes (*Actifs*, *Filaires*, *Vus précéd.*) et de la répartition 2,4 / 5 GHz, avec la barre flottante en pilule ancrée au-dessus de la barre gestuelle Android.
- **FORM** : `seed: none (pinned)` — "Android Glassmorphism moderne, surfaces translucides, effets de verre dépoli, dégradés subtils, bordures fines, coins arrondis cohérents, natif Android Material 3, thèmes clair et sombre" + 4 références visuelles utilisateur (Orbi, glassmorphism clair, SwiftNet dark, roomOS floating glass).
- **FINISH** : `"unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance"`.

---

## 2. Nouvelle Architecture de Navigation (4 onglets)

```mermaid
flowchart TD
    L["LoginScreen (hors barre)"] -->|LoginResult.Success| D["Accueil (dashboard)"]
    subgraph Shell["Navigation principale adaptative (Pill flottante < 600dp / Rail >= 600dp)"]
        D <--> DEV["Appareils (devices)"]
        D <--> DIAG["Diagnostic (diagnostics)"]
        D <--> S["Réglages (settings)"]
        DEV <--> DIAG
        DEV <--> S
        DIAG <--> S
    end
    D -->|Voir les appareils / clic stat| DEV
    D -->|Ouvrir le diagnostic| DIAG
    DIAG -->|Clic appareil faible| DEV
    S -->|Déconnexion confirmée| L
    Shell -.->|ConnectionState.SessionExpired| L
```

### Justifications clés
1. **Promotion de *Diagnostic* en 4e onglet principal** : élimine le scroll jusqu'au bas du Dashboard (passe de 2–3 gestes à **1 geste** depuis n'importe quel onglet), aligne l'ergonomie sur les 4 missions réelles de l'app (*Observer*, *Identifier*, *Diagnostiquer*, *Configurer*).
2. **Suppression du double `Scaffold` imbriqué** : un conteneur racine unique (`GlassBackdrop` + zone de contenu + `GlassFloatingNavBar` en bas sur compact / `GlassNavigationRail` à gauche sur ≥ 600 dp) gère proprement `statusBarsPadding()`, `navigationBarsPadding()` et `imePadding()`. Les listes défilent avec un `contentPadding` bas adapté sous la barre flottante en verre.
3. **Correction des parcours cassés** :
   - « Voir les X actifs » sur *Accueil* remet le filtre à `ALL` si nécessaire avant d'ouvrir *Appareils*.
   - Un clic sur un appareil à signal faible dans *Diagnostic* ouvre *Appareils* en pré-remplissant la recherche sur son nom/adresse pour l'inspecter immédiatement.
   - `ImeAction.Done` soumet le formulaire sur *Login* et enregistre le nom d'utilisateur sur *Réglages*.

---

## 3. Conception détaillée des 5 écrans

### Écran 1 — Connexion (`Route.Login`)
- **Objectif** : authentifier localement l'administrateur sur le routeur ZLT sans friction et avec transparence sécurité.
- **Informations prioritaires** : identité WiFi Admin, passerelle détectée (`192.168.1.1` ou IP auto-détectée) en pilule d'état, formulaire (identifiant pré-rempli + mot de passe masquable), bouton d'action principal.
- **Actions** : « Se connecter » (bouton + touche `Done`), afficher/masquer mot de passe, autoriser `ACCESS_LOCAL_NETWORK` (uniquement si requis/refusé), « Réessayer » sur indice VPN (désactivé si mot de passe vide).
- **Structure visuelle** : centré verticalement avec scroll + `imePadding()`, emblème Wi-Fi vitré subtil en tête, unique carte `GlassSurface(Elevated)` pour le formulaire, note locale discrète unique (suppression du doublon).
- **États** : `isConnecting` (indicateur dans le bouton, champs figés), `SessionExpired` (bandeau `Assertive` dès la 1re frame avec `EXPIRY_MESSAGE`), `InvalidCredentials` / `NetworkError` / `Timeout` / `UnexpectedResponse` / `Cooldown(retryAfterSeconds)` / `LocalNetworkPermissionDenied`, bandeau VPN conditionnel (`Timeout`/`NetworkError` + `isVpnPresent()`).

### Écran 2 — Accueil (`Route.Dashboard`)
- **Objectif** : vue synthétique instantanée de l'état du réseau domestique.
- **Informations prioritaires** : nombre d'appareils actifs (Hero teinté), fraîcheur unique dans la barre supérieure (suppression de la triple répétition), compteurs *Actifs* / *Filaires* / *Vus précédemment*, répartition 2,4 GHz / 5 GHz avec barres proportionnelles visuelles, raccourci Diagnostic Wi-Fi.
- **Actions** : actualiser manuellement (`GlassTopBar`), ouvrir *Appareils* (CTA Hero), ouvrir *Diagnostic*, déplier la notice transparente sur les limites du firmware.
- **États** : `isFirstLoad` (`GlassLoadingState`), `isFatalError` (`GlassErrorState` + Réessayer), `hasStaleData` (`CachedDataBanner` unifié avec actions permission), bandeau VPN dépliable (correction du bouton inerte), mode cache (badges gris neutre).

### Écran 3 — Appareils (`Route.Devices`)
- **Objectif** : retrouver, filtrer, inspecter et renommer localement n'importe quel appareil du réseau.
- **Informations prioritaires** : champ recherche vitré, chips de filtre (`Tous`, `2,4 GHz`, `5 GHz`, `Filaire`), menu de tri (avec vraie icône `Icons.AutoMirrored.Filled.Sort`), liste groupée (*Actifs* / *Filaires* / *Vus précédemment*).
- **Actions** : recherche locale instantanée, filtre bande, tri, tap sur carte → `DeviceDetailSheet` (réactive au `StateFlow` pour se mettre à jour immédiatement après renommage ou suppression de surnom), renommer localement (`RenameDeviceDialog`, bouton masqué/désactivé si `row.key == null`), effacer filtres/recherche directement depuis l'état vide.
- **Structure visuelle** : recherche + filtres intégrés proprement avec padding adaptatif ; cartes appareils `GlassSurface(Standard)` affichant nom principal (surnom ou nom routeur), sous-titre `"Router : <nom>"` si surnom présent, IP en chiffres tabulaires, bande, badge présence contrasté, indicateur de signal `SignalBars` + RSSI sans triple annonce TalkBack.
- **États** : `isFirstLoad`, `isFatalError`, `isRefreshing` (désormais animé dans `GlassTopBar`), `hasStaleData`, 6 états vides (`DeviceEmptyReason`) avec bouton de réinitialisation lorsque filtré, mode cache.

### Écran 4 — Diagnostic Wi-Fi & Santé (`Route.Diagnostics`)
- **Objectif** : évaluer en 1 coup d'œil la qualité du Wi-Fi local du smartphone, mesurer la latence LAN vers le routeur et repérer les appareils mal couverts.
- **Informations prioritaires** :
  1. **Liaison Wi-Fi du téléphone** : jauge visuelle RSSI (`SignalGauge`), bande (2,4 / 5 / 6 GHz), norme (Wi-Fi 5/6/6E/7), débits PHY Rx/Tx en chiffres tabulaires, statut VPN/passerelle.
  2. **Latence locale vers le routeur** : carte dédiée avec bouton « Mesurer la latence » / « Annuler », anneau/indicateur de mesure, médiane, min/max, jitter et sondes réussies (`X/5`).
  3. **Santé & Appareils à signal faible (`< -75 dBm`)** : répartition 2,4 / 5 GHz, liste des appareils faibles (cliquables pour inspecter dans *Appareils*), et points d'attention (VPN, bande 2,4 GHz, latence).
- **États** : Wi-Fi indisponible, permission `ACCESS_LOCAL_NETWORK` refusée (bandeau unifié avec « Ouvrir les paramètres »), mesure en cours (`isProbingLatency`), annulée (`latencyCancelled`), erreurs typées (`RouterLatencyError`), aucun appareil faible (état de réussite clair).

### Écran 5 — Réglages (`Route.Settings`)
- **Objectif** : gérer le compte administrateur local, la session active et comprendre les caractéristiques techniques.
- **Informations prioritaires** : nom d'utilisateur administrateur (persistant, bouton « Enregistrer » actif uniquement si modifié, soumission `ImeAction.Done`), carte Session neutre (plus de rouge alarmant `errorContainer` sur toute la carte, bouton de déconnexion stylé sobrement avec confirmation `AlertDialog`), informations techniques (passerelle, protocole local, lecture seule, version), notice transparente filtrage MAC simplifiée sans jargon interne.

---

## 4. Animations & Mouvement (`Operate` mode)

- **Durées** : `180 ms` (sélection onglet, bascule chip, apparition bandeau) à `240 ms` (expansion notice, jauge RSSI) avec `FastOutSlowInEasing`.
- **Mouvement réduit** : toutes les animations passent par `rememberAnimationEnabled()` / `rememberFadeMillis()` — durée `0 ms` (coupe franche) lorsque `Settings.Global.ANIMATOR_DURATION_SCALE == 0`.
- **Zéro animation décorative gratuite** : pas de pulsation infinie inutile ni de séquence d'entrée bloquante au chargement d'écran.
