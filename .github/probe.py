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
def start(): sh('am', 'start', '-W', '-S', '-n', f'{P}/ch.privat.chartcraft.ProbeActivity'); time.sleep(4)
def desc(d):
    m = [n for n in re.findall(r'<node[^>]*>', dump()) if f'content-desc="{d}"' in n][-1]
    a, b, c, e = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m).groups())
    sh('input', 'tap', str((a + c) // 2), str((b + e) // 2)); time.sleep(2)
start(); shot('hell')
x = dump()
for d in ('plus 2.4\u00a0%', 'minus 0.8\u00a0%', 'kein Wert'): check('Vorlesetext ' + d, f'content-desc="{d}"' in x)
tap('Trend'); check('Checkliste antippen', 'Gewählt 1' in texts())
desc('Stop-Loss erhöhen'); check('Schrittknopf', '99.90' in texts())
tap('99.90'); sh('input', 'keyevent', 'MOVE_END'); sh('input', 'text', 'x'); time.sleep(2); check('Fehler am Feld', 'Bitte einen Kurs eingeben.' in texts())
sh('input', 'keyevent', 'BACK'); time.sleep(2); tap('Technische Details anzeigen'); check('Details aufgeklappt', 'IOException: cards.json' in texts())
sh('cmd', 'uimode', 'night', 'yes'); time.sleep(2); start(); shot('dunkel')
sh('settings', 'put', 'system', 'font_scale', '2.0'); time.sleep(3); start(); shot('gross')
crash = subprocess.run('adb logcat -d -b crash', shell=True, capture_output=True, text=True).stdout
check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
