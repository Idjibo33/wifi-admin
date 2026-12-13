# Passation pour la future refonte UI/UX — WiFi Admin

> **Statut** : Document de cadrage préparatoire (Mission 19).  
> **Important** : Aucune refonte visuelle, aucune modification de palette, de typographie, d'icône, d'espacement ou de disposition n'a été entreprise dans cette mission. Ce document sert de base factuelle exhaustive pour la prochaine mission dédiée à la refonte globale.

---

## 1. Inventaire des écrans actuels

| Route (`WifiAdminNavHost.kt`) | Composable principal | ViewModel | Barre basse | Rôle |
|---|---|---|---|---|
| `Route.Login` (`"login"`) | `LoginScreen` (`ui/login/LoginScreen.kt`) | `LoginViewModel` | Non | Authentification locale au routeur ZLT, détection auto de passerelle, bandeau permission Android 17+, indice VPN. |
| `Route.Dashboard` (`"dashboard"`) | `DashboardScreen` (`ui/dashboard/DashboardScreen.kt`) | `DashboardViewModel` | Oui (onglet 1) | Synthèse des appareils (total, actifs, filaires, autres, 2,4 GHz, 5 GHz), fraîcheur, accès rapide Appareils et Diagnostic Wi-Fi, note firmware repliable. |
| `Route.Devices` (`"devices"`) | `DevicesScreen` (`ui/devices/DevicesScreen.kt`) | `DevicesViewModel` | Oui (onglet 2) | Liste groupée (*Actifs* / *Filaires* / *Vus précédemment*), recherche locale, filtres par bande, tri, feuille de détail (`ModalBottomSheet`), dialogue de renommage local (`AlertDialog`). |
| `Route.Settings` (`"settings"`) | `SettingsScreen` (`ui/settings/SettingsScreen.kt`) | `SettingsViewModel` | Oui (onglet 3) | Nom d'utilisateur administrateur persistant, déconnexion avec confirmation, informations techniques, notice filtrage MAC. |
| `Route.Diagnostics` (`"diagnostics"`) | `NetworkDiagnosticsScreen` (`ui/diagnostics/NetworkDiagnosticsScreen.kt`) | `NetworkDiagnosticsViewModel` | Non (bouton retour `TopAppBar`) | Diagnostic Wi-Fi & Santé locale : liaison Wi-Fi du téléphone (RSSI, bande, norme, débits PHY), latence locale vers le routeur (5 sondes TCP, médiane, jitter), répartition 2,4/5 GHz et appareils à signal faible (`< -75 dBm`). |

---

## 2. Navigation actuelle et parcours utilisateur

```mermaid
flowchart TD
    L[LoginScreen] -->|LoginResult.Success| D[DashboardScreen]
    D <-->|BottomBar| DEV[DevicesScreen]
    D <-->|BottomBar| S[SettingsScreen]
    DEV <-->|BottomBar| S
    D -->|onSeeActives| DEV
    D -->|onOpenDiagnostics| DIAG[NetworkDiagnosticsScreen]
    DIAG -->|onBack| D
    S -->|Déconnexion confirmée| L
    D -.->|SessionExpired / garde globale| L
    DEV -.->|SessionExpired / garde globale| L
    S -.->|SessionExpired / garde globale| L
    DIAG -.->|SessionExpired / garde globale| L
```

### Parcours critiques à préserver intégralement
1. **Connexion initiale** : détection passerelle → pré-remplissage `username` depuis `SettingsStore` → saisie mot de passe → connexion → vidage du mot de passe → ouverture Dashboard (restauration éventuelle du cache puis rafraîchissement).
2. **Expiration de session** : redirection automatique vers `Login` avec `popUpTo(graph.id) { inclusive = true }`, affichage immédiat dès la première frame du message fixe `EXPIRY_MESSAGE` (« Votre session a expiré. Reconnectez-vous pour continuer. »), et purge synchrone des listes d'appareils dans `DashboardViewModel` et `DevicesViewModel`.
3. **Gestion permission `ACCESS_LOCAL_NETWORK` (Android 17+)** : aucune demande automatique au lancement ; demande exclusivement sur geste utilisateur ; détection de révocation dans `MainActivity.onResume()` ; retour vers les réglages système lorsque `PermanentlyRefused`.
4. **Diagnostic Wi-Fi & Santé** : accès depuis Dashboard → affichage temps réel de la liaison Wi-Fi locale et des appareils à signal faible → mesure manuelle de latence TCP locale vers le routeur (5 sondes, routage Wi-Fi exclusif, gate `ACCESS_LOCAL_NETWORK`) avec possibilité d'annulation → annulation automatique sur perte Wi-Fi ou sortie d'écran (`onCleared`).

---

## 3. Composants réutilisables et système de design actuel

### Tokens (`ui/theme/Theme.kt`, `ui/theme/Dimens.kt`)
- **Grille d'espacement** : base `4 dp` (`Space1 = 4`, `Space2 = 8`, `Space3 = 12`, `Space4 = 16`, `Space6 = 24`, `Space8 = 32`).
- **Accessibilité** : `TouchMin = 48.dp`, `FieldMin = 56.dp`.
- **Palette** : Material 3 Light (`primary = #00629B`, `surface = #FCFCFF`, 5 niveaux `surfaceContainer*`) et Dark (`primary = #99CBFF`, `surface = #111416`). `dynamicColor = false` volontairement pour garantir les contrastes des badges de présence.
- **Typographie** : `AppTypography` personnalisée (`displayLarge` 36 sp → `labelSmall` 11 sp).

### Composants partagés (`ui/components/CommonComponents.kt`)
- `AppTopBar` : titre, sous-titre optionnel (horodatage + mode), indicateur de chargement/rafraîchissement, bouton refresh.
- `ScreenContent` : orchestrateur unique des états `isFirstLoad` → `LoadingState`, `isFatalError` → `ErrorState`, sinon contenu normal.
- `CachedDataBanner` : bandeau de fraîcheur couvrant les 5 raisons hiérarchisées (`PERMISSION_DENIED` > `NETWORK_CHANGED` > `CACHE` > `INCOMPLETE_REPLY` > `SYNC_FAILED`).
- `StatCard`, `DetailRow`, `SectionHeader`, `SignalBars`, `InfoNoticeCard`, `LoadingState`, `ErrorState`, `EmptyState`.

### Helpers de présentation (`ui/components/Presentation.kt`, `ui/devices/DevicePresentation.kt`, `ui/diagnostics/NetworkDiagnosticsPresentation.kt`)
- Formatage de dates (`formatSnapshotDate`, `formatLastSeen`), libellés/couleurs de présence (`ACTIVE`, `CABLED`, `STALE`, `UNKNOWN` + variante cache gris neutre `#616161`), messages d'état vide (6 cas distincts), messages d'erreurs routeur et libellés de santé Wi-Fi/latence locale.

---

## 4. Incohérences visuelles et dette technique UI identifiées

1. **Composants `TopAppBar` hétérogènes** : `DashboardScreen` et `DevicesScreen` utilisent `AppTopBar`, tandis que `SettingsScreen` et `NetworkDiagnosticsScreen` utilisent directement Material 3 `TopAppBar` sans harmonisation de style/sous-titre.
2. **Indicateur de rafraîchissement asynchrone sur `DevicesScreen`** : `DevicesScreen` passe `isRefreshing = false` en dur à `AppTopBar` (et s'appuie uniquement sur `isLoadingWithData`), alors que `DashboardScreen` gère distinctement `isRefreshing` et `isLoading`.
3. **Identité visuelle de marque non encore intégrée** : le dossier `assets/` (26 fichiers graphiques de marque non suivis) n'est pas encore intégré dans l'UI (l'écran Login affiche actuellement l'icône générique `Icons.Default.Router`).
4. **Densité verticale sur `DashboardScreen` et `NetworkDiagnosticsScreen`** : empilement de cartes `LazyColumn` qui nécessite un défilement sur petits écrans avant de voir certaines informations secondaires (ex. appareils à signal faible).

---

## 5. Problèmes ergonomiques relevés

- **Bouton « Effacer » sur la recherche / filtres actifs** : lorsqu'un filtre ou une recherche donne 0 résultat, le parcours de réinitialisation gagnerait à être encore plus direct visuellement.
- **Découvrabilité du Diagnostic Wi-Fi** : l'écran est accessible depuis une carte dans le Dashboard (absent de la barre basse), ce qui est cohérent avec son rôle d'outil secondaire mais à arbitrer lors de la refonte.
- **Saisie du mot de passe** : aucune touche IME `Done` ne déclenche directement la connexion depuis le champ mot de passe (l'utilisateur doit appuyer sur le bouton « Se connecter »).

---

## 6. États UI obligatoires à conserver (contrats)

Toute refonte **doit** préserver sans perte sémantique les états suivants :

- **Login** : `hostWasDetected` (détecté vs repli `192.168.1.1`), `isConnecting`, `InvalidCredentials`, `NetworkError`, `Timeout`, `UnexpectedResponse`, `LocalNetworkPermissionDenied`, `SessionExpired` (message fixe `EXPIRY_MESSAGE`), `Cooldown(retryAfterSeconds)`, avertissement VPN.
- **Dashboard & Devices** : `isFirstLoad`, `isFatalError`, `hasStaleData` avec priorité stricte `PERMISSION_DENIED` > `NETWORK_CHANGED` > `CACHE` > `INCOMPLETE_REPLY` > `SYNC_FAILED`, badges de présence gris neutre en mode cache (`cachedLabel`, `cachedBadgeColor`), distinction explicite `payloadAbsent` vs liste vide.
- **Devices** : 6 états vides (`NO_REPLY`, `NO_DEVICE_CACHED`, `NO_DEVICE`, `NO_MATCH_QUERY`, `NO_MATCH_FILTER`, `NO_MATCH_BOTH`), cohabitation obligatoire du nom personnalisé **et** du nom routeur d'origine, refus explicite de renommage si l'appareil n'a pas de MAC canonique.
- **Diagnostic Wi-Fi & Santé** : qualité de la liaison Wi-Fi du téléphone (RSSI, bande, norme, débits Rx/Tx avec distinction explicite estimation vs PHY), mesure de latence locale vers le routeur (médiane, min/max, jitter, sondes réussies, états `isProbingLatency`, `latencyCancelled`, erreurs typées), liste des appareils actifs à signal faible (`RSSI < -75 dBm`) avec nom personnalisé, et points d'attention (VPN, 2,4 vs 5 GHz, latence élevée).

---

## 7. Contraintes techniques de l'interface

- **Tests instrumentés et `testTag` existants** : 12 fichiers `androidTest` ciblent des `testTag` et textes précis (`login_username_field`, `settings_save_button`, `settings_disconnect_button`, `diagnostics_list`, `diagnostics_measure_latency`, etc.). Tout changement de tag ou de libellé testé doit être synchronisé avec ces tests.
- **Accessibilité** : conserver `TouchMin = 48.dp`, `liveRegion = LiveRegionMode.Assertive` / `Polite` sur les bandeaux critiques, descriptions sémantiques (`statCardDescription`, `signalQualityLabel`) et respect de `rememberAnimationEnabled()`.
- **Cycle de vie** : conserver `LifecycleStartEffect` sur Dashboard et Devices pour démarrer/arrêter l'unique `RefreshCoordinator` (jamais de polling en arrière-plan).
- **Sécurité UI** : le mot de passe reste exclusivement dans l'état local Compose de `LoginScreen` (jamais dans `LoginUiState`, jamais persisté) ; aucun serveur externe ni URL distante dans l'application.

---

## 8. Fonctionnalités qui ne doivent pas être cassées

1. Lecture seule stricte vis-à-vis du routeur ZLT et transparence sur l'indisponibilité du filtrage MAC (`cmd 278` / `cmd 23`).
2. Garde de navigation globale sur expiration de session (`WifiAdminNavHost` + purge ViewModels).
3. Gate synchrone `ACCESS_LOCAL_NETWORK` (Android 17+) sans demande automatique au démarrage.
4. Déduplication single-flight des lectures routeur et respect du cooldown 180 s.
5. Routage Wi-Fi exclusif, gate `ACCESS_LOCAL_NETWORK`, annulation propre et absence totale de serveur externe dans le module Diagnostic Wi-Fi & Santé.

---

## 9. Recommandations pour la future refonte

1. **Intégrer les assets de marque** (`assets/wifi-admin-assets-developpement/`) proprement dans `app/src/main/res/` (icône adaptative, splash screen, branding Login) dans une PR dédiée.
2. **Harmoniser les composants** : unifier les `TopAppBar` et exposer `isRefreshing` sur `DevicesScreen` comme sur `DashboardScreen`.
3. **Enrichir visuellement le Diagnostic Wi-Fi** : jauges visuelles RSSI / latence locale, filtre rapide vers les appareils faibles dans l'onglet Appareils.
4. **Conserver l'architecture MVVM / StateFlow** : ne toucher qu'à la couche `app/src/main/java/dev/wifiadmin/app/ui/` et `res/`, sans modifier `:router-core` ni les repositories.

---

## 10. Points nécessitant une décision produit avant la refonte

| # | Question produit à arbitrer | Options |
|---|---|---|
| 1 | **Place du Diagnostic Wi-Fi dans la navigation** | Garder l'accès depuis le Dashboard (outil secondaire) ou en faire un 4e onglet de la barre basse ? |
| 2 | **Thème dynamique Material You (`dynamicColor`)** | Conserver la palette de marque fixe (`dynamicColor = false`, contrastes garantis) ou proposer une option dans Réglages ? |
| 3 | **Action IME sur Login** | Autoriser la soumission du formulaire directement depuis la touche « Terminé » du clavier sur le champ mot de passe ? |
| 4 | **Lien direct vers l'appareil depuis Diagnostic** | Permettre de cliquer sur un appareil à signal faible dans le Diagnostic pour ouvrir directement sa fiche détail ? |
