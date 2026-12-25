# API-Referenz: MQL Trade Monitor

## 1. MetaTrader EA API (`/api/*`)

Diese Endpunkte werden vom MQL5 Expert Advisor aufgerufen. CSRF ist für `/api/**` deaktiviert.

### POST `/api/register`

Registriert einen neuen Account oder aktualisiert einen bestehenden.

**Request Body:**
```json
{
  "accountId": "12345678",
  "broker": "ICMarkets",
  "currency": "EUR",
  "balance": 10000.00,
  "timestamp": "2024-01-15T10:30:00"
}
```

**Response:** `200 OK` mit Bestätigungstext.

---

### POST `/api/trades-init`

Initialer vollständiger Trade-Upload beim ersten Verbinden oder Reconnect. Enthält sowohl offene als auch geschlossene Trades.

**Request Body:**
```json
{
  "accountId": "12345678",
  "equity": 10500.00,
  "balance": 10000.00,
  "timestamp": "2024-01-15T10:30:00",
  "trades": [
    {
      "ticket": 100001,
      "symbol": "EURUSD",
      "type": "BUY",
      "volume": 0.1,
      "openPrice": 1.08500,
      "openTime": "2024-01-15T09:00:00",
      "stopLoss": 1.08000,
      "takeProfit": 1.09000,
      "profit": 50.00,
      "swap": -1.20,
      "magicNumber": 12345,
      "comment": "Gold Scalper"
    }
  ],
  "closedTrades": [
    {
      "ticket": 100000,
      "symbol": "EURUSD",
      "type": "BUY",
      "volume": 0.1,
      "openPrice": 1.08000,
      "closePrice": 1.08500,
      "openTime": "2024-01-14T09:00:00",
      "closeTime": "2024-01-14T15:00:00",
      "profit": 50.00,
      "swap": -0.80,
      "commission": -0.70,
      "magicNumber": 12345,
      "comment": "Gold Scalper",
      "sl": 1.07500
    }
  ]
}
```

**Response:** `200 OK`

**Hinweis:** Open Trades und geschlossene History werden in **einer atomaren Transaktion** gespeichert. Geschlossene Trades werden mit Duplikat-Prüfung gespeichert (accountId + ticket = unique key). Duplikate innerhalb eines einzelnen Payloads werden ebenfalls erkannt.

**Auto-Register:** Wenn der Account noch nicht existiert (z. B. `/api/register` wurde übersprungen), wird er beim ersten autorisierten Daten-Upload automatisch mit Broker `Unknown` und Währung `USD` angelegt.

**Validierung:** `equity` und `balance` müssen endliche Zahlen sein (`400 Bad Request` bei NaN/Infinity).

---

### POST `/api/trades`

Inkrementelles Trade-Update nach der Initialisierung. Enthält nur offene Trades.

**Request Body:**
```json
{
  "accountId": "12345678",
  "equity": 10550.00,
  "balance": 10000.00,
  "timestamp": "2024-01-15T10:35:00",
  "trades": [
    {
      "ticket": 100001,
      "symbol": "EURUSD",
      "type": "BUY",
      "volume": 0.1,
      "openPrice": 1.08500,
      "openTime": "2024-01-15T09:00:00",
      "stopLoss": 1.08000,
      "takeProfit": 1.09000,
      "profit": 55.00,
      "swap": -1.20,
      "magicNumber": 12345,
      "comment": "Gold Scalper"
    }
  ]
}
```

**Response:** `200 OK`

**Validierung:** `equity` und `balance` müssen endliche Zahlen sein. Leerer oder fehlender Request-Body → `400 Bad Request`.

---

### POST `/api/heartbeat`

Keep-Alive-Signal vom MetaTrader Client. Aktualisiert den `lastSeen`-Zeitstempel **im In-Memory-Cache und in der Datenbank** (überlebt Server-Neustarts).

Der Broker-Zeitstempel wird genutzt, um den Server-Zeit-Offset zu berechnen (`serverTime − brokerTime`). Broker-Zeit = `serverTime − offset` (für Wochenend-Unterdrückung von Offline- und Copier-Alarmen).

**Request Body:**
```json
{
  "accountId": "12345678",
  "timestamp": "2024-01-15T10:36:00"
}
```

**Response:** `200 OK`

---

### POST `/api/history`

Inkrementelles Update geschlossener Trades (Historien-Synchronisation).

**Request Body:**
```json
{
  "accountId": "12345678",
  "timestamp": "2024-01-15T10:40:00",
  "closedTrades": [
    {
      "ticket": 100002,
      "symbol": "GBPUSD",
      "type": "SELL",
      "volume": 0.05,
      "openPrice": 1.27000,
      "closePrice": 1.26800,
      "openTime": "2024-01-15T08:00:00",
      "closeTime": "2024-01-15T10:00:00",
      "profit": 10.00,
      "swap": 0.00,
      "commission": -0.35,
      "magicNumber": 67890,
      "comment": "Trend Follower",
      "sl": 1.27500
    }
  ]
}
```

**Response:** `200 OK`

**Hinweis:** Duplikate (gleiche accountId + ticket) werden automatisch übersprungen – auch mehrfach im selben Payload.

**Auto-Register:** Fehlende Accounts werden beim ersten autorisierten Request automatisch angelegt.

---

### GET `/api/accounts`

Gibt alle Accounts mit aktuellem Status als JSON zurück (für AJAX-Updates im Dashboard).

**Response:**
```json
[
  {
    "accountId": "12345678",
    "broker": "ICMarkets",
    "currency": "EUR",
    "balance": 10000.00,
    "equity": 10550.00,
    "name": "Mein Hauptkonto",
    "type": "REAL",
    "online": true,
    "lastSeen": "2024-01-15T10:36:00",
    "openTradeCount": 3,
    "todayProfit": 125.50
  }
]
```

---

### POST `/api/test-email`

Sendet eine Test-E-Mail mit der aktuellen SMTP-Konfiguration. **Erfordert Admin-Rechte (`ROLE_ADMIN`)**.

**Response:**
- `200 OK` bei Erfolg:
  ```json
  {
    "status": "ok",
    "message": "Test email sent successfully"
  }
  ```
- `403 Forbidden` wenn der anfragende Benutzer kein Administrator ist:
  ```json
  {
    "status": "error",
    "message": "Admin access required"
  }
  ```
- Fehlerdetails bei technischem Misserfolg.


---

### POST `/api/ea-logs`

Sendet neue Log-Zeilen vom MetaTrader EA inkrementell an den Server.

**Request Body:**
```json
{
  "accountId": 12345678,
  "logEntries": [
    "2026.06.11 15:00:00 - EA initialized",
    "2026.06.11 15:05:00 - Order placed successfully"
  ]
}
```

**Response:**
```json
{
  "status": "ok",
  "stored": 2
}
```

**Authentifizierung:** Keine erforderlich (öffentlich zugänglich für EAs).

---

### GET `/api/ea-logs/{accountId}`

Ruft die letzten EA-Log-Einträge (bis zu 5000) für ein MetaTrader-Konto ab.

**Response:**
```json
[
  {
    "id": 123,
    "timestamp": "11.06.2026 15:00:00",
    "logLine": "2026.06.11 15:00:00 - EA initialized"
  }
]
```

**Authentifizierung:** Session-basiert (`JSESSIONID`). Muss vorab über `/api/login` oder `/api/demo-login` bezogen werden.

---


### REST API Auth Endpunkte (`/api/login`, `/api/demo-login`, `/api/logout`)

Diese Endpunkte dienen explizit externen Headless-Clients (wie der Replit App), um sich per REST/JSON anzumelden, ohne HTML-Seiten für CSRF-Tokens parsen zu müssen. Sie geben das `JSESSIONID` Cookie im Set-Cookie Header zurück.
Weitere Details hierzu befinden sich in der Dokumentation unter `replit/Replit_Erweiterung.md`.

---

## 2. Dashboard-Endpunkte

### GET `/`

Hauptdashboard. Zeigt alle Accounts gruppiert nach Sektionen. Erfordert Authentifizierung.

### GET `/open-trades`

Übersicht aller offenen Trades über alle Accounts. Erfordert Authentifizierung.

### GET `/account/{id}`

Detailansicht eines einzelnen Accounts. Erfordert Authentifizierung.

### GET `/report/{period}`

Trading-Berichte. `period` kann sein: `daily`, `weekly`, `monthly`.

### GET `/trade-comparison`

Trade-Vergleichsansicht zwischen REAL- und DEMO-Accounts.

### GET `/mobile/drawdown`

Mobile Drawdown-Übersicht (öffentlich zugänglich).

---

## 3. AJAX/JSON-Endpunkte

### GET `/api/equity-history/{accountId}`

Equity-Snapshots für den Chart eines Accounts.

**Response:** Array von Equity-Datenpunkten mit Zeitstempel, Equity und Balance.

---

### GET `/api/stats/magic-drawdowns`

Drawdown-Statistiken pro Magic Number über alle Accounts.

**Response:** Array von `MagicDrawdownItem` mit Account-Info, Magic Number, Drawdown in EUR und Prozent.

---

### GET `/api/report-chart/{period}`

Aggregierte Profit-Daten für Tages-/Wochen-/Monatscharts.

**Parameter:** `period` = `daily`, `weekly`, `monthly`

---

### GET `/api/trades/{ticket}/macro-history`

Ruft die historischen Kurskerzen (M5, M15, H1) für einen bestimmten geschlossenen Trade ab. 
Diese Daten werden direkt aus der Datenbank gelesen (welche vom MetaTrader EA befüllt wird).

**Parameter:**
- `accountId` (Long) - ID des Trading-Kontos
- `range` (String) - Gewünschter Zeitraum/Auflösung (`trade` für M5 Kerzen, `day` für M15 Kerzen, `week` für H1 Kerzen)

**Response:** Array von `Candle`-Objekten:
```json
[
  {
    "time": 1783326300000,
    "open": 4107.61,
    "high": 4108.20,
    "low": 4106.10,
    "close": 4107.00
  }
]
```

---

### POST `/api/mapping`

Magic Number Mapping per AJAX aktualisieren.

**Parameter:** `magicNumber` (Long), `customComment` (String)

---

### POST `/api/account/update`

Account-Details per AJAX aktualisieren (Name, Typ, Alarm-Konfiguration).

---

### POST `/api/test-siren`

Test der Homey-Sirene-Integration. Löst auch während einer Pause oder der Wochenend-Ruhe aus.

---

### POST `/api/siren-pause`

Sirene für 1 bis 5 Tage pausieren (nur ROLE_ADMIN). Sie schaltet sich danach selbst wieder ein.

**Parameter:** `days` (int, 1–5)

**Antwort:** `{"sirenPausedUntil": 1783326300000}` (Epoch-Millisekunden)

### POST `/api/siren-pause/clear`

Pause vorzeitig beenden (nur ROLE_ADMIN).

Den aktuellen Stand liefert `GET /api/stats/system-status` für Admins unter `server.sirenPausedUntil` (0 = Sirene aktiv).

---

## 4. Admin-Endpunkte (erfordert ROLE_ADMIN)

### GET `/admin`

Admin-Dashboard mit Account-Statistiken, Konfigurationsformularen und Benutzerverwaltung.

### POST `/admin/create-user`

Neuen Benutzer erstellen.

**Parameter:** `username`, `password`, `role` (ROLE_ADMIN/ROLE_USER), `allowedAccountIds` (optional)

### POST `/admin/update-user-accounts`

Account-Berechtigungen eines Benutzers aktualisieren.

**Parameter:** `userId` (Long), `allowedAccountIds` (optional)

### POST `/admin/delete-user`

Benutzer löschen.

**Parameter:** `userId` (Long)

### POST `/admin/sync-exemptions`

Sync-Ausnahmen setzen (Magic Numbers die vom Sync-Check ausgenommen werden).

**Parameter:** `magicNumbers` (String, kommagetrennt)

### POST `/admin/live-config`

Live-Indicator-Schwellwerte und Farben konfigurieren.

**Parameter:** `liveGreenMins`, `liveYellowMins`, `liveOrangeMins`, `liveColorGreen`, `liveColorYellow`, `liveColorOrange`, `liveColorRed`

### POST `/admin/log-retention`

Log-Aufbewahrungsdauer konfigurieren.

**Parameter:** `logLoginDays`, `logConnDays`, `logClientDays`

### POST `/admin/security`

Sicherheitseinstellungen konfigurieren.

**Parameter:** `secRateLimitEnabled`, `secRateLimitPerMin`, `secBruteForceEnabled`, `secBruteForceMaxAttempts`, `secBruteForceLockoutMins`, `secHeadersEnabled`, `secMaxSessions`, `secH2ConsoleEnabled`

### GET `/admin/logs`

Login-/Authentifizierungs-Logs anzeigen.

### GET `/admin/requests`

HTTP-Request-Logs anzeigen.

### GET `/admin/client-logs`

Client-Aktionslogs anzeigen.

**Optional:** `?accountId=12345678` zum Filtern nach Account.

---

## 5. Benutzer-Endpunkte

### GET `/profile`

Benutzerprofil anzeigen.

### POST `/profile/change-password`

Passwort ändern.

**Parameter:** `newPassword`, `confirmPassword`

---

## 6. Authentifizierung

### GET `/login`

Login-Seite.

### POST `/login`

Form-basierter Login (Spring Security). Brute-Force-Schutz aktiv.

### POST `/logout`

Abmelden und Sitzung beenden.

---

## 7. MqlKiScanner-Sync-Protokoll (`/api/kiscanner/*`)

Einmal-Sync des MqlKiScanner (Signal-Analyse-Tool, kein EA). Alle Aufrufe
erfordern den Header `X-User-Key` (API-Key eines Benutzers); Details und
Feldlisten: `Doku/MqlKiScanner_Integration.md`.

### GET `/api/kiscanner/ping`

Verbindungstest (Erreichbarkeit + Key). **Response:** `{"status":"ok","service":"MqlTradeMonitor","kiscannerApi":"v1"}`

### POST `/api/kiscanner/register`

Handshake/Sonderbehandlung — verlangt `client:"MqlKiScanner"` und
`protocolVersion:1` (sonst HTTP 400). Öffnet einen Sync-Lauf und liefert den
Dokumentenbestand für den clientseitigen SHA-256-Diff.

**Request:**
```json
{"client":"MqlKiScanner","protocolVersion":1,"scannerVersion":"0.1.0","signalCount":42}
```

**Response:** `{"status":"ok","runId":7,"serverTime":"…","documents":[{"docKey":"signal/2349227/03-gesamtbericht.pdf","sha256":"…"}],"signalIds":[…]}`

### POST `/api/kiscanner/signals`

Vollständiger Tabellen-Snapshot (Spiegel-Semantik: fehlende `signalId`s
werden gelöscht). **Response:** `{"status":"ok","stored":42,"deleted":1}`

### POST `/api/kiscanner/documents`

Ein PDF pro Aufruf (nur `application/pdf`, Magic-Byte-geprüft, 12-MB-Limit),
Upsert über `docKey`.

**Request (Auszug):**
```json
{"docKey":"signal/2349227/03-gesamtbericht.pdf","signalId":2349227,
 "group":"eigene","kind":"gesamtbericht","fileName":"03-gesamtbericht.pdf",
 "sha256":"…","sizeBytes":45123,"contentBase64":"JVBERi0xLjQ…"}
```

### POST `/api/kiscanner/complete` / POST `/api/kiscanner/abort`

Lauf abschließen (`{signals,documents,uploaded,skipped,bytes}`) bzw. im
Fehlerfall abbrechen (`{"reason":"…"}`).

### Browser-Endpunkte (Session-Login)

- `GET /api/kiscanner/status` — JSON für die Dashboard-Kachel.
- `GET /api/kiscanner/documents/{id}/view` — PDF inline.
- `GET /kiscanner` — Ansichtsseite (Tabelle, Charts, PDFs).

---

## 8. Öffentliche Ressourcen

Die folgenden Pfade sind ohne Authentifizierung zugänglich:
- `/api/**` - MetaTrader EA API (Einzelheiten: `SecurityConfig`)
- `/login` - Login-Seite
- `/css/**`, `/js/**` - Statische Ressourcen
- `/mobile/**` - Mobile Ansichten
