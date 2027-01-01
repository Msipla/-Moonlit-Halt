"""Read the stopped T36 or T37 copy without loading it in Minecraft. Requires nbtlib."""
import json
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from readworld import chunk, read, n

def block_at(world, x, y, z):
    sections = chunk(world, x, z)['sections']
    state = next(s for s in sections if int(s['Y']) == y // 16)['block_states']
    palette = state['palette']
    if len(palette) == 1:
        return palette[0].unpack()
    bits = max(4, (len(palette) - 1).bit_length())
    index = (y % 16) * 256 + (z % 16) * 16 + x % 16
    word, slot = divmod(index, 64 // bits)
    value = int(state['data'][word]) >> (slot * bits)
    return palette[value & ((1 << bits) - 1)].unpack()

def snapshot(world):
    data = n.load(world / 'level.dat')['Data']
    result = {
        'time': int(data['Time']),
        'player': data['Player']['Inventory'].unpack(),
        'pos': data['Player']['Pos'].unpack(),
        'rider': {k: data['Player'][k].unpack() for k in ('LastShipId', 'Air', 'OnGround', 'Motion',
            'RelativeShipX', 'RelativeShipY', 'RelativeShipZ') if k in data['Player']},
        'floor': [block_at(world, -28669950, y, 12290057) for y in range(120, 124)],
        'bridge': read(world, -28669952, 119, 12290048).get('WayfarerGangway'),
        'crop': block_at(world, 14, 70, -8)
    }
    locations = {
        'out': (16, 70, -2), 'wheel': (16, 70, -1), 'return': (16, 70, 0),
        'panel': (15, 70, -1), 'store': (12, 70, -15),
        'feed': (13, 71, -7), 'drop': (13, 70, -7), 'dispenser': (13, 70, -8),
        'stove': (-28669946, 121, 12290055), 'plate': (-28669951, 121, 12290054)
    }
    for key, pos in locations.items():
        result[key] = read(world, *pos)
    return result

if __name__ == '__main__':
    print(json.dumps(snapshot(Path(sys.argv[1])), indent=2, ensure_ascii=False))
