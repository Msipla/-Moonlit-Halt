"""Check transitions from independent, stock JanSea1 copies, using two versions and one observer."""
from pathlib import Path
import sys,re
def read(file,expected_clean):
    lines=Path(file).read_text().splitlines()
    assert any(k.startswith('transfer ') for k in lines)
    assert sum(k.startswith('aboard keel=') for k in lines)>=2
    assert any(k.startswith('PASS landed same hp, no crew') for k in lines)
    rows=[s for s in lines if s.startswith(('first destination','after '))]
    assert 'samePlayer=false' in rows[0] and 'loading=true' in rows[0]
    assert rows[1].startswith('after 1 ') and rows[-1].startswith('after 40 ')
    fresh='keel=none pilot=false ticks=0 brake=0 fix=false active=false bridge=0 patio=0'
    for row in rows:
        if expected_clean:assert row.endswith(fresh),row
    def status(r):
        return tuple(re.findall(r'(?:pilot|ticks|brake|fix)=(\w+)',r))
    print(Path(file).name,'pilot, status ticks, brake ticks, navigation',*[status(s) for s in (rows[0],rows[1],rows[-1])])
    if expected_clean:assert lines[-1]=='PASS no stale helm'
    else:assert lines[-1]=='FAIL no stale helm' and 'pilot=true' in rows[0]
read(sys.argv[1],False)
read(sys.argv[2],True)
if len(sys.argv)>3:
    import nbtlib
    assert len(sys.argv)==6
    source=None
    for path in map(Path,sys.argv[3:]):
        player=nbtlib.load(path/'level.dat')['Data']['Player']
        pos=[float(c) for c in player['Pos']]
        if source is None:
            source=player
            assert player['Dimension']=='minecraft:overworld'
        else:
            assert player['Dimension']=='minecraft:the_nether' and pos==[.5,190,.5]
            assert source['Inventory']==player['Inventory']
        assert float(player['Health'])==20
        print(path.name,player['Dimension'],pos,'full health and matching inventory',[(str(s['id']),int(s['Count'])) for s in player['Inventory']])
