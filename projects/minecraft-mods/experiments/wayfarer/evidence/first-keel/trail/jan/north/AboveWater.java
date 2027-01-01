package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.world.item.Items;

/** Back out by the mined stair. Dig only once dry and centred on the previous lit gallery. */
public final class AboveWater extends SouthCut {
    boolean dry;
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen||stage==9){
            super.run(c);return;
        }
        var p=c.player;
        if(dry){
            var pick=p.getMainHandItem();
            if(stage==2&&pick.is(Items.STONE_PICKAXE)&&pick.getMaxDamage()-pick.getDamageValue()<7){
                stop(c,"save pick");return;
            }
            super.run(c);return;
        }
        if(++step==1)start=System.nanoTime();
        age++;
        if(step>230||!p.isAlive()||p.getHealth()<19||p.isOnFire()||p.getAirSupply()<245
           ||(step>112&&p.isInWater())||p.getY()<41.8||p.getBlockZ()!=-239){
            stop(c,"safety");return;
        }
        if(c.getOverlay()!=null||step<15)return;
        if(step%10==0||step==15)log("retreat "+p.position()+" wet="+p.isInWater()+" air="+p.getAirSupply());
        if(stage==0){
            p.setYRot(-90);p.setXRot(-6);
            if(p.getX()<-50.72){drive(c,true,false);return;}
            drive(c,false,false);
            if(!p.onGround()||p.getDeltaMovement().horizontalDistance()>.025)return;
            if(!p.blockPosition().equals(stair(25))||p.isInWater()||p.getX()<-50.7||p.getX()>-50.3){
                stop(c,"inspect turn");return;
            }
            log("dry turn "+p.position()+" t="+c.level.getGameTime());
            hand(c,Items.STONE_PICKAXE);
            dry=true;ledge=25;lastLight=21;step=0;next(2);
        }
    }
}
