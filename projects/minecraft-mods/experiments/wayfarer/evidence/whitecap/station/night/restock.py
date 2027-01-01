"""Use a real berth vacancy and the returning swimmer's spares. Audit both ends and menu locks."""
from itertools import groupby
import gzip,json
from pathlib import Path

root=Path(__file__).resolve().parent
def inspect():
    with gzip.open(root/'t101.txt.gz','rt',encoding='utf-8') as f:
        rows=[r.split()[2:] for r in f if r.strip()]
    get=lambda kind:[r[1:] for r in rows if r[0]==kind]
    read=lambda key:json.loads((root/(key+'.json')).read_text(encoding='utf8'))
    a,b=read('ladder100'),read('ladder101')
    for key in ('mode','lamp','ladder','beam'):
        assert a[key]==b[key]
    assert b['feet'][1]==70 and b['mode']==0 and not get('FAIL')
    pier,tide=get('pier'),get('tide')
    assert [int(t[0]) for t in tide]==list(range(int(tide[0][0]),b['time']))
    assert [t[0] for t in tide]==[p[0] for p in pier]
    assert [r[0] for r in get('OK')]==['ashore','aboard','ashore']
    assert len(get('swap'))==1 and [r[1:4] for r in get('RMB')]==[
        ['12,','70,','-103'],['-28669943,','121,','12290064'],['12,','70,','-103']]
    assert all(t[5]=='20.0' and t[10:14]==['true','13','12','0'] and t[15:17]==['true','15'] for t in tide)
    assert any(t[8]=='true' for t in tide) and any(t[9]=='true' for t in tide)
    assert tide[-1][6:9]==['300','false','false'] and min(int(t[6]) for t in tide)>0
    assert all(p[3]=='2' and p[7:]==['5','0'] for p in pier)
    stock=[tuple(map(int,p[4:7])) for p in pier]
    assert [k for k,g in groupby(stock)]==[(1,0,2),(1,2,0),(2,1,0)]
    deposit=stock.index((1,2,0))
    send=stock.index((2,1,0))
    assert [k for k,g in groupby(t[17] for t in tide)]==['false','true','false','true','false','true','false']
    assert [k for k,g in groupby(t[18] for t in tide)]==['false','true','false','true','false']
    close=next(i for i in range(deposit,len(tide)) if tide[i][18]=='false')
    assert 60<=close-deposit and close<=send
    assert all(t[17:19]==['true','true'] for t in tide[deposit:close])
    assert tide[send][17:19]==['false','false']
    old=read('route100')
    old['ship_items'][0]['Count']=2
    old['quay_items']=[dict(Slot=0,id='minecraft:lantern',Count=1)]
    old['offhand']=[]
    assert read('route101')==old
    assert b['inventory']==[v for v in a['inventory'] if v['Slot']!=-106]
    assert len((root/'items101.txt').read_text().splitlines())==1
    print(len(tide),'ticks, deposit, close, receipt',*[tide[i][0] for i in (deposit,close,send)])
    print('post deposit lock',close-deposit,'ticks; min air',min(int(t[6]) for t in tide))

if __name__=='__main__':
    inspect()
