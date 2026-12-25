# Einmaliger Test der Datenquellen für die Marktlage: Status, Grösse, Aufbau
g() { echo "=== $1"; curl -sS --compressed -m 60 -A ChartCraft -H 'Accept: application/json' -o /tmp/q.json -w '%{http_code} %{size_download} Bytes übertragen, %{time_total}s\n' "$1"; wc -c < /tmp/q.json; head -c 700 /tmp/q.json; echo; sleep 13; }
g 'https://api.alternative.me/fng/?limit=2'
g 'https://api.alternative.me/fng/?limit=0'; python3 -c "import json;d=json.load(open('/tmp/q.json'))['data'];print(len(d),d[-1])"
g 'https://api.coingecko.com/api/v3/global'; python3 -c "import json;print(json.load(open('/tmp/q.json'))['data']['market_cap_percentage'])"
g 'https://api.coingecko.com/api/v3/derivatives'; python3 -c "
import json;d=json.load(open('/tmp/q.json'));print(len(d));b=[x for x in d if x.get('index_id')=='BTC' and x.get('contract_type')=='perpetual'];print(len(b));[print(x['market'],x['symbol'],x['funding_rate'],x['open_interest'],x.get('last_traded_at')) for x in sorted(b,key=lambda x:-(x['open_interest'] or 0))[:25]]"
true
