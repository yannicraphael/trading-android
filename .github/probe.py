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
    x = dump(); m = [n for n in re.findall(r'<node[^>]*>', x) if f'text="{label}"' in n][i]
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
start(); check('Liste mit 8 Karten', has('8 Karten') and has('Doppeltop')); shot('hell')
swipe(); swipe(); check('letzte Karte erreichbar', has('Gap-Arten')); check('Filter bleibt sichtbar', has('Alle')); shot('unten')
swipe(False); swipe(False); swipe(False)
tap('Trend und Volumen'); check('Leerer Filter', has('Keine Karte passt')); shot('leer')
tap('Formationen', 0); check('Mehrfachauswahl', has('Doppeltop'))
sh('settings','put','system','accelerometer_rotation','0'); sh('settings','put','system','user_rotation','1'); time.sleep(4); shot('quer')
sh('settings','put','system','user_rotation','0'); time.sleep(4)
tap('Formationen', 0); check('nach Rotation Filter noch aktiv', has('Keine Karte passt'))
tap('Quiz'); tap('Theorie'); check('Filter bleibt beim Tabwechsel', has('Keine Karte passt'))
sh('input','keyevent','HOME'); time.sleep(5); sh('run-as',P,'kill','-9',sh('pidof',P).strip()); time.sleep(3)
check('Prozess beendet', not sh('pidof',P).strip()); start(); check('Filter bleibt nach Prozessende', has('Keine Karte passt'))
tap('Filter zurücksetzen'); check('Zurücksetzen', has('8 Karten'))
sh('cmd','uimode','night','yes'); time.sleep(3); shot('dunkel')
sh('settings','put','system','font_scale','2.0'); time.sleep(4); start(); check('Schrift 200 %', has('Doppeltop')); shot('gross')
sh('settings','put','system','font_scale','1.0')
print(subprocess.run('adb install -r /tmp/defekt.apk',shell=True,capture_output=True,text=True)); start()
check('Fehlerzustand', has('konnten nicht geladen')); tap('Nochmals versuchen'); check('Fehler nach Wiederholen', has('konnten nicht geladen')); shot('fehler')
crash = subprocess.run('adb logcat -d -b crash', shell=True, capture_output=True, text=True).stdout
check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
