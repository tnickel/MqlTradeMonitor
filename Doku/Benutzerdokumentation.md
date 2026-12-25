# MQL Trade Monitor &mdash; Benutzerhandbuch

## 1. Einfuehrung

Der **MQL Trade Monitor** ist eine professionelle Monitoring-Plattform fuer MetaTrader 5 Trading-Konten. Dieses Handbuch fuehrt Sie durch alle Funktionen der Web-Oberflaeche.

**Was die Plattform bietet:**
- Zentrale Echtzeit-Uebersicht ueber alle Ihre MetaTrader-Konten
- Automatische Alarmierung bei kritischem Drawdown (E-Mail, Smart-Home-Sirene, Dashboard)
- Detaillierte Performance-Analyse pro Konto und Strategie (Magic Number)
- Automatischer Abgleich zwischen Real- und Demo-Konten (Sync-Check)
- Copy-Trading-Qualitaetsanalyse (Slippage, Ausfuehrungsverzoegerung)
- Tages-, Wochen- und Monatsberichte
- Vollstaendig konfigurierbar ueber das Admin-Panel

---

## 2. Erste Schritte

### 2.1 Server starten

```bash
java -jar server/target/trade-monitor-server-0.12.0.jar
```

Oeffnen Sie `http://localhost:8080` im Browser und melden Sie sich an.

### 2.2 MetaTrader 5 verbinden

1. Kopieren Sie `TradeMonitorClient.mq5` in das Verzeichnis `MQL5/Experts/`.
2. Kompilieren Sie den EA im MetaEditor (F7).
3. Unter *Extras > Optionen > Experten* die URL `http://localhost:8080` erlauben.
4. Ziehen Sie den EA auf einen Chart und aktivieren Sie "Auto-Trading".

Der Account erscheint nach wenigen Sekunden automatisch im Dashboard. Es ist keine manuelle Konfiguration noetig &mdash; der EA registriert sich selbststaendig.

---

## 3. Dashboard

Das Dashboard (`/`) ist die Startseite und bietet einen sofortigen Ueberblick ueber alle verbundenen Accounts.

### 3.1 Account-Kacheln

Jeder Account wird als Kachel mit folgenden Informationen dargestellt:

- **Live-Status-Indikator** (farbiger Punkt):
  - **Gruen:** Account ist online und aktuell
  - **Gelb:** Letzte Aktualisierung liegt etwas zurueck
  - **Orange:** Letzte Aktualisierung liegt laenger zurueck
  - **Rot:** Account ist offline
  - Die Schwellwerte und Farben sind im Admin-Panel konfigurierbar.
- **Metriken:** Balance, Equity, Tagesprofit, Gesamtprofit, Anzahl offener Trades
- **Alarm-Anzeige:** Bei ausgeloestem Open-Profit-Alarm wird die Kachel rot markiert

### 3.2 Report-Kacheln

Direkt im Dashboard werden kompakte Tages-, Wochen- und Monats-Profit-Charts als eigene Kacheln angezeigt. Diese geben einen schnellen visuellen Ueberblick ueber die Performance aller Accounts.

### 3.3 Layout anpassen

Das Dashboard-Layout ist vollstaendig personalisierbar:

1. Klicken Sie oben rechts auf **"Layout bearbeiten"**.
2. **Sektionen:**
   - *Neue Sektion:* Klicken Sie auf `+ Neue Sektion`.
   - *Umbenennen:* Klicken Sie auf den Sektions-Titel.
   - *Loeschen:* Klicken Sie auf das Muelleimer-Symbol (Accounts werden verschoben).
3. **Drag & Drop:** Ziehen Sie Account-Kacheln in die gewuenschte Sektion oder Reihenfolge.
4. Klicken Sie auf **"Speichern"** &mdash; das Layout wird serverseitig persistiert.

### 3.4 Globales Alarm-Banner
Sollte die Trade-Synchronisation fehlschlagen (z. B. ein Trade wurde auf dem Real-Account geöffnet, aber kein entsprechender MetaTrader-Client gefunden), erscheint oben ein auffälliges rotes Banner: "WARNUNG: Trade Sync Fehler".

### 3.5 System Status & Wartungsmodus
Das Dashboard verfügt über eine permanente System-Status-Kachel, die Auskunft über den Gesundheitszustand des Servers liefert. Befindet sich der Server durch kürzliche Wartungsarbeiten (z.B. Einspielen von Updates auf dem Contabo-Server) im Wartungsmodus, erscheint ein massives rotes Banner **"🔥 WARTUNGSMODUS AKTIV"** auf der Hauptseite. In dieser Zeit bleiben bestehende MetaTrader-Verbindungen unangetastet, jedoch können Daten im Dashboard leicht verzögert dargestellt werden. Die Kachel verfärbt sich passend dazu blau mit der Kennzeichnung "⚙️ Wartungsmodus".

### 3.6 Sirene pausieren
An Feiertagen oder bei Wartungsarbeiten kann ein Admin die Sirene vorübergehend stummschalten: System-Status-Kachel anklicken → **"🔕 Sirene pausieren"** → **1 bis 5 Tage** wählen.

- Ein Tag entspricht 24 Stunden ab dem Klick. Das Ende steht danach über den Buttons ("Sirene pausiert bis …").
- Danach schaltet sich die Sirene **automatisch wieder ein**, auch nach einem Server-Neustart. Besteht dann noch ein Alarm, ertönt sie innerhalb einer Minute.
- **"🔔 Sirene jetzt wieder einschalten"** beendet die Pause vorzeitig.
- Die Pause gilt für **alle** Alarmquellen, betrifft aber nur die Sirene: E-Mail, Telegram und Dashboard melden weiter. "Sirene Testen" funktioniert auch während der Pause.

---

## 4. Offene Trades

Die Ansicht `/open-trades` fasst **alle offenen Positionen** aller Accounts in einer Tabelle zusammen.

- **Sortierung:** Echtgeld-Konten (REAL) werden priorisiert oben angezeigt.
- **Gesamtsummen:** Aggregierte Equity und Profit ueber alle Accounts.
- **Spalten:** Account-Name, Ticket, Symbol, Typ (Buy/Sell), Volumen, Profit, Swap, Magic Number, Kommentar.
- **Farbkodierung:** Positiver Profit gruen, negativer rot.

---

## 5. Account-Details

Klicken Sie auf eine Account-Kachel im Dashboard, um zur Detailansicht zu gelangen.

### 5.1 Uebersichts-Chart

Ein ueberlagerten Chart mit zwei Y-Achsen:
- **Balance** (linke Achse, blau): Rekonstruiert aus geschlossenen Trades.
- **Equity** (rechte Achse, gelb): Aus periodischen Equity-Snapshots (1x pro Minute).

Divergenzen zwischen Balance und Equity sind sofort sichtbar.

### 5.2 Offene Positionen

Liste der aktuell offenen Trades mit **Sync-Status**:
- **MATCHED** (gruen): Trade existiert auf Real- und Demo-Konto.
- **WARNING** (rot): Trade nur auf einem Konto gefunden.
- **EXEMPTED** (orange): Magic Number ist vom Sync-Check ausgenommen.

### 5.3 Performance nach Strategie (Magic Number)

Detaillierte Aufschluesselung pro Trading-Strategie:
- **Interaktive Profit-Kurven** pro Magic Number
- **Metriken:** Offener/geschlossener Profit, Swap, Commission, gehandelte Symbole
- **Drawdown:** Maximaler Drawdown in EUR und Prozent
- **Magic Number Mapping:** Kryptische Nummern koennen im Admin-Bereich mit lesbaren Namen versehen werden

### 5.4 Trade-Historie

Chronologische Liste aller geschlossenen Trades mit konfigurierbarem Zeitraum-Filter:

| Filter | Zeitraum |
|---|---|
| Heute | Aktueller Tag |
| 1 Woche | Letzte 7 Tage |
| 1 Monat | Letzte 30 Tage |
| Dieser Monat | Aktueller Kalendermonat |
| 6 Monate | Letzte 180 Tage |
| Dieses Jahr | Aktuelles Kalenderjahr |
| 1 Jahr | Letzte 365 Tage |
| Alles | Gesamte Historie |

Der gewaehlte Filter wird pro Account im Browser gespeichert.

### 5.5 Drawdown-Analyzer

Der **Drawdown-Analyzer** ist ein spezialisiertes Analysetool in der Detailansicht Ihres Kontos. Es ermöglicht eine tiefgehende Untersuchung der historischen Drawdown-Perioden sowie der Hebel- und Lot-Auslastung.

- **Drei synchronisierte Subplots:**
  1. **Underwater Drawdown (Rot):** Zeigt den historischen prozentualen Drawdown bezogen auf das jeweilige Allzeithoch (HWM).
  2. **Effektiver Hebel (Orange):** Berechnet als das gesamte offene Positionsvolumen (Notional) dividiert durch den Kontosaldo. Quote-Währungen wie JPY, CAD, CHF, GBP etc. werden hierbei automatisch anhand von Wechselkursen in die Kontowährung (EUR/USD) umgerechnet, um Skalierungsfehler zu vermeiden.
  3. **Offene Lotsize (Cyan):** Zeigt die Summe aller offenen Kontrakte (Lots) über den Verlauf.
- **Hebel-Limit konfigurieren:** Sie können den Hebel des Brokers manuell konfigurieren (z. B. `1:20` für Pepperstone-Konten, `1:500` für Tickmill) und persistent speichern. Das Limit wird direkt als Referenzlinie im Hebel-Diagramm angezeigt.
- **Detaillierter Hover-Tooltip:** Beim Bewegen der Maus über das Diagramm werden die exakten Snapshot-Werte angezeigt:
  - Exakte Drawdown-Tiefe in %
  - Equity und Allzeithoch (Peak)
  - Effektiver Hebel inklusive absolutem Positionsvolumen in Kontowährung (z. B. `1:2.5 (ca. 40.000 EUR Vol.)`)
  - Offene Lotsize
- **Drawdown-Historientabelle:** Listet alle identifizierten Drawdown-Perioden chronologisch auf, inklusive Dauer (Rückgansphase und Erholungsphase in Tagen), maximaler Tiefe in EUR und % sowie dem Status (Laufend oder Erholt). Ein Klick auf eine Periode markiert diese farblich im Diagramm.

---

## 6. Berichte

Unter `/report/{period}` finden Sie aggregierte Performance-Reports:

- **Tagesbericht** (`/report/daily`): Profit pro Tag
- **Wochenbericht** (`/report/weekly`): Profit pro Woche
- **Monatsbericht** (`/report/monthly`): Profit pro Monat

Jeder Bericht enthaelt interaktive Charts und tabellarische Aufschluesslung pro Account und Magic Number.

---

## 7. Trade-Vergleich (Copy-Trading-Analyse)

Die Ansicht `/trade-comparison` analysiert die Qualitaet des Copy-Tradings zwischen Real- und Demo-Accounts:

- **Automatisches Matching:** Geschlossene Trades werden zwischen REAL und DEMO zugeordnet.
- **Delay-Messung:** Ausfuehrungsverzoegerung in Sekunden (Open/Close).
- **Slippage-Berechnung:** Preisabweichung zwischen Real- und Demo-Ausfuehrung.
- **Status:** MATCHED oder NOT FOUND fuer jeden Trade.

---

## 8. Mobile Drawdown-Ansicht

Unter `/mobile/drawdown` finden Sie eine fuer Smartphones optimierte Ansicht:

- Ranking aller aktiven Strategien (Magic Numbers) nach Drawdown-Schwere
- Account-Name, Typ (REAL/DEMO), Magic Number mit zugewiesenem Namen
- Aktueller Drawdown in EUR und Prozent

Diese Seite ist ohne Login zugaenglich &mdash; ideal fuer schnelle Kontrolle unterwegs.

---

## 9. Open-Profit-Alarm

Das Alarm-System ueberwacht automatisch alle Konten und warnt bei kritischem Drawdown.

### 9.1 Konfiguration (pro Account)

Im Dashboard koennen Sie fuer jeden Account individuelle Alarmgrenzen setzen:

- **Absoluter Schwellwert:** Alarm wenn Open Profit unter Betrag faellt (z.B. -5000 EUR)
- **Prozentualer Schwellwert:** Alarm wenn Drawdown ueber Prozentsatz der Balance steigt (z.B. 10%)

### 9.2 Was passiert bei Alarm?

1. Die Account-Kachel im Dashboard wird rot markiert.
2. Ein globales Alarm-Banner erscheint oben auf der Seite.
3. Eine E-Mail-Benachrichtigung wird versendet (wenn SMTP konfiguriert).
4. Die Homey-Sirene wird ausgeloest (wenn Homey konfiguriert).

Der Alarm setzt sich automatisch zurueck, sobald die Bedingung nicht mehr zutrifft (Latch-Logik).

### 9.3 KI-gestuetzte Risiko-Analyse & Alarmsystem

Zusaetzlich zu den klassischen Schwellwert-Alarmen bietet die Plattform eine KI-gestuetzte Analyse der offenen Trades. Hierbei werden die aktuellen Positionen unter Beruecksichtigung definierter Strategievorgaben bewertet.

#### 9.3.1 Konfiguration
Die KI-Analyse kann fuer jeden Account in der jeweiligen Detailansicht individuell eingerichtet werden:
- **Aktivierung:** Ueber eine Checkbox kann die Prompt-Analyse fuer das jeweilige Konto ein- oder ausgeschaltet werden.
- **Benutzerdefinierter Prompt:** Im Textfeld kann ein individueller Analyse-Prompt hinterlegt werden. Ist dieses Feld leer, wird der globale System-Prompt der Plattform als Standard herangezogen.
- **Globale Einstellungen:** Administratoren koennen im Admin-Bereich das zu verwendende KI-Modell (z. B. `google/gemini-2.5-flash` oder `x-ai/grok-2`) sowie den globalen System-Prompt konfigurieren.

#### 9.3.2 Datenuebergabe an die KI
Bei der Ausfuehrung der Analyse uebermittelt der Server folgende Informationen an das KI-Modell (via OpenRouter API):
- Kontoinformationen: Name, Broker, Waehrung, Kontostand (Balance), aktuelles Eigenkapital (Equity) sowie der offene Gewinn oder Verlust.
- Liste der offenen Trades: Ticketnummer, Handelssymbol, Richtung (BUY/SELL), Losgroesse (Volume), Einstiegskurs, aktueller Profit/Loss, Swap, Magic Number, Eroeffnungszeit und der Trade-Kommentar.
- Die spezifischen Beurteilungskriterien des Accounts sowie die allgemeinen System-Prompts.

#### 9.3.3 Risikoampel und Alarmausloesung
Das KI-Modell bewertet das Risiko auf Deutsch und gibt eine detaillierte Analyse im Markdown-Format zurueck. Die Bewertung soll mit einer Risikoampel eingeleitet werden.
Das System scannt das Ergebnis der Analyse nach bestimmten kritischen Schluesselwoertern. Ein KI-Alarm wird ausgeloest, wenn der Text eines der folgenden Muster enthaelt:
- Das rote Ampelsymbol: 🔴
- Den Text: KRITISCHER ALARM
- Den Text: REISSLEINE ZIEHEN
- Den Text: CRITICAL ALARM

#### 9.3.4 UI-Verhalten bei KI-Alarm
Wenn ein KI-Alarm aktiv ist, reagiert die Web-Oberflaeche wie folgt:
- Die entsprechende Kachel auf dem Dashboard wird durch ein abwechselndes rot-weisses Blinken optisch hervorgehoben.
- Oben auf dem Dashboard und in der Detailansicht wird ein permanentes rotes Warnbanner eingeblendet, das auf den kritischen Zustand hinweist.
- In der mobilen Ansicht wird der betroffene Account ebenfalls durch Warnhinweise und Pulsieren markiert.

Ueber die Schaltflaeche "Offene Trades bewerten" in den Account-Details kann die Analyse jederzeit manuell gestartet werden. Das Ergebnis der Analyse wird auf der Detailseite dauerhaft gespeichert und mit einem Zeitstempel versehen.

---

## 10. Benutzerprofil

Unter `/profile` koennen Sie Ihr Passwort aendern:

1. Neues Passwort eingeben und bestaetigen.
2. Klick auf "Passwort aendern".

---

## 11. Admin-Bereich

Der Admin-Bereich (`/admin`) ist nur fuer Benutzer mit der Rolle ADMIN zugaenglich.

### 11.1 Datenbank-Statistiken

Uebersicht pro Account: Anzahl offener/geschlossener Trades, Datumsbereiche, Gesamtprofit.

### 11.2 Magic Number Mapping

Weisen Sie Magic Numbers lesbare Strategie-Namen zu:
1. Magic Number in der Liste finden.
2. Namen im Feld "Custom Comment" eingeben.
3. "Speichern" klicken.

Der Name erscheint ueberall: in Charts, Tabellen, Berichten und der mobilen Ansicht.

### 11.3 Benutzerverwaltung

- **Benutzer erstellen:** Benutzername, Passwort, Rolle (ADMIN/USER).
- **Account-Berechtigungen:** Pro Benutzer festlegen, welche Accounts sichtbar sind.
- **Benutzer loeschen:** Entfernt den Account dauerhaft.

### 11.4 Live-Indicator

Konfigurieren Sie die Schwellwerte (in Minuten) und Farben fuer die Online-Status-Anzeige im Dashboard.

### 11.5 E-Mail-Konfiguration

SMTP-Einstellungen fuer E-Mail-Benachrichtigungen:
- Server (Host, Port), Zugangsdaten (Benutzer, Passwort)
- Absender- und Empfaengeradresse
- Taegliches Sendelimit (verhindert Spam bei Daueralarmen)
- **Test-E-Mail-Funktion** zum Pruefen der Konfiguration

### 11.6 Homey Smart-Home Integration

Konfiguration der Webhook-Anbindung fuer Sirenen-Alarme:
- Homey-ID und Event-Name
- Trigger-Quellen (Sync-Warnung, API, Profit-Alarm / Drawdown)
- Wiederholungen und Alarm-Delay
- **Test-Sirene-Funktion** zum Pruefen der Anbindung

### 11.7 Sync-Ausnahmen

Magic Numbers, die vom automatischen Sync-Check ausgenommen werden sollen (kommagetrennt). Diese Trades erhalten den Status EXEMPTED statt WARNING.

### 11.8 Log-Aufbewahrung

Konfigurierbare Aufbewahrungsdauer fuer verschiedene Log-Typen (Login, Verbindung, Client).

### 11.9 Sicherheitseinstellungen

Alle Security-Parameter sind live konfigurierbar:

| Parameter | Beschreibung |
|---|---|
| Rate-Limiting | Anfragen pro Minute, pro IP |
| Brute-Force-Schutz | Max. Fehlversuche und Sperrdauer in Minuten |
| Security-Headers | CSP, HSTS, X-Frame-Options etc. |
| Max Sessions | Gleichzeitige Sitzungen pro Benutzer |
| H2-Konsole | Datenbank-Konsole aktivieren/deaktivieren |

### 11.10 Logs einsehen
Direkt im Admin-Bereich lassen sich Logs sichten (u. a. `server.log`, Fehlermeldungen von EAs und HTTP-Requests). Diese können gefiltert und nach Datum durchsucht werden, was das Debugging erheblich vereinfacht. Eine Heatmap-Visualisierung hilft zudem, Aktivitäts-Muster der MetaTrader Clients auf einen Blick zu erkennen.

### 11.11 Server Health & Netzwerk-Überwachung
Unter **"Server Health"** bietet TradeMonitor eine tiefgehende Gesundheitsüberwachung der Server-Infrastruktur. 
- **Ressourcen:** Überwachung von RAM-Auslastung, Speicherplatz (Disk), und CPU-Last.
- **Größenstatistiken:** Anzeige detaillierter Größen (H2-Datenbank `trademonitor.mv.db`, WAR-Files).
- **Netzwerk-Verfügbarkeit / Timeline:** Eine optisch ansprechende interaktive Verlaufsanzeige dokumentiert lückenlos, wann der Server "Online", "Offline" oder im "Wartungsmodus" war.
  - Der zeitliche Horizont ("24h", "1W", "1M", "6M") lässt sich nativ in der Oberfläche umschalten.
  - Ein Klick auf *"📋 Detailliertere Infos"* öffnet ein visuell aufbereitetes Popup inklusive stufenlosem Zoom für die Timeline-Log-Ereignisse (inkl. Hover-Tooltips) und chronologischer Tabelle.

---

## 12. Haeufige Fragen & Problemloesungen

| Problem | Loesung |
|---|---|
| Datenbank beim Start gesperrt | Task Manager: Java-Prozess beenden, neu starten |
| EA kann nicht verbinden | MT5: Extras > Optionen > Experten > Server-URL erlauben |
| Equity-Kurve leer | Nach ca. 1 Minute hat der Server genug Snapshots gesammelt |
| Account erscheint nicht | "Auto-Trading" im MT5 aktiviert? EA auf Chart? |
| E-Mail-Alarm kommt nicht | SMTP-Einstellungen im Admin pruefen, Test-E-Mail senden |
| Sync-Warnung obwohl korrekt | Magic Number unter Sync-Ausnahmen im Admin eintragen |
| Dashboard-Layout zurueckgesetzt | Wurde das Layout nach Aenderung gespeichert? |
| Zu viele Alarm-E-Mails | Taegliches Sendelimit im Admin-Panel reduzieren |
