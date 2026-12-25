# Audit ChartCraft, Umbau zur Trading-Plattform (Redesign v2)

Stand: 25.12.2026. Auftrag von Yannic: weg von der Lern-App-Optik, hin zu einer ernsthaften Trading-Plattform mit Replay, Demokonto mit Hebel, starker Chart-Analyse und Theorie-Bibliothek. Dieses Dokument enthält keinen Code. `docs/audit-2026-12.md` bleibt unverändert.

**Wichtig zur Grundlage:** Die acht Bildschirmfotos zeigen **0.1.99**. Im Repo steht seit dem Merge von PR 24 bereits **0.1.107** mit neuer Struktur (Buch, Simulator, Demokonto). Jeder Befund sagt darum, ob er noch gilt.

**So sind die Aussagen zu lesen**
- **[Code]**: im Repo nachgelesen, Stand 0.1.107.
- **[Foto]**: auf den Bildschirmfotos sichtbar.
- **[Bewertung]**: Einschätzung zu UX oder Architektur.
- `[ASSUMPTION]` und `[VERIFY IN CODE]` wie in `CLAUDE.md`.

**Nicht geprüft:** Light Mode auf dem Handy (nicht im Input sichtbar, nur die Farbwerte im Code), die neue Version 0.1.107 auf Yannics Handy, gemessene Bildrate, andere Trading-Apps im Einsatz (nur deren Anleitungen gelesen).

---

## 1. Zusammenfassung

**Gesamturteil:** Das Rechenwerk ist solide: getrennte Fachlogik, Tests, ehrliche Ausführung von Stop-Loss und Take-Profit, sichere Datenbank. Als Trading-Plattform fehlen aber drei Fundamente: ein Chart, mit dem man arbeiten kann, ein Auftragsmodell mit Margin und eine eigene, sachliche Gestaltung.

| Nr. | Befund | Priorität | Aufwand |
|---|---|---|---|
| 1 | Der Chart hat keine Zeitachse, keine Kursmarke und keinen freien Platz rechts. Alte Zeichnungen drücken ihn zusammen | Critical | mittel |
| 2 | Aufträge: nur Markt, SL und TP sind Pflicht, kein Limit, kein Stop, kein Hebel, keine Margin | Critical | gross, Datenbank |
| 3 | Simulator ist eine Liste von 24 festen Übungen, kein freies Replay | Critical | gross |
| 4 | Die Gestaltung ist Material-3-Standard: Türkis-Pillen, Karten, viel Leerraum | High | mittel |
| 5 | Zeichnungen lassen sich nicht auswählen, verschieben oder einzeln löschen. Im Live-Chart fehlen sie ganz | High | gross |
| 6 | Durchschnitte 50 und 200 sowie EMA fehlen. Ein Indikator-Feld verdrängt das Volumen | High | mittel |
| 7 | Bücher: rund 40 % der Textseiten sind in Lektionen verarbeitet, und die Lektionen sind kürzer als geplant | High | gross |
| 8 | Bei Hebel 100x ist der Live-Kurs zu selten: mit CoinGecko einmal pro Minute | High | mittel |
| 9 | Konto lässt sich zurücksetzen, aber nicht aufladen. Replay und Live teilen sich ein Konto | Medium | mittel, Datenbank |
| 10 | Beschriftungen am rechten Rand werden abgeschnitten («Tief» statt «Tief 2») | Medium | klein |

---

## 2. Befunde auf den Bildschirmfotos

| Vermutung oder Befund | Ergebnis | Gilt in 0.1.107? |
|---|---|---|
| Schwebender Knopf «Weiterlernen» verdeckt Inhalte in der Theorie | **Bestätigt** [Foto]: Er liegt über der Zeile «Rechteck» und verdeckt «Beide Richtungen». Am Listenende war Platz reserviert, mitten in der Liste nicht | Nein, Knopf und Liste sind ersetzt |
| Schwebender Knopf «Übung weiterführen» im Simulator | **Bestätigt** [Foto]: Er verdeckt «Bitcoin 07» samt Pfeil | **Ja** [Code]: `SimulatorScreen.kt`, `ExerciseList` |
| Schreibfehler «bearishe Divergenz» | **Nicht bestätigt:** Auf dem Foto und in allen Inhaltsdateien steht die richtig gebeugte Form. Auch die deutsche Murphy-Ausgabe schreibt «bearishe Formation». Verbessern lässt sich höchstens die Mischung aus Deutsch und Englisch | Kein Fehler. Vorschlag: Beim ersten Vorkommen pro Kapitel erklären |
| Leerraum im Quiz | **Bestätigt** [Foto]: Auf der Startseite ist rund ein Drittel der Höhe leer, unter den Antworten rund ein Fünftel | Nein, die Quiz-Seite ist weg. Fragen stehen am Kapitelende |
| Tiefe des Zeichen-Blatts | **Bestätigt** [Foto]: Es bedeckt rund 57 % der Höhe für sechs Einträge und verdeckt genau den Chart, auf dem gezeichnet wird | **Ja** [Code]: `ToolSheet.kt` öffnet immer ganz |

**Zusätzlich gefunden**

| Befund | Beleg | Gilt noch? |
|---|---|---|
| «Tief 2» erscheint als «Tief» | [Foto] RSI-Frage. [Code] `drawLabel` begrenzt den Text an der ganzen Breite, gezeichnet wird aber nur bis zur Preisspalte | Ja |
| Einzeilige Antworten stehen zentriert, mehrzeilige links | [Foto] und [Code] `QuizButton` in `ChapterQuiz.kt` | Ja |
| Keine Zeitachse, kein Datum, keine Zeiteinheit («1T», «4h») im Chart | [Foto] und [Code] `ChartDrawing.kt` | Ja |
| Drei Reihen Knöpfe nehmen im Simulator rund ein Fünftel der Höhe ein | [Foto] | Ja, dazugekommen ist «5 Kerzen» |
| Türkis steht zugleich für Hauptknopf, Zeichnungen und Indikatoren | [Foto] und [Code] | Ja |

---

## 3. Audit

### 3.1 Chart als Fundament (Kriterien 2, 3, 6), Critical
- **Befund** [Code]:
  - Es gibt keine Zeitachse und das Fadenkreuz zeigt nur den Preis.
  - Der aktuelle Kurs ist weder als Linie noch als Marke an der Preisspalte sichtbar.
  - Die Ansicht endet bei der letzten Kerze (`ChartViewport.within`). Für Ziele, Fibonacci-Projektionen und verlängerte Trendlinien fehlt rechts der Platz.
  - Die Preisachse passt sich immer selbst an. Von Hand strecken oder senkrecht verschieben geht nicht.
  - `priceRange` rechnet **alle** Zeichnungen und Trade-Linien ein, auch solche weit ausserhalb des Ausschnitts. Zoomst du auf die letzten 30 Kerzen, kann eine alte Trendlinie den Kurs flachdrücken.
- **Auswirkung:** Genau das unterscheidet ein Arbeitswerkzeug von einer Abbildung. Alles Weitere (Werkzeuge, Aufträge im Chart, Indikatoren) baut darauf auf.
- **Lösung:** Zeitachse, Kursmarke, 10 bis 20 leere Kerzen rechts, Achse automatisch oder von Hand (Doppeltipp setzt zurück), Zeichnungen ohne Einfluss auf die Skala. Der Chart füllt den Bildschirm bis zum Rand.

### 3.2 Auftrag, Margin und Hebel (Kriterien 5, 6), Critical
- **Befund** [Code]:
  - `TradePlan` verlangt immer SL und TP. Es gibt nur Markt-Aufträge, im Simulator zur nächsten Eröffnung.
  - Ein nicht ausgeführter Auftrag verfällt nach einer Kerze. Limit und Stop brauchen dagegen Aufträge, die liegen bleiben.
  - `positionSize` kauft höchstens so viel, wie Guthaben da ist. Bei einem engen Stop-Loss wird das gewählte Risiko darum oft gar nicht erreicht.
  - Im Simulator ist nur eine Position gleichzeitig möglich. Im Live-Chart fehlen die Linien, sobald zwei offen sind (`LiveChart`).
- **Lösung:** ein Auftragsmodell mit Art (Markt, Limit, Stop), Richtung, Grösse, Hebel, wahlweise SL und TP. Details in 3.3.
- **Bedienung:** Long und Short bleiben fest unten. Ein Tipp öffnet ein flaches Blatt (höchstens 40 % der Höhe), der Chart bleibt sichtbar, Einstieg, SL, TP und Liquidation erscheinen dort sofort und lassen sich ziehen. Zahlenfelder bleiben als genaue Eingabe.

| Ablauf | Heute | Ziel |
|---|---|---|
| Markt-Auftrag mit Vorschlag | 2 Taps | 2 Taps |
| Limit-Auftrag | nicht möglich | 3 Taps, Preis im Chart ziehen |
| SL verschieben bei offener Position | nicht möglich | 1 Ziehen und 1 Bestätigung |
| Trendlinie zeichnen | 4 Taps, Blatt verdeckt den Chart | 3 Taps mit Favoritenleiste |
| Position schliessen | 1 Tap | 1 Tap und Rückmeldung mit Ergebnis |

### 3.3 Hebel bis 100x: was er wirklich bedeutet
Die Idee ist als Lernfaktor stark, wenn die App die Folgen zeigt statt nur einen Regler.

**Rechenmodell (Vorschlag):** isolierte Margin, also haftet nur der Einsatz dieser Position. Formel für den Liquidationspreis, vereinfacht und ohne Gebühren und Finanzierungskosten:
- Long: Einstieg × (1 − 1 / Hebel + Haltemargin)
- Short: Einstieg × (1 + 1 / Hebel − Haltemargin)
- Haltemargin 0.5 % `[ASSUMPTION]`. Diesen Satz verwendet [Bybit](https://www.bybit.com/en/help-center/article/UTA-Trading-Rules-Liquidation-Process?tabIndex=2) in seinen Rechenbeispielen. Echte Börsen haben Stufen nach Positionsgrösse.
- Börsen lösen meist nach dem Mark Price aus, einem über mehrere Börsen gerechneten Kurs ([IG](https://www.ig.com/uk/trading-strategies/liquidation-in-perpetual-futures--how-to-avoid-it-260717)). Die App hat nur einen Kurs und müsste das offen sagen.

**Eigene Auswertung:** Wie oft wäre eine Position ohne Stop-Loss liquidiert worden? Geprüft ist jeder 4-Stunden-Beginn vom 1.1.2020 bis 24.12.2026 (rund 15'300 Startpunkte, BTC/USD von Bitstamp, Haltemargin 0.5 %). Die Startpunkte überlappen sich, die Werte sind gerundet.

| Hebel | Abstand zur Liquidation | Long nach 4 Stunden | Long nach 1 Tag | Long nach 7 Tagen | Short nach 7 Tagen |
|---|---|---|---|---|---|
| 5x | 19.5 % | 0 % | 0 % | 4 % | 5 % |
| 10x | 9.5 % | 0 % | 2 % | 18 % | 21 % |
| 25x | 3.5 % | 3 % | 19 % | 57 % | 59 % |
| 50x | 1.5 % | 16 % | 49 % | 80 % | 82 % |
| 100x | 0.5 % | 53 % | 80 % | 93 % | 94 % |

**Drei Folgen für die Gestaltung**
1. **Gebühren zählen auf die ganze Position.** Bei 1'000 Franken Margin und 100x sind das 100'000 Franken Position. Mit den heute angenommenen 0.1 % kosten Kauf und Verkauf zusammen 200 Franken, also 20 % des Einsatzes.
2. **Hebel ist nicht Risiko.** Bei fester Positionsgrösse und Stop-Loss ändert der Hebel nur, wie viel Margin gebunden ist. Das Blatt soll deshalb zuerst Risiko und Stop-Loss zeigen, dann den Hebel.
3. **Der Stop-Loss muss vor der Liquidation liegen.** Sonst greift er nie. Diese Prüfung gehört ins Auftragsblatt, mit klarer Meldung.

Aus erzieherischen Gründen würde ich 100x nicht sperren, aber mit 1x starten und Abstand zur Liquidation in Prozent, Franken und «mittleren Kerzen» (ATR) anzeigen.

### 3.4 Live-Kurs passt nicht zu 100x (Kriterium 6), High
- **Befund** [Code]: CoinGecko wird jede Minute abgefragt, Bitpanda alle zehn Sekunden (`DemoViewModel.kt`). Im CoinGecko-Verlauf stehen nur einzelne Kurse, am letzten Tag alle fünf Minuten, ohne Hoch und Tief. Das Volumen fehlt dort ganz.
- **Auswirkung:** Eine Liquidation bei 0.5 % Abstand kann zwischen zwei Abfragen passieren und unbemerkt bleiben. Das Ergebnis wäre zu gut.
- **Lösung:** Hohe Hebel gehören ins Replay, dort sind Hoch und Tief jeder Kerze bekannt. Im Live-Konto zeigt die App das Alter des Kurses und ab 25x einen Hinweis zur Genauigkeit. Die Grenze ist ein Vorschlag `[ASSUMPTION]`. Mit Bitpanda ist Yannics Schlüssel noch nicht erprobt `[VERIFY IN CODE]`.

### 3.5 Replay statt Übungsliste (Kriterien 1, 2), Critical
- **Befund** [Code]: 24 Übungen zu 140 Kerzen, zwölf davon mit echten Bitcoin-Tageskerzen. Weiter geht es um eine oder fünf Kerzen. Es gibt keinen Wechsel der Zeiteinheit und keine freie Wahl des Zeitraums.
- **Vergleich:** [TradingView](https://www.tradingview.com/support/solutions/43000712747-bar-replay-how-and-why-to-test-a-strategy-in-the-past/) bietet Startdatum, Zufallsstart, Abspielen, Einzelschritt und wählbares Tempo.
- **Lösung:** ein Replay über die ganze Bitcoin-Geschichte ab 2012, mit Zufallsstart als Standard. Datum und Preisniveau bleiben auf Wunsch verdeckt, damit man den Verlauf nicht wiedererkennt. Die 24 Übungen bleiben als «geführte Übungen».
- **Daten:** Tages- und 4-Stunden-Kerzen ab 2012 liegen vor. Die 4-Stunden-Datei ist komprimiert rund 0.6 MB gross und passt in die App. Stundenkerzen liessen sich aus derselben Quelle erstellen. Lizenz und Pflichtangaben stehen in `docs/quellen.md`.
- **Haken** [Code]: Ein 200er-Durchschnitt braucht 200 Kerzen Vorlauf. Die heutigen Übungen haben nur 140, darum fehlt er dort zwingend.

### 3.6 Zeichenwerkzeuge (Kriterien 2, 5), High

| Wunsch | Stand [Code] | Lücke |
|---|---|---|
| Trendlinie | vorhanden, endet am zweiten Punkt | Verlängerung nach rechts |
| Horizontale Linie | vorhanden | Preis an der Achse |
| Unterstützungs- und Widerstandszone | nur in Lektionen (`Zone`) | als Werkzeug |
| Kanal | fehlt | neu, drei Punkte |
| Fibonacci | Retracement, Extension, Projektion, Expansion nach Roller | Niveaus wählbar, Füllung |
| Mess-Tool | fehlt | Preis, Prozent, Anzahl Kerzen |
| Positions-Overlay | Linien für Einstieg, SL, TP | Flächen, R:R, Liquidation, ziehbar |
| Magnet | rastet auf Hoch oder Tief in zwei Kerzen Umkreis ein | Eröffnung und Schluss, dazu schwach und stark wie bei [TradingView](https://www.tradingview.com/chart/TSLA/qw8dRAeQ-TradingView-Masterclass-How-To-Use-Drawing-Tools/) |
| Ebenen | nur «letzte rückgängig» | Liste mit Auge, Schloss und Löschen |
| Im Live-Chart | fehlt | gleiche Werkzeuge |

**Bedienung:** Statt des Blatts eine schmale Leiste mit vier Favoriten direkt über den Auftragsknöpfen. «Mehr» öffnet ein kompaktes Raster. Ein Tipp auf eine Zeichnung wählt sie aus und zeigt Farbe, Schloss und Löschen. Beim Setzen eines Punkts erscheint eine Lupe über dem Finger.

### 3.7 Indikatoren und Felder (Kriterien 3, 6), High
- **Befund** [Code]: vorhanden sind SMA 10 und 20, Bollinger-Bänder, RSI, Stochastik und MACD. Der EMA wird für den MACD schon berechnet, aber nicht angeboten. Es gibt höchstens ein eigenes Feld, und dieses **ersetzt das Volumen**.
- **Lösung:** EMA und SMA mit wählbarer Länge (Vorgabe 50 und 200), Volumen als feiner Hintergrund im Kursfeld, bis zu zwei Felder darunter, je einklappbar.
- **Volume Profile (Volumen pro Preisstufe):** machbar. Aus 4-Stunden-Kerzen nur grob, aus den Minutendaten der Quelle deutlich genauer.
- **Delta (Käufe minus Verkäufe): mit unseren Daten nicht ehrlich machbar.** Die Quelle trennt Käufe und Verkäufe nicht. Eine Schätzung aus der Kerzenfarbe müsste so heissen. Empfehlung: weglassen.

### 3.8 USE-Analyse: offene Frage
Im Repo und in den drei Büchern gibt es keine Definition von «USE» `[VERIFY IN CODE]`. Ohne deine Definition baue ich nichts dazu. Zwei bekannte Konzepte könnten gemeint sein:

| Mögliche Bedeutung | Regel | Mit unseren Daten? |
|---|---|---|
| Unberührtes Swing-Extrem | Ein markantes Hoch oder Tief, das der Kurs seither nicht mehr erreicht hat | ja, eindeutig berechenbar |
| Unfertiges Extrem («Poor High», «Poor Low») | Ein flaches Extrem ohne klare Ablehnung, das der Markt häufig nochmals anläuft ([LuxAlgo](https://www.luxalgo.com/library/concept/poor-high-poor-low/)) | nur mit einem Marktprofil aus Minutendaten |

**Benötigt von dir:** Woher kennst du den Begriff, und wann gilt ein Extrem als bereinigt: beim Berühren mit dem Docht oder erst mit dem Schlusskurs?

### 3.9 Gestaltung (Kriterien 3, 4), High

| Was generisch wirkt | Beleg | Richtung für den Brief |
|---|---|---|
| Türkise Pillen über die ganze Breite, 56 dp hoch | [Foto] fast jeder Screen | Rechteckige Knöpfe mit kleinem Radius. Farbe nur für Long und Short |
| Jede Zeile ist eine Karte mit 16 dp Innenabstand | [Foto] 6 Einträge pro Bildschirm | Flache Zeilen mit Trennlinie, 48 bis 56 dp, rund doppelt so viele Einträge |
| Marineblauer Grund mit bläulichen Flächen | `Color.kt` | Neutrales, fast schwarzes Grau. Light Mode in Weiss mit grauen Linien |
| Eine Farbe für Knopf, Zeichnung und Indikator | [Code] `primary` | Zurückhaltende Bedienfarbe, eigene Palette für Linien |
| Umschalter mit Häkchen und Pillenform | [Foto] «Lektion» | Unterstrichene Reiter oder kompakte Textumschalter |
| Erklärende Einleitung unter jedem Titel | [Foto] Simulator, Quiz | Weglassen oder hinter ein Info-Symbol |

- **Schrift:** Die Regel für `tnum` (gleich breite Ziffern) ist umgesetzt, alle Zahlen laufen über `NumberText` und `ChartCraftTheme.numbers`. Das muss auch für Hebel, Margin, Liquidation und Gewinn gelten. Für hohe Dichte fehlt eine Stufe um 13 sp.
- **Kontrast (berechnet, Dark Mode):** Haupttext 15.2:1, Nebentext 9.1:1, Grün 9.7:1, Rot 7.9:1. Alles gut lesbar. Die Rahmen inaktiver Knöpfe haben nur 1.8:1 und sind schwach erkennbar.
- **Farbbedeutung:** Pfeil, Vorzeichen und hohle oder gefüllte Kerzen sind vorhanden und bleiben. Die Liquidation braucht eine eigene Farbe mit Text und Symbol, sonst verwechselt man sie mit dem Stop-Loss.
- **Kein Klon:** TradingView ist Vorbild für die Bedienung. Logo, Symbole und Aussehen kopieren wir nicht.

### 3.10 Navigation und Einhandbedienung (Kriterien 1, 2), High
- **Befund** [Code]: Die App startet im Buch. Simulator und Demokonto haben je einen eigenen Chart mit unterschiedlichem Umfang. Im Demokonto liegt der Chart in einer scrollenden Liste, die Knöpfe Long und Short wandern mit und liegen rechnerisch knapp am unteren Rand.
- **Lösung:** **ein** Chart-Bildschirm für Live und Replay, mit festen Auftragsknöpfen unten. Vorschlag in Kapitel 5.
- Alle geprüften Knöpfe halten mindestens 48 dp ein. Dichte Zeilen dürfen das nicht unterschreiten.

### 3.11 Konto (Kriterium 6), Medium
- **Befund** [Code]: Start mit 10'000 Franken. «Neu starten» gibt es in den Einstellungen und behält das alte Konto in der Datenbank. Aufladen und ein eigener Startbetrag fehlen. Replay und Live buchen in dasselbe Konto.
- **Problem:** Im Replay vergehen Monate in Minuten. Verlauf und Statistik mischen so zwei Zeiten.
- **Lösung:** Startbetrag wählbar, «Aufladen» als eigene Buchung, damit Einzahlungen nie als Gewinn zählen. Getrennte Konten für Replay und Live, siehe Entscheidung 3.

### 3.12 Leistung im Chart (Kriterium 6), Medium
**Gut** [Code]: Es wird nur der sichtbare Ausschnitt gezeichnet, höchstens 200 Kerzen. Indikatoren werden nicht bei jedem Bild neu berechnet.

| Risiko | Beleg | Massnahme |
|---|---|---|
| Jede neue Kerze und jeder gesetzte Punkt berechnet alle Indikatoren neu | `RunningExercise.kt`, `remember(exercise)` | Nur bei neuen Kerzen, später fortlaufend. Wichtig ab einigen Tausend Kerzen |
| Verschieben löst eine Neuzusammensetzung samt Kurszeile aus | `viewport` wird im Aufbau gelesen | Zustand erst beim Zeichnen lesen, wie von [Google empfohlen](https://developer.android.com/develop/ui/compose/performance/bestpractices) |
| Strichmuster, Preisskala und Texte entstehen in jedem Bild neu | `ChartDrawing.kt` | Vorbereiten und wiederverwenden |
| Alles liegt auf einer einzigen Zeichenfläche | `CandleChart.kt` | Drei Ebenen: Kerzen, Zeichnungen, bewegliche Teile (Kurs, Fadenkreuz, Position) |
| Release ohne Optimierung | `isMinifyEnabled = false` in `app/build.gradle.kts` | Einschalten und gründlich testen, eigener PR |

Der laufende Gewinn und der Liquidationspreis sind einfache Rechnungen und kein Leistungsproblem. **Ziel für den Brief:** unter 16 ms pro Bild beim Verschieben mit 200 Kerzen, zwei Feldern und 20 Zeichnungen. Gemessen ist noch nichts `[VERIFY IN CODE]`.

### 3.13 Datenbank und Sicherung (harte Regel 3), Critical für die Umsetzung
Hebel, Margin, Auftragsart, Aufladen, Journal und Zeichnungen im freien Replay passen nicht in die heutigen Tabellen. Nötig sind eine Migration von Version 2 auf 3 ohne Datenverlust, Tests dafür und eine neue Version der Sicherungsdatei. Bestehende Trades gelten danach als Hebel 1x. Am sichersten kommt das in **einem** gut geplanten Schritt statt in vier kleinen.

---

## 4. Wissens-Bibliothek

### 4.1 Was abgedeckt ist
Gezählt sind Buchseiten, die mindestens eine Lektion im Repo als Quelle nennt. Das ist ein grobes Mass: Eine genannte Seite ist nicht automatisch vollständig behandelt.

| Buch | Abgedeckt | Gut vorhanden | Lücken |
|---|---|---|---|
| Salomon (ohne Übungsteil) | 130 von 311 Seiten, 42 % | Zonen, Trend, Umsatz, wichtigste Formationen, Candlesticks | Marktpsychologie, Chartarten, Phasen, Trendkanal und Trendfächer, Verbreiterung, Keil, V-Formation, Untertasse, SuperTrend, Regelwerk |
| Murphy (mit Anhängen) | 173 von 456 Seiten, 38 % | Trend, Umkehr- und Fortsetzungsformationen, Oszillatoren, Elliott-Grundlagen, Geldmanagement | Dow-Theorie, Open Interest und OBV, Langfristcharts, Point & Figure, Zyklen, Handelssysteme, Intermarket, Marktbreite, Market Profile |
| Roller (Kapitel 1 bis 6) | 66 von 154 Seiten, 43 % | Retracement, Extension, Projektion, Expansion, Cluster | Goldener Schnitt und Zahlenfolge, ABC- und ABCD-Muster, Gartley, Butterfly, Kanäle, Fächer, Zeitziele |

**Lektionen heute:** 43 Kapitel mit 28 Charts und 138 Fragen, mindestens drei pro Kapitel. Die Lektionen haben 293 bis 508 Wörter, im Schnitt rund 380. Der Themenplan sah 500 bis 800 vor, **nur eine Lektion erreicht das**. Deine Kritik «sehr kurz» ist also messbar berechtigt.

**In Arbeit, noch nicht im Repo:** neun fertige Kapitel (Grundlagen, Trendkanal, Trendfächer, Umkehrtag) und sieben im Entwurf (weitere Formationen).

### 4.2 Regeln zu Volltext und Quellen
`CLAUDE.md` verbietet geschützte Volltexte «weder in der App noch in den JSON-Seed-Daten oder im Repo». Diese Regel fasst zwei verschiedene Dinge zusammen:

- **Repo und APK:** Beides ist zurzeit öffentlich. Buchtext dort wäre eine Veröffentlichung. **Das Verbot soll bleiben**, auch nach dem Wechsel auf privat, weil Git nichts vergisst.
- **Dein Handy:** Das Schweizer Urheberrecht erlaubt die Verwendung im persönlichen Bereich. Vollständige Kopien gekaufter Werke sind nur *ausserhalb* dieses Kreises ausgeschlossen (Art. 19 URG, zitiert in [BGE 140 III 616](https://servat.unibe.ch/dfr/bge/c3140616.html)). Deine eigenen PDFs auf deinem eigenen Gerät zu lesen, ist damit nach meinem Verständnis zulässig. Das ist keine Rechtsberatung.

| Weg | Tiefe | Rechtliches Risiko | Aufwand | Empfehlung |
|---|---|---|---|---|
| Eigene Lektionen, ausführlicher und vollständig | hoch | gering, eigene Worte und Charts | gross | **Ja, Kern** |
| Kapitelstruktur der Bücher als Gerüst mit sichtbaren Lücken | mittel | gering, eigene Titel und Seitenzahlen | klein | **Ja**, zeigt den Weg zur Vollständigkeit |
| Feste Bausteine «Regel», «Ausnahme», «Fehlsignal», «Gegenbeispiel» pro Kapitel | hoch | gering | mittel | **Ja** |
| Eigene Notizen und Auszüge, nur auf dem Gerät | persönlich | gering bei privater Nutzung | mittel, Datenbank | **Ja** |
| Deine PDFs in der App öffnen, direkt auf der genannten Seite | vollständig, inkl. Originalgrafiken | gering bei privater Nutzung | mittel | **Ja, als Ergänzung** |
| Volltext in Repo oder APK | vollständig | hoch | klein | Nein |

**Zur PDF-Idee:** Du wählst die Datei einmal auf dem Handy aus. Jede Lektion nennt schon heute die Buchseiten, ein Tipp würde genau dort öffnen. Die PDFs kämen nie ins Repo und nie in die Sicherung, sie können Käuferangaben enthalten. Technisch reicht der in Android eingebaute PDF-Leser, Googles neue PDF-Bibliothek ist noch [Beta](https://developer.android.com/jetpack/androidx/releases/pdf). Dafür müsste die Regel in `CLAUDE.md` angepasst werden, das entscheidest du.

---

## 5. Neues UX-Konzept (Skizze)

**Drei Bereiche unten: Chart, Konto, Wissen.** Start ist der Chart.

| Bereich | Inhalt |
|---|---|
| **Chart** | Oben schmal: Markt, Zeiteinheit, Live oder Replay. Darunter Chart bis zum Rand, einklappbare Felder, Werkzeugleiste. Ganz unten fest: Short und Long, im Replay dazwischen Schritt und Abspielen |
| **Konto** | Kapital, freie Margin, offene Positionen, liegende Aufträge, Verlauf, Statistik, Journal. Aufladen und Zurücksetzen hier statt in den Einstellungen |
| **Wissen** | Inhaltsverzeichnis nach Themen, Suche, Kapitel mit Charts, Notizen und Buchseite. Fragen am Kapitelende bleiben freiwillig |

**Trennung von Chart und Auftragsblatt:** Das Blatt liegt nie über den letzten Kerzen. Beim Öffnen schrumpft der Chart, statt verdeckt zu werden. Ziehen im Chart und Zahlen im Blatt zeigen immer denselben Wert.

**Replay-Leiste:** Zufallsstart, Schritt, Abspielen in vier Tempi, automatischer Halt bei Ausführung, SL, TP oder Liquidation.

**Eigener Chart oder Bibliothek?**

| Möglichkeit | Einschätzung |
|---|---|
| Eigenen Chart ausbauen | **Empfohlen.** Volle Kontrolle über Werkzeuge, Aufträge und Vorlesefunktion, die Grundlage samt Tests besteht |
| [Lightweight Charts](https://github.com/tradingview/lightweight-charts-android) von TradingView | Frei nutzbar (Apache 2.0), läuft aber als Webseite in der App. Auf der Übersicht sind Zeichenwerkzeuge nur bei Advanced Charts aufgeführt, wir müssten sie wohl trotzdem selbst bauen |
| Advanced Charts von TradingView | Scheidet aus, laut [TradingView](https://www.tradingview.com/free-charting-libraries/) nicht für persönliche Nutzung oder Hobby |

---

## 6. Vorschläge für weitere Funktionen

| Nr. | Funktion | Nutzen | Aufwand | Hinweis |
|---|---|---|---|---|
| 1 | **Trade-Journal mit Fehler-Tags**: Grund für den Einstieg, Bild des Charts, Tags wie «zu früh», «SL verschoben», «gegen den Trend» | sehr hoch | mittel | Statistik pro Tag zeigt, welcher Fehler am meisten kostet |
| 2 | **Risiko-Rechner im Auftragsblatt**: Risiko in Prozent oder Franken, daraus Grösse, Margin und kleinster sinnvoller Hebel | sehr hoch | klein | Rechnung für 1x existiert schon |
| 3 | **Mehrere Zeiteinheiten**: Wechsel zwischen 4 Stunden, Tag und Woche ohne Blick in die Zukunft | hoch | mittel | Angefangene Kerzen dürfen nur Bekanntes enthalten |
| 4 | **Liquidations-Labor**: denselben Trade mit 1x, 10x und 100x nebeneinander abspielen | hoch | mittel | Macht Kapitel 3.3 erlebbar |
| 5 | **Statistik nach Setup**: Erwartungswert, grösster Rückgang und Trefferquote pro Muster, Richtung und Tageszeit | hoch | mittel | Unter 20 Trades mit Warnhinweis |
| 6 | **Realistische Ausführung**: Spread und Slippage als Annahme, wahlweise Finanzierungskosten | mittel | klein | Ein erfundenes Orderbuch würde Genauigkeit vortäuschen. Echte Orderbuch-Daten haben wir nicht |
| 7 | **Vom Chart ins Wissen**: Muster im Replay markieren, die App öffnet das passende Kapitel | mittel | klein | Verbindet beide Teile ohne Lernplan |
| 8 | **Regel-Sperre**: selbst gewähltes Limit, zum Beispiel Halt nach drei Verlusten am Tag | mittel | klein | Übt Disziplin, abschaltbar |

Empfohlen für die erste Version: 1, 2, 3 und 4.

---

## 7. Prüfung bestehender Entscheidungen

| Entscheidung | Einschätzung | Begründung | Bessere Alternative |
|---|---|---|---|
| Kein «Heute», kein Lernstand, keine Wiederholung | Behalten | Klarer Wunsch, bereits umgesetzt | |
| Start im Buch | Verwerfen | Eine Plattform beginnt beim Markt | Start im Chart |
| Eigene Bereiche Simulator und Demokonto | Anpassen | Zwei Charts mit unterschiedlichem Umfang | Ein Chart mit Live und Replay |
| Material 3 als Baukasten | Anpassen | Bedienhilfen sind gut, das Aussehen ist Standard | Eigene Formen, Farben und Dichte darauf |
| Kein Kredit im Demokonto | Verwerfen | Widerspricht dem Wunsch nach Hebel | Isolierte Margin mit Liquidation |
| SL und TP immer Pflicht | Anpassen | Gute Gewohnheit, aber keine echte Plattform | Vorgeschlagen, abwählbar mit deutlichem Hinweis |
| Bei SL und TP in derselben Kerze gilt der SL | Behalten | Ehrlich und vorsichtig | Mit feineren Kerzen genauer auflösen |
| Kurse beginnen bei 100 | Anpassen | Verhindert Wiedererkennen, wirkt aber künstlich | Im Replay wählbar: echt oder verdeckt |
| Fibonacci-Begriffe nach Roller | Behalten | Passt zu deinem Buch. TradingView nennt die Projektion «Trend-Based Fib Extension» | Beide Namen im Werkzeug zeigen |
| Höchstens ein Indikator-Feld | Verwerfen | Volumen geht verloren | Zwei Felder, Volumen im Kursfeld |
| Keine echten Aufträge | Behalten | Sicherheit | |
| Keine Volltexte in Repo und APK | Behalten | Öffentlich, unwiderruflich | PDFs nur lokal öffnen |

---

## 8. Vorgeschlagene Reihenfolge

Je Schritt ein Pull Request, nach Freigabe des Briefs.

1. **Neues Aussehen und Grundgerüst:** Farben, Formen, dichte Zeilen, drei Bereiche. Behebt auch den verdeckenden Knopf.
2. **Chart-Fundament:** Zeitachse, Kursmarke, freier Rand rechts, Skala von Hand, Ebenen, abgeschnittene Beschriftung.
3. **Datenmodell v3:** Aufträge, Margin, Hebel, Aufladen, Journal, getrennte Konten. Mit Migration und Sicherung.
4. **Auftragsblatt und Positionen im Chart:** Markt, Limit, Stop, Hebel, Liquidation, ziehbare Linien.
5. **Freies Replay:** ganze Bitcoin-Geschichte, Tempo, Zeiteinheiten.
6. **Zeichenwerkzeuge v2:** Auswahl, Kanal, Zone, Mess-Tool, Magnet, Ebenenliste.
7. **Indikatoren v2:** EMA und SMA 50/200, zwei Felder, Volume Profile.
8. **Journal und Statistik.**

**Wissen läuft parallel:** Neue Kapitel ändern nur Inhalte und stören den Umbau nicht.

---

## 9. Entscheidungen vor dem Brief

**1. Aufbau der App**
- **A (empfohlen): Chart zuerst.** Ein gemeinsamer Chart für Live und Replay, dazu Konto und Wissen.
- **B: Heutige Bereiche behalten**, nur Aussehen und Werkzeuge erneuern. Schneller, aber weiterhin zwei verschiedene Charts.

**2. Tiefe der Bibliothek**
- **A (empfohlen): Eigene Lektionen plus deine PDFs lokal.** Ein Tipp öffnet die passende Buchseite auf deinem Handy.
- **B: Nur eigene Lektionen und Notizen.** Einfacher, aber ohne Originaltext und Originalgrafik.

**3. Konten**
- **A (empfohlen): Replay und Live getrennt.** Beide aufladbar und zurücksetzbar, Statistik bleibt eindeutig.
- **B: Ein gemeinsames Konto** wie heute. Einfacher, aber die Zeiten mischen sich.

Dazu die offene Frage aus 3.8: Was bedeutet «USE» für dich genau?
