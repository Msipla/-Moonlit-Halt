"""Account for every survival inventory slot in the blocked return experiment."""
import re
from retry import LOAD, read, same_copy, saved, series, waiting


def backpack(base):
    rows = same_copy(base,"bag")
    assert series(rows,"job")==["OUT","IDLE","OUT","IDLE"]
    assert series(rows,"tray")==[LOAD,"-",LOAD,"-"]
    assert all(r["port"]==r["motion"]==r["travel"]=="0" and r["wheel"]==base["wheel"] for r in rows)
    # Expected contents are full snapshots, including the twenty-seven main slots.
    slots = {i:"cobblestone=64" for i in range(36)}
    slots.update({2:"船炭=63", 3:"link_rule=1", 4:"iron_nugget=1", 6:"cut_copper=1",
                  7:"船煤=64", 8:"polished_andesite=1"})
    events = [s for s in read("bag","inputs").splitlines() if " RAY " in s]
    changes = [(), (), (8,None), (8,"船煤=1"), (7,"船煤=63"), (6,None), (), (7,"船煤=64")]
    assert len(events)==len(changes)
    samples = [slots.copy()]
    for event, change in zip(events,changes):
        if not change:
            continue
        i, value = change
        if value is None:
            amount, block, result = event.split()[-3:]
            assert result=="SUCCESS" and slots.pop(i)==f"{block}={amount}"
        else:
            slots[i] = value
        samples.append(slots.copy())

    def decode(data):
        return {int(k):v for k,v in re.findall(r"(\d+)\.([^|]+)\|", data)}

    assert [decode(bag) for bag in series(rows,"bag")]==samples
    assert [len(v) for v in samples]==[36,35,36,36,35,35]
    # A right click with full hands at 36/36 must not cancel an active delivery.
    for row in rows:
        if int(row["step"]) < int(events[2].split()[0]):
            assert row["job"]=="OUT" and row["tray"]==LOAD and row["bag"]==rows[0]["bag"]
    world = read("bag","world")
    assert "floor minecraft:polished_andesite minecraft:cut_copper" in world
    assert "bag slots 35\n" in world
    assert re.findall(r'held .*Slot: (\d+)b, .*Count: (\d+)b, .*"text":"(.*?)"',world)==[
        ("2","63","船炭"),("7","64","船煤"),("8","1","船煤")]
    saved("bag",tray=False,wheel=1,bag=2)


if __name__=="__main__":
    backpack(waiting())
