import re, subprocess, time, sys
P = 'ch.privat.chartcraft.debug'
def sh(*a): return subprocess.run(['adb', 'shell', *a], capture_output=True, text=True).stdout
def dump():
    for _ in range(8):
        sh('uiautomator', 'dump', '/sdcard/u.xml'); x = sh('cat', '/sdcard/u.xml')
        if P in x: return x
        time.sleep(2)
    return x
def texts(): return [t for t in re.findall(r' text="([^"]+)"', dump())]
def tap(label, i=-1):
    x = dump(); m = [n for n in re.findall(r'<node[^>]*>', x) if f'text="{label}"' in n or f'content-desc="{label}"' in n][i]
    a, b, c, d = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m).groups())
    sh('input', 'tap', str((a + c) // 2), str((b + d) // 2)); time.sleep(2)
def shot(name):
    subprocess.run(f'adb exec-out screencap -p > /tmp/{name}.png ', shell=True)
    from PIL import Image
    i = Image.open(f'/tmp/{name}.png').convert('RGB'); i.thumbnail((800, 800)); i.save(f'/tmp/{name}.jpg', quality=75)
    d = subprocess.run(['base64', '-w0', f'/tmp/{name}.jpg'], capture_output=True, text=True).stdout
    print(f'SHOT {name} {d}', flush=True)
ok = True
def check(name, cond):
    global ok; ok &= bool(cond); print('CHECK', 'OK  ' if cond else 'FAIL', name, flush=True)
def start(): sh('am', 'start', '-W', '-n', f'{P}/ch.privat.chartcraft.MainActivity'); time.sleep(4)

has = lambda s: any(s in t for t in texts())
def swipe(up=True): sh('input','swipe','500','1500' if up else '800','500','600' if up else '1900','300'); time.sleep(2)

back = lambda: (sh('input','keyevent','BACK'), time.sleep(2))
desc = lambda s: f'content-desc="{s}"' in dump()

start(); check('24 Karten geladen', has('8 Karten')); sh('input','swipe','900','320','150','320','300'); time.sleep(2); tap('Elliott-Wellen', 0); check('Filter Elliott', has('5 Karten') and has('5-Wellen-Impuls')); shot('hell'); sh('input','swipe','150','320','1000','320','300'); time.sleep(2); tap('Alle')
tap('Doppeltop'); check('Karte im Tab Theorie offen', has('Worum geht es?'))
tap('Fortschritt'); check('Lernstand zuerst', has('Version 0.1.') and has('keine Anlageberatung')); shot('leer')
tap('Kurz-Referenz'); check('Kurz-Referenz', has('61.8') and has('Cluster')); shot('unten')
swipe(); check('Trefferquote', has('33.3')); 
for _ in range(4):
    if has('Doppeltop'): break
    swipe()
shot('dunkel')
tap('Doppeltop'); check('dieselbe Karte in beiden Tabs', has('Worum geht es?')); tap('Vorher besteht ein Aufwärtstrend'); check('Häkchen', has('1 / 5'))
tap('Theorie'); check('Theorie-Karte unabhängig', has('0 / 5')); tap('Fortschritt'); check('Häkchen im Tab Fortschritt bleibt', has('1 / 5'))
tap('Zurück'); check('zurück zur Referenz, gleiche Stelle', has('Doppeltop') and has('Kurz-Referenz'))
sh('settings','put','system','accelerometer_rotation','0'); sh('settings','put','system','user_rotation','1'); time.sleep(4); check('Auswahl nach Rotation', not has('Version 0.1.')); shot('quer')
sh('settings','put','system','user_rotation','0'); time.sleep(4)
for _ in range(6): swipe(False)
sh('cmd','uimode','night','yes'); sh('settings','put','system','font_scale','2.0'); time.sleep(4); start(); check('200 %', has('Retracement')); shot('gross')
swipe(); swipe(); swipe(); shot('fehler')
crash = subprocess.run('adb logcat -d -b crash', shell=True, capture_output=True, text=True).stdout
check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
