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
def tap(label):
    x = dump(); m = [n for n in re.findall(r'<node[^>]*>', x) if f'text="{label}"' in n][-1]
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
TXT = dict(Theorie='Regelkarten', Quiz='Muster und', Simulator='Kerze für Kerze', Fortschritt='Lernstand')
on = lambda tab: any(TXT[tab] in t for t in texts())
start(); check('startet mit Theorie', on('Theorie')); shot('hell')
for t in ('Quiz', 'Simulator', 'Fortschritt'):
    tap(t); check('Tab ' + t, on(t))
check('Version sichtbar', any(t.startswith('Version 0.1.') for t in texts()))
sh('cmd', 'uimode', 'night', 'yes'); time.sleep(3); check('Tab bleibt beim Wechsel in Dark Mode', on('Fortschritt')); shot('dunkel')
sh('settings', 'put', 'system', 'accelerometer_rotation', '0'); sh('settings', 'put', 'system', 'user_rotation', '1'); time.sleep(4)
check('Tab bleibt nach Rotation', on('Fortschritt')); shot('quer')
sh('settings', 'put', 'system', 'user_rotation', '0'); time.sleep(4)
sh('input', 'keyevent', 'HOME'); time.sleep(2); time.sleep(3); alt = sh('pidof', P).strip(); sh('run-as', P, 'kill', '-9', alt); time.sleep(3)
check('Prozess beendet', not sh('pidof', P).strip()); start(); check('Tab bleibt nach Prozessende', on('Fortschritt'))
sh('input', 'keyevent', 'BACK'); time.sleep(3); check('Zurück führt zu Theorie', on('Theorie'))
sh('input', 'keyevent', 'BACK'); time.sleep(3)
f = sh('dumpsys', 'activity', 'activities'); check('Zurück verlässt die App', not re.search(r'topResumedActivity=.*' + re.escape(P), f))
sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(3); start(); tap_ok = on('Theorie'); check('Schriftgrösse 200 %', tap_ok); shot('gross')
crash = subprocess.run('adb logcat -d -b crash', shell=True, capture_output=True, text=True).stdout
check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
