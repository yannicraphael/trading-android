import html, re, subprocess, time, sys, traceback
P = 'ch.privat.chartcraft'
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
def start():
    sh('am', 'start', '-W', '-n', f'{P}/ch.privat.chartcraft.MainActivity'); time.sleep(4)
def grund():
    """Ein gescheiterter Schritt darf den naechsten nicht mitreissen: Blaetter und Kapitel schliessen."""
    start()
    for _ in range(5):
        t = texts()
        if 'Wissen' in t and 'Zurück' not in t: return
        sh('input', 'keyevent', 'BACK'); time.sleep(1.5); start() if not has('Wissen', 1) and not any('Fertig' in x for x in texts()) else None
def step(name, f):
    try: (grund() if False else None); f()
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


APK = 'app/build/outputs/apk/release/app-release.apk'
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
def bestellen(hebel):
    tap('Long', 2); tap(hebel, 1.5); shot('auftrag-' + hebel); print('NEU Auftrag', texts()[-45:], flush=True); node('Long eröffnen'); time.sleep(1)
def einst(x): return x.group(1) if x else None
sh('pm', 'grant', P, 'android.permission.POST_NOTIFICATIONS')
def feld(i=0): return [n for n in nodes() if 'EditText' in n][i]
def kurs(): return float([t for t in texts() if re.fullmatch(r"\d{2,3}'\d{3}\.\d\d", t)][0].replace("'", ''))
def zu():
    for _ in range(4):
        if has('Wissen', 1): return
        sh('input', 'keyevent', 'BACK'); time.sleep(1)
def alarm():
    start(); tap('Live', 5); k = kurs(); tap('Kursalarme', 2)
    auf(*center(feld()), 1); sh('input', 'text', str(int(k + 3000))); time.sleep(1); tap('Alarm setzen', 2); check('Alarm gesetzt', has('Steigt auf'))
    sh('input', 'keyevent', 'HOME'); time.sleep(3); subprocess.run(['adb', 'root'], capture_output=True); time.sleep(4); sh('am', 'kill', P); time.sleep(2); print('NEU Prozess', repr(sh('pidof', P)), flush=True)
    db = f'/data/data/{P}/databases/user.db'
    print('NEU DB', subprocess.run(['adb', 'shell', f'sqlite3 {db} "update price_alert set price=40000, checkedUntil=checkedUntil-600000; select * from price_alert; select id, stopLoss from position limit 3"; chown $(stat -c %u:%g {db}) {db}*; restorecon {db}*; ls -lZ /data/data/{P}/databases'], capture_output=True, text=True), flush=True)
    for i in range(4):
        print('NEU run', sh('cmd', 'jobscheduler', 'run', '-f', P, '1').strip(), flush=True); time.sleep(12)
        n = sh('dumpsys', 'notification', '--noredact')
        if 'Bitcoin ist auf' in n: break
    print('NEU log', adb('logcat -d | grep -i chartcraft | tail -25')[-3000:], flush=True)
    check('Benachrichtigung', 'Bitcoin ist auf' in n); print('NEU Job danach', repr(sh('cmd', 'jobscheduler', 'get-job-state', P, '1')), flush=True)
    sh('cmd', 'statusbar', 'expand-notifications'); time.sleep(2); shot('meldung')
    if node('Bitcoin ist auf.*'): time.sleep(4); shot('meldung-offen'); check('Live offen', has('Kursalarme')); tap('Kursalarme', 2); shot('alarm-ausgeloest'); check('ausgelöst', has('Ausgelöst am'))
    else: sh('cmd', 'statusbar', 'collapse')
    zu(); start()
step('alarm', alarm)
def blatt():
    zu(); tap('Chart', 2) if da('Chart') else None; tap('Live', 4); gefilmt('blatt-auf', lambda: tap('Long', .1)); shot('blatt'); gefilmt('blatt-zu', lambda: tap('Abbrechen', .1))
    tap('Long', 2); auf(*center(feld()), 1); shot('markiert'); zu()
step('blatt', blatt)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
