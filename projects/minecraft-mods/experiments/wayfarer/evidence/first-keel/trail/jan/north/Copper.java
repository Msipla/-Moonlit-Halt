package dev.mispla.wayfarer;

import java.util.LinkedHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Inspect each newly exposed copper face from the dry stair. Keep the tread intact. */
public final class Copper extends SouthCut {
    final LinkedHashSet<BlockPos> edges=new LinkedHashSet<>();
    final BlockPos face=new BlockPos(-52,20,-265);
    BlockPos ore;
    int broken;
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen||stage==9){
            super.run(c);return;
        }
        var p=c.player;
        if(++step==1)start=System.nanoTime();
        age++;
        var bag=p.getInventory();
        if(step>410||p.isInWater()||p.isOnFire()||p.getHealth()<19||!p.isAlive()){
            stop(c,"danger");return;
        }
        if(c.getOverlay()!=null||step<40)return;
        try{
            if(!p.blockPosition().equals(stair(51))||bag.countItem(Items.IRON_INGOT)!=2){
                stop(c,"lost step");return;
            }
            int count=bag.countItem(Items.RAW_COPPER);
            switch(stage){
            case 0 -> {
                hand(c,Items.STONE_PICKAXE);
                edges.add(face);next(1);
            }
            case 1 -> {
                if(age<12)return;
                log("dry "+p.position()+" copper="+count+" broken="+broken);
                if(count>=3||broken>=5){stop(c,"inspect bag");return;}
                ore=null;
                for(var pos:edges){
                    if(pos.equals(p.blockPosition().below()))continue;
                    var hit=aim(c,Vec3.atCenterOf(pos));
                    if(!inReach(hit,pos))continue;
                    if(c.level.getBlockState(pos).is(BlockTags.COPPER_ORES)){
                        log("ore "+pos+" side="+hit.getDirection());
                        ore=pos;break;
                    }
                }
                if(ore==null){stop(c,"no visible copper");return;}
                next(2);
            }
            case 2 -> {
                if(age>76){stop(c,"mining timeout");return;}
                var hit=aim(c,Vec3.atCenterOf(ore));
                if(age==10)shot(c,"copper"+broken);
                if(age<17)return;
                if(!inReach(hit,ore)||!c.level.getBlockState(ore).is(BlockTags.COPPER_ORES)){
                    drive(c,false,false);
                    if(!c.level.getBlockState(ore).isAir()){stop(c,"face changed");return;}
                    broken++;edges.remove(ore);
                    for(var side:Direction.values())edges.add(ore.relative(side));
                    next(3);return;
                }
                var pick=p.getMainHandItem();
                if(!pick.is(Items.STONE_PICKAXE)||pick.getMaxDamage()-pick.getDamageValue()<10){stop(c,"save pick");return;}
                drive(c,false,true);
            }
            case 3 -> {
                walk(c,90,age==1&&p.getX()>-50.55);
                if(age>20){log("collected "+count);next(1);}
            }
            }
        }catch(Throwable e){stop(c,"error "+e);}
    }
}
