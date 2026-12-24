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

import json
QS=json.load(open('app/src/main/assets/content/questions.json'))['questions']
fehler=0
def candidates():
    """Mehrere Fragen haben denselben Wortlaut, darum zählen auch die sichtbaren Antworten."""
    t=texts(); c=[q for q in QS if q['prompt'] in t]
    return [q for q in c if all(x['label'] in t for x in q['choices'])] or c
def current(): return (candidates() or [None])[0]
def scroll(): sh('input','swipe','500','1700','500','900','300'); time.sleep(1.5)
def label(q, right): return [c['label'] for c in q['choices'] if (c['id']==q['correctId'])==right][0]
def answer(right=True):
    """Antwortet und vergleicht das Urteil der App mit der richtigen Antwort aus den Seed-Daten."""
    global fehler
    c=candidates(); l=label(c[0], right)
    if l not in texts(): scroll()
    tap(l); t=texts(); falsch='Nicht richtig' in t; fehler+=falsch
    if len(c)==1: check(f"Urteil {c[0]['id']}", falsch!=right)
    elif falsch: check(f'Urteil bei gleichem Wortlaut ({l})', any('Richtig: '+label(q, True) in t for q in c if label(q, True)!=l))
    else: check(f'Urteil bei gleichem Wortlaut ({l})', 'Richtig' in t and any(label(q, True)==l for q in c))
install('v1'); start(); tap('Weiterlernen'); tap('Als verstanden markieren'); tap('Zurück')
install('v3'); start(); check('Update behält Fortschritt', has('1 von 8 verstanden'))
tap('Doppeltop'); check('Lektion ist Standard', has('Idee')); shot('hell')
def weiter(name, n, stop=None):
    for k in range(n):
        scroll()
        if stop and has(stop): break
    shot(name)
weiter('unten', 3, 'Beim Rücklauf'); check('Tabelle', has('Beim Rücklauf'))
weiter('leer', 12, 'Quellen'); check('Buchseiten', has('Salomon') and has('164'))
tap('Kurzfassung'); check('Kurzfassung', has('Worum geht es?') or has('Checkliste')); tap('Lektion'); tap('Zurück')
tap('Fibonacci'); check('neue Karten', has('Expansion')); tap('Expansion'); shot('dunkel')
sh('settings','put','system','font_scale','2.0'); time.sleep(4); shot('gross'); weiter('schrift', 6); sh('settings','put','system','font_scale','1.0'); time.sleep(3)
sh('cmd','uimode','night','yes'); time.sleep(3); weiter('fehler', 2)
sh('settings','put','system','accelerometer_rotation','0'); sh('settings','put','system','user_rotation','1'); time.sleep(4); shot('quer'); sh('settings','put','system','user_rotation','0'); time.sleep(3)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
