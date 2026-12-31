from pathlib import Path

rows=Path(__file__).with_name('t19.txt').read_text(encoding='utf8').splitlines()
assert not any(' FAIL ' in line for line in rows)
presses = [r for r in rows if ' Render press ' in r]
layouts = [r for r in rows if ' Render menu ' in r]
assert len(presses)==24 and all(r.endswith(' true') for r in presses)
assert len(layouts)==24
for name in ('收货','备餐','翻书','取餐','书房','上楼','花房','茶座','观海'):
    assert any(' OK guide '+name+' ' in r for r in rows)
assert '收货' in layouts[1] and '翻书' in layouts[4] and '翻书' not in layouts[8]
assert '花房' in layouts[10] and '返回预设' in layouts[13]
assert '花房' not in layouts[14] and '翻书' not in layouts[14]
assert '俯看舱内' in layouts[17] and '返回外观' in layouts[18]
assert any(' OK stored 29' in r for r in rows)
assert '生活' in layouts[-1] and '翻书' not in layouts[-1]
print('9 targets, 24 clicks, 24 layouts, preset 29 persisted on item')
