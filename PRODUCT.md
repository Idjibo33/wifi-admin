# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

- **Administrateur domestique Wi-Fi (utilisateur principal)** : propriétaire ou gestionnaire d'un réseau résidentiel équipé d'un routeur ZLT (validé sur ZLT W304VA PRO / X17M, firmware `6.07.0`). Il utilise son smartphone Android au quotidien (en lumière ambiante ou le soir) pour vérifier rapidement qui est connecté à son Wi-Fi, identifier les appareils par un nom lisible, repérer les zones de faible couverture signal et diagnostiquer la qualité de sa liaison locale sans ouvrir l'interface web du routeur.
- **Utilisateur technique occasionnel (secondaire)** : consulte les détails réseau (IP, MAC, bande 2,4 / 5 GHz, RSSI en dBm, norme Wi-Fi, débits PHY, latence TCP locale vers la passerelle, présence VPN) pour dépanner une lenteur ou une déconnexion.

## Product Purpose

WiFi Admin offre une interface Android native, fiable, rapide et strictement locale pour observer un réseau domestique ZLT : consulter les appareils connectés ou vus récemment, leur attribuer des surnoms locaux persistants, et diagnostiquer la santé de la liaison Wi-Fi locale (qualité du lien smartphone, latence TCP LAN vers le routeur, appareils actifs à signal faible `< -75 dBm`). Le succès se mesure par une compréhension immédiate de l'état du réseau, une transparence totale sur la fraîcheur des données (temps réel vs cache) et une honnêteté absolue sur les limites du firmware.

## Positioning

Application Android 100 % locale et en lecture seule vis-à-vis du routeur : zéro serveur externe, zéro cloud, zéro télémétrie, zéro compte tiers, zéro permission de localisation (`ACCESS_FINE_LOCATION` / `NEARBY_WIFI_DEVICES`), et aucune promesse trompeuse d'actions bloquées par le firmware ZLT (pas de faux bouton « Bloquer »).

## Operating Context

- Smartphone Android (`minSdk = 26`, `targetSdk = 37`, Kotlin / Jetpack Compose / Material 3).
- Connecté directement au LAN Wi-Fi du routeur ZLT (passerelle auto-détectée, repli `192.168.1.1`).
- Contraintes réseau réelles : présence possible d'un VPN perturbant l'accès LAN, permission `ACCESS_LOCAL_NETWORK` sur Android 17+, expiration de session routeur, bascule hors Wi-Fi ou changement de réseau Wi-Fi.
- Cadence de rafraîchissement automatique 30 s uniquement au premier plan (`LifecycleStartEffect`), zéro tâche en arrière-plan.

## Capabilities and Constraints

### Capacités confirmées
- **Authentification locale** (`Login`) : détection automatique de la passerelle, pré-remplissage du nom d'utilisateur administrateur persisté, mot de passe uniquement en mémoire vive (jamais persisté ni loggé), gestion du cooldown 180 s, de l'expiration de session, du VPN et de `ACCESS_LOCAL_NETWORK`.
- **Accueil / Tableau de bord** (`Dashboard`) : synthèse des appareils (actifs, filaires, vus précédemment, répartition 2,4 GHz / 5 GHz), fraîcheur horodatée avec date complète, bandeaux de données périmées hiérarchisés (`PERMISSION_DENIED > NETWORK_CHANGED > CACHE > INCOMPLETE_REPLY > SYNC_FAILED`), notice transparente sur les limites firmware.
- **Appareils** (`Devices`) : liste groupée (*Actifs* / *Filaires* / *Vus précédemment*), recherche locale, filtres par bande (`Tous`, `2,4 GHz`, `5 GHz`, `Filaire`), tri (`Nom`, `Adresse IP`, `Signal`), fiche détail complète (`ModalBottomSheet`) et renommage local par adresse MAC canonique (conservant visible le nom d'origine du routeur).
- **Diagnostic Wi-Fi & Santé** (`Diagnostics`) : 100 % local (remplace SpeedTest supprimé en Mission 19) — état en direct de la liaison Wi-Fi du téléphone (RSSI, bande, norme, débits PHY Rx/Tx), mesure manuelle et annulable de la latence TCP locale vers le routeur (5 sondes, médiane, min/max, jitter, routage Wi-Fi exclusif), liste des appareils actifs à signal faible (`< -75 dBm`), et points d'attention (VPN, bande 2,4 GHz, latence).
- **Réglages** (`Settings`) : sélecteur d'apparence persistant (*Système* / *Clair* / *Sombre*), nom d'utilisateur administrateur persistant, déconnexion avec confirmation et purge du cache local, informations techniques (appareil local, type de routeur, version, mode lecture seule).

### Contraintes techniques et sécurité immuables
- Lecture seule stricte sur le routeur ZLT (`cmd 278` retourne `LIMITED_ACCESS`, `cmd 23`/`30` vides) : aucune commande d'écriture, aucun bouton « Bloquer » / « Débloquer ».
- Uniquement 3 permissions Android : `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_LOCAL_NETWORK`.
- Aucune URL `https://` distante dans `app/src/main`, aucun log runtime (`Log.*`, `println`), aucune dépendance UI tierce externe (build 100 % offline).
- Navigation principale validée en 4 onglets : **Accueil**, **Appareils**, **Diagnostic**, **Réglages**.
- Préservation intégrale des ViewModels, repositories, `:router-core`, `testTag` / contrats des 12 suites `androidTest`, et des 26 fichiers non suivis du dossier `assets/`.

## Brand Commitments

- **Nom** : WiFi Admin.
- **Langue** : Français uniquement (interface et messages d'erreur en français clair).
- **Direction artistique demandée (contrainte du brief)** : Android Glassmorphism moderne (surfaces translucides et verre dépoli maîtrisé, arrière-plans à dégradés subtils, bordures fines, coins arrondis cohérents, profondeur hiérarchisée, animations fluides respectant `ANIMATOR_DURATION_SCALE`), natif Android Material 3 (non iOS), thèmes sombre et clair de premier ordre.
- **Assets** : le dossier non suivi `assets/` doit rester intact (non modifié, non supprimé, non commité).

## Evidence on Hand

- `docs/PRODUCT_REQUIREMENTS_DOCUMENT.md` (PRD v1.1.0, `FR-001`–`FR-022`, `NFR-001`–`NFR-015`).
- `docs/APP_REDESIGN_HANDOFF.md` (inventaire des écrans, contraintes et points de vigilance).
- 635 tests unitaires JVM + 57 tests instrumentés Android (`12` suites) verts avant refonte.
- **Absences à ne jamais fabriquer** : aucun SpeedTest internet, aucun blocage/contrôle parental routeur, aucune donnée factice ou simulée en production.

## Product Principles

1. **Honnêteté réseau avant tout** : distinguer visuellement et sans ambiguïté données temps réel, données en cache, erreurs réseau et limites firmware.
2. **Zéro friction pour les tâches courantes** : accès direct en un geste aux 4 espaces principaux (*Accueil*, *Appareils*, *Diagnostic*, *Réglages*) et filtrage instantané sans appel réseau.
3. **Verre au service de la lisibilité** : la translucidité crée la hiérarchie et la profondeur, jamais au détriment du contraste ou des performances sur Android.
4. **Sécurité silencieuse et stricte** : 100 % local, mot de passe volatile, permission réseau local demandée uniquement sur geste utilisateur.

## Accessibility & Inclusion

- Conformité WCAG 2.2 AA : contraste texte ≥ 4,5:1 (y compris badges de présence sur surfaces vitrées), cibles tactiles ≥ 48×48 dp, unités `sp` compatibles `font_scale = 1.3`.
- Annonces TalkBack complètes : `liveRegion` (`Assertive` sur erreurs/expiration, `Polite` sur états vides/bandeaux), `heading()` sur les en-têtes de section, `stateDescription` sans redondance.
- Respect strict de `Settings.Global.ANIMATOR_DURATION_SCALE == 0` via `rememberAnimationEnabled()`.
