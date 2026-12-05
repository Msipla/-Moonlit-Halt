"""Adapt the layout-103 house and Building Guide's Simple House to natural shelves.

Usage: python tools/author_shelf_architecture.py /path/to/simple-house.schem
Requires nbtlib. See Shelf-Architecture.md for the upstream file and the asset terms.
"""
import argparse
import gzip
import hashlib
import io
from pathlib import Path

from nbtlib import Compound, File, Int, List, String, load

STRUCTURES = Path(__file__).resolve().parents[1] / 'src/main/resources/data/glimmeringabyss/structures'
WORKSHOP_SOURCE = 'af84bac1c839ffdfd2c09fa772b524c9e28c0ba60f613edde466c23bbf39a719'


def block(name, **properties):
    state = Compound(Name=String(name if ':' in name else f'minecraft:{name}'))
    if properties:
        state['Properties'] = Compound({key: String(value) for key, value in properties.items()})
    return state


def stairs(name, facing, half='bottom'):
    return block(name, facing=facing, half=half, shape='straight', waterlogged='false')


def write_template(name, cells):
    ordered = sorted(cells.items())
    palette = []
    indices = {}
    entries = []
    for position, state in ordered:
        key = state.snbt()
        if key not in indices:
            indices[key] = len(palette)
            palette.append(state)
        entries.append(Compound(pos=List[Int](position), state=Int(indices[key])))
    size = tuple(max(axis) + 1 for axis in zip(*cells))
    model = File(dict(DataVersion=Int(3465), size=List[Int](size), palette=List[Compound](palette),
                      blocks=List[Compound](entries), entities=List[Compound]()))
    output = io.BytesIO()
    model.write(output)
    (STRUCTURES / f'shelf_{name}.nbt').write_bytes(gzip.compress(output.getvalue(), mtime=0))
    print(name, size, len(entries))


def residence():
    original = load(STRUCTURES / 'shelf_east_residence.nbt')
    cells = {tuple(map(int, row['pos'])): original['palette'][row['state']] for row in original['blocks']}
    stone = block('polished_deepslate')
    sill = block('deepslate_bricks')
    brick = block('bricks')
    glass = block('glimmeringabyss:warm_window')
    log = block('stripped_dark_oak_log', axis='y')
    # Two projecting bays, stepped gables on the original roof, and an inset front door.
    for centre in (3, 11):
        for z in range(centre - 1, centre + 2):
            cells[0, 0, z] = sill
            cells[0, 1, z] = sill
            for y in range(2, 7):
                cells[0, y, z] = log if z != centre else glass if y <= 5 else stone
            cells[0, 7, z] = sill
        for y in range(2, 6):
            cells.pop((1, y, centre), None)
        for z in range(centre - 2, centre + 3):
            rise = 2 - abs(z - centre)
            crest = 10 + rise
            for y in range(8, crest):
                cells[0, y, z] = glass if z == centre and y in (8, 9) else brick
            for x in range(4):
                cells[x, crest, z] = (block('deepslate_tiles') if z == centre else
                                      stairs('deepslate_tile_stairs', 'south' if z < centre else 'north'))
    for z in (6, 8):
        cells[0, 0, z] = sill
        cells[0, 1, z] = stone
        cells[0, 2, z] = stone
        cells[0, 3, z] = stairs('polished_deepslate_stairs', 'south' if z == 6 else 'north', 'top')
    cells[0, 4, 7] = block('chiseled_deepslate')
    cells[0, 3, 7] = block('lantern', hanging='true', waterlogged='false')
    for y in range(8, 15):
        for z in (12, 13):
            cells[9, y, z] = brick
    for z in (12, 13):
        cells[9, 15, z] = block('deepslate_brick_slab', type='bottom', waterlogged='false')
    # An unlit hearth encloses a warm insert. Keep the original bed and storage routes.
    for z in range(10, 13):
        cells[2, 1, z] = sill
        cells[2, 2, z] = glass if z == 11 else stone
        cells[2, 3, z] = stairs('deepslate_brick_stairs', 'east', 'top')
    return cells


def read_workshop(path):
    if hashlib.sha256(path.read_bytes()).hexdigest() != WORKSHOP_SOURCE:
        raise ValueError('Unsupported edition of the Building Guide Simple House schematic')
    data = load(path)['Schematic']
    width, height, depth = (int(data[key]) for key in ('Width', 'Height', 'Length'))
    # The pinned Sponge v3 file has 25 palette entries, so every varint uses one byte.
    palette = {int(index): str(state) for state, index in data['Blocks']['Palette'].items()}
    values = data['Blocks']['Data']
    if data['Version'] != 3 or max(palette) >= 128 or len(values) != width * height * depth:
        raise ValueError('Unexpected palette or block count')
    cells = {}
    for i, code in enumerate(values):
        name, _, tail = palette[int(code)].partition('[')
        if name == 'minecraft:air':
            continue
        x, y, z = i % width, i // (width * depth), i // width % depth
        if z > 20:  # Remove the extra street step beyond the one-block threshold.
            continue
        properties = dict(pair.split('=') for pair in tail.rstrip(']').split(',')) if tail else {}
        name = {
            'minecraft:stone_bricks': 'minecraft:deepslate_bricks',
            'minecraft:stone_brick_stairs': 'minecraft:deepslate_brick_stairs',
            'minecraft:stripped_spruce_log': 'minecraft:stripped_dark_oak_log',
            'minecraft:cobbled_deepslate_stairs': 'minecraft:deepslate_tile_stairs',
            'minecraft:cobbled_deepslate_slab': 'minecraft:deepslate_tile_slab',
        }.get(name, name)
        cells[x - 11, y - 4, z - 10] = block(name, **properties)
    return cells


def workshop(path):
    cells = read_workshop(path)
    glass = block('glimmeringabyss:warm_window')
    for x in (3, 4, 5):
        cells[x, 1, 1] = glass
        cells[x, 2, 1] = glass
    cells[4, 3, 1] = glass
    for z in (3, 7):
        cells[1, 1, z] = block('polished_deepslate')
        cells[1, 2, z] = glass
        cells[9, 1, z] = block('polished_deepslate')
        cells[9, 2, z] = glass
    cells[7, 1, 3] = block('loom', facing='south')
    cells[7, 1, 4] = block('barrel', facing='south', open='false')
    cells[7, 1, 5] = block('crafting_table')
    cells[8, 1, 4] = block('bookshelf')
    cells[8, 2, 4] = block('bookshelf')
    cells[7, 2, 3] = block('lantern', hanging='false', waterlogged='false')
    cells[3, 3, 10] = block('lantern', hanging='true', waterlogged='false')
    cells[3, 4, 10] = block('deepslate_tiles')
    cells[2, 3, 10] = stairs('deepslate_tile_stairs', 'east', 'top')
    cells[4, 3, 10] = stairs('deepslate_tile_stairs', 'west', 'top')
    # Give the asymmetrical roof a short side stack without widening the plinth.
    for y in range(4, 10):
        cells[8, y, 4] = block('bricks')
    cells[8, 10, 4] = block('deepslate_brick_slab', type='bottom', waterlogged='false')
    return cells


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('upstream_schematic', type=Path)
    args = cli.parse_args()
    write_template('gothic_residence', residence())
    write_template('lantern_workshop', workshop(args.upstream_schematic))
