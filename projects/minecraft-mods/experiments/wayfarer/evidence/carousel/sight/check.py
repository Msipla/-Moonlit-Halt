"""Verify the real HUD stripe and cell outline, recipe, delivery and saved items."""
import csv
from itertools import groupby
from pathlib import Path
import re

from PIL import Image

ROOT = Path(__file__).resolve().parent


def text(name):
    return (ROOT/name).read_text(encoding="utf-8")


def card(name, moved):
    with Image.open(ROOT/(name+".png")) as im:
        rgb = im.convert("RGB")
    w,h = rgb.size
    assert (w,h) in ((640,480),(1056,660))
    top = 2*(h//16 if moved else h//4 + 18)
    mint = (145,230,205)
    pixel = rgb.load()
    # The left edge of the HUD is exactly one GUI unit by 17 at 2x.
    starts = [x for x in range(w-1)
              if all(pixel[x+dx,y]==mint for dx in (0,1) for y in range(top,top+34))]
    assert len(starts)==1,(name,starts)
    x = starts[0]+10
    cells = [(x+8*(i%3),top+6+8*(i//3)) for i in range(9)]
    for u,v in cells:
        assert all(pixel[u+i,v+j]==mint for i in range(6) for j in range(6))
    outlined = [i for i,(u,v) in enumerate(cells) if all(pixel[u+i,v+j]==(245,236,216) for i,j in ((-1,2),(6,2),(2,-1),(2,6)))]
    print(name,w,h,top,top+33,outlined)
    return outlined


def check(build):
    moved = build=="after"
    actions = text("actions.txt").splitlines()
    log = text(build+"-inputs.txt").splitlines()
    assert [s.split(" ",1)[1] for s in log if re.match(r"^\d+ \d+ ",s)]==actions
    assert not any(" cmd " in s for s in actions[actions.index("16 rec teach"):])
    hits = [s for s in log if " RAY " in s]
    assert len(hits)==11 and all(s.endswith(" SUCCESS") for s in hits)
    assert all("x=36, y=71, z=52" in s for s in hits[:10])
    assert "x=37, y=71, z=52" in hits[10]
    for pose,expected in [("wide",[8]),("small",[8]),("widecenter",[4]),("smallnear",[0]),("lid",[])]:
        assert card(build+"-"+pose,moved)==expected
    with (ROOT/(build+".csv")).open(encoding="utf-8") as f:
        rows=list(csv.DictReader(f))
    ticks=[int(r["world"]) for r in rows]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    pattern = "".join(f"{i}."+("torch" if i==4 else "iron_nugget")+"=1|" for i in range(9))
    for r in rows:
        assert r["mode"]=="survival" and r["hp"]=="20.0"
        inventory="".join(r[k] for k in ("press","wheel","box","bag"))
        def n(item):
            return sum(map(int,re.findall(r"\."+item+r"=(\d+)\|",inventory)))
        assert n("iron_nugget")+8*n("lantern")==16 and n("torch")+n("lantern")==2
        if 377<=int(r["step"])<=554:
            assert r["press"]==pattern
    assert rows[-1]["box"]=="0.lantern=1|" and rows[-1]["press"]=="-"
    assert rows[-1]["bag"]=="3.iron_nugget=8|4.torch=1|"
    disk=text(build+"-disk.txt")
    assert 'Recipe: "minecraft:lantern"' in disk and 'id: "minecraft:lantern", Count: 1b' in disk
    print(build,len(rows),ticks[0],ticks[-1])
    return [s for s,_ in groupby((r["press"],r["box"],r["bag"]) for r in rows)]


def aboard():
    assert card("press159",True)==card("narrow",True)==[8]
    log=text("aboard.txt").splitlines()
    assert not any(" miss " in s for s in log)
    assert len([s for s in log if " tap " in s])==11
    ticks=[s.split() for s in log if " state " in s]
    assert [int(r[2]) for r in ticks]==list(range(11076,11441))
    assert [key for key,_ in groupby(r[9] for r in ticks)]==["true","false","true"]
    for r in ticks:
        assert r[6:9]==["true","20.0","survival"]
        inventory="".join(r[10:13])
        def n(item):
            return sum(map(int,re.findall(r"\."+item+r"=(\d+)\|",inventory)))
        assert n("iron_nugget")+8*n("lantern")==24 and n("torch")+n("lantern")==3
        assert n("glow_berries")==n("link_rule")==n("cooked_salmon")==1
        if 365<=int(r[0])<=405:
            assert r[10].count(".iron_nugget=1|")==8 and "4.torch=1|" in r[10]
    assert ticks[-1][10]=="-" and ticks[-1][12]=="0.lantern=1|"
    before,after=text("aboard-disk.txt").split("Whitecap60\n")[1:]
    assert 'Items: []' in before.splitlines()[0] and before.count('id: "minecraft:lantern"')==1
    assert after.count('id: "minecraft:lantern", Count: 1b')==2
    assert 'Recipe: "minecraft:lantern"' in after and 'id: "minecraft:iron_nugget", Count: 8b' in after
    print("T60",len(ticks),"ticks")


if __name__=="__main__":
    assert check("before")==check("after")
    def saved(build):
        return re.sub(r"(Clock|Time): \d+L", r"\1", text(build+"-disk.txt"))
    assert saved("before")==saved("after")
    aboard()
