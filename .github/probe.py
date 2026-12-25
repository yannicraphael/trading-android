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
def alt():
    start(); tap('Replay', 3); tap('Zufällige Stelle, Datum verdeckt', 3)
    bestellen('5'); tap('Übersicht', 2); tap('Replay-Konto', 3, last=False); tap('Schliessen', 2); (node('Schliessen') if da('Abbrechen') else None); time.sleep(1); shot('alt-konto'); tap('Chart', 2)
    bestellen('10'); shot('alt')
step('alt', alt)
check('Update', 'Success' in adb('install -r ' + APK))
def update():
    start(); check('Position nach Update', has('Eine Kerze weiter') and has('Position')); shot('kopf'); [tap('Eine Kerze weiter', 0.6) for _ in range(6)]; shot('weiter')
    tap('Übersicht', 2); tap('Replay-Konto', 3, last=False); shot('konto'); print('NEU Konto', texts(), flush=True)
step('update', update)
def journal():
    tap('Schliessen', 2); (node('Schliessen') if da('Abbrechen') else None); time.sleep(1); shot('zu'); tap('Notieren', 2); shot('journal-1'); print('NEU Journal', texts()[:45], flush=True)
    check('Funding', has('Funding'))
    for i in range(8):
        if da('Derselbe Trade mit anderem Hebel'): break
        swipe(W / 2, H * 0.75, W / 2, H * 0.45, 400)
    check('Vergleich', da('Derselbe Trade mit anderem Hebel')); swipe(W / 2, H * 0.7, W / 2, H * 0.4, 400); shot('journal-vergleich'); print('NEU Vergleich', texts()[-45:], flush=True)
    sh('input', 'keyevent', 'BACK'); time.sleep(1.5); swipe(W / 2, H * 0.8, W / 2, H * 0.2, 300); shot('konto-liste')
step('journal', journal)
def zeile_zeigen(label):
    [swipe(W / 2, H * 0.3, W / 2, H * 0.8, 200) for _ in range(3)]
    for _ in range(6):
        m = [n for n in nodes() if label in labels(n)]
        if m and H * 0.15 < center(m[0])[1] < H * 0.85: return
        swipe(W / 2, H * 0.7, W / 2, H * 0.45, 400)
def sicher():
    tap('Übersicht', 1); tap('Übersicht', 2); tap('Einstellungen', 2); zeile_zeigen('Sicherung'); tap('Sicherung', 2, last=False)
    tap('Sicherung erstellen', 3); node('Show roots'); node('Downloads?'); check('Speichern', node('SAVE|Save')); check('Gesichert', has('Gesichert.'))
    print('NEU Format', sh('sh', '-c', "'head -c 200 /sdcard/Download/*hart*raft*'"), flush=True)
    sh('pm', 'clear', P); start(); tap('Übersicht', 2); tap('Einstellungen', 2); zeile_zeigen('Sicherung'); tap('Sicherung', 2, last=False)
    tap('Sicherung einspielen', 3); node('Show roots'); node('Downloads?'); check('Datei', node('chartcraft.*|ChartCraft.*')); time.sleep(1); check('Einspielen bereit', da('Einspielen')); tap('Einspielen', 3); shot('eingespielt')
    sh('input', 'keyevent', 'BACK'); time.sleep(1); sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Übersicht', 2); tap('Replay-Konto', 3, last=False); shot('konto-nach-einspielen'); print('NEU Konto', texts(), flush=True)
step('sicher', sicher)
def buecher():
    from PIL import Image, ImageDraw
    s = []
    for k in range(1, 300):
        i = Image.new('RGB', (420, 595), 'white'); d = ImageDraw.Draw(i); [d.text((30, y), f'Seite {k} Zeile {y}', fill='black') for y in range(30, 570, 20)]; s.append(i)
    s[0].save('/tmp/probe.pdf', save_all=True, append_images=s[1:]); adb('push /tmp/probe.pdf /sdcard/Download/probe.pdf')
    tap('Wissen', 2); [swipe(W / 2, H * 0.75, W / 2, H * 0.4) for _ in range(2)]; shot('wissen-buecher'); print('NEU', texts(), flush=True)
    m = [l for n in nodes() for l in labels(n) if 'PDF' in l]; print('NEU', m, flush=True); tap(m[-1], 2); shot('buecher-seite')
    tap('PDF wählen', 3); node('Show roots'); node('Downloads?'); node('probe.pdf'); check('verbunden', has('Das Buch ist verknüpft.')); sh('input', 'keyevent', 'BACK'); time.sleep(2); shot('wissen-verbunden')
    roller = [l for n in nodes() for l in labels(n) if 'Roller' in l]; tap(roller[0], 4); shot('buch-1'); print('NEU', texts(), flush=True)
    seite = [t for t in texts() if re.search('Seite', t)][-1]; tap(seite, 2); shot('springen'); f = [n for n in nodes() if 'EditText' in n]; auf(*center(f[0]), 1); [sh('input', 'keyevent', 'KEYCODE_DEL') for _ in range(5)]; sh('input', 'text', '120'); shot('springen-120'); print('NEU', texts(), flush=True)
    tap([t for t in texts() if t in ('Springen', 'Öffnen', 'OK', 'Fertig', 'Speichern')][-1], 3); shot('buch-120'); check('Seite 120', has('Seite 120')); sh('input', 'keyevent', 'BACK'); time.sleep(1); tot()
    tap('Wissen', 2); [swipe(W / 2, H * 0.75, W / 2, H * 0.4) for _ in range(2)]; shot('wissen-letzte'); tap([l for n in nodes() for l in labels(n) if 'Roller' in l][0], 4); check('letzte Seite', has('Seite 120'))
step('buecher', buecher)
def kapitel():
    tap('Wissen', 1); tap('Wissen', 2); [swipe(W / 2, H * 0.3, W / 2, H * 0.8, 200) for _ in range(3)]; f = [n for n in nodes() if 'EditText' in n]; auf(*center(f[0]), 1); sh('input', 'text', 'Funding'); time.sleep(2); shot('suche'); sh('input', 'keyevent', 'BACK'); tap('Hebel, Margin und Liquidation', 3, part=True)
    tap('Funding', 2) if da('Funding') else None; shot('kapitel-funding'); print('NEU', texts()[:20], flush=True)
step('kapitel', kapitel)
def aussehen():
    sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); tap('Chart', 2); tap('Long', 2); tap('10', 1.5); shot('auftrag-dunkel')
    sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('auftrag-gross'); sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
step('aussehen', aussehen)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
