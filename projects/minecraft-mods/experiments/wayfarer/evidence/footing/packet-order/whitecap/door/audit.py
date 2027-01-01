"""Read the saved Whitecap doorway, dropped door count and player inventory."""
import hashlib
import io
import json
from pathlib import Path
import sys
import zlib

import nbtlib

DOOR = "minecraft:warped_door"


def chunk(stream, offset):
    stream.seek(offset * 4096)
    size = int.from_bytes(stream.read(4), 'big')
    if stream.read(1) != b'\x02':
        raise ValueError("expected zlib region chunk")
    return nbtlib.File.parse(io.BytesIO(zlib.decompress(stream.read(size - 1))))


def state(world, x, y, z):
    path = world / 'region' / f'r.{x >> 9}.{z >> 9}.mca'
    with path.open('rb') as f:
        f.seek((((z >> 4) & 31) * 32 + ((x >> 4) & 31)) * 4)
        data = chunk(f, int.from_bytes(f.read(3), 'big'))
    blocks = next(s['block_states'] for s in data['sections'] if s['Y'] == y >> 4)
    palette = blocks['palette']
    if len(palette) == 1:
        return palette[0]
    bits = max(4, (len(palette) - 1).bit_length())
    index = (y & 15) * 256 + (z & 15) * 16 + (x & 15)
    word, shift = divmod(index, 64 // bits)
    entry = (int(blocks['data'][word]) >> (bits * shift)) & ((1 << bits) - 1)
    return palette[entry]


def drops(world):
    total = 0
    for path in (world / 'entities').glob('*.mca'):
        with path.open('rb') as stream:
            table = stream.read(4096)
            for i in range(0, 4096, 4):
                offset = int.from_bytes(table[i:i+3], 'big')
                if offset:
                    for e in chunk(stream, offset)['Entities']:
                        if e['id'] == 'minecraft:item' and e['Item']['id'] == DOOR:
                            total += int(e['Item']['Count'])
    return total


def snapshot(world):
    level = world / 'level.dat'
    data = nbtlib.load(level)['Data']
    inv = data.get('Player', {}).get('Inventory', [])
    bag = [[int(i['Slot']), int(i['Count'])] for i in inv if i['id'] == DOOR]
    halves = []
    if (world / 'region').is_dir():
        for y in (121, 122):
            b = state(world, -28669952, y, 12290037)
            halves.append([y, str(b['Name']), dict(b.get('Properties', {}))])
    return dict(sha256=hashlib.sha256(level.read_bytes()).hexdigest(), time=int(data['Time']),
                player='Player' in data, stacks=len(inv), slot_count=bag, drops=drops(world), blocks=halves)


if __name__ == '__main__':
    print(json.dumps([snapshot(Path(a)) for a in sys.argv[1:]], indent=2))
