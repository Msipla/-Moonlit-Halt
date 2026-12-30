package dev.mispla.wayfarer;

import net.minecraft.core.Direction;

final class SignalGaugeTest {
    static void check(){
        int n=0;
        for(int mark=0;mark<=15;mark++)for(int input=0;input<=15;input++){
            if(SignalGauge.matches(mark,false,input)!=(input>0&&input==mark)
                ||SignalGauge.matches(mark,true,input)!=(mark>0&&mark<=input))
                throw new AssertionError("wrong level "+mark+" / "+input);
            n+=2;
        }
        for(Direction front:Direction.Plane.HORIZONTAL)for(boolean lit:new boolean[]{false,true}){
            for(var side:Direction.values()){
                int power=SignalGauge.output(front,lit,side.getOpposite());
                if(power!=(lit&&side==front?15:0))throw new AssertionError("leak "+side);
                n++;
            }
        }
        System.out.println("Gauge passed: "+n+" level and output cases");
    }
}
