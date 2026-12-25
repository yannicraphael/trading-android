# Entscheidungen

## 2026-12-24: Phase 0, Grundgerüst

- **Versionsnummer:** GitHub Actions setzt den `versionCode` auf die Anzahl Commits auf `main`. So steigt er bei jedem Release von selbst (harte Regel 4). Die Historie von `main` darf deshalb nie gekürzt werden.
- **Signierung:** Der Keystore liegt nur in den GitHub Secrets und bei Yannic, nie im Repo. Fehlen alle vier Secrets, wird kein Release erstellt.
- **Kein Cloud-Backup:** Das automatische Android-Backup ist ausgeschaltet, weil die Daten nur lokal auf dem Gerät liegen sollen.
- **Mindestversion:** Android 8.0 (`minSdk 26`), weil es ab dort Adaptive Icons gibt und keine zweite Icon-Variante nötig ist. `[ASSUMPTION]`
- **Launcher-Icon:** Rahmen und dunkler Rand der Vorlage sind entfernt, weil Android die Form selbst zuschneidet. Der Chart ist unverändert und liegt im sichtbaren Bereich. `docs/assets/chartcraft-icon.png` bleibt das Original.

## 2026-12-24: Implementation Brief v1

- **Brief ohne Audit:** Es gibt noch keine Screens zum Prüfen. Yannics Auftrag ersetzt deshalb das Audit aus Phase 1.
- **Gültig mit dem Merge des Briefs:** Navigation, Farben, neue Dependencies, Datenmodell und Sicherung gemäss Tabelle E1 bis E5 in `docs/brief-chartcraft-v1.md`. Die Kursdaten (E6) sind separat entschieden, siehe unten.
- **Reihenfolge:** Datenbank und Sicherung kommen vor Quiz und Simulator, damit der Lernstand von Anfang an geschützt ist.

## 2026-12-24: Schritt 2, Navigation

- **Bibliothek:** Navigation 3 (`androidx.navigation3`) statt der älteren Navigation. Google pflegt die ältere nur noch mit kritischen Korrekturen, und ein späterer Wechsel wäre aufwendiger.
- **Verhalten:** Jeder Tab merkt sich seinen Verlauf. «Zurück» führt zuerst zu Theorie, dann aus der App. Ein Tipp auf den aktiven Tab führt zu dessen erstem Screen.
- **ViewModel-Baustein:** kommt erst in Schritt 4, weil die leeren Tabs ihn noch nicht brauchen.

## 2026-12-24: Kursdaten (E6)

- **Zuerst künstlich, später echte:** Quiz und Simulator starten in v1 mit künstlich erzeugten Charts samt Fehlausbrüchen. Echte Kurse folgen später, sobald eine Quelle mit passender Lizenz gefunden ist.

## 2026-12-24: Schritt 4, Lerninhalte

- **Neue Bausteine:** ViewModel und Lifecycle für Compose sowie der JSON-Leser `kotlinx-serialization-json`, wie in E3 freigegeben.
- **Strenges Format:** Unbekannte oder fehlende Felder in `cards.json` gelten als Fehler. So fällt ein Tippfehler schon beim Test im PR auf und nicht erst auf dem Handy.
- **Regelkarten:** Alle Texte sind selbst formuliert und enthalten keine Trefferquoten.

## 2026-12-24: Schritt 6, Kartentexte und Kurz-Referenz

- **Texte:** Yannic hat die 16 neuen Karten gelesen und fürs Erste freigegeben. Änderungen am Wortlaut sind jederzeit möglich, die IDs bleiben gleich.
- **Kurz-Referenz:** Sie nutzt das Feld `reference` der Regelkarten. Jeder Text steht so nur an einer Stelle.

## 2026-12-24: Schritt 7, Datenbank

- **Room 3 statt Room 2:** Room 3 ist die aktuelle stabile Hauptversion mit neuem Paketnamen. Ein Wechsel mit bereits gespeicherten Nutzerdaten wäre riskanter als der direkte Start damit.
- **Mitgeliefertes SQLite:** Die App bringt ihre eigene Datenbank-Bibliothek mit, statt jene des Handys zu nutzen. So gilt überall dieselbe Version, und eine beschädigte Datei wird nicht automatisch gelöscht. Die APK wird dadurch etwas grösser.
- **Tests ohne Emulator:** Dieselbe Bibliothek läuft auch auf dem Computer von GitHub. Datenbank-Tests brauchen darum keinen Emulator. Das gilt auch als Grundlage für spätere Migrationstests.
- **Schema im Repo:** Die Prüfung schlägt fehl, wenn eine Änderung am Datenmodell ohne aktuelle Schema-Datei in `app/schemas` kommt.

## 2026-12-24: Vier Pakete statt Einzelschritte

- **Entscheid von Yannic:** Die Schritte 8 bis 17 aus dem Brief kommen in vier Paketen mit je einem PR: Sicherung (8), Chart, Quiz und Lernstand (9 bis 11), Simulator (12 bis 16), Feinschliff (17). Das spart Wartezeit und Freigaben. Der Merge bleibt Yannics Freigabe, danach folgt das nächste Paket ohne neues `[BAU]`.

## 2026-12-24: Schritt 8, Sicherung

- **Import ergänzt nur:** Bei gleichem Eintrag gewinnt der neuere Stand, bei gleichem Alter der vorhandene. Der Code für den Import enthält keinen Löschbefehl.
- **Ungereimte Dateien ablehnen:** Eine Datei mit doppelten IDs oder mit Antworten ohne zugehöriges Quiz gilt als beschädigt. So kommt nie nur ein Teil an.

## 2026-12-24: Schritte 9 bis 11, Chart, Quiz und Lernstand

- **Künstliche Charts als Bauplan:** Fragen und Regelkarten speichern nur Wendepunkte, Schwankung und Volumen. Die App berechnet daraus immer dieselben Kerzen. So bleiben die Dateien klein und lesbar, und Wendepunkte treffen die genannten Kurse genau.
- **Zahlen in den Fragen geprüft:** Ein Test vergleicht bei jeder Cluster-Frage die Zonen mit den berechneten Niveaus und stellt sicher, dass keine Zeichnung in den verdeckten Teil des Charts zeigt.
- **Angefangenes Quiz:** Es erscheint beim nächsten Öffnen des Quiz-Tabs direkt wieder. Wer es beendet, behält die gegebenen Antworten.

## 2026-12-24: Lektionen nach den drei Büchern

- **Ziel von Yannic:** Das Wissen aus den Büchern von Salomon, Murphy und Roller steht im Zentrum der App. Die Karten bekommen darum ausführliche Lektionen mit Schritten, Rechenbeispielen, Grenzen und Übung. Die bisherigen Texte bleiben als Kurzfassung.
- **Eigene Worte:** Texte, Zahlen und Charts sind selbst erstellt. Jede Lektion nennt die Buchseiten zum Nachlesen. Buchtexte, Abbildungen und die Bücher selbst kommen nie ins Repo.
- **Fibonacci-Begriffe nach Roller:** Die bisherige Karte «Extension» heisst neu «Projektion» (Ziel ab dem Ende der Korrektur). «Extension» ist die überschiessende Korrektur, «Expansion» setzt am Ende der Bewegung an. Die ID `fib-extension` bleibt bei der Projektion, damit der gespeicherte Fortschritt erhalten bleibt. Das ersetzt die Begriffe im Brief.
- **Vorerst öffentlich:** Yannic stellt das Repo im Januar 2027 auf privat und arbeitet bis dahin mit dem öffentlichen weiter. Darum gilt besonders: nur eigene Texte, keine Buchauszüge, keine PDFs und keine persönlichen Daten.
- **Candlesticks als eigenes Thema:** Die sieben neuen Karten stehen unter «Candlesticks» und nicht unter «Formationen», weil sie einen eigenen Lernstand im Quiz bekommen sollen. Die Kerzenmuster sind im Bauplan des Charts als feste Kerzen vorgegeben, damit Docht und Körper genau zur Regel passen.
- **Indikatoren im Chart:** Gleitende Durchschnitte und Bollinger-Bänder liegen über den Kerzen. RSI, Stochastik und MACD bekommen ein eigenes Feld, das dort das Volumen ersetzt, weil auf dem Handy für beides der Platz fehlt. Die App berechnet die Werte selbst aus den Kerzen.
- **Thema «Indikatoren»:** Die Karten «Gleitende Durchschnitte» und «RSI und Divergenz» stehen neu hier statt unter «Trend und Volumen». Ihre IDs bleiben gleich, damit der Fortschritt erhalten bleibt.
- **Risiko als eigenes Thema:** Sechs Karten und zwölf Fragen zu Positionsgrösse, Stop-Loss, R:R, Aufträgen, Verlustserien und Handelsplan. Die Beispiele rechnen mit 1 % Risiko pro Trade statt mit Murphys Obergrenze von 5 %, weil die App zum Lernen gedacht ist.
- **Simulator, Auftrag und Ausstieg:** Ein Auftrag gilt nur für die nächste Kerze. «Zur nächsten Eröffnung schliessen» deckt diese Kerze gleich auf, damit kein halber Zustand gespeichert werden muss. Die Tabellen aus Schritt 7 genügen, es brauchte keine Migration.
- **Simulator, Wertung:** Für Liste und Fortschritt zählt nur der erste Durchgang einer Übung. In einer Seitwärtsphase gilt kein Trade als trendkonform.
- **Simulator, Werkzeuge:** Statt vier gibt es sechs, weil Extension, Projektion und Expansion nach Roller drei verschiedene Messungen sind. Einrasten sucht das höchste Hoch oder tiefste Tief in zwei Kerzen Umkreis, weil der Finger selten genau trifft.
- **Simulator, Auflösung:** Jede Übung erklärt am Ende, was zu sehen war, und verweist auf die passenden Regelkarten. Die Kerzen veröffentlichter Übungen ändern nie, ein Test wacht darüber.
- **Vorschlag für den Stop-Loss:** Er liegt am letzten Hoch oder Tief, aber mindestens eine mittlere Kerze (ATR) vom Kurs entfernt. Sonst löst schon die normale Schwankung ihn aus. Das ergänzt die Annahme im Brief.
- **Echte Kurse, zuerst Bitcoin (2026-12-24):** Yannic möchte echte Kurse und vor allem Bitcoin. Der Simulator erhält zwölf Übungen aus der Bitcoin-Geschichte von 2017 bis 2025, sie stehen zuoberst in der Liste. Quelle und Lizenz stehen in `docs/quellen.md`.
- **Echte Kurse umgerechnet:** Jeder Bitcoin-Chart beginnt bei 100, Zeitraum und Dollar-Kurse erscheinen erst in der Auswertung. Sonst verraten bekannte Hochs den weiteren Verlauf. Der erste Schlusskurs in Dollar ist gespeichert, darum lässt sich die Anzeige später auf Dollar umstellen.
- **Bitcoin im Quiz:** Zwölf Fragen verwenden echte Kurse aus anderen Zeiträumen als die Simulator-Übungen, soweit möglich. Sie gehören zu den bestehenden Themen und kommen wie alle Fragen gemischt. Zeitraum und Verlauf erscheinen nach der Antwort.

## 2026-12-25: Simulator nach dem Audit

- **Fünf Kerzen auf einmal:** Der zweite Knopf hält an, sobald ein Trade beginnt oder endet. So zieht kein Einstieg und kein Ausstieg ungesehen vorbei. Jede Kerze wird einzeln gespeichert.
- **Indikatoren im Simulator:** Höchstens ein eigenes Feld unter dem Kurs. Bollinger-Bänder ersetzen die Durchschnitte und umgekehrt, sonst wird der Chart unleserlich. Die Auswahl merkt sich das Gerät.

## 2026-12-25: Neuaufbau als Buch, Simulator und Demokonto

- **Neue Richtung von Yannic:** Die App soll nicht wie eine Sprachlern-App wirken. «Verstanden», Lernstand, Quiz-Seite und Bereich «Fortschritt» fallen weg, ebenso die Vorschläge «Heute» und «Wiederholung nach Plan» aus dem Audit.
- **Drei Bereiche:** «Buch» (Theorie aus den drei Büchern mit Inhaltsverzeichnis, Suche und Fragen am Kapitelende), «Simulator» und «Demokonto». Einstellungen und Sicherung liegen hinter dem Zahnrad-Knopf.
- **Alte Nutzerdaten bleiben:** Lernstand und Quiz-Antworten zeigt die App nicht mehr an. Die Tabellen bleiben trotzdem in der Datenbank und in der Sicherung.
- **Demokonto:** Start mit 10'000 Franken Spielgeld, kein Kredit. Die Stückzahl ergibt sich aus dem gewählten Risiko (0.5, 1 oder 2 % vom Kontostand). Gebühren von 0.1 % pro Kauf und Verkauf sind überall abgezogen.
- **Simulator im Demokonto:** Der erste Durchgang jeder Übung wird gebucht, Wiederholungen nicht, weil der Verlauf dann bekannt ist. Trades von vor dem Update bleiben ohne Buchung.
- **Live-Kurse:** Ohne Schlüssel von CoinGecko. Auf Wunsch von Yannic mit eigenem Schlüssel von Bitpanda Fusion, weil diese Kurse aktueller sind und Volumen enthalten. Die App enthält keine Funktion für echte Aufträge.
- **Schlüssel:** Er wird in der App eingegeben und liegt verschlüsselt auf dem Gerät. Er kommt weder ins Repo noch in die Sicherung.
- **Stop-Loss und Take-Profit live:** Die App läuft nicht im Hintergrund. Beim Öffnen des Demokontos prüft sie den Kursverlauf seit der letzten Prüfung und schliesst Positionen nachträglich.
- **Datenbank Version 2, Sicherung Version 2:** Zwei neue Tabellen für das Demokonto, die bisherigen sind unverändert. Alte Sicherungen bleiben lesbar.
- **Statistik mit Vorbehalt:** Unter 20 Trades steht dabei, dass der Zufall überwiegt.

## 2026-12-25: Ziel Trading-Plattform (Redesign v2)

- **Neues Ziel von Yannic:** ChartCraft soll aussehen und sich bedienen wie eine professionelle Trading-Plattform, mit freiem Replay, Demokonto zum Aufladen, Hebel bis 100x und Theorie-Bibliothek. Grundlage ist `docs/audit-redesign-v2.md`.
- **Aufbau:** Chart zuerst, mit einem gemeinsamen Chart für Live und Replay, daneben Konto und Wissen. Ein zweiter Replay-Chart ist ausgeschlossen.
- **Bücher:** Eigene Lektionen plus Sprung in Yannics eigene PDFs. Diese bleiben strikt auf dem Gerät und kommen nie in Repo, Build oder Sicherung.
- **Konten:** Replay und Live sind getrennt. Das heutige gemischte Konto wird aufgeteilt: Live-Trades ins Live-Konto, Simulator-Trades ins Replay-Konto. Das Replay-Konto läuft in US-Dollar, das Live-Konto in Franken.
- **Drei Wellen:** Zuerst die Datenbasis, dann Skelett und Mechanik, dann Chart und Wissen. Jede Welle besteht aus mehreren PRs, damit sich Datenbank, Mechanik und Oberfläche einzeln prüfen lassen. Details in `docs/brief-redesign-v2.md`.
- **Kein geschätztes Delta:** Die Kursdaten trennen Käufe und Verkäufe nicht. Eine Schätzung kommt nicht in die App.
- **Kein Feinschliff vor Welle 2:** Bekannte Mängel an bestehenden Screens löst der Umbau.
- **Keine USE-Analyse:** Der Begriff kam versehentlich in den Auftrag und gehört nicht zu dieser App.
- **4-Stunden-Kerzen ab 2013:** Im Jahr 2012 gab es in jeder achten Kerze gar keinen Handel. Veröffentlichte Kerzen ändern nie, neue kommen nur am Ende dazu, sonst passen gespeicherte Replays nicht mehr. Ein Test wacht darüber.
- **Bitpanda:** Der Kurs ist ein Mittelkurs ohne Zeitangabe, die App schreibt darum «abgefragt». Ein nicht mehr lesbarer Schlüssel wird gemeldet, statt still zu CoinGecko zu wechseln.
- **Datenbank Version 3, Sicherung Version 3:** Aus jedem Demokonto wird ein Live-Konto (Franken) und ein Replay-Konto (Dollar), aus jedem Trade eine Position. Beträge werden nicht umgerechnet, darum bleibt jedes Ergebnis gleich. Das Update vergleicht vor dem Löschen der alten Tabellen die Anzahl Zeilen und bricht sonst ab. Sicherungen der Versionen 1 und 2 bleiben lesbar.
- **Zeichnungen schon in Version 3:** Die Tabelle für Zeichnungen im freien Chart kommt gleich mit, weil alles im selben Pull Request ausgeliefert wird. So gibt es nur einen Umbau der Datenbank statt zwei.
- **Übungen im Replay-Konto:** Ihr Ergebnis zählt, solange sie laufen binden sie aber kein Geld. Sie bleiben ohne Hebel.
- **Neues Aussehen:** Bedienelemente sind grau, Farbe trägt nur noch Bedeutung (Long, Short, Fibonacci, Liquidation, eigene Zeichnung, Indikator). Kleine Radien, flache Zeilen mit Trennlinie statt Karten, Textreiter statt Pillen. Gewählt von Claude nach dem Audit, Kapitel 3.9.
- **Liquidation in Violett:** Sie hat eine eigene Farbe und immer den Text «Liq.», damit man sie nicht mit dem Stop-Loss verwechselt.
- **Zwei Felder unter dem Kurs:** RSI, MACD und Stochastik gleichzeitig wären auf dem Handy zu niedrig. Durchschnitte sind frei kombinierbar.

## 2026-12-25: Umbau über Nacht in einem Pull Request (Welle 2 und Teile von Welle 3)

Yannic hat gebeten, ohne einzelne Merges weiterzubauen. Alles liegt in einem Pull Request, mit einem Commit pro Schritt. Die folgenden Gestaltungsfragen hat Claude nach dem Audit entschieden. Yannic kann jede davon ändern.

- **Drei Bereiche:** Die App startet im Chart, daneben liegen Konto und Wissen. Die geführten Übungen stehen im Bereich «Wissen», weil sie eine Auflösung haben und zum Lernen gehören.
- **Live und Replay:** Ein Umschalter oben gilt für Chart und Konto zugleich. So passt das angezeigte Konto immer zum Chart.
- **Replay rechnet in 4-Stunden-Kerzen:** Auch im Tageschart. Das Ergebnis hängt damit nicht von der Ansicht ab. Wird eine Marke erreicht, hält das Replay mitten im Tag an.
- **Zufälliger Start verdeckt das Datum:** Sonst verrät die Erinnerung an bekannte Hochs den Verlauf. Das Datum lässt sich jederzeit einblenden. Auch der Verlauf im Konto zeigt es so lange nicht.
- **Neues Replay beendet das alte:** Offene Positionen werden zum letzten Kurs geschlossen, wartende Aufträge gelöscht. Der Kontostand bleibt. Vorher fragt die App nach.
- **Auftragsblatt statt Dialog:** Es liegt unter dem Chart, damit sich Einstieg, Stop-Loss und Take-Profit dort ziehen lassen. Zuerst kommt das Risiko, dann der Hebel.
- **Hebel live nur mit Bitpanda:** Der Kurs von CoinGecko ist bis zu einer Minute alt. Eine Liquidation liesse sich damit nicht ehrlich berechnen. Im Replay geht Hebel immer.
- **Zurücksetzen gilt pro Konto:** Das andere Konto bleibt unberührt. Die alten Daten bleiben gespeichert und in der Sicherung.
- **Kapitel zu Hebel und Liquidation:** Dieses Kapitel stützt sich auf Murphys Angaben zur Margin und auf eigene Zählungen in der Bitcoin-Geschichte der App (Tage seit 2020).
- **Eigene PDFs:** Gespeichert sind nur der Verweis und die Seitenverschiebung, beides auf dem Gerät. Weil jede Ausgabe anders viele Seiten vor der Seite 1 hat, lässt sich die Seitenzahl einmal pro Buch korrigieren.

## 2026-12-25: Entscheide nach dem Audit «State of the Art»

Yannic hat alle Empfehlungen angenommen. Grundlage ist `docs/audit-state-of-the-art-2026-12.md`.

- **Reihenfolge:** Zuerst die fehlenden Buchkapitel, dann das Zeichnen in zwei Pull Requests statt acht, danach das Trade-Journal.
- **Datenbank:** Claude darf sie jederzeit erweitern, ohne vorher zu fragen. Migration, Migrationstest und der Erhalt aller Daten bleiben Pflicht.
- **Zeichnen:** Farbe, Stil, Sperre und Sichtbarkeit werden gespeichert. Beim Setzen hilft eine Lupe über dem Finger, kein versetzter Zeiger.
- **Anspruch:** Die App soll sich hochwertig anfühlen. Farbwelt, Reiter, Icons und Einstellungen werden dafür überarbeitet.

## 2026-12-25: Farbwelt und Einstiegsseite

- **Farbwelt Nachtblau:** Yannic hat unter drei Entwürfen den nachtblauen Grund mit türkisem Akzent gewählt. Er passt zum App-Icon. Grün und Rot bleiben für Long und Short reserviert.
- **Start am letzten Ort:** Die App öffnet dort, wo Yannic aufgehört hat, auch mitten im Replay oder in einem Kapitel. «Konto» wird zur «Übersicht» mit beiden Konten, laufendem Replay und letztem Kapitel. Es bleiben drei Bereiche.
- **Zurück-Geste:** Die Seite folgt dem Finger und gleitet zur Seite weg, die vorherige liegt darunter. Die Standard-Animation von Android verkleinerte sie zur Mitte hin, das hat Yannic gestört. Zwischen den Tabs wird nur überblendet.

## 2026-12-25: Zeichnen, Aussehen und Auftragsblatt

- **Datenbank Version 4, Sicherung Version 4:** Jede Zeichnung bekommt Platz für Stil, Beschriftung, Sperre, Sichtbarkeit und Reihenfolge. Die Felder kommen auf einmal, damit das nächste Update die Datenbank nicht nochmals ändern muss. Bestehende Zeichnungen bleiben, ältere Sicherungen bleiben lesbar.
- **Rückgängig gilt bis zum Beenden der App:** Die letzten 50 Schritte lassen sich zurücknehmen. Sie werden nicht gespeichert, die Zeichnungen selbst schon.
- **Schrift Inter:** Sie ist mitgeliefert, damit Zahlen auf jedem Gerät gleich breit sind. Die Lizenz (OFL) liegt in `docs/lizenzen/` und steht in den Einstellungen.
- **Volumen:** Einzelne Ausreisser werden oben gekappt. Sonst drückt ein einziger Balken alle anderen flach.
- **Schliessen mit zweitem Tipp:** Eine Position schliesst erst, wenn der Knopf innert fünf Sekunden nochmals angetippt wird. Ein eigenes Fenster dafür wäre im Replay zu langsam.

## 2026-12-25: Zeichenleiste, Stil und Übersicht

- **Zeichenleiste mit höchstens fünf Werkzeugen:** Der Stift blendet sie ein und aus. Mehr Werkzeuge hätten neben dem Griff, «Alle Werkzeuge» und der Liste keinen Platz.
- **Farben ohne Grün und Rot:** Diese zwei bedeuten in der App Long und Short. Jede Farbe hat einen eigenen Wert für Hell und Dunkel.
- **Fibonacci-Niveaus ab dem ersten Punkt:** Im Arbeits-Chart beginnen die Linien dort und zeigen rechts auch den Preis. In den Kapiteln bleibt die Darstellung unverändert.
- **Alle ausblenden gilt nur bis zum nächsten Start:** Sonst sucht man später Zeichnungen, die es noch gibt.
- **Letzter Ort:** Gemerkt werden Bereich, Kapitel mit Leseposition, Übungen, Anhang und Konto sowie Live oder Replay. Einstellungen und PDF-Seiten zählen nicht. Alles bleibt auf dem Gerät und kommt nicht in die Sicherung.
- **Hell und Dunkel in der App:** Vorgabe bleibt die Einstellung des Handys.

## 2026-12-25: Trade-Journal

- **Eigene Tabelle `trade_note` (Datenbank Version 5):** Replay und Live schreiben eine Position bei jedem Kurs neu. In derselben Zeile könnte eine Notiz dabei verloren gehen. Die Sicherung enthält das Journal ab Format 5, ältere Dateien bleiben lesbar.
- **Feste Auswahl statt eigener Begriffe:** Acht Setups und acht Fehler. Nur mit gleichen Wörtern lässt sich auswerten, welcher Fehler am meisten kostet. Alles andere gehört in die Notiz.
- **Fehler erst nach dem Schliessen:** Bei einer offenen Position fragt das Journal nur nach Setup und Notiz.
- **Erfolgsmeldungen verschwinden nach acht Sekunden:** Fehler und Ergebnisse von Trades bleiben, bis man sie schliesst.
- **Trade im Chart:** Das Journal zeigt Einstieg, Ausstieg und Marken samt zwanzig Kerzen danach. Läuft das Replay noch, fehlt alles, was noch nicht aufgedeckt ist. Live-Trades gehen bis zu einem Jahr zurück, Trades aus Übungen haben dort ihre eigene Auswertung.
- **Geleerte Einträge bleiben gespeichert:** Sonst brächte eine alte Sicherung sie zurück.

## 2026-12-25: Trade-Plan im Chart

- **Ein Werkzeug für Long und Short:** Die Richtung ergibt sich aus Einstieg und Stop-Loss. Das Ziel schlägt die App beim Doppelten des Risikos vor, danach lässt es sich ziehen.
- **Der Plan löst nie selbst einen Auftrag aus:** «Auftrag» füllt nur das Auftragsblatt aus. Markt, Limit oder Stop ergibt sich aus dem Abstand zum Kurs.
- **Trade-Plan statt «Messen» in der Vorgabe der Zeichenleiste:** Wer die Leiste schon angepasst hat, behält seine Auswahl.

## 2026-12-25: Replay hält an der Linie

- **Glocke an waagrechter Linie, Trendlinie und Strahl:** Berührt der Kurs die Linie, hält das Replay an und nennt sie. Danach zählt erst die nächste neue Berührung, sonst stünde es bei jeder Kerze entlang der Linie still.
- **Nur im Replay:** Live prüft die App den Kurs nur, solange sie offen ist. Ein Alarm, auf den kein Verlass ist, wäre schlechter als keiner.
- **Trendlinien laufen mit Glocke nach rechts weiter:** Sonst endeten sie vor den nächsten Kerzen und das Replay hielte nie an.
- **Datenbank Version 6, Sicherung Format 6:** Eine neue Spalte bei den Zeichnungen, bestehende Linien bleiben ohne Glocke. Ältere Sicherungen bleiben lesbar.
- **Meldungen schweben über dem Chart:** In einer eigenen Zeile stauchten sie den Chart. Verschwand eine Meldung, rutschten die Knöpfe genau dann, wenn man sie antippte.
- **«Duplizieren» steht neu beim Aussehen:** Neben der Glocke fehlte in der Leiste der Platz für den Namen der Zeichnung.

## 2026-12-25: Wochenchart im Replay

- **Wochenkerzen von Montag bis Sonntag (UTC):** So zählen auch TradingView und die Börsen für Bitcoin. Die laufende Woche ist unvollständig, sonst sähe man die Zukunft.
- **Ein Schritt deckt eine Woche auf:** Gerechnet wird weiterhin in 4-Stunden-Kerzen. Ein Auftrag, ein Stop-Loss oder eine Linie mit Glocke hält das Replay darum auch mitten in der Woche an.
- **Früh im Replay gibt es wenige Wochenkerzen:** Die Kursgeschichte beginnt 2013. Lange Durchschnitte erscheinen im Wochenchart erst nach genügend Wochen.

## 2026-12-25: Bester und schlechtester Stand eines Trades

- **Jeder neue Trade merkt sich seinen höchsten und tiefsten Kurs:** Daraus zeigt das Journal, wie weit er zwischendurch im Plus und im Minus lag. Gezählt wird, was die App ohnehin für Stop-Loss und Take-Profit prüft, im Replay jede 4-Stunden-Kerze.
- **Von der letzten Kerze zählt nur der Ausstieg:** Ob ihr Hoch oder Tief davor oder danach kam, ist nicht bekannt. Der Wert ist darum eher zu klein als zu gross.
- **R misst am ersten Stop-Loss:** 1 R ist der Verlust, der beim Eröffnen geplant war. Wer den Stop-Loss später verschiebt, ändert daran nichts. Trades ohne Stop-Loss haben kein R.
- **Alte Trades bleiben ohne diese Werte:** Ihr erster Stop-Loss und ihre Spanne sind nicht gespeichert, geraten wird nicht.
- **Datenbank Version 7, Sicherung Format 7:** Drei neue Spalten bei den Trades, alles Bestehende bleibt. Ältere Sicherungen bleiben lesbar.

## 2026-12-25: Kurs, Preisspalte und Fadenkreuz

- **Der Kurs steht gross im Kopf, darunter die Veränderung:** Live zählt sie ab dem Beginn des gewählten Zeitraums, im Replay ab dem Schluss des Vortags (UTC). So zeigt auch der Tages- und Wochenchart im Replay dieselbe Zahl.
- **Ein einziger Kurs:** Live übernimmt die laufende Kerze den Kurs aus dem Kopf. Vorher standen zwei leicht verschiedene Kurse gleichzeitig da.
- **Marken eines Trades stehen als Schild in der Preisspalte, der Name daneben:** Über den Kerzen verdeckten sie den Verlauf. Liegen sie eng, rücken alle Schilder gemeinsam auseinander, die Linien bleiben am richtigen Ort.
- **Das Fadenkreuz bleibt nach dem langen Drücken stehen:** Es hängt an seiner Kerze und verschwindet mit dem nächsten Tipp. Die Zeile oben zeigt dazu die Veränderung der Kerze in Prozent.
- **Ein Tipp auf eine Marke öffnet «Marken anpassen»:** Danach lassen sich Stop-Loss und Take-Profit im Chart ziehen. Direkt ziehbar sind sie nicht, sonst verschöbe man sie beim Bewegen des Charts aus Versehen. Eine Zeichnung an derselben Stelle geht vor.
- **Zahlen schrumpfen bei grosser Schrift wirklich:** Bisher wurden sie mit Punkten abgeschnitten, obwohl Platz für eine kleinere Schrift war.

## 2026-12-25: Bewegung und Vibration im Chart

- **Der Chart läuft nach dem Loslassen aus wie jede Liste in Android:** Eine Berührung hält ihn sofort an, am Rand bleibt er stehen. Dieser Tipp wählt nichts aus.
- **Eine einzelne neue Kerze gleitet in 120 ms herein:** Ab vier Kerzen pro Sekunde steht sie sofort da, sonst liefe die Bewegung dem Kurs hinterher.
- **Der Kurs im Kopf springt sofort, nur sein Grund leuchtet kurz grün oder rot:** Eine nachlaufende Zahl zeigte einen Kurs, den es nie gab. Das Vorzeichen darunter sagt dasselbe ohne Farbe.
- **Vibration nur, wo sie etwas bedeutet:** leicht beim Einrasten des Magneten und wenn eine Marke den Einstieg oder die Liquidation überquert, bestätigend bei Ausführung und Take-Profit, ablehnend bei Stop-Loss und Liquidation. Eine neue Kerze vibriert nie. In den Einstellungen lässt sie sich abschalten.
- **Abgeschaltete Animationen im Handy gelten auch hier:** Nur der Schwung bleibt, weil er zum Finger gehört.
- **Der Ausschnitt wird erst beim Zeichnen gelesen:** Vorher baute jedes Verschieben die ganze Seite neu auf, das hätte den Schwung ruckeln lassen.

## 2026-12-25: Optimierte Release-Version

- **Das Release wird beim Bauen optimiert (R8):** Das Werkzeug von Android entfernt ungenutzten Code und beschleunigt den Rest. Die App wird kleiner, startet schneller und der Chart läuft flüssiger.
- **Die Namen im Code bleiben lesbar:** Verkürzte Namen sparten noch etwas Platz, machten aber jede Fehlermeldung vom Handy unverständlich.
- **Geprüft wird die Release-Version selbst, nicht die Debug-Version:** Fehler durch das Entfernen von Code zeigen sich nur dort.

## 2026-12-25: Konto und Auftragsblatt als Raster

- **Jeder Wert hat seinen festen Platz, in drei gleich breiten Spalten:** Vorher sprangen die Zahlen beim Tippen, weil Werte dazukamen oder umbrachen. Fehlt ein Wert, steht ein Strich. Bei grosser Schrift sind es zwei Spalten.
- **Im Auftragsblatt steht die Liquidation zuerst, die Werte beginnen links:** Das Audit schlug rechtsbündige Zahlen vor. Untereinander stehen aber Kurs, Geld und Bitcoin, die man nicht Stelle für Stelle vergleicht.
- **Das passende Kapitel öffnet ein kleines Buch neben der Beschriftung:** Drei Textknöpfe am Ende brauchten zu viel Platz.
- **Ein gelöschter Auftrag lässt sich mit «Rückgängig» zurückholen,** solange die Meldung steht (8 Sekunden). Eine Rückfrage vor jedem Löschen wäre lästiger.
- **«Konto zurücksetzen» steht im Menü mit den drei Punkten:** Man braucht es selten, und neben «Aufladen» lag es zu nahe.

## 2026-12-25: Feinschliff im Wissen

- **Die Teile des Buchs sind zu Beginn zugeklappt:** So passen alle neun auf einen Bildschirm, mit der Anzahl Kapitel daneben. Bei der Suche stehen alle Treffer offen da.
- **Eine Leiste mit den Abschnitten läuft beim Lesen mit:** Ein Tipp springt zum Abschnitt.
- **Der Chart am Kapitelanfang fehlt nur, wenn die Lektion denselben Kursverlauf zeigt:** Das Audit wollte ihn bei jeder Lektion mit eigenem Chart weglassen. In 30 Kapiteln zeigt er aber etwas anderes, zum Beispiel das Doppeltop selbst.
- **Nach der Antwort bleiben alle Antworten stehen:** Die richtige trägt ein Häkchen, die gewählte falsche ein Kreuz.

## 2026-12-25: App nach dem gewählten Entwurf

- **Die App folgt dem Entwurf «Nachtblau», den Yannic gewählt hat:** Zuerst waren nur Farben, Schrift und Symbole übernommen, die Anordnung aber nicht. Chart, Zeichnen, Auftragsblatt, Übersicht und Einstellungen sind jetzt angeglichen. Vor jeder Freigabe werden Entwurf und App nebeneinander verglichen, Abweichungen werden genannt.
- **Bewusst anders als im Entwurf:** Preise an den Fibonacci-Linien, Buch-Symbole zum Nachlesen, und die Übersicht zeigt den Kurs in Franken, weil das Live-Konto in Franken läuft. In den Einstellungen kommt «App öffnet mit» dazu.
- **Einstellungen in vier Gruppen:** Schalter wirken sofort, Werte öffnen ein Blatt, grössere Themen eine eigene Seite.
- **Risiko und Hebel zu Beginn sind feste Vorgaben:** Vorher merkte sich die App den letzten Trade, und ein einmal hoher Hebel blieb stehen. Der zuletzt gewählte Wert wird beim Update zur Vorgabe. Im Auftragsblatt gilt eine Änderung nur für diesen Trade.
- **Kerzenfarben Blau und Orange als zweite Wahl:** Sie lassen sich auch bei einer Rot-Grün-Schwäche unterscheiden und gelten in der ganzen App. Die Kapiteltexte schreiben weiterhin von Grün und Rot, das steht bei der Auswahl.
- **Der Bildschirm bleibt nur im Replay-Chart an:** Beim Lesen und im Live-Chart gilt die Einstellung des Handys.
- **«Schlüssel entfernen» fragt nach,** weil der Schlüssel danach neu eingegeben werden muss.

## 2026-12-25: PDF, Sicherung und Querformat

- **Im eigenen PDF blättert Wischen, ein Doppeltipp vergrössert:** So wie in anderen Lese-Apps. Die Korrektur der Seitenzahl steht im Menü, weil man sie pro Buch nur einmal braucht.
- **Ohne verbundenes Buch führt ein Link vom Kapitel zur Auswahl der PDF-Dateien.**
- **Seitenangaben mit den drei PDFs verglichen:** Vor der Buchseite 1 liegen bei Salomon und Roller zwei Seiten, bei Murphy eine. Salomon öffnete vorher eine Seite zu früh. Sieben ungenaue Angaben in den Kapiteln sind berichtigt.
- **Die App erinnert in der Übersicht nach 30 Tagen an die Sicherung:** Nur wenn es Trades gibt. Mit dem Kreuz ist wieder 30 Tage Ruhe. Automatisch sichert die App nie, der Speicherort bleibt deine Wahl.
- **Im Querformat steht die Navigation links, dazu gibt es ein Vollbild für den Chart:** Die Leiste unten nahm rund ein Viertel der Höhe.
- **Die Übungen sehen aus wie der Chart:** Werkzeuge oben, Short und Long in denselben Farben. Das eigene Auftragsblatt bleibt, weil eine Übung einen begründeten Plan verlangt und mit R rechnet.

## 2026-12-25: Erweiterungen, zuerst der ehrliche Hebel

- **Reihenfolge (Yannic):** «Hebel ehrlich, dann Marktlage». Zuerst Finanzierungskosten und Hebel-Vergleich, danach Stimmung, Funding und Dominanz in der Übersicht. Grundlage ist `docs/audit-erweiterungen-2026-12.md`.
- **Funding:** Das Demokonto rechnet mit einem festen Satz von 0.01 % alle acht Stunden (0, 8 und 16 Uhr UTC) auf der ganzen Position. Long zahlt, Short erhält. Long ohne Hebel zahlt nichts, weil das einem gewöhnlichen Kauf entspricht. Der feste Satz ist eine Vereinfachung, weil es keine freie Quelle für die ganze Geschichte gibt.
- **Datenbank Version 8:** Jede Position merkt sich das bezahlte Funding. Bestehende Trades behalten ihr Ergebnis und erhalten den Wert 0. Die Sicherung hat Format 8 und liest ältere Dateien weiterhin.
- **Hebel-Vergleich:** Das Journal zeigt bei jedem abgeschlossenen Trade, wie er mit 1x, 10x und 100x geendet hätte. Massgebend ist der schlechteste Kurs während des Trades.
- **Eigene Bücher:** «Wissen» öffnet die verbundenen PDFs direkt auf der letzten Seite. Ein Tipp auf die Seitenzahl springt zu einer beliebigen Seite. Die Dateien bleiben unverändert auf dem Gerät.
- **Buchlücken:** Salomon S. 139 bis 194 und Murphy S. 447 bis 456 sind in die bestehenden Kapitel eingearbeitet. Murphy S. 441 bis 446 ist ein Nachwort ohne neue Methode und bleibt weg.

## 2026-12-25: Kurse immer in Dollar

- **Yannic:** «Auch wenn ich CHF einsetze, möchte ich die Kurse immer in USD.» Chart, Marken und Zeichnungen stehen in Dollar, das Live-Konto bleibt in Franken. Einsatz, Gebühren, Gewinn und Verlust rechnet die App um.
- **Wechselkurs:** Er kommt von CoinGecko und gilt für einen Trade ab dem Eröffnen. Schwankungen zwischen Dollar und Franken während des Trades zählen nicht, damit das Ergebnis nur vom Bitcoin-Kurs abhängt.
- **Bitpanda:** Führt Bitpanda Bitcoin nicht in Dollar, rechnet die App den Kurs aus Franken um. Ob das so ist, steht unter dem Chart.
- **Bestehende Daten:** Offene Live-Trades, wartende Aufträge und Zeichnungen rechnet die App beim ersten Kurs um. Das Ergebnis in Franken bleibt gleich. Abgeschlossene Live-Trades behalten ihre Kurse in Franken, das Journal weist darauf hin.

## 2026-12-25: Indikatoren und Fibonacci einstellen

- **Yannic:** «Auch möchte ich wie bei Tradingview Indikatoren wo sinnvoll einstellen können», dazu eigene Levels bei Fibonacci. Das Zahnrad neben jedem Indikator öffnet Länge, Grenzen, Kursart, Farbe, Stärke und Linienart. Jede Änderung ist sofort im Chart zu sehen.
- **Gültigkeit:** Die Werte gelten pro Indikator für Live, Replay und Übungen. Sie liegen bei den App-Einstellungen und nicht in der Sicherung, weil sie kein Lernstand sind.
- **Fibonacci:** Eigene Levels von 0 bis 1000 % gehören zum Stil einer Zeichnung. «Als Vorgabe merken» übernimmt sie für alle neuen Zeichnungen desselben Werkzeugs. Mitgelieferte Levels lassen sich abwählen, eigene entfernen.

## 2026-12-25: Live-Chart mit der ganzen Geschichte

- **Yannic:** «Kannst du nicht auch bei Live den Kurs seit Beginn einfügen. Dann brauche ich die klassischen Intervallmöglichkeiten.» Statt vier Zeiträumen gibt es 14 Kerzenlängen von einer Minute bis zu einem Monat. Die App merkt sich die letzte Wahl, die Einstellung «Live-Chart zu Beginn» fällt darum weg.
- **Quelle der Kerzen:** Alle Kerzen kommen von der Börse Bitstamp, ohne Schlüssel und in Dollar. Von dort stammt auch die mitgelieferte Geschichte ab 2013, darum passen beide ohne Sprung aneinander. Bitpanda hätte nur acht Längen und auf Yannics Konto nur Franken. CoinGecko liefert ohne Schlüssel nur wenige grobe Kerzen.
- **Zurückblättern:** Beim Wischen nach links lädt die App ältere Kerzen nach. 10 Minuten und 3 Stunden setzt sie aus kürzeren Kerzen zusammen, 12 Stunden bis ein Monat aus der mitgelieferten Geschichte.
- **Aktueller Kurs:** Er kommt weiterhin von Bitpanda oder CoinGecko und bestimmt das Demokonto. Zwischen den Börsen gibt es kleine Unterschiede, darum kann die laufende Kerze um wenige Dollar abweichen.
- **Veränderung:** Live zählt neu wie im Replay seit dem Schluss des Vortags (UTC).
- `[VERIFY IN CODE]` Die Nutzungsbedingungen von Bitstamp für Kursdaten waren nicht abrufbar. Vor einer Veröffentlichung der App ausserhalb des eigenen Handys sind sie zu prüfen.

## 2026-12-25: Marktlage in der Übersicht

- **Inhalt:** Stimmung (Angst und Gier), Funding, Open Interest und Bitcoin-Dominanz, jede Zeile führt zu ihrem Kapitel. Bewusst ohne Rot und Grün, weil keiner dieser Werte ein Signal ist.
- **Quellen:** Stimmung von alternative.me, die übrigen Werte von CoinGecko, beide ohne Schlüssel. Beim Funding zählt der mittlere Satz aller erfassten Börsen, weil einzelne kleine Börsen weit daneben liegen. Fehlt eine Quelle, bleiben die anderen Werte stehen.
- **Nur live:** Im Replay erscheint die Marktlage nicht. Der Funding-Satz im Demokonto bleibt fest bei 0.01 %.

## 2026-12-25: Chart-Werkzeuge

- **Yannic:** «Bringen mir diese Chart-Werkzeuge etwas? Sind sie auch in den Büchern erwähnt?» Gebaut wird darum zuerst, was in den Büchern vorkommt: ATR und Keltner-Kanäle (Murphy S. 452 bis 455), SuperTrend (Salomon S. 433 bis 438) und das Volumenprofil als Verwandter des Market Profile (Murphy S. 399 und ab S. 457). Dazu kommen Hoch und Tief von Vortag und Vorwoche. VWAP ist zurückgestellt, Heikin Ashi gestrichen.
- **Vektorkerzen:** «was ist mit Vektorkerzen?» Sie stehen in keinem der Bücher, zeigen das Volumen aber direkt am Kurs. Es gilt die Regel von Traders Reality (10 Kerzen, 200 % und 150 %). Dass der Kurs immer zu ihnen zurückkehrt, ist nicht belegt. Darum gibt es dazu weder Signal noch Ziel.
- **Stop-Loss:** Das Auftragsblatt vergleicht den Abstand mit der ATR über 14 Kerzen des gezeigten Charts. Unter einer ATR steht eine Warnung, der Auftrag bleibt möglich.
- **Vortag und Vorwoche:** Es gilt die Weltzeit, die Woche beginnt am Montag. Fehlen Tage, zeigt die App keine Marke statt einer falschen. In Übungen gibt es sie nicht, weil dort die Zeit verdeckt ist.
- **Volumenprofil:** Es gilt für den sichtbaren Ausschnitt. Weil Kerzen nicht verraten, zu welchem Preis gehandelt wurde, verteilt die App das Volumen gleichmässig über die Spanne der Kerze.
- **Vorlagen:** Das freie Projekt ta4j (Lizenz MIT) kennt ähnliche Werkzeuge. Die Berechnungen sind eigener Code, es ist nichts daraus übernommen.

## 2026-12-25: Termine und Kursalarme

- **Alarme auch bei geschlossener App:** Früher galt «Ein Alarm, auf den kein Verlass ist, wäre schlechter als keiner». Neu prüft Android den Kurs im Hintergrund etwa alle 15 Minuten, häufiger erlaubt es das System nicht. Was dazwischen geschah, holt die App aus den Kerzen nach. Der Hinweis auf die Verspätung steht direkt beim Alarm.
- **Ohne wartenden Alarm läuft nichts im Hintergrund.** Jeder Alarm meldet sich einmal und lässt sich danach neu setzen.
- **Der Kurs dafür kommt von Bitstamp:** Er kann leicht vom angezeigten Kurs von Bitpanda oder CoinGecko abweichen.
- **Termine nur aus amtlichen Quellen:** Zinsentscheide der US-Notenbank und US-Inflation. Sie stehen fest in der App, neue Jahre kommen mit einem Update. Sie erscheinen in der Übersicht und im Live-Chart, nicht im Replay.
- **Datenbank Version 9, Sicherung Format 9:** Eine neue Tabelle für Alarme, alles Bestehende bleibt. Ältere Sicherungen bleiben lesbar.

## 2026-12-25: Handeln und Bedienung

- **Teilweise schliessen:** 25, 50 oder 75 Prozent. Der geschlossene Teil wird ein eigener Eintrag, in der Auswertung zählen alle Teile zusammen als ein Trade. Das Journal gehört zum ganzen Trade.
- **Halt nach Verlusten:** 2, 3 oder 5 Verluste am Tag, in der Vorgabe aus. Es gilt der heutige Tag auf dem Handy, auch im Replay, weil es um die eigene Disziplin geht. Jedes Konto zählt für sich, Übungen zählen nicht. Schliessen und Anpassen bleiben immer möglich, wartende Aufträge laufen weiter.
- **Linie statt Kerzen:** Der Chart zeigt 15 bis 500 Kerzen. Sind sie schmaler als 1.5 dp, erscheint die Linie der Schlusskurse. Das Audit schlug 3 dp vor, dann verschwänden die Kerzen aber schon im bisherigen Zoom.
- **Tempo im Replay:** Ein Tipp öffnet alle vier Stufen. Das Audit schlug langes Drücken vor, das findet man schlechter.

## 2026-12-25: Auswahl aus dem Optimierungsbericht

- **Yannic:** «Ich nutze die App wirklich nur zum Lernen und üben.» Gebaut wird, was beim Üben hilft: Punkte 1 bis 10 der Auswahlliste und die kürzere Übersicht. Der Rest bleibt im Backlog. Alarme haben keine Priorität, weil kein echtes Geld auf dem Spiel steht.
- **Tests:** Sie kommen gesammelt am Ende jedes Pakets, damit nicht jeder Schritt auf einen Build wartet.
- **Entwürfe sind verbindlich:** Die App soll genau so aussehen. Vor jedem Pull Request werden Entwurf und App nebeneinander verglichen.
- **Vorbild Phemex:** Aufträge erfassen, ändern und löschen soll sich anfühlen wie dort.
- **Stop-Loss auf Einstieg:** Der Knopf rechnet Gebühren und bisheriges Funding ein. Genau auf dem Einstieg bliebe sonst ein kleiner Verlust.
- **Änderungen am Konto laufen nacheinander:** Die Kursprüfung konnte eine Position mit altem Stand überschreiben, die gerade geschlossen wurde.
- **Bilanz des Replays:** Sie erscheint nach einem Tipp auf «Neues Replay», sobald es im laufenden Replay einen Trade gab. Verglichen wird mit einem Kauf für das ganze Startkapital ohne Hebel, mit Gebühren für Kauf und Verkauf. Offene Positionen zählen zum jetzigen Kurs. Das verdeckte Datum bleibt verdeckt.
- **Sicherung mit einem Tipp:** Yannic wählt einmal einen Ordner, danach legt jeder Tipp dort eine neue Datei an. Alte Dateien löscht die App nie. Android bietet dafür nur Ordner auf dem Gerät an. Für eine Kopie an einem anderen Ort lässt sich die Datei mit der App «Dateien» teilen.
- **Verpasste Stop-Loss:** Nach einer Pause rechnet die App mit den Kerzen von Bitstamp nach, denselben wie im Chart. Früher kamen ohne Schlüssel nur einzelne Kurse von CoinGecko, ein kurz erreichter Stop-Loss fiel dabei nicht auf.
- **Scaled Order:** Yannic wünschte sich die «Scaled Order» von Phemex, sie heisst in der App auch so. Zwei Abweichungen sind abgesprochen: Die Gesamtgrösse folgt aus dem gewählten Risiko, und einzelne Aufträge lassen sich erst nach dem Aufgeben ändern.
- **Grösser und kleiner werdend:** Die Grösse wächst gleichmässig, bei fünf Aufträgen im Verhältnis 1 zu 5. `[ASSUMPTION]`, denn die genaue Formel von Phemex ist nicht belegt.
- **Eine Scaled Order ist ein Trade:** Ausgeführte Teile stehen als eine Position mit durchschnittlichem Einstieg da und zählen in Statistik, Journal und beim Halt nach Verlusten als einer. Die Datenbank bleibt gleich, die Teile teilen sich den Anfang ihrer ID.
- **Wartende Teile bleiben:** Endet die Position am Stop-Loss oder Take-Profit, warten die übrigen Aufträge weiter. Sie lassen sich mit «Alle löschen» entfernen.

## 2026-12-26: Wissen über die drei Bücher hinaus

- **Auftrag Yannic:** «sind wirklich alle wichtigen theorieteile und auch sonstige trading themen im wissen drin?» und «Schaue auch das wirklich alle bekannten Muster abgedeckt sind.» Als Themenliste diente das Inhaltsverzeichnis eines Trading-Kurses, übernommen wurden nur die Themen.
- **Zentrale Muster haben eigene Kapitel:** Dreiecke, Keile, Flaggen und Wimpel standen vorher zusammen in Sammelkapiteln. Diese bleiben als Überblick, danach folgt jedes Muster einzeln mit Erkennen, Berechnen, Handeln und Gegenbeispiel.
- **Kapitel ohne Buchseite sind gekennzeichnet:** 22 Themen kommen in keinem der drei Bücher vor. Am Ende steht dort, dass das Kapitel auf allgemeinem Fachwissen beruht. Ein Test hält fest, welche Kapitel das sind.
- **Umstrittenes bleibt kritisch:** Bei Smart Money Concepts, Pitchfork, harmonischen Mustern und dem Halving-Zyklus steht im Kapitel, dass verlässliche Trefferquoten fehlen.
- **Muster heissen englisch:** Yannic: «macht es nicht mehr sinn bekannte muster mit deren englischen bezeichnungen zu führen?» Titel, Texte und Fragen nennen zum Beispiel «Falling Wedge», wie auf TradingView. Der deutsche Name steht unter dem Titel, weil die Bücher ihn verwenden. Allgemeine Begriffe wie Trendlinie, Unterstützung oder Nackenlinie bleiben deutsch.
- **VWAP und Ichimoku nur als Grafik im Kapitel:** Yannic wünschte die Bilder. Ein eigener Baustein (`Study`) rechnet und zeichnet beide, im Live-Chart lassen sie sich weiterhin nicht einblenden. Das Halving-Bild zeigt echte Monatskurse. Auf der logarithmischen Achse stehen bei sehr grosser Spanne Zehnerpotenzen.
