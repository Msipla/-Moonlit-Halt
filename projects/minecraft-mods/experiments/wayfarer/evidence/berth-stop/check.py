"""Check the measured positions and both velocity vectors on all three stops."""
import csv
import itertools
import json
import math
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parent

def read(name):
    with (ROOT / (name + '.csv')).open(encoding='utf-8') as f:
        return list(csv.DictReader(f))

def position(row):
    return tuple(float(row[k]) for k in ('x', 'y', 'z'))

hull = read('hull')
deck = read('deck')
expected = list(range(3896,4411))
for rows in (hull,deck):
    assert [int(t['world']) for t in rows] == expected
for h,d in zip(hull,deck):
    assert 0 <= int(d['client']) - int(h['client']) <= 3 and float(h['health']) == 20
    assert d['aboard'] == 'true' and d['static'] in ('true','false')
    assert all(math.isfinite(float(d[k])) for k in ('y','z','rider_y','lift_speed','travel_speed'))
    assert all(math.isfinite(float(h[k])) for k in ('x','speed','angular','qx','qy','qz'))
    assert abs(float(d['rider_y'])-1) < .001
    d.update(h)
runs = [list(r) for _,r in itertools.groupby(deck,key=lambda s:s['static'])]
assert [r[0]['static'] for r in runs] == ['true','false']*3+['true']
assert [int(r[0]['world']) for r in runs] == [3896,3943,3983,4048,4168,4246,4326]
for r in runs[::2]:
    assert all(float(p['speed']) == 0 and float(p['angular']) == 0 for p in r)
    assert len({position(p) for p in r}) == 1
for move,stop in zip(runs[1::2],runs[2::2]):
    assert float(move[-1]['speed']) > .09
    assert math.dist(position(move[-1]),position(stop[0])) < .006
for stop,move in zip(runs[::2],runs[1::2]):
    assert position(move[0]) == position(stop[-1]) and float(move[0]['speed']) == 0
assert abs(float(runs[2][0]['y'])-float(deck[0]['y'])-3) < .01
for run,minimum,maximum in ((runs[3],4.4,4.6),(runs[5],2.2,2.3)):
    assert minimum < max(float(p['speed']) for p in run) < maximum

def frames(name):
    table=read(name+'-frames')
    data=subprocess.check_output(['ffprobe','-v','error','-threads','1','-select_streams','v:0',
        '-show_frames','-show_entries','frame=pts_time','-of','json',str(ROOT/(name+'.mp4'))])
    decoded=json.loads(data)['frames']
    assert len(table)==len(decoded)
    for i,(row,frame) in enumerate(zip(table,decoded)):
        assert i == int(row['index'])
        assert abs(float(frame['pts_time'])*1000-int(row['output_pts_ms']))<.01
        assert abs(int(row['elapsed_ns'])/1e6-int(row['output_pts_ms']))<=.5
    return [int(row['client_tick']) for row in table]

views=read('view')
assert len(views)==623 and all(abs(float(v['camera_y'])-2.62)<.001 for v in views)
assert frames('hover')+frames('again')==[int(v['client']) for v in views]
print('515 ticks, 3 stops at rest, 623 frames')
print('ground=false:',sum(r['ground']=='false' for r in deck),'server ticks,',
      sum(v['ground']=='false' for v in views),'rendered frames')
