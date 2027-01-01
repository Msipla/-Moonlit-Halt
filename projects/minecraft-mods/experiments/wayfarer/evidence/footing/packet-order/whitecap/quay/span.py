"""Project the Whitecap gangway's actual second cell using VS's persisted pose."""
import hashlib
from itertools import product
import json
import math
from pathlib import Path
import sys


def extract(world):
    import nbtlib
    path = world / 'data/vs_ship_data.dat'
    level = world / 'level.dat'
    payload = nbtlib.load(path)['data']['vs_pipeline'].tobytes()
    ship = next(r for r in json.loads(payload)['ships'] if r['id'] == 3)
    p = ship['transform']
    def vector(key, axes='xyz'):
        return [p[key][i] for i in axes]
    pose = dict(level=hashlib.sha256(level.read_bytes()).hexdigest(),
                vs=hashlib.sha256(path.read_bytes()).hexdigest(),
                origin=vector('shipPositionInWorldCoordinates'),
                pivot=vector('shipPositionInShipCoordinates'),
                rotation=vector('shipCoordinatesToWorldCoordinatesRotation', 'xyzw'),
                scale=vector('shipCoordinatesToWorldCoordinatesScaling'))
    player = nbtlib.load(level)['Data']['Player']
    feet = [float(player['RelativeShip'+a]) for a in 'XYZ']
    pose['feet_error'] = math.dist(corner(pose, feet), list(map(float, player['Pos'])))
    if int(player['LastShipId']) != ship['id'] or pose['feet_error'] > .00001:
        raise ValueError("inconsistent saved pose")
    return pose


def corner(pose, point):
    # VS translates to the pivot, scales and rotates by q, then adds world origin.
    def cross(a, b):
        return [a[i-2]*b[i-1] - a[i-1]*b[i-2] for i in range(3)]
    v = [(n - p)*s for n, p, s in zip(point, pose['pivot'], pose['scale'])]
    q = pose['rotation']
    a = cross(q[:3], v)
    b = cross(q[:3], a)
    return [pose['origin'][i] + v[i] + 2*(q[3]*a[i] + b[i]) for i in range(3)]


def span(pose):
    # keel (-28669952,119,12290048) + Whitecap.LANDING (9,1,17) + EAST * 2
    base = (-28669941, 120, 12290065)
    points = [corner(pose, [x + y for x, y in zip(base, offset)])
              for offset in product((.002, .998), (.75, 2.948), (.002, .998))]
    bounds = [(min(c), max(c)) for c in zip(*points)]
    x, y, z, w = pose['rotation']
    yaw = math.degrees(math.atan2(2*(x*z+w*y), 1-2*(x*x+y*y)))
    print(pose['level'][:8], "Y rotation", round(yaw, 7),
          "span", [(round(lo, 7), round(hi, 7)) for lo, hi in bounds],
          "quay margin", round(12-bounds[0][1], 7))
    return bounds


if __name__ == '__main__':
    if len(sys.argv) > 1:
        print(json.dumps([extract(Path(name)) for name in sys.argv[1:]], indent=2))
    else:
        for data in json.loads(Path(__file__).with_name('poses.json').read_text()):
            boxes = span(data)
            margin = 12 - boxes[0][1]
            if data['level'][:8] in ('54ffe5c0', '5bbdf94e'):
                if not .0019 < margin < .002:
                    raise ValueError("span would reach the quay")
            elif margin >= 0:
                raise ValueError("missed an obstructed approach")
