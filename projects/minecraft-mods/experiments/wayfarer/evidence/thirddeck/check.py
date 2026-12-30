"""Replay the two shipboard trials from the submitted measurements."""
from pathlib import Path
import csv
import json
import subprocess

ROOT = Path(__file__).resolve().parent

def read(name):
    with (ROOT / (name + '.csv')).open(encoding='utf-8') as f:
        return list(csv.DictReader(f))

def at(rows, key):
    return {int(row[key]): row for row in rows}

def span(name, start, end):
    rows = read(name)
    assert [int(r['world_tick']) for r in rows] == list(range(start, end + 1))
    for r in rows:
        grain = sum(int(r['wheat_' + i]) for i in ('bag', 'wheel', 'press'))
        bread = int(r['bread_press']) + int(r['bread_bag'])
        assert r['aboard'] == 'true' and grain + 3 * bread == 6, r
    print(name, len(rows), 'ticks')
    return at(rows, 'world_tick')

def video(names, count):
    total = 0
    for name in names:
        frames = read(name + '-frames')
        data = subprocess.check_output([
            'ffprobe', '-v', 'error', '-threads', '1', '-select_streams', 'v:0',
            '-show_frames', '-show_entries', 'frame=pts_time', '-of', 'json',
            str(ROOT / (name + '.mp4'))])
        pts = [float(f['pts_time']) * 1000 for f in json.loads(data)['frames']]
        assert len(frames) == len(pts) > 0
        for i, (row, value) in enumerate(zip(frames, pts)):
            assert int(row['index']) == i and (not i or pts[i-1] < value)
            assert abs(value - int(row['output_pts_ms'])) < .02
            assert abs(value - int(row['elapsed_ns']) / 1e6) <= .501
        total += len(pts)
    assert total == count
    print(names, total, 'frames')

if __name__ == '__main__':
    cook = span('cook', 1446, 2143)
    assert cook[1665]['ordering'] == 'true' and cook[1665]['wheel_still'] == 'false'
    assert cook[1666]['ordering'] == 'false' and cook[1685]['wheel_still'] == 'true'
    assert all(cook[t]['stationary'] == 'true' for t in range(1665, 1744))
    assert cook[1744]['stationary'] == cook[1920]['stationary'] == 'false'
    assert cook[1920]['bread_press'] == '1' and cook[2068]['bread_bag'] == '2'
    assert cook[2094]['ordering'] == 'false' and cook[2094]['auto'] == 'true'
    cold = span('cold', 2408, 3328)
    assert all(r['bread_bag'] == '2' and r['ordering'] == 'false' for r in cold.values())
    assert len(read('reload')) == 64
    bridge = at(read('bridge'), 'offset_tick')
    for i in range(110, 164, 2):
        assert all(bridge[i][k] == 'true' for k in
                   ('ground', 'extended', 'waiting', 'stationary', 'aboard', 'deck_cell'))
    assert bridge[200]['stowed'] == 'true'
    assert all(cold[t]['stationary'] == 'true' for t in range(2752, 2895))
    assert cold[2895]['stationary'] == 'false'
    assert cold[3171]['z'] == cold[3172]['z'] and float(cold[3171]['speed']) > 8.5
    assert abs(float(cold[3172]['speed'])) < .001
    assert 2.2 < max(float(cold[t]['speed']) for t in range(3172, 3235)) < 2.42
    assert cold[3328]['stationary'] == 'true'
    video(('teach', 'order', 'bake'), 1017)
    video(('reopen', 'wait', 'cross', 'launch'), 1544)
