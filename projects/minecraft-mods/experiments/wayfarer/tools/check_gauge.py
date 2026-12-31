"""Replay the three page choices and a wheat barrel threshold in the same room."""
import csv
import sys
from pathlib import Path
from itertools import groupby

from check_tidehouse import decode, require

ROOT = Path(__file__).resolve().parents[1] / "evidence/gauge"


def table(name):
    with (ROOT / f"{name}.csv").open(encoding="utf8") as f:
        return list(csv.DictReader(f))


def operations():
    log = (ROOT / "play.txt").read_text(encoding="utf8").splitlines()
    require(not [s for s in log if s.startswith("FAIL")], "probe failure")
    clicks = [s for s in log if s.startswith("click ")]
    require(len(clicks) == 12 and all(s.endswith(" SUCCESS") for s in clicks), "ray interaction")
    require([s[-1] for s in log if s.startswith("OK lectern button")] == list("2213"), "page sequence")
    require("OK dust and paper left" in log and "OK book returned" in log, "inventory")
    require([int(s.split()[1]) for s in log if s.startswith("wheat ")] == [256,192,512,0,256], "loads")
    # level, north/east/west marks, minimum mode on west, lit outputs, three folds and lamp
    expected = [
        ("first",1,(1,0,0),0,"100","0010"),
        ("second",8,(1,8,0),0,"010","1100"),
        ("third",15,(1,8,15),0,"001","1111"),
        ("reopen",8,(1,8,15),0,"010","1100"),
        ("take book",0,(1,8,15),0,"000","1110"),
        ("minimum",3,(1,8,3),1,"001","1111"),
        ("below",2,(1,8,3),1,"000","1110"),
        ("inspect only",2,(1,8,3),1,"000","1110"),
        ("above",5,(1,8,3),1,"001","1111"),
        ("empty",0,(1,8,3),1,"000","1110"),
        ("zero ignored",0,(1,8,3),1,"000","1110"),
        ("reset",0,(1,8,0),0,"000","1110"),
        ("remains off",3,(1,8,0),0,"000","1110"),
    ]
    lines = [s for s in log if s.startswith("read ")]
    require(len(lines) == len(expected), "missing test")
    for line, (tag, value, marks, minimum, lit, joinery) in zip(lines, expected):
        require(line.startswith(f"read {tag} level {value} state ") and "OK " + tag in log, line)
        fields = line.split(" state ")[1].split(" hand ")[0].split()
        require(tuple(map(int, fields[:9:3])) == marks and list(map(int, fields[1:9:3])) == [0,0,minimum], tag)
        require("".join(fields[2:9:3]) == lit and "".join(fields[9:]) == joinery, tag)
    print(f"Verified {len(expected)} room states, book return, four page actions and wheat loads")


def film():
    frames, client = table("frames"), table("client")
    require(len(frames) == len(client) > 0, "ledger length")
    for i, (f,c) in enumerate(zip(frames,client)):
        require(f["frame"] == c["frame"] == str(i) and f["tick"] == c["tick"], i)
        require(float(f["time_ms"]) == float(c["ms"]), i)
        require(not i or float(c["ms"]) > float(client[i-1]["ms"]), i)
    scenes = []
    for clip, group in groupby(frames, key=lambda r:r["clip"]):
        scenes.append(clip)
        rows = list(group)
        t = [float(f["elapsed_ms"]) for f in rows]
        base = float(rows[0]["time_ms"])
        require(all(abs(float(f["time_ms"])-base-v)<.002 for f,v in zip(rows,t)), clip)
        if "--decode" in sys.argv:
            decode(ROOT,clip,t)
    require(scenes == ["letter","table","light","back","store"], scenes)
    keys = ("lit_n","lit_e","lit_w","blind_folded","window_folded","table_folded","red_lamp")
    for step, scene in [(266,"1000010"),(387,"0101100"),(496,"0011111"),(598,"0101100"),
                        (694,"0001110"),(748,"0011111"),(775,"0001110"),(820,"0011111"),(938,"0001110")]:
        require(any(abs(int(c["tick"])-step) < 9 and "".join(c[k] for k in keys) == scene
                    for c in client), step)
    print(f"Checked {len(frames)} client frames in {len(scenes)} clips")


if __name__ == "__main__":
    operations()
    film()
