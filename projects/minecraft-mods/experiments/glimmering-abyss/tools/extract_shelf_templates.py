"""Extract the three layout-103 buildings used by the shelf experiment (requires nbtlib)."""
import copy
import gzip
import io
import json
from pathlib import Path

from nbtlib import Compound, File, Int, List, String, load

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/data/glimmeringabyss'
source = load(ROOT / 'structures/settlement_acceptance.nbt')
metadata = json.loads((ROOT / 'architecture/settlement_acceptance.json').read_text())
old_origin = metadata['origin']
wanted = {'east-residence', 'garden-residence', 'weaving-workshop'}
houses = {house['kind']: house for house in metadata['additions'] if house['kind'] in wanted}
cells = {
    tuple(int(v) + d for v, d in zip(row['pos'], old_origin)): source['palette'][row['state']]
    for row in source['blocks']
}

for name, house in houses.items():
    x0, z0, x1, z1 = house['bounds']
    y0 = house['floor']
    dx, dz = house['door']
    west = house['facing'] == 'west'
    # The original footprint includes a one-block eave beyond every wall.
    origin = (x0-1, y0, z0-1)
    blocks = {
        (x-origin[0], y-y0, z-origin[2]): copy.deepcopy(state)
        for (x, y, z), state in cells.items()
        if x0-1 <= x <= x1+1 and z0-1 <= z <= z1+1
        and y0 <= y <= y0+13 and str(state['Name']) != 'minecraft:air'
    }
    # Keep the building floor and its doorstep, leaving the natural ledge exposed
    # underneath the projecting eaves.
    blocks = {pos: state for pos, state in blocks.items()
              if pos[1] != 0 or (1 <= pos[0] <= x1-x0+1 and 1 <= pos[2] <= z1-z0+1)
              or pos == (dx-origin[0]-(1 if west else 0), 0, dz-origin[2]-(0 if west else 1))}
    # Keep the tall arch, with a conventional usable door inside it.
    # The bottom two levels of the arch receive matching deepslate jambs.
    for y, half in ((1, 'lower'), (2, 'upper')):
        for side in (-1, 1):
            jamb = (dx-origin[0]+(0 if west else side), y, dz-origin[2]+(side if west else 0))
            blocks[jamb] = Compound({'Name': String('minecraft:polished_deepslate')})
        blocks[(dx-origin[0], y, dz-origin[2])] = Compound({
            'Name': String('minecraft:dark_oak_door'),
            'Properties': Compound({k: String(v) for k, v in {
                'facing': house['facing'], 'half': half, 'hinge': 'left',
                'open': 'false', 'powered': 'false',
            }.items()}),
        })
    palette = []
    index = {}
    rows = []
    for pos, state in sorted(blocks.items()):
        key = state.snbt()
        if key not in index:
            index[key] = len(palette)
            palette.append(state)
        rows.append(Compound({'pos': List[Int](pos), 'state': Int(index[key])}))
    size = (x1-x0+3, max(y for _, y, _ in blocks)+1, z1-z0+3)
    packed = File({'DataVersion': Int(3465), 'size': List[Int](size), 'palette': List[Compound](palette),
                   'blocks': List[Compound](rows), 'entities': List[Compound]([])})
    out = io.BytesIO()
    packed.write(out)
    (ROOT / 'structures' / f'shelf_{name.replace("-", "_")}.nbt').write_bytes(gzip.compress(out.getvalue(), mtime=0))
    print(name, size, len(rows), 'door', dx-origin[0], dz-origin[2])
