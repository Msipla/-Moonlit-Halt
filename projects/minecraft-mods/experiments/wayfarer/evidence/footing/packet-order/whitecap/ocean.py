from nbtlib import *
from pathlib import Path
import zipfile,io,gzip
with zipfile.ZipFile('original/Wayfarer-Workshop.zip') as z:
 f=File.parse(io.BytesIO(gzip.decompress(z.read("Wayfarer-Workshop/level.dat"))))
d=f["Data"]
for item in ("Player","DragonFight","CustomBossEvents","ScheduledEvents","WanderingTraderId"):d.pop(item,None)
d['LevelName']=String('Whitecap')
d['WorldGenSettings']['dimensions']['minecraft:overworld']['generator']['settings']['layers']=List[Compound]([Compound({'block':String('minecraft:'+block),'height':Int(h)}) for block,h in [('bedrock',1),('dirt',99),('water',32)]])
for i,v in zip("XYZ",[0,69,4]):d["Spawn"+i]=Int(v)
for k in ['doDaylightCycle','doWeatherCycle','doMobSpawning','doInsomnia']:d['GameRules'][k]=String('false')
d['DayTime']=Long(4500)
Path('template/Whitecap').mkdir(exist_ok=True,parents=True)
f.save("template/Whitecap/level.dat",gzipped=True)
