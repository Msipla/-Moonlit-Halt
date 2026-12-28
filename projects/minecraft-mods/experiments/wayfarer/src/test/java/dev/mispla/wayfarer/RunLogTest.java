package dev.mispla.wayfarer;

import static dev.mispla.wayfarer.Hull.Mode.*;

final class RunLogTest {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static void check(){
        var dial=new RunLog();
        for(int i=-127;i<=127;i++)check(Math.abs(RunLog.decode((byte)RunLog.encode(i*.1))-i*.1)<.001,"speed byte");
        for(int i=0;i<=1440;i++){
            double t=i*Math.PI/720;
            float x=(float)(Math.sin(t)*RunLog.CRANK);
            float dy=RunLog.extension(x);
            check(Math.abs(Math.hypot(x,dy)-RunLog.ROD)<1e-5,"pin distance");
            double y=RunLog.CRANK*Math.cos(t)+dy;
            check(y>=1.86&&y<=3.76,"guide travel");
        }
        for(var m:values()){
            dial.reset();
            dial.tick(m,true,0,0,3,0,0);
            check(dial.rpm()>0 && dial.flow()==0,"load before travel");
            for(int i=0;i<250;i++){
                float last=dial.sample(0,1);
                dial.tick(m,true,3,3,3,0,0);
                check(last==dial.sample(1,1)&&dial.sample(0,0)==last,"paper continuity");
                check(dial.rotation(1)-dial.rotation(0)<=19 && dial.rotation(1)>=dial.rotation(0),"flywheel");
                check(!dial.strike()&&dial.loss()==0,"coasting noise");
            }
            check(Math.abs(dial.sample(200,1)-3)<.001,"ring wraps");
            int valves=0;
            for(int i=0;i<30;i++){
                dial.tick(m,true,3,3,-3,0,0);
                if(dial.strike())valves++;
            }
            check(valves==1 && dial.loss()>.95f,"reversal");
            dial.tick(m,false,0,0,0,0,0);
            check(dial.rpm()>0,"coast-down");
            for(int i=0;i<100;i++)dial.tick(m,false,0,0,0,0,0);
            float paper=dial.feed(1);
            check(dial.rpm()==0 && dial.peak()==3 && dial.sample(0,1)==0 && dial.sample(80,1)>2.9,"parked strip");
            dial.tick(m,false,0,0,0,0,0);
            check(paper==dial.feed(.5f),"hold position");
            dial.tick(m,true,1,-1,-1,0,0);
            check(!dial.strike() && dial.peak()==1,"fresh peak in reverse");
            dial.reset();
            dial.tick(m,true,2.5f,0,0,0,-2.5f);
            check((dial.lift()<0)==(m==AIR||m==DIVE),"independent lift");
            check(dial.sample(3,1)==0 && !dial.strike(),"clear history");
        }
        System.out.println("RunLog passed: 4 forms, 1441 crank angles, ring wrap, parked trace, lift, reversal and new keel");
    }
}
