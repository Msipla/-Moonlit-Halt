"""Read the closed overworld only. Check item entities and both leaves of the Whitecap door."""
from pathlib import Path
import gzip, io, sys, zlib
import nbtlib
from collections import Counter


def chunk(f, index):
    f.seek(index * 4)
    sector = int.from_bytes(f.read(3), 'big')
    if not sector:
        return None
    f.seek(sector * 4096)
    size = int.from_bytes(f.read(4), 'big')
    kind = f.read(1)[0]
    raw = {1: gzip.decompress, 2: zlib.decompress, 3: bytes}[kind](f.read(size - 1))
    return nbtlib.File.parse(io.BytesIO(raw))


def state(root, x, y, z):
    cx, cz = x // 16, z // 16
    with (root/'region'/f'r.{cx//32}.{cz//32}.mca').open('rb') as f:
        data = chunk(f, cx % 32 + 32 * (cz % 32))
    section = next(s for s in data['sections'] if int(s['Y']) == y // 16)
    states = section['block_states']
    palette = states['palette']
    if len(palette) == 1:
        return palette[0]
    bits = max(4, (len(palette) - 1).bit_length())
    word, entry = divmod((y % 16) * 256 + (z % 16) * 16 + x % 16, 64 // bits)
    return palette[(int(states['data'][word]) >> (entry * bits)) & ((1 << bits) - 1)]


def inspect(root, count):
    data = nbtlib.load(root/'level.dat')['Data']
    print(root.name, 'time', int(data['Time']))
    def contents(items):
        totals = Counter()
        for stack in items:
            totals[str(stack['id'])] += int(stack['Count'])
        return totals
    print('player', sorted(contents(data['Player']['Inventory']).items()))
    containers = Counter()
    for path in sorted((root/'region').glob('r.*.*.mca')):
        with path.open('rb') as f:
            for n in range(1024):
                data = chunk(f, n)
                if data is None:
                    continue
                for be in data.get('block_entities', []):
                    if 'Items' not in be:
                        continue
                    stock = contents(be['Items'])
                    if stock:
                        print('inventory', *(int(be[k]) for k in 'xyz'), be['id'], sorted(stock.items()))
                    containers.update(stock)
    print('block Items', sorted(containers.items()))
    for path in sorted((root/'entities').glob('r.*.*.mca')):
        with path.open('rb') as f:
            for n in range(1024):
                data = chunk(f, n)
                if data is None:
                    continue
                for e in data['Entities']:
                    if e['id'] == 'minecraft:item':
                        pos = tuple(round(float(x), 4) for x in e['Pos'])
                        print('item', e['Item']['id'], int(e['Item']['Count']), pos, 'age', int(e['Age']))
    for i in range(count):
        x = -28669952 + 4096 * i
        for y in (121, 122):
            s = state(root, x, y, 12290037)
            p = s.get('Properties', {})
            print(x, y, 12290037, s['Name'], p.get('half'), p.get('open'))


if __name__ == '__main__':
    for folder in sys.argv[2:]:
        inspect(Path(folder), int(sys.argv[1]))
