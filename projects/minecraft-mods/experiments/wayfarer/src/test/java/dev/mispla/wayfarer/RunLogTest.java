package dev.mispla.wayfarer;

import static dev.mispla.wayfarer.Hull.Mode.*;

final class RunLogTest {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private static void pendulums(){
        var bell=new CabinSway();
        var centre=new org.joml.Vector3d(-28_669_951.5,71.5,12_290_048.5);
        var idle=new org.joml.Vector3d();
        double x=centre.x,z=centre.z;
        for(int n=0;n<16;n++){
            var q=new org.joml.Quaterniond().rotationY(n*Math.PI/8);
            var run=q.transform(new org.joml.Vector3d(0,0,-4));
            bell.reset();
            bell.sample(run,0,q,centre);
            check(bell.pitch(x,z,1)==0,"no kick on joining a moving cabin");
            for(int i=0;i<4;i++)bell.sample(idle,0,q,centre);
            check(bell.pitch(x,z,1)>2&&Math.abs(bell.roll(x,z,1))<.001,"braking in local coordinates");
            for(int i=0;i<115;i++)bell.sample(idle,0,q,centre);
            check(Math.abs(bell.pitch(x,z,1))<.002,"settled");
            bell.sample(idle,.5,q,centre);
            check(bell.roll(x,z-8,1)>0&&bell.roll(x,z+8,1)<0,"opposite ends of a turning ship");
            check(Math.abs(bell.roll(x,z,1))<.001,"no yaw arm through the centre");
            float last=bell.roll(x,z-8,1);
            bell.sample(idle,.5,q,centre);
            check(last==bell.roll(x,z-8,0),"continuous tick boundary");
            for(int i=0;i<110;i++)bell.sample(idle,.5,q,centre);
            check(bell.roll(x+7,z,1)>3&&bell.roll(x-7,z,1)<-3,"outward deflection");
            check(Math.abs(bell.roll(x+900,z,1))<=23,"long deck limit");
        }
    }
    static void check(){
        pendulums();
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
