# Audit: Erweiterungen nach TradingView und Coinglass

Stand: 25. Dezember 2026. Auftrag von Yannic: «Prüfe welche Erweiterungen wir in der App vornehmen können. Ich denke dabei an Themen aus TradingView oder Coinglass.» Noch kein Code.

**Grundlage:** Code der App (Stand PR 38), Webseiten und Bedingungen der Anbieter. TradingView und Coinglass habe ich nicht selbst benutzt. Die Datenquellen konnte ich nicht live abfragen, weil meine Arbeitsumgebung diese Adressen sperrt. Kennzeichen: [Code] = im Code gesehen, [Quelle] = auf der verlinkten Seite gelesen, [Urteil] = meine Bewertung.

## 1. Zusammenfassung

1. **Wichtigster Fund: Der Hebel ist zu billig.** Die App rechnet Gebühren, aber keine Finanzierungskosten (Funding). Wer im Replay wochenlang mit 20x hält, sieht ein zu gutes Ergebnis. (High)
2. **Coinglass selbst scheidet als Quelle aus.** Die Schnittstelle kostet ab 29 Dollar im Monat, ein Gratisangebot ist nicht aufgeführt. (High)
3. **Ein Teil der Themen geht trotzdem gratis:** Fear & Greed, Bitcoin-Dominanz, Funding und Open Interest. (High)
4. **Marktstimmung gehört auch ins Replay.** Fear & Greed gibt es mit ganzem Verlauf. So übst du mit dem Wissen von damals. Das bietet keine der beiden Seiten in dieser Form an, soweit ich gesehen habe. (High)
5. **Indikatoren haben feste Längen.** RSI 14 lässt sich nicht auf 7 ändern. Bei TradingView ist das Grundausstattung. (High)
6. **Es fehlen vier verbreitete Werkzeuge:** VWAP ab einem gewählten Punkt, ATR, Ichimoku und Supertrend. (Medium)
7. **Marken von gestern und letzter Woche** (Hoch, Tief, Eröffnung) helfen sofort und kosten wenig. (Medium)
8. **Volume Profile** ist sinnvoll, aber nur im Replay und nur aus Minutendaten. (Medium)
9. **Kursalarme** sind für das Live-Konto nützlich, mit bis zu 15 Minuten Verzögerung. (Medium)
10. **Liquidations-Heatmap, Footprint und Wal-Beobachtung weglassen.** Sie beruhen auf Schätzungen oder kosten Geld. (klare Absage)

## 2. Audit

### A. Themen aus Coinglass

| Nr. | Thema | Heute in der App | Nutzen für dich | Datenlage | Urteil | Priorität | Aufwand |
|---|---|---|---|---|---|---|---|
| A1 | **Funding als Kosten** im Demokonto | Fehlt [Code] | Zeigt, was Hebel über Tage wirklich kostet | Verlauf August 2020 bis August 2025, alle 8 Stunden, [CC BY 4.0](https://data.mendeley.com/datasets/8wf3t29jbd), Ursprung Binance [Quelle]. `[VERIFY IN CODE]` Dateien und Rechte vor dem Einbau prüfen | **Bauen** | High | M |
| A2 | **Fear & Greed** live und im Replay | Fehlt [Code] | Stimmung neben dem Chart, Extremwerte erkennen | [Gratis, ganzer Verlauf, Nutzung mit Quellenangabe direkt daneben erlaubt](https://alternative.me/crypto/fear-and-greed-index/) [Quelle] | **Bauen** | High | S bis M |
| A3 | **Funding und Open Interest, aktueller Stand** | Fehlt [Code] | Zeigt, ob der Markt einseitig gehebelt ist | [CoinGecko liefert beide Werte pro Börse](https://docs.coingecko.com/demo/reference/derivatives-tickers.md), [im Gratisumfang](https://docs.coingecko.com/demo/reference/endpoint-overview) [Quelle]. Ob es ohne Schlüssel klappt, muss ein Test zeigen | **Bauen** | High | M |
| A4 | **Bitcoin-Dominanz und Gesamtmarkt** | Fehlt [Code] | Rückenwind oder Gegenwind auf einen Blick | [CoinGecko, ohne Schlüssel, rund 5 Abrufe pro Minute](https://docs.coingecko.com/docs/keyless-public-api.md) [Quelle] | **Bauen**, zusammen mit A3 | Medium | S |
| A5 | **Liquidations-Labor**: derselbe Trade mit 1x, 10x und 100x | Einzelne Liquidation wird berechnet [Code] | Macht den Hebel erlebbar, ganz ohne fremde Daten | Eigene Kurse genügen | **Bauen**, zusammen mit A1 | High | M |
| A6 | **Verlauf von Open Interest und Long/Short** | Fehlt | Mittel | Bybit führt [Abfragen dafür](https://bybit-exchange.github.io/docs/api-explorer/v5/market/market), die Bedingungen konnte ich nicht lesen. OKX erlaubt Marktdaten [nur für das eigene Handeln und das eigene Konto](https://www.okx.com/en-au/help/okx-api-agreement) [Quelle] | **Zurückstellen**, Rechte unklar | Low | M |
| A7 | **ETF-Zuflüsse** | Fehlt | Mittel, Tageswert | Keine freie Quelle mit klaren Bedingungen gefunden | **Zurückstellen** | Low | M |
| A8 | **On-Chain-Werte** wie MVRV | Fehlt | Gut für lange Zyklen, wenig für Chartanalyse | [Gratis 15 Abfragen pro Tag, nur für den Eigengebrauch](https://bgeometrics.com/terms) [Quelle] | **Zurückstellen** | Low | M |
| A9 | **Liquidations-Heatmap** | Fehlt | Sieht überzeugend aus, ist aber ein Modell | [Geschätzt aus Kurs und Open Interest, nicht aus echten Positionen, nur bezahlt](https://docs.coingecko.com/reference/derivatives-liquidation-heatmap) [Quelle] | **Weglassen** | | L |
| A10 | **Gemeldete Liquidationen** | Fehlt | Gering | Grosse Börsen meldeten laut K33 [nur eine Liquidation pro Sekunde, die Summen sind darum viel zu tief](https://cointelegraph.com/news/liquidation-data-wildy-underreported-last-3-years-k33-research) (Stand 2024) [Quelle] | **Weglassen** | | M |
| A11 | **Footprint, Delta, Wal-Beobachtung** | Fehlt, von dir bereits gestrichen | Verleitet zum Nachlaufen | Braucht Einzelgeschäfte aller Börsen | **Weglassen** | | L |

### B. Themen aus TradingView

Verglichen mit der [Funktionsliste von TradingView](https://www.tradingview.com/features). Bereits vorhanden sind Replay, Zeichnen mit elf Werkzeugen, 16 Indikatoren, Long/Short-Werkzeug, Objektliste, logarithmische Skala, Halt an der Linie und Journal [Code].

| Nr. | Befund | Auswirkung | Lösung | Priorität | Aufwand |
|---|---|---|---|---|---|
| B1 | Indikatoren haben feste Längen [Code] | Beispiele aus Büchern mit anderen Werten lassen sich nicht nachstellen | Tipp auf den Indikator öffnet Länge und Farbe, mit «Zurücksetzen» | High | M |
| B2 | Kein VWAP ab einem gewählten Punkt. Er zeigt den mittleren bezahlten Preis seit einem Ereignis | Eine verbreitete Marke fehlt | Neues Zeichenwerkzeug mit einem Punkt. Rechnet mit Volumen pro Kerze, der Hinweis dazu steht dabei | High | S bis M |
| B3 | Keine Marken von gestern und letzter Woche | Du ziehst sie jedes Mal von Hand | Schalter «Wichtige Marken»: Hoch, Tief und Eröffnung von Vortag und Vorwoche | High | S |
| B4 | ATR, Ichimoku und Supertrend fehlen in der Auswahl [Code] | ATR ist die übliche Grundlage für den Stop-Loss-Abstand | ATR zuerst, dann Supertrend, dann Ichimoku. Je eine kurze Karte in «Wissen» | Medium | M |
| B5 | Kein Volume Profile | Preise mit viel Handel sind nicht sichtbar | Nur im Replay, vorab aus den Minutendaten von Bitstamp berechnet. Aus 4-Stunden-Kerzen wäre es zu grob | Medium | L |
| B6 | Nur Kerzen als Darstellung [Code: keine andere gefunden] | Trends sind in ruhiger Darstellung leichter zu sehen | Heikin Ashi und Linie. Aufträge rechnen immer mit echten Kursen | Medium | S bis M |
| B7 | Kein Alarm bei geschlossener App | Du musst den Live-Kurs selbst beobachten | Kursmarke antippen, «Alarm setzen». Prüfung etwa alle 15 Minuten, Android kann sie verzögern | Medium | M bis L |
| B8 | Keine Wirtschaftstermine | Grosse Bewegungen kommen überraschend | Zinsentscheide der US-Notenbank ([Termine bis 2027](https://federalreserve.gov/monetarypolicy/fomccalendars.htm)) und [US-Inflation](https://www.bls.gov/schedule/news_release/cpi.htm) als kleine Marke auf der Zeitachse | Medium | S bis M |

**Weglassen:** Screener, geteilte Ideen, eigene Programmiersprache, automatische Mustererkennung, mehrere Charts auf einem Bildschirm und weitere Märkte. Automatische Muster nähmen dir genau die Übung ab, für die du die App hast. Für Aktien fehlt weiterhin eine Quelle mit klarer Lizenz.

## 3. Prüfung bestehender Entscheidungen

| Entscheidung | Einschätzung | Begründung | Bessere Alternative |
|---|---|---|---|
| Keine Delta-Schätzungen | **Behalten** | Gilt aus demselben Grund auch für die Liquidations-Heatmap | |
| Volume Profile weglassen | **Anpassen** | Die Voraussetzungen von damals sind gebaut, und Minutendaten gibt es mit klarer Lizenz | Nur im Replay |
| Kursalarme im Hintergrund weglassen | **Anpassen** | Es gibt jetzt ein Live-Konto, dafür sind sie nützlich | Einfache Kursmarke, abschaltbar |
| Weitere Märkte weglassen | **Behalten** | Lizenz weiterhin offen | |
| Finanzierungskosten «später» | **Anpassen** | Ohne sie lernt man den Hebel falsch | Vorziehen, siehe A1 |
| Live in Franken, Replay in Dollar | **Behalten** | Funding und Fear & Greed sind Verhältniszahlen und passen zu beidem | Open Interest mit «USD» anschreiben |
| Drei Bereiche unten | **Behalten** | Die neuen Themen brauchen keinen vierten | «Marktlage» in der Übersicht |

## 4. Konzept (Skizze)

- **Übersicht:** neue Karte «Marktlage» unter der Kurskarte mit vier Werten: Fear & Greed, Funding, Open Interest und Dominanz. Ein Tipp öffnet Verlauf (soweit vorhanden), Erklärung in zwei Sätzen und den Link ins Wissen. Quelle und Uhrzeit stehen immer dabei. Ohne Internet erscheint der letzte Stand mit Zeitangabe.
- **Chart:** Marken von Vortag und Vorwoche, neue Indikatoren und Darstellungen kommen in das bestehende Blatt «Indikatoren». Kein neuer Knopf in der Leiste.
- **Replay:** Stimmung und Funding des jeweiligen Tages, nie ein späterer Wert. Vor Beginn der Daten steht «Keine Daten für diese Zeit».
- **Auftrag:** eine Zeile «Finanzierung pro Tag» in Franken oder Dollar. Im Journal steht am Ende die Summe.
- **Wissen:** neue Kapitel zu Funding, Open Interest bei Krypto, Stimmung und VWAP. Heute kommen Funding und VWAP in den Karten nicht vor [Code]. Die Texte stammen aus allgemeinem Fachwissen und nicht aus deinen drei Büchern, das steht dann auch dort.

### Vorgeschlagene Reihenfolge

1. **Hebel ehrlich:** A1 und A5, dazu das Kapitel Funding.
2. **Marktlage:** A2, A3 und A4, live und Fear & Greed im Replay.
3. **Chart-Werkzeuge:** B1, B2, B3, B4 und B6.
4. **Termine und Alarme:** B8 und B7.
5. **Volume Profile:** B5.

## 5. Entscheidungen für dich

1. **Womit beginnen?** Empfehlung: Hebel ehrlich, dann Marktlage.
2. **Kursalarme im Hintergrund?** Empfehlung: Ja, einfach gehalten und erst in Schritt 4. Dafür fragt Android nach der Erlaubnis für Mitteilungen.
3. **Volume Profile im Replay?** Empfehlung: Ja, aber zuletzt, weil der Aufwand gross ist.
