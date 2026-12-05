# Mission 18 — Rapport de validation réelle LibreSpeed (Phase B)

Date d'exécution : 2026-12-05 (UTC).  
Branche : `feature/mission-18-librespeed-field-validation` (depuis `develop` `49d21e3`, commit squash Mission 17).  
Statut : **clôturée, environnement nettoyé et restauré**.

---

## 1. Protocole exécuté

1. **Préparation et loopback** :
   - Préflight Ubuntu/Pixel 7 Pro et vérification loopback `127.0.0.1:8443` de LibreSpeed 6.3.1 + Caddy 2.11.9 (`GET /empty.php` → 200, `GET /garbage.php?ckSize=1` → 200, `POST /empty.php` HTTP/1.1 chunked et HTTP/2 64 Kio → 200, `bytes_read=65536`).
   - Régénération locale du certificat serveur (`cert.pem`, SAN `127.0.0.1`, `<UBUNTU_LAN_IP>`, `localhost`) signé par la CA de dev existante (`ca.crt` inchangée dans `app/src/debug/res/raw/local_ca.crt`).
2. **Build et installation** :
   - Compilation `:app:assembleDebug -Pwifiadmin.speedtestBaseUrl=https://<UBUNTU_LAN_IP>:8443 --offline` et installation sur Pixel 7 Pro (Android 17, API 37).
3. **Sécurisation LAN temporaire** :
   - Règle pré-DNAT en `raw PREROUTING` (`wifiadmin-m18-drop`) autorisant uniquement `<PIXEL_IP>/32` vers `<UBUNTU_LAN_IP>:8443`, sans `0.0.0.0` ni IPv6.
   - Démarrage de LibreSpeed 6.3.1 + Caddy 2.11.9 via override hors dépôt.
4. **Contrôle positif TLS** :
   - `SpeedTestHttpsPingInstrumentedTest` sur Pixel 7 Pro : **PASS** (`BUILD SUCCESSFUL in 30s`, `GET /empty.php` → HTTP 200).
5. **Benchmark réel unique** :
   - Exécution depuis l'UI de l'application sur le Pixel 7 Pro connecté au Wi-Fi du routeur ZLT, avec les plafonds de production (`20 Mio` Download / `10 Mio` Upload / `30 s` max).

---

## 2. Résultats réels confirmés (logs Caddy)

Toutes les requêtes observées proviennent de `<PIXEL_IP>` (`User-Agent: okhttp/4.12.0`, TLS 1.3, protocole `h2`) :

| Phase | Requêtes | Statut HTTP | Volume serveur | Durée serveur |
|---|---|---|---|---|
| Latence | 5 × `GET /empty.php` | `200` | `0` o | `0,34 ms` – `1,79 ms` |
| Download | 1 × `GET /garbage.php?ckSize=20` | `200` | `20 971 520` o (20 Mio) | `6,155 s` |
| Upload | 1 × `POST /empty.php` (streaming sans `Content-Length`, `h2`) | `200` | `bytes_read = 10 485 760` o (10 Mio) | `4,004 s` |

- **Débits applicatifs approximatifs** (dérivés des volumes et durées serveur) : ~27,3 Mbps en Download, ~20,9 Mbps en Upload (mesure locale Pixel ↔ Ubuntu sur Wi-Fi ZLT, non représentative du débit Internet).
- **Champs DataStore (`dlEnd`, `ulEnd`, `isStabilised`)** : **non disponibles** (le fichier `wifi_admin_speedtest.preferences_pb` extrait ne contenait que `speedtest_consent`).

---

## 3. Compatibilité LibreSpeed 6.3.1

- **Confirmé par preuve** :
  - `GET /empty.php` (5 sondes) : HTTP `200`, corps vide.
  - `GET /garbage.php?ckSize=20` : HTTP `200`, `20 Mio` livrés sans redirection.
  - `POST /empty.php` sans `Content-Length` : HTTP `200` en HTTP/1.1 `Transfer-Encoding: chunked` (loopback 64 Kio) et en HTTP/2 streaming (`h2`, 10 Mio depuis le Pixel 7 Pro, `bytes_read = 10 485 760`).
  - Aucune erreur `3xx`, `411`, `413` ou `5xx`.
- **Nuance** : sur le Pixel 7 Pro, OkHttp 4.12.0 négocie `h2` via ALPN avec Caddy ; le streaming HTTP/2 sans `Content-Length` est donc validé de bout en bout, tandis que le `Transfer-Encoding: chunked` HTTP/1.1 pur est validé en loopback `curl`.

---

## 4. Incidents et preuves de sécurité

- **Incidents** : aucun incident réseau, TLS ou applicatif pendant le benchmark.
- **Preuves de sécurité (confirmées par les logs Caddy)** :
  - Aucun appel à `getIP.php` ni `telemetry.php`.
  - Aucune redirection ni appel vers un hôte externe.
  - Aucun credential routeur ZLT transmis à LibreSpeed/Caddy.
  - Plafonds de production strictement respectés (`20 Mio` / `10 Mio`).

---

## 5. Nettoyage final et état de clôture

- `docker compose ... --profile tls down` exécuté ; aucun conteneur LibreSpeed/Caddy actif.
- Override hors dépôt supprimé.
- `ss -ltn 'sport = :8443 or sport = :8280'` vide (port `8443` fermé).
- `adb reverse --list` vide.
- Services Docker existants (`5433`, `5434`, `6379`) intacts.
- Règle temporaire `wifiadmin-m18-drop` dans `raw PREROUTING` : **déclarée supprimée par l'utilisateur** (vérification `iptables` non exécutable sans `sudo` interactif).
