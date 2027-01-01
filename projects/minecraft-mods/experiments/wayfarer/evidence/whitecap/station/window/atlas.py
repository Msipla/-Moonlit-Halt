"""Export a self-contained field drawing from the tested structure. Requires nbtlib."""
import base64
import json
from pathlib import Path
import sys

from supplies import data, placed, template

root=Path(__file__).resolve().parent
lang=json.loads((data.parents[1]/'assets/wayfarer/lang/zh_cn.json').read_text(encoding='utf8'))
# Material names, not block states. The latter come straight from the structure.
names=dict(air='留空排水',birch_planks='白桦木板',birch_stairs='白桦木楼梯',
    bookshelf='书架',dark_prismarine='暗海晶石',glass='玻璃',lantern='灯笼',
    prismarine='海晶石',prismarine_bricks='海晶石砖',sea_lantern='海晶灯',
    sea_pickle='海泡菜',smooth_quartz='平滑石英块',soul_sand='灵魂沙',
    spruce_planks='云杉木板',spruce_stairs='云杉木楼梯',stripped_dark_oak_log='去皮深色橡木原木',
    stripped_dark_oak_wood='去皮深色橡木',stripped_spruce_log='去皮云杉原木',
    waxed_cut_copper='涂蜡的切制铜块',waxed_weathered_cut_copper='涂蜡的锈蚀切制铜块')
for coral,title in zip(('brain','bubble','fire','horn','tube'),('脑纹','气泡','火','鹿角','管')):
    for suffix,end in [('_block','块'),('_fan','扇'),('','')]:
        names[coral+'_coral'+suffix]=title+'珊瑚'+end

def material(block):
    mod,key=block.split(':')
    return lang['block.wayfarer.'+key] if mod=='wayfarer' else names[key]

def export(dest):
    tag=template.unpack()
    labels={b['Name']:material(b['Name']) for b in tag['palette']}
    cells=[[*c['pos'],c['state']] for c in tag['blocks']]
    assert len(cells)==len({tuple(c[:3]) for c in cells})==1774
    assert tag['size']==[19,17,28] and sum(placed.values())==1305
    payload=json.dumps(dict(labels=labels,stock=placed,cells=cells,palette=tag['palette']),
                       ensure_ascii=False,separators=(',',':')).replace('<','\\u003c')
    sheet=(root/'atlas.html.in').read_text(encoding='utf8')
    photo=base64.b64encode((root/'water/view152.jpg').read_bytes()).decode('ascii')
    dest.write_text(sheet.replace('/*STRUCTURE*/null',payload).replace('PHOTO_DATA',photo),encoding='utf8')

if __name__=='__main__':
    export(Path(sys.argv[1]))
