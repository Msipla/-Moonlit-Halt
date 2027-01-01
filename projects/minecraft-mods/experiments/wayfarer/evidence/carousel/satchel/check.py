"""Run python check.py --decode from this checkout to check transfer and render traces."""
import csv, re, runpy
from itertools import groupby
from collections import Counter
from pathlib import Path

BASE=Path(__file__).resolve().parent
helpers=runpy.run_path(str(BASE.parent/'priority/check.py'))
contents,films=helpers['contents'],helpers['films']
BOOK='0.北堤潮记@2=1|'
BREAD='0.bread=1|'

def seq(rows,key):
    return [value for value,_ in groupby(r[key] for r in rows)]

def read(name,kind):
    return (BASE/f'{name}-{kind}.txt').read_text(encoding='utf-8')

def trace(name):
    actions=read(name,'actions').splitlines()
    log=read(name,'inputs').splitlines()
    assert actions==[s.split(' ',1)[1] for s in log if re.match(r'^\d+ \d+ ',s)]
    assert not any(' cmd ' in s for s in actions[next(i for i,s in enumerate(actions) if ' rec ' in s):])
    rays=[s for s in log if ' RAY ' in s]
    assert len(rays)==sum(s.endswith(' tap') for s in actions)
    assert all(s.endswith('SUCCESS') for s in rays)
    with (BASE/f'{name}.csv').open(encoding='utf-8') as f:
        rows=list(csv.DictReader(f))
    ticks=[int(r['world']) for r in rows]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    total=Counter({'北堤潮记@2':1,'bread':3,'iron_nugget':5,'link_rule':1,'paper':7})
    for r in rows:
        assert r['mode']=='survival' and float(r['hp'])==20
        assert r['job']=='IDLE' and r['feed']=='false' and r['port']=='0'
        assert sum((contents(r[k]) for k in ('tray','upper','bag','bin')),Counter())==total, r
        assert not (int(r['direction']) and int(r['motion']))
    disk=read(name,'disk')
    assert 'ground items in 3x3 chunks 0' in disk
    assert disk.count('北堤潮记')==disk.count('栈桥抄写员')==disk.count('Binding: 51')==1
    assert disk.count('望潮渡口，初一。')==disk.count('白桅靠岸后，借阅灯亮。')==1
    with (BASE/f'{name}-frames.csv').open(encoding='utf-8') as f:
        frames=list(csv.DictReader(f))
    assert all(r['publicPages']=='0' for r in frames)
    print(name,len(rows),'ticks',len(rays),'clicks')
    films(f'{name}-frames.csv',len(frames),[(name,0,len(frames)-1)],BASE)
    return rows,frames

def motion(frames,key):
    signs=[]
    for a,b in zip(frames,frames[1:]):
        delta=float(b[key])-float(a[key])
        if delta!=0:signs.append(1 if delta>0 else -1)
    return [s for s,_ in groupby(signs)]


def mail():
    rows,f=trace('mail')
    assert seq(rows,'linked')==seq(rows,'rest')==['false','true']
    assert seq(rows,'root')==['IDLE','OUT','IDLE','OUT','IDLE','BACK']
    assert seq(rows,'gate')==list(map(str,[*range(29),*range(27,-1,-1)]))
    assert seq(rows,'travel')==list(map(str,[*range(38),*range(36,25,-1)]))
    assert seq(rows,'tray')==['-',BOOK]
    assert seq(rows,'nearest')==['false','true','false']
    assert seq(rows,'round')==['false','true','false','true','false']
    assert seq(rows,'bin')==['0.paper=7|']
    assert all(r['tray']=='-' for r in rows if r['mark']!='letter')
    assert all(r['root']=='BACK' and r['motion']=='-1' for r in rows if r['tray']==BOOK)
    assert all(int(r['gate'])*int(r['travel'])==0 for r in rows)
    assert all(float(r['gate'])*float(r['travel'])==0 for r in f)
    assert motion(f,'travel')==motion(f,'gate')==[1,-1]
    assert seq(f,'cargo')==['-',BOOK.replace('@2','@0')]
    hits=[l for l in read('mail','inputs').splitlines() if ' RAY ' in l]
    assert 'x=36, y=72, z=57' in hits[-2] and 'x=37, y=72, z=57' in hits[-1]
    assert all('1 written_book' in h for h in hits[-2:])
    disk=read('mail','disk')
    assert 'Step: 24,' in disk and 'Motion: -1,' in disk and 'Job: "BACK"' in disk
    assert 'world 2368' in disk and disk.count('wayfarer:slide_stroke')==3
    assert 'Cargo:' in disk.splitlines()[0] and '北堤潮记' in disk.splitlines()[0]
    return rows[-1]


def transfer(rows):
    assert seq(rows,'tray')==[BOOK,'-',BREAD,'-']
    assert seq(rows,'bin')==['0.paper=7|','0.paper=7|1.bread=1|']
    assert seq(rows,'root')==['BACK','IDLE','OUT','IDLE','BACK','IDLE','OUT','SERVE','BACK','IDLE']
    assert seq(rows,'power')==['false','true','false','true','false']
    assert all(r['rest']==r['linked']=='true' and int(r['gate'])*int(r['travel'])==0 for r in rows)
    assert all(r['stop']=='false' for r in rows)
    back=next(i for i,r in enumerate(rows) if r['tray']=='-')
    assert rows[back]['root']=='IDLE' and rows[back]['gate']=='28'
    assert rows[back]['sneak']=='true' and rows[back]['mark']=='collect'
    pulse=[r for r in rows if r['mark']=='stack' and r['power']=='true']
    assert pulse and all(r['tray']==BREAD and r['root']=='BACK' and r['motion']=='-1' for r in pulse)
    assert any(r['tray']==BREAD and r['root']=='IDLE' and r['travel']=='0' for r in rows)
    drop=next(i for i,r in enumerate(rows) if 'bread' in r['bin'])
    assert rows[drop-1]['root']=='SERVE' and rows[drop-1]['travel']=='37'
    assert rows[drop]['tray']=='-' and rows[drop]['root']=='BACK' and rows[drop]['mark']=='resend'
    assert rows[-1]['travel']=='0' and rows[-1]['gate']=='28' and rows[-1]['root']=='IDLE'


def desk(previous):
    rows,f=trace('desk')
    for k in ('tray','upper','bag','bin','root','linked','motion','rest','gate'):
        assert rows[0][k]==previous[k], k
    assert seq(rows,'travel')==list(map(str,[*range(8,0,-1),*([*range(37),*range(37,0,-1)]*2),0]))
    assert seq(rows,'gate')==list(map(str,[*range(28),*([*range(28,0,-1),*range(28)]*2),28]))
    transfer(rows)
    assert motion(f,'travel')==[1,-1,1,-1]
    assert motion(f,'gate')==[1,-1,1,-1,1]
    assert all(float(r['gate'])*float(r['travel'])==0 for r in f)
    disk=read('desk','disk')
    assert 'Cargo:' not in disk and disk.count('Job: "IDLE"')==2
    assert 'path wayfarer:slide_stroke minecraft:air minecraft:air' in disk
    assert 'id: "minecraft:bread", Count: 1b' in disk.splitlines()[2]
    tag=read('mail','disk').split('tag: ',1)[1].split('}, Step:',1)[0]
    assert tag in next(x for x in disk.splitlines() if x.startswith('body '))



def pair(name):
    rows,frames=trace(name)
    hits=[l for l in read(name,'inputs').splitlines() if ' RAY ' in l]
    assert len(hits)==9
    assert hits[4].split(' ',1)[1]==hits[7].split(' ',1)[1]
    assert 'x=37, y=72, z=57' in hits[4] and '1 written_book' in hits[4]
    assert 'x=37, y=74, z=57' in hits[5] and '0 air' in hits[5]
    assert seq(rows,'root')==['IDLE','OUT','SERVE','BACK','IDLE','OUT','IDLE','BACK','IDLE']
    assert seq(rows,'tray')==['-',BOOK,'-']
    assert seq(rows,'upper')==['-',BREAD,'-']
    assert seq(rows,'bin')==['0.paper=7|']
    assert seq(rows,'linked')==['false','true']
    assert seq(rows,'rest')==seq(rows,'power')==seq(rows,'stop')==['false']
    for field,n in [('gate',28),('travel',37)]:
        assert seq(rows,field)==list(map(str,[*([*range(n),*range(n,0,-1)]*2),0]))
        assert motion(frames,field)==[1,-1,1,-1]
    busy=[r for r in rows if r['mark']=='busy']
    assert busy and all(r['root']=='SERVE' and r['tray']=='-' and r['upper']==BREAD and
                        '北堤潮记@2=1' in r['bag'] and r['travel']=='37' for r in busy)
    accepted=[r for r in rows if r['tray']==BOOK]
    assert accepted and all(r['upper']=='-' and r['mark']=='accepted' for r in accepted)
    assert accepted[0]['root']=='BACK' and accepted[-1]['root']=='IDLE'
    assert rows[-1]['bag']==rows[0]['bag']
    assert any(r['tray']=='-' and r['mark']=='accepted' and r['sneak']=='true' for r in rows)
    disk=read(name,'disk')
    assert 'Cargo:' not in disk and disk.count('Job: "IDLE"')==2
    assert 'path minecraft:air minecraft:air minecraft:air' in disk
    return rows,frames


if __name__=="__main__":
    desk(mail())
    pair("pair")
