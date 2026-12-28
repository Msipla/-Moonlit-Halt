package dev.mispla.wayfarer;

import static dev.mispla.wayfarer.Telegraph.*;
import static dev.mispla.wayfarer.Telegraph.Control.*;

final class TelegraphTest {
    private static void require(boolean ok,String item){
        if(!ok)throw new AssertionError(item);
    }
    private static void ray(double x,double y,double z,Control expected){
        for(double back:new double[]{1.54,1.65,1.75,1.9,2.05}){
            var eye=new net.minecraft.world.phys.Vec3(.5,1.27,back);
            var at=new net.minecraft.world.phys.Vec3(x/16,y/16,z/16);
            var hit=Helm.DESK.clip(eye,eye.add(at.subtract(eye).scale(2)),net.minecraft.core.BlockPos.ZERO);
            require(hit!=null && Helm.pick(hit)==expected,"crouch ray "+back+" "+expected+" got "+(hit==null?"miss":Helm.pick(hit)));
        }
    }
    static void check(){
        ray(14.6,11.86,8.5,RISE);
        ray(14.6,11.2,10.5,DESCEND);
        ray(14.6,10.1,12.9,BRAKE);
        ray(12.16,13,11.3,UP);
        ray(10.2,13,11.3,DOWN);
        ray(2,12,12.35,PORT);
        ray(7.5,12,12.35,STARBOARD);
        require(pick(2,12,15)==PORT && pick(7,10,10)==STARBOARD,"wheel");
        require(pick(10,12,14)==DOWN && pick(12,12,13)==UP && pick(14,10,12)==BRAKE,"handles");
        require(pick(14.5,11.85,8.5)==RISE && pick(14.5,11.17,10.5)==DESCEND,"trim");
        for(var mode:Hull.Mode.values()){
            boolean vertical=mode==Hull.Mode.AIR||mode==Hull.Mode.DIVE;
            require(RISE.available(mode)==vertical && DESCEND.available(mode)==vertical && BRAKE.available(mode),"mode lock");
        }
        require(pick(15,10,7)==null&&pick(4,2,9)==null&&pick(10,14,5)==null
                &&pick(Double.NaN,10,11)==null&&pick(17,10,10)==null,"excluded surfaces");
        require(wheelOrder(-6)==22&&wheelOrder(21)==23&&wheelOrder(-22)==24
                &&wheelOrder(35)==25&&wheelOrder(-5)==-1,"rim travel");
        for(int i=0;i<7;i++)require(slot(129+i*24)==i && slot(152.999+i*24)==i,"notch "+i);
        var c=new Contact();
        require(c.press(UP,60)&&!c.press(UP,64)&&!c.press(UP,68)&&!c.press(DOWN,72)
                &&c.press(BRAKE,73)&&c.press(DOWN,82)&&c.press(DOWN,1),"held use");
        require(rudder(-.53)==127&&rudder(.53)==-127&&rudder(0)==0,"handedness");
        for(int i=-127;i<=127;i++)require(Math.abs(fraction((byte)rudder(-.53*i/127))-i/127f)<.0001,"wire "+i);
        for(var mode:Hull.Mode.values())require(dial(0,mode)==0&&dial(99,mode)==1,"dial range");
        var a=new Motion();var b=new Motion();
        a.update(0,0,0,0,359);b.update(0,0,0,0,359);
        for(int i=1;i<=40;i++){
            b.update(i*.25,1,3,.7f,1);
            require(b.bearing()>358||b.bearing()<2,"north");
            if(i%4!=0)continue;
            a.update(i*.25,1,3,.7f,1);
            a.update(i*.25,-1,-2,.1f,180);
            require(a.wheel()>0&&Math.abs(a.wheel()-b.wheel())<.001&&Math.abs(a.speed()-b.speed())<.001
                &&Math.abs(a.lever()-b.lever())<.001&&Math.abs(a.bearing()-b.bearing())<.001,"subframes "+i);
        }
        a.reset();a.update(10,-1,-2,0,90);
        require(a.wheel()==-112&&a.lever()==-2&&a.bearing()==90,"change of vessel");
        a.update(80,0,0,0,20);
        require(a.wheel()==0&&a.lever()==0&&a.bearing()==20,"sleep");
        System.out.println("Telegraph checks passed: 35 crouch rays, controls, held use, 255 rudder values, subframes, north crossing and reset");
    }
}
