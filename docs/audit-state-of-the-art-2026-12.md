# Audit ChartCraft auf State-of-the-Art-Niveau

Stand: 25. Dezember 2026, geprüft ist Version 0.1.133 (`main`). Die früheren Audits bleiben unverändert.

**Grundlage:** Der gesamte Code und zehn Bilder von Yannics Handy (Version 0.1.133, dunkel, Kurse von Bitpanda). Sie zeigen Chart live und im Replay, Werkzeugliste, Setzen einer Trendlinie, Auftragsblatt, offene Position, Querformat, Inhaltsverzeichnis, ein Kapitel und die Einstellungen. **Nur im Code geprüft** sind die helle Ansicht, Konto, Indikatorenliste, PDF und die geführten Übungen. Die Bilder bleiben ausserhalb des Repos, weil es öffentlich ist.

**So sind die Aussagen zu lesen**
- **[Code]**: messbar, im Repo nachgelesen.
- **[Foto]**: auf einem Bild sichtbar.
- **[Fach]**: fachliche Einschätzung zu Bedienung oder Technik.
- **[Geschmack]**: Vorliebe, Yannic darf anders entscheiden.
- **Nicht beurteilbar ohne Gerät:** Bildrate, Vibration und Gefühl beim Zeichnen. Dafür steht am Schluss eine Testliste.

Pfade ohne Ordner meinen Dateien unter `app/src/main/java/ch/privat/chartcraft/`.

---

## 1. Gesamturteil

Der Unterbau trägt: ein gemeinsamer Chart, saubere Trennung der Fachlogik, sichere Datenbank, ehrliche Ausführung im Replay. **Das Zeichnen ist dagegen nur ein Setzen.** Nach dem letzten Punkt ist eine Zeichnung nicht mehr erreichbar, man kann nur die jeweils letzte entfernen. Dazu bewegt sich in der App fast nichts: Es gibt keinen eigenen Übergang, keinen Schwung und keine Vibration. Beides zusammen erklärt, warum sich die App trotz gutem Kern nicht professionell anfühlt.

### Die 10 wichtigsten Punkte

| Nr. | Punkt | Art | Priorität | Aufwand |
|---|---|---|---|---|
| 1 | Zeichnungen lassen sich weder antippen noch verschieben, ändern oder einzeln löschen | [Code] | Critical | gross |
| 2 | Beim Setzen gibt es keine Vorschau und keine Lupe. Der Punkt liegt unter dem Finger und ist nach dem Tippen fest | [Code] | Critical | mittel |
| 3 | Der Magnet zieht jeden Tipp auf ein Hoch oder Tief, egal wie weit es entfernt ist. Eine waagrechte Linie auf freier Höhe geht nur ohne Magnet | [Code] | High | klein |
| 4 | Farbe, Stärke, Linienart, Schloss und Auge fehlen im Datenmodell | [Code] | High | mittel, Datenbank |
| 5 | Jede Zeichnung braucht den Weg über ein Blatt, das den Chart verdeckt. Danach schaltet sich das Werkzeug aus | [Code] | High | mittel |
| 6 | Live mit CoinGecko erscheint die Warnung zum fehlenden Stop-Loss nie, ab 25x auch im Replay nicht | [Code] | High | klein |
| 7 | «Schliessen» einer Position wirkt sofort und liegt 8 dp neben «Anpassen» | [Code] | High | klein |
| 8 | Der von Hand gestreckte Massstab bleibt beim Wechsel des Zeitraums hängen. Kerzen verschwinden oder werden winzig, und nichts weist darauf hin | [Code] [Foto] | High | klein |
| 9 | Der Kurs steht mit 16 sp klein im Kopf und ohne Veränderung in Prozent | [Code] | High | klein |
| 10 | Kein Schwung beim Verschieben, keine eigenen Übergänge, keine Vibration | [Code] | Medium | mittel |

Knapp dahinter liegt das fehlende Journal: Ein Trade speichert weder Grund noch Fehler, darum lernt man aus dem Verlauf wenig (Teil D, Nr. 2).

### Die sieben Vermutungen

| Vermutung | Ergebnis | Beleg |
|---|---|---|
| Tipper werden nur bei aktivem Werkzeug verarbeitet | **Bestätigt.** Ohne Werkzeug ist die Aktion leer (`tap = null`). Der Chart erkennt den Tipper zwar, nutzt ihn aber nur für den Doppeltipp auf der Preisachse. Ein Test, ob der Finger eine Linie trifft, fehlt ganz | `feature/trade/TradeScreen.kt:349`, `ui/chart/CandleChart.kt:134-149` |
| Farbe und Stil fehlen in `SavedDrawing` | **Bestätigt.** Gespeichert sind nur Werkzeug, Punkte, Replay und Änderungszeit. Alle Zeichnungen nutzen eine feste Farbe, die Fibonacci-Werkzeuge eine zweite. Schloss, Auge und Reihenfolge fehlen auch | `data/user/UserEntities.kt:245`, `ui/chart/ChartDrawing.kt:273` |
| Die Werkzeugliste verdeckt den Chart, Favoriten fehlen | **Bestätigt**, auch auf dem Bild: Vom Chart ist nichts mehr zu sehen. Zehn Zeilen samt Erklärung, darunter «Letzte Zeichnung entfernen» und «Abbrechen» in gleicher Aufmachung | `feature/simulator/ToolSheet.kt:87-90` |
| Keine eigenen Übergänge | **Bestätigt.** Es gilt der Standard der Bibliothek, der beim Tabwechsel gleich aussieht wie beim Öffnen eines Kapitels | `ui/navigation/ChartCraftApp.kt:112` |
| Ab 25x verdrängt der Hebel-Hinweis die Warnung zum Stop-Loss | **Bestätigt, und es ist schlimmer.** Vor beiden steht der Hinweis «Hebel nur mit Bitpanda». Live ohne Schlüssel erscheint die Warnung darum nie, auch bei 1x. Mit Bitpanda-Schlüssel erscheint sie, aber nur unter 25x | `feature/trade/OrderSheet.kt:128-136` |
| «Schliessen» wirkt ohne Rückfrage direkt neben «Bearbeiten» | **Bestätigt.** Der Knopf heisst «Anpassen», die beiden sind gleich gross, gleich gefärbt und 8 dp auseinander | `feature/trade/AccountScreen.kt:99, 286-289` |
| Kurs klein und ohne Prozent | **Bestätigt.** 16 sp, darüber das Paar in 13 sp, keine Veränderung | `feature/trade/TradeScreen.kt:239-252` |

---

## 2. Stand der alten Befunde

Quelle: `docs/audit-redesign-v2.md` und `docs/ui-standards.md`.

| Alter Befund | Stand | Beleg oder Rest |
|---|---|---|
| Zeitachse, Kursmarke, freier Platz rechts | **Erledigt** | `TimeAxis.kt`, `drawLastPrice`, 15 freie Kerzen |
| Alte Zeichnungen drücken den Chart zusammen | **Erledigt** | `workspaceRange` in `ChartScale.kt` |
| Limit, Stop, Hebel, Margin, Liquidation | **Erledigt** | `OrderSheet.kt`, `Margin.kt` |
| Freies Replay mit Zufallsstart | **Erledigt** | `ReplayControls.kt` |
| Türkise Pillen, Karten, viel Leerraum | **Erledigt** | `Color.kt`, `Dimens.kt` (Radien 2 bis 8 dp) |
| Zeichnungen auswählen, verschieben, einzeln löschen | **Offen** | Teil A |
| Kanal, Zone, Mess-Tool, verlängerte Linie | **Erledigt** | `DrawingTool.kt` |
| Zeichnen im Live-Chart | **Erledigt** | `chart_drawing` ohne Replay |
| Favoritenleiste, Lupe, Ebenenliste | **Offen** | Teil A |
| Magnet auch auf Eröffnung und Schluss, schwach und stark | **Offen** | `snapToExtreme` kennt nur Hoch und Tief |
| Wählbare Fibonacci-Niveaus und Füllung | **Offen** | Verhältnisse sind fest |
| Flächen für Einstieg, SL und TP mit R:R im Chart | **Teilweise** | Linien ja, Flächen und R:R im Chart nein |
| Marken bei offener Position ziehen | **Teilweise** | Nur nach «Anpassen» im Konto |
| EMA, SMA 50 und 200, zwei Felder, Volumen im Kursfeld | **Erledigt** | `Indicators.kt`, `ChartDrawing.kt` |
| Volume Profile | **Offen** | siehe Teil D |
| Aufladen, getrennte Konten | **Erledigt** | Datenbank Version 3 |
| Live-Kurs zu selten für hohen Hebel | **Erledigt durch Sperre** | Hebel live nur mit Bitpanda |
| Abgeschnittene Beschriftung am rechten Rand («Tief» statt «Tief 2») | **Offen**, auf dem Bild von Kapitel 1.3 steht «80» statt «800» | `drawLabel` begrenzt an der ganzen Breite, gezeichnet wird nur bis zur Preisspalte |
| Antworten einmal mittig, einmal links | **Offen** | `QuizButton` in `ChapterQuiz.kt` |
| Verdeckender schwebender Knopf bei den Übungen | **Erledigt** | fester Knopf unter der Liste |
| Verschieben setzt den Aufbau neu zusammen | **Offen** | `viewport` wird im Aufbau gelesen, `TradeScreen.kt:350` |
| Alles auf einer Zeichenfläche | **Offen** | `CandleChart.kt:129` |
| Strichmuster und Texte entstehen in jedem Bild neu | **Offen** | `ChartDrawing.kt` |
| Release ohne Optimierung | **Offen** | `isMinifyEnabled = false` |
| Sprung vom Chart ins Kapitel, eigene PDFs | **Erledigt** | `ChapterLinks.kt`, `PdfScreen.kt` |
| Zu kurze und fehlende Kapitel | **In Arbeit** | eigener Pull Request |
| Journal mit Fehler-Tags, Liquidations-Labor, Statistik nach Setup, Regel-Sperre | **Offen** | Teil D |
| UI-Standards: 48 dp, Lade-, Leer- und Fehlerzustände, `tnum` | **Erledigt** | `Sizes.touchTarget`, `StateContainer`, `NumberStyles` |
| UI-Standards: häufige Aktionen unten | **Teilweise** | Zeichnen und Indikatoren liegen oben rechts |

---

## 3. Teil A: Zeichnen

### 3.1 Ablauf heute

Eine Trendlinie braucht **vier Tipper**: Stift oben rechts, Werkzeug im Blatt, Punkt 1, Punkt 2. Für die nächste Linie beginnt alles von vorn. Mit Favoritenleiste und aktivem Werkzeug sind es drei und danach zwei.

### 3.2 Setzen

| Thema | Ist [Code] | Ziel | Lücke |
|---|---|---|---|
| Vorschau | Nach Punkt 1 erscheint nur eine schwebende «1» über der Kerze. Der Punkt selbst ist nicht markiert [Foto], die Linie erst nach Punkt 2 da | Ab Punkt 1 folgt die Linie, das Rechteck oder das ganze Fibonacci-Raster dem Finger | Der vorläufige Punkt fehlt im Zustand (`Sketch`) |
| Punkt setzen | Der Punkt gilt beim Loslassen eines kurzen Tippers. Ein langer Druck öffnet stattdessen das Fadenkreuz | **Aufsetzen, schieben, loslassen.** Kurzer Tipper geht weiterhin | Neue Geste |
| Lupe | Fehlt | Kreis, 112 dp, 2-fach, Mitte 96 dp über dem Finger. Am oberen Rand weicht sie zur Seite aus. Nur beim Finger | Neu |
| Fadenkreuz beim Setzen | Fehlt | Feine Linien durch den Punkt, Preis an der Preisachse, Datum an der Zeitachse. Im verdeckten Replay ohne Datum | Teile von `drawCrosshair` wiederverwenden |
| Magnet | Ein oder aus. Sucht im Umkreis von zwei Kerzen das nächste Hoch oder Tief, **ohne Grenze beim Preis** | Drei Stufen: **aus**, **schwach** (nur innerhalb 16 dp), **stark** (immer der nächste Wert der Kerze). Werte: Eröffnung, Hoch, Tief, Schluss. Vorgabe schwach | `snapToExtreme` braucht Abstand in Bildpunkten |
| Finger | Genauigkeit einer ganzen Kerze | Waagrecht weiter kerzengenau, senkrecht stufenlos | in Ordnung |
| S Pen | Wird wie ein Finger behandelt | Punkt genau an der Spitze, ohne Lupe, Trefferbereich 12 statt 24 dp. Schwebt der Stift über dem Chart, zeigt er das Fadenkreuz schon vor dem Aufsetzen `[ASSUMPTION]`, am Gerät zu prüfen | Art des Eingabegeräts abfragen |
| Ungültige Punkte | Zwei Punkte auf derselben Kerze: Es passiert nichts, auch keine Meldung | Kurzer Hinweis: «Wähle eine andere Kerze.» | klein |
| Zeiteinheit | Ein Punkt im Tageschart merkt sich den Beginn des Tages. Im 4-Stunden-Chart liegt er darum auf der ersten Kerze und nicht auf jener mit dem Hoch | Beim Einrasten im Replay die Zeit der 4-Stunden-Kerze merken, die das Hoch enthält | klein, keine Datenbank |

**Warum nicht der versetzte Zeiger?** TradingView setzt Punkte auf dem Handy mit einem Zeiger, den man wie mit einem Mauspad verschiebt. Das ist sehr genau, braucht aber pro Punkt zwei Schritte und wirkt am Anfang fremd. Die Lupe braucht nur eine Bewegung. **Empfehlung: Lupe.** Reicht sie dir am Gerät nicht, lässt sich der versetzte Zeiger später ergänzen. [Fach]

### 3.3 Auswählen

| Thema | Ist | Ziel | Lücke |
|---|---|---|---|
| Antippen | Nicht möglich | Trefferbereich 24 dp um Linie und Punkte, beim S Pen 12 dp | Abstand Punkt zu Linie rechnen, reine Fachlogik mit Tests |
| Flächen | | Rechteck und Kanal: Rand zählt immer, die Fläche nur, wenn dort keine Linie liegt | |
| Griffe | Fehlen | Kreis 12 dp mit Ring, Greifbereich 48 dp. Kanal zusätzlich ein Griff für die Breite | |
| Ausgewählt | | Linie 1 dp stärker, Griffe sichtbar, Preis- und Zeitspanne an den Achsen hinterlegt | Nicht nur Farbe, Griffe und Leiste zeigen es auch |
| Überlappung | | Der nächste Treffer gewinnt, bei Gleichstand die oberste. **Nochmals tippen wählt die nächste darunter.** Liegen drei oder mehr übereinander, führt der Weg über die Objektliste | |
| Abwählen | | Tipp auf freie Fläche oder Zurück-Geste | |

### 3.4 Bearbeiten

| Thema | Ist | Ziel |
|---|---|---|
| Punkt verschieben | Nicht möglich | Griff ziehen, mit Lupe und Magnet wie beim Setzen |
| Ganze Zeichnung verschieben | Nicht möglich | Ausgewählte Linie ziehen. Der Magnet ist dabei aus, sonst springt die Form |
| Duplizieren | Fehlt | Kopie um 3 Kerzen und 24 dp versetzt, gleich ausgewählt |
| Sperren | Fehlt | Schloss: auswählbar, aber nicht verschiebbar. Dazu «Alle sperren» |
| Ausblenden | Fehlt | Auge pro Zeichnung und für alle |
| Löschen | Nur die letzte | Papierkorb in der Eigenschaftsleiste, ohne Rückfrage, dafür mit Meldung «Gelöscht» und «Rückgängig» für 5 Sekunden |
| Rückgängig und Wiederholen | Nur «Letzte Zeichnung entfernen», versteckt im Blatt | Zwei Pfeile, 50 Schritte, für Setzen, Verschieben, Ändern und Löschen. Gilt bis zum Schliessen der App oder zum Wechsel des Charts |

### 3.5 Anpassen

| Eigenschaft | Vorschlag | Gilt für |
|---|---|---|
| Farbe | 8 geprüfte Farben, jede mit eigenem Wert für Hell und Dunkel. Kontrast zum Hintergrund mindestens 3:1. Kein freies Farbrad | alle |
| Stärke | 1, 2, 3, 4 dp | alle Linien |
| Linienart | durchgezogen, gestrichelt, gepunktet | alle Linien |
| Füllung | 0, 10, 20, 30 % | Rechteck, Kanal, Fibonacci |
| Verlängern | keine, rechts, beide Seiten | Trendlinie. Ersetzt langfristig «Verlängerte Linie», bestehende bleiben |
| Beschriftung | Freier Text bis 40 Zeichen, dazu wahlweise der Preis | Linie, waagrechte Linie, Rechteck |
| Fibonacci-Niveaus | Jedes Niveau an oder aus. Preis neben dem Verhältnis. Linien nur zwischen den Punkten und nach rechts statt über den ganzen Chart | vier Fibonacci-Werkzeuge |
| Eigener Standard | «Als Standard merken» pro Werkzeug, dazu «Auf Werkseinstellung» | alle |

Grün und Rot bleiben aus der Farbauswahl draussen, weil sie in ChartCraft Long und Short bedeuten. [Fach]

### 3.6 Zugriff

- **Favoritenleiste:** schwebend und verschiebbar, 48 dp hoch, 4 bis 6 Werkzeuge plus Griff. Sie rastet oben oder unten ein und merkt sich den Ort. Erster Ort ist unten über der Kursleiste, weil der Daumen dort hinkommt. Ein langer Druck in der Werkzeugliste nimmt ein Werkzeug auf oder heraus. Vorgabe: Trendlinie, waagrechte Linie, Zone, Fibonacci-Retracement, Messen.
- **Werkzeugliste:** Raster mit drei Spalten in zwei Gruppen (Linien und Flächen, Fibonacci), höchstens 45 % der Höhe. Die Erklärungen stehen hinter dem Buch-Symbol.
- **Werkzeug bleibt aktiv:** Schalter mit Schloss-Symbol. Vorgabe aus, dann ist die neue Zeichnung gleich ausgewählt und anpassbar.
- **Objektliste:** alle Zeichnungen mit Symbol, Name oder Text, Auge, Schloss, Papierkorb. Ein Tipp wählt aus und schiebt den Chart dorthin. Sie ist zugleich der Weg für TalkBack: Punkte lassen sich dort als Zahlen eingeben (Backlog 7).

### 3.7 Konflikte zwischen den Gesten

Heute liegen fünf getrennte Empfänger auf derselben Fläche. Das geht gut, solange es nichts auszuwählen gibt. **Vorschlag: ein einziger Empfänger, der beim Aufsetzen entscheidet**, in dieser Reihenfolge:

| Rang | Situation beim Aufsetzen | Ergebnis |
|---|---|---|
| 1 | Zweiter Finger kommt dazu | Zoom und Verschieben. Ein angefangener Punkt wird verworfen |
| 2 | Finger auf der Preisachse | Massstab strecken |
| 3 | Werkzeug aktiv | Punkt setzen. Verschieben geht mit zwei Fingern |
| 4 | Griff der ausgewählten Zeichnung | Punkt verschieben |
| 5 | Marke von SL, TP oder Auftrag, ziehbar (heute nur bei offenem Blatt) | Marke verschieben |
| 6 | Ausgewählte Zeichnung, nicht gesperrt | Ganze Zeichnung verschieben |
| 7 | Langer Druck auf freier Fläche | Fadenkreuz. Es bleibt nach dem Loslassen stehen, der nächste Tipp schliesst es |
| 8 | Ziehen auf freier Fläche | Chart verschieben, mit Schwung |
| 9 | Kurzer Tipp | Auswählen, sonst abwählen |

**Regel für Geld:** Ist das Auftragsblatt offen, haben SL und TP Vorrang und Zeichnungen sind nicht greifbar. So verschiebt niemand aus Versehen eine Marke statt einer Linie.

### 3.8 Skizze der Bedienung

```
┌──────────────────────────────────────────┐
│ BTC/CHF  Live | Replay                ⚙  │
│ 68'412.50   +1.24 %                      │
│ 1T 1W 1M 1J                      ƒ   ✎   │
├──────────────────────────────────────────┤
│                         ┌──────────────┐ │
│              ╱○         │ ● 2dp ┄ ⧉ 🔒 🗑 ⋯│ │ Eigenschaftsleiste,
│           ╱             └──────────────┘ │ nur bei Auswahl
│   ┃    ╱   ┃                       68'900│
│ ┃ ┃ ○╱   ┃ ┃ ┃                     68'412│
│ ┃        ┃                         67'800│
│                                          │
│ ┌────────────────────────────────┐       │
│ │ ⠿  ╱  ─  ▭  F  ↔   🔒  ↶  ↷  ≡ │       │ Favoritenleiste,
│ └────────────────────────────────┘       │ verschiebbar
│ 21.12.      22.12.      23.12.           │
├──────────────────────────────────────────┤
│   [ Short ]                [ Long ]      │
└──────────────────────────────────────────┘
```

Die Eigenschaftsleiste erscheint in der Hälfte des Charts, in der die Zeichnung nicht liegt. Die Symbole werden selbst gezeichnet.

### 3.9 Datenbank und Sicherung

**Datenbank Version 4** ergänzt `chart_drawing` nur um Spalten, sie löscht und verschiebt nichts:

| Spalte | Vorgabe für bestehende Zeichnungen |
|---|---|
| `styleJson` (Farbe, Stärke, Art, Füllung, Verlängerung, Niveaus) | leer, das heisst heutiges Aussehen |
| `label` | leer |
| `locked`, `hidden` | nein |
| `position` (Reihenfolge) | bisherige Änderungszeit |

- **Warum `position`?** Heute bestimmt `updatedAt` die Reihenfolge. Sobald man Zeichnungen ändern kann, würde jede Änderung die Linie nach oben holen und «Rückgängig» träfe die falsche.
- **Bestehende Zeichnungen:** ID, Werkzeug und Punkte bleiben unberührt. Der Migrationstest vergleicht jede Zeile vorher und nachher.
- **Sicherung Version 4:** Die neuen Felder haben Vorgaben, darum lassen sich Dateien der Versionen 1 bis 3 weiterhin einlesen. Eine ältere App lehnt eine neue Datei mit Meldung ab, das ist schon so gebaut.
- **Import:** Er ergänzt nur. Eine gelöschte Zeichnung kommt beim Einspielen einer älteren Sicherung zurück. Das ist heute schon so und bleibt.
- **Eigene Standards, Favoriten und Ort der Leiste** sind Einstellungen des Geräts wie die Indikatoren. Sie brauchen keine Tabelle.
- **Übungen** speichern Zeichnungen in einer eigenen Tabelle (`sim_drawing`) mit Kerzennummern. Vorschlag: Auswählen, Verschieben und Löschen kommen auch dort, Farbe und Stil vorerst nicht.

---

## 4. Teile B und C

Aufwand: **S** bis ein halber, **M** ein ganzer, **L** mehrere kleine Pull Requests.

### 4.1 Teil B: alle Screens

| Nr. | Ort | Problem | Lösung mit Werten | Priorität | Aufwand |
|---|---|---|---|---|---|
| B1 | Chart, `TradeScreen.kt`, `Header` | Kurs 16 sp, ohne Veränderung [Code] | Kurs 24 sp, daneben Vorzeichen, Betrag und Prozent in 13 sp. Live gegenüber dem Beginn des gewählten Zeitraums, im Replay gegenüber dem Schluss des Vortags. Die Bezugsgrösse steht für TalkBack im Text | High | S |
| B1a | Chart, `manualRange` in `CandleChart.kt` | Wer die Preisachse einmal zieht, behält diesen Massstab auch bei einem anderen Zeitraum oder Replay-Ausschnitt, sofern der Chart nicht neu aufgebaut wird. Zurück geht es nur mit einem Doppeltipp auf die Achse, den nirgends etwas erklärt [Code]. Auf dem Live-Bild reicht die Achse von etwa 17'000 bis 58'000, die Kerzen nur von 35'000 bis 51'000. Im Replay-Bild sind Kerzen unten abgeschnitten. Nach dem Drehen passte der Massstab wieder [Foto]. Das spricht für diese Ursache, bewiesen ist sie nicht | Massstab beim Wechsel von Zeitraum, Einheit und Replay zurücksetzen. Solange er von Hand gilt, steht «Auto» als Knopf (48 dp) unten in der Preisachse, ein Tipp setzt zurück | High | S |
| B1b | Chart, `drawVolume` | Beim Kurs von Bitpanda ist der letzte Volumenbalken riesig, alle anderen schrumpfen auf wenige Pixel [Foto]. Der höchste Wert bestimmt die Skala [Code]. Vermutung: Die laufende Kerze liefert das Volumen anders als die abgeschlossenen, das muss eine echte Antwort zeigen | Zuerst Ursache klären. Unabhängig davon die Skala am 95. Perzentil ausrichten und höhere Balken oben kappen | High | S |
| B1c | Chart, Kopf und Kursmarke | Zwei «aktuelle» Kurse gleichzeitig: oben 42'939.40, an der Achse 42'940.23 [Foto]. Oben steht der Mittelkurs, an der Achse der Schluss der letzten Kerze [Code] | Eine Quelle: Die laufende Kerze und die Marke übernehmen den Kurs aus dem Kopf | Medium | S |
| B1d | Chart, `drawPriceLines` und Preisachse | Beschriftungen von Einstieg, SL und Liquidation liegen über den Kerzen, bei engem Abstand auch übereinander. Die Kursmarke verdeckt halb eine Achsenzahl [Foto] | Marken als Schild in der Preisspalte, bei Enge senkrecht auseinandergeschoben. Achsenzahlen im Abstand unter 16 dp zur Kursmarke weglassen | High | M |
| B2 | Chart, `Toolbar` | Zeichnen und Indikatoren oben rechts, auf dem grossen Display mit dem Daumen schlecht erreichbar [Fach] | Favoritenleiste unten (Teil A). Indikatoren wandern mit in diese Leiste | High | M |
| B3 | Chart, `Messages` | Quelle und Uhrzeit belegen dauernd eine eigene Zeile [Code] | «Powered by CoinGecko» ist Pflicht und bleibt. Die Zeile rückt klein in die untere linke Ecke des Charts | Low | S |
| B4 | Chart, `PositionsRow` | Tippen führt ins Konto. SL und TP lassen sich erst dort und nach «Anpassen» ziehen [Code] | Ein Tipp auf die Marke im Chart öffnet «Marken anpassen» direkt | High | M |
| B5 | Chart, `CandleChart.kt` | Das Fadenkreuz verschwindet beim Loslassen, Werte lassen sich nicht in Ruhe lesen [Code] | Stehen lassen bis zum nächsten Tipp, OHLC-Zeile zusätzlich mit Veränderung in Prozent | Medium | S |
| B6 | Chart, `drawLabel` | Beschriftungen werden am rechten Rand abgeschnitten [Code] | Grenze ist die Preisspalte statt der ganzen Breite | Medium | S |
| B7 | Chart, `ChartViewport.kt` | Zoom nur zwischen 30 und 200 Kerzen [Code] | 15 bis 500. Unter 3 dp pro Kerze als Linie zeichnen | Medium | M |
| B8 | Auftragsblatt, `Hint` | Nur ein Hinweis, die wichtigste Warnung verliert [Code] | Fehlender Stop-Loss hat immer Vorrang und steht direkt unter dem Feld. Hebel-Hinweise stehen bei der Hebelwahl | High | S |
| B8a | Auftragsblatt, Fehler beim Stop-Loss | Liegt der Stop-Loss hinter der Liquidation, stehen Grösse und Margin auf 0, die Fehlermeldung bricht in vier Zeilen um und der Knopf ist grau [Foto]. Was genau hilft, muss man selbst ausprobieren | Meldung über die ganze Breite, dazu ein Knopf mit der Lösung, zum Beispiel «Auf 10x senken». Die Rechnung dafür gibt es schon (`leverageFor`). Grösse und Margin als «–» statt 0 | High | S |
| B9 | Auftragsblatt, `Choice` | Sieben Hebelstufen in einer verschiebbaren Zeile. **«100x» ist abgeschnitten und liest sich als «10»** [Foto] | Alle sieben Stufen gleichzeitig zeigen, volle Breite, Beschriftung darüber | High | S |
| B10 | Auftragsblatt, `Summary` | Bis zu sechs Werte brechen frei um, ihre Lage ändert beim Tippen [Code]. Die Liquidation, bei hohem Hebel der wichtigste Wert, liegt halb verdeckt unter dem Knopf [Foto] | Festes Raster mit drei Spalten, Zahlen rechtsbündig, Liquidation in der ersten Zeile | High | S |
| B11 | Auftragsblatt, `ReadButton` | Drei Textknöpfe «nachlesen» unter dem Wichtigen [Code] | Ein Buch-Symbol neben der jeweiligen Beschriftung | Low | S |
| B12 | Auftragsblatt, Tastatur | Unter 440 dp Höhe verschwindet der Chart, das Feld bleibt sichtbar [Code] | In Ordnung. Zusätzlich beim Antippen den ganzen Preis markieren | Low | S |
| B13 | Replay, `ReplayBar` | Tempo wechselt nur im Kreis: Von 10/s zurück auf 1/s ja, eine Stufe zurück nein [Code] | Langer Druck öffnet die vier Stufen | Low | S |
| B14 | Replay, `ReplayBar` | Kein Halt an frei gewählter Stelle, zum Beispiel an einer Linie [Code] | Siehe Teil D, Nr. 4 | Medium | M |
| B15 | Replay, `Timeframe` | Nur 4 Stunden und Tag [Code] | Woche ergänzen. Die angefangene Woche zeigt nur Bekanntes | Medium | M |
| B15a | Chart, nach dem Eröffnen | Die Position beginnt sofort im Minus, ohne Erklärung [Foto]. Die Meldung «Die Position ist eröffnet.» belegt eine Zeile, bis man sie schliesst | Einmaliger Zusatz «Enthält die Gebühren». Erfolgsmeldungen verschwinden nach 4 Sekunden, Fehler bleiben | Medium | S |
| B16 | Konto, `PositionRow` | «Schliessen» ohne Rückfrage neben «Anpassen» [Code] | Links «Anpassen», rechts «Schliessen» mit 24 dp Abstand. Der erste Tipp macht daraus für 3 Sekunden «Wirklich schliessen? +124.50», der zweite bestätigt | High | S |
| B17 | Konto, `OrderRow` | Auftrag löschen ohne Rückfrage [Code] | Meldung mit «Rückgängig» für 5 Sekunden genügt | Medium | S |
| B18 | Konto, `Balance` und `PositionRow` | Werte brechen frei um und stehen nicht untereinander [Code] | Raster mit drei Spalten, `tnum`, rechtsbündig | Medium | S |
| B19 | Konto, `HistoryRow` | Abgeschlossene Trades lassen sich nicht öffnen [Code] | Tipp öffnet den Chart an der Stelle des Trades, mit Einstieg, SL, TP und Ausstieg | High für das Üben | M |
| B20 | Konto, `Balance` | «Zurücksetzen» gleich gross neben «Aufladen» [Code] | «Zurücksetzen» ins Menü. Die Rückfrage gibt es schon | Low | S |
| B21 | Wissen, `ContentsScreen.kt` | Lange Liste, bald rund 90 Kapitel [Code] | Teile auf- und zuklappbar, Anzahl Kapitel im Titel. Bei Suche alles offen | High | S |
| B22 | Kapitel, `ChapterScreen.kt` | Kopfchart steht im Text oft nochmals [Code] | Oben nur zeigen, wenn die Lektion keinen eigenen Chart hat | Medium | S |
| B23 | Kapitel, `ScreenHeader` | Keine Sprungmöglichkeit innerhalb langer Lektionen [Code] | Kleine Leiste mit Abschnitten, beim Lesen mitlaufend | Low | M |
| B24 | Fragen, `QuizButton` | Einzeilige Antworten mittig, mehrzeilige links [Code]. Die graue Schrift wirkt wie gesperrt, auch bei «Schlüssel entfernen» und «Sicherung einspielen» [Foto] | Immer linksbündig, 12 dp Innenabstand, Schrift in der normalen Textfarbe | Medium | S |
| B25 | Fragen, `Resolution` | Nach der Antwort sind die übrigen Antworten weg [Code] | Alle stehen lassen, richtige mit Häkchen, gewählte mit Kreuz | Medium | S |
| B25a | Kapitel, «Zum Nachlesen» | Ohne verbundenes PDF sind die Seitenangaben reiner Text. Nichts sagt, dass sie das Buch öffnen könnten [Foto] | Einmal pro Kapitel der Link «Eigenes PDF verbinden» | Low | S |
| B26 | PDF, `PdfScreen.kt` | Blättern nur mit kleinen Knöpfen, kein Doppeltipp zum Vergrössern, Position springt am Rand [Code] | Wischen zum Blättern bei Vergrösserung 1, Doppeltipp 1x oder 2x, Verschiebung am Rand begrenzen | Medium | M |
| B27 | PDF, Fusszeile | «Seite 12. Stimmt nicht?» als dauernder Text [Geschmack] | Nur «Seite 12», die Korrektur ins Menü | Low | S |
| B28 | Übungen, `RunningExercise.kt` | Eigene Werkzeugzeile, eigenes Auftragsblatt (`TradeSheet`) und keine Zeitachse. Es wirkt wie eine andere App [Fach] | Werkzeuge und Leisten aus dem Chart übernehmen. Ohne Datum bleibt es, weil es den Verlauf verraten würde | Medium | M |
| B29 | Übungen, Liste | In Ordnung | | | |
| B30 | Einstellungen, `SettingsScreen.kt` | Alles auf einer Seite, wächst mit den Zeichenvorgaben [Fach] | Gruppen mit Unterseiten: Kurse, Chart und Zeichnen, Bücher, Sicherung, Über | Medium | M |
| B31 | Einstellungen | Kein Schalter für Hell und Dunkel, es gilt das Gerät [Code]. Yannic hat ihn in der App gesucht und nicht gefunden | Auswahl Gerät, Hell, Dunkel | Medium | S |
| B31a | Einstellungen, `PriceSource` | «Schlüssel entfernen» löscht sofort und ohne Rückfrage. Der Schlüssel ist danach neu einzugeben [Code] | Rückfrage mit den Folgen: Kurse von CoinGecko, kein Hebel live | Medium | S |
| B32 | Sicherung, `BackupSection.kt` | Kein Hinweis, wenn die letzte Sicherung lange her ist [Code] | Ab 30 Tagen eine Zeile im Konto, wegwischbar. Vorschau und Fehlertexte sind in Ordnung | Medium | S |
| B33 | Alle, Querformat | Chart und Bedienung nebeneinander [Code]. Die Navigation unten nimmt rund ein Viertel der Höhe, dem Chart bleiben etwa 60 % der Breite [Foto] | Navigation im Querformat als schmale Leiste links (80 dp), dazu ein Knopf für Vollbild | Medium | M |
| B34 | Alle, grosse Schrift | Beschriftungen in Reitern sind auf das 1.5-Fache begrenzt, Fliesstext wächst mit [Code] | In Ordnung. Raster aus B10 und B18 ab 1.3-fach auf zwei Spalten | Medium | S |
| B35 | Chart, TalkBack | Verlauf wird beschrieben, Zeichnungen nicht. Zeichnen geht nicht [Code] | Zeichnungen in die Beschreibung, Eingabe über die Objektliste | Medium | M |
| B36 | Alle, Zustände | Laden, leer und Fehler sind einheitlich gelöst [Code] | In Ordnung | | |
| B37 | Navigation | Drei Bereiche, eigener Verlauf je Bereich [Code] | In Ordnung | | |

### 4.2 Teil C: Bewegung und Haptik

Heute gibt es in der App **keine einzige eigene Animation und keine Vibration** [Code]. Grundsatz: Bewegung erklärt, woher etwas kommt. Im Chart gilt Ruhe, Zahlen dürfen nie nachlaufen.

| Nr. | Ort | Zweck | Lösung mit Werten | Priorität | Aufwand |
|---|---|---|---|---|---|
| C1 | `NavDisplay`, Seite öffnen | Tiefe zeigen | Neue Seite 48 dp von rechts und einblenden, 300 ms, `emphasizedDecelerate` | High | S |
| C2 | `NavDisplay`, zurück | Umkehrung | 250 ms, `emphasizedAccelerate`. Bei der Zurück-Geste folgt die Seite dem Finger (`predictivePopTransitionSpec`) | High | S |
| C3 | Tabwechsel | Kein Vor und Zurück vortäuschen | Nur Überblenden, 150 ms, linear | High | S |
| C4 | Auftragsblatt | Zusammenhang mit dem Chart | Blatt fährt 250 ms hoch, Chart schrumpft gleichzeitig. Zuziehen mit dem Finger ab 40 % der Höhe | Medium | M |
| C5 | Dialoge und Blätter | | Standard von Material 3 genügt | | |
| C6 | Kursänderung | Veränderung bemerken | Hintergrund der Zahl 400 ms leicht grün oder rot, dazu bleibt das Vorzeichen. Zahl springt sofort | Medium | S |
| C7 | Neue Kerze im Replay | Fluss | Chart rückt in 120 ms um eine Kerze, linear. Ab 4 Kerzen pro Sekunde ohne Animation | Medium | S |
| C8 | Verschieben | Natürliches Gefühl | Schwung mit der Standardabbremsung von Android, Halt am Rand. Berühren stoppt sofort | High | S |
| C9 | Zoom | Genauigkeit | Folgt direkt den Fingern, ohne Nachlauf. Doppeltipp auf die Zeitachse setzt in 200 ms zurück | Medium | S |
| C10 | «Zur neuesten Kerze» | Orientierung | 300 ms hinfahren, bei mehr als zwei Bildschirmen springen | Low | S |
| C11 | Auswahl einer Zeichnung | Rückmeldung | Griffe wachsen in 100 ms von 0 auf 12 dp, Leiste blendet 150 ms ein | High | S, mit Teil A |

| Nr. | Vibration | Stärke |
|---|---|---|
| C12 | Magnet rastet ein | sehr leicht (`SegmentTick`), höchstens alle 50 ms |
| C13 | Zeichnung ausgewählt, Fadenkreuz geöffnet | leicht (`LongPress`) |
| C14 | SL oder TP überquert den Einstieg oder die Liquidation | leicht (`SegmentTick`) |
| C15 | Auftrag ausgeführt oder Take-Profit | bestätigend (`Confirm`) |
| C16 | Stop-Loss oder Liquidation | ablehnend (`Reject`) |

Android empfiehlt, kurze und leichte Aktionen nur schwach und Wichtiges stärker zu melden ([Richtlinie](https://source.android.com/devices/input/haptics/haptics-ux-design?hl=en)). Beim Abspielen im Replay vibriert darum nur ein Ereignis, nie eine Kerze.

**Reduzierte Animationen:** Steht die Animationsdauer in Android auf 0, entfallen C1 bis C4, C7 und C10. Schwung und Zoom bleiben, sie folgen dem Finger. Vibration folgt der Einstellung des Geräts und lässt sich in der App abschalten.

**Bildrate:** Bei 120 Hz bleiben pro Bild 8.3 ms. Bekannte Bremsen im Code:
1. Der Ausschnitt wird im Aufbau gelesen. Jedes Verschieben setzt den Chart samt Kurszeile neu zusammen.
2. Kerzen, Zeichnungen und Fadenkreuz liegen auf einer Fläche. Beim Ziehen eines Griffs würde alles neu gezeichnet.
3. Texte und Strichmuster entstehen in jedem Bild neu.
4. Die Release-Version ist nicht optimiert.

Diese vier Punkte kommen **vor** den Griffen und dem Schwung, sonst ruckelt genau das Neue. Compose kann zudem eine hohe Bildrate verlangen ([`preferredFrameRate`](https://developer.android.com/reference/kotlin/androidx/compose/ui/preferredFrameRate.modifier)), sinnvoll nur während des Ziehens.

---

## 5. Teil D: neue Funktionen

**Verglichen:** [TradingView](https://play.google.com/store/apps/details?id=com.tradingview.tradingviewapp&hl=en-NZ), [cTrader](https://apps.apple.com/us/app/spotware-ctrader/id767428811), [thinkorswim mobile](https://www.schwab.com/trading/thinkorswim/mobile-app), [FX Replay](https://www.fxreplay.com/features), [TradeZella](https://www.tradezella.com/trade-replay) und [TradeReplay](https://apps.apple.com/app/id6766245495) (für den Mac). Grundlage sind deren Seiten, die Apps selbst habe ich nicht benutzt. Bei FX Replay und TradeZella erwähnen die geprüften Seiten keine Handy-App. Genau dort liegt die Chance: Replay, Journal und Zeichnen auf dem Handy in einer App.

| Nr. | Funktion | Nutzen für dich | Vorbild und Quelle | Aufwand | Datenbank oder Bibliothek? | Urteil |
|---|---|---|---|---|---|---|
| 1 | **Zeichnen gemäss Teil A** | Grundlage für jede Analyse | [TradingView: Leiste mit Eigenschaften](https://www.tradingview.com/blog/en/drawings-alignment-45-degrees-on-mobile-46019), [Favoriten](https://optimusfutures.com/blog/create-a-custom-favorites-bar-in-tradingview-mobile-tradingview-mobiletrading-trading/), [aktiv lassen, sperren, ausblenden](https://www.tradingview.com/support/solutions/43000703396-drawing-tools-available-on-tradingview/) | L | Datenbank | **Muss** |
| 2 | **Trade-Journal**: Setup, Grund, Fehler («zu früh», «SL verschoben», «gegen den Trend»), Notiz | Zeigt, welcher Fehler am meisten kostet | [TradeZella](https://www.tradezella.com/trade-replay), [FX Replay](https://www.fxreplay.com/features) | M | Datenbank | **Muss** |
| 3 | **Trade im Chart nachschauen** (B19) | Du siehst den Entscheid am Ort des Geschehens | [TradeReplay](https://apps.apple.com/app/id6766245495) | M | nein | **Muss** |
| 4 | **Replay hält an der Linie**: Alarm auf Zeichnung oder Kurs, nur im Replay und bei offener App | Du spielst schnell vor und verpasst den Test einer Unterstützung nicht | [cTrader: Kursalarme](https://apps.apple.com/us/app/spotware-ctrader/id767428811), auf das Replay übertragen | M | Datenbank | **Lohnt sich** |
| 5 | **Long/Short-Werkzeug**: Fläche für Risiko und Ziel mit R:R, daraus direkt ein Auftrag | Plan zuerst, Auftrag danach | [TradingView: Positionswerkzeuge](https://www.tradingview.com/charting-library-docs/latest/ui_elements/drawings/Drawings-List/) | M | nutzt Nr. 1 | **Muss** |
| 6 | **Statistik nach Setup und Fehler**, mit Erwartungswert in R und grösstem Rückgang | Macht aus Nr. 2 eine Aussage. Unter 20 Trades mit Warnhinweis | [FX Replay](https://www.fxreplay.com/features) | M | nutzt Nr. 2 | **Lohnt sich** |
| 7 | **Bester und schlechtester Stand eines Trades** (MFE und MAE) | Zeigt, ob SL zu eng oder TP zu nah liegt | [TradeZella](https://www.tradezella.com/trade-replay), [TradeReplay](https://apps.apple.com/app/id6766245495) | S | nein, aus den Kerzen berechenbar, live nur grob | **Lohnt sich** |
| 8 | **Wochenchart im Replay** (B15) | Übergeordneter Trend, Kern bei Murphy | [FX Replay: mehrere Zeiteinheiten](https://www.fxreplay.com/features) | M | nein | **Lohnt sich** |
| 9 | **Liquidations-Labor**: derselbe Trade mit 1x, 10x und 100x | Hebel wird erlebbar | altes Audit, eigene Idee | M | nein | **Lohnt sich**, später |
| 10 | **Teilweise schliessen** | Gewinne staffeln, übt Trade-Management | Backlog 9 | M | Datenbank | **Lohnt sich**, später |
| 11 | **Regel-Sperre**: Halt nach selbst gewähltem Verlust, abschaltbar | Übt Disziplin | [FX Replay: Verlustgrenzen](https://www.fxreplay.com/features) | S | nein | **Lohnt sich**, später |
| 12 | **Volume Profile** | Zeigt Preise mit viel Handel. Aus 4-Stunden-Kerzen nur grob | altes Audit | L | nein | **Weglassen**, bis Nr. 1 bis 8 stehen |
| 13 | **Weitere Märkte** und Vergleich zweier Charts | Abwechslung, aber zwei Charts sind auf dem Handy zu klein | [FX Replay](https://www.fxreplay.com/features) | L | neue Kursdaten, Lizenz offen | **Weglassen** |
| 14 | **Kursalarme im Hintergrund** | Hilft beim Handeln, nicht beim Üben. Braucht Akku und eine neue Berechtigung | [cTrader](https://apps.apple.com/us/app/spotware-ctrader/id767428811) | L | wohl neue Bibliothek | **Weglassen** |
| 15 | **KI-Mentor, Signale, geteilte Ideen** | Lenkt vom eigenen Urteil ab, Daten verliessen das Gerät | [FX Replay](https://www.fxreplay.com/features), [TradingView](https://play.google.com/store/apps/details?id=com.tradingview.tradingviewapp&hl=en-NZ) | L | ja | **Weglassen** |

Nr. 2 und 6 zählen Trades und Fehler, keinen Lernfortschritt. Der Entscheid gegen einen Lernstand bleibt damit gewahrt.

---

## 6. Fahrplan

Jede Zeile ist ein Pull Request. Jeder lässt sich einzeln testen und ausliefern.

**Etappe 1: Zeichnen, das sich professionell anfühlt**
1. Kleine Korrekturen mit grosser Wirkung: Massstab, Volumen, abgeschnittener Hebel, Warnung und Lösung beim Stop-Loss, Schliessen mit Bestätigung (B1a, B1b, B8, B8a, B9, B16).
2. Chart in drei Ebenen, Verschieben ohne Neuaufbau. Keine sichtbare Änderung, aber Voraussetzung.
3. Eine Geste für alles, dazu Auswählen, Griffe, Verschieben, Löschen und Rückgängig. **Danach ist dein Hauptproblem gelöst.**
4. Setzen mit Vorschau, Lupe und dreistufigem Magnet, S Pen.
5. Datenbank Version 4 und Sicherung Version 4 mit Migrationstest.
6. Eigenschaftsleiste: Farbe, Stärke, Art, Füllung, Text, Schloss, Duplizieren.
7. Favoritenleiste, Werkzeugraster, Werkzeug aktiv lassen.
8. Objektliste, Fibonacci-Niveaus, eigene Standards.

**Etappe 2: Handeln im Chart**
9. Kurs gross mit Prozent, eine einzige Kursquelle, Marken in der Preisspalte, stehendes Fadenkreuz, abgeschnittene Texte (B1, B1c, B1d, B5, B6).
10. Marken einer offenen Position direkt im Chart ziehen (B4).
11. Long/Short-Werkzeug (Teil D, Nr. 5).

**Etappe 3: Bewegung**
12. Übergänge und Zurück-Geste (C1 bis C3).
13. Schwung, Zoom, neue Kerze, Kursänderung (C6 bis C10).
14. Vibration mit Schalter (C12 bis C16).
15. Release optimieren, gründlich getestet.

**Etappe 4: Aus Trades lernen**
16. Journal mit Datenbank Version 5.
17. Trade im Chart nachschauen, bester und schlechtester Stand.
18. Statistik nach Setup und Fehler.
19. Replay hält an der Linie, Wochenchart.

**Etappe 5: Feinschliff der übrigen Bereiche**
20. Konto und Auftragsblatt als Raster (B10, B11, B15a, B17, B18, B20).
21. Wissen, Kapitel, Fragen (B21 bis B25).
22. PDF, Übungen, Einstellungen, Sicherung, Querformat (B25a bis B33).

---

## 7. Farben, Design, Reiter, Icons und Einstellungen

Ergänzt auf Yannics Wunsch vom 25. Dezember. Die Varianten sind Entwürfe als Bild, noch kein Code.

### 7.1 Was heute nicht hochwertig wirkt

| Thema | Befund | Vorschlag |
|---|---|---|
| Farbwelt | Neutrales Grau ohne eigenen Charakter [Geschmack]. Das App-Icon ist nachtblau mit Türkis, in der App kommt beides nicht vor [Code] | Drei Varianten, siehe 7.2 |
| Grün und Rot | Knöpfe in dunklem Weinrot und Waldgrün, Kerzen in hellem Rot und Grün. Dieselbe Bedeutung hat zwei Farbtöne [Code] | Ein Grün und ein Rot für Kerzen, Knöpfe und Zahlen |
| Reiter | Live und Replay, Zeitraum, Auftragsart, Risiko und Hebel sehen gleich aus: Text mit Strich darunter (`TextTabs`) [Code]. Man erkennt nicht, was den ganzen Bereich umschaltet und was nur die Ansicht [Fach] | **Umschalter** mit Fläche für Live und Replay, Auftragsart, Risiko, Hebel. **Auswahl** mit leichter Hinterlegung für den Zeitraum |
| Untere Leiste | Drei Bereiche passen. Die graue Pille ist der auffälligste Teil des Screens [Foto] | 64 statt 80 dp hoch, ohne Pille. Der aktive Bereich hat Akzentfarbe, dickeren Strich und fetten Text |
| Icons | Strich 2 dp mit eckigen Formen. Schieberegler steht für Einstellungen, eine Linie im Achsenkreuz für Indikatoren und sieht aus wie «Chart» [Foto]. Die zehn Zeichenwerkzeuge haben keine Icons [Code] | Ein Satz mit 1.6 dp und runden Enden. Zahnrad für Einstellungen, Welle für Indikatoren, eigenes Icon pro Werkzeug |
| Schrift | Standardschrift des Geräts, Zahlen ohne eigene Wirkung [Code] | Inter, freie Lizenz, liegt der App bei. Kurs 26 sp. Preis: rund 0.5 bis 1 MB grössere App `[ASSUMPTION]` |
| Radien | 2 bis 8 dp, wirkt streng und technisch [Geschmack] | Knöpfe und Felder 12 dp, Leisten 16 dp, Blätter 20 dp |
| Akzentfarbe | Es gibt keine [Code] | Sparsam: aktiver Bereich, aktives Werkzeug, ausgewählte Zeichnung, Schalter. Nie für Kurse |

### 7.2 Drei Farbwelten

| Variante | Dunkel | Akzent | Urteil |
|---|---|---|---|
| A Graphit | `#0E0F11` | Weiss | Nahe an heute, sehr ruhig, wenig eigener Charakter |
| **B Nachtblau** | `#0A1020` | Türkis `#5CD3E6` | **Empfehlung.** Passt zum App-Icon, wirkt eigenständig, Auswahl ist klar zu sehen |
| C Schwarz | `#000000` | Hellblau `#8AA5FF` | Stärkster Kontrast und auf OLED sparsam, Flächen heben sich weniger ab |

In allen Varianten: Grün und Rot bleiben für Long und Short reserviert, Bernstein für Fibonacci, Violett für die Liquidation. Steigende Kerzen bleiben hohl, damit die Richtung auch ohne Farbe erkennbar ist. Hell hat bei allen einen weissen Grund.

### 7.3 Einstellungen

Heute gibt es nur Kurse, Bücher, Sicherung und «Über» [Code]. Vorschlag: vier Gruppen auf einer Seite, Details auf Unterseiten.

| Gruppe | Einstellungen |
|---|---|
| Aussehen | Gerät, Hell oder Dunkel. Kerzenfarben Grün und Rot oder Blau und Orange. Bildschirm im Replay wach halten |
| Chart und Zeichnen | Zeitraum beim Start, Gitter, Magnet, Werkzeuge der Favoritenleiste, Lupe |
| Handeln | Risiko pro Trade, Hebel zu Beginn, Schliessen bestätigen, Vibration |
| Daten | Live-Kurse, eigene Bücher, Sicherung, Über |

**Bewusst weglassen:** freie Farbwahl für die Oberfläche, Schriftgrösse (gilt vom Gerät), wählbare App-Icons, Sprache. Sie machen die Liste lang und bringen beim Üben nichts.

### 7.4 Ist der Chart die richtige Einstiegsseite?

**Befund [Code]:** Die App öffnet nach dem Beenden immer im Live-Chart (`AppTab.START`, `TradeUiState.mode`). Ein begonnenes Replay bleibt gespeichert, man muss es aber jedes Mal selbst wieder aufrufen. Offene Positionen des anderen Kontos und das zuletzt gelesene Kapitel sieht man nicht. Wer übt oder liest, landet also am falschen Ort.

| Möglichkeit | Dafür | Dagegen |
|---|---|---|
| Heutiger Live-Chart | Sofort am Kurs | Passt nur, wenn man live handeln will |
| **Dort weiter, wo man aufgehört hat** (Empfehlung) | Kein zusätzlicher Tipp, Replay und Kapitel stehen bereit | Nach langer Pause fehlt der Überblick |
| Übersicht als Startseite | Beide Konten, Replay und Kapitel auf einen Blick | Vor jedem Chart ein Tipp mehr. Mit nur einem Markt gibt es wenig zu überblicken |

**Empfehlung:** Die App öffnet am letzten Ort. «Konto» wird zur **Übersicht** mit beiden Konten, laufendem Replay und letztem Kapitel. Der Verlauf und die Auswertung liegen eine Ebene darunter. Es bleiben drei Bereiche. In den Einstellungen lässt sich «Start mit» auf Übersicht oder Chart festlegen. Eine Begrüssung, Tagesziele oder Lernstände gehören nicht dazu, das ist bereits entschieden.

### 7.5 Einbau

Farben, Schrift, Reiter und Icons kommen **zusammen mit dem ersten Zeichen-PR**, damit die neuen Leisten gleich im neuen Aussehen entstehen. Die Einstellungen folgen mit den Funktionen, zu denen sie gehören. Ein Schalter ohne Wirkung wird nie eingebaut.

---

## 8. Testliste fürs Handy

Rund zehn Minuten, mit Version 0.1.133. Die Antworten zeigen, wo es wirklich hakt.

1. **Verschieben:** Live-Chart 10 Sekunden schnell hin und her ziehen. Ruckelt es, mit und ohne zwei Indikatoren?
2. **Zoomen:** Mit zwei Fingern langsam und schnell. Bleibt die Kerze unter den Fingern?
3. **Zeichnen mit dem Finger:** Trendlinie an zwei kleine Tiefs. Wie oft triffst du beim ersten Versuch von fünf?
4. **Dasselbe mit dem S Pen.** Ist er genauer?
5. **Waagrechte Linie zwischen zwei Kerzen**, mit eingeschaltetem «Einrasten». Springt sie weg?
6. **Einhändig:** Erreichst du das Stift-Symbol oben rechts mit dem Daumen?
7. **Zurück-Geste:** Aus einem Kapitel langsam vom Rand wischen und wieder loslassen. Wirkt es richtig?
8. **Massstab:** Live, 30T: Preisachse rechts nach unten ziehen, dann auf 7T wechseln. Bleiben die Kerzen klein? Danach zweimal schnell auf die Achse tippen.
9. **Bildschirm auf 120 Hz?** Einstellungen, Anzeige, Bewegungsflüssigkeit, «Adaptiv».
