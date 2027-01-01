"""Print the three piers' shopping list from NBT and recipes, optionally using local Minecraft zh_cn.json."""
from collections import Counter
import json
from pathlib import Path
import sys
import nbtlib as n

root = Path(__file__).resolve().parents[3] / 'src/main/resources'
data = root / 'data/wayfarer'

def load(path):
    return json.loads(path.read_text(encoding='utf8'))

names = load(root / 'assets/wayfarer/lang/zh_cn.json')
if len(sys.argv) == 2:
    names.update(load(Path(sys.argv[1])))
tags = dict(planks='木板', wool='羊毛', wooden_buttons='木按钮', wooden_trapdoors='木活板门', small_flowers='小型花')

def label(key):
    if key.startswith('#minecraft:'):
        return tags[key.split(':')[1]] + '（任意）'
    name = key.replace(':','.')
    return names.get('block.'+name, names.get('item.'+name, key))

def inventory(station):
    doc = n.load(data / 'structures' / (station+'.nbt'))
    counts = Counter()
    for entry in doc['blocks']:
        block = str(doc['palette'][entry['state']]['Name'])
        if block == 'minecraft:potted_azalea_bush':
            counts.update(['minecraft:flower_pot','minecraft:azalea'])
        elif block == 'minecraft:redstone_wire':
            counts['minecraft:redstone'] += 1
        else:
            counts[block] += 1
    return counts

def recipe(key, count):
    path = 'recipes/'+key.split(':')[1]+'.json'
    doc = load(data / path)
    assert doc['result']['item'] == key
    amount = doc['result'].get('count', 1)
    batches = (count+amount-1)//amount
    if doc['type'] == 'minecraft:crafting_shaped':
        parts = [doc['key'][char] for row in doc['pattern'] for char in row if char != ' ']
    else:
        assert doc['type'] == 'minecraft:crafting_shapeless'
        parts = doc['ingredients']
    cost = Counter()
    for part in parts:
        material = part['item'] if 'item' in part else '#'+part['tag']
        cost[material] += batches
    return path, batches, amount*batches-count, cost

columns = [inventory(name) for name in ('awning','berry_pier','fishing_pier')]
assert [sum(b.values()) for b in columns] == [98,136,234]
all_blocks = sum(columns, Counter())
parts = Counter()
print("""# 条纹港 · 按亭备料

从右舷向南接 [补给亭](../boarding/BUILD.md)、[莓灯亭](../orchard/BUILD.md) 和 [钓具铺](./)。可以单搭一间。表中计的是背包里要拿的成品，空格表示这间不用。共 467 格。钓具铺的盆栽要先摆花盆再种杜鹃花丛，所以背包多一件。红石线按红石粉计。

想先试借还竿，可以只铺一段码头。转盘朝北，北面紧贴出货桶，南面接一个朝转盘的漏斗，西侧放朝南的取物牌。人站南边点牌，从东侧绕到北边取竿。西边的比较器和红石灯用来显示信号。留位归还见[同包实测](joint/)，需要有工具留位功能的版本。

## 分开搭

| 成品 | 青白补给 | 红白种植 | 橙白垂钓 | 合计 |
| --- | ---: | ---: | ---: | ---: |""")
for key, total in sorted(all_blocks.items(), key=lambda pair:(not pair[0].startswith('wayfarer:'), -pair[1], pair[0])):
    print('|', label(key), '|', ' | '.join(str(st[key] or '') for st in columns), '|', total, '|')
print("""
## 一起搭

把下面的部件在工作台做齐。最后一列的余件可以留在家里，泊位对灯多出的一盏也可以装在自建船上。联动尺随身带一把，不放进建筑。钓竿、燃料、浆果和骨粉另备。

| 部件及配方 | 取用 | 合成次数 | 剩余 |
| --- | ---: | ---: | ---: |""")
for key, count in (all_blocks + Counter({'wayfarer:link_rule':1})).items():
    if not key.startswith('wayfarer:'):
        continue
    path, batches, spare, cost = recipe(key, count)
    parts.update(cost)
    print(f'| [{label(key)}](../../../src/main/resources/data/wayfarer/{path}) | {count} | {batches} | {spare} |')
print("""
### 额外放在工作台旁的材料

以下是上一张合成表的直接用料。第一张表中的原版成品另算。比如合成转盘用掉的桶不能再摆在柜台上。没有继续把原版成品折成原矿、原木或燃料。

| 材料 | 数量 |
| --- | ---: |""")
for key, count in parts.most_common():
    print('|',label(key),'|',count,'|')
print("""
用 [supplies.py](supplies.py) 从三个模板和模组配方重新统计，需要 Python 与 nbtlib。传入本地 1.20.1 的 zh_cn.json 路径可显示原版中文名，省略时显示原版 ID。""")
