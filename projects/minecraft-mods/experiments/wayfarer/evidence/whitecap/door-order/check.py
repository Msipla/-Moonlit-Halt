import json
from pathlib import Path
from itertools import permutations

def check(run,report,drops):
    rows=[s.split()[2:] for s in Path(__file__).with_name(f't{run}.txt').read_text(encoding='utf8').splitlines() if s.strip()]
    def events(tag):return [r[1:] for r in rows if r[0]==tag]
    assert not events('FAIL'),events('FAIL')
    results={s[0]:int(s[1]) for s in events('mini')}
    assert sorted(results)==list(map(''.join,permutations('012')))
    for k,v in sorted(results.items()):
        print(k,v)
        assert v==int(k.index('2')<k.index('1'))
    disk=json.loads(Path(__file__).with_name(report).read_text(encoding='utf8'))
    assert set(disk['fixtures'])=={'whitecap',*results}
    for name,fixture in disk['fixtures'].items():
        base,low,high=fixture['column']
        if name!='whitecap':assert base['Name']=='minecraft:spruce_planks'
        assert low['Name']==high['Name']=='minecraft:warped_door'
        assert low['Properties']['half']=='lower' and high['Properties']['half']=='upper'
        assert dict(low['Properties'],half='upper')==high['Properties']
    assert events('total')==[[str(len(drops)),'0']]
    assert [s[0] for s in events('item') if s[1:3]==['1','warped_door']]==drops
    assert sum(e['stack']['Count'] for e in disk['items'] if e['stack']['id']=='minecraft:warped_door')==len(drops)
    assert all(s['id']!='minecraft:warped_door' for s in disk['inventory'])
    print(run,'seven intact doors, item drops',drops,'none held')

controls=['201','210','021']
check('52','after.json',['whitecap',*controls])
check('54','after54.json',controls)
