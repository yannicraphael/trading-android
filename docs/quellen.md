# Quellen der Kursdaten

Diese Angaben gehören zur Lizenz und müssen im Repo und in der App bleiben (Fortschritt, ganz unten).

## Bitcoin

- **Dateien:** `app/src/main/assets/content/scenarios/bitcoin-*.json` (Simulator) und `app/src/main/assets/content/bitcoin-questions.json` (Quiz)
- **Herkunft:** Handel in BTC/USD an der Börse Bitstamp, Minutenkerzen aus https://github.com/ff137/bitstamp-btcusd-minute-data (Angaben in der dortigen Datei `DATA_LICENSE`, gelesen am 2026-12-24).
- **Bis 7. Januar 2025:** «Zielak (mczielinski), Bitcoin Historical Data, Kaggle», https://www.kaggle.com/datasets/mczielinski/bitcoin-historical-data, Lizenz [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
- **Danach:** «Bitstamp BTC/USD minute data, github.com/ff137/bitstamp-btcusd-minute-data», Lizenz [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- **Änderungen durch ChartCraft:** Minuten zu Tageskerzen (UTC) zusammengefasst, Abschnitte ausgewählt, Kurse so umgerechnet, dass der erste Schlusskurs 100 ist, auf zwei Stellen gerundet, Volumen auf ganze Bitcoin gerundet.
- **Lizenz der Kerzen in diesen Dateien:** CC BY-SA 4.0. Wer sie weitergibt, muss die Quelle nennen und dieselbe Lizenz verwenden.
- Weder Bitstamp noch die Ersteller der Datensätze haben etwas mit ChartCraft zu tun.

## Geprüft und nicht verwendet

- Binance Vision: CC BY-NC-SA 4.0 mit zusätzlichen Einschränkungen für die Weitergabe.
- Coin Metrics: CC BY-NC 4.0 und nur ein Kurs pro Tag statt ganzer Kerzen.
- Aktien und Indizes: noch keine Quelle mit klarer Lizenz gefunden.
