#!/usr/bin/env bash
# Fasst die Minutenkerzen von https://github.com/ff137/bitstamp-btcusd-minute-data zu 4-Stunden-Kerzen (UTC) zusammen.
# Quelle, Lizenz und Änderungen stehen in docs/quellen.md.
#
#   werkzeuge/kerzen_4h.sh <Ordner der geklonten Quelle> > app/src/main/assets/market/btcusd-4h.csv
#
# Erste Zeile: Beginn der ersten Kerze und Abstand, beides in Sekunden. Danach pro Kerze:
# Eröffnung, Hoch, Tief, Schluss, Volumen in Bitcoin.
set -euo pipefail
data="$1/data"

{
  gzip -dc "$data/historical/btcusd_bitstamp_1min_2012-2025.csv.gz"
  cat "$data/updates/btcusd_bitstamp_1min_latest.csv"
} | awk -F, -v step=14400 -v first=1356998400 '
  # Unvollständige Kerzen am Ende fallen weg. Eine Lücke mitten in den Daten ist ein Fehler.
  function finish() {
    if (minutes == step / 60) {
      if (block * step != expected) { print "Lücke vor " block * step > "/dev/stderr"; exit 1 }
      printf "%.2f,%.2f,%.2f,%.2f,%.2f\n", open, high, low, close_, volume
      expected += step
    }
  }
  BEGIN { expected = first; print first "," step }
  $1 !~ /^[0-9]/ || $1 < first { next }
  {
    current = int($1 / step)
    if (minutes == 0 || current != block) {
      finish()
      block = current; open = $2; high = $3; low = $4; volume = 0; minutes = 0
    }
    if ($3 + 0 > high + 0) high = $3
    if ($4 + 0 < low + 0) low = $4
    close_ = $5; volume += $6; minutes++
  }
  END { finish() }
'
