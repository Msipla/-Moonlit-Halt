"""Compare the two journeys, including every delivered frame."""
import csv
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parent

def read(name):
    with (ROOT / (name + '.csv')).open(encoding='utf-8') as f:
        return list(csv.DictReader(f))

def run(name, first, last):
    rows = read(name + '-deck')
    assert [int(r['world']) for r in rows] == list(range(first, last+1))
    assert all(r['aboard'] == 'true' for r in rows)
    assert abs(float(rows[-1]['y']) - float(rows[0]['y'])) < .01
    assert max(float(r['travel_speed']) for r in rows) > 8.9
    assert max(float(r['y']) for r in rows) - float(rows[0]['y']) > 2.98
    assert rows[-1]['static'] == rows[-1]['stowed'] == 'true'
    assert rows[-1]['bridge'] == 'false'
    return {int(r['world']): r for r in rows}

def frames(name):
    data = read(name+'-frames')
    raw = subprocess.check_output(['ffprobe','-v','error','-threads','1','-select_streams','v:0',
        '-show_frames','-show_entries','frame=pts_time','-of','json',str(ROOT / (name+'.mp4'))])
    decoded = json.loads(raw)['frames']
    assert len(data) == len(decoded)
    for i,(r,frame) in enumerate(zip(data,decoded)):
        assert int(r['index']) == i
        assert abs(float(frame['pts_time'])*1000-int(r['output_pts_ms'])) < .01
        assert abs(int(r['elapsed_ns'])/1e6-int(r['output_pts_ms'])) <= .5
    return [int(r['client_tick']) for r in data]

before = run('before', 3894, 4391)
after = run('after', 3895, 4391)
assert before[4155]['foot_detected'] == before[4155]['waiting'] == 'false'
assert float(before[4155]['local_y']) > 2.13 and abs(float(before[4155]['rider_y'])-2) < .001
assert float(before[4175]['distance']) < .07 and float(before[4175]['rider_y']) < 1.001
assert min(float(r['y']) for r in read('before-view') if 300 <= int(r['client']) < 405) < 1.001
for t in range(4052,4251):
    r = after[t]
    assert 206 <= int(r['client']) < 405
    assert all(r[k] == 'true' for k in ('dragged','last_ship','foot_detected','waiting','bridge','extended'))
    assert float(r['distance']) == 1 and abs(float(r['rider_y'])-2) < .001
assert float(after[4260]['rider_x']) > -0.7 and after[4280]['stowed'] == 'true'
views = read('after-view')
occupied = [r for r in views if 206 <= int(r['client']) < 405]
assert len(occupied) == 314
assert all(abs(float(r['y'])-2)<.001 and abs(float(r['camera_y'])-3.62)<.001 for r in occupied)
assert frames('slip') == [int(r['client']) for r in read('before-view') if 269 <= int(r['client']) < 409]
assert frames('underway') + frames('safe') == [int(r['client']) for r in views]
checked = run('checked', 3897, 4394)
for t in range(4055,4255):
    r = checked[t]
    assert 206 <= int(r['client']) < 405
    assert all(r[k] == 'true' for k in ('foot_detected','waiting','bridge','extended'))
    assert float(r['distance']) == 1 and abs(float(r['rider_y'])-2) < .001
assert float(checked[4260]['rider_x']) > -0.7 and checked[4280]['stowed'] == 'true'
again = [r for r in read('checked-view') if 206 <= int(r['client']) < 405]
assert len(again) == 281 and all(abs(float(r['y'])-2)<.001 for r in again)
print('498 + 497 + 498 server ticks, 199 + 200 occupied ticks, 214 + 649 decoded frames')
