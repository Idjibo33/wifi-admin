# Design System — WiFi Admin (Android Glassmorphism)

> **Plateforme** : Android (Jetpack Compose + Material 3, `minSdk = 26`, `targetSdk = 37`)  
> **Mode** : `Operate` (administration réseau domestique)  
> **Dépendances** : 100 % natif Compose / Material 3 (`material-icons-extended`), zéro librairie tierce.

---

## 1. Philosophie Glassmorphism

Le Glassmorphism dans WiFi Admin est **hiérarchique et fonctionnel**, jamais décoratif :
- **Fond atmosphérique (`GlassBackdrop`)** : un dégradé profond avec deux halos radiaux très doux crée la profondeur nécessaire pour que les surfaces vitrées se détachent naturellement.
- **3 niveaux de verre (`GlassTier`)** :
  1. `Standard` : cartes de contenu et éléments de liste (translucidité modérée, lisibilité maximale).
  2. `Elevated` : carte Hero, formulaire Login, barre de navigation flottante en pilule, bottom sheets et dialogues.
  3. `Tinted` : surface mise en avant avec légère teinte primaire (Hero Accueil, état sélectionné).
- **Règle d'élévation unique** : les cartes vitrées utilisent une **bordure lumineuse 1 dp en dégradé vertical** (plus claire en haut, subtile en bas) plutôt qu'une ombre portée lourde ; seule la barre de navigation flottante (`GlassFloatingNavBar`) combine bordure cristalline et ombre douce pour marquer sa flottaison au-dessus du scroll.
- **Compatibilité API 26–37** : les halos d'arrière-plan sont dessinés via `Brush.radialGradient` mis en cache dans `drawWithCache` sur toutes les APIs (zéro `Modifier.blur` plein écran coûteux, 60/120 fps garantis).
- **Garde-fou statique** : ne jamais utiliser `surfaceVariant.copy(alpha = ...)` dans `app/src/main/`. Toutes les translucidités passent par les tokens `LocalGlassColors`.

---

## 2. Fondations

### 2.1 Palette de couleurs

#### Thème Sombre (Dark — premier ordre, inspiré bleu-nuit / slate vitré)
| Rôle | Valeur | Usage |
|---|---|---|
| `backdropTop` / `backdropBottom` | `#070E1A` → `#0D192B` | Fond atmosphérique plein écran |
| `orbPrimary` / `orbSecondary` | `#1E6FFF` (16%) / `#4F46E5` (11%) | Halos ambiants d'arrière-plan |
| `primary` / `onPrimary` | `#64B5FF` / `#002F4F` | Actions principales, onglet actif, focus |
| `primaryContainer` / `onPrimaryContainer` | `#0F3A68` / `#D6EAFF` | Surface teintée active, chips actifs |
| `surface` / `onSurface` | `#091220` / `#E9F0F8` | Surface racine et texte principal (contraste > 13:1) |
| `surfaceContainerLowest` | `#060D18` | Profondeur minimale |
| `surfaceContainerLow` | `#0D1829` | Cartes secondaires / champs |
| `surfaceContainer` | `#122036` | Cartes standards |
| `surfaceContainerHigh` | `#182A45` | Cartes élevées / dialogues / sheets |
| `surfaceContainerHighest` | `#1F3556` | États survolés / contrôles actifs |
| `onSurfaceVariant` | `#A9BAD0` | Texte secondaire (contraste ≥ 7:1) |
| `glassStandardFill` | `#122138` à `76%` | Fond de carte verre standard |
| `glassElevatedFill` | `#172A47` à `86%` | Fond de carte élevée / nav pill |
| `glassTintedFill` | `#0F325C` → `#142642` à `82%` | Fond Hero teinté |
| `glassBorderTop` / `glassBorderBottom` | `#FFFFFF` (20%) → `#FFFFFF` (5%) | Bordure lumineuse 1 dp |

#### Thème Clair (Light — premier ordre, inspiré bleu-glacier / nacre givré)
| Rôle | Valeur | Usage |
|---|---|---|
| `backdropTop` / `backdropBottom` | `#BBD9F8` → `#D6E6FA` | Fond atmosphérique bleu-glacier plein écran |
| `orbPrimary` / `orbSecondary` | `#38BDF8` (48%) / `#818CF8` (36%) | Halos ambiants d'arrière-plan |
| `primary` / `onPrimary` | `#00629B` / `#FFFFFF` | Identité WiFi Admin, actions principales |
| `primaryContainer` / `onPrimaryContainer` | `#D1E9FF` / `#002845` | Surface teintée active, chips actifs |
| `surface` / `onSurface` | `#F4F8FD` / `#0F1B2B` | Surface racine et texte principal (contraste > 14:1) |
| `surfaceContainerLowest` | `#FFFFFF` | Profondeur minimale |
| `surfaceContainerLow` | `#F1F6FC` | Champs / cartes secondaires |
| `surfaceContainer` | `#E8F1FA` | Cartes standards |
| `surfaceContainerHigh` | `#DCE8F5` | Cartes élevées / dialogues / sheets |
| `surfaceContainerHighest` | `#CFE0F0` | Contrôles actifs |
| `onSurfaceVariant` | `#44566C` | Texte secondaire (contraste ≥ 5.1:1 sur verre) |
| `glassStandardFill` | `#FFFFFF` à `50%` (`0x80FFFFFF`) | Fond de carte verre standard |
| `glassElevatedFill` | `#FFFFFF` à `62%` (`0x9EFFFFFF`) | Fond de carte élevée |
| `glassTintedFill` | `#C2E3FF` → `#E2F0FF` (`70%–62%`) | Fond Hero teinté |
| `glassBorderTop` / `glassBorderBottom` | `#FFFFFF` (100%) → `#00629B` (30%) | Bordure cristalline 1 dp |

#### Couleurs sémantiques (Badges de présence & Santé, WCAG AA ≥ 4,5:1 avec texte blanc)
| Statut | Couleur badge | Contraste sur blanc |
|---|---|---|
| `ACTIVE` / Signal excellent-bon | `#1E7E34` | 5.1:1 |
| `CABLED` / Filaire | `#0F5FA8` | 6.5:1 |
| `STALE` / Signal moyen-faible | `#B45309` | 5.0:1 |
| `UNKNOWN` / Mode cache | `#525B66` | 6.8:1 |
| Erreur / Critique | `#C62828` (Light) / `#F87171` (Dark) | ≥ 5.5:1 |

### 2.2 Typographie
- Famille système Android (`FontFamily.SansSerif`, Roboto) pour une lisibilité native et un rendu optimal en mode `Operate`.
- Chiffres tabulaires (`fontFeatureSettings = "tnum"`) systématiques sur les compteurs Hero, statistiques, adresses IP, RSSI (`dBm`), débits (`Mbps`) et latences (`ms`).
- Échelle Material 3 complète (`displayLarge` 36 sp → `labelSmall` 11 sp), unités `sp` uniquement pour respecter `font_scale = 1.3`.

### 2.3 Espacements & Rayons (`WifiDims` + `GlassShapes`)
- Grille stricte 4 dp : `Space1 = 4.dp`, `Space2 = 8.dp`, `Space3 = 12.dp`, `Space4 = 16.dp`, `Space5 = 20.dp`, `Space6 = 24.dp`, `Space8 = 32.dp`.
- Cibles tactiles : `TouchMin = 48.dp`, `FieldMin = 56.dp`.
- Rayons cohérents :
  - Cartes standards : `20.dp`
  - Cartes Hero / Dialogues / Sheets : `24.dp`
  - Barre de navigation flottante : `28.dp` (pill)
  - Champs de saisie / Boutons : `16.dp`
  - Badges / Chips : `50%` (pill)
- Réserve de scroll bas pour la barre flottante : `FloatingNavBottomInset = 108.dp`.

---

## 3. Inventaire des Composants Réutilisables (`ui/components/`)

| Composant | Fichier | Rôle |
|---|---|---|
| `GlassBackdrop` | `GlassComponents.kt` | Arrière-plan atmosphérique dégradé + 2 halos radiaux (blur API 31+ / gradient API 26–30). |
| `GlassSurface` | `GlassComponents.kt` | Conteneur vitré (`Standard`, `Elevated`, `Tinted`, `Warning`, `Error`) avec fond translucide et bordure 1 dp dégradée. |
| `DeviceIconBadge` / `deviceCategoryIcon` | `DeviceVisuals.kt` | Médaillon vitré illustratif par type d'appareil + `rememberLocalPhoneName()` (`Settings.Global.DEVICE_NAME` / `Build.MODEL`). |
| `ModalBottomSheet` | `DevicesScreen.kt` | Fond opaque `surfaceContainerHigh` + scrim Material 3 standard pour préserver le focus sans distraction visuelle. |
| `GlassFloatingNavBar` | `GlassNavigation.kt` | Barre de navigation flottante en pilule translucide (4 onglets, gestion `navigationBarsPadding()`, cibles ≥ 48 dp). |
| `GlassNavigationRail` | `GlassNavigation.kt` | Rail de navigation latéral vitré pour écrans larges (`>= 600.dp`). |
| `AppTopBar` | `CommonComponents.kt` | En-tête unifié pour tous les écrans (fond assorti `backdropTop` + séparateur fin, titre, sous-titre horodaté, bouton refresh ou retour). |
| `StatCard` | `CommonComponents.kt` | Tuile métrique vitrée cliquable (chiffres tabulaires `tnum`, `stateDescription` TalkBack). |
| `CachedDataBanner` | `CommonComponents.kt` | Bandeau vitré unifié de fraîcheur et permission `ACCESS_LOCAL_NETWORK` (`LiveRegionMode.Polite`). |
| `VpnNoticeCard` | `GlassComponents.kt` | Bandeau VPN réutilisable et réellement dépliable. |
| `WifiMotion` | `MotionTokens.kt` | Tokens de mouvement (`120 / 180 / 240 ms` + easings M3), rabattus à `0 ms` sous mouvement réduit. |
| `BandDistributionBar` | `GlassComponents.kt` | Barre horizontale vitrée illustrant la répartition 2,4 GHz / 5 GHz. |
| `SignalGauge` | `GlassComponents.kt` | Jauge semi-circulaire ou barre graduée animée pour le RSSI Wi-Fi (`-30` à `-90 dBm`). |
| `SignalBars` | `CommonComponents.kt` | 4 barres de signal compactes sur les cartes appareils. |
| `DetailRow` | `CommonComponents.kt` | Ligne clé/valeur (`weight(0.45f)` / `weight(0.55f)`) compatible police agrandie. |
| `SectionHeader` | `CommonComponents.kt` | En-tête de section avec `semantics { heading() }` et compteur optionnel en pilule. |
| `InfoNoticeCard` | `CommonComponents.kt` | Notice repliable vitrée (limites firmware, infos techniques). |
| `ScreenContent`, `LoadingState`, `ErrorState`, `EmptyState` | `CommonComponents.kt` | Orchestrateur et états standards (avec action optionnelle sur `EmptyState`). |
