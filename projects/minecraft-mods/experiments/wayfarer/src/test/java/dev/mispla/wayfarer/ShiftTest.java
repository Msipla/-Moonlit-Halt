package dev.mispla.wayfarer;

import dev.mispla.wayfarer.Hull.Mode;
import net.minecraft.nbt.CompoundTag;

final class ShiftTest {
    private static void require(boolean ok,String item){
        if(!ok)throw new AssertionError(item);
    }
    private static void transfer(Shift s){
        var stroke=new Transfer(65.5,66.5);
        boolean up=s.to()==Mode.AIR;
        require(stroke.goal(s)==(up?66.5:65.5),"transfer goal");
        for(int i=0;i<=s.ticks();i++){
            long now=s.start()+i;
            var reverse=s.reverse(now);
            var hold=s.pause(now);
            var frozen=new CompoundTag();hold.write(frozen);
            require(hold.equals(Shift.read(frozen,s.from(),Design.CUSTOM)),"frozen phase packet");
            require(hold.position(now+27)==s.position(now)&&!hold.finished(now+27),"freeze while load shifts");
            require(hold.resume(now+27).position(now+27)==s.position(now),"resume without jump");
            require(hold.reverse(now+27).position(now+27)==reverse.position(now),"brake during hold");
            float p=s.position(now),air=s.flight(p);
            var rig=RigMotion.sample(s.from(),s,p);
            if(rig.stowed()>0)require(rig.clutch()>.999f,"no fold before thrust");
            if(air<.51)require(stroke.position(air)==stroke.ground(),"no lift before wind-up");
            require(stroke.goal(s)!=stroke.goal(reverse),"brake selects source latch");
            for(var motion:new Shift[]{s,reverse}){
                double target=stroke.command(motion,air);
                require(target>=stroke.ground()&&target<=stroke.hover(),"within cleared shaft");
                require(!stroke.waitForHull(motion,air,stroke.goal(motion),0),"release latch at rest");
                if(stroke.rising(motion)&&air>=.66)require(stroke.waitForHull(motion,air,65.5,0),"slow lift");
                if(!stroke.rising(motion)&&air<=.54)require(stroke.waitForHull(motion,air,66.5,0),"slow descent");
            }
        }
    }
    static void check(){
        int paths=0,frames=0;
        for(Mode a:Mode.values())for(Mode b:Mode.values()){
            if(a==b)continue;
            var m=new Shift(a,b,1200000000L,false);
            if(m.groundFlight())transfer(m);
            else require(m.ticks()==52,"retain other strokes");
            var tag=new CompoundTag();m.write(tag);
            require(m.equals(Shift.read(tag,a,Design.CUSTOM)),"clock roundtrip");
            require(Shift.read(tag,b,Design.CUSTOM)==null,"no second latch");
            require(Shift.read(new CompoundTag(),a,Design.CUSTOM)==null,"legacy save");
            var first=Shift.Rig.locked(a);var last=Shift.Rig.locked(b);
            require(first.equals(Shift.Rig.sample(m,0)),"start "+a);
            var end=Shift.Rig.sample(m,1);
            require(end.equals(last),"lock "+b);
            require(m.load(0,false)==0&&m.load(1,false)==0,"quiet end stops");
            var prev=first;
            for(int i=1;i<=m.ticks()*4;i++){
                float fraction=i/(4f*m.ticks());
                var arm=Shift.Rig.sample(m,fraction);
                require(m.load(fraction,false)>=0 && m.load(fraction,false)<=1,"servo load");
                require(Math.abs(Math.hypot(arm.reach(),arm.rise())-arm.length())<.0001,"rigid spar");
                require(1.18f-arm.middle()>=.18f && arm.middle()+1.12f-(arm.length()-1.08f)>=.10f,"sleeves engaged");
                require(arm.ramLength()>.69f && arm.ramLength()<1.22f,"piston stroke");
                require(Math.abs(arm.length()-prev.length())<.036f && Math.abs(arm.pitch()-prev.pitch())<3f &&
                    Math.abs(arm.yaw()-prev.yaw())<3f && Math.abs(arm.shoulder()-prev.shoulder())<1,"no frame step");
                require(arm.bolt()>=-.0001 && arm.bolt()<=1.0001,"bolt");
                require(arm.yaw()<.01f || arm.pitch()<.01f || arm.length()>2.4f,"clearance");
                prev=arm;
            }
            for(int i=0;i<=m.ticks();i++){
                long now=m.start()+i;
                Shift back=m.reverse(now);
                require(back.equals(back.reverse(now+1)),"repeat brake");
                require(!back.finished(now+i-1)||i==0,"early return");
                require(back.finished(now+i),"reverse lock");
                for(int k=0;k<=i;k++){
                    float t=m.position(now-k);
                    require(Math.abs(t-back.position(now+k))<.00001,"path symmetry");
                    var arm=Shift.Rig.sample(m,t);
                    var rev=Shift.Rig.sample(back,back.position(now+k));
                    require(Math.abs(arm.reach()-rev.reach())<.0001 && Math.abs(arm.rise()-rev.rise())<.0001
                        && Math.abs(arm.pitch()-rev.pitch())<.0003 && Math.abs(arm.yaw()-rev.yaw())<.0003,"joint retrace");
                    frames++;
                }
            }
            var clock=new ShiftClock();
            double time=m.start()+15;
            for(int i=0;i<20;i++){
                time+=.25;
                float t=clock.sample(m,time);
                require(Math.abs(t-m.position(time))<.00001,"steady clock");
                require(t==clock.sample(m,time),"same frame in helm");
            }
            float before=clock.sample(m,time);
            time+=2.4;
            float slow=clock.sample(m,time);
            require(slow>=before && (slow-before)*m.ticks()<1,"single frame hitch");
            require(slow==clock.sample(m,time-.25),"clock correction");
            for(int i=0;i<24;i++)clock.sample(m,time+=.25);
            require(Math.abs(clock.sample(m,time)-m.position(time))<.0001f,"lag repaid");
            var back=m.reverse((long)time);
            float high=clock.sample(m,time);
            for(int i=0;i<32;i++){
                float low=clock.sample(back,time+=.25);
                require(low<=high && high-low<.021,"brake retrace");
                high=low;
            }
            require(Math.abs(clock.sample(back,time+9)-back.position(time+9))<.0001,"off camera");
            paths++;
        }
        var rows=Chassis.find(-30,31,-40,41,(x,z)->x>=-4&&x<=5&&Math.abs(z)<=3);
        require(rows.size()==2 && rows.get(0).equals(new Chassis.Row(-4,5,-2))
            && rows.get(1).equals(new Chassis.Row(-4,5,2)),"asymmetric chassis");
        require(Chassis.find(-30,31,-40,41,(x,z)->x==0).isEmpty(),"thin keel");
        require(Chassis.find(-30,31,-40,41,(x,z)->Math.abs(x)<2&&Math.abs(z)<2).size()==1,"compact base");
        System.out.println("Shift checks passed: "+paths+" paths, "+frames+" reversal samples, clock and old saves");
    }
}
