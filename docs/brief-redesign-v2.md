# Implementation Brief: Redesign v2, Welle 1

Stand: 25.12.2026. Grundlage: Yannics Auftrag vom 25.12.2026, `docs/audit-redesign-v2.md`, Code von 0.1.107. Dieses Dokument ändert keinen App-Code.

**So liest du es:** Kapitel 0, 1 und 6 sind für Yannic. Die Kapitel 2 bis 5 sind die technische Vorgabe für die Pull Requests.

**Belegstand**
- **Nachgerechnet:** Die 4-Stunden-Kerzen sind neu aus den Minutendaten erstellt und stimmen in allen 32'827 Zeilen überein. Der Datenbank-Umbau aus 3.3 lief mit 300 erfundenen Trades in SQLite, Anzahl und Ergebnis pro Konto blieben gleich. Der Kotlin-Code in 2.2 und 5.2 ist kompiliert und mit den Tabellen dort ausgeführt.
- **Nicht geprüft:** Der Umbau in Room selbst, das läuft erst in GitHub Actions. Bitpanda mit einem echten Schlüssel `[VERIFY IN CODE]`.

---

## 0. Was gilt

| Thema | Entscheid von Yannic (25.12.2026) |
|---|---|
| Aufbau | Chart zuerst. **Ein** Chart für Live und Replay, daneben Konto und Wissen |
| Bücher | Eigene Lektionen plus Sprung in die eigenen PDFs. Die PDFs bleiben strikt auf dem Gerät, nie im Repo, im Build oder in der Sicherung |
| Konten | Replay und Live getrennt |
| Vorgehen | Drei Wellen, jede in mehrere Pull Requests geschnitten. Datenbank, Mechanik und Oberfläche bleiben getrennt |
| Gestrichen | Zweiter Replay-Chart, geschätztes Delta (Käufe minus Verkäufe) |
| Geparkt | Feinschliff an bestehenden Screens vor Welle 2 |
| Bedingung | Offene Fragen zuerst, dann Code |

### Die drei Wellen

| Welle | Inhalt | Sichtbar in der App |
|---|---|---|
| **1. Datenbasis** | USE, 4-Stunden-Kerzen, Bitpanda, Datenbank v3 mit Sicherung v3 | Fast nichts, nur der Wechsel zwischen Live- und Replay-Konto |
| **2. Skelett und Mechanik** | Drei Bereiche, Farben und Formen, Margin, mehrere Positionen, Auftragsblatt, Liquidation | Neues Grundgerüst, Handeln mit Hebel im Replay |
| **3. Chart und Wissen** | Chart-Fundament und Werkzeuge, Sprung vom Chart ins Kapitel, Lektionen prüfen, PDFs öffnen | Der volle Chart und die Bibliothek |

**Lesart zur Reihenfolge** `[ASSUMPTION]`: Das Replay braucht schon in Welle 2 einen Chart. Es verwendet dort die bestehende Komponente `CandleChart`, die Simulator und Demokonto heute schon teilen. Welle 3 baut dieselbe Komponente aus. So entsteht nie ein zweiter Chart.

---

## 1. Offene Fragen vor dem ersten Code

| Nr. | Frage | Empfehlung | Blockiert |
|---|---|---|---|
| **F1** | Stimmt die Definition von USE in Kapitel 2? | Unberührtes Hoch oder Tief, bereinigt schon beim Berühren | PR 1.5 |
| **F2** | Was passiert mit deinem heutigen gemischten Demokonto? | Aufteilen: Live-Trades ins Live-Konto, Simulator-Trades ins Replay-Konto. Alle Ergebnisse bleiben, aber der Kontostand teilt sich auf | PR 1.4 |
| **F3** | In welcher Währung läuft das Replay-Konto? Die Bitcoin-Geschichte ist in Dollar | Dollar. Eine Umrechnung mit einem erfundenen Wechselkurs wäre falsch. Bisherige Simulator-Ergebnisse werden 1:1 übernommen, es ist Spielgeld auf umgerechneten Kursen | PR 1.4 |
| **F4** | Funktioniert dein Bitpanda-Schlüssel auf dem Handy? Anleitung in 4.3 | Testen, nur die Meldung zurückgeben | PR 1.3 zum Teil |

Die PRs 1.1 und 1.2 hängen von keiner dieser Fragen ab. Sie starten trotzdem erst nach deiner Freigabe des Briefs.

---

## 2. USE: Definition

### 2.1 Regel `[ASSUMPTION]`, bis Yannic F1 bestätigt

**USE = Unberührtes Swing-Extrem.** Ein markantes Hoch oder Tief, das der Kurs seither nicht mehr erreicht hat. Der Begriff steht weder im Repo noch in den drei Büchern, die Deutung stammt aus dem Audit.

| Punkt | Festlegung |
|---|---|
| Swing-Hoch | Das Hoch liegt über den Hochs der 5 Kerzen davor und wird in den 5 Kerzen danach nicht übertroffen. Swing-Tief spiegelverkehrt |
| Bestätigung | Erst wenn die 5 Kerzen danach geschlossen sind. Vorher zeigt die App nichts, sonst wüsste sie im Replay mehr als du |
| Bereinigt | Sobald ein Docht den Preis genau erreicht oder überschreitet |
| Zusatz | Danach unterscheidet die App: **abgewiesen** (Schlusskurs wieder diesseits) oder **durchbrochen** (Schlusskurs jenseits) |
| Zeiteinheit | Gilt immer für die gerade gezeigte Zeiteinheit |
| Aussage | Die App nennt es eine Beobachtung, kein Kursziel und kein Signal |

**Warum 5 Kerzen und warum der Docht?** Ausgezählt auf den 4-Stunden-Kerzen vom 1.1.2020 bis 23.12.2026:

| Kerzen je Seite | Extreme pro Tag | Zurzeit unberührt | Mittlere Dauer bis zur Berührung | Innert 7 Tagen berührt |
|---|---|---|---|---|
| 2 | 1.7 | 159 | 9 Kerzen | 77 % |
| 3 | 1.2 | 135 | 13 Kerzen | 72 % |
| **5** | **0.8** | **98** | **19 Kerzen** | **65 %** |
| 10 | 0.4 | 64 | 37 Kerzen | 50 % |

- Mit 5 Kerzen sieht man auf einem Bildschirm mit 150 Kerzen rund 20 Extreme. Weniger wären zu lückenhaft, mehr unleserlich.
- Bei rund der Hälfte der ersten Berührungen liegt der Schlusskurs **nicht** jenseits des Extrems. Docht und Schlusskurs ergeben also oft ein anderes Bild. Darum hält die App beides fest.
- Die Quote «innert 7 Tagen berührt» ist kein Vorteil beim Handeln. Kurse kommen auch zufällig oft an alte Stellen zurück.

**Alternative**, falls du es anders meinst: unfertiges Extrem («Poor High», «Poor Low»). Das braucht ein Marktprofil aus Minutendaten und wäre ein eigenes Vorhaben.

### 2.2 Vorgabe für den Code

Datei `domain/SwingExtremes.kt`, reine Rechenlogik ohne Android:

```kotlin
data class SwingExtreme(val index: Int, val price: Double, val isHigh: Boolean, val state: ExtremeState, val touchedAt: Int?)

enum class ExtremeState { UNTOUCHED, REJECTED, BROKEN }

/** Nur aus aufgedeckten Kerzen. Ein Extrem zählt erst, wenn [reach] Kerzen danach geschlossen sind. */
fun swingExtremes(candles: List<Candle>, reach: Int = 5): List<SwingExtreme> =
    (reach until candles.size - reach).flatMap { i ->
        listOf(true, false).mapNotNull { isHigh ->
            val s = if (isHigh) 1 else -1
            fun edge(j: Int) = if (isHigh) candles[j].high else candles[j].low
            val isSwing = (i - reach until i).all { (edge(i) - edge(it)) * s > 0 } &&
                (i + 1..i + reach).all { (edge(i) - edge(it)) * s >= 0 }
            if (!isSwing) return@mapNotNull null
            val touched = (i + reach + 1..candles.lastIndex).firstOrNull { (edge(it) - edge(i)) * s >= 0 }
            val state = when {
                touched == null -> ExtremeState.UNTOUCHED
                (candles[touched].close - edge(i)) * s > 0 -> ExtremeState.BROKEN
                else -> ExtremeState.REJECTED
            }
            SwingExtreme(i, edge(i), isHigh, state, touched)
        }
    }
```

**Tests:** künstliche Reihe mit bekanntem Ergebnis, zwei gleiche Hochs nebeneinander (das erste zählt), Berührung auf den Rappen genau, abgewiesen und durchbrochen, weniger als 11 Kerzen ergibt eine leere Liste. Wichtigster Test: Das Ergebnis für die ersten n Kerzen ändert sich nicht, wenn später Kerzen dazukommen, ausser ein unberührtes Extrem wird berührt oder ein neues kommt hinzu.

**Nicht in Welle 1:** die Anzeige im Chart. Sie kommt mit den Ebenen in Welle 3.

---

## 3. Datenbank v2 → v3

### 3.1 Was sich ändert

| Tabelle | Schritt | Grund |
|---|---|---|
| `card_progress`, `quiz_session`, `quiz_answer`, `sim_session`, `sim_trade`, `sim_drawing` | unverändert | Die 24 geführten Übungen laufen weiter wie bisher, mit Hebel 1x |
| `demo_account` | wird zu `account` | Art (Live oder Replay) und Währung fehlen, die Nummer reicht nicht mehr als Schlüssel |
| `demo_trade` | wird zu `position` | SL und TP müssen leer sein dürfen, dazu Hebel, Margin, Liquidation |
| `account_deposit` | neu | Aufladen als eigene Buchung, damit eine Einzahlung nie als Gewinn zählt |
| `trade_order` | neu | Limit und Stop bleiben liegen, bis sie ausgeführt oder gelöscht werden |
| `replay_session` | neu | Merkt sich, an welcher Stelle der Geschichte ein Replay steht |

**Abweichung vom Audit:** Journal, Notizen und Zeichnungen im Chart kommen nicht in v3, sondern als eigene Migration in Welle 3. Der heikle Teil ist der Umbau bestehender Tabellen, und der passiert hier einmal. Zusätzliche leere Tabellen sind später gefahrlos, und ihre Felder wären heute geraten.

### 3.2 Entities und Regeln

```kotlin
enum class AccountKind { LIVE, REPLAY }
enum class Currency { CHF, USD }
enum class OrderType { MARKET, LIMIT, STOP }
enum class OrderStatus { PENDING, FILLED, CANCELLED, REJECTED }
enum class ExitReason { STOP_LOSS, TAKE_PROFIT, MANUAL, END_OF_DATA, LIQUIDATION } // LIQUIDATION neu, am Ende
```

- **Schlüssel des Kontos:** `id = "$kind-$number"`, zum Beispiel `LIVE-1`. So entsteht auf jedem Gerät dieselbe ID, und eine alte Sicherung passt nach dem Umbau weiterhin dazu.
- **Kontostand** = `startBalance` + Summe `account_deposit.amount` + Ergebnisse geschlossener Positionen. Er wird nie gespeichert, sondern immer berechnet.
- **Aufladen:** `amount` ist immer grösser als 0. **Zurücksetzen** legt wie heute ein Konto mit der nächsten Nummer an, das alte bleibt erhalten.
- **`position.replayId`** ist leer bei Live-Trades und bei geführten Übungen. Eine Übung behält dieselbe `id` wie ihr `sim_trade`.
- **`feeRate`** steht bei jeder Position. Ändern wir die angenommene Gebühr später, bleiben alte Ergebnisse gleich.
- **`liquidationPrice`** ist leer bei allen übernommenen Trades. Sie werden also nie nachträglich liquidiert.
- **Zeichen für offen:** `closedAt IS NULL`. Alle Zeitpunkte sind UTC-Millisekunden, im Replay die Zeit der Kerze.
- **Teilverkäufe** sind nicht vorgesehen. Sie liessen sich später als zwei Positionen abbilden, ohne Umbau.

### 3.3 Migration (in SQLite ausgeführt)

Room führt eine Migration in einer Transaktion aus, also ganz oder gar nicht `[VERIFY IN CODE]`, Test M4 prüft genau das. Der Text der `CREATE`-Befehle muss mit der von Room erzeugten Datei `app/schemas/…/3.json` übereinstimmen.

```sql
CREATE TABLE IF NOT EXISTS `account` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `number` INTEGER NOT NULL, `currency` TEXT NOT NULL, `startBalance` REAL NOT NULL, `openedAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`));
CREATE UNIQUE INDEX IF NOT EXISTS `index_account_kind_number` ON `account` (`kind`, `number`);
CREATE TABLE IF NOT EXISTS `account_deposit` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `amount` REAL NOT NULL, `at` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`accountId`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION );
CREATE INDEX IF NOT EXISTS `index_account_deposit_accountId` ON `account_deposit` (`accountId`);
CREATE TABLE IF NOT EXISTS `replay_session` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `dataset` TEXT NOT NULL, `timeframe` TEXT NOT NULL, `startTime` INTEGER NOT NULL, `currentTime` INTEGER NOT NULL, `hidden` INTEGER NOT NULL, `startedAt` INTEGER NOT NULL, `finishedAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`accountId`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION );
CREATE INDEX IF NOT EXISTS `index_replay_session_accountId` ON `replay_session` (`accountId`);
CREATE TABLE IF NOT EXISTS `trade_order` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `replayId` TEXT, `market` TEXT NOT NULL, `type` TEXT NOT NULL, `direction` TEXT NOT NULL, `quantity` REAL NOT NULL, `leverage` INTEGER NOT NULL, `reserved` REAL NOT NULL, `triggerPrice` REAL, `stopLoss` REAL, `takeProfit` REAL, `status` TEXT NOT NULL, `placedAt` INTEGER NOT NULL, `checkedUntil` INTEGER NOT NULL, `doneAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`accountId`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`replayId`) REFERENCES `replay_session`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION );
CREATE INDEX IF NOT EXISTS `index_trade_order_accountId_status` ON `trade_order` (`accountId`, `status`);
CREATE INDEX IF NOT EXISTS `index_trade_order_replayId` ON `trade_order` (`replayId`);
CREATE TABLE IF NOT EXISTS `position` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `replayId` TEXT, `market` TEXT NOT NULL, `direction` TEXT NOT NULL, `quantity` REAL NOT NULL, `entry` REAL NOT NULL, `leverage` INTEGER NOT NULL, `margin` REAL NOT NULL, `feeRate` REAL NOT NULL, `liquidationPrice` REAL, `stopLoss` REAL, `takeProfit` REAL, `openedAt` INTEGER NOT NULL, `checkedUntil` INTEGER NOT NULL, `exit` REAL, `exitReason` TEXT, `ambiguous` INTEGER NOT NULL, `closedAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`accountId`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`replayId`) REFERENCES `replay_session`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION );
CREATE INDEX IF NOT EXISTS `index_position_accountId_closedAt` ON `position` (`accountId`, `closedAt`);
CREATE INDEX IF NOT EXISTS `index_position_replayId` ON `position` (`replayId`);
INSERT INTO `account` SELECT 'LIVE-' || `number`, 'LIVE', `number`, 'CHF', `startBalance`, `openedAt`, `updatedAt` FROM `demo_account`;
INSERT INTO `account` SELECT 'REPLAY-' || `number`, 'REPLAY', `number`, 'USD', `startBalance`, `openedAt`, `updatedAt` FROM `demo_account`;
INSERT INTO `position` SELECT t.`id`, CASE t.`source` WHEN 'LIVE' THEN 'LIVE-' ELSE 'REPLAY-' END || t.`account`, NULL, t.`market`, t.`direction`, t.`quantity`, t.`entry`, 1, t.`quantity` * t.`entry`, 0.001, NULL, t.`stopLoss`, t.`takeProfit`, t.`openedAt`, t.`checkedUntil`, t.`exit`, t.`exitReason`, COALESCE((SELECT s.`ambiguous` FROM `sim_trade` s WHERE s.`id` = t.`id`), 0), t.`closedAt`, t.`updatedAt` FROM `demo_trade` t;
DROP TABLE `demo_trade`;
DROP TABLE `demo_account`;
```

- **Kontrolle vor dem Löschen:** Direkt vor den beiden `DROP TABLE` vergleicht der Code die Anzahl Zeilen in `demo_trade` und `position`. Stimmt sie nicht, wirft er eine Ausnahme, und die alte Datenbank bleibt, wie sie war.
- `fallbackToDestructiveMigration` bleibt verboten. Der Weg 1 → 2 → 3 muss ebenso funktionieren.
- **Ein Weg zurück ist ausgeschlossen:** Android installiert keine ältere Version über eine neuere. Ein Fehler nach dem Release wird darum mit einer neuen Version behoben, nie durch Zurücknehmen des PRs. Bis zum Merge ist der PR gefahrlos rücknehmbar.

### 3.4 Sicherung, Version 3

- `FORMAT_VERSION = 3`. `UserData` erhält `accounts`, `deposits`, `replays`, `orders`, `positions` und verliert `demoAccounts`, `demoTrades`.
- **Alte Dateien:** Version 1 und 2 werden über eine eigene Klasse `UserDataV2` gelesen und mit derselben Regel umgewandelt wie in 3.3. `updatedAt` bleibt dabei gleich, dadurch ändert ein Import derselben Daten nichts.
- `ambiguous` kommt auch dort aus dem `sim_trade` mit gleicher ID.
- **Prüfung der Datei:** eindeutige IDs, und jeder Verweis auf Konto oder Replay hat einen Eintrag. `id` und `kind-number` müssen zusammenpassen.
- **Reihenfolge beim Import:** Konten, Einzahlungen, Replays, Aufträge, Positionen. Der Import enthält weiterhin keinen Löschbefehl.
- **PDFs, Schlüssel und Kursdaten** kommen nie in die Sicherung. Ein Test sucht im Text der Datei nach dem Namen der Schlüssel-Einstellung und nach `.pdf`.

### 3.5 Anpassungen im übrigen Code

| Datei | Änderung |
|---|---|
| `data/user/DemoRepository.kt`, `DemoDao.kt` | Kontobuch pro Art. Live-Trades buchen in `LIVE`, Übungen in `REPLAY` |
| `data/user/SimDao.kt` | `saveBooking` speichert eine `position` |
| `feature/demo/` | Umschalter «Live» und «Replay» über dem Verlauf, sonst verschwänden die Simulator-Ergebnisse aus der Anzeige. Keine weitere Gestaltung |
| `feature/settings/SettingsViewModel.kt` | «Neu starten» gilt für das gewählte Konto |
| `SimulatorUiState.kt`, `ExerciseReview.kt` | Neuer Fall `LIQUIDATION` in den `when`-Ausdrücken |
| `res/values/strings.xml` | «Replay», «Liquidation», Dollar-Anzeige über `NumberFormat` |

### 3.6 Tests, alle Pflicht

| Nr. | Test |
|---|---|
| M1 | v2 → v3 mit Live- und Simulator-Trades, offen und geschlossen, zwei Konten: Anzahl, jede Zeile und Summe der Ergebnisse gleich |
| M2 | v1 → v3 direkt, keine Tabelle verliert eine Zeile |
| M3 | v2 → v3 ohne Demokonto (frisch installierte App) |
| M4 | Fehler mitten in der Migration: Die Datei bleibt lesbar auf Version 2, alle Zeilen da |
| B1 | Sicherung v3: Export, neue Datenbank, Import, alles gleich (Export → Neuinstallation → Import) |
| B2 | Sicherung v2 und v1 in eine v3-Datenbank |
| B3 | Sicherung v2 vor dem Update erstellt, nach dem Update importiert: keine Änderung, keine Dopplung |
| B4 | Datei mit Position ohne Konto wird abgelehnt, die Datenbank bleibt unverändert |
| K1 | Einzahlung erhöht den Kontostand, aber nicht Gewinn, Trefferquote oder Verlauf |
| K2 | Zurücksetzen des Replay-Kontos lässt das Live-Konto unberührt |

**Zusätzlich vor dem Merge:** einmal im Emulator auf GitHub 0.1.107 installieren, Trades anlegen, auf den neuen Build aktualisieren, Ansicht vergleichen. Der Test-Workflow wird vor dem Merge wieder entfernt.

---

## 4. Kursdaten und Bitpanda

### 4.1 4-Stunden-Kerzen: Befund

| Punkt | Ergebnis |
|---|---|
| Herkunft | [ff137/bitstamp-btcusd-minute-data](https://github.com/ff137/bitstamp-btcusd-minute-data), Stand `812b245` vom 24.12.2026, Handel BTC/USD bei Bitstamp |
| Lizenz | Zeilen bis 7.1.2025, 00:00 UTC: CC BY-SA 4.0. Danach CC BY 4.0. Laut `DATA_LICENSE` steht alles, was beide Teile verbindet, unter **CC BY-SA 4.0** |
| Folge | Die Kerzendatei darf ins öffentliche Repo und in die App, mit Quelle, Lizenz, Änderungen und derselben Lizenz für die Datei |
| Vollständigkeit | 32'827 Kerzen ab 1.1.2012, keine Lücke in der Zeitachse. Die erste und die letzte Kerze sind unvollständig (239 und 224 statt 240 Minuten) und **fallen weg** |
| Brauchbarer Beginn | **1.1.2013.** Im Jahr 2012 hatten 285 von 2'196 Kerzen gar keinen Handel. Später sind es 30 Kerzen, davon 26 im Jahr 2015 |
| Grösse | rund 2 MB als Text, komprimiert 0.6 MB in der APK |

**Eintrag für `docs/quellen.md`** (kommt mit der Datei in PR 1.2, vorher gäbe es im Repo nichts zu belegen):

> **4-Stunden-Kerzen:** `app/src/main/assets/market/btcusd-4h.csv`. Herkunft und Lizenzteile wie oben, Stand der Quelle `812b245`. Änderungen durch ChartCraft: Minuten zu 4-Stunden-Kerzen (UTC) zusammengefasst, Beginn 1.1.2013, unvollständige letzte Kerze entfernt, Spalte mit der Anzahl Minuten entfernt. Kurse in US-Dollar, nicht umgerechnet. Lizenz dieser Datei: CC BY-SA 4.0.

Der Text `price_source` in der App nennt heute nur Tageskerzen und wird ergänzt.

### 4.2 4-Stunden-Kerzen: Vorgabe

- Skript `werkzeuge/kerzen_4h.awk` samt Aufruf im Repo, damit sich die Datei jederzeit neu erstellen lässt.
- Leser in `data/content/CandleArchive.kt`:

```kotlin
/** Lückenlose Kerzen. Die Zeit einer Kerze ergibt sich aus [firstOpen] und ihrer Nummer. */
class CandleArchive(val firstOpen: Long, val stepMs: Long, val candles: List<Candle>) {
    fun openTime(index: Int): Long = firstOpen + index * stepMs
}
suspend fun loadBitcoin4h(open: () -> InputStream): CandleArchive // auf Dispatchers.Default
```

- `Candle.volume` ist ganzzahlig. Die Datei führt Bitcoin mit zwei Stellen, darum speichert der Leser Hundertstel-Bitcoin. Der Chart zeigt Volumen nur im Verhältnis zum höchsten Balken (`ChartDrawing.kt`), das passt also ohne Änderung.
- **Veröffentlichte Kerzen ändern nie.** Neue Daten werden nur angehängt, sonst passen gespeicherte Replays nicht mehr. Ein Test prüft die Prüfsumme.
- **Tests:** Anzahl, erste und letzte Kerze, lückenlose Zeit, Tief ≤ Eröffnung und Schluss ≤ Hoch, Ladezeit unter 1 Sekunde auf dem GitHub-Rechner.

### 4.3 Bitpanda-Schlüssel: Ergebnis der Code-Prüfung

**In Ordnung** (im Code nachgelesen):
- Der Schlüssel liegt mit AES-GCM verschlüsselt auf dem Gerät, der Hauptschlüssel im Android Keystore (gesicherter Speicher für Schlüssel).
- Er geht nur als Kopfzeile `x-api-key` an `api.fusion.bitpanda.com`, nie in der Adresse. Weiterleitungen sind ausgeschaltet.
- Er steht weder in der Sicherung noch im Protokoll, und das Android-Backup ist aus.
- Die App kann keine Aufträge auslösen, eine solche Funktion existiert nicht.
- Gespeichert wird erst, wenn Bitpanda mit dem Schlüssel einen Kurs geliefert hat.

**Zu beheben in PR 1.3**

| Nr. | Befund | Folge | Behebung |
|---|---|---|---|
| P1 | Ist der gespeicherte Schlüssel nicht mehr lesbar, wechselt die App still zu CoinGecko | Du merkst nicht, dass die Kurse gröber sind | Hinweis in den Einstellungen und beim Kurs |
| P2 | Der Kurs-Abruf liefert **keine Zeit**. Die App zeigt die Uhrzeit des Abrufs als Stand | Ein stehender Kurs sähe frisch aus | Anzeige «abgefragt um», Stand zusätzlich aus der letzten Minutenkerze |
| P3 | Der Kurs ist laut Anleitung ein **Mittelkurs** zwischen Kauf und Verkauf | Ausführungen im Demokonto sind leicht zu gut | In der App so benennen, Spread als Annahme in Welle 2 |
| P4 | Ein fehlendes Paar kann als HTTP 400 kommen. Die App meldet dann «unlesbar» | Irreführende Meldung | Vor dem Speichern `GET /v1/pairs?pair=BTC-CHF` abfragen, eine leere Liste heisst: Paar fehlt |
| P5 | `ApiKeyStore` fängt `ProviderException` nicht ab (Hypothese: einzelne Geräte werfen sie bei Problemen mit dem Keystore) | Möglicher Absturz beim Start | Abfangen und wie P1 behandeln |

**Durch die Anleitung geklärt:** Das Beispiel für Kerzen nennt Zeiten in Sekunden, der Code verträgt Sekunden und Millisekunden. Erlaubt sind 240 Kursabfragen pro Minute, die App braucht rund 6. ([Kerzen](https://docs.fusion.bitpanda.com/get-candles-4311313e0.md), [Kurs](https://docs.fusion.bitpanda.com/get-tickers-4295527e0.md), [Paare](https://docs.fusion.bitpanda.com/get-trading-pairs-4295528e0.md), [Grenzen](https://docs.fusion.bitpanda.com/rate-limits.md))

**Nur Yannic kann prüfen (F4):**
1. Öffne ChartCraft 0.1.107 und tippe auf das Zahnrad.
2. Füge deinen Schlüssel ins Feld «API-Schlüssel von Bitpanda Fusion» ein. Er darf nur das Recht «Read» haben.
3. Tippe auf «Prüfen und speichern».
4. Gib im Chat nur die angezeigte Meldung weiter. **Nie den Schlüssel selbst.**
5. Hat es geklappt: Öffne das Demokonto und schau, ob Kurs und Chart erscheinen.

Gibt es BTC-CHF bei Bitpanda nicht, bleibt das Live-Konto bei CoinGecko in Franken. Ein Wechsel auf Euro wäre ein neuer Entscheid.

---

## 5. Spezifikation für Welle 2: Margin und Liquidation

Umgesetzt wird das erst in Welle 2. Es steht hier, weil die Tabellen aus Kapitel 3 dazu passen müssen.

### 5.1 Regeln

- **Isolierte Margin:** Jede Position haftet nur mit ihrem Einsatz. `margin = quantity × entry / leverage`.
- **Verfügbar** = Kontostand − Margin offener Positionen − Reservierung liegender Aufträge. Die Reservierung enthält Margin und Kaufgebühr.
- **Mehrere Positionen** gleichzeitig sind erlaubt, auch Long und Short. Jede hat eigene Marken, es wird nichts verrechnet.
- **Verlust ist begrenzt:** höchstens Margin plus Kaufgebühr. Bei einer Liquidation ist die ganze Margin weg.
- **SL liegt immer zwischen Einstieg und Liquidation.** Sonst lässt sich der Auftrag nicht absenden.
- **Eröffnet der Kurs jenseits von SL, TP oder Liquidation,** verfällt ein wartender Auftrag (`REJECTED`), statt sofort mit Verlust zu starten.
- **Frei werdende Margin** zählt erst ab der nächsten Kerze.
- Geführte Übungen bleiben bei 1x. Ob Hebel auch im Live-Konto gilt, wird vor Welle 2 entschieden. Empfehlung: erst, wenn Bitpanda mit deinem Schlüssel läuft.

### 5.2 Reihenfolge innerhalb einer Kerze

Eine Kerze zeigt Hoch und Tief, aber nicht, was zuerst kam. **Grundsatz: Im Zweifel gilt der schlechtere Ausgang.** Solche Trades erhalten `ambiguous = true`, und die App sagt das.

| Lage | Ergebnis |
|---|---|
| Eröffnung jenseits der Liquidation | Liquidation |
| Eröffnung jenseits des SL | SL zum Eröffnungskurs, also schlechter als geplant |
| Eröffnung jenseits des TP | TP zum Eröffnungskurs |
| SL und Liquidation in einer Kerze | **SL.** Das ist sicher, denn der Kurs erreicht ihn zuerst |
| SL und TP in einer Kerze | SL, unklar |
| Liquidation und TP, kein SL gesetzt | Liquidation, unklar |
| Limit in dieser Kerze ausgeführt, TP nur vom Docht berührt | Position bleibt offen, das Hoch kann vor dem Einstieg liegen |
| Limit in dieser Kerze ausgeführt, Schlusskurs jenseits des TP | TP |
| Stop in dieser Kerze ausgeführt, SL nur vom Docht berührt | SL, unklar |
| Stop in dieser Kerze ausgeführt, TP berührt | TP, sicher |

**Wie oft ist das wichtig?** Seit 2020 schwankt eine 4-Stunden-Kerze in 91 % der Fälle um mindestens 0.5 %, in 43 % um mindestens 1.5 %. Bei 100x und 50x greift die Regel also sehr oft, bei 10x (9.5 %) nur in 0.5 % der Kerzen. Bei hohen Hebeln wirkt das Replay deshalb strenger als die Wirklichkeit. Diesen Hinweis zeigt die App ab 25x `[ASSUMPTION]`. Genauer würde es nur mit Minutenkerzen.

```kotlin
const val MAINTENANCE_RATE = 0.005

fun liquidationPrice(direction: Direction, entry: Double, leverage: Int): Double =
    entry * (1 - direction.sign * (1.0 / leverage - MAINTENANCE_RATE))

/** Marken einer offenen Position. Ein Stop-Loss liegt immer zwischen Einstieg und Liquidation. */
data class Marks(
    val direction: Direction,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val liquidation: Double?,
)

/** Kurs, zu dem ein Auftrag in dieser Kerze ausgeführt wird, oder null, wenn er liegen bleibt. */
fun fillPrice(type: OrderType, direction: Direction, trigger: Double?, candle: Candle): Double? {
    if (type == OrderType.MARKET || trigger == null) return candle.open
    // Limit wartet auf einen besseren, Stop auf einen schlechteren Kurs.
    val side = if (type == OrderType.LIMIT) -direction.sign else direction.sign
    return when {
        (candle.open - trigger) * side >= 0 -> candle.open
        candle.low <= trigger && trigger <= candle.high -> trigger
        else -> null
    }
}

/**
 * [filledBy]: Limit oder Stop, wenn der Einstieg erst nach der Eröffnung dieser Kerze geschah, sonst null.
 * Beim Limit kam der Kurs von der Gewinnseite, beim Stop von der Verlustseite. Was vorher war, ist nicht bekannt.
 */
fun Marks.exitIn(candle: Candle, filledBy: OrderType? = null): Exit? {
    val s = direction.sign
    val worst = if (s > 0) candle.low else candle.high
    val best = if (s > 0) candle.high else candle.low
    fun lost(mark: Double?, price: Double) = mark != null && (price - mark) * s <= 0
    fun won(price: Double) = takeProfit != null && (price - takeProfit) * s >= 0
    if (filledBy == null) {
        if (lost(liquidation, candle.open)) return Exit(checkNotNull(liquidation), ExitReason.LIQUIDATION)
        if (lost(stopLoss, candle.open)) return Exit(candle.open, ExitReason.STOP_LOSS)
        if (won(candle.open)) return Exit(candle.open, ExitReason.TAKE_PROFIT)
    }
    // Beim Limit könnte das Hoch vor dem Einstieg liegen. Dann zählt das Ziel nur mit dem Schlusskurs.
    val reachedTarget = if (filledBy == OrderType.LIMIT) won(candle.close) else won(best)
    val lossMayBeEarlier = filledBy == OrderType.STOP && !lost(stopLoss ?: liquidation, candle.close)
    val unclear = won(best) || lossMayBeEarlier
    return when {
        stopLoss != null && lost(stopLoss, worst) -> Exit(stopLoss, ExitReason.STOP_LOSS, unclear)
        liquidation != null && lost(liquidation, worst) -> Exit(liquidation, ExitReason.LIQUIDATION, unclear)
        reachedTarget -> Exit(checkNotNull(takeProfit), ExitReason.TAKE_PROFIT)
        else -> null
    }
}
```

**Geprüfte Beispiele** (Long ab 100, 10x, SL 95, TP 110, Liquidation 90.50):

| Kerze (Eröffnung, Hoch, Tief, Schluss) | Fall | Ergebnis |
|---|---|---|
| 100, 101, 90, 92 | SL und Liquidation | SL 95 |
| 100, 111, 94, 100 | SL und TP | SL 95, unklar |
| 100, 111, 90, 100 | ohne SL, Liquidation und TP | Liquidation 90.50, unklar |
| 89, 91, 88, 90 | Eröffnung unter Liquidation | Liquidation 90.50 |
| 94, 96, 93, 95 | Eröffnung unter SL | SL 94 |
| 105, 111, 99, 104 | Limit in der Kerze, TP nur Docht | bleibt offen |
| 105, 106, 94, 100 | Stop in der Kerze, SL nur Docht | SL 95, unklar |

Liquidationspreise bei Einstieg 100: 5x 80.50 und 119.50, 10x 90.50 und 109.50, 25x 96.50 und 103.50, 50x 98.50 und 101.50, 100x 99.50 und 100.50 (Long und Short).

---

## 6. Umsetzung

### 6.1 Welle 1, fünf Pull Requests nach diesem Brief

| PR | Inhalt | Braucht | Risiko | Fertig, wenn |
|---|---|---|---|---|
| **1.1** | `CLAUDE.md`, nur Abschnitt 1 (Text in 6.2) | Freigabe des Briefs | keines, nur Doku | Yannic merged |
| **1.2** | 4-Stunden-Kerzen, Leser, `docs/quellen.md`, Quellentext in der App | Freigabe | klein, noch keine Anzeige | Tests aus 4.2 grün, Quelle in der App sichtbar |
| **1.3** | Bitpanda P1 bis P5 | F4 hilft | klein | Tests mit Beispielantworten grün, F4 beantwortet oder als offen vermerkt |
| **1.4** | Datenbank v3, Sicherung v3, getrennte Konten | F2, F3 | **hoch**, Nutzerdaten | alle Tests aus 3.6 grün, Update im Emulator geprüft |
| **1.5** | USE als Rechenlogik | F1 | keines, noch keine Anzeige | Tests aus 2.2 grün |

- **Reihenfolge:** wie nummeriert. 1.4 kommt nach 1.2 und 1.3, damit kleine Fehler nicht mit dem Umbau vermischt sind. Jeder PR wartet auf den Merge des vorherigen.
- **Vor der Installation von 1.4:** in den Einstellungen eine Sicherung erstellen.
- **Zurücknehmen:** 1.2, 1.3 und 1.5 lassen sich einzeln zurücknehmen. 1.4 nur vor dem Release (siehe 3.3).

### 6.2 Neuer Text für `CLAUDE.md`, Abschnitt 1 (PR 1.1)

- **Stack:** «(Room und `StateFlow` sind noch nicht eingebunden …)» streichen.
- **Zielgruppe:** «Persönliche Trading-Plattform zum Üben: Chartanalyse, Replay, Demokonto und Theorie-Bibliothek. Single-User, ruhige Typografie, hohe Informationsdichte, Dark und Light Mode».
- **Daten:** «Nutzerdaten nur lokal auf dem Gerät, kein Cloud-Sync, kein Login, lokaler Export. Internet nur für Live-Kurse. Der API-Schlüssel liegt verschlüsselt auf dem Gerät und kommt nie in Repo, Sicherung oder Chat».
- **Kernfunktionen:** Chart mit Live und Replay, Konto mit Spielgeld und Hebel, Wissen aus drei Büchern in eigenen Worten.
- **Urheberrecht:** «Keine urheberrechtlich geschützten Volltexte oder Abbildungen im Repo, im Build, in den JSON-Seed-Daten oder in der Sicherung. Ausnahme: Yannic kann eigene PDF-Dateien auf dem Gerät auswählen und in der App öffnen. Die App liest sie nur zur Anzeige, kopiert sie nicht und speichert nur den Verweis und Seitenzahlen, beides nur auf dem Gerät.»

### 6.3 Welle 2 und 3 als Rahmen

| Welle | Pull Requests | Vorher nötig |
|---|---|---|
| **2** | 2.1 Farben, Formen, Schrift · 2.2 drei Bereiche · 2.3 Rechenlogik Margin und Liquidation · 2.4 Auftragsblatt und mehrere Positionen · 2.5 freies Replay im gemeinsamen Chart | Ergänzung dieses Briefs mit Tokens und Screens |
| **3** | 3.1 Chart-Fundament (Zeitachse, Kursmarke, Rand rechts, Skala) · 3.2 Werkzeuge, Ebenen, USE, Indikatoren 50/200 · 3.3 Datenbank v4 für Zeichnungen, Journal, Notizen · 3.4 Sprung Chart → Kapitel · 3.5 PDFs lokal öffnen · 3.6 Lektionen | Ergänzung dieses Briefs |

**Prüfung der Lektionen in Welle 3:** Jedes Kapitel braucht die vier Bausteine Regel, Ausnahme, Fehlsignal und Gegenbeispiel mit Chart. Ein Test meldet Kapitel, denen einer fehlt.

### 6.4 Bewusst nicht in Welle 1

- Kein Feinschliff an bestehenden Screens. Bekannte Punkte (verdeckender Knopf im Simulator, abgeschnittenes «Tief 2», hohes Zeichen-Blatt) lösen Welle 2 und 3 mit dem Umbau.
- Kein Delta, auch nicht als Schätzung. Kein zweiter Chart.

### 6.5 Abweichungen von der Vorlage

- `docs/vorlagen/implementation-brief.md` verlangt Design-Tokens als Schritt 1. Yannic hat die Datenbasis vorgezogen, die Tokens kommen in 2.1.
- Tokens, Screens und Composables fehlen hier, weil Welle 1 keine neuen Screens baut. Sie folgen als Ergänzung vor Welle 2.

### 6.6 Prüfliste pro PR

- [ ] Nur ein Thema, keine Nebenänderungen
- [ ] Build, Tests und Lint auf GitHub grün
- [ ] Keine Buchtexte, PDFs, Schlüssel oder persönlichen Daten im PR
- [ ] `docs/entscheidungen.md` und `docs/backlog.md` nachgeführt
- [ ] Bei 1.4: Update über 0.1.107 geprüft, Sicherung v2 lesbar
