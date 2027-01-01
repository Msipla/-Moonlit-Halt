"""Check crossing.21 against the archived inputs of the original trials."""
import sys
from pathlib import Path

folder = Path(__file__).resolve().parent
sys.path.insert(0, str(folder.parent))
from crossing19 import dive, entry


def replay(n):
    if n == '78':
        assert entry.entry(n, folder)
        assert dive.replay(n, folder=folder)
    else:
        raise ValueError(n)
    print('T' + n, 'passed')


if __name__ == '__main__':
    for number in sys.argv[1:] or ['78']:
        replay(number)
