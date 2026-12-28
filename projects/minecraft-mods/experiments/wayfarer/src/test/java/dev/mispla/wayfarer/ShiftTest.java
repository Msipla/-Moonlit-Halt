package dev.mispla.wayfarer;

import dev.mispla.wayfarer.Hull.Mode;
import net.minecraft.nbt.CompoundTag;

final class ShiftTest {
    private static void require(boolean ok,String item){
        if(!ok)throw new AssertionError(item);
    }
    static void check(){
        int paths=0,frames=0;
        for(Mode a:Mode.values())for(Mode b:Mode.values()){
            if(a==b)continue;
            var m=new Shift(a,b,1200000000L,false);
            var tag=new CompoundTag();m.write(tag);
            require(m.equals(Shift.read(tag,a,Design.CUSTOM)),"clock roundtrip");
            require(Shift.read(tag,b,Design.CUSTOM)==null,"no second latch");
            require(Shift.read(new CompoundTag(),a,Design.CUSTOM)==null,"legacy save");
            var first=Shift.Rig.locked(a);var last=Shift.Rig.locked(b);
            require(first.equals(Shift.Rig.sample(m,0)),"start "+a);
            var end=Shift.Rig.sample(m,1);
            require(Math.abs(end.reach()-last.reach())<.0001 && Math.abs(end.rise()-last.rise())<.0001
                && end.tilt()==last.tilt() && end.wheel()==last.wheel() && end.wing()==last.wing()
                && end.floatBox()==last.floatBox() && end.plane()==last.plane(),"lock "+b);
            for(int i=0;i<=Shift.TICKS;i++){
                long now=m.start()+i;
                Shift back=m.reverse(now);
                require(back.equals(back.reverse(now+1)),"repeat brake");
                require(!back.finished(now+i-1)||i==0,"early return");
                require(back.finished(now+i),"reverse lock");
                for(int k=0;k<=i;k++){
                    float t=m.position(now-k);
                    require(Math.abs(t-back.position(now+k))<.00001,"path symmetry");
                    var arm=Shift.Rig.sample(m,t);
                    require(arm.reach()>1 && arm.reach()<3.5 && arm.tilt()>=0 && arm.tilt()<=90,"reach");
                    require(arm.wheel()+arm.wing()+arm.plane()+arm.floatBox()<=1,"tools overlap");
                    frames++;
                }
            }
            paths++;
        }
        var rows=Chassis.find((x,z)->x>=-4&&x<=5&&Math.abs(z)<=3);
        require(rows.size()==2 && rows.get(0).equals(new Chassis.Row(-4,5,-2))
            && rows.get(1).equals(new Chassis.Row(-4,5,2)),"asymmetric chassis");
        require(Chassis.find((x,z)->x==0).isEmpty(),"thin keel");
        require(Chassis.find((x,z)->Math.abs(x)<2&&Math.abs(z)<2).size()==1,"compact base");
        System.out.println("Shift checks passed: "+paths+" paths, "+frames+" reversal samples, clock and old saves");
    }
}
