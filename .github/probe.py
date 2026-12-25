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
    try: (grund() if name in ('live', 'replay', 'uebung', 'kapitel', 'aussehen') else None); f()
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
def alt():
    start(); tap('Live', 8); tap('Indikatoren', 2); tap('EMA 50', 1); tap('Fertig', 2); shot('alt-live')
def waehle(*namen):
    tap('Indikatoren', 2)
    for n in namen:
        for r in (1, 1, 1, 1, 1, 1, -1, -1, -1, -1, -1, -1):
            m = [k for k in nodes() if n in labels(k)]
            if m and H * 0.1 < center(m[0])[1] < H * 0.85: break
            swipe(W / 2, H * (0.7 if r > 0 else 0.35), W / 2, H * (0.45 if r > 0 else 0.6), 300)
        tap(n, 0.8)
    shot('liste-' + namen[0].split()[0]); tap('Fertig', 2)
def live():
    start(); tap('Live', 10); check('EMA geblieben', has('EMA 50')); waehle('EMA 50', 'Vortag und Vorwoche', 'Volumenprofil 30, 70'); shot('profil'); print('NEU', texts(), flush=True); check('Vorlesen Vortag', has('Hoch Vortag'))
    swipe(W * 0.2, H * 0.35, W * 0.8, H * 0.35, 400); time.sleep(1); shot('profil-links'); gefilmt('profil-wischen', lambda: [swipe(W * 0.8, H * 0.35, W * 0.2, H * 0.35, 300) for _ in range(2)])
    tap('15m', 6, last=False); shot('profil-15m')
    waehle('Vortag und Vorwoche', 'Volumenprofil 30, 70', 'Keltner 20, 2, 10', 'ATR 14'); shot('keltner'); waehle('Keltner 20, 2, 10', 'ATR 14', 'SuperTrend 10, 3', 'Vektorkerzen 10, 200, 150'); shot('vektor'); print('NEU', texts()[:30], flush=True)
    tap('Indikatoren', 2); tap('Vektorkerzen 10, 200, 150 einstellen', 2) if da('Vektorkerzen 10, 200, 150 einstellen') else (swipe(W / 2, H * 0.7, W / 2, H * 0.35, 300), tap('Vektorkerzen 10, 200, 150 einstellen', 2)); shot('vektor-einstellen'); [sh('input', 'keyevent', 'BACK') or time.sleep(1) for _ in range(3) if da('Fertig') or da('Zurück zur Vorgabe der App')]
def auftrag():
    start(); tap('Live', 10); waehle('SuperTrend 10, 3', 'Vektorkerzen 10, 200, 150'); tap('15m', 6, last=False)
    tap('Long', 3); shot('auftrag'); print('NEU Auftrag', [t for t in texts() if 'ATR' in t], flush=True); check('Vorschlag ohne Warnung', has('ATR') and not has('liegt näher', 1))
    f = [n for n in nodes() if 'EditText' in n]; alt = labels(f[0]); kurs = [t for t in texts() if re.fullmatch(r"\d\d'\d{3}\.\d\d", t)][0]; nah = str(int(float(kurs.replace("'", '')) - 15))
    auf(*center(f[0]), 1); sh('input', 'keycombination', '113', '29'); sh('input', 'keyevent', 'KEYCODE_DEL'); sh('input', 'text', nah); time.sleep(1); sh('input', 'keyevent', 'BACK'); time.sleep(1); shot('auftrag-nah'); print('NEU nah', alt, nah, [t for t in texts() if 'ATR' in t], flush=True); check('Warnung', has('liegt näher'))
    tap('Abbrechen', 1)
step('auftrag', auftrag)
def gross():
    for f in ('1.3', '2.0'):
        sh('settings', 'put', 'system', 'font_scale', f); time.sleep(5); tap('Short', 3); shot('gross-' + f); tap('Abbrechen', 1.5); shot('gross-chart-' + f)
    sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
step('gross', gross)
def replay():
    tap('Replay', 3); tap('Zufällige Stelle, Datum verdeckt', 3); waehle('Vortag und Vorwoche', 'Volumenprofil 30, 70'); shot('replay'); gefilmt('replay-spielt', lambda: [tap('Eine Kerze weiter', 0.3) for _ in range(3)]); [tap('Eine Kerze weiter', 0.3) for _ in range(6)]; shot('replay-weiter'); print('NEU', [t for t in texts() if 'Vortag' in t], flush=True)
    tap('1T', 3, last=False); shot('replay-1T'); check('ohne Vortag im Tageschart', not has('Hoch Vortag', 1)); check('mit Vorwoche', has('Hoch Vorwoche'))
    tot(); shot('replay-neu'); check('gemerkt', has('Volumenprofil 30, 70'))
def uebung():
    tap('Wissen', 2); suche('Geführte Übungen'); tap('Geführte Übungen', 3); shot('uebungen'); print('NEU', texts()[:40], flush=True)
    m = [t for t in texts() if re.match(r'(Übung|Bitcoin) \d', t)]; tap(m[0], 3, last=False); shot('uebung'); tap('Indikatoren', 2); swipe(W / 2, H * 0.7, W / 2, H * 0.45, 300); shot('uebung-liste'); check('kein Vortag in Übung', not has('Vortag und Vorwoche', 1)); check('Profil in Übung', has('Volumenprofil 30, 70')); [sh('input', 'keyevent', 'BACK') or time.sleep(1) for _ in range(2)]
def kapitel():
    start(); tap('Wissen', 2); f = [n for n in nodes() if 'EditText' in n]; auf(*center(f[0]), 1); sh('input', 'text', 'Vektorkerzen'); time.sleep(2); sh('input', 'keyevent', 'BACK'); time.sleep(1); shot('suche'); tap('Volumen-Bestätigung', 3, part=True)
    for i in range(14):
        if da('Vektorkerzen'): break
        swipe(W / 2, H * 0.75, W / 2, H * 0.4, 300)
    swipe(W / 2, H * 0.75, W / 2, H * 0.35, 300); shot('kapitel-vektor')
def aussehen():
    sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); tap('Chart', 2); tap('Live', 5); waehle('Vortag und Vorwoche', 'Keltner 20, 2, 10'); shot('dunkel')
    sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('gross'); tap('Long', 3); shot('gross-auftrag'); sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
    print('NEU gfx', sh('dumpsys', 'gfxinfo', P)[:900], flush=True)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
