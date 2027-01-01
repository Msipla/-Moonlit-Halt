"""Trace the jetty walk, the blind drives, the dimmed lamps and cabinet access."""
import gzip, json, sys
from itertools import groupby
from pathlib import Path

root=Path(__file__).resolve().parent

def replay(n):
    with gzip.open(root/f't{n}.txt.gz','rt',encoding='utf-8') as file:
        events=[line.split()[2:] for line in file if line.strip()]
    data=lambda key:[a[1:] for a in events if a[0]==key]
    room=json.loads((root/f'room{n}.json').read_text(encoding='utf-8'))
    walk=data('walk')
    print('Problems',data('FAIL'))
    assert room['mode']==0 and not room['changes'] and room['stairs']==27
    assert int(data('shore')[0][0])==room['cells']
    assert int(data('ready')[0][2])==room['air']+room['stairs']
    assert len(walk)>1200 and not data('FAIL')
    if n=='97':
        assert data('steps')[0][0]=='27' and data('shore')[0][2:]==['direct','1704']
        assert [r[1:] for r in data('build')]==[
            ['place','template','wayfarer:whale_window','46','57','-91','1'],
            ['place','template','wayfarer:whale_steps','14','57','-91','1'],
            ['place','template','wayfarer:whale_window','14','57','-91','1']]
        control=data('control')
        assert [r[0] for r in control]==[w[0] for w in walk]
        assert all(r[1:]==['74','24','27'] for r in control)
        saved=json.loads((root/'water97.json').read_text())
        assert saved['staged']=={'room':{'minecraft:air':480},'waterlogged':{'false':27},'changes':{}}
        assert saved['direct']['waterlogged']=={'true':24,'false':3}
        assert saved['direct']['room']=={'minecraft:air':430,'minecraft:water':50}
        assert sum(saved['direct']['changes'].values())==70
        print('direct water',control[0],control[-1])
    assert [int(r[0]) for r in walk]==list(range(int(walk[0][0]),room['time']))
    assert all(r[5:9]==['20.0','false','300','0'] and r[14]=='true' for r in walk)
    assert all('3' not in r[9] for r in walk)
    route=[a[1] for a in data('arrive')]
    required=['hall','jetty','stairs','gallery','rise','deck','jetty2','home']
    assert [a for a in route if a in required]==required
    assert float(walk[0][3])==float(walk[-1][3])==70
    assert min(float(r[3]) for r in walk)==60 and room['feet'][1]==70
    clicks=[r[1:4] for r in data('RMB')]
    actions=[['26,','62,','-69']]*3+[['26,','60,','-69']]
    if n=='98':
        actions=actions[:2]+[actions[3],['-28669943,','121,','12290064'],['12,','70,','-103']]
        crossing(walk,data)
    elif n=='94':
        actions=actions[:2]
    elif n!='91':
        actions.append(['18,','60,','-72'])
    assert clicks==actions
    menu=[k for k,g in groupby(r[13] for r in walk)]
    opens={'94':0,'98':3}.get(n,1)
    assert menu==['false']+['true','false']*opens
    assert all(r[9:11]==['1111111','0111110'] for r in walk[-300:])
    assert len(room['circuit'])==14
    for x,y,properties in room['circuit']:
        assert properties['facing']=='north'
        if y==62:
            assert properties['stage']=='1'
        elif x in (20,26):
            assert properties['light']=='0'
        else:
            assert properties['folded']=='true'
    settled=[(k,next(g)[0]) for k,g in groupby(
        (r for r in walk if r[9] in ('0000000','1111111')),key=lambda r:r[9])]
    if n!='91':
        required=['1111111','0000000','1111111']
        if n not in ('94','98'):
            required.insert(0,'0000000')
        assert [k for k,t in settled]==required
        dawn(data('dawn'),walk,n)
    closed=next(i for i,r in enumerate(walk) if r[9]=='0000000')
    before=walk[closed+20]
    assert before[9:11]==['0000000','2000002']
    assert all(int(before[i])>int(walk[-1][i]) for i in (11,12))
    items=(root/f'items{n}.txt').read_text(encoding='utf-8').splitlines()
    if n=='97':
        from ast import literal_eval
        from collections import Counter
        lost=Counter()
        for line in items[1:]:
            raw,coords=line.split('} ')
            stack=literal_eval(raw+'}')
            x,y,z=literal_eval(coords.rsplit(' ',1)[0])
            assert 46<=x<65 and 57<=y<74 and -91<=z<-63
            lost[stack['id']]+=stack['Count']
        assert lost=={'wayfarer:salon_chair':2,'wayfarer:sea_rug':7,'wayfarer:sun_rug':11}
        assert all(saved['direct']['changes'][k+' to minecraft:water']==v for k,v in lost.items())
    else:
        assert len(items)==1
    print(n,len(walk),'dry ticks',room['air']+27,'samples per tick, light',before[11:13],walk[-1][11:13])
    print('cabinet ticks',sum(r[13]=='true' for r in walk))
    print('settled states',settled)

def crossing(walk,data):
    # Compare the returning ship and the original shore store, ignoring only the ticking clocks.
    for key in ('shore','route'):
        previous=json.loads((root.parent/'lamps'/f'{key}89.json').read_text())
        current=json.loads((root/f'{key}98.json').read_text())
        if key=='shore':
            for item in (previous,current):
                for cell in item['cabinet']:
                    for field in ('Time','Clock'):
                        cell.get('data',{}).pop(field,None)
        assert previous==current

    pier=data('pier')
    assert [r[0] for r in pier]==[w[0] for w in walk]
    assert [e[0] for e in data('OK')]==['aboard','ashore']
    assert [e[1] for e in data('arrive')][-6:]==['desk','ship','hold','guard','goods','return']
    assert all(r[3:]==['2','2','0','2','5','0'] for r in pier)
    states=[(k,next(g)[0]) for k,g in groupby(pier,key=lambda r:r[1])]
    assert [k for k,t in states]==['false','true','false']
    assert {r[1] for r,w in zip(pier,walk) if w[13]=='true'}=={'false','true'}
    at={e[1]:int(e[0]) for e in data('arrive')}
    for src,dest in [('desk','ship'),('guard','goods')]:
        # The north edge of the player must pass south of the end of the barrel (Z -102).
        over=[w for w in walk if at[src]<=int(w[1])<=at[dest] and 11.7<=float(w[2])<=13.3]
        margin=min(float(w[4])-.3-(-102) for w in over)
        assert len(over)>=5 and margin>0 and min(float(w[3]) for w in over)>69.8
        print(src,dest,len(over),'near barrel, minimum clearance',round(margin,5))
    print('on ship',states)

def dawn(rows,walk,n):
    assert [r[0] for r in rows]==[w[0] for w in walk]
    assert all(r[3]=='18' and r[7]=='false' for r in rows[40:])
    west=json.loads((root/f'west{n}.json').read_text())
    assert west['daytime']==int(rows[-1][1])+1  # last server tick saves after the player leaves
    assert [len(col) for col in west['vents']]==[9,9]
    assert all(b['Name']=='minecraft:bubble_column' and b['Properties']['drag']=='false'
               for col in west['vents'] for b in col)
    assert [bed['Properties']['facing'] for bed in west['bunks']]==['east','east','west','west']
    study=west['study']
    assert study[1]['Properties']['folded']=='true' and study[2]['Properties']['light']=='0'
    assert all(v['Properties']['stage']=='0' for v in study[3:])
    if n in ('94','98'):
        assert all(r[2:7]==['false','18','0','true','0'] for r in rows)
        return
    asleep=[i for i,r in enumerate(rows) if r[2]=='true']
    assert len(asleep)==100 and asleep[-1]-asleep[0]==99
    wake=asleep[-1]+1
    assert all(r[4:7]==['1','false','2'] for r in rows[40:wake])
    assert int(rows[wake][1])==48001 and int(rows[wake-1][1])<46000
    states=[(k,next(g)[0]) for k,g in groupby(rows[wake:],key=lambda r:''.join(r[4:7]))]
    assert [k for k,t in states]==['1false2','0false2','0true2','0true0']
    assert int(states[-1][1])-int(rows[wake][0])<=30
    assert all(r[9:11]==['1111111','0111110'] for r in walk[asleep[0]:])
    print('sleep',rows[asleep[0]][0],'wake',rows[wake][0],'desk transitions',states)

if __name__=='__main__':
    for number in sys.argv[1:]:
        replay(number)
