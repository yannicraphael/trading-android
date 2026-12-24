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
start(); check('Vorgängerversion läuft', has('8 Karten')); install('v2'); start()
check('Update von der Version ohne Datenbank', has('0 von 8 verstanden')); shot('hell')
tap('Weiterlernen'); check('Weiterlernen öffnet erste Karte', has('Doppeltop') and has('Als verstanden markieren')); shot('unten')
tap('Als verstanden markieren'); check('Knopf wechselt', has('Verstanden, zurücknehmen')); shot('leer')
tap('Zurück'); check('Zähler 1 von 8', has('1 von 8 verstanden')); check('Häkchen vorgelesen', desc('Verstanden'))
tap('Weiterlernen'); check('nächste Karte', has('Doppelboden')); tap('Als verstanden markieren'); tap('Verstanden, zurücknehmen'); tap('Zurück'); check('Zurücknehmen', has('1 von 8 verstanden'))
kill(); start(); check('Fortschritt nach Neustart', has('1 von 8 verstanden'))
install('v3'); start(); check('Fortschritt nach Update', has('1 von 8 verstanden'))
tap('Fortschritt'); tap('Kurz-Referenz'); swipe(); swipe()
sh('input','keyevent','BACK'); time.sleep(2)
sh('cmd','uimode','night','yes'); time.sleep(3); shot('dunkel')
sh('settings','put','system','accelerometer_rotation','0'); sh('settings','put','system','user_rotation','1'); time.sleep(4); tap('Weiterlernen'); shot('quer'); sh('input','keyevent','BACK'); time.sleep(2)
sh('settings','put','system','user_rotation','0'); time.sleep(4)
sh('settings','put','system','font_scale','2.0'); time.sleep(4); start(); tap('Weiterlernen'); check('200 % Knopf', has('Als verstanden markieren')); shot('gross')
sh('input','keyevent','BACK'); time.sleep(2); sh('settings','put','system','font_scale','1.0'); time.sleep(3)
kill(); print(sh('run-as',P,'ls','-la','databases'))
subprocess.run(['adb','shell',f'run-as {P} sh -c "rm -f databases/user.db-wal databases/user.db-shm; dd if=/dev/urandom of=databases/user.db bs=4096 count=4"'])
vor = sh('run-as',P,'md5sum','databases/user.db'); start()
check('defekte Datenbank: Meldung und Karten', has('Dein Fortschritt konnte nicht gelesen werden') and has('8 Karten')); shot('fehler')
tap('Doppeltop'); check('Detail trotz defekter Datenbank', has('Worum geht es?'))
check('defekte Datei nicht gelöscht', vor and vor == sh('run-as',P,'md5sum','databases/user.db'))
crash = subprocess.run('adb logcat -d -b crash', shell=True, capture_output=True, text=True).stdout
check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
