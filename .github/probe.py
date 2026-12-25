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
    start(); tap('Replay', 3); tap('Zufällige Stelle, Datum verdeckt', 3); tap('Zeichnen', 1); shot('alt')
step('alt', alt)
check('Update', 'Success' in adb('install -r ' + APK))
def kurs(): return next(t for t in texts() if re.fullmatch(r"[\d']+\.\d\d", t))
def halt():
    start()
    if not has('Eine Kerze weiter', 2): tap('Replay', 4)
    if not da('Alle Werkzeuge'): tap('Zeichnen', 1)
    tap('Waagrechte Linie', 1); auf(W * 0.5, H * 0.3, 1); shot('linie'); tap('Replay hier anhalten', 0.5); shot('glocke'); check('Meldung zur Glocke', has('sobald der Kurs diese Linie berührt', 1)); check('Glocke an', da('Replay hier nicht mehr anhalten'))
    tap('Aussehen', 2); shot('stil-vorher'); swipe(W / 2, H * 0.9, W / 2, H * 0.6, 300); shot('stil'); print('NEU erster Wisch', da('Duplizieren'), flush=True); swipe(W * 0.1, H * 0.75, W * 0.1, H * 0.45, 600); shot('stil-zweiter'); check('Duplizieren beim Aussehen', da('Duplizieren')); sh('input', 'keyevent', 'BACK'); time.sleep(1)
    tap('Auswahl aufheben', 1); tap('Zeichnungen', 2); shot('liste'); check('Glocke in Liste', da('Replay hält hier an')); sh('input', 'keyevent', 'BACK'); time.sleep(1)
step('halt', halt)
def laeuft():
    """Vier Linien ober- und unterhalb, damit der Kurs sicher eine trifft."""
    for y in (0.24, 0.37, 0.43, 0.5):
        tap('Waagrechte Linie', 1); auf(W * 0.95 if False else W * 0.3, H * y, 1); (tap('Replay hier anhalten', 0.5) if da('Replay hier anhalten') else None); (tap('Auswahl aufheben', 0.5) if da('Auswahl aufheben') else None)
    shot('linien'); tot(); check('Glocken nach Neustart', has('Eine Kerze weiter')); [tap(t, 0.5) for t in [x for x in texts() if x == '2/s'][:1]]
    tap('Abspielen', 1)
    for _ in range(40):
        if has('Angehalten', 1): break
    check('hält an', has('Angehalten')); check('steht still', da('Abspielen')); shot('angehalten'); a = kurs(); time.sleep(3); check('Kurs bleibt', a == kurs())
    tap('Abspielen', 1); shot('weiter'); check('läuft weiter', not da('Angehalten')); (tap('Anhalten', 1) if da('Anhalten') else None)
step('laeuft', laeuft)
def woche():
    tap('1W', 2); shot('woche'); print('NEU', [t for t in texts() if 'Chart mit' in t], flush=True); tap('Eine Kerze weiter', 1.5); shot('woche-weiter'); tap('1T', 2); shot('tag'); tap('4h', 2); shot('vier'); tap('1W', 2); tot(); check('Woche nach Neustart', has('Eine Kerze weiter')); shot('woche-neustart')
step('woche', woche)
def aussehen():
    sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); shot('dunkel')
    sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('gross'); sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
    sh('settings', 'put', 'system', 'accelerometer_rotation', '0'); sh('settings', 'put', 'system', 'user_rotation', '1'); time.sleep(4); shot('quer')
step('aussehen', aussehen)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
