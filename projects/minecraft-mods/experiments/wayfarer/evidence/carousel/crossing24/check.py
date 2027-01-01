"""Run the original two probes' validators against the untouched crossing.24."""
import csv
import importlib.util
from pathlib import Path
import runpy

ROOT=Path(__file__).resolve().parent
checks=runpy.run_path(str(ROOT.parent/'crossing21/check.py'))


def bakery():
    spec=importlib.util.spec_from_file_location('pies',ROOT.parent/'bakery/check.py')
    pies=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(pies)
    with (pies.ROOT/'stopped.csv').open(encoding='utf-8',newline='') as f:
        last=list(csv.DictReader(f))[-1]
    pies.ROOT=ROOT
    data=pies.trade('tray',last)
    pies.counter(data)
    pies.readback('tray')
    keys='raw rawTurn press minimum reading progress call dish jam wheel clips turn next filter pastry quota stock stamp calls paused box bag'
    checks['compare']('tray','bakery/tray',keys,ROOT)
    with (ROOT/'tray-frames.csv').open(encoding='utf-8',newline='') as f:
        frames=list(csv.DictReader(f))
    index=next(i for i,r in enumerate(frames) if r['output']=='-')
    assert all(r['output']=='14.glass_bottle=1|' for r in frames[:index])
    print('client first clear frame',index,'client step',frames[index]['step'])


def tools():
    data,_=checks['cabinet']['trace']('swap',ROOT,busy_target='3')
    keys='front target stroke remaining waiting stopping wheel box bag chute litGauge lit pulse rest type'
    checks['compare']('swap','crossing23/swap',keys,ROOT)
    checks['compare']('swap','change/after',keys,ROOT)
    i=next(i for i,r in enumerate(data) if int(r['step'])>575)
    assert [(r['step'],r['target'],r['stroke']) for r in data[i-2:i+1]]==[
        ('574','3','1'),('575','3','2'),('576','3','3')]
    assert data[i-1]['world']=='3692' and data[i-1]['wheel']=='1.bread=2|2.torch=63|3.裁霞@21=1|'
    for r in data[i-2:i+1]:
        print('around busy tap',r['step'],r['world'],r['target'],r['remaining'])


if __name__=='__main__':
    bakery()
    tools()
