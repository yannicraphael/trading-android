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
    tap('Zeichnen'); tap('Waagrechte Linie'); auf(W * 0.5, H * 0.35); tap('Auswahl aufheben')
    tap('Zeichnen'); tap('Trendlinie'); auf(W * 0.2, H * 0.45); auf(W * 0.7, H * 0.3); shot('alt')
    check('alt gezeichnet', da('Zeichnung löschen'))
step('alt', alt)
check('Update', 'Success' in adb('install -r ' + APK))
def update():
    start(); 
    if not has('Eine Kerze weiter', 2): tap('Replay', 4)
    check('Replay nach Update', has('Eine Kerze weiter')); shot('update')
step('update', update)
def leiste():
    tap('Zeichnen', 1); check('Leiste offen', da('Alle Werkzeuge')); shot('leiste')
    tap('Leiste nach oben', 1); shot('leiste-oben'); check('Leiste oben', da('Leiste nach unten')); tap('Leiste nach unten', 1)
    x, y = center([n for n in nodes() if 'Leiste nach oben' in labels(n)][0]); me('DOWN', x, y)
    for i in range(1, 9): me('MOVE', x, y - i * 60)
    shot('leiste-zieht'); me('UP', x, y - 480); time.sleep(1); check('Leiste gezogen', da('Leiste nach unten')); tap('Leiste nach unten', 1)
    tap('Alle Werkzeuge', 2); shot('werkzeuge'); tap('Messen in der Zeichenleiste', 1); tap('Trendkanal in der Zeichenleiste', 1); shot('sterne'); sh('input', 'keyevent', 'BACK'); time.sleep(1)
    check('Trendkanal in Leiste', da('Trendkanal') and not da('Messen')); tap('Trendkanal', 1)
    for x, y in ((0.2, 0.5), (0.6, 0.4), (0.4, 0.33)): auf(W * x, H * y)
    check('Kanal gewählt', da('Zeichnung löschen')); shot('kanal')
step('leiste', leiste)
def stil():
    tap('Aussehen', 2); shot('stil'); tap('Rosa', 1); tap('4', 1); tap('Gestrichelt', 1); tap('30 %', 1); shot('stil-pink')
    tap('Als Vorgabe merken', 1) if da('Als Vorgabe merken') else (swipe(W / 2, H * 0.9, W / 2, H * 0.7, 300), tap('Als Vorgabe merken', 1)); shot('stil-unten'); geste('stil-zu'); check('Stil zu', not da('Gestrichelt')); shot('stil-fertig')
    tap('Sperren', 1); shot('gesperrt'); tap('Duplizieren', 1); check('Kopie ist frei', da('Sperren')); shot('kopie'); tap('Auswahl aufheben', 1)
    treffe(W * 0.08); tap('Aussehen', 2); swipe(W / 2, H * 0.9, W / 2, H * 0.7, 300); shot('stil-linie')
    m = [n for n in nodes() if 'class="android.widget.EditText"' in n]
    if m: auf(*center(m[0])); sh('input', 'text', 'Hoch'); time.sleep(1); shot('stil-tastatur'); sh('input', 'keyevent', 'ENTER'); time.sleep(1); sh('input', 'keyevent', 'BACK'); time.sleep(1)
    if da('Gestrichelt'): sh('input', 'keyevent', 'BACK'); time.sleep(1)
    check('Text an der Linie', da('Hoch')); shot('text'); tap('Auswahl aufheben', 1)
step('stil', stil)
def liste():
    tap('Zeichnungen', 2); shot('liste'); tap('Ausblenden', 1); shot('liste-aus'); check('eine ausgeblendet', da('Einblenden')); tap('Einblenden', 1)
    tap('Alle ausblenden', 1); sh('input', 'keyevent', 'BACK'); time.sleep(1); shot('alle-aus'); tap('Zeichnungen', 2); tap('Alle ausblenden', 1); tap('Hoch', 2, part=True); check('aus Liste gewählt', da('Zeichnung löschen')); shot('aus-liste'); tap('Auswahl aufheben', 1)
step('liste', liste)
def tot(): time.sleep(1); sh('input', 'keyevent', 'HOME'); time.sleep(2); sh('am', 'force-stop', P); time.sleep(1); start()
def ort():
    tot(); check('Start im Replay', has('Eine Kerze weiter')); shot('start-replay')
    tap('Wissen', 2); oeffne('Dow-Theorie'); swipe(W / 2, H * 0.8, W / 2, H * 0.2, 500); shot('kapitel'); a = texts(); tot(); shot('kapitel-wieder'); b = texts(); check('Kapitel an derselben Stelle', len(set(a) & set(b)) > len(set(a)) * 0.6)
    geste('kapitel-zu'); check('Zurück zur Liste', has('Im Buch suchen'))
    tap('Übersicht', 3); shot('uebersicht'); check('Übersicht', has('Live-Konto') and has('Laufendes Replay') and has('Zuletzt gelesen'))
    tap('Zuletzt gelesen', 2); check('Kapitel aus Übersicht', has('Dow-Theorie')); tap('Übersicht', 2); tap('Replay-Konto', 2); check('Konto', has('Aufladen')); shot('konto'); geste('konto-zu'); check('zurück in Übersicht', has('Live-Konto'))
    tap('Laufendes Replay', 2); check('Replay aus Übersicht', has('Eine Kerze weiter'))
step('ort', ort)
def einstellungen():
    tap('Übersicht', 2); tap('Einstellungen', 2); shot('einstellungen'); tap('Dunkel', 2); shot('dunkel-wahl'); [t for t in texts()]
    m = [n for n in nodes() if 'Übersicht' in labels(n)]; auf(*center(m[0])); tot(); check('Start mit Übersicht', has('Live-Konto')); shot('dunkel-uebersicht')
    tap('Chart', 3); shot('dunkel-chart'); treffe(W * 0.08); tap('Aussehen', 2); shot('dunkel-stil'); sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Auswahl aufheben', 1)
    sh('settings', 'put', 'system', 'accelerometer_rotation', '0'); sh('settings', 'put', 'system', 'user_rotation', '1'); time.sleep(4); shot('quer'); sh('settings', 'put', 'system', 'user_rotation', '0'); time.sleep(3)
    sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('gross'); tap('Long', 2); shot('gross-auftrag')
step('einstellungen', einstellungen)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
