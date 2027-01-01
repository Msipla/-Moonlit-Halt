package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;

/** Return from the first two ingots to the last excavated step. The player digs by hand inputs only. */
public final class BelowCoal extends SouthCut {
    boolean depart;
    int target;
    @Override void expose(Minecraft c){
        var feet=c.player.blockPosition();
        for(var side:new Direction[]{Direction.NORTH,Direction.WEST,Direction.SOUTH}){
            for(int h=0;h<=1;h++){
                var face=feet.relative(side).above(h);
                if(!inReach(aim(c,Vec3.atCenterOf(face)),face))continue;
                var b=c.level.getBlockState(face);
                if(b.is(BlockTags.IRON_ORES)||b.is(BlockTags.COPPER_ORES)||b.is(BlockTags.REDSTONE_ORES)){
                    log("exposed "+face+" "+b);stop(c,"inspect vein");return;
                }
            }
        }
    }
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen||stage==9){
            super.run(c);return;
        }
        var p=c.player;var bag=p.getInventory();
        if(depart){
            var held=p.getMainHandItem();
            if(stage==2&&held.is(Items.STONE_PICKAXE)&&held.getMaxDamage()-held.getDamageValue()<6){
                stop(c,"save pick");return;
            }
            super.run(c);return;
        }
        if(++step==1)start=System.nanoTime();
        age++;
        if(age>240||p.isInWater()||!p.isAlive()||p.getHealth()<19||p.isOnFire()){
            stop(c,"stop approach");return;
        }
        try{
            switch(stage){
            case 0 -> {
                if(age<60||!p.onGround()||c.getOverlay()!=null)return;
                if(bag.countItem(Items.IRON_INGOT)!=2){stop(c,"unexpected load");return;}
                target=Integer.parseInt(System.getenv().getOrDefault("STAIR","25"));
                if(target!=25||p.getBlockZ()!=-264||p.getBlockX()>-49){
                    stop(c,"unexpected route");return;
                }
                if(bag.countItem(Items.TORCH)==1&&bag.countItem(Items.COAL)==3){
                    put(c,Items.COAL,1);put(c,Items.STICK,3);next(20);return;
                }
                next(21);
            }
            case 20 -> finish(c,Items.TORCH,21);
            case 21 -> {
                if(age<12)return;
                if(bag.countItem(Items.TORCH)<1||p.getBlockZ()<-264){stop(c,"need light");return;}
                log("leave "+p.position()+" coal="+bag.countItem(Items.COAL)+" torches="+bag.countItem(Items.TORCH));
                hand(c,Items.STONE_PICKAXE);
                if(corner.equals(p.blockPosition())||p.getBlockZ()>-264)next(23);
                else next(22);
            }
            case 22 -> {
                boolean go=p.getX()<-43.66;
                walk(c,-90,go);
                if(!go&&p.onGround()&&p.getDeltaMovement().horizontalDistance()<.03){
                    if(!p.blockPosition().equals(corner)){stop(c,"turn");return;}
                    next(23);
                }
            }
            case 23 -> {
                if(p.getBlockX()!=-44||p.getY()<69.9-target){stop(c,"off course");return;}
                boolean go=p.getZ()<stair(target).getZ()+.34;
                walk(c,0,go);
                if(go||!p.onGround()||p.getDeltaMovement().horizontalDistance()>.03)return;
                if(!p.blockPosition().equals(stair(target))){stop(c,"not at end");return;}
                log("last tread "+p.position()+" t="+c.level.getGameTime());
                ledge=target;lastLight=target-target%7;depart=true;step=0;next(2);
            }
            }
        }catch(Throwable ex){stop(c,"approach "+ex);}
    }
}
