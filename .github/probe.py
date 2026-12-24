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
D='/sdcard/Download/'
install('v3'); start()
tap('Weiterlernen'); tap('Als verstanden markieren'); tap('Zurück'); check('1 Karte verstanden', has('1 von 24 verstanden'))
tap('Fortschritt'); check('noch keine Sicherung', has('Noch keine Sicherung')); shot('hell')
tap('Sicherung erstellen'); shot('unten'); sh('input','keyevent','BACK'); time.sleep(2)
if P not in anydump(): sh('input','keyevent','BACK'); time.sleep(2)
check('Abbruch ohne Meldung', has('Noch keine Sicherung') and not has('nicht geklappt'))
tap('Sicherung erstellen'); node('Show roots'); node('Downloads?'); check('Speichern', node('SAVE|Save'))
check('Gesichert', has('Gesichert.') and has('Letzte Sicherung: ')); shot('leer')
name = adb('shell ls '+D).split()[0]; print('DATEI', name, adb(f'shell cat {D}{name}'))
check('Dateiname', re.fullmatch(r'chartcraft-sicherung-\d{4}-\d\d-\d\d\.json', name))
print(adb('uninstall '+P)); install('v3'); start(); check('Neuinstallation leer', has('0 von 24 verstanden'))
adb(f'pull {D}{name} /tmp/s.json'); t=open('/tmp/s.json').read()
open('/tmp/defekt.json','w').write(t[:-20]); open('/tmp/neuer.json','w').write(t.replace('"formatVersion":1','"formatVersion":9'))
for f in ('defekt','neuer'): adb(f'push /tmp/{f}.json {D}{f}.json')
tap('Fortschritt'); tap('Kurz-Referenz')
pick('defekt.json'); check('defekte Datei gemeldet', has('beschädigt oder keine Sicherung')); shot('fehler')
pick('neuer.json'); check('neuere Version gemeldet', has('aus einer neueren Version'))
pick(name); check('Vorschau', has('1 Karte, davon 1 neu')); shot('dunkel')
tap('Abbrechen'); tap('Theorie'); check('Abbrechen ändert nichts', has('0 von 24 verstanden')); tap('Fortschritt')
pick(name); tap('Einspielen'); check('eingespielt', has('Die Sicherung ist eingespielt')); check('Datum bleibt Geräte-Einstellung', has('Noch keine Sicherung'))
tap('Theorie'); check('Lernstand zurück', has('1 von 24 verstanden')); tap('Fortschritt')
pick(name); check('doppelter Import', has('schon vorhanden'))
sh('cmd','uimode','night','yes'); sh('settings','put','system','font_scale','2.0'); time.sleep(4); start(); shot('gross')
sh('settings','put','system','font_scale','1.0'); time.sleep(2)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
