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
    x = dump(); m = [n for n in re.findall(r'<node[^>]*>', x) if f'text="{label}"' in n or f'content-desc="{label}"' in n][i]
    a, b, c, d = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m).groups())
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
install('v1'); start(); tap('Weiterlernen'); tap('Als verstanden markieren'); tap('Zurück')
install('v3'); start(); check('Update behält Fortschritt', has('1 von 8 verstanden'))
tap('Simulator'); check('Liste', has('Übung 01') and has('Noch offen')); shot('hell')
tap('Neue Übung'); check('Start mit 60', pos()==60); check('Leiste ausgeblendet', 'Theorie' not in texts())
tap('Nächste Kerze'); check('eine Kerze pro Tipp', pos()==61)
tap('Long'); check('Vorschlag 1:2', has('1:2.0')); shot('unten')
a,b,c,d=box(r'class="android.widget.EditText"', 0); sh('input','tap',str((a+c)//2),str((b+d)//2)); time.sleep(1)
sh('input','keyevent','MOVE_END'); sh('input','text','xx'); time.sleep(2); check('Fehler am Feld', has('Bitte gib einen Kurs ein.')); shot('leer')
sh('input','keyevent','DEL'); sh('input','keyevent','DEL'); sh('input','keyevent','BACK'); time.sleep(2)
check('Fehler weg', not has('Bitte gib einen Kurs ein.'))
for l in ('Trend: ','Volumen: ','Fibonacci: ','Gegenszenario: '):
    t=[x for x in texts() if x.startswith(l)]
    if not t: scroll(); t=[x for x in texts() if x.startswith(l)]
    tap(t[0])
check('4 von 5', has('4 / 5')); tap('Long eröffnen'); check('Auftrag wartet', has('wartet auf die nächste Eröffnung'))
tap('Nächste Kerze'); check('Trade offen', has('Einstieg') and has('Zur nächsten Eröffnung schliessen'))
tap('Zeichnen'); check('Werkzeuge', has('Fibonacci-Projektion')); shot('schrift')
tap('Fibonacci-Retracement'); check('Hinweis', has('Anfang der Bewegung')); chart_tap(.55,.6); check('zweiter Punkt', has('Ende der Bewegung')); chart_tap(.8,.1)
check('Zeichnung fertig', has('Zeichnen')); shot('gross')
n=pos(); kill(); start(); tap('Simulator'); check('Stand nach App-Ende', has(f'Angefangen, Kerze {n} von 140'))
sh('cmd','uimode','night','yes'); time.sleep(3)
tap('Übung weiterführen'); check('gleiche Kerze', pos()==n); check('Trade noch da', has('Einstieg') or has('erreicht')); shot('dunkel')
sh('settings','put','system','accelerometer_rotation','0'); sh('settings','put','system','user_rotation','1'); time.sleep(4); shot('quer'); check('Rotation', pos()==n); sh('settings','put','system','user_rotation','0'); time.sleep(4)
sh('cmd','uimode','night','no'); time.sleep(3)
many(10); check('zehn Tipps', pos()==n+10); print('POS', n, pos())
while pos() and pos()<140 and has('Nächste Kerze'): many(min(20,140-pos()))
check('Ende', has('Auswertung ansehen')); tap('Auswertung ansehen'); check('Auswertung', has('Deine Trades') or has('Ergebnis')); shot('fehler')
scroll(); scroll(); print(texts()); check('Urteil', has('Plan')); shot('rueck')
tap('Fertig'); check('erledigt', has('Erledigt')); tap('Fortschritt'); scroll(); print(texts()); check('Fortschritt', has('1 Trade'))
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
