"""Recount the original torches and the two parts installed from the empty berth."""
from pathlib import Path
from itertools import groupby
from collections import Counter
import json, gzip, sys

folder=Path(__file__).resolve().parent

def replay(n):
    with gzip.open(folder/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        log = [line.split()[2:] for line in f if line.strip()]
    def rows(key):
        return [r[1:] for r in log if r[0]==key]
    def runs(series, i):
        return [(value,next(items)[0]) for value,items in groupby(series,key=lambda e:e[i])]
    print('T'+n, 'errors',rows('FAIL')[:3])
    stock,way=rows('shop'),rows('way')
    assert len(stock)==len(way)>600
    assert all(int(a[0])==int(stock[0][0])+i and a[0]==b[0] for i,(a,b) in enumerate(zip(stock,way)))
    for name,field in [('bridge',3),('aboard',4),('ground',6),('HP',7)]:
        print(name,runs(way,field)[:10])
    assert all(t[2]=='2' and t[5:9]==['false','true','20.0','true'] for t in way)
    assert [v for v,t in runs(way,3)]==['0','-1','2']
    assert [v for v,t in runs(way,4)]==['true','false']
    assert all(t[3]=='2' for t in way if t[4]=='false')
    # Hand and five stations (torch / iron nugget / lantern / coal / stick / two parts).
    for r in stock:
        amounts=[list(map(int,e.split('/'))) for e in r[1:7] if e!='-']
        torches,iron,lamps,coal,sticks,presses,wheels=map(sum,zip(*amounts))
        assert lamps<=1 and (torches+lamps,iron+8*lamps,coal,sticks)==(7,32,3,3),r
        assert presses+int(r[7]=='true')==wheels+int(r[8]=='true')==1,r
    print('samples',len(stock),'stock transitions',runs(stock,2)[:10])
    assert [v for v,t in runs(stock,7)]==[v for v,t in runs(stock,8)]==['false','true']
    assert [v for v,t in runs(stock,9)]==['false','true'] and all(r[10]=='false' for r in stock)
    assert stock[-1][1:5]==['6/24/0/3/3/0/0','0/0/1/0/0/0/0','0/0/0/0/0/0/0','0/0/0/0/0/0/0']
    read=lambda path:json.loads((folder/path).read_text(encoding='utf-8'))
    delivery=read(f'shore{n}.json')
    stops=delivery['cabinet']
    assert delivery['crossing']==['minecraft:air']*24
    assert all(e['block']['Properties']['facing']=='west' for e in stops)
    assert [e['block']['Name'] for e in stops]==['minecraft:barrel']+['wayfarer:pattern_press','wayfarer:carousel']*2
    assert stops[1]['data']['Recipe']=='minecraft:lantern' and 'Recipe' not in stops[3]['data']
    assert all(not e['data']['Items'] for e in stops[1:])
    assert stops[0]['data']['Items']==[{'Slot':0,'id':'minecraft:lantern','Count':1}]
    state=read(f't{n}.json')
    hand=Counter()
    for e in state['player']:
        hand[e['id']]+=e['Count']
    assert hand==Counter({
        'wayfarer:link_rule':1,'minecraft:torch':6,'minecraft:iron_nugget':24,
        'minecraft:coal':3,'minecraft:stick':3})
    assert state['press']['contents']['Recipe']=='minecraft:torch' and state['post']['Name']=='minecraft:torch'
    assert len((folder/f'items{n}.txt').read_text().splitlines())==1
    original=folder.parents[1]/'workshop'/'crossing19'
    t77=json.loads((original/'t77.json').read_text(encoding='utf-8'))
    assert t77['bridge'] is None and state['bridge']['Length']==2
    assert t77['player']==[{'Slot':2,'id':'wayfarer:link_rule','Count':1},
                           {'Slot':4,'id':'minecraft:torch','Count':7}]
    old=json.loads((original/'shore77.json').read_text(encoding='utf-8'))
    assert all(not item['data']['Items'] for item in old['cabinet'])
    assert [item['block'] for item in old['cabinet']]==[item['block'] for item in stops[:3]]
    for data in [t77,state]:
        for key in ('bridge','time','pos','player'):
            data.pop(key)
        data['wheel']['contents'].pop('Clock')
        data['press']['contents'].pop('Time')
    assert t77==state and read(f'ship{n}.json')['mode']==0
    assert not rows('FAIL')
    print('Both parts installed, original torch spent once, first lamp in shore barrel')

if __name__=='__main__':
    for number in sys.argv[1:]:
        replay(number)
