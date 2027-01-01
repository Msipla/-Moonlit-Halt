"""Verify the last known keel, original player and ship, death location, spawn, and actual cargo after shutdown."""
import sys
from pathlib import Path
import nbtlib

root=Path(__file__).resolve().parent
sys.path[:0]=[str(root/'../../crossing17/voyage'),str(root/'../../crossing14/garden')]
from manifest17 import check,block
from door_disk import chunk,inspect as walk

def signed(n,bits):
    sign=1<<(bits-1)
    return ((n+sign)%(2*sign))-sign

def pos(value):
    return signed(value>>38,26),signed(value,12),signed(value>>12,26)

def inspect(path,index):
    folder=Path(path)
    data=nbtlib.load(folder/'level.dat')['Data']
    player=data['Player']
    loose=[]
    for region in sorted((folder/'entities').glob('r.*.*.mca')):
        with region.open('rb') as f:
            for i in range(1024):
                for e in (chunk(f,i) or {}).get('Entities',[]):
                    if e['id']=='minecraft:item':
                        loose.append((str(e['Item']['id']),int(e['Item']['Count'])))
    if index!=2:
        assert not loose
        cargo=check(folder,1 if index<2 else 2)
    else:
        walk(folder,0)
        assert player['Health']==20 and player['playerGameType']==0
        assert [(str(s['id']),int(s['Count'])) for s in player['Inventory']]==[('minecraft:glow_berries',1)]
        assert sorted(loose)==[('minecraft:cooked_salmon',1),('wayfarer:link_rule',1)]
        helm=block(folder,-28669952,119,12290048)
        assert tuple(helm['Pilot'])==tuple(player['UUID']) and helm['Form']=='SEA'
        assert not helm.get('WayfarerGangway',{}).get('Length',0)
        plate=block(folder,-28669951,121,12290054)['Serving']
        bread,=block(folder,12,70,-15)['Items']
        rod,=block(folder,16,70,-1)['Items']
        cargo=(plate,bread,rod),tuple(player['UUID'])
    assert 'SpawnX' not in player and str(data['GameRules']['keepInventory'])=='false'
    file=folder/'data/wayfarer_last_keel.dat'
    if not index:
        assert not file.exists() and 'LastDeathLocation' not in player
        return cargo,None
    point,=nbtlib.load(file)['data']['Fixes']
    assert tuple(point['Captain'])==tuple(player['UUID'])
    assert point['Dimension']=='minecraft:overworld'
    world=pos(int(point['Keel']))
    spawn=tuple(int(data[k]) for k in ['SpawnX','SpawnY','SpawnZ'])
    print('last keel',world,'world spawn',spawn,'keepInventory',str(data['GameRules']['keepInventory']))
    assert spawn==(42,70,-14)
    assert -5<=world[0]<=5 and 62<world[1]<75 and -40<world[2]<0
    if index==1:
        assert 'LastDeathLocation' not in player
        assert 22<=player['Pos'][0]<23
    else:
        last=player['LastDeathLocation']
        print('vanilla last death point',last)
        assert str(last['dimension'])=='minecraft:overworld'
        assert tuple(map(int,last['pos']))==(22,70,-14)
        assert 7<=player['Pos'][0]<8
    return cargo,world

if __name__=='__main__':
    for i,name in enumerate(sys.argv[1:]):
        cargo,world=inspect(name,i)
        if not i:baseline=cargo
        assert cargo==baseline
        if i==1:first=world
        if i>=2:assert world==first
