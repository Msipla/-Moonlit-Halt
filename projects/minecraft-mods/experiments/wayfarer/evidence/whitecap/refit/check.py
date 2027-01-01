from pathlib import Path
def rows(n):
    return [s.split()[2:] for s in Path(__file__).with_name(f't{n}.txt').read_text(encoding='utf8').splitlines() if s]
prep,cold,walk=map(rows,(46,51,53))
assert [r[1] for r in prep if r[0]=='RMB']==['259','364']
assert [r[1:] for r in prep if r[0]=='FAIL']==[['order','422'],['order','552']]
assert [r[1] for r in prep if r[0]=='inspect' and r[4:6]==['null','136']]==['422','552','687']
assert len([r for r in cold if r[0]=='notice' and '登录位置' in ''.join(r)])==2
entry=[r for r in cold if r[0]=='entry']
assert [float(entry[i][3].strip(',')) for i in (0,22,124)]==[77,74,74]
assert entry[-1][5:7]==['true','true']
assert not any(r[0] in ('setup','FAIL') for r in walk)
assert [r[1] for r in walk if r[0]=='arrive']==list('0123456')
assert [r[5] for r in walk if r[0]=='walk' and r[1] in ('168','180','234')]==['0','1','2']
assert [r[3] for r in walk if r[:2]==['OK','survey']]==['false','true','false']
assert sum(r[:2]==['OK','post'] for r in walk)==6
print('two replacements, protected stops, cold fall and pickup with lift return verified')
