from pathlib import Path

rows=Path(__file__).with_name('t27.txt').read_text(encoding='utf8').splitlines()
def lines(key):
    return [r for r in rows if ' '+key+' ' in r]

assert not lines('FAIL'),lines('FAIL')
assert len(lines('press'))==26 and all(r.endswith(" true") for r in lines('press'))
assert len(lines('menu'))==26
targets = [r.split('guide ')[1].split()[0] for r in lines('OK guide')]
assert targets == "舷桥 收货 备餐 翻书 取餐 书房 上楼 花房 花箱 茶座 观海".split()
assert any('wayfarer:herb_box' in r for r in lines('OK guide 花箱'))
for key in ['stored 29','400 pairs guard','same hull count','teal floor','started with fixed planter',
            'bud during travel','ripe in sun','lift with fixed plant','return','home']:
    assert any(r.endswith(' OK '+key) for r in rows),key
assert len(lines('OK paired post'))==4 and len(lines('shade change'))==5
assert '舷桥' in lines('menu')[2] and '花箱' in lines('menu')[12]
assert '舷桥' not in lines('menu')[9] and '花箱' not in lines('menu')[1]
print("11 stops, 26 clicks and layouts, 400 pairs, 5 lamp changes, no reversal as deck crop ripens")

# Negative control. A powered piece of dust alone is not proof of a pulse at the dispenser.
wires = [r.split()[3:] for r in lines('line')]
assert len(wires)==138
assert [r.split()[4] for r in lines('use')]==['1','0','0']
assert all(r[2]=="2" for r in wires)
assert len([r for r in wires if r[3:]==['0','VINE','true','13','false']])==121
print("Negative control: 121 powered samples with both doses still in the dispenser")
