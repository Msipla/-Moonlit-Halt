package dev.mispla.wayfarer;

import static dev.mispla.wayfarer.Hull.Mode.*;
import static dev.mispla.wayfarer.Power.*;

final class RunningGearTest {
    private static void expect(boolean ok,String s){if(!ok)throw new AssertionError(s);}
    static void check(){
        long mask=0;
        for(int n=0;n<16;n++)mask=Light.ROOF.set(mask,n);
        for(int n=0;n<16;n++){
            for(var state:Light.values()){
                long changed=state.set(mask,n);
                for(int k=0;k<16;k++)expect(Light.at(changed,k)==(k==n?state:Light.ROOF),"collector isolation");
            }
        }
        expect(Light.at(-1L,15)==Light.PENDING,"unknown light");
        var gauge=new RunLog();
        gauge.tick(LAND,true,0,0,LAND.speed,0,0);
        expect(gauge.effort(0)==0 && gauge.effort(.5f)>0 && gauge.effort(.5f)<gauge.effort(1),"needle");
        gauge.reset();
        expect(gauge.effort(.5f)==0,"reset needle");
        for(var mode:values())for(int gear=-2;gear<=4;gear++){
            double cap=gear*mode.speed*.25;
            expect(FACTORY.thrust(gear,mode)==cap,"factory velocity");
            expect(new Power(1,0).thrust(gear,mode)==cap*.75,"legacy single motor");
            expect(new Power(0,0).thrust(gear,mode)==0,"removed motor");
            expect(new Power(1,SOLAR|SUN).thrust(gear,mode)==cap,"solar day");
            expect(new Power(1,SOLAR).thrust(gear,mode)==cap*.75,"solar shade");
            expect(new Power(1,STEAM).thrust(gear,mode)==cap*(mode==AIR?.75:1),"steam cap");
            expect(new Power(1,SOLAR|BUILTIN).thrust(gear,mode)==cap,"backup");
            for(int flags=0;flags<16;flags++){
                var set=new Power(16,flags);
                expect(set.thrust(gear,mode)==cap,"no stacking");
                expect((set.takeoff(gear)>1)==((flags&STEAM)!=0 && gear!=0 && Math.abs(gear)<=2),"traction");
            }
        }
        expect(new Power(2,STEAM|SOLAR|SUN).quiet(3) && !new Power(2,STEAM|SOLAR).quiet(3),"mixed source");
        for(int i=-2048;i<=2048;i++){
            double d=Track.LOOP*i/2048,h=.0001;
            var a=Track.at(d);var b=Track.at(d+h);var c=Track.at(d+Track.LOOP);
            expect(Math.abs(a.y()-c.y())<.00001 && Math.abs(a.z()-c.z())<.00001,"loop");
            expect(Math.abs((b.y()-a.y())/h-Math.sin(a.radians()))<.004,"tangent y");
            expect(Math.abs((b.z()-a.z())/h-Math.cos(a.radians()))<.004,"tangent z");
            expect(Math.abs(a.z())<=Track.HALF+Track.RADIUS+.0001 && Math.abs(a.y())<=Track.RADIUS+.0001,"clearance");
        }
        expect(Track.speed(0,.53,3)==-Track.speed(0,.53,-3),"opposite belts");
        var pose=Shift.Rig.locked(LAND);
        for(int i=-31;i<=87;i++){
            float half=(1.64f-Track.FOOT+i*.01f-.26f)*.5f;
            expect(Math.abs(Math.hypot(Track.linkSpan(half),half)-.90)<.00001,"arm length");
            var r=Track.foot(pose,i*.01f);
            expect(Math.abs(r.reach()-pose.reach())<.001 && Math.abs(r.rise()-pose.rise()+i*.01)<.001,"strut stroke");
        }
        for(var mode:values())if(mode!=LAND)for(int i=0;i<=208;i++){
            float t=i/208f;
            float a=Track.stow(new Shift(LAND,mode,0,false),t);
            float b=Track.stow(new Shift(mode,LAND,0,false),1-t);
            expect(Math.abs(a-b)<.0001,"returning rack");
        }
        System.out.println("Running gear passed: 4097 belt poses, opposite tracks, 119 strut heights, 4 forms, hybrid power, 16 independent collectors and dial");
    }
}
