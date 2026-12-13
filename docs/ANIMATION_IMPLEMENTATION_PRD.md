# PRD — Implémentation des Animations — WiFi Admin

> **Statut** : Implémentée (Lots 1 à 3 — `ANIM-001` à `ANIM-012` complets)  
> **Version** : 1.0.0  
> **Cible technique** : Android natif (`minSdk = 26`, `targetSdk = 37`, Kotlin `2.4.0`, Jetpack Compose BOM `2026.02.01`, Material 3)  
> **Mode produit** : `Operate` (administration réseau domestique Glassmorphism)  
> **Dépendances externes** : **0** (100 % APIs Compose Animation natives, build hors ligne)

---

## 1. Objectif et philosophie

Dans un outil d'administration réseau (`Operate`), le mouvement n'est **jamais décoratif** : il sert à rendre lisibles les transitions d'état réseau (rafraîchissement, filtrage local, changement de bande, mesure de latence, bascule clair/sombre) et à ancrer la hiérarchie spatiale du Glassmorphism sans ralentir l'utilisateur.

### Principes directeurs
1. **L'état dicte le mouvement** : chaque animation correspond à un changement d'état réel (sélection, filtrage, mesure, sauvegarde, thème).
2. **Zéro latence perçue** : durées courtes (`120–240 ms`), jamais de chorégraphie d'entrée qui retarde l'accès aux données au lancement d'écran.
3. **Mouvement réduit inconditionnel** : toute animation passe par `rememberAnimationEnabled()` / `rememberFadeMillis()` (lecture de `Settings.Global.ANIMATOR_DURATION_SCALE`). Lorsque les animations système sont désactivées (`0f`), toutes les durées tombent à `0 ms` (coupe franche).
4. **Compatibilité `ComposeTestRule`** : aucune `rememberInfiniteTransition` active au repos (qui bloquerait l'idling resource des tests instrumentés Android).
5. **Budget 60 / 120 fps** : uniquement des propriétés GPU peu coûteuses (`alpha`, `translation`, `scale`, `color`, `drawArc`, `animateItem`), jamais d'animation de `Modifier.blur` ni d'allocations de `Brush` non cachées.

---

## 2. Système de tokens de mouvement (`ui/theme/MotionTokens.kt`)

À centraliser dans un unique objet `WifiMotion` :

| Token | Durée par défaut | Avec `ANIMATOR_DURATION_SCALE = 0` | Usage |
|---|---|---|---|
| `DurationMicro` | `120 ms` | `0 ms` | Micro-feedback icône onglet, état chip |
| `DurationShort` | `180 ms` | `0 ms` | Transition onglets, expansion détail, bandeaux, boutons |
| `DurationMedium` | `240 ms` | `0 ms` | Jauge RSSI, barre 2,4/5 GHz, bascule clair/sombre, réordonnancement liste |

### Courbes d'accélération (Easing)
- **Standard** (`FastOutSlowInEasing`) : changements d'état sur place (couleurs, ratios, pilule active, réordonnancement).
- **Decelerate** (`CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)`) : apparitions d'éléments (bandeaux, résultats de latence, détails techniques).
- **Exit** (`FastOutLinearInEasing`) : disparitions rapides (fermeture d'alerte ou de bloc repliable).

---

## 3. Spécification des animations par écran

### 3.1 Navigation principale (`WifiAdminNavHost.kt`, `GlassNavigation.kt`)

| ID | Élément | Comportement spécifié | API Compose | Priorité |
|---|---|---|---|---|
| `ANIM-001` | Transitions entre les 4 onglets (*Accueil*, *Appareils*, *Diagnostic*, *Réglages*) | Fondu croisé sobre (`fadeIn(180 ms)` / `fadeOut(120 ms)`), sans glissement latéral artificiel entre onglets pairs. | `NavHost(enterTransition, exitTransition)` | P1 |
| `ANIM-002` | Indicateur pilule active sur `GlassFloatingNavBar` | Expansion horizontale douce de la pilule (`36.dp → 56.dp`, `180 ms`) synchronisée avec `animateColorAsState` sur le fond et l'icône. | `animateDpAsState` + `animateColorAsState` | P1 |

### 3.2 Connexion (`LoginScreen.kt`)

| ID | Élément | Comportement spécifié | API Compose | Priorité |
|---|---|---|---|---|
| `ANIM-003` | Bouton « Se connecter » ↔ « Connexion… » | Transition propre du contenu interne du bouton sans saut de hauteur. | `AnimatedContent` (`180 ms`) | P2 |
| `ANIM-004` | Messages de résultat & bandeau permission / VPN | Apparition/disparition fluide (`fadeIn + expandVertically` / `fadeOut + shrinkVertically`, `180 ms`). | `AnimatedVisibility` | P1 |

### 3.3 Accueil (`DashboardScreen.kt`)

| ID | Élément | Comportement spécifié | API Compose | Priorité |
|---|---|---|---|---|
| `ANIM-005` | Compteur Hero d'appareils actifs | Lors d'une mise à jour en direct (changement de valeur uniquement, jamais au premier affichage), transition verticale douce du chiffre (`slideInVertically` léger + `fadeIn`, `180 ms`). | `AnimatedContent(targetState = active)` | P2 |
| `ANIM-006` | `BandDistributionBar` (2,4 GHz / 5 GHz) | Animation fluide de la proportion des segments 2,4 GHz et 5 GHz quand la répartition évolue. | `animateFloatAsState` (`240 ms`) | P1 |

### 3.4 Appareils (`DevicesScreen.kt`)

| ID | Élément | Comportement spécifié | API Compose | Priorité |
|---|---|---|---|---|
| `ANIM-007` | Réordonnancement & filtrage de la `LazyColumn` | Placement fluide des `DeviceCard` lors du changement de tri (*Nom*, *IP*, *Signal*), de filtre bande ou de recherche locale. Désactivé si `!rememberAnimationEnabled()`. | `Modifier.animateItem(...)` | P1 |
| `ANIM-008` | `DeviceDetailSheet` — section *Détails techniques* | Expansion/repli fluide combinant `expandVertically` + `fadeIn` (`180 ms`) et rotation de chevron optionnelle (`0° → 180°`). | `AnimatedVisibility` + `animateFloatAsState` | P2 |

### 3.5 Diagnostic Wi-Fi & Santé (`NetworkDiagnosticsScreen.kt`)

| ID | Élément | Comportement spécifié | API Compose | Priorité |
|---|---|---|---|---|
| `ANIM-009` | `SignalGauge` (arc RSSI) | Conserver l'animation de balayage (`animateFloatAsState`, `240 ms`) et y ajouter `animateColorAsState` (`240 ms`) pour lisser les passages Bon ↔ Moyen ↔ Faible. | `animateFloatAsState` + `animateColorAsState` | P1 |
| `ANIM-010` | Carte latence locale (inactif ↔ mesure ↔ résultats) | Transition fluide entre l'état vide, l'indicateur de mesure en cours et l'apparition des 3 tuiles (*Médiane*, *Gigue*, *Sondes*). | `AnimatedContent` (`180 ms`) | P1 |

### 3.6 Réglages & Thème global (`SettingsScreen.kt`, `GlassComponents.kt`)

| ID | Élément | Comportement spécifié | API Compose | Priorité |
|---|---|---|---|---|
| `ANIM-011` | Bascule de thème (*Système* / *Clair* / *Sombre*) | Transition douce (`240 ms`) des couleurs `backdropTop` / `backdropBottom` dans `AtmosphericBackdropLayer` lors du changement de thème depuis *Réglages*. | `animateColorAsState` | P2 |
| `ANIM-012` | Confirmation « Paramètres enregistrés. » | Apparition/disparition douce (`fadeIn + expandVertically`, `180 ms`) avec `LiveRegionMode.Polite` préservé. | `AnimatedVisibility` | P2 |

---

## 4. Hors périmètre explicite (interdictions)

- **Pas de splash / onboarding animé bloquant** au lancement.
- **Pas de shimmer / skeleton infini** qui tourne sans contrôle `rememberAnimationEnabled()` ou bloque `ComposeTestRule`.
- **Pas d'animation 3D, parallaxe gyroscope, particules ou halos mobiles en boucle** (consommation batterie et distraction visuelle en mode `Operate`).
- **Pas de dépendance tierce** (`Lottie`, `Haze`, `Accompanist`).

---

## 5. Plan d'implémentation incrémental (3 lots)

1. **Lot 1 — Fondations & Navigation** : créer `ui/theme/MotionTokens.kt` (`WifiMotion`), implémenter `ANIM-001` (`NavHost` fadeThrough), `ANIM-002` (pilule active `GlassFloatingNavBar`), et `ANIM-011` (transition douce du fond au changement de thème).
2. **Lot 2 — Données & Listes** : implémenter `ANIM-006` (`BandDistributionBar`), `ANIM-007` (`Modifier.animateItem()` dans `DevicesScreen`), `ANIM-009` (`SignalGauge` couleur animée) et `ANIM-010` (transitions de la carte latence).
3. **Lot 3 — Micro-polish & États** : implémenter `ANIM-003`, `ANIM-004`, `ANIM-005`, `ANIM-008`, `ANIM-012`.

---

## 6. Critères d'acceptation et vérification QA

1. **Zéro régression fonctionnelle** : `./gradlew :router-core:test :poc-cli:test :app:testDebugUnitTest --offline` (100 % vert) et `./gradlew :app:connectedDebugAndroidTest --offline` (57/57 vert, aucun timeout d'idling resource).
2. **Mouvement réduit vérifié** : avec `adb shell settings put global animator_duration_scale 0`, toutes les transitions passent instantanément (`0 ms`) sans freeze ni état intermédiaire bloqué.
3. **Fluidité réelle sur appareil physique** (Pixel 7 Pro) : aucun drop de frame perceptible sur le scroll de *Appareils*, la bascule des 4 onglets et l'ouverture/fermeture de `DeviceDetailSheet`.
4. **Conformité frontières** : `Mission09/10/11BoundaryTest` et `ArchitectureBoundaryTest` restent verts (aucune dépendance externe, aucune permission ajoutée, `liveRegion` et `testTag` préservés).
