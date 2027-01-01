package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;

/** Pick up the remaining stone by walking a short loop in the two-wide gallery. */
public class WalkBack extends Quarry {
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen!=null||age<26&&stage==0||stage>=4){
            super.run(c);return;
        }
        var p=c.player;
        step++;age++;
        drive(c,false,false);
        if(!p.isAlive()||p.getHealth()<17||p.isInWater()||p.getY()<69.9||age>165){
            stop(c,"stop at turn");return;
        }
        if(!p.onGround())return;
        if(step%8==0)log("walk "+stage+" "+p.position()+" picked="+stone(c));
        switch(stage){
        case 0 -> {
            if(age<65)return;
            if(p.getX()>-44.29)walk(c,90,true);
            else if(p.getDeltaMovement().horizontalDistance()<.03)next(1);
        }
        case 1 -> {
            if(p.getZ()<-264.74)walk(c,0,true);
            else if(p.getDeltaMovement().horizontalDistance()<.03)next(2);
        }
        case 2 -> {
            if(p.getX()<-43.60)walk(c,-90,true);
            else if(p.getDeltaMovement().horizontalDistance()<.03)next(4);
        }
        }
    }
}
