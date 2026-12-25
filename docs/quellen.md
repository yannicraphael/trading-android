# Quellen der Kursdaten

Diese Angaben gehören zur Lizenz und müssen im Repo und in der App bleiben (Einstellungen, ganz unten).

## Bitcoin

- **Dateien:** `app/src/main/assets/content/scenarios/bitcoin-*.json` (Simulator) und `app/src/main/assets/content/bitcoin-questions.json` (Quiz)
- **Herkunft:** Handel in BTC/USD an der Börse Bitstamp, Minutenkerzen aus https://github.com/ff137/bitstamp-btcusd-minute-data (Angaben in der dortigen Datei `DATA_LICENSE`, gelesen am 2026-12-24).
- **Bis 7. Januar 2025:** «Zielak (mczielinski), Bitcoin Historical Data, Kaggle», https://www.kaggle.com/datasets/mczielinski/bitcoin-historical-data, Lizenz [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
- **Danach:** «Bitstamp BTC/USD minute data, github.com/ff137/bitstamp-btcusd-minute-data», Lizenz [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- **Änderungen durch ChartCraft:** Minuten zu Tageskerzen (UTC) zusammengefasst, Abschnitte ausgewählt, Kurse so umgerechnet, dass der erste Schlusskurs 100 ist, auf zwei Stellen gerundet, Volumen auf ganze Bitcoin gerundet.
- **Lizenz der Kerzen in diesen Dateien:** CC BY-SA 4.0. Wer sie weitergibt, muss die Quelle nennen und dieselbe Lizenz verwenden.
- **4-Stunden-Kerzen:** `app/src/main/assets/market/btcusd-4h.csv`, 1. Januar 2013 bis 23. Dezember 2026, aus denselben Minutendaten, Stand der Quelle `812b245` vom 2026-12-24. Änderungen durch ChartCraft: Minuten zu 4-Stunden-Kerzen (UTC) zusammengefasst, das Jahr 2012 wegen vieler Kerzen ohne Handel und die unvollständige letzte Kerze weggelassen. Kurse in US-Dollar, nicht umgerechnet, Volumen in Bitcoin auf zwei Stellen gerundet. Die Datei enthält Daten aus beiden Teilen und steht darum als Ganzes unter CC BY-SA 4.0. Sie lässt sich mit `werkzeuge/kerzen_4h.sh` neu erstellen.
- Weder Bitstamp noch die Ersteller der Datensätze haben etwas mit ChartCraft zu tun.

## Geprüft und nicht verwendet

- Binance Vision: CC BY-NC-SA 4.0 mit zusätzlichen Einschränkungen für die Weitergabe.
- Coin Metrics: CC BY-NC 4.0 und nur ein Kurs pro Tag statt ganzer Kerzen.
- Aktien und Indizes: noch keine Quelle mit klarer Lizenz gefunden.

## Live-Chart

- **Kerzen:** Öffentliche Schnittstelle der Börse Bitstamp (`https://www.bitstamp.net/api/v2/ohlc/btcusd/`), ohne Schlüssel, am 2026-12-25 getestet. Die Kerzen bleiben nur im Arbeitsspeicher. `[VERIFY IN CODE]` Nutzungsbedingungen für Kursdaten noch prüfen.
- **Aktueller Kurs:** CoinGecko («Powered by CoinGecko») oder Bitpanda Fusion mit eigenem Schlüssel.
- **Marktlage:** Stimmung vom «Crypto Fear & Greed Index» von alternative.me, Funding, Open Interest und Dominanz von CoinGecko. Beide Quellen stehen in der App neben den Werten.

## Termine

- **Zinsentscheide:** Kalender der Federal Reserve, https://www.federalreserve.gov/monetarypolicy/fomccalendars.htm und https://www.federalreserve.gov/newsevents/pressreleases/monetary20261112a.htm. Der Entscheid kommt am zweiten Sitzungstag um 14:00 Uhr in Washington. Die Termine für 2027 und 2028 sind vorläufig.
- **US-Inflation (CPI):** Kalender des Bureau of Labor Statistics, https://www.bls.gov/schedule/news_release/cpi.htm, jeweils 08:30 Uhr in Washington.
- Beide gelesen am 2026-12-25. Die Daten stehen in `EconomicEvent.kt` und müssen spätestens Ende 2027 ergänzt werden.
