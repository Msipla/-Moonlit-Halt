package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Pick only exposed stone along the side, then follow the same return and crafting steps. */
public class ReturnCut extends Quarry {
    @Override void run(Minecraft c){
        if(stage!=0||!boot||c.player==null||c.level==null||c.screen!=null||age<33){
            super.run(c);return;
        }
        var p=c.player;
        age++;step++;
        drive(c,false,false);
        if(!p.isAlive()||p.getHealth()<17||p.isInWater()||age>420){
            stop(c,"side stopped");return;
        }
        if(!p.onGround()||age<72)return;
        int pick=slot(c,Items.STONE_PICKAXE);
        if(pick<36||p.getBlockY()!=70||p.getBlockX()!=-44||p.getBlockZ()>-265||p.getBlockZ()<-266){
            stop(c,"check corner");return;
        }
        p.getInventory().selected=pick-36;
        if(stone(c)>=8){next(4);return;}
        for(int off:new int[]{2,1})for(int dx:new int[]{1,-1})for(int h:new int[]{1,0}){
            var b=corner.offset(dx,h,-off);
            if(!c.level.getBlockState(b).is(Blocks.STONE))continue;
            var hit=aim(c,Vec3.atCenterOf(b));
            if(hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(b))continue;
            if(!b.equals(last)){last=b;log("side "+b+" held="+stone(c));}
            drive(c,false,true);return;
        }
        if(age>190)stop(c,"no more exposed stone");
    }
}
