"""Run the counterexamples on the real .23, using .21 and the separate guide as controls."""
from pathlib import Path
import runpy

ROOT=Path(__file__).resolve().parent
checks=runpy.run_path(str(ROOT.parent/'crossing21/check.py'))

if __name__=='__main__':
    data,_=checks['cabinet']['trace']('swap',ROOT)
    keys='front target stroke remaining waiting stopping wheel box bag chute litGauge lit pulse rest type'
    for original in ('crossing21/swap','change/after'):
        print('against',original)
        checks['compare']('swap',original,keys,ROOT)
    # Do not infer a packet's exact phase between consecutive server samples.
    i=next(i for i,r in enumerate(data) if int(r['step'])>575)
    before,after=data[i-1:i+1]
    assert [before['step'],after['step']]==['574','576']
    assert [before['target'],after['target']]==['2','3']
    print('tap at step 575 bracketed by world ticks',before['world'],after['world'])
