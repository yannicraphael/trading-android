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
def swipe(up=True): sh('input','swipe','500',*(('1500','600') if up else ('800','1900')),'300'); time.sleep(2)

back = lambda: (sh('input','keyevent','BACK'), time.sleep(2))
desc = lambda s: f'content-desc="{s}"' in dump()
start(); tap('Doppeltop'); check('Karte offen mit 1 Tap', has('Worum geht es?')); shot('hell')
tap('Vorher besteht ein Aufwärtstrend'); tap('Zwei Hochs liegen auf ähnlicher Höhe'); check('Zähler 2 / 5', has('2 / 5')); check('Vorlesetext Zähler', desc('2 von 5 erfüllt'))
tap('Vorher besteht ein Aufwärtstrend'); check('Häkchen zurücknehmen', has('1 / 5')); tap('Vorher besteht ein Aufwärtstrend')
swipe(); shot('unten'); check('Häufiger Fehler sichtbar', has('Häufiger Fehler'))
sh('settings','put','system','accelerometer_rotation','0'); sh('settings','put','system','user_rotation','1'); time.sleep(4); swipe(False); shot('quer')
sh('settings','put','system','user_rotation','0'); time.sleep(4); swipe(False); swipe(False); check('Häkchen nach Rotation', has('2 / 5'))
tap('Quiz'); tap('Theorie'); check('Karte bleibt beim Tabwechsel', has('2 / 5'))
def kill(): sh('input','keyevent','HOME'); time.sleep(5); sh('run-as',P,'kill','-9',sh('pidof',P).strip()); time.sleep(3)
kill(); start(); check('Karte und Häkchen nach Prozessende', has('2 / 5'))
tap('Zurück'); check('Pfeil führt zur Liste', has('8 Karten')); tap('Doppeltop'); check('Häkchen beim neuen Öffnen leer', has('0 / 5'))
tap('Theorie'); check('Tab-Tipp führt zur Liste', has('8 Karten'))
swipe(); swipe(); tap('Gap-Arten'); check('letzte Karte offen', has('Worum geht es?')); back(); check('Liste an derselben Stelle', has('Gap-Arten') and not has('8 Karten'))
swipe(False); swipe(False); sh('cmd','uimode','night','yes'); time.sleep(3)
sh('settings','put','system','font_scale','2.0'); time.sleep(4); start(); swipe(); tap('Schulter-Kopf-Schulter'); shot('gross'); back()
sh('settings','put','system','font_scale','1.0'); time.sleep(4); start(); swipe(False); swipe(False); tap('Dreiecke'); shot('dunkel'); back()
swipe(); swipe(); tap('Gap-Arten'); kill(); print(subprocess.run('adb install -r /tmp/umbenannt.apk',shell=True,capture_output=True,text=True).stdout); start()
print('nach Update:', texts()[:6]); shot('fehler')
if has('gibt es nicht mehr'): tap('Zur Liste'); check('Zur Liste', has('Karten') and not has('gibt es nicht mehr'))
crash = subprocess.run('adb logcat -d -b crash', shell=True, capture_output=True, text=True).stdout
check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
