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
def einst(x): return x.group(1) if x else None
def alt():
    start(); tap('Live', 8); shot('alt-live'); print('NEU Live alt', texts(), flush=True)
    tap('Zeichnen'); tap('Waagrechte Linie'); auf(W * 0.5, H * 0.35); tap('Auswahl aufheben')
    tap('Long', 3); shot('alt-auftrag'); print('NEU Auftrag', texts()[-40:], flush=True); node('Long eröffnen'); time.sleep(2); shot('alt-live-offen')
    tap('Übersicht', 2); tap('Live-Konto', 3, last=False); shot('alt-konto'); print('NEU Konto alt', texts(), flush=True)
    tap('Chart', 2); tap('Replay', 3); tap('Zufällige Stelle, Datum verdeckt', 3); bestellen('10')
step('alt', alt)
check('Update', 'Success' in adb('install -r ' + APK))
def update():
    start(); tap('Live', 10); shot('live'); print('NEU Live', texts(), flush=True); check('Dollar', has('BTC/USD')); zeile()
    tap('Übersicht', 2); shot('uebersicht'); tap('Live-Konto', 4, last=False); shot('konto-live'); print('NEU Konto', texts(), flush=True)
    tap('Schliessen', 2); shot('schliessen'); node('Wirklich.*|Jetzt.*|.*schliessen\\?.*'); time.sleep(2); shot('konto-live-zu'); print('NEU Konto', texts(), flush=True)
    tap('Chart', 2); tap('Long', 3); shot('auftrag-live'); print('NEU Auftrag', texts()[-40:], flush=True); node('Long eröffnen'); time.sleep(2); shot('live-neu'); tot(); tap('Live', 8); shot('live-wieder'); print('NEU Live', texts(), flush=True)
step('update', update)
def journal():
    tap('Replay', 3); [tap('Eine Kerze weiter', 0.6) for _ in range(4)]; tap('Übersicht', 2); tap('Replay-Konto', 3, last=False); shot('konto')
    tap('Schliessen', 2); node('Wirklich.*|.*schliessen\\?.*'); time.sleep(1); shot('zu'); print('NEU', texts(), flush=True)
    if not da('Notieren'): [swipe(W / 2, H * 0.8, W / 2, H * 0.4) for _ in range(2)]; shot('zu-liste'); print('NEU', texts(), flush=True)
    tap('Notieren', 2); shot('journal-1'); print('NEU Journal', texts()[:45], flush=True); check('Funding', has('Funding'))
    for i in range(8):
        if da('Derselbe Trade mit anderem Hebel'): break
        swipe(W / 2, H * 0.75, W / 2, H * 0.45, 400)
    check('Vergleich', da('Derselbe Trade mit anderem Hebel')); swipe(W / 2, H * 0.7, W / 2, H * 0.4, 400); shot('journal-vergleich'); print('NEU Vergleich', texts()[-45:], flush=True)
    sh('input', 'keyevent', 'BACK'); time.sleep(1)
step('journal', journal)
def indikatoren():
    tap('Chart', 2); tap('Replay', 2) if da('Replay') else None; tap('Indikatoren', 2); shot('ind'); tap('SMA 10 einstellen', 2); shot('ind-sma'); check('Einstellung offen', da('Länge in Kerzen'))
    [tap('Länge in Kerzen vergrössern', 0.4) for _ in range(5)]; check('SMA 15', da('SMA 15')); tap('Rosa', 1); tap('4', 1); shot('ind-sma-15'); sh('input', 'keyevent', 'BACK'); time.sleep(1); check('zurück in Liste', da('SMA 15') and da('SMA 20')); shot('ind-liste')
    swipe(W / 2, H * 0.7, W / 2, H * 0.4); swipe(W / 2, H * 0.7, W / 2, H * 0.4); tap('RSI 14 einstellen', 2)
    f = [n for n in nodes() if 'EditText' in n]; auf(*center(f[0]), 1); [sh('input', 'keyevent', 'KEYCODE_DEL') for _ in range(3)]; time.sleep(1); shot('ind-leer'); check('Hinweis Grenze', has('2')); sh('input', 'text', '9'); time.sleep(1); shot('ind-tastatur'); check('RSI 9', da('RSI 9')); sh('input', 'keyevent', 'BACK'); time.sleep(1)
    shot('ind-rsi'); geste('ind-zurueck'); [sh('input', 'keyevent', 'BACK') or time.sleep(1) for _ in range(2) if da('Fertig')]; shot('chart-ind'); tot(); check('gemerkt', has('SMA 15', 2)); shot('chart-ind-neu')
step('indikatoren', indikatoren)
def fib():
    tap('Replay', 2) if da('Live') else None; tap('Zeichnen', 1) if not da('Alle Werkzeuge') else None
    tap('Fibonacci-Retracement', 1) if da('Fibonacci-Retracement') else (tap('Alle Werkzeuge', 2), tap('Fibonacci-Retracement', 1))
    auf(W * 0.25, H * 0.5); auf(W * 0.6, H * 0.3); shot('fib'); tap('Aussehen', 2); swipe(W / 2, H * 0.9, W / 2, H * 0.6, 300); shot('fib-stil')
    f = [n for n in nodes() if 'EditText' in n]; auf(*center(f[0]), 1.5); sh('input', 'text', '88.6'); time.sleep(1); shot('fib-tippen'); tap('Niveau ergänzen', 1.5); check('88.6 da', has('88.6')); shot('fib-neu')
    sh('input', 'text', '61.8'); time.sleep(1); check('doppelt abgelehnt', has('die es noch nicht gibt')); shot('fib-doppelt'); sh('input', 'keyevent', 'BACK'); time.sleep(1); shot('fib-ohne-tastatur')
    if da('88.6 %'): sh('input', 'keyevent', 'BACK'); time.sleep(1)
    shot('fib-chart'); zeile()
step('fib', fib)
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
    seite = [t for t in texts() if re.search('Vor Seite 1', t)][-1]; print('NEU', seite); tap(seite, 2); shot('springen'); f = [n for n in nodes() if 'EditText' in n]; auf(*center(f[0]), 1); [sh('input', 'keyevent', 'KEYCODE_DEL') for _ in range(5)]; sh('input', 'text', '120'); shot('springen-120'); print('NEU', texts(), flush=True)
    tap([t for t in texts() if t in ('Springen', 'Öffnen', 'OK', 'Fertig', 'Speichern')][-1], 3); shot('buch-120'); check('Seite 120', has('Seite 120')); sh('input', 'keyevent', 'BACK'); time.sleep(1); tot()
    tap('Wissen', 2); [swipe(W / 2, H * 0.75, W / 2, H * 0.4) for _ in range(2)]; shot('wissen-letzte'); tap([l for n in nodes() for l in labels(n) if 'Roller' in l][0], 4); check('letzte Seite', has('Seite 120'))
step('buecher', buecher)
def kapitel():
    tap('Wissen', 1); tap('Wissen', 2); [swipe(W / 2, H * 0.3, W / 2, H * 0.8, 200) for _ in range(3)]; f = [n for n in nodes() if 'EditText' in n]; auf(*center(f[0]), 1); sh('input', 'text', 'Funding'); time.sleep(2); shot('suche'); sh('input', 'keyevent', 'BACK'); tap('Hebel, Margin und Liquidation', 3, part=True)
    tap('Funding', 2) if da('Funding') else None; shot('kapitel-funding'); print('NEU', texts()[:20], flush=True)
step('kapitel', kapitel)
def liveChart():
    tap('Chart', 2); tap('Live', 6)
    if da('Auswahl aufheben'): tap('Auswahl aufheben', 1)
    def reiter(label, rechts):
        for _ in range(8):
            if da(label): return tap(label, 6, last=False)
            y = center([n for n in nodes() if 'Indikatoren' in labels(n)][0])[1]; swipe(W * (0.6 if rechts else 0.15), y, W * (0.15 if rechts else 0.6), y, 300)
        raise Exception('Reiter fehlt ' + label)
    for l, r in (('5m', False), ('10m', True), ('30m', True), ('3h', True), ('4h', True), ('1T', True), ('1W', True), ('1M', True)):
        reiter(l, r); shot('live-' + l); print('NEU', l, [x for x in texts() if 'O ' in x or 'erzen' in x or 'Tag' in x][:4], flush=True); check('Chart ' + l, not has('Nochmals versuchen', 1))
    reiter('15m', False); gefilmt('nachladen', lambda: [swipe(W * 0.1, H * 0.35, W * 0.9, H * 0.35, 120) for _ in range(3)])
    for k in range(4):
        [swipe(W * 0.1, H * 0.35, W * 0.9, H * 0.35, 80) for _ in range(12)]; time.sleep(2); shot(f'zurueck-{k}')
    tot(); shot('live-gemerkt'); print('NEU', texts()[:30], flush=True)
    for l in ('1h',): reiter(l, False)
    print('NEU gfx', sh('dumpsys', 'gfxinfo', P)[:900], flush=True)
step('live-chart', liveChart)
def lage():
    tap('Übersicht', 6); [swipe(W / 2, H * 0.75, W / 2, H * 0.35, 300) for _ in range(2)]; shot('marktlage'); print('NEU Marktlage', texts(), flush=True); check('Marktlage da', has('alternative.me') and has('Mrd.'))
    tap('Funding', 3); shot('lage-kapitel'); sh('input', 'keyevent', 'BACK'); time.sleep(1.5); shot('lage-zurueck'); print('NEU', texts()[:12], flush=True)
step('lage', lage)
def aussehen():
    sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); tap('Chart', 2); shot('dunkel'); tap('Indikatoren', 2); tap('SMA 15 einstellen', 2) if da('SMA 15 einstellen') else tap('SMA 10 einstellen', 2); shot('dunkel-ind')
    sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('gross-ind'); sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
step('aussehen', aussehen)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
