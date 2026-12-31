"""Check the two port layouts in a development jar, with nbtlib. No world access."""
from zipfile import ZipFile
from pathlib import Path
import gzip,sys,io,nbtlib
jar=Path(sys.argv[1])
expected={'wayfarer:berth_lamp':(12,70,-18),'minecraft:barrel':(12,70,-15),
          'wayfarer:pattern_press':(13,70,-15),'wayfarer:carousel':(14,70,-15)}
with ZipFile(jar) as z:
    for name,origin,total in [('awning',(12,67,-18),98),('lantern',(12,63,-24),2081)]:
        blob=z.read('data/wayfarer/structures/'+name+'.nbt')
        data=nbtlib.File.parse(io.BytesIO(gzip.decompress(blob)))
        assert len(data['blocks'])==total and not data.get('entities')
        seen=set()
        for b in data['blocks']:
            state=data['palette'][int(b['state'])]
            key=str(state['Name'])
            if key not in expected:continue
            assert key not in seen and state['Properties']['facing']=='west'
            assert not b.get('nbt')
            assert tuple(x+int(y) for x,y in zip(origin,b['pos']))==expected[key]
            seen.add(key)
        assert seen==expected.keys()
        print(name,total,'blocks, four port fixtures with matching positions and no block data, facing west')
