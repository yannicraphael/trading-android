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
tap('Doppeltop'); shot('hell'); tap('Zurück'); tap('Fortschritt'); check('leerer Lernstand', has('Noch kein Lernstand'))
tap('Erstes Quiz starten'); check('Quiz läuft', has('Frage 1 / 10')); check('Leiste ausgeblendet', 'Simulator' not in texts()); shot('unten')
answer(); shot('leer')
if 'Weiter' in texts(): tap('Weiter')
check('Frage 2', has('Frage 2 / 10')); vorher=current()['id']; reihen=[t for t in texts()]
kill(); start()
if not has('Frage 2 / 10'): tap('Quiz')
check('Weiterführen nach App-Ende', has('Frage 2 / 10') and current()['id']==vorher); check('gleiche Reihenfolge', [t for t in texts()]==reihen)
answer()
tap('Weiter')
sh('cmd','uimode','night','yes'); time.sleep(3); shot('dunkel')
sh('settings','put','system','accelerometer_rotation','0'); sh('settings','put','system','user_rotation','1'); time.sleep(4); shot('quer'); sh('settings','put','system','user_rotation','0'); time.sleep(4)
for i in range(8):
    answer(); 
    if i==3: shot('fehler')
    tap('Weiter')
check('Ergebnis', has(f'{10-fehler} / 10') and has('Fehler wiederholen')==(fehler>0)); shot('gross')
tap('Fertig'); check('Start wieder da', has('Quiz starten')); tap('Fortschritt'); check('Lernstand gefüllt', has('Noch offen'))
tap('Quiz'); tap('Fibonacci'); tap('Quiz starten'); check('nur Fibonacci', current()['topic']=='FIBONACCI')
answer(False); check('falsch mit Begründung', has('Nicht richtig')); scroll(); check('Warum nicht', has('Warum nicht'))
if 'Regelkarte öffnen' not in texts(): scroll()
tap('Regelkarte öffnen'); check('Regelkarte', has('Worum geht es?') or has('Checkliste')); sh('input','keyevent','BACK'); time.sleep(2); check('zurück im Quiz', has('Frage 1 / 10'))
tap('Weiter')
sh('settings','put','system','font_scale','2.0'); time.sleep(4); start(); shot('schrift'); sh('input','keyevent','BACK'); time.sleep(2); check('Nachfrage', has('Quiz beenden?')); tap('Quiz beenden'); check('beendet', has('Quiz starten'))
sh('settings','put','system','font_scale','1.0'); time.sleep(2)
crash = adb('logcat -d -b crash'); check('kein Absturz', P not in crash)
if P in crash: print(crash[-4000:])
sys.exit(not ok)
