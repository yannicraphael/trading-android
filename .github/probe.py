import re, subprocess, time, sys
P = 'ch.privat.chartcraft.debug'
def sh(*a): return subprocess.run(['adb', 'shell', *a], capture_output=True, text=True).stdout
def dump():
    for _ in range(8):
        sh('uiautomator', 'dump', '/sdcard/u.xml'); x = sh('cat', '/sdcard/u.xml')
        if P in x: return x
        time.sleep(2)
    return x
def texts(): return [t for t in re.findall(r' text="([^"]+)"', dump())]
def tap(label, i=-1):
    for _ in range(5):
        m = [n for n in re.findall(r'<node[^>]*>', dump()) if f'text="{label}"' in n or f'content-desc="{label}"' in n]
        if m: break
        time.sleep(2)
    else:
        print('NICHT GEFUNDEN', label, texts(), flush=True); shot('rueck')
    a, b, c, d = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m[i]).groups())
    sh('input', 'tap', str((a + c) // 2), str((b + d) // 2)); time.sleep(2)
def shot(name):
    subprocess.run(f'adb exec-out screencap -p > /tmp/{name}.png ', shell=True)
    from PIL import Image
    i = Image.open(f'/tmp/{name}.png').convert('RGB'); i.thumbnail((800, 800)); i.save(f'/tmp/{name}.jpg', quality=75)
    d = subprocess.run(['base64', '-w0', f'/tmp/{name}.jpg'], capture_output=True, text=True).stdout
    print(f'SHOT {name} {d}', flush=True)
ok = True
def check(name, cond):
    global ok; ok &= bool(cond); print('CHECK', 'OK  ' if cond else 'FAIL', name, flush=True)
def start(): sh('am', 'start', '-W', '-n', f'{P}/ch.privat.chartcraft.MainActivity'); time.sleep(4)

has = lambda s: any(s in t for t in texts())
def swipe(up=True): sh('input','swipe','500','1500' if up else '800','500','600' if up else '1900','300'); time.sleep(2)

back = lambda: (sh('input','keyevent','BACK'), time.sleep(2))
desc = lambda s: f'content-desc="{s}"' in dump()


def install(v): print(subprocess.run(f'adb install -r /tmp/{v}.apk',shell=True,capture_output=True,text=True).stdout.strip())
desc = lambda s: f'content-desc="{s}"' in dump()
def kill(): sh('input','keyevent','HOME'); time.sleep(3); sh('run-as',P,'kill','-9',sh('pidof',P).strip()); time.sleep(2)

def anydump():
    sh('uiautomator','dump','/sdcard/u.xml'); return sh('cat','/sdcard/u.xml')
def node(pattern):
    """Tippt im Dateidialog auf den ersten Treffer (Text, Beschreibung)."""
    for _ in range(6):
        for n in re.findall(r'<node[^>]*>', anydump()):
            if re.search(r'(text|content-desc)="(%s)"' % pattern, n):
                a,b,c,d = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups())
                sh('input','tap',str((a+c)//2),str((b+d)//2)); time.sleep(3); return True
        time.sleep(2)
    print('NICHT GEFUNDEN', pattern, re.findall(r'(?:text|content-desc)="([^"]+)"', anydump())[:40], flush=True); return False
def pick(name):
    find('Sicherung einspielen'); tap('Sicherung einspielen')
    if name not in anydump(): node('Show roots'); node('Downloads?')
    return node(re.escape(name))
adb = lambda c: subprocess.run('adb '+c, shell=True, capture_output=True, text=True).stdout.strip()


def box(pattern, i=-1):
    m=[n for n in re.findall(r'<node[^>]*>', dump()) if re.search(pattern, n)][i]
    return list(map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m).groups()))
def pos():
    t=[x for x in texts() if x.startswith('Kerze ')]; return int(re.search(r'(\d+) /', t[0]).group(1)) if t else None
def scroll(): sh('input','swipe','500','1700','500','900','300'); time.sleep(1.5)
def chart_tap(fx, fy):
    a,b,c,d=box(r'content-desc="Chart mit'); sh('input','tap',str(int(a+(c-a)*fx)),str(int(b+(d-b)*fy))); time.sleep(2)
def many(n):
    a,b,c,d=box(r'text="Nächste Kerze"'); x,y=(a+c)//2,(b+d)//2
    sh(f'for i in $(seq {n}); do input tap {x} {y}; sleep 0.25; done'); time.sleep(2)

D='/sdcard/Download/'
font=lambda v: (sh('settings','put','system','font_scale',v), time.sleep(4), start())
def rot(on): sh('settings','put','system','accelerometer_rotation','0'); sh('settings','put','system','user_rotation','1' if on else '0'); time.sleep(4)
def find(l, n=8):
    for _ in range(n):
        if has(l): return True
        scroll()
    return has(l)
def finish():
    while pos() and pos()<140 and has('Nächste Kerze'): many(min(20,140-pos()))

def top():
    for _ in range(7): sh('input','swipe','500','700','500','2000','150'); time.sleep(0.4)
    time.sleep(1)
def wait(s, n=15):
    for _ in range(n):
        if has(s): return True
        time.sleep(3)
    print(texts()[:30]); return False
def typ(label, t):
    tap(label); sh('input','text',t); time.sleep(1); back()
install('v1'); start(); time.sleep(10); tap('Simulator'); tap('Neue Übung'); tap('Long'); tap('Long eröffnen'); many(3); tap('Übung verlassen, der Stand ist gespeichert')
tap('Fortschritt'); sh('input','keyevent','HOME'); time.sleep(3)
install('v3'); start(); check('Update startet mit dem Buch', wait('1. Trend und Volumen')); shot('hell')
typ('Im Buch suchen','nackenlinie'); check('Suche', has('Doppeltop') and not has('1. Trend')); tap('Doppeltop'); check('Kapitel', has('2.1 Doppeltop')); shot('unten')
check('Fragen am Kapitelende', find('Frage 1 / ', 25)); scroll(); shot('leer')
tap('Zurück'); tap('Suche löschen'); check('Suche geleert', has('1. Trend und Volumen'))
tap('Simulator'); check('Update behält Übung', find('Angefangen', 14)); tap('Übung weiterführen'); check('alter Trade offen', has('Einstieg')); many(1); shot('dunkel')
if has('Zur nächsten Eröffnung schliessen'): tap('Zur nächsten Eröffnung schliessen')
check('Ergebnis in Franken', wait('CHF',2)); tap('Short'); time.sleep(1); shot('schrift'); tap('Abbrechen'); tap('Übung verlassen, der Stand ist gespeichert')
tap('Demokonto'); check('Live-Kurs', wait('Stand ') and has('Powered by CoinGecko')); time.sleep(4); print(texts()); shot('gross')
check('Chart da', 'content-desc="Chart mit' in dump())
check('Trade aus Simulator', find('Abgeschlossene Trades')); check('Konto zählt', has('Simulator')); top()
find('Long',4); tap('Long'); time.sleep(2); print(texts()); shot('fehler'); tap('Long eröffnen'); time.sleep(4); top(); check('Position eröffnet', has('Die Position ist eröffnet')); find('Zum aktuellen Kurs schliessen'); shot('quer')
kill(); start(); tap('Demokonto'); check('Position überlebt', find('Zum aktuellen Kurs schliessen')); tap('Zum aktuellen Kurs schliessen'); time.sleep(4); top(); check('Position geschlossen', has('Die Position ist geschlossen'))
tap('Einstellungen'); typ('API-Schlüssel von Bitpanda Fusion','falsch'); tap('Prüfen und speichern'); time.sleep(6); print([t for t in texts() if 'Schlüssel' in t or 'Kurs' in t]); check('falscher Schlüssel abgelehnt', has('abgelehnt')); shot('rueck')
find('Sicherung erstellen'); tap('Sicherung erstellen'); node('Show roots'); node('Downloads?'); check('Speichern', node('SAVE|Save')); check('Gesichert', wait('Gesichert.',3))
name=[f for f in adb('shell ls '+D).split() if 'chartcraft' in f][0]; t=adb(f'shell cat {D}{name}'); print('DATEI', t); check('Schlüssel nicht in Sicherung','falsch' not in t)
print(adb('uninstall '+P)); install('v3'); start(); tap('Demokonto'); tap('Einstellungen'); pick(name); check('Vorschau', has('Trades im Demokonto')); tap('Einspielen'); check('eingespielt', wait('Die Sicherung ist eingespielt',3)); top(); tap('Zurück'); check('Trades zurück', find('Abgeschlossene Trades') and find('Live'))
sh('svc','wifi','disable'); sh('svc','data','disable'); time.sleep(3); kill(); start(); tap('Demokonto'); check('ohne Internet: Meldung', wait('Keine Verbindung')); print(texts()[:12])
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
print(adb('logcat -d -s ChartCraft')[-2500:])
sys.exit(not ok)
