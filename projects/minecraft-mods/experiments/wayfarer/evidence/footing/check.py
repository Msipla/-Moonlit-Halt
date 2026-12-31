"""Verify the support, stop and jump route. Also accepts the same route from a joint build."""
from itertools import groupby
from pathlib import Path
import csv
import json
import math
import subprocess
import sys

HERE = Path(__file__).resolve().parent
root = Path(sys.argv[1]) if len(sys.argv)>1 else HERE

def read(name):
    with (root/(name+'.csv')).open(encoding='utf-8') as f:
        return list(csv.DictReader(f))

def section(rows, a, b):
    result = [r for r in rows if a <= int(r['client']) < b]
    assert result
    return result

def flag(r,k):
    assert r[k] in ('true','false')
    return r[k]=='true'

def position(r):
    return tuple(float(r[k]) for k in ('x','y','z'))

def video(name):
    table = read(name+'-frames')
    data = subprocess.check_output(['ffprobe','-v','error','-threads','1','-select_streams','v:0',
        '-show_frames','-show_entries','frame=pts_time','-of','json',str(root/(name+'.mp4'))])
    decoded = json.loads(data)['frames']
    assert len(table) == len(decoded)
    for i,(r,f) in enumerate(zip(table,decoded)):
        assert i == int(r['index'])
        assert abs(float(f['pts_time'])*1000-int(r['output_pts_ms'])) < .01
        assert abs(int(r['elapsed_ns'])/1e6-int(r['output_pts_ms'])) <= .5
    return [int(r['client_tick']) for r in table]

deck, hull, views = read('deck'),read('hull'),read('view')
world = [int(r['world']) for r in deck]
assert world==list(range(world[0],world[-1]+1)) and len(world)>745
assert world==[int(r['world']) for r in hull]
for r,h in zip(deck,hull):
    assert float(h['health'])==20 and flag(r,'aboard')
    r.update({k:v for k,v in h.items() if k!='client'})
    assert all(math.isfinite(float(r[k])) for k in ('x','y','z','speed','angular','rider_y','distance'))
assert max(float(r['travel_speed']) for r in deck)>8.9
assert 2.97<max(float(r['y']) for r in section(deck,205,301))-float(deck[0]['y'])<3.02
assert abs(float(section(deck,390,406)[-1]['y'])-float(deck[0]['y']))<.01
standing=section(deck,164,405)
seen=section(views,164,405)
assert all(flag(r,'ground') and abs(float(r['rider_y'])-2)<.005 and flag(r,'extended') for r in standing)
assert all(flag(r,'ground') and abs(float(r['y'])-2)<.005 and abs(float(r['camera_y'])-3.62)<.005 for r in seen)
held=section(deck,207,405)
assert all(flag(r,'waiting') and flag(r,'bridge') and float(r['distance'])==1 for r in held)
assert all(flag(r,'stowed') and not flag(r,'bridge') for r in section(deck,452,803))
for a,b in [(405,421),(678,704)]:
    air=[r for r in section(deck,a,b) if not flag(r,'ground')]
    assert len(air)>=2 and any(not flag(r,'ground') for r in section(views,a,b))
    assert all(flag(r,'ground') for r in section(deck,b,b+10))
rise=section(deck,680,699)
assert max(float(r['rider_y']) for r in rise)>2.1
assert all(not flag(r,'ground') for r in rise if float(r['rider_y'])>1.08)
miss=[r for r in deck if not flag(r,'ground') and not any(
    a<=int(r['client'])<b for a,b in ((145,162),(405,421),(678,704)))]
assert not miss, miss[:1]
runs=[list(group) for _,group in groupby(deck,lambda r:flag(r,'static'))]
assert len(runs)==7 and flag(runs[0][0],'static')
for move,stop in zip(runs[1::2],runs[2::2]):
    assert len(stop)>=20 and all(float(r['speed'])==float(r['angular'])==0 for r in stop)
    assert len({position(r) for r in stop})==1
    assert math.dist(position(move[-1]),position(stop[0]))<.025
    assert float(move[0]['speed'])==0
print(len(deck),'ticks,',len(standing),'supported,',len(seen),'standing views, 3 stops and airborne jump')
if root==HERE:
    assert (len(deck),len(standing),len(seen),len(views))==(769,241,403,1350)
    assert sum(not flag(r,'ground') for r in section(read('early'),164,405))==122
    assert [int(r['world']) for r in deck if not flag(r,'ground')]==[3998,*range(4260,4264),*range(4531,4541)]
if (root/'step.mp4').exists():
    assert sum([video(s) for s in ('step','rise','settle','jump')],[])==[int(r['client']) for r in views]
    print(len(views),'frames decoded')
