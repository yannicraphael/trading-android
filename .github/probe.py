import html, re, subprocess, time, sys, traceback
P = 'ch.privat.chartcraft.debug'
def sh(*a): return subprocess.run(['adb', 'shell', *a], capture_output=True, text=True).stdout
def dump():
    x = ''
    for _ in range(6):
        sh('uiautomator', 'dump', '/sdcard/u.xml'); x = sh('cat', '/sdcard/u.xml')
        if P in x: return html.unescape(x)
        time.sleep(1)
    return html.unescape(x)
def nodes(): return re.findall(r'<node[^>]*>', dump())
def labels(n): return re.findall(r' (?:text|content-desc)="([^"]*)"', n)
def texts(): return [t for n in nodes() for t in labels(n) if t]
def center(n):
    a, b, c, d = map(int, re.search(r'bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"', n).groups()); return (a + c) // 2, (b + d) // 2
def has(part, tries=3):
    for _ in range(tries):
        if any(part in t for t in texts()): return True
        time.sleep(1)
    return False
def tap(label, wait=1.5, last=True, part=False):
    for _ in range(4):
        m = [n for n in nodes() if any((label in l) if part else l == label for l in labels(n))]
        if m:
            x, y = center(m[-1 if last else 0]); sh('input', 'tap', str(x), str(y)); time.sleep(wait); return
        time.sleep(1)
    raise Exception(f'nicht gefunden: {label} in {texts()}')
def shot(name):
    from PIL import Image
    subprocess.run(f'adb exec-out screencap -p > /tmp/{name}.png ', shell=True)
    i = Image.open(f'/tmp/{name}.png').convert('RGB'); i.thumbnail((1100, 1100)); i.save(f'/tmp/{name}.jpg', quality=70)
    print(f'SHOT {name} ' + subprocess.run(['base64', '-w0', f'/tmp/{name}.jpg'], capture_output=True, text=True).stdout, flush=True)
ok = True
def check(name, cond):
    global ok; ok &= bool(cond); print('CHECK', 'OK  ' if cond else 'FAIL', name, flush=True)
def start(): sh('am', 'start', '-W', '-n', f'{P}/ch.privat.chartcraft.MainActivity'); time.sleep(4)
def step(name, f):
    try: f()
    except Exception as e:
        check(name, False); print(traceback.format_exc()[-1500:], flush=True); shot('fehler-' + name.split()[0])
        if has('Abbrechen', 1): sh('input', 'keyevent', 'BACK'); time.sleep(1)
def swipe(*a): sh('input', 'swipe', *map(str, a)); time.sleep(1)
W, H = map(int, re.search(r'(\d+)x(\d+)', sh('wm', 'size')).groups())


import json
def me(a, x, y): sh('input', 'motionevent', a, str(int(x)), str(int(y)))
def geste(name, links=True, ziel=0.75, los=True):
    """Langsame Zurueck-Geste, Bilder mitten in der Bewegung und als Film nach dem Loslassen."""
    x0, r = (3, 1) if links else (W - 3, -1)
    y = H * 0.45; me('DOWN', x0, y)
    for i in range(1, 13):
        me('MOVE', x0 + r * W * ziel * i / 12, y)
        if i in (3, 7, 12): time.sleep(0.4); shot(f'{name}-{i:02d}')
    if not los:
        for i in range(12, -1, -2): me('MOVE', x0 + r * W * ziel * i / 12, y)
        me('UP', x0, y); time.sleep(1.5); return
    f = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', '3', f'/sdcard/{name}.mp4']); time.sleep(1.5)
    me('UP', x0 + r * W * ziel, y); f.wait(); time.sleep(1); film(name)
def film(name):
    import cv2
    from PIL import Image
    subprocess.run(f'adb pull /sdcard/{name}.mp4 /tmp/{name}.mp4', shell=True, capture_output=True)
    c = cv2.VideoCapture(f'/tmp/{name}.mp4'); fr = []; alt = None
    while True:
        k, i = c.read()
        if not k: break
        i = cv2.resize(i, (270, int(270 * i.shape[0] / i.shape[1])))
        if alt is None or cv2.absdiff(i, alt).mean() > 0.3: fr.append(i); alt = i
    print('NEU film', name, len(fr), 'Bilder', flush=True)
    if len(fr) > 8: fr = [fr[round(j * (len(fr) - 1) / 7)] for j in range(8)]
    if fr:
        cv2.imwrite(f'/tmp/{name}-film.png', cv2.hconcat(fr)); Image.open(f'/tmp/{name}-film.png').convert('RGB').save(f'/tmp/{name}-film.jpg', quality=70)
        print(f'SHOT {name}-film ' + subprocess.run(['base64', '-w0', f'/tmp/{name}-film.jpg'], capture_output=True, text=True).stdout, flush=True)
def gefilmt(name, f):
    p = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', '4', f'/sdcard/{name}.mp4']); time.sleep(1); f(); p.wait(); time.sleep(1); film(name)
def suche(titel):
    for _ in range(4): swipe(W / 2, H * 0.3, W / 2, H * 0.85, 120)
    for _ in range(45):
        m = [n for n in nodes() if titel in labels(n)]
        if m and H * 0.12 < center(m[0])[1] < H * 0.84: return center(m[0])
        swipe(W / 2, H * 0.75, W / 2, H * 0.4, 400)
    raise Exception('nicht gefunden: ' + titel)
def oeffne(titel):
    x, y = suche(titel); sh('input', 'tap', str(x), str(y)); time.sleep(2)
sh('cmd', 'overlay', 'enable-exclusive', '--category', 'com.android.internal.systemui.navbar.gestural'); time.sleep(4)


APK = 'app/build/outputs/apk/debug/app-debug.apk'
adb = lambda c: subprocess.run('adb ' + c, shell=True, capture_output=True, text=True).stdout.strip()
def auf(x, y, wait=1.5): sh('input', 'tap', str(int(x)), str(int(y))); time.sleep(wait)
def da(label): return any(label in labels(n) for n in nodes())
def zeile(): print('NEU DB', sh('run-as', P, 'sqlite3', 'databases/user.db', "'select substr(id,1,6),* from drawing'")[:1500], flush=True)
def treffe(x, von=0.2, bis=0.6):
    """Tippt von oben nach unten, bis eine Zeichnung ausgewaehlt ist."""
    y = H * von
    while y < H * bis:
        auf(x, y, 0.8)
        if da('Zeichnung löschen'): return y
        y += 90
    raise Exception('keine Zeichnung getroffen')
def anydump(): sh('uiautomator', 'dump', '/sdcard/u.xml'); return html.unescape(sh('cat', '/sdcard/u.xml'))
def node(pattern):
    for _ in range(6):
        for n in re.findall(r'<node[^>]*>', anydump()):
            if re.search(r'(text|content-desc)="(%s)"' % pattern, n): auf(*center(n), 3); return True
        time.sleep(2)
    print('NEU nicht da', pattern, re.findall(r'(?:text|content-desc)="([^"]+)"', anydump())[:40], flush=True); return False


def tot(): time.sleep(1); sh('input', 'keyevent', 'HOME'); time.sleep(2); sh('am', 'force-stop', P); time.sleep(1); start()
def ins_konto(): tap('Übersicht', 2); (tap('Replay-Konto', 3) if da('Replay-Konto') else None)
def alt():
    start(); tap('Replay', 3); tap('Zufällige Stelle, Datum verdeckt', 3)
    tap('Long', 2); shot('alt-blatt'); node('Long eröffnen|Kaufen.*|Long .*eröffnen'); shot('alt')
step('alt', alt)
check('Update', 'Success' in adb('install -r ' + APK))
def db(q): print('NEU DB', sh('run-as', P, 'sqlite3', 'databases/user.db', f"'{q}'")[:1500], flush=True)
def update():
    start(); check('Replay nach Update', has('Eine Kerze weiter')); ins_konto(); check('Position von vorher', has('Setup und Notiz hinzufügen'))
    tap('Setup und Notiz hinzufügen', 2); shot('alt-journal'); check('alter Trade ohne Spanne', da('Ausbruch') and not da('Bester Stand')); sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Chart', 2)
step('update', update)
def kurs(): return float(next(t for t in texts() if re.fullmatch(r"[\d']+\.\d\d", t)).replace("'", ''))
def felder(): return [n for n in nodes() if 'class="android.widget.EditText"' in n]
def neu():
    k = kurs(); print('NEU Kurs', k, flush=True); tap('Short', 2); auf(*center(felder()[0]), 1); sh('input', 'text', f'{k * 1.2:.2f}'); time.sleep(1); sh('input', 'keyevent', 'BACK'); time.sleep(1); shot('blatt')
    if not da('Short eröffnen'): swipe(W / 2, H * 0.8, W / 2, H * 0.4)
    check('eröffnet', node('Short eröffnen')); shot('offen')
    tap('Notieren', 2); shot('frisch'); check('Spanne sofort da', da('Bester Stand') and da('Schlechtester Stand') and da('Jetzt')); tap('Zurück', 2)
    for _ in range(8): tap('Eine Kerze weiter', 0.8)
    ins_konto(); shot('konto'); db('select id,entry,stopLoss,plannedStop,highest,lowest from position'); tot(); ins_konto(); shot('konto-neustart')
    tap('Setup und Notiz hinzufügen', 2, last=False); t = texts(); print('NEU', t[:40], flush=True); shot('laufend')
    if not da('Bester Stand'): sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Setup und Notiz hinzufügen', 2); shot('laufend')
    check('R im Journal', has(' R')); gefilmt('rollt', lambda: swipe(W / 2, H * 0.7, W / 2, H * 0.3, 500)); sh('input', 'keyevent', 'BACK'); time.sleep(1.5)
step('neu', neu)
def zu():
    for _ in range(2):
        m = [n for n in nodes() if 'Schliessen' in labels(n)]
        if not m: swipe(W / 2, H * 0.8, W / 2, H * 0.4); m = [n for n in nodes() if 'Schliessen' in labels(n)]
        c = center(m[0]); auf(*c, 0.6); auf(*c, 1.5)
    shot('zu'); tap('Verstanden', 1) if da('Verstanden') else None
    for _ in range(6):
        if has('Im Verhältnis zum Risiko', 1): break
        swipe(W / 2, H * 0.75, W / 2, H * 0.45, 500)
    check('Auswertung in R', has('Im Verhältnis zum Risiko')); swipe(W / 2, H * 0.7, W / 2, H * 0.5, 500); shot('auswertung'); db('select id,entry,exit,plannedStop,highest,lowest from position')
    swipe(W / 2, H * 0.8, W / 2, H * 0.2); shot('verlauf')
step('zu', zu)
def aussehen():
    sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); swipe(W / 2, H * 0.3, W / 2, H * 0.6, 500); shot('dunkel')
    sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('gross'); sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
    sh('settings', 'put', 'system', 'accelerometer_rotation', '0'); sh('settings', 'put', 'system', 'user_rotation', '1'); time.sleep(4); shot('quer')
step('aussehen', aussehen)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
