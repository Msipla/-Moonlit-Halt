"""Only on a disposable T87 copy. Move world spawn away from the pier."""
import nbtlib as n, sys, hashlib
from pathlib import Path
file=Path(sys.argv[1])/'level.dat'
if hashlib.sha256(file.read_bytes()).hexdigest()!='f64f60b51995fa815dd04be390f5fd579aa62451eec9fa793ad1a68a7e1dd9b7':
    raise ValueError('Expected the T87 level')
if file.parent.name!='Whitecap90' or file.is_symlink() or file.parent.is_symlink():
    raise ValueError('Copy the stopped world as Whitecap90 first')
old=n.load(file)
assert [int(old['Data']['Spawn'+i]) for i in 'XYZ']==[0,71,4]
old['Data']['SpawnX']=n.Int(512)
old.save(file,gzipped=True)
restored=n.load(file)
assert restored['Data']['SpawnX']==512
print(hashlib.sha256(file.read_bytes()).hexdigest(),'fixture')
