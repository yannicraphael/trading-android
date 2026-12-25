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

def alt():
    start(); tap('Replay', 3); tap('Zufällige Stelle, Datum verdeckt', 3)
    tap('Zeichnen'); tap('Waagrechte Linie'); auf(W * 0.5, H * 0.35)
    tap('Zeichnen'); tap('Trendlinie'); auf(W * 0.2, H * 0.45); auf(W * 0.7, H * 0.3)
    check('alt: Zeichnen fertig', has('Eine Kerze weiter')); tap('Long'); tap('Long eröffnen', 3); check('alt: Position', has('1 Position')); shot('alt')
step('alt', alt)
check('Update', 'Success' in adb('install -r ' + APK))

def update():
    start()
    if not has('Eine Kerze weiter', 2): tap('Replay', 4)
    check('Position nach Update', has('1 Position')); shot('update'); zeile()
step('update', update)

def zeichnen():
    y = treffe(W * 0.08); check('Zeichnung aus alter Version auswaehlbar', True); shot('gewaehlt')
    me('DOWN', W * 0.5, y); 
    for i in range(1, 7): me('MOVE', W * 0.5, y + i * 25)
    time.sleep(0.5); shot('ziehen'); me('UP', W * 0.5, y + 150); time.sleep(1.5); shot('verschoben')
    tap('Rückgängig'); check('Wiederholen moeglich', da('Wiederholen')); shot('zurueckgenommen'); tap('Wiederholen')
    y = treffe(W * 0.08); tap('Zeichnung löschen'); check('geloescht', not da('Zeichnung löschen')); shot('geloescht')
    tap('Rückgängig'); treffe(W * 0.08); check('Loeschen zurueckgenommen', True)
    sh('input', 'keyevent', 'BACK'); time.sleep(1); check('Zurueck hebt Auswahl auf', not da('Zeichnung löschen') and has('Eine Kerze weiter'))
    tap('Zeichnen', 2); shot('werkzeuge'); tap('Fibonacci-Retracement'); shot('leiste'); tap('Magnet'); shot('magnet')
    me('DOWN', W * 0.3, H * 0.4); 
    for i in range(1, 6): me('MOVE', W * 0.3 + i * 10, H * 0.4 - i * 8)
    time.sleep(0.5); shot('lupe'); me('UP', W * 0.3 + 50, H * 0.4 - 40); time.sleep(1.5); auf(W * 0.7, H * 0.32)
    check('Fibonacci fertig', has('Eine Kerze weiter')); shot('fibonacci'); zeile()
step('zeichnen', zeichnen)

def zoom():
    shot('zoom-vor')
    a, b, c, d = [int(v) for v in (W * 0.45, W * 0.15, W * 0.55, W * 0.85)]; y = int(H * 0.4)
    open('/tmp/z.txt', 'w').write(f'type= raw events\ncount= 1\nspeed= 1.0\nstart data >>\nPinchZoom({a},{y},{b},{y},{c},{y},{d},{y},10)\n')
    adb('push /tmp/z.txt /sdcard/z.txt'); print('NEU zoom', sh('monkey', '-p', P, '-f', '/sdcard/z.txt', '1')[-300:]); time.sleep(2); shot('zoom-nach')
    check('kein Punkt durch Zoom', has('Eine Kerze weiter') and not da('Zeichnung löschen'))
    swipe(W * 0.3, H * 0.4, W * 0.8, H * 0.4, 400); shot('verschoben-ausschnitt')
step('zoom', zoom)

def blaetter():
    if has('Zur neuesten Kerze', 1): tap('Zur neuesten Kerze')
    tap('Indikatoren', 2); check('Blatt offen', has('RSI')); shot('indikatoren'); geste('blatt'); check('Blatt zu', not has('RSI', 1))
    tap('Zeichnen', 2); gefilmt('werkzeuge-zu', lambda: sh('input', 'keyevent', 'BACK')); check('Werkzeuge zu', has('Eine Kerze weiter'))
    gefilmt('auftrag-auf', lambda: tap('Long', 0.5)); check('Auftragsblatt', has('Hebel')); shot('auftrag'); tap('100x'); shot('auftrag-100x')
    n = [t for t in texts() if 'senken' in t]; print('NEU senken', n)
    if n: tap(n[0]); check('Hebel gesenkt', not any('senken' in t for t in texts())); shot('gesenkt')
    geste('auftrag-zu')
    if da('Abbrechen'): tap('Abbrechen')
step('blaetter', blaetter)

def konto():
    tap('Konto', 2); shot('konto'); tap('Schliessen', 0.6, last=False); check('Rueckfrage', has('Wirklich schliessen?', 1)); shot('rueckfrage'); time.sleep(3)
    check('Rueckfrage verfaellt', da('Schliessen') and not has('Wirklich', 1))
    x, y = center([n for n in nodes() if 'Schliessen' in labels(n)][0]); auf(x, y, 0.5); auf(x, y, 3); check('Position geschlossen', not da('Anpassen')); shot('konto-zu')
step('konto', konto)

def sicherung():
    tap('Wissen', 2); shot('wissen'); tap('Einstellungen', 2); shot('einstellungen')
    for _ in range(6):
        if da('Sicherung erstellen'): break
        swipe(W / 2, H * 0.75, W / 2, H * 0.4, 400)
    tap('Sicherung erstellen', 4); node('Show roots'); node('Downloads?'); check('Speichern', node('SAVE|Save')); check('Gesichert', has('Gesichert.'))
    f = [n for n in adb('shell ls /sdcard/Download/').split() if 'sicherung' in n][0]; adb(f'pull /sdcard/Download/{f} /tmp/s.json'); j = json.load(open('/tmp/s.json')); print('NEU Format', j.get('formatVersion'), list(j)); check('Format 4', j.get('formatVersion') == 4)
    adb('uninstall ' + P); check('neu installiert', 'Success' in adb('install -r ' + APK)); start(); check('leer', not has('Eine Kerze weiter', 1))
    tap('Wissen', 2); tap('Einstellungen', 2)
    for _ in range(6):
        if da('Sicherung einspielen'): break
        swipe(W / 2, H * 0.75, W / 2, H * 0.4, 400)
    tap('Sicherung einspielen', 4)
    if f not in anydump(): node('Show roots'); node('Downloads?')
    node(re.escape(f)); shot('vorschau'); tap('Einspielen', 3); check('eingespielt', has('Die Sicherung ist eingespielt')); zeile()
    sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Chart', 2); tap('Replay', 4); shot('nach-import')
step('sicherung', sicherung)

def dunkel():
    if not has('Eine Kerze weiter', 1): tap('Zufällige Stelle, Datum verdeckt', 3)
    sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); treffe(W * 0.08); shot('dunkel-gewaehlt'); tap('Auswahl aufheben'); tap('Long', 2); shot('dunkel-auftrag'); tap('Abbrechen')
    tap('Wissen', 2); shot('dunkel-wissen'); tap('Konto', 2); shot('dunkel-konto'); tap('Chart', 2)
    sh('settings', 'put', 'system', 'accelerometer_rotation', '0'); sh('settings', 'put', 'system', 'user_rotation', '1'); time.sleep(4); shot('quer'); sh('settings', 'put', 'system', 'user_rotation', '0'); time.sleep(3)
    sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('gross'); tap('Long', 2); shot('gross-auftrag')
step('dunkel', dunkel)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
