"""Read a stopped copy of the lighthouse station (nbtlib, world directory)."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / 'market' / 'joint'))
from disk import block_at, read


def snapshot(world):
    return {
        'landing': block_at(world, 12, 69, -102),
        'cabinet': [dict(block=block_at(world, x, 70, -103), data=read(world, x, 70, -103))
                    for x in range(12, 15)],
        'terrace': [block_at(world, x, 70, -106) for x in range(12, 17)],
    }


if __name__ == '__main__':
    print(json.dumps(snapshot(Path(sys.argv[1])), ensure_ascii=False, indent=2))
