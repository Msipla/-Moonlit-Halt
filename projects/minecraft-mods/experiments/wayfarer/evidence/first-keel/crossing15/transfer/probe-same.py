"""Compare uncompressed test-mod contents, ignoring ZIP metadata, outside the product."""
import sys,zipfile,hashlib
with zipfile.ZipFile(sys.argv[1]) as a,zipfile.ZipFile(sys.argv[2]) as b:
    assert set(a.namelist())==set(b.namelist())
    for n in sorted(a.namelist()):
        assert a.read(n)==b.read(n),n
        if n.endswith('.class'):
            print(hashlib.sha256(a.read(n)).hexdigest(),n)
