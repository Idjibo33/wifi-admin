# Rapport d'Audit UI/UX — WiFi Admin (Pré-refonte)

> **Date** : 2026-12-12  
> **Branche auditée** : `feature/mission-19-finalization-prd` (`e9acb44`)  
> **Méthode** : 3 audits indépendants en parallèle (UI/UX & Navigation, Android/Jetpack Compose, Architecture & QA).

---

## 1. Inventaire fonctionnel et navigation existante

| Route | Écran | ViewModel | Onglet barre basse | Protégée |
|---|---|---|---|---|
| `login` | `LoginScreen` | `LoginViewModel` | Non | Non |
| `dashboard` | `DashboardScreen` | `DashboardViewModel` | Onglet 1 (*Tableau de bord*) | Oui |
| `devices` | `DevicesScreen` | `DevicesViewModel` | Onglet 2 (*Appareils*) | Oui |
| `settings` | `SettingsScreen` | `SettingsViewModel` | Onglet 3 (*Réglages*) | Oui |
| `diagnostics` | `NetworkDiagnosticsScreen` | `NetworkDiagnosticsViewModel` | Non (carte en bas de `Dashboard`) | Oui |

- **Module SpeedTest** : supprimé en Mission 19 (0 fichier dans `app/src/main`), remplacé par **Diagnostic Wi-Fi & Santé** (100 % local, zéro serveur externe).
- **Modales** : `DeviceDetailSheet` (`ModalBottomSheet`), `RenameDeviceDialog` (`AlertDialog`), confirmation de déconnexion (`AlertDialog`).

---

## 2. Problèmes ergonomiques et fonctionnels identifiés (à corriger)

| # | Sévérité | Écran / Fichier | Constat factuel |
|---|---|---|---|
| 1 | Haute | `DashboardScreen.kt`, `DevicesScreen.kt` | Bouton « Savoir plus » sur le bandeau VPN branché sur `onToggle = {}` (totalement inerte). |
| 2 | Haute | `DevicesScreen.kt` | `isRefreshing = false` passé en dur à `AppTopBar` : aucun retour visuel lors du rafraîchissement manuel quand des appareils sont déjà affichés. |
| 3 | Haute | `DevicesScreen.kt` | `DeviceDetailSheet` conserve une copie figée `selectedRow` : cliquer « Retirer le surnom » ne met pas à jour la feuille ouverte. |
| 4 | Moyenne | `DevicesScreen.kt` | Bouton « Trier : … » utilise `Icons.Default.Refresh` (identique au bouton Actualiser). |
| 5 | Moyenne | `DashboardScreen.kt` | CTA « Voir les X actifs » ouvre `Devices` sans réinitialiser ni ajuster le filtre persisté. |
| 6 | Moyenne | `LoginScreen.kt`, `SettingsScreen.kt` | `ImeAction.Done` configuré sans `keyboardActions` : impossible de soumettre depuis le clavier. |
| 7 | Moyenne | `DevicesScreen.kt` | Bouton « Renommer » affiché même lorsque `row.key == null` (absence de MAC canonique), alors que la sauvegarde est no-op. |
| 8 | Moyenne | `WifiAdminNavHost.kt` | `vpnPresent` évalué ponctuellement en composition sur Dashboard/Devices au lieu d'être observé réactivement. |
| 9 | Basse | `LoginScreen.kt` | Bouton « Réessayer » sur l'indice VPN actif même lorsque le mot de passe est vide. |

---

## 3. Problèmes d'organisation, de hiérarchie et de cohérence visuelle

1. **Découvrabilité du Diagnostic Wi-Fi** : relégué en bas du `Dashboard`, alors que c'est l'un des 4 piliers de l'application (décision validée : promotion en 4e onglet de la barre de navigation).
2. **Double `Scaffold` imbriqué** : `WifiAdminNavHost` et chaque écran enfant déclarent chacun un `Scaffold` avec `enableEdgeToEdge()`, créant un risque de doubles insets verticaux.
3. **Double Hero `primaryContainer`** sur `DashboardScreen` (compteur + carte Diagnostic) et horodatage répété 3 fois.
4. **En-tête fixe surchargé sur `DevicesScreen`** : recherche + chips + tri + bandeaux hors scroll écrasent la liste sur petits écrans ou `font_scale = 1.3`.
5. **Duplication des bandeaux** : 4 implémentations divergentes pour la permission `ACCESS_LOCAL_NETWORK` et 3 pour le VPN.
6. **TopAppBar hétérogènes** : `AppTopBar` sur Dashboard/Devices vs `TopAppBar` brut sur Settings/Diagnostics.
7. **Carte Session en `errorContainer` rouge** dans `SettingsScreen` pour une action normale de déconnexion.
8. **Double avertissement mot de passe** sur `LoginScreen` et notice filtrage MAC jargonneuse dupliquée entre Dashboard et Settings.
9. **Accessibilité** : triple annonce TalkBack du niveau de signal sur `DeviceCard` ; hauteur fixe `heightIn(max = 520.dp)` sur `DeviceDetailSheet` ; `headings` manquants sur plusieurs cartes.

---

## 4. Contraintes techniques et garde-fous QA immuables

- **Stack** : Kotlin `2.4.0`, Compose BOM `2026.02.01`, Material 3, `material-icons-extended`, Navigation `2.9.0`, `minSdk = 26`, `targetSdk = 37`, **0 nouvelle dépendance** (build 100 % offline).
- **Sécurité & Frontières (`Mission09/10/11BoundaryTest`)** :
  - Jamais `surfaceVariant.copy(alpha...)` dans `app/src/main/`.
  - Définir `surfaceContainerLow`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest` dans `LightColors` et `DarkColors`, et utiliser `surfaceContainerHigh`.
  - Conserver `Modifier.weight(0.45f)` (sans `Modifier.width(120.dp)`) dans `DetailRow`.
  - Conserver `LiveRegionMode.Assertive` / `Polite`, `EXPIRY_MESSAGE`, `VPN_MAY_AFFECT_MESSAGE`, `isVpnPresent`, `login_vpn_hint`, `login_vpn_retry_button`, `rememberAnimationEnabled()`.
  - Zéro `https://` dans `app/src/main/`, zéro `Log.*`/`println`, zéro nouvelle permission, jamais `"Bloquer"`/`"Débloquer"`.
- **Tests instrumentés (`12` suites, 57 tests)** : préserver tous les `testTag` et textes exacts utilisés par `DevicesListInstrumentedTest`, `DeviceAccessibilityInstrumentedTest`, `LocalNetworkPermissionInstrumentedTest`, `SessionExpiryInstrumentedTest`, `NavigationInstrumentedTest`, `Mission11ScreenshotFixTest`.
- **Dossier `assets/`** : conserver les 26 fichiers non suivis intacts.
