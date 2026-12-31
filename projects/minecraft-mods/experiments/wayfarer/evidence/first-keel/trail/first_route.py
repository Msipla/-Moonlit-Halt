"""Count one ordinary motor build and check the recipe-book chain in the actual JAR."""
from collections import Counter
from zipfile import ZipFile
import json
import sys

def audit(jar):
    def read(path):
        return json.loads(jar.read('data/wayfarer/'+path+'.json'))
    def parts(name):
        data=read('recipes/'+name)
        assert data['type']=='minecraft:crafting_shaped'
        assert data['result']['item']=='wayfarer:'+name and data['result'].get('count',1)==1
        total=Counter()
        for key in ''.join(data['pattern']).replace(' ',''):
            obj=data['key'][key]
            ingredient=obj.get('item','#'+obj.get('tag',''))
            total[ingredient]+=1
        return total

    def unlock(name,item,result):
        adv=read('advancements/recipes/'+name)
        assert len(adv['criteria'])==1
        rule=next(iter(adv['criteria'].values()))
        assert rule['trigger']=='minecraft:inventory_changed' and item in rule['conditions']['items'][0]['items']
        assert 'wayfarer:'+result in adv['rewards']['recipes']

    unlock('shuttle','minecraft:copper_ingot','link_rule')
    unlock('departure','minecraft:compass','helm')
    unlock('hull','wayfarer:helm','motor')
    # Material equivalences for vanilla Minecraft 1.20.1 without datapack overrides.
    hull=parts('helm')+parts('motor')+Counter({'minecraft:iron_block':1})
    def cost(key):
        need=hull+parts(key)
        compass=need.pop('minecraft:compass',0)
        need['minecraft:iron_ingot']+=4*compass+9*need.pop('minecraft:iron_block',0)
        need['minecraft:redstone']+=compass+9*need.pop('minecraft:redstone_block',0)
        return need
    first=cost('link_rule')
    assert first==Counter({'minecraft:iron_ingot':18,'minecraft:copper_ingot':3,
        'minecraft:redstone':10,'minecraft:glass':1,'#minecraft:planks':1}),first
    for key in ('link_rule','kit'):
        print(key,dict(cost(key)))

if __name__=='__main__':
    with ZipFile(sys.argv[1]) as jar:
        audit(jar)
