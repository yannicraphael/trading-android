# Optimierung ChartCraft, 25. Dezember 2026

Geprüft ist der Stand von Release v0.1.282 (Commit `b14038b`). Dieser Bericht ändert keinen App-Code.

**So ist es gemeint:** **[Code]** ist ein im Code belegter Mangel. **[Bild]** stammt aus den Emulator-Bildern vom 25. Dezember. **[Fach]** ist eine fachliche Einschätzung, **[Geschmack]** Ansichtssache. Pfade beginnen bei `app/src/main/java/ch/privat/chartcraft/`.

**Grenzen der Prüfung:** Die App lief für diesen Bericht nicht neu. Ich habe Code und vorhandene Emulator-Bilder gelesen. Tempo, Akku und Haptik auf dem Galaxy S25 Ultra sind nicht gemessen und stehen darum in der Testliste.

## 1. Gesamturteil und Top 5

ChartCraft kann für eine Übungs-App sehr viel, es fehlen kaum noch Werkzeuge. Die Schwäche liegt bei dem, was nach dem Eröffnen eines Trades kommt: Schliessen führt weg vom Chart, wartende Aufträge lassen sich nicht ändern, und ein Stop-Loss im Live-Konto meldet sich nicht. Dazu kommt eine Lücke beim Speichern, durch die eine geschlossene Position im ungünstigen Moment wieder als offen dastehen kann. Diese Lücke stammt aus meiner eigenen früheren Arbeit und gehört behoben, weil sie das Übungsergebnis verfälscht. Danach bringt es am meisten, aus den eigenen Trades besser zu lernen, nicht weitere Indikatoren.

| Rang | Vorschlag | Nummer | Nutzen | Aufwand |
|---|---|---|---|---|
| 1 | Position direkt im Chart schliessen, live und im Replay | O2 | gross | klein |
| 2 | Aus Fehlern lernen: Trades nach Setup oder Fehler zeigen, mit Sprung zum Kapitel | F3 und F4 | gross | klein |
| 3 | Bilanz am Ende eines Replays | F6 | gross | mittel |
| 4 | Geschlossene Live-Positionen bleiben geschlossen | O1 | mittel | klein |
| 5 | Stop-Loss mit einem Tipp auf den Einstieg setzen | F2 | mittel | klein |

**Neu gewichtet nach Rückfrage von Yannic (25. Dezember):** «Die ist nur zum Lernen und Üben». Die erste Fassung gewichtete das Live-Konto wie auf einer Handelsplattform. Jetzt zählt zuerst, was beim Üben und Auswerten hilft. Die Prüfung im Hintergrund (F1) ist darum kein Muss mehr.

### Vorhandene Funktionen

- **Chart:** Live und Replay in einem Chart, 14 Kerzenlängen live, 4h, 1T und 1W im Replay. 11 Zeichenwerkzeuge mit Favoriten, Magnet, Lupe, Objektliste und Rückgängig. Einstellbare Indikatoren, Volumenprofil, Marken von Vortag und Vorwoche, Vollbild im Querformat.
- **Handeln:** Markt, Limit und Stop, Stop-Loss und Take-Profit zum Ziehen, Hebel 1x bis 100x mit Liquidation und Funding, Risiko pro Trade, teilweise schliessen, Halt nach Verlusten.
- **Übersicht und Konto:** Kurs, zwei Konten, Marktlage, Termine, Auswertung in R, Journal mit Setup, Fehler, Notiz und Hebel-Vergleich.
- **Wissen:** 90 Kapitel mit Suche und Fragen, Kurz-Referenz, eigene PDFs, 24 geführte Übungen.
- **Übriges:** Kursalarme auch im Hintergrund, Sicherung von Hand mit Erinnerung, Einstellungen in vier Gruppen.

### Häufigste Aufgaben

`[ASSUMPTION]` Die Auswahl folgt dem Zweck der App. Nutzungsdaten gibt es bewusst keine.

| Aufgabe | Taps heute | Reibung |
|---|---|---|
| Replay starten und Trade eröffnen | 2 und 2 | Keine. Der Vorschlag für Stop-Loss und Menge ist schon ausgefüllt. |
| Stop-Loss verschieben | 3 (Marke antippen, ziehen, speichern) | Keine. |
| Position schliessen | 4 (Zeile unter dem Chart, «Schliessen», «Wirklich schliessen?», zurück zum Chart) | Man verlässt den Chart genau dann, wenn man ihn braucht. |
| Trade im Journal festhalten | etwa 4 | Gut. Aus der Auswertung führt aber kein Weg zurück zu den Trades. |
| Etwas nachschlagen | 3 oder Suche, aus dem Chart direkt | Gut. |

## 2. Stand früherer Befunde

| Quelle | Erledigt | Offen |
|---|---|---|
| Brief v1, 17 Schritte | alle | keine |
| Redesign v2 | alle Wellen | Gegenbeispiele für die übrigen Kapitel (Backlog 12) |
| Audit «State of the Art», 22 Schritte | alle | Kleiner Rest beim Zeichnen des Charts, siehe O9 |
| Erweiterungen | Funding, Hebel-Vergleich, Marktlage, Termine, Alarme, Chart-Werkzeuge | VWAP zurückgestellt, Heikin Ashi gestrichen |
| Backlog 4 | Icon eingebunden | Blick auf dem Handy fehlt `[VERIFY IN CODE]` |
| Backlog 5 | | Debug-Versionen haben wechselnde Signaturen. Die echte App betrifft das nicht. |
| Backlog 7 | Waagrechte Linie per Kurs eintippen | Andere Zeichnungen nur mit dem Finger |
| Backlog 9 | Teilweise schliessen | Spread, weitere Kryptowährungen, Übungen mit 4-Stunden-Kerzen |
| Live-Chart | Kerzen von Bitstamp | Nutzungsbedingungen nicht geprüft `[VERIFY IN CODE]` |
| Repo | | Öffentlich, Umstellung auf privat ist für Januar 2027 vorgesehen |

## 3. Optimierungen

| Nr. | Ort | Problem | Lösung | Nutzen | Aufwand |
|---|---|---|---|---|---|
| O1 | `feature/trade/TradeViewModel.kt`, `refresh()` und `checkLive()`; `data/user/AccountDao.kt`, `save()` | **[Code]** Die laufende Kursprüfung liest das Konto, wartet allenfalls aufs Netz und speichert danach ganze Zeilen. Betroffen ist nur das Live-Konto mit Spielgeld. Schliesst du währenddessen eine Position oder änderst eine Marke, überschreibt der alte Stand deine Änderung. Am ehesten passiert das kurz nach dem Öffnen der App. Aus dem Code hergeleitet, nicht nachgestellt. | Pro Konto läuft Lesen und Speichern nur einmal gleichzeitig (Sperre wie `drawingLock`). Dazu ein Test, der genau diesen Ablauf nachstellt. | mittel | klein |
| O2 | `feature/trade/TradeScreen.kt`, `PositionsRow`; `OrderSheet.kt`, `EditSheet` | **[Code]** Im Chart lassen sich nur die Marken anpassen. Schliessen geht nur im Konto. | «Schliessen» und «Teilweise» ins Blatt «Marken anpassen» aufnehmen. Bei nur einer Position öffnet die Zeile direkt dieses Blatt. Neu 3 Taps ohne Seitenwechsel. | gross | klein |
| O3 | `data/market/CoinGecko.kt` und `BitpandaFusion.kt`, `spans()` | **[Code]** Den verpassten Verlauf prüft CoinGecko mit einzelnen Kursen, kurze Ausschläge fehlen. Bitpanda in Franken rechnet alte Kerzen mit dem heutigen Wechselkurs um, dadurch verschiebt sich ihr Dollarkurs etwas. Alarme nutzen bereits echte Bitstamp-Kerzen. | Auch Positionen und Aufträge mit `candlesSince()` prüfen. Alarm und Stop-Loss sehen dann denselben Verlauf. | mittel | klein |
| O4 | `feature/trade/AccountScreen.kt`, `OrderRow`; `PriceLines.kt` | **[Code]** Ein wartender Auftrag lässt sich nur löschen. Sein Stop-Loss und Take-Profit stehen nirgends, seine Linie im Chart reagiert nicht auf Antippen. | Tipp auf Zeile oder Linie öffnet das Auftragsblatt mit den gespeicherten Werten. | mittel | mittel |
| O5 | `feature/trade/JournalScreen.kt`, `JournalScreen` | **[Code]** Jede Meldung erscheint im Journal als Fehler und ohne Kreuz, auch ein ausgelöster Kursalarm. | `NoticeRow` verwenden wie auf den anderen Seiten. | mittel | klein |
| O6 | `feature/trade/TradeViewModel.kt`, `checkLive()` und `checkAlerts()` | **[Code]** Lösen Stop-Loss und Kursalarm in derselben Prüfung aus, überschreibt der Alarm die wichtigere Meldung. | Die Meldung zum Trade hat Vorrang, der Alarm folgt danach. | mittel | klein |
| O7 | `res/values/strings.xml`, `key_intro` und `live_price_source` | **[Code]** Der Text verspricht mit Bitpanda-Schlüssel feinere Kerzen und Volumen. Beides kommt für alle von Bitstamp. Bitstamp und alternative.me fehlen bei den Quellen. | Texte berichtigen. | klein | klein |
| O8 | `feature/trade/TradeViewModel.kt` | **[Code]** Die wichtigste Klasse (1051 Zeilen) hat keinen Test, ebenso die Hintergrundprüfung. Rechnen, Datenbank und Sicherung sind gut abgedeckt (292 Tests). | Zuerst Tests für Eröffnen, Schliessen, Ändern und Nachholen. Dazu ein dauerhafter Emulator-Rundgang, den man in GitHub von Hand startet. | mittel | mittel |
| O9 | `ui/chart/CandleChart.kt`, `ChartDrawing.kt`, `IndicatorDrawing.kt`, `EventDrawing.kt` | **[Code]** Der Zwischenspeicher für Texte fasst 8 Einträge, der Chart zeichnet bei eingeschalteten Marken mehr. Strichmuster entstehen bei jedem Bild neu. Ob man das spürt, ist ungemessen. | Speicher vergrössern, Strichmuster behalten. Vorher und nachher messen. | klein | klein |
| O10 | `feature/trade/TradeViewModel.kt`, `startWatching()` | **[Code]** Jede Rückkehr zu Chart oder Übersicht fragt den Kurs sofort neu ab. Ohne Schlüssel erlaubt CoinGecko nur wenige Abrufe pro Minute. | Einen wenige Sekunden alten Kurs weiterverwenden. Mit Bitpanda kaum wichtig. | klein | klein |
| O11 | `feature/settings/BackupSection.kt` | **[Fach]** Die Sicherung schützt als Einziges vor einem verlorenen Handy, braucht aber 4 Taps und jedes Mal die Ortswahl. | Ordner einmal wählen, danach sichert ein Tipp in eine neue Datei mit Datum. Es bleibt eine Sicherung von Hand. | mittel | mittel |

Mehr Vorschläge wären möglich, aber keiner davon löst ein Alltagsproblem.

**Bewegung, Haptik und Zustände:** Übergänge, Zurück-Geste, haptische Rückmeldung sowie Lade-, Leer- und Fehlerzustände sind vorhanden. In den Bildern bleibt die App auch bei doppelter Schriftgrösse bedienbar, im Auftragsblatt wird der Chart dann allerdings sehr niedrig **[Bild]**. Ob die Bewegungen flüssig wirken, zeigt nur das Handy.

## 4. Neue Funktionen

Keine davon sendet persönliche Daten vom Gerät. F1 und F5 fragen wie heute öffentliche Kurse ab.

| Nr. | Funktion | Alltagssituation | Vorbild mit Quelle | Aufwand | Daten, Berechtigung, Dependency | Urteil |
|---|---|---|---|---|---|---|
| F1 | Live-Positionen und Aufträge im Hintergrund prüfen, mit Benachrichtigung | Der Stop-Loss wird nachts erreicht. Heute erfährst du es erst beim Öffnen. | Eigener Kursalarm der App. TradingView kennt Alarme auf Zeichnungen und Kurse ([Quelle](https://www.tradingview.com/support/solutions/43000520149)). | mittel | Nein, die Berechtigung für Benachrichtigungen gibt es schon. Braucht zuerst O1 und O3. | Später |
| F2 | «Stop auf Einstieg», mit Gebühren gerechnet | Der Trade liegt im Plus und soll nicht mehr ins Minus drehen. | cTrader, «Break-even» ([Quelle](https://help.ctrader.com/ctrader-mobile-android/trade/positions/)) | klein | Nein. Der geplante Stop bleibt gespeichert, die Auswertung in R stimmt weiter. | Lohnt sich |
| F3 | Trades nach Setup oder Fehler filtern | «Stop zu eng» hat Geld gekostet. Ein Tipp auf die Zeile zeigt genau diese Trades. | FX Replay filtert nach Tags ([Quelle](https://www.fxreplay.com/learn/how-to-journal-trades-inside-fx-replays-trading-simulator)) | klein | Nein | Muss |
| F4 | Vom Fehler zum Kapitel | Nach «Gegen den Trend» führt ein Tipp zum passenden Kapitel. | Keines gefunden. Nutzt die Stärke der App, Chart und Wissen zu verbinden. | klein | Nein | Lohnt sich |
| F5 | Alarm auf einer waagrechten Linie im Live-Chart | Du zeichnest einen Widerstand und willst wissen, wann der Kurs dort ist. Heute gibt es die Glocke nur im Replay (`ReplayHalt.kt`, `canHalt`). | TradingView ([Quelle](https://www.tradingview.com/support/solutions/43000520149)) | klein bis mittel | Offen: Soll der Alarm der Linie folgen, braucht er eine Verbindung in der Datenbank. | Lohnt sich |
| F6 | Bilanz am Ende eines Replays | Du siehst Trades, Ergebnis in R und den Vergleich mit blossem Halten. | TradeZella, Übersicht pro Sitzung ([Quelle](https://www.tradezella.com/blog/fx-replay), Text des Anbieters) | mittel | Nein, die Daten sind vorhanden. | Muss |
| F7 | Erinnerung vor Zinsentscheid und Inflationszahlen | Du eröffnest keinen Trade kurz vor einem starken Ausschlag. | Kein Vorbild geprüft | klein | Nein | Später |
| F8 | Fadenkreuz folgt dem schwebenden S Pen | Werte ablesen, ohne den Chart zu verdecken. | Kein Vorbild geprüft, zuerst auf dem Handy testen | mittel | Nein | Später |

Zum Vergleich gelesen: Hilfe- und Anbieterseiten von TradingView, cTrader, MetaTrader 5, FX Replay, TradeZella und TradeReplay. Die Apps selbst habe ich nicht bedient. Auch O2 und O4 sind dort üblich: MetaTrader 5 schliesst eine Position über ihre Linie im Chart ([Quelle](https://www.metatrader5.com/en/mobile-trading/android/help/trade/open_positions)). cTrader ändert wartende Aufträge durch Ziehen im Chart ([Quelle für iOS](https://help.ctrader.com/ctrader-mobile-ios/trade/orders)).

## 5. Geprüft und verworfen

| Idee | Grund |
|---|---|
| Widget mit Kurs | Android aktualisiert es von selbst höchstens alle 30 Minuten ([Quelle](https://developer.android.com/develop/ui/views/appwidgets/advanced)). Ein alter Bitcoin-Kurs führt eher in die Irre. |
| Schnellzugriffe am App-Icon | Die App öffnet schon am letzten Ort. |
| Dauernde Prüfung im Hintergrund | Braucht eine ständige Benachrichtigung und mehr Akku. Für Spielgeld nicht angemessen. |
| Automatische Sicherung | `docs/entscheidungen.md` schliesst sie aus. O11 bleibt innerhalb des Entscheids. |
| VWAP, Heikin Ashi, Delta-Schätzungen | Zurückgestellt oder gestrichen. |
| Lernfortschritt und Serien | Widerspricht der Richtung der App. |
| KI-Mentor | Würde Trades und Notizen vom Gerät senden. |
| Schritt zurück im Replay | Verfälscht das Konto, weil man das Ergebnis schon kennt. |
| Verdeckte Kurse im zufälligen Replay | Der Einwand ist berechtigt: 230 oder 65'000 Dollar verraten das Jahr ungefähr. Umgerechnete Kurse widersprechen aber dem Wunsch nach Dollar. Entscheid C. |
| Weitere Indikatoren | Kein Alltagsproblem gefunden, das ein weiterer löst. |

## 6. Vereinfachungen

1. **Übersicht [Geschmack]:** Kurskarte und «Live-Chart öffnen» führen an denselben Ort. Der Knopf kann weg.
2. **Übersicht [Fach]:** «Zuletzt gelesen» steht ganz unten. Marktlage auf Stimmung und Funding kürzen, der Rest erscheint nach einem Tipp.
3. **Zwei Glocken [Fach]:** Die Glocke hält im Replay an und meldet sich live. Mit F5 bedeutet sie überall «melde dich hier».
4. **Code:** Ein unbenutzter Text (`draw_deselect`) und einige doppelte oder überholte Kommentare können weg.

## 7. Fahrplan

Jeder Schritt ist ein PR.

| Schritt | Inhalt | Kommando |
|---|---|---|
| 1 | O1 mit Test | `[FIX]` |
| 2 | O5, O6, O7 und Code-Reste | `[FIX]` |
| 3 | O2 und F2 | `[BRIEF]`, dann `[BAU]` |
| 4 | F3 und F4 | `[BRIEF]`, dann `[BAU]` |
| 5 | F6 | `[BRIEF]`, dann `[BAU]` |
| 6 | O11 | `[BRIEF]`, dann `[BAU]` |
| 7 | O4 | `[BRIEF]`, dann `[BAU]` |
| 8 | O3 und O8 | `[BRIEF]`, dann `[BAU]` |

Ohne festen Platz: O9 und O10 nach dem Test auf dem Handy, F1 und F5 bei Interesse am Live-Üben.

## Testliste für das Handy

1. Chart mit vier Indikatoren schnell schieben und zoomen. Ruckelt etwas? (O9)
2. Kursalarm nahe am Kurs setzen, App schliessen, Handy eine Stunde liegen lassen. Wann kommt die Meldung? Android bremst selten benutzte Apps stark ([Quelle](https://developer.android.com/topic/performance/power/power-details)).
3. Dasselbe mit dem Energiesparmodus von Samsung.
4. Mit dem S Pen eine Trendlinie zeichnen und verschieben. Trifft er genau?
5. Fühlen sich die Vibrationen beim Einrasten und Speichern passend an?
6. Vollbild im Querformat: Sind alle Knöpfe mit dem Daumen erreichbar?
7. App-Icon auf dem Startbildschirm, auch als einfarbiges Themen-Icon.
8. Auftragsblatt im Dunkelmodus draussen bei Sonne: Sind Rot, Grün und kleine Zahlen lesbar?
