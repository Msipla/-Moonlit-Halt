from pathlib import Path
data=[s.split()[2:] for s in Path(__file__).with_name('t49.txt').read_text(encoding='utf8').splitlines() if s]
by=lambda tag:[s[1:] for s in data if s[0]==tag]
assert not by('FAIL') and len(by('RMB'))==6
assert [s[2] for s in by('OK') if s[0]=='span' and s[2]==s[-1]]==list('301020')
assert len([m for m in by('notice') if m[-1]=='确认接岸再走'])==3
a=by('walk')
assert [int(s[0]) for s in a]==list(range(588,699))
assert all(s[5:7]==['false','20.0'] for s in a)
for field,name in enumerate(['x','y','z'],1):
    values=[float(s[field]) for s in a]
    print(name,values[0],min(values),max(values),values[-1])
assert any(float(s[1])>13 and s[-1]=='false' and s[4]=='true' for s in a)
assert a[-1][-1]=='true' and float(a[-1][1])<8.2
print('on ground',sum(s[4]=='true' for s in a),'of',len(a))
