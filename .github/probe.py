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

def alt():
    start(); tap('Simulator'); tap('Neue Übung'); tap('Long'); tap('Long eröffnen'); 
    for _ in range(12):
        if not any('Kerzen' == t[2:] for t in texts()) : break
        tap('5 Kerzen', 0.6)
    print('ALT Übung', texts()); sh('input', 'keyevent', 'BACK'); time.sleep(1)
    tap('Demokonto'); time.sleep(5); print('ALT vorher', texts())
    if has('Long'):
        tap('Long'); shot('alt-blatt'); tap('Long eröffnen', 4)
    print('ALT nachher', texts()); shot('alt-konto')
step('alt Daten anlegen', alt)
r = subprocess.run('adb install -r app/build/outputs/apk/debug/app-debug.apk', shell=True, capture_output=True, text=True); check('Update über 0.1.107', 'Success' in r.stdout)

def neu():
    start(); time.sleep(4); check('Start im Chart', has('BTC/CHF')); shot('live-hell'); print('NEU Chart', texts())
    tap('Konto'); print('NEU Konto live', texts()); shot('konto-live')
    tap('Replay', 4); print('NEU Konto replay', texts()); check('Übung im Replay-Konto', has('Übung')); shot('konto-replay')
step('neu nach Update', neu)

def replay():
    tap('Chart'); check('Replay-Start', has('Zufällige Stelle')); shot('replay-start')
    tap('Datum wählen'); shot('datum'); tap('Abbrechen')
    tap('Zufällige Stelle, Datum verdeckt', 3); check('Replay läuft', has('Eine Kerze weiter')); shot('replay')
    tap('Eine Kerze weiter'); tap('1T'); shot('replay-tag'); tap('4h')
    tap('Datum zeigen'); check('Datum sichtbar', any(re.match(r'\d\d\.\d\d\.20\d\d, ', t) for t in texts())); tap(next(t for t in texts() if re.match(r'\d\d\.\d\d\.20\d\d, ', t)))
step('replay', replay)

def auftrag():
    tap('Long'); check('Auftragsblatt', has('Hebel')); shot('blatt'); 
    tap('10x'); shot('blatt-10x'); 
    sl = [n for n in nodes() if 'Stop-Loss' in labels(n)]; print('SL', sl[:3])
    tap('Long eröffnen', 3); check('Position offen', has('1 Position')); shot('position')
    tap('Short'); tap('Limit'); shot('limit'); tap('Abbrechen')
    tap('Short'); tap('Short eröffnen', 3); check('zwei Positionen', has('2 Positionen')); tap('Long'); tap('Limit'); tap('Long mit Limit aufgeben', 2); check('Limit wartet', has('1 Auftrag')); shot('limit-wartet')
    tap('Abspielen', 6); shot('abspielen'); 
step('auftrag', auftrag)

def konto():
    tap('Konto', 2); shot('konto-offen'); print('KONTO', texts())
    if has('Anpassen', 1):
        tap('Anpassen', 2, last=False); check('Marken anpassen', has('Marken speichern')); shot('anpassen'); tap('Marken speichern', 2); check('Marken gespeichert', has('Die neuen Marken gelten')); tap('Konto', 2)
        tap('Schliessen', 3, last=False); print('CLOSE', texts())
    tap('Aufladen'); shot('aufladen'); tap('Aufladen', 2); check('aufgeladen', has('Das Spielgeld ist auf dem Konto')); print('KONTO2', texts()); shot('konto-danach')
step('konto', konto)

def zeichnen():
    tap('Chart'); tap('Zeichnen'); shot('werkzeuge'); tap('Trendlinie'); 
    for x, y in ((0.25, 0.4), (0.6, 0.35)): sh('input', 'tap', str(int(W * x)), str(int(H * y))); time.sleep(1.5)
    check('Trendlinie gesetzt', not has('Tippe den', 1)); shot('trendlinie')
    tap('Indikatoren'); tap('EMA 50', part=True); tap('RSI', part=True); shot('indikatoren'); tap('Fertig')
    check('Zeichnung fertig', has('Eine Kerze weiter')); shot('zeichnung')
    swipe(W * 0.3, H * 0.4, W * 0.8, H * 0.4, 400); swipe(W * 0.3, H * 0.4, W * 0.8, H * 0.4, 400); check('Knopf zur neuesten Kerze', has('Zur neuesten Kerze')); shot('zurueck'); tap('Zur neuesten Kerze')
step('zeichnen', zeichnen)

def dunkel():
    sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); shot('dunkel'); check('Replay bleibt', has('Eine Kerze weiter'))
    tap('Long'); shot('dunkel-blatt'); tap('Abbrechen')
    tap('Wissen'); shot('wissen'); swipe(W / 2, H * 0.8, W / 2, H * 0.1, 200); swipe(W / 2, H * 0.8, W / 2, H * 0.1, 200); swipe(W / 2, H * 0.8, W / 2, H * 0.1, 200)
    print('WISSEN', texts()); tap('Geführte Übungen'); shot('uebungen'); sh('input', 'keyevent', 'BACK')
    tap('Chart'); sh('settings', 'put', 'system', 'accelerometer_rotation', '0'); sh('settings', 'put', 'system', 'user_rotation', '1'); time.sleep(4); shot('quer'); tap('Long'); shot('quer-blatt'); tap('Abbrechen')
    sh('settings', 'put', 'system', 'user_rotation', '0'); time.sleep(3)
step('dunkel', dunkel)

def neustart():
    sh('input', 'keyevent', 'HOME'); time.sleep(3); sh('run-as', P, 'kill', '-9', sh('pidof', P).strip()); time.sleep(2); start(); print('NEUSTART', texts())
    tap('Replay', 3); check('Replay nach Neustart', has('Eine Kerze weiter')); shot('neustart')
    tap('Neues Replay'); shot('neues-replay'); tap('Zufällige Stelle, Datum verdeckt', 3); check('neues Replay', has('Eine Kerze weiter'))
    tap('Konto'); check('Positionen abgerechnet', has('Am Ende geschlossen') or has('Verlauf')); tap('Zurücksetzen'); shot('zuruecksetzen'); tap('Zurücksetzen', 3); print('RESET', texts()); shot('reset')
    tap('Chart', 2); check('Start nach Zurücksetzen', has('Zufällige Stelle'))
step('neustart', neustart)

def gross():
    tap('Zufällige Stelle, Datum verdeckt', 3); sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(4); shot('gross'); tap('Long'); shot('gross-blatt'); tap('Abbrechen'); tap('Konto'); shot('gross-konto')
step('gross', gross)
def buch():
    sh('settings', 'put', 'system', 'font_scale', '1.0'); time.sleep(3)
    from PIL import Image, ImageDraw
    seiten = []
    for n in range(450):
        i = Image.new('L', (300, 420), 255); ImageDraw.Draw(i).text((130, 200), f'PDF {n + 1}', fill=0); seiten.append(i)
    seiten[0].save('/tmp/probe.pdf', save_all=True, append_images=seiten[1:])
    subprocess.run('adb push /tmp/probe.pdf /sdcard/Download/probe.pdf', shell=True); print(sh('content', 'call', '--uri', 'content://media', '--method', 'scan_volume', '--arg', 'external_primary')); time.sleep(4)
    tap('Wissen'); tap('Einstellungen'); shot('einstellungen')
    [swipe(W / 2, H * 0.7, W / 2, H * 0.4, 300) for _ in range(1 if has('PDF wählen', 1) else 3)]
    tap('PDF wählen', 4, last=False); shot('auswahl')
    def liste():
        sh('uiautomator', 'dump', '/sdcard/u.xml'); return re.findall(r'<node[^>]*>', sh('cat', '/sdcard/u.xml'))
    def finde(t): return [n for n in liste() if t in n]
    m = finde('"probe.pdf"')
    for t in ['Show roots', 'text="Downloads"', '"probe.pdf"']:
        if m: break
        k = finde(t); print('Auswahl', t, len(k))
        if t == '"probe.pdf"': m = k; break
        a, b = center(k[-1]); sh('input', 'tap', str(a), str(b)); time.sleep(3)
    shot('auswahl2'); print('PDF Auswahl', len(m))
    px, py = center(m[0]); sh('input', 'tap', str(px), str(py)); time.sleep(4)
    check('Buch verknüpft', has('Das Buch ist verknüpft')); shot('verknuepft'); sh('input', 'keyevent', 'BACK'); time.sleep(1)
    for _ in range(20):
        if 'Doppelboden' in texts(): break
        swipe(W / 2, H * 0.3, W / 2, H * 0.6, 400)
    tap('Doppelboden', last=False)
    for _ in range(25):
        if any(t.startswith('S. ') and 'öffnen' in t for t in texts()): break
        swipe(W / 2, H * 0.8, W / 2, H * 0.1, 150)
    shot('quellen'); tap('öffnen', 5, part=True, last=False); check('PDF offen', has('Stimmt nicht?')); shot('pdf'); print('PDF', texts())
    tap('Nächste Seite', 3); print('PDF', texts())
step('buch', buch)
crash = subprocess.run('adb logcat -d -b crash', shell=True, capture_output=True, text=True).stdout
check('kein Absturz', P not in crash)
if P in crash: print(crash[-6000:])
print(subprocess.run("adb logcat -d -s ChartCraft:*", shell=True, capture_output=True, text=True).stdout[-3000:])
sys.exit(not ok)
