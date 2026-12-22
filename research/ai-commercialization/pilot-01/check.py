from reconcile import run,read
import tempfile,pathlib,csv
with tempfile.TemporaryDirectory() as d:
 p=pathlib.Path(d)/'test.csv'
 run('A.csv','B.csv',p)
 assert p.read_bytes()==pathlib.Path('result.csv').read_bytes()
 rows=list(csv.reader(p.read_text(encoding='utf-8-sig').splitlines()))[1:]
 assert rows[1]==['金额不同','001','2','1001','3','1000','-1']
 assert sorted(int(r[2]) for r in rows if r[2])==list(range(2,8))
 assert sorted(int(r[4]) for r in rows if r[4])==list(range(2,6))
 try: run('A.csv','B.csv',p)
 except FileExistsError: pass
 else: raise AssertionError
 data='编号,金额\n'+''.join(f'{i},0.01\n' for i in range(3000))
 p.write_text(data,encoding='utf8')
 assert len(read(p))==3000
 for bad in [data+'3000,1','编号,金额\nx,1.005','编号,金额\n=1,0']:
  p.write_text(bad,encoding='utf8')
  try: read(p)
  except ValueError: continue
  raise AssertionError
 print('PASS replay, cent delta, source coverage, no overwrite, limits, precision, invalid key')
