# Bilan technique SpeedTest — Missions 16 à 18

Date : 2026-12-05.  
Périmètre : `LibreSpeedClient`, `LibreSpeedEngine`, `SpeedTestCalculator`, `SpeedTestResult`, `SpeedTestHistoryStore`, `SpeedTestRepository`, UI SpeedTest.

---

## 1. Résumé exécutif

Entre la Mission 16 et la Mission 18, le moteur SpeedTest de WiFi Admin est passé d'un prototype centré sur le volume (1 Mio / 256 Kio, toujours plafonné) à un moteur contrôlé par la durée avec budgets par phase (`5 s` latence, `3 s` marge, `11 s` Download, `11 s` Upload, watchdog `30 s`), classification `PhaseEndReason`, et streaming Upload sans `Content-Length`.

La validation réelle sur Pixel 7 Pro (Mission 18) face à LibreSpeed 6.3.1 + Caddy 2.11.9 a confirmé le bon fonctionnement du protocole complet aux plafonds de production (`20 Mio` Download en `6,155 s`, `10 Mio` Upload en `4,004 s`, 5 pings HTTP `200`).

**Décision** : **READY WITH LIMITATIONS** pour une utilisation normale dans le périmètre validé (réseau Wi-Fi local, serveur LibreSpeed compatible).

---

## 2. Chronologie des trois missions

- **Mission 16** (`bfbcf8d`, PR #11) : premier benchmark réel Pixel 7 Pro → Ubuntu avec budget réduit (`1 Mio` / `256 Kio` / `10 s`). Validation TLS, routage Wi-Fi, filtrage `raw PREROUTING`, et identification des limites métrologiques.
- **Mission 17** (`49d21e3`, PR #12) : refonte du moteur en mesure contrôlée par la durée, budgets par phase, `PhaseEndReason`, `isStabilised()`, Upload chunked (`contentLength = -1`), 477 tests JVM verts et 2 checks CI verts.
- **Mission 18** (`feature/mission-18-librespeed-field-validation`) : préparation, audit du code et de la doc M17, vérification loopback `curl` (HTTP/1.1 chunked + HTTP/2), test instrumenté TLS sur émulateur et Pixel 7 Pro, puis benchmark réel complet aux plafonds de production (`20 Mio` / `10 Mio`).

---

## 3. Comparaison avant/après (Missions 16 vs 18)

| Critère | Mission 16 (déclaré dans rapport) | Mission 18 (confirmé par logs Caddy) |
|---|---|---|
| Moteur | Volume fixe | Contrôlé par la durée + `PhaseEndReason` |
| Serveur | LibreSpeed 6.3.1 + Caddy 2-alpine | LibreSpeed 6.3.1 + Caddy 2.11.9 |
| Plafonds | `1 Mio` DL / `256 Kio` UL / `10 s` | `20 Mio` DL / `10 Mio` UL / `30 s` |
| Download | `1 048 576` o en `0,240 s` (~25,3 Mbps) | `20 971 520` o en `6,155 s` (~27,3 Mbps serveur) |
| Upload | `262 144` o en `0,050 s` (~19,1 Mbps) | `10 485 760` o en `4,004 s` (~20,9 Mbps serveur) |
| Latence | 5 sondes, médiane `9 ms` | 5 sondes HTTP `200` (`0,34–1,79 ms` serveur) |
| `PhaseEndReason` / `isStabilised` | Non existant | Non disponible (DataStore sans entrée lisible) |

*Note : ces mesures concernent le lien local Pixel ↔ Ubuntu via le Wi-Fi ZLT et ne mesurent pas le débit Internet.*

---

## 4. Résultats de validation

- **Tests automatisés (Mission 17)** : 477 tests JVM réussis, 2 checks CI verts sur `49d21e3`.
- **Loopback LibreSpeed 6.3.1 (Mission 18, confirmé)** : `GET /empty.php` (200), `GET /garbage.php?ckSize=1` (200), `POST /empty.php` HTTP/1.1 `Transfer-Encoding: chunked` 64 Kio (200, `bytes_read=65536`), `POST /empty.php` HTTP/2 64 Kio (200, `bytes_read=65536`).
- **Test instrumenté Pixel 7 Pro (Mission 18, confirmé)** : `SpeedTestHttpsPingInstrumentedTest` **PASS** (`GET /empty.php` → 200).
- **Benchmark réel Pixel 7 Pro (Mission 18, confirmé côté serveur)** : 5 pings `200`, `20 Mio` Download `200`, `10 Mio` Upload `200` en `h2`.

---

## 5. Bilan de sécurité

- **Routage Wi-Fi uniquement** : `AndroidWifiNetworkRouteProvider` épingle `network.socketFactory` + DNS Wi-Fi ; échec `NoWiFi` sans repli cellulaire.
- **Concurrence** : un seul benchmark actif à la fois (`running` sous `synchronized(lock)` dans `SpeedTestEngine`).
- **Confidentialité** : aucun appel `getIP.php` ou `telemetry.php`, aucun credential ZLT transmis.
- **TLS** : CA système en release ; CA locale uniquement en debug (`local_ca.crt`), redirections désactivées (`followRedirects=false`).
- **Plafonds** : `20 Mio` / `10 Mio` / `30 s` respectés.

---

## 6. État fonctionnel actuel

- Gestion des phases (`5 s` / `3 s` / `11 s` / `11 s`, watchdog `30 s`) opérationnelle.
- Warm-up `256 Kio` appliqué uniquement au Download (exclu du débit, inclus dans le volume).
- Upload sans warm-up, durée incluant l'établissement de connexion et l'attente de réponse.
- `isStabilised()` exige `TIME_WINDOW` sur les deux phases, `capped == false`, et durées ≥ `1 000 ms`.

---

## 7. Risques résiduels

- **`isOneShot()` non surchargé sur le `RequestBody` d'upload** (`LibreSpeedClient.kt`) : avec `retryOnConnectionFailure = true` par défaut dans OkHttp, un retry sur connexion poolée fermée peut cumuler `written` jusqu'à ~2× le cap et faire rejeter la mesure en `Incomplete`.
- **Watchdog latence (`LibreSpeedEngine.kt`)** : si le watchdog déclenche `client.cancel()` entre deux sondes, `requireActive()` lève `CancellationException`, publiée comme `Cancelled` au lieu de `Timeout`, et laisse `client.cancelled = true`.
- **`PhaseEndReason.TIMEOUT` / `CANCELLED`** : valeurs présentes dans l'enum mais jamais assignées (code mort).
- **Duplication des caps** entre `SpeedTestPolicy.kt` et `build.gradle.kts`.
- **Warm-up fixe 256 Kio** et **plafonds 20/10 Mio** : sur LAN rapide, les plafonds sont atteints avant les fenêtres de `11 s`.

---

## 8. Corrections prioritaires

- **P0 (Bloquant)** : aucun défaut P0 identifié.
- **P1 (Important — corrigés sur la branche Mission 18, validés par tests JVM)** :
  1. **Upload `isOneShot()`** : `LibreSpeedClient.kt` (`uploadStats`) surcharge désormais `override fun isOneShot(): Boolean = true` sur le `RequestBody` chunked. Cause racine : sans `isOneShot()`, OkHttp (`retryOnConnectionFailure = true`) pouvait rejouer un corps généré dynamiquement après une coupure de connexion. Test ajouté dans `LibreSpeedUploadTest.kt` (`SocketPolicy.DISCONNECT_AFTER_REQUEST`) : 1 seule requête envoyée, `isOneShot() == true`.
  2. **Watchdog latence** : `LibreSpeedEngine.kt` distingue désormais `latencyTimedOut.get() && !cancelled` (levée de `SpeedTestFailure.Timeout` même si `CancellationException` ou `IOException` est interceptée) de `cancelled == true` (annulation utilisateur → `CancellationException`). Tests ajoutés dans `LibreSpeedEngineTest.kt` : annulation utilisateur pendant la latence (`CancellationException`) et réutilisation du moteur après un timeout de latence (`480` tests JVM verts, builds Debug/Release verts).
- **P2 (Amélioration)** :
  - Nettoyer les valeurs mortes `TIMEOUT` / `CANCELLED` de `PhaseEndReason` ou les utiliser explicitement.
  - Centraliser les valeurs par défaut des caps entre `SpeedTestPolicy.kt` et `build.gradle.kts`.
- **P3 (Évolution future)** :
  - Envisager un warm-up temporel ou un profil adaptatif si des mesures non plafonnées sur liens > 100 Mbps sont souhaitées ultérieurement.

---

## 9. Décision de préparation à l'utilisation normale

**Décision : READY WITH LIMITATIONS.**

Le SpeedTest fonctionne de bout en bout sur appareil réel face à LibreSpeed 6.3.1, respecte les plafonds de consommation, l'isolation Wi-Fi et la sécurité TLS. Les deux défauts P1 (`isOneShot()` et watchdog latence) sont localisés et ne se sont pas déclenchés lors de la recette nominale, mais doivent être corrigés avant une diffusion large. Cette validation LAN ne vaut pas validation universelle de tous les serveurs LibreSpeed publics.

---

## 10. Recommandations pour la prochaine étape

**Prochaine étape prioritaire** : corriger les deux points **P1** (`isOneShot() = true` sur le `RequestBody` d'upload et gestion `Timeout` du watchdog latence) avec tests unitaires JVM dédiés, puis ouvrir la PR vers `develop`.
