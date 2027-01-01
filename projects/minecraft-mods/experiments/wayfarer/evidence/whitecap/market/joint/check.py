"""Replay recorded successes AND counterexamples with the Python standard library."""
from itertools import groupby
import json
from math import dist
from pathlib import Path

folder = Path(__file__).parent

def read(file):
    return (folder / file).read_text(encoding='utf8')

def rows(number):
    events = [s.split()[2:] for s in read(f't{number}.txt').splitlines()]
    for event, size in [('entry', 125), ('arrival', 105)]:
        assert [int(e[1]) for e in events if e[0] == event] == list(range(1, size+1))
    return events, json.loads(read(f't{number}-after.json'))

def changes(values):
    return [key for key, _ in groupby(values)]

def height(event):
    return float(event[3].rstrip(','))

def verify_fall():
    start = json.loads(read('berth.json'))
    assert start['rider']['LastShipId'] == 3 and start['rider']['OnGround'] == 1
    assert start['floor'][1]['Name'] == 'wayfarer:sun_rug'
    events, saved = rows(37)
    server = {int(e[1]): e for e in events if e[0] == 'entry'}
    assert all(height(server[i]) > 70 and server[i][5] == 'true' for i in range(7, 12))
    assert height(server[16]) > 70 > height(server[15])
    assert server[25][6] == 'false' and height(server[125]) < 64
    assert sum('已回到登录位置' in ' '.join(e) for e in events) == 2
    assert [e[0] for e in events if e[0] not in ('entry','arrival','notice')] == ['FAIL']
    assert saved['pos'][1] < 62 and saved['rider']['Air'] < 150
    assert 'LastShipId' not in saved['rider'] and saved['floor'] == start['floor']
    assert saved['player'] == start['player'] and saved['out']['Items'] == start['out']['Items']
    print('T37 reproduced the fall before provisioning. Saved Y', saved['pos'][1])

stops = ('serve forward passage bay open shore awning first porch kiosk plant fore berries '
         'takeRod turn stalls pair round wheel out order beside aisle collect edge steps fish '
         'rise bend returnRod corner strip walk harvest market in pier lamp fold cargo north lane '
         'cook dinner').split()

def verify_walk(n, folded):
    events, saved = rows(n)
    obs = [e[1:] for e in events if e[0] == 'joint']
    assert [int(r[0]) for r in obs] == list(range(135, 135+len(obs)))
    assert [e[2] for e in events if e[0] == 'arrive'] == stops
    assert [' '.join(e[1:]) for e in events if e[0] == 'FAIL'] == (
        [] if folded else ['bridge fold', 'back with supper'])
    clicks = [e[-1] for e in events if e[0] == 'RMB' and e[2] == '-28669943,']
    assert clicks == ['air', 'air' if folded else 'glow_berries']
    notices = [' '.join(e[2:]) for e in events if e[0] == 'notice']
    assert ('舷桥已收回' in notices) == folded
    assert any('已给 金梭 留位' in msg for msg in notices)
    assert any('蓝圈分拣' in msg for msg in notices)
    assert '送出一件 金梭' in notices
    assert any('已出炉' in msg for msg in notices)
    assert all(len(r) == 25 for r in obs)
    def seq(i):
        return changes(r[i] for r in obs)
    assert seq(5) == ['true','false','true']
    assert seq(6) == ['0','1','2'] + (['1','0'] if folded else [])
    assert seq(7) == ['false','true','false'] + (['true','false'] if folded else [])
    assert all(r[6:8] == ['2','false'] for r in obs if 9.9 < float(r[2]) < 12.1)
    assert seq(8) == ['1','0','1','0'] and seq(9) == ['0','1','0','1']
    assert seq(11) == ['0','1','0','1','0'] and seq(12) == ['1','2']
    assert all(sum(map(int,r[8:12])) == 1 and r[13] == '金梭' for r in obs)
    assert all(r[23:] == ['海盐面包','1'] for r in obs)
    assert any(e[0] == 'swap' and e[2:] == ['0','7','0','air','1','fishing_rod'] for e in events)
    assert seq(15) == ['HERBS','VINE','GOLD','VINE']
    assert seq(16) == ['1','0','1'] and seq(17) == ['1','0']
    assert [e[0] for e in events if e[0] in ('cast','pull','catch')] == ['cast','pull','catch']
    assert seq(14) == ['false','true','false']
    catch, = [e for e in events if e[0] == 'catch']
    assert catch[2] == '1' and catch[3] in ('salmon','cod') and catch[4:] == ['damage','2']
    assert changes(tuple(map(int,r[18:23])) for r in obs) == [
        (0,0,0,1,0), (0,0,0,0,1), (1,0,0,0,1), (0,1,0,0,1), (0,0,1,0,1), (0,0,0,1,1)]
    assert (saved['bridge'] is None if folded else saved['bridge']['Length'] == 2)
    assert saved['plate']['Serving'] == {'id':'minecraft:cooked_salmon','Count':1}
    assert saved['rider']['LastShipId'] == 3 and saved['pos'][1] > 69
    assert sorted((s['id'], s['Count']) for s in saved['player']) == [
        ('minecraft:cooked_'+catch[3],1), ('minecraft:glow_berries',1), ('wayfarer:link_rule',1)]
    assert all(not saved[key]['Items'] for key in ('out','return','stove','dispenser','drop','feed'))
    assert saved['crop']['Properties']['crop'] == 'vine'
    assert saved['store']['Items'] == json.loads(read('berth.json'))['store']['Items']
    wheel = saved['wheel']
    assert wheel['Filtered'] and wheel['ToolRest0'] == {'Type':'minecraft:fishing_rod','Name':'金梭'}
    rod, = wheel['Items']
    assert rod['Slot'] == 0 and rod['id'] == 'minecraft:fishing_rod' and rod['Count'] == 1
    assert rod['tag']['Damage'] == 2 and json.loads(rod['tag']['display']['Name'])['text'] == '金梭'
    assert rod['tag']['Enchantments'] == [{'lvl':3, 'id':'minecraft:lure'}]
    pos = [tuple(map(float, r[2:5])) for r in obs]
    steps = [dist(a,b) for a,b in zip(pos, pos[1:])]
    assert max(steps) < .6 and min(p[1] for p in pos) >= 68.99
    print('T', n, 'stops', len(stops), 'samples', len(obs), 'ticks', len({r[1] for r in obs}),
          'length', round(sum(steps),2), 'max gap', round(max(steps),4), catch[3], 'folded', folded)

verify_fall()
verify_walk(36, False)
verify_walk(38, True)
