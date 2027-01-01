"""Check crossing.21 against the archived inputs of the three original trials."""
import sys
from pathlib import Path

folder = Path(__file__).resolve().parent
sys.path.insert(0, str(folder.parent))
from crossing19 import check, dive, entry
from voyage.verify import verify as resume
from verify import test as workshop


def replay(n):
    if n == '78':
        assert entry.entry(n, folder)
        assert dive.replay(n, folder=folder)
    elif n == '79':
        resume(n, folder)
    elif n == '80':
        workshop(n, folder)
        check.fresh(n, folder)
    else:
        raise ValueError(n)
    print('T' + n, 'passed')


if __name__ == '__main__':
    for number in sys.argv[1:] or ['78', '79', '80']:
        replay(number)
