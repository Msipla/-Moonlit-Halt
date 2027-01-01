"""Only the two runs with a cleared fixture and explicit key check qualify."""
from pathlib import Path
import sys


def run(path,key_transfer):
    text=Path(path).read_text()
    lines=text.splitlines()
    assert 'FAIL' not in text
    for mark in ('PASS paired','PASS locked source','PASS locked destination',
                 'PASS ungenerated loot','PASS loot table untouched','PASS fixture restored',
                 'PASS key and lock still match','PASS health'):
        assert mark in lines, mark
    def event(prefix):
        rows=[l for l in lines if l.startswith(prefix)]
        assert len(rows)==1,rows
        return rows[0]
    for label in ('PASS shore t=', 'PASS deck t='):
        assert event(label).endswith(' shore=4 deck=0')
    assert event('PASS unlocked t=').endswith(' shore=0 deck=4')
    assert int(event('while holding key ').split()[3])-int(event('matching key held ').split()[3])==42
    assert lines.index('PASS fixture restored')<lines.index(event('matching key held '))<lines.index(event('while holding key '))
    tips=[l for l in lines if l.startswith('overlay ') and '已被上锁' in l]
    print(Path(path).name,'locked overlay count',len(tips))
    print(event('while holding key '))
    print(event('PASS unlocked t='))
    assert ('shore=0 deck=4' if key_transfer else 'shore=4 deck=0') in event('while holding key ')
    if key_transfer: assert len(tips)>1
    else: assert not tips


if __name__=='__main__':
    run(sys.argv[1],True)
    if len(sys.argv)==3:run(sys.argv[2],False)
