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
def alt():
    start(); tap('Replay', 3); tap('Zufällige Stelle, Datum verdeckt', 3)
    tap('Long', 2); shot('alt-blatt'); node('Long eröffnen|Kaufen.*|Long .*eröffnen'); shot('alt')
step('alt', alt)
check('Update', 'Success' in adb('install -r ' + APK))
def db(q): print('NEU DB', sh('run-as', P, 'sqlite3', 'databases/user.db', f"'{q}'")[:1500], flush=True)
def update():
    start(); check('Replay nach Update', has('Eine Kerze weiter')); shot('kopf'); check('Veränderung', any(t.endswith('seit dem Schluss des Vortags') for t in texts()))
    print('NEU', texts()[:8], flush=True); [tap('Eine Kerze weiter', 0.8) for _ in range(2)]; tap('1W', 2); shot('woche'); tap('4h', 2)
step('update', update)
def wisch(x1, x2, ms=80): sh('input', 'swipe', *map(str, (int(x1), int(H * 0.35), int(x2), int(H * 0.35), ms)))
def schwung():
    gefilmt('schwung', lambda: wisch(W * 0.3, W * 0.7)); shot('nach-schwung'); check('zurückgelaufen', da('Zur neuesten Kerze'))
    wisch(W * 0.3, W * 0.7); auf(W * 0.5, H * 0.35, 0.2); shot('angehalten-1'); time.sleep(1); shot('angehalten-2'); check('Tipp wählt nichts', not da('Marken anpassen'))
    gefilmt('zur-neuesten', lambda: tap('Zur neuesten Kerze', 1)); check('am Ende', not da('Zur neuesten Kerze'))
    for _ in range(3): wisch(W * 0.7, W * 0.3)
    time.sleep(2); shot('rand'); check('Rand hält', not da('Zur neuesten Kerze'))
    wisch(W * 0.3, W * 0.6); time.sleep(2); y = next((center(n)[1] for n in nodes() if 'Datum zeigen' in labels(n)), H * 0.75) - 110
    for yy in (y, y - 20, y + 20): auf(W * 0.4, yy, 0); auf(W * 0.4, yy, 1.5)
    shot('zeitachse'); print('NEU zurückgesetzt', not da('Zur neuesten Kerze'), flush=True); (tap('Zur neuesten Kerze', 1) if da('Zur neuesten Kerze') else None)
step('schwung', schwung)
def kerze():
    (tap('Abbrechen', 1) if da('Marken anpassen') else None)
    gefilmt('kerze', lambda: tap('Eine Kerze weiter', 0.5)); [tap(t, 0.4) for t in ['2/s'] if da(t)]; gefilmt('abspielen', lambda: tap('Abspielen', 2)); tap('Anhalten', 1) if da('Anhalten') else None; shot('nach-abspielen')
    print('NEU jank', '\n'.join(l for l in sh('dumpsys', 'gfxinfo', P).splitlines() if 'anky' in l or 'percentile' in l or 'Total frames' in l), flush=True)
step('kerze', kerze)
def zeile_zeigen(label):
    [swipe(W / 2, H * 0.3, W / 2, H * 0.8, 200) for _ in range(3)]
    for _ in range(6):
        m = [n for n in nodes() if label in labels(n)]
        if m and H * 0.15 < center(m[0])[1] < H * 0.85: return
        swipe(W / 2, H * 0.7, W / 2, H * 0.45, 400)
def sicher():
    tap('Einstellungen', 2); shot('einst-1'); zeile_zeigen('Sicherung'); tap('Sicherung', 2, last=False); shot('sicherung-seite')
    tap('Sicherung erstellen', 3); node('Show roots'); node('Downloads?'); check('Speichern', node('SAVE|Save')); check('Gesichert', has('Gesichert.')); shot('gesichert')
    tap('Sicherung einspielen', 3); node('Show roots'); node('Downloads?'); check('Datei', node('chartcraft.*|ChartCraft.*')); shot('einspielen'); check('gelesen', has('Es wurde nichts geändert') or da('Einspielen')); print('NEU', texts()[-12:], flush=True)
    (tap('Einspielen', 2) if da('Einspielen') else None); shot('eingespielt'); geste('zurueck-einst'); check('zurück im Menü', da('Über ChartCraft'))
step('sicher', sicher)
def waehle(zeile, wert): zeile_zeigen(zeile); tap(zeile, 1.5, last=False); shot('blatt-' + re.sub('[^a-z]', '', zeile.lower())); tap(wert, 1.5); check(f'{zeile}: {wert}', da(wert))
def optionen():
    waehle('Kerzenfarben', 'Blau und Orange'); zeile_zeigen('Gitter'); tap('Gitter', 1); waehle('Risiko pro Trade', '2.0\xa0%'); zeile_zeigen('Schliessen bestätigen'); tap('Schliessen bestätigen', 1)
    waehle('Hebel zu Beginn', '5x'); zeile_zeigen('Über ChartCraft'); shot('einst-2'); tap('Über ChartCraft', 1.5, last=False); shot('ueber'); sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Live-Kurse', 1.5, last=False); shot('live-kurse'); sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Eigene Bücher', 1.5, last=False); shot('buecher'); sh('input', 'keyevent', 'BACK'); time.sleep(1)
    tot(); shot('blau'); wach = 'KEEP_SCREEN_ON' in sh('dumpsys', 'window'); check('Bildschirm bleibt an', wach)
    tap('Long', 2); shot('auftrag'); print('NEU Auftrag', texts()[-40:], flush=True); check('Risiko 2 %', has('2.0')); sh('input', 'keyevent', 'BACK'); time.sleep(1.5)
    tap('Übersicht', 2); check('Bildschirm darf aus', 'KEEP_SCREEN_ON' not in sh('dumpsys', 'window')); shot('uebersicht-blau'); tap('Einstellungen', 2)
    waehle('Kerzenfarben', 'Grün und Rot'); zeile_zeigen('Gitter'); tap('Gitter', 1); sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Replay fortsetzen', 3); check('Replay da', da('Eine Kerze weiter')); shot('chart-hell')
step('optionen', optionen)
def schliessen():
    tap('Long', 2); check('Werte sichtbar', da('Liquidation')); shot('auftrag-hell'); node('Long eröffnen'); time.sleep(1); tap('Übersicht', 2); shot('ueb-position'); tap('Replay-Konto', 3, last=False); shot('konto-1')
    tap('Setup und Notiz hinzufügen', 2); tap('Ausbruch', 1); shot('journal'); sh('input', 'keyevent', 'BACK'); time.sleep(1); check('Eintrag', has('Ausbruch'))
    tap('Schliessen', 2); check('ohne Rückfrage zu', has('Zurzeit keine.') and not da('Wirklich schliessen?')); shot('konto-2'); tap('Zurück', 1.5)
step('schliessen', schliessen)
def zeichnen():
    tap('Chart', 2); (tap('Zeichnen', 1) if not da('Alle Werkzeuge') else None); tap('Waagrechte Linie', 1); auf(W * 0.5, H * 0.3, 1); check('gezeichnet', da('Aussehen')); tap('Aussehen', 2); shot('stil'); sh('input', 'keyevent', 'BACK'); time.sleep(1); sh('input', 'keyevent', 'BACK'); time.sleep(1); check('Auswahl weg', not da('Zeichnung löschen'))
    tap('Indikatoren', 2); shot('indikatoren'); sh('input', 'keyevent', 'BACK'); time.sleep(1); tot(); shot('zeichnung-neustart'); tap('Live', 6); shot('live'); check('Live-Kurs', da('24h')); tap('Replay', 2)
step('zeichnen', zeichnen)
def wissen():
    tap('Wissen', 2); shot('wissen'); swipe(W / 2, H * 0.75, W / 2, H * 0.45); t = [n for n in nodes() if 'clickable="true"' in n]; print('NEU', texts()[:30], flush=True)
    auf(W * 0.4, H * 0.5, 3); tap('5-Wellen-Impuls', 3); shot('kapitel'); [swipe(W / 2, H * 0.8, W / 2, H * 0.2, 200) for _ in range(6)]; shot('kapitel-unten'); tot(); shot('kapitel-neustart')
step('wissen', wissen)
def pdf():
    from PIL import Image, ImageDraw
    s = []
    for k in range(1, 400):
        i = Image.new('RGB', (420, 595), 'white'); d = ImageDraw.Draw(i); [d.text((30, y), f'Seite {k} Zeile {y}', fill='black') for y in range(30, 570, 20)]; s.append(i)
    s[0].save('/tmp/probe.pdf', save_all=True, append_images=s[1:]); adb('push /tmp/probe.pdf /sdcard/Download/probe.pdf')
    zeile = 'Eigenes PDF verbinden'
    for _ in range(12):
        if da(zeile): break
        swipe(W / 2, H * 0.8, W / 2, H * 0.2, 200)
    tap(zeile, 2); shot('buecher-seite'); [tap('PDF wählen', 3), node('Show roots'), node('Downloads?'), node('probe.pdf')]; check('verbunden', has('Das Buch ist verknüpft.')); sh('input', 'keyevent', 'BACK'); time.sleep(2)
    n = [l for x in nodes() for l in labels(x) if re.match('S. .* öffnen', l)]; print('NEU', n, flush=True); shot('quellen'); tap(n[0], 4); shot('pdf-1'); check('Buchseite 193', has('Seite 193')); seite = lambda: [t for t in texts() if re.fullmatch('Seite [0-9]+', t)]; v = seite(); print('NEU', v, flush=True)
    gefilmt('pdf-wisch', lambda: sh('input', 'swipe', str(int(W * 0.8)), str(int(H * 0.4)), str(int(W * 0.2)), str(int(H * 0.4)), '200')); shot('pdf-2'); check('geblättert', seite() != v); print('NEU', seite(), flush=True)
    open('/tmp/doppel.txt', 'w').write(f'type= raw events\ncount= 1\nspeed= 1.0\nstart data >>\nTap({int(W*0.2)},{int(H*0.3)},30)\nUserWait(80)\nTap({int(W*0.2)},{int(H*0.3)},30)\n')
    subprocess.run(['adb', 'push', '/tmp/doppel.txt', '/sdcard/doppel.txt'], capture_output=True); sh('monkey', '-p', P, '-f', '/sdcard/doppel.txt', '1'); time.sleep(1.5); shot('pdf-gross')
    v = seite(); sh('input', 'swipe', str(int(W * 0.3)), str(int(H * 0.4)), str(int(W * 0.8)), str(int(H * 0.4)), '300'); time.sleep(1); shot('pdf-geschoben'); check('vergrössert blättert nicht', seite() == v); tap('Weitere Optionen', 1); shot('pdf-menue'); sh('input', 'keyevent', 'BACK'); time.sleep(1); sh('input', 'keyevent', 'BACK'); time.sleep(1)
step('pdf', pdf)
def uebung():
    tap('Wissen', 1); tap('Wissen', 2); zeile_zeigen('Geführte Übungen'); tap('Geführte Übungen', 2); shot('uebungen'); auf(W * 0.4, H * 0.35, 3); shot('uebung'); tap('Zeichnen', 2) if da('Zeichnen') else None; shot('uebung-werkzeuge'); sh('input', 'keyevent', 'BACK'); time.sleep(1); print('NEU', texts()[:20], flush=True); (tap('Übung verlassen, der Stand ist gespeichert', 2) if da('Übung verlassen, der Stand ist gespeichert') else sh('input', 'keyevent', 'BACK')); time.sleep(1)
step('uebung', uebung)
def aussehen():
    sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); shot('dunkel'); tap('Übersicht', 2); time.sleep(5); shot('ueb-dunkel'); tap('Einstellungen', 2); shot('einst-dunkel'); sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Chart', 2); shot('chart-dunkel'); (tap('Zeichnen', 1) if not da('Alle Werkzeuge') else None); shot('zeichnen-dunkel'); tap('Long', 2); shot('auftrag-dunkel'); sh('input', 'keyevent', 'BACK'); time.sleep(1)
    sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('gross'); sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
    sh('settings', 'put', 'system', 'accelerometer_rotation', '0'); sh('settings', 'put', 'system', 'user_rotation', '1'); time.sleep(4); shot('quer'); check('Leiste links', max(center(n)[0] for n in nodes() if 'Wissen' in labels(n)) < W * 0.4); gefilmt('vollbild', lambda: tap('Vollbild', 1)); shot('quer-voll'); check('Vollbild', not da('Wissen')); sh('input', 'keyevent', 'BACK'); time.sleep(1.5); check('Vollbild beendet', da('Wissen')); tap('Long', 2); shot('quer-auftrag'); sh('input', 'keyevent', 'BACK'); time.sleep(1); tap('Übersicht', 2); shot('quer-ueb'); tap('Wissen', 2); shot('quer-wissen')
step('aussehen', aussehen)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-5000:])
sys.exit(0 if ok else 1)
