"""Replay shipboard interlocks from the submitted measurements."""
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
    cook = span('cook', 1458, 2155)
    assert cook[1673]['ordering'] == 'true' and cook[1673]['wheel_still'] == 'false'
    assert cook[1675]['ordering'] == 'false' and cook[1693]['wheel_still'] == 'true'
    assert all(cook[t]['stationary'] == 'true' for t in range(1673, 1757))
    step = at(read('step'), 'client_tick')
    for i in range(265, 305):
        assert all(step[i][k] == 'true' for k in
                   ('waiting', 'cell', 'stationary', 'ground', 'extended', 'aboard'))
    assert step[291]['wheel_idle'] == step[325]['stowed'] == 'true'
    assert cook[1757]['stationary'] == cook[1936]['stationary'] == 'false'
    assert cook[1936]['bread_press'] == '1' and cook[2080]['bread_bag'] == '2'
    assert cook[2106]['ordering'] == 'false' and cook[2106]['auto'] == 'true'
    video(('teach', 'hold', 'bake', 'finish'), 1025)

    cold = span('cold', 2434, 3618)
    assert all(r['bread_bag'] == '2' and r['ordering'] == 'false' for r in cold.values())
    reloaded = read('reload')
    assert len(reloaded) == 64
    for r in reloaded:
        assert r['bread_in_bag'] == '2' and r['taught_and_autofeed'] == 'true'
        assert r['ordering'] == r['needs_stow'] == 'false'
        assert all(r[k] == 'true' for k in ('wheel_still','press_empty','wheel_empty','docked','aboard'))
    bridge = at(read('bridge'), 'offset_tick')
    for i in range(112, 164, 2):
        assert all(bridge[i][k] == 'true' for k in
                   ('waiting', 'ground', 'extended', 'stationary', 'aboard', 'deck_cell'))
    assert bridge[200]['stowed'] == 'true'
    assert all(cold[t]['stationary'] == 'true' for t in range(2778, 2921))
    assert cold[2921]['stationary'] == 'false'
    assert cold[3198]['z'] == cold[3199]['z'] and float(cold[3198]['speed']) > 8.5
    assert abs(float(cold[3199]['speed'])) < .001
    assert 2.2 < max(float(cold[t]['speed']) for t in range(3199, 3261)) < 2.42
    assert cold[3618]['stationary'] == 'true'
    heights = at(read('height'), 'client_tick')
    assert list(heights) == list(range(965, 1216))
    keel = lambda i: float(heights[i]['keel_y'])
    assert 2.95 < keel(1080) - keel(975) < 3.05
    assert abs(keel(1215) - keel(975)) < .001
    gaps = [float(v['gap']) for v in heights.values()]
    eyes = read('eye')
    assert len(eyes) == 446
    assert [int(e['client_tick']) for e in eyes] == [
        int(r['client_tick']) for name in ('ascend-frames', 'settle-frames')
        for r in read(name) if 965 <= int(r['client_tick']) <= 1215]
    assert all(abs(float(e['camera_y']) - 2.62) < .00001 and
               abs(float(e['feet_y']) - 1) < .00001 for e in eyes)
    print(len(eyes), 'views, server gap range', min(gaps), max(gaps))
    video(('reopen', 'wait', 'cross', 'restart', 'ascend', 'settle'), 2005)
