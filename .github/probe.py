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
    try: (grund() if name not in ('alt', 'antippen') else None); f()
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
    start(); tap('Live', 8); tap('Long', 3); node('Long eröffnen'); time.sleep(2); shot('alt-live'); check('alte Position', has('1 Position'))
step('alt', alt)
check('Update', 'Success' in adb('install -r ' + APK))
def feld(i=0): return [n for n in nodes() if 'EditText' in n][i]
def kurs(): return float([t for t in texts() if re.fullmatch(r"\d{2,3}'\d{3}\.\d\d", t)][0].replace("'", ''))
def zu():
    for _ in range(4):
        if has('Wissen', 1): return
        sh('input', 'keyevent', 'BACK'); time.sleep(1)
def alarm():
    start(); check('Position nach Update', has('1 Position')); tap('Live', 5); k = kurs(); tap('Kursalarme', 2); shot('alarm-leer'); print('NEU', texts(), flush=True)
    if da('Benachrichtigungen einschalten'): tap('Benachrichtigungen einschalten', 2); shot('erlaubnis'); node('Allow|Zulassen')
    auf(*center(feld()), 1); sh('input', 'text', str(int(k + 3000))); time.sleep(1); shot('alarm-tippt'); tap('Alarm setzen', 2); check('Alarm gesetzt', has('Steigt auf'))
    shot('alarm-liste'); tap('Alarm löschen', 2, last=True); check('geloescht', not has('Steigt auf', 1))
    for d in (4, -4): auf(*center(feld()), 1); sh('input', 'text', str(int(k + d))); time.sleep(0.5); tap('Alarm setzen', 1.5)
    shot('alarm-nah'); zu(); shot('alarm-chart'); print('NEU', texts(), flush=True)
    sh('input', 'keyevent', 'HOME'); print('NEU Job', sh('dumpsys', 'jobscheduler', P)[:100], flush=True); sh('am', 'kill', P)
    for i in range(12):
        time.sleep(20); print('NEU run', sh('cmd', 'jobscheduler', 'run', '-f', P, '1').strip(), flush=True); time.sleep(6)
        n = sh('dumpsys', 'notification', '--noredact')
        if 'Bitcoin ist auf' in n: break
    check('Benachrichtigung', 'Bitcoin ist auf' in n); sh('cmd', 'statusbar', 'expand-notifications'); time.sleep(2); shot('meldung'); node('Bitcoin ist auf.*'); time.sleep(3); shot('meldung-offen'); check('Live offen', has('Kursalarme')); tap('Kursalarme', 2); shot('alarm-ausgeloest'); check('ausgelöst', has('Ausgelöst am')); zu()
step('alarm', alarm)
def fadenkreuz():
    tap('Live', 3); sh('input', 'swipe', *map(str, map(int, (W * .5, H * .3, W * .5, H * .3, 900)))); time.sleep(1); shot('kreuz'); n = [t for t in texts() if t.startswith('Alarm bei')]; print('NEU', n, flush=True); check('Alarm am Kreuz', n); tap(n[0], 2); shot('kreuz-alarm')
step('fadenkreuz', fadenkreuz)
def termine():
    tap('Übersicht', 3); shot('uebersicht')
    for _ in range(5):
        if da('Termine'): break
        swipe(W / 2, H * .75, W / 2, H * .45, 400)
    shot('termine'); check('Termine', has('US-Zinsentscheid') and has('US-Inflation'))
step('termine', termine)
def blatt():
    tap('Chart', 2); tap('Live', 4); gefilmt('blatt-auf', lambda: tap('Long', .1)); shot('blatt'); gefilmt('blatt-zu', lambda: tap('Abbrechen', .1))
    tap('Long', 2); x, y = center([n for n in nodes() if 'Abbrechen' in labels(n)][0]); me('DOWN', W * .4, y)
    for i in range(1, 9): me('MOVE', W * .4, y + H * .06 * i); time.sleep(.05)
    time.sleep(.5); shot('blatt-gezogen'); me('UP', W * .4, y + H * .48); time.sleep(1.5); shot('blatt-weg'); check('zugezogen', has('Short', 1) and not da('Abbrechen'))
    tap('Long', 2); auf(*center(feld()), 1); sh('input', 'text', '5'); time.sleep(1); t = labels(feld()); shot('ganz-markiert'); print('NEU Feld', t, re.search(r' text="([^"]*)"', feld())[1], flush=True); check('Preis ersetzt', re.search(r' text="([^"]*)"', feld())[1] == '5'); zu()
step('blatt', blatt)
def ins(konto):
    tap('Übersicht', 2)
    for _ in range(4):
        if da(konto): break
        swipe(W / 2, H * .7, W / 2, H * .4, 300)
    tap(konto, 3)
def teil():
    tap('Chart', 2); tap('Live', 4); tap('1 Position', 3); shot('konto'); tap('Teilweise schliessen', 1.5); shot('teil'); tap('50 %', 3); shot('teil-zu'); print('NEU', texts()[:60], flush=True); check('noch offen', has('Teilweise schliessen'))
    for _ in range(6):
        if any(t.startswith('Teil · ') for t in texts()): break
        swipe(W / 2, H * .75, W / 2, H * .4, 300)
    shot('teil-liste'); check('Teil in Liste', any(t.startswith('Teil · ') for t in texts()))
    m = [t for t in texts() if t.startswith('Teil · ')]; tap(m[0], 3); shot('teil-journal'); zu()
step('teil', teil)
def halt():
    tap('Einstellungen', 3)
    for _ in range(5):
        if da('Halt nach Verlusten'): break
        swipe(W / 2, H * .75, W / 2, H * .45, 300)
    tap('Halt nach Verlusten', 2); shot('halt-wahl'); tap('2 am Tag', 2); shot('halt-gewaehlt'); zu(); [sh('input', 'keyevent', 'BACK') for _ in range(1) if da('Halt nach Verlusten')]; start(); tap('Chart', 2) if da('Chart') else None
    tap('Replay', 3); tap('Zufällige Stelle, Datum verdeckt', 3)
    for i in range(3):
        if any('Halt für heute' in t for t in texts()): break
        tap('Long', 2); node('Long eröffnen'); time.sleep(1); tap('1 Position', 3); tap('Schliessen', .8); tap('Wirklich schliessen?', 2); zu(); tap('Chart', 2) if da('Chart') else None
    shot('halt'); print('NEU', texts(), flush=True); check('Halt', has('Halt für heute')); n = [n for n in nodes() if 'Long' in labels(n)]; check('Long gesperrt', 'enabled="false"' in ''.join(n))
step('halt', halt)
def replay():
    tap('Chart', 2); tap('Replay', 3); m = [t for t in texts() if t.startswith('Tempo:')]; tap(m[0], 1.5); shot('tempo'); tap('10/s', 1.5); check('Tempo 10', has('Tempo: 10')); gefilmt('spielt', lambda: tap('Abspielen', 3)); tap('Anhalten', 1)
    for i in range(6):
        sh('input', 'mouse', 'scroll', str(W // 2), str(int(H * .35)), '--axis', 'VSCROLL,-1')
    zeit = int(H * .56)
    swipe(W * .75, zeit, W * .15, zeit, 500); shot('zoom-1'); swipe(W * .15, zeit, W * .75, zeit, 500); swipe(W * .15, zeit, W * .75, zeit, 500); shot('zoom-2')
step('replay', replay)
def linie():
    tap('Chart', 2); tap('Live', 4); k = kurs(); tap('Zeichnen', 2); shot('zeichnen'); print('NEU', texts(), flush=True)
    m = [t for t in texts() if t.startswith('Zeichnungen')] or [t for t in texts() if 'Liste' in t]; tap(m[0], 2); shot('zeichnungen'); auf(*center(feld()), 1); sh('input', 'text', str(int(k - 200))); tap('Linie ergänzen', 2); shot('linie'); check('Linie', has('Waagrechte Linie')); zu(); shot('linie-chart'); check('vorgelesen', has('Zeichnungen: Waagrechte'))
step('linie', linie)
def antippen():
    tot(); sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); start(); shot('gross-chart'); tap('Übersicht', 3); shot('gross-uebersicht'); swipe(W / 2, H * .75, W / 2, H * .3, 300); shot('gross-uebersicht-2')
    tap('Chart', 2); tap('Kursalarme', 2) if da('Kursalarme') else None; shot('gross-alarm'); zu(); sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
    print('NEU gfx', sh('dumpsys', 'gfxinfo', P)[:900], flush=True)
step('gross', antippen)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
