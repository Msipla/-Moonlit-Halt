"""Check the endpoints in a stopped test world. Do not export people's identifiers."""
from pathlib import Path
import sys,json
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / 'market' / 'joint'))
from disk import n,read,block_at

def load(world):
    x,y,z=-28669952+9,121,12290048+13
    shore=read(world,12,70,-106).get('Freight',{})
    deck=read(world,x,y,z).get('Freight',{})
    player=n.load(world/'level.dat')['Data']['Player']
    owner=player['UUID'].unpack()
    same=lambda a,b:a is not None and b is not None and list(a)==list(b)
    return {
        'owner':all(same(data.get('Owner'),owner) for data in (deck,shore)) if deck or shore else None,
        'barrels_match':[same(rec.get('Seal'),read(world,*pos).get('wayfarer:berth'))
                         for rec,pos in [(deck,(x,y,z+3)),(shore,(12,70,-103))]],
        'routed':same(shore.get('Target'),deck.get('Seal')) and 'Ship' in shore,
        'offsets':[entry.get('Offset') for entry in (deck,shore)],
        'quota':deck.get('Request'),
        'ship_block':block_at(world,x,y,z+3),
        'ship_items':read(world,x,y,z+3)['Items'],
        'quay_items':read(world,12,70,-103)['Items'],
        'offhand':[e.unpack() for e in player['Inventory'] if int(e['Slot'])==-106],
    }

if __name__=='__main__':
    print(json.dumps(load(Path(sys.argv[1])),ensure_ascii=False,indent=2))
