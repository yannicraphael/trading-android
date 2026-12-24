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
    tap('Weitere Optionen'); tap('Sicherung einspielen')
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
# Vorgängerversion mit gespeicherter Übung, dann Update
install('v1'); start(); time.sleep(10); tap('Weiterlernen'); tap('Als verstanden markieren'); tap('Zurück')
tap('Simulator'); tap('Neue Übung'); tap('Long'); tap('Long eröffnen'); many(5)
install('v3'); start(); check('Update behält Verstanden', has('1 von 8 verstanden'))
tap('Simulator'); check('Update behält Übung', has('Angefangen, Kerze 65 von 140'))
# Schrift 200 %
font('2.0'); tap('Simulator'); shot('hell'); tap('Übung weiterführen'); check('200 % Kerze', has('Nächste Kerze')); shot('gross')
if has('Zur nächsten Eröffnung schliessen'): tap('Zur nächsten Eröffnung schliessen')
check('200 % Long', has('Long')); tap('Short'); check('200 % Knopf', has('Short eröffnen')); shot('schrift'); find('Gegenszenario: Ich weiss, wann ich falsch liege'); tap('Abbrechen')
tap('Zeichnen'); shot('unten'); find('Fibonacci-Projektion'); tap('Fibonacci-Projektion'); chart_tap(.2,.6); shot('leer'); tap('Abbrechen')
rot(True); shot('quer'); check('200 % quer', has('Nächste Kerze')); rot(False)
font('1.0'); tap('Simulator'); tap('Übung weiterführen')
tap('Zeichnen'); tap('Fibonacci-Retracement'); chart_tap(.55,.6); chart_tap(.8,.1); tap('Zeichnen'); tap('Fibonacci-Projektion'); chart_tap(.1,.8); chart_tap(.4,.4); chart_tap(.55,.6)
sh('cmd','uimode','night','yes'); time.sleep(3); shot('dunkel'); rot(True); tap('Zeichnen'); check('quer Werkzeuge', has('Trendlinie')); back(); rot(False)
finish(); tap('Auswertung ansehen'); tap('Meine Zeichnungen'); shot('fehler'); check('Regelkarte erreichbar', find('Regelkarte: Trendstruktur')); tap('Regelkarte: Trendstruktur'); check('Karte offen', has('Lektion')); back(); check('zurück zur Auswertung', has('Übung wiederholen'))
tap('Übung wiederholen'); check('Wiederholung', pos()==60); finish(); tap('Auswertung ansehen'); check('zählt nicht', has('Wiederholung: ')); tap('Fertig'); check('Liste', has('Wiederholt'))
sh('cmd','uimode','night','no'); time.sleep(3)
# Sicherung, Neuinstallation, Einspielen
tap('Fortschritt'); find('Sicherung erstellen'); summe=[t for t in texts() if t.endswith('\u00a0R')]; print(summe, texts())
tap('Sicherung erstellen'); node('Show roots'); node('Downloads?'); check('Speichern', node('SAVE|Save')); check('Gesichert', has('Gesichert.'))
name=adb('shell ls '+D).split()[0]; adb('uninstall '+P); install('v3'); start(); check('leer', has('0 von 8 verstanden'))
tap('Fortschritt'); pick(name); print(texts()); check('Vorschau', has('Einspielen')); tap('Einspielen'); check('eingespielt', find('Die Sicherung ist eingespielt.'))
swipe(False); find('Letzte Sicherung',1); check('Summe gleich', [t for t in texts() if t.endswith('\u00a0R')]==summe); shot('rueck')
tap('Simulator'); check('Übung wieder da', has('Wiederholt')); tap('Theorie'); check('Verstanden wieder da', has('1 von 8 verstanden'))
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
