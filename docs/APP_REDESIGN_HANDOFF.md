# Passation pour la future refonte UI/UX — WiFi Admin

> **Statut** : Document de cadrage préparatoire (Mission 19).  
> **Important** : Aucune refonte visuelle, aucune modification de palette, de typographie, d'icône, d'espacement ou de disposition n'a été entreprise dans cette mission. Ce document sert de base factuelle exhaustive pour la prochaine mission dédiée à la refonte globale.

---

## 1. Inventaire des écrans actuels

| Route (`WifiAdminNavHost.kt`) | Composable principal | ViewModel | Barre basse | Rôle |
|---|---|---|---|---|
| `Route.Login` (`"login"`) | `LoginScreen` (`ui/login/LoginScreen.kt`) | `LoginViewModel` | Non | Authentification locale au routeur ZLT, détection auto de passerelle, bandeau permission Android 17+, indice VPN. |
| `Route.Dashboard` (`"dashboard"`) | `DashboardScreen` (`ui/dashboard/DashboardScreen.kt`) | `DashboardViewModel` | Oui (onglet 1) | Synthèse des appareils (total, actifs, filaires, autres, 2,4 GHz, 5 GHz), fraîcheur, accès rapide Appareils et SpeedTest, note firmware repliable. |
| `Route.Devices` (`"devices"`) | `DevicesScreen` (`ui/devices/DevicesScreen.kt`) | `DevicesViewModel` | Oui (onglet 2) | Liste groupée (*Actifs* / *Filaires* / *Vus précédemment*), recherche locale, filtres par bande, tri, feuille de détail (`ModalBottomSheet`), dialogue de renommage local (`AlertDialog`). |
| `Route.Settings` (`"settings"`) | `SettingsScreen` (`ui/settings/SettingsScreen.kt`) | `SettingsViewModel` | Oui (onglet 3) | Nom d'utilisateur administrateur persistant, déconnexion avec confirmation, informations techniques, notice filtrage MAC. |
| `Route.SpeedTest` (`"speedtest"`) | `SpeedTestScreen` (`ui/speedtest/SpeedTestScreen.kt`) | `SpeedTestViewModel` | Non (bouton retour `TopAppBar`) | Mesure manuelle LibreSpeed (latence/jitter, DL, UL), liaison Wi-Fi locale séparée, consentement initial, historique récent, annulation. |

---

## 2. Navigation actuelle et parcours utilisateur

```mermaid
flowchart TD
    L[LoginScreen] -->|LoginResult.Success| D[DashboardScreen]
    D <-->|BottomBar| DEV[DevicesScreen]
    D <-->|BottomBar| S[SettingsScreen]
    DEV <-->|BottomBar| S
    D -->|onSeeActives| DEV
    D -->|onOpenSpeedTest| ST[SpeedTestScreen]
    ST -->|onBack| D
    S -->|Déconnexion confirmée| L
    D -.->|SessionExpired / garde globale| L
    DEV -.->|SessionExpired / garde globale| L
    S -.->|SessionExpired / garde globale| L
    ST -.->|SessionExpired / garde globale| L
```

### Parcours critiques à préserver intégralement
1. **Connexion initiale** : détection passerelle → pré-remplissage `username` depuis `SettingsStore` → saisie mot de passe → connexion → vidage du mot de passe → ouverture Dashboard (restauration éventuelle du cache puis rafraîchissement).
2. **Expiration de session** : redirection automatique vers `Login` avec `popUpTo(graph.id) { inclusive = true }`, affichage immédiat dès la première frame du message fixe `EXPIRY_MESSAGE` (« Votre session a expiré. Reconnectez-vous pour continuer. »), et purge synchrone des listes d'appareils dans `DashboardViewModel` et `DevicesViewModel`.
3. **Gestion permission `ACCESS_LOCAL_NETWORK` (Android 17+)** : aucune demande automatique au lancement ; demande exclusivement sur geste utilisateur ; détection de révocation dans `MainActivity.onResume()` ; retour vers les réglages système lorsque `PermanentlyRefused`.
4. **SpeedTest** : accès depuis Dashboard → vérification Wi-Fi / permission → dialogue de consentement si premier lancement → mesure manuelle avec possibilité d'annulation → sauvegarde automatique dans l'historique → annulation automatique si l'utilisateur quitte l'écran (`onCleared`).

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

### Helpers de présentation (`ui/components/Presentation.kt`, `ui/devices/DevicePresentation.kt`, `ui/speedtest/SpeedTestPresentation.kt`)
- Formatage de dates (`formatSnapshotDate`, `formatLastSeen`), libellés/couleurs de présence (`ACTIVE`, `CABLED`, `STALE`, `UNKNOWN` + variante cache gris neutre `#616161`), messages d'état vide (6 cas distincts), messages d'erreurs routeur et SpeedTest.

---

## 4. Incohérences visuelles et dette technique UI identifiées

1. **Composants `TopAppBar` hétérogènes** : `DashboardScreen` et `DevicesScreen` utilisent `AppTopBar`, tandis que `SettingsScreen` et `SpeedTestScreen` utilisent directement Material 3 `TopAppBar` sans harmonisation de style/sous-titre.
2. **Indicateur de rafraîchissement asynchrone sur `DevicesScreen`** : `DevicesScreen` passe `isRefreshing = false` en dur à `AppTopBar` (et s'appuie uniquement sur `isLoadingWithData`), alors que `DashboardScreen` gère distinctement `isRefreshing` et `isLoading`.
3. **API Compose dépréciée** : `SpeedTestScreen.kt` (ligne 579) utilise `ClickableText`, déprécié dans Material 3 / Compose récent au profit de `Text` avec `LinkAnnotation`.
4. **Identité visuelle de marque non encore intégrée** : le dossier `assets/` (26 fichiers graphiques de marque non suivis) n'est pas encore intégré dans l'UI (l'écran Login affiche actuellement l'icône générique `Icons.Default.Router`).
5. **Densité verticale sur `DashboardScreen` et `SpeedTestScreen`** : empilement de cartes `LazyColumn` qui nécessite un défilement sur petits écrans avant de voir certaines informations secondaires (ex. historique ou détails de liaison Wi-Fi).
6. **Jauge SpeedTest minimaliste** : jauge `Canvas` basique sans courbe de progression temporelle ni comparaison visuelle directe avec l'historique des 20 mesures pourtant stockées dans `SpeedTestHistoryStore` (seule la dernière mesure `previousResult` est affichée aujourd'hui).

---

## 5. Problèmes ergonomiques relevés

- **Historique SpeedTest sous-exploité** : jusqu'à 20 mesures sont persistées et dédupliquées dans `SpeedTestPreferencesStore`, mais l'UI n'affiche qu'une seule ligne (`previousResult?.historyLine()`) et ne propose pas de bouton pour consulter la liste complète ni pour effacer l'historique (`clearHistory()` existe déjà dans le store).
- **Bouton « Effacer » sur la recherche / filtres actifs** : lorsqu'un filtre ou une recherche donne 0 résultat, le parcours de réinitialisation gagnerait à être encore plus direct visuellement.
- **Découvrabilité du SpeedTest** : le SpeedTest n'est accessible que depuis une carte dans le Dashboard (absent de la barre basse), ce qui est cohérent avec son rôle d'outil ponctuel mais à arbitrer lors de la refonte.
- **Saisie du mot de passe** : aucune touche IME `Done` ne déclenche directement la connexion depuis le champ mot de passe (l'utilisateur doit appuyer sur le bouton « Se connecter »).

---

## 6. États UI obligatoires à conserver (contrats)

Toute refonte **doit** préserver sans perte sémantique les états suivants :

- **Login** : `hostWasDetected` (détecté vs repli `192.168.1.1`), `isConnecting`, `InvalidCredentials`, `NetworkError`, `Timeout`, `UnexpectedResponse`, `LocalNetworkPermissionDenied`, `SessionExpired` (message fixe `EXPIRY_MESSAGE`), `Cooldown(retryAfterSeconds)`, avertissement VPN.
- **Dashboard & Devices** : `isFirstLoad`, `isFatalError`, `hasStaleData` avec priorité stricte `PERMISSION_DENIED` > `NETWORK_CHANGED` > `CACHE` > `INCOMPLETE_REPLY` > `SYNC_FAILED`, badges de présence gris neutre en mode cache (`cachedLabel`, `cachedBadgeColor`), distinction explicite `payloadAbsent` vs liste vide.
- **Devices** : 6 états vides (`NO_REPLY`, `NO_DEVICE_CACHED`, `NO_DEVICE`, `NO_MATCH_QUERY`, `NO_MATCH_FILTER`, `NO_MATCH_BOTH`), cohabitation obligatoire du nom personnalisé **et** du nom routeur d'origine, refus explicite de renommage si l'appareil n'a pas de MAC canonique.
- **SpeedTest** : séparation visuelle stricte entre **liaison Wi-Fi locale** et **débit Internet**, état `Disabled` honnête en Release, consentement explicite affichant les plafonds réels (`caps`), distinction visuelle entre résultat **stabilisé** (`isStabilised() == true`) et résultat **plafonné** (`VOLUME_CAP` / mesure plancher), affichage du jitter et de la latence médiane, état `Cancelled` distinct d'une erreur `Failed`.

---

## 7. Contraintes techniques de l'interface

- **Tests instrumentés et `testTag` existants** : 14 fichiers `androidTest` ciblent des `testTag` et textes précis (`login_username_field`, `settings_save_button`, `settings_disconnect_button`, `speedtest_list`, etc.). Tout changement de tag ou de libellé testé doit être synchronisé avec ces tests.
- **Accessibilité** : conserver `TouchMin = 48.dp`, `liveRegion = LiveRegionMode.Assertive` / `Polite` sur les bandeaux critiques, descriptions sémantiques (`statCardDescription`, `signalQualityLabel`) et respect de `rememberAnimationEnabled()`.
- **Cycle de vie** : conserver `LifecycleStartEffect` sur Dashboard et Devices pour démarrer/arrêter l'unique `RefreshCoordinator` (jamais de polling en arrière-plan).
- **Sécurité UI** : le mot de passe reste exclusivement dans l'état local Compose de `LoginScreen` (jamais dans `LoginUiState`, jamais persisté) ; aucune URL complète ni IP publique dans les bandeaux SpeedTest (nom d'hôte uniquement).

---

## 8. Fonctionnalités qui ne doivent pas être cassées

1. Lecture seule stricte vis-à-vis du routeur ZLT et transparence sur l'indisponibilité du filtrage MAC (`cmd 278` / `cmd 23`).
2. Garde de navigation globale sur expiration de session (`WifiAdminNavHost` + purge ViewModels).
3. Gate synchrone `ACCESS_LOCAL_NETWORK` (Android 17+) sans demande automatique au démarrage.
4. Déduplication single-flight des lectures routeur et respect du cooldown 180 s.
5. Routage Wi-Fi exclusif, plafonds `20 Mio` / `10 Mio` / `30 s`, consentement et persistance d'historique du SpeedTest.

---

## 9. Recommandations pour la future refonte

1. **Intégrer les assets de marque** (`assets/wifi-admin-assets-developpement/`) proprement dans `app/src/main/res/` (icône adaptative, splash screen, branding Login) dans une PR dédiée.
2. **Harmoniser les composants** : unifier les `TopAppBar`, remplacer `ClickableText` par `LinkAnnotation`, et exposer `isRefreshing` sur `DevicesScreen` comme sur `DashboardScreen`.
3. **Valoriser l'historique SpeedTest** : ajouter une section ou feuille d'historique des 20 dernières mesures + action « Effacer l'historique » (le store `SpeedTestPreferencesStore.clearHistory()` est déjà prêt).
4. **Conserver l'architecture MVVM / StateFlow** : ne toucher qu'à la couche `app/src/main/java/dev/wifiadmin/app/ui/` et `res/`, sans modifier `:router-core` ni les repositories.

---

## 10. Points nécessitant une décision produit avant la refonte

| # | Question produit à arbitrer | Options |
|---|---|---|
| 1 | **Place du SpeedTest dans la navigation** | Garder l'accès depuis le Dashboard (outil secondaire) ou en faire un 4e onglet de la barre basse ? |
| 2 | **Thème dynamique Material You (`dynamicColor`)** | Conserver la palette de marque fixe (`dynamicColor = false`, contrastes garantis) ou proposer une option dans Réglages ? |
| 3 | **Affichage de l'historique SpeedTest** | Afficher les 20 mesures dans un sous-écran/accordéon avec bouton « Effacer l'historique », ou limiter à un résumé des 3–5 dernières mesures ? |
| 4 | **Action IME sur Login** | Autoriser la soumission du formulaire directement depuis la touche « Terminé » du clavier sur le champ mot de passe ? |
| 5 | **Stratégie de distribution SpeedTest en Release** | Maintenir le moteur désactivé par défaut en Release, ou héberger ultérieurement une instance LibreSpeed dédiée ? |
