package dev.mispla.wayfarer;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import static dev.mispla.wayfarer.Hull.Mode;

final class ApproachTest {
    private static void require(boolean condition,String reason){
        if(!condition)throw new AssertionError(reason);
    }
    static void check(){
        var leg=new Approach(Mode.SEA,70.42,42);
        var t=new CompoundTag();
        require(Approach.read(t)==null,"legacy tag");
        leg.write(t);
        require(leg.equals(Approach.read(t)),"client leg");
        t.putDouble("BerthY",Double.NaN);
        require(Approach.read(t)==null,"bad height");
        require(!leg.settled(70.42,1.1)&&!leg.settled(70.6,0),"do not fold at speed or aloft");
        for(double start:new double[]{32,21,10,3.7,.13,-.11,-3,-12}){
            double y=leg.goal()+start,velocity=0;
            int steps=0;
            // Integrate the same damped controller in three substeps per game tick.
            while(!leg.settled(y,Math.abs(velocity))&&steps++<500){
                double command=leg.command(y);
                require(Math.abs(command-y)<1.441&&Math.abs(command-leg.goal())<Math.abs(y-leg.goal())+1e-6,"bounded lead");
                for(int i=0;i<3;i++){
                    double v=Mth.clamp((command-y)*2.4,-4.5,4.5);
                    velocity+=Mth.clamp((v-velocity)*7.2,-7,7)/60;
                    y+=velocity/60;
                    require((y-leg.goal())*Math.signum(start)>-.03,"overshoot");
                }
            }
            require(steps<500,"convergence");
        }
    }
}
