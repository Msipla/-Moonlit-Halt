import nbtlib as n
from pathlib import Path
from zipfile import ZipFile
import io,sys,gzip
world=Path("game/saves")/sys.argv[1]
world.mkdir(exist_ok=False)
with ZipFile(sys.argv[2]) as z:
 s=n.File.parse(io.BytesIO(gzip.decompress(z.read('Wayfarer-Lamplight/level.dat'))))
d=s['Data']; d['LevelName']=n.String(sys.argv[1])
d.pop('Player',None)
for a,v in zip('XYZ',[0,71,4]):d['Spawn'+a]=n.Int(v)
d['GameType']=n.Int(1)
d['GameRules']['spawnRadius']=n.String('0')
d['GameRules']['doMobSpawning']=n.String('false')
d['GameRules']['doWeatherCycle']=n.String('false')
d['GameRules']['doDaylightCycle']=n.String('false')
d['DayTime']=n.Long(6000)
f=d['WorldGenSettings']['dimensions']['minecraft:overworld']['generator']['settings']
f['layers'][1]['height']=n.Int(99)
f['layers'][2]=n.Compound(block=n.String('minecraft:water'),height=n.Int(32))
f['biome']=n.String('minecraft:ocean')
s.save(world/'level.dat',gzipped=True)
