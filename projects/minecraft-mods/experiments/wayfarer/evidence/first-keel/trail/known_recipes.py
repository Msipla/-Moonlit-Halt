"""Read the actual recipe book in closed saves and reconcile it with that build's vanilla rewards."""
from pathlib import Path
import sys,json
from zipfile import ZipFile
import nbtlib

def check(world,jar):
    data=nbtlib.load(world/'level.dat')['Data']
    player=data['Player']
    assert not data['allowCommands'] and not player['playerGameType']
    assert int(data['Difficulty'])==2 and int(data['WorldGenSettings']['seed'])==20261231
    actual={str(k) for k in player['recipeBook']['recipes'] if str(k).startswith('wayfarer:')}
    profile,=list((world/'advancements').glob('*.json'))
    completed={k for k,v in json.loads(profile.read_text()).items() if k.startswith('wayfarer:recipes/') and v['done']}
    expected=set()
    for k in completed:
        adv=json.loads(jar.read('data/wayfarer/advancements/'+k.split(':')[1]+'.json'))
        expected.update(adv['rewards']['recipes'])
    assert expected==actual,(expected-actual,actual-expected)
    print('tick',int(data['Time']),len(actual),'known',sorted(k.split('/')[-1] for k in completed))
    return actual

with ZipFile(sys.argv[1]) as jar:
    prefix='data/wayfarer/'
    files={s[len(prefix):] for s in jar.namelist() if s.startswith(prefix) and s.endswith('.json')}
    recipes={'wayfarer:'+s[8:-5] for s in files if s.startswith('recipes/')}
    rewards=set()
    for file in files:
        if file.startswith('advancements/recipes/'):
            rewards.update(json.loads(jar.read(prefix+file))['rewards']['recipes'])
    assert rewards==recipes
    print(len(recipes),'recipes covered by advancements (static)')
    before=set()
    for name in sys.argv[2:]:
        known=check(Path(name),jar)
        assert before<=known<=recipes
        print('new',sorted(known-before))
        before=known
