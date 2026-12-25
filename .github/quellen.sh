# Einmaliger Test der Kerzen für den Live-Chart: Status, Grösse, Aufbau, ältestes Datum
g() { echo "=== $1"; curl -sS --compressed -m 40 -A ChartCraft -D /tmp/h -H 'Accept: application/json' -o /tmp/q.json -w '%{http_code} %{size_download} Bytes übertragen, %{time_total}s\n' "$1"; grep -i 'limit\|retry' /tmp/h; wc -c < /tmp/q.json; head -c 420 /tmp/q.json; echo; tail -c 200 /tmp/q.json; echo; sleep 2; }
B=https://www.bitstamp.net/api/v2/ohlc/btcusd/
for s in 60 180 300 600 900 1800 3600 7200 10800 14400 21600 28800 43200 86400 259200 604800; do g "$B?step=$s&limit=2"; done
g "$B?step=300&limit=1000"
g "$B?step=300&limit=1000&end=1514764800"
g "$B?step=300&limit=1000&start=1356998400&end=1357298400"
g "$B?step=3600&limit=1000&end=1420070400"
g "$B?step=14400&limit=1000&start=1735000000"
g "https://api.exchange.coinbase.com/products/BTC-USD/candles?granularity=300"
g "https://api.kraken.com/0/public/OHLC?pair=XBTUSD&interval=30"
curl -sS -m 40 -A ChartCraft https://www.bitstamp.net/terms-of-use/ | sed 's/<[^>]*>/ /g' | grep -i -B1 -A2 'market data\|API\b\|redistribut\|personal use' | head -60
true
