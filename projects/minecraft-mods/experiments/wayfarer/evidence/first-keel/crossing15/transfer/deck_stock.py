"""Check this isolated LoadedDeck layout after save and after restarting its exact copy."""
from pathlib import Path
import sys, json
from collections import Counter
import nbtlib
from door_disk import chunk, state


def stacks(items):
    for stack in items:
        label = stack.get('tag', {}).get('display', {}).get('Name', '{}')
        yield (str(stack['id']), int(stack['Count']), json.loads(str(label)).get('text', ''))


def records(root, folder, kind):
    for path in sorted((root/folder).glob('r.*.*.mca')):
        with path.open('rb') as f:
            for index in range(1024):
                data = chunk(f, index)
                if data is not None:
                    yield from data.get(kind, [])


def check(folder, before):
    root = Path(folder)
    print(root.name)
    x, y, z = -28669953, 127, 12290049
    for dx, name, opened in [(-1, 'warped', 'false'), (1, 'spruce', 'true'), (4, 'iron', 'false')]:
        for height, half in [(1, 'lower'), (2, 'upper')]:
            s = state(root, x+dx, y+height, z-2)
            assert s['Name'] == 'minecraft:'+name+'_door'
            assert dict(s['Properties']) == dict(facing='north', hinge='left', half=half, open=opened, powered='false')
            assert state(root, 16+dx, 112+height, -2)['Name'] == 'minecraft:air'
        print(name, 'pair OK, open', opened)
    expected = {
        (x-2, y+1, z-3): ('minecraft:barrel', [('minecraft:warped_door', 3, '留船 0')]),
        (x, y+1, z-3): ('minecraft:chest', [('minecraft:bread', 17, '留船 1')]),
        (x+2, y+1, z-3): ('minecraft:furnace', [('minecraft:raw_iron', 5, '留船 2')]),
    }
    for be in records(root, 'region', 'block_entities'):
        if be.get('Items'):
            pos = tuple(int(be[k]) for k in 'xyz')
            contents = list(stacks(be['Items']))
            print(pos, be['id'], contents)
            assert expected.pop(pos) == (be['id'], contents)
            assert int(be['Items'][0]['Slot']) == 0
    assert not expected
    player = nbtlib.load(root/'level.dat')['Data']['Player']
    assert [(i,n) for i,n,name in stacks(player['Inventory'])] == [('wayfarer:link_rule', 1)]
    dropped = Counter()
    old = None
    for e in records(root, 'entities', 'Entities'):
        if e['id'] != 'minecraft:item':
            continue
        item, = stacks([e['Item']])
        dropped[item] += 1
        if item[2] == '岸上原物':
            old = tuple(int(v) for v in e['UUID'])
    print('ground', sorted(dropped.items()), 'old UUID', old)
    assert old is not None
    expect = Counter({('minecraft:warped_door', 1, '岸上原物'): 1})
    if before:
        expect.update([('minecraft:warped_door', 1, ''), ('minecraft:spruce_door', 1, '')])
    assert expect == dropped
    print('extra doors', sum(dropped.values())-1)
    return old


if __name__ == '__main__':
    check(sys.argv[1], True)
    ids = [check(path, False) for path in sys.argv[2:]]
    if len(ids) > 1:
        assert len(set(ids)) == 1
        print('same loose item through reload')
