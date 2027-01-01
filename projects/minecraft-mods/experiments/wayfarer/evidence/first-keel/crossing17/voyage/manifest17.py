"""Check the three closed worlds in chronological order, starting from Whitecap38."""
import hashlib, json, sys
from pathlib import Path
import nbtlib
from door_disk import chunk, inspect


def block(root,x,y,z):
    a,b=x//16,z//16
    with (root/'region'/f'r.{a//32}.{b//32}.mca').open('rb') as f:
        tiles=chunk(f,a%32+32*(b%32))['block_entities']
    be,=[t for t in tiles if tuple(map(int,(t['x'],t['y'],t['z'])))==(x,y,z)]
    return be


def check(path,n):
    root=Path(path)
    file=root/'level.dat'
    data=nbtlib.load(file)['Data']
    p=data['Player']
    print(root.name,hashlib.sha256(file.read_bytes()).hexdigest(),int(data['Time']),
          'commands',int(data['allowCommands']),'mode',int(p['playerGameType']),'hp',float(p['Health']))
    assert p['playerGameType']==0 and p['Health']==20
    helm=block(root,-28669952,119,12290048)
    assert tuple(helm['Pilot'])==tuple(p['UUID']) and helm['Form']=='SEA'
    bridge=helm.get('WayfarerGangway',{})
    length=int(bridge.get('Length',0))
    print('bridge',length,'feet',tuple(round(float(val),4) for val in p['Pos']))
    assert length==[0,2,0][n]
    plated=block(root,-28669951,121,12290054)['Serving']
    assert plated['id']=='minecraft:cooked_salmon' and plated['Count']==1
    bread,=block(root,12,70,-15)['Items']
    rod,=block(root,16,70,-1)['Items']
    assert bread['id']=='minecraft:bread' and bread['Count']==1
    assert rod['id']=='minecraft:fishing_rod' and rod['Count']==1 and rod['tag']['Damage']==2
    assert [json.loads(k['tag']['display']['Name'])['text'] for k in [bread,rod]]==['海盐面包','金梭']
    stock=sorted((str(k['id']),int(k['Count'])) for k in p['Inventory'])
    assert stock==[('minecraft:cooked_salmon',1),('minecraft:glow_berries',1),('wayfarer:link_rule',1)]
    print('plate 1 salmon, bag 1 salmon 1 berry 1 ruler, quay 1 bread and 1 rod damage 2')
    inspect(root,0)
    return (plated,bread,rod),tuple(p['UUID'])


if __name__=='__main__':
    for i,path in enumerate(sys.argv[1:]):
        snapshot=check(path,i)
        if not i:
            first=snapshot
        assert snapshot==first
