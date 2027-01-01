"""Trace the jetty walk, the blind drives, the dimmed lamps and cabinet access."""
import gzip, json, sys
from itertools import groupby
from pathlib import Path

root=Path(__file__).resolve().parent

def replay(n):
    with gzip.open(root/f't{n}.txt.gz','rt',encoding='utf-8') as file:
        events=[line.split()[2:] for line in file if line.strip()]
    data=lambda key:[a[1:] for a in events if a[0]==key]
    room=json.loads((root/f'room{n}.json').read_text(encoding='utf-8'))
    walk=data('walk')
    print('Problems',data('FAIL'))
    assert room['mode']==0 and not room['changes'] and room['stairs']==27
    assert int(data('shore')[0][0])==room['cells']
    assert int(data('ready')[0][2])==room['air']+room['stairs']
    assert len(walk)>1200 and not data('FAIL')
    assert [int(r[0]) for r in walk]==list(range(int(walk[0][0]),room['time']))
    assert all(r[5:9]==['20.0','false','300','0'] and r[14]=='true' for r in walk)
    assert all('3' not in r[9] for r in walk)
    assert [a[1] for a in data('arrive') if a[1] in ('hall','jetty','stairs','gallery','rise','jetty2','home')]==[
        'hall','jetty','stairs','gallery','rise','jetty2','home']
    assert float(walk[0][3])==float(walk[-1][3])==70
    assert min(float(r[3]) for r in walk)==60 and room['feet'][1]==70
    assert [r[1:4] for r in data('RMB')][:4]==[['26,','62,','-69']]*3+[['26,','60,','-69']]
    assert [k for k,g in groupby(r[13] for r in walk)]==['false','true','false']
    assert all(r[9:11]==['1111111','0111110'] for r in walk[-300:])
    assert len(room['circuit'])==14
    for x,y,properties in room['circuit']:
        assert properties['facing']=='north'
        if y==62:
            assert properties['stage']=='1'
        elif x in (20,26):
            assert properties['light']=='0'
        else:
            assert properties['folded']=='true'
    before=walk[200]
    assert before[9:11]==['0000000','2000002']
    assert all(int(before[i])>int(walk[-1][i]) for i in (11,12))
    assert len((root/f'items{n}.txt').read_text(encoding='utf-8').splitlines())==1
    print(n,len(walk),'dry ticks',room['air']+27,'samples per tick, light',before[11:13],walk[-1][11:13])
    print('cabinet ticks',sum(r[13]=='true' for r in walk))
    print('settled states',[(k,next(g)[0]) for k,g in groupby(
        (r for r in walk if r[9] in ('0000000','1111111')),key=lambda r:r[9])])

if __name__=='__main__':
    for number in sys.argv[1:]:
        replay(number)
