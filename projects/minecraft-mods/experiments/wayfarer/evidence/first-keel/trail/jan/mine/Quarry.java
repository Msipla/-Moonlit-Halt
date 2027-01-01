package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.phys.*;

/** A side gallery from the existing gravel stop. No world edits or server hooks. */
public class Quarry extends FirstStairs {
    final BlockPos corner=new BlockPos(-44,70,-264);
    int cutNorth=1;
    void walk(Minecraft c,float angle,boolean go){
        c.player.setYRot(angle);c.player.setXRot(10);
        drive(c,go,false);
        c.options.keyJump.setDown(false);
    }
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen){
            super.run(c);return;
        }
        var p=c.player;
        if(++step==1)start=System.nanoTime();
        age++;
        if(stage==9){if(age>26)c.stop();return;}
        if(step>1250||!p.isAlive()||p.isInWater()||p.getHealth()<17||p.getY()<69.5){stop(c,"unsafe");return;}
        if(step%60==0)log("gallery "+stage+" "+p.position()+" stone="+stone(c));
        try{
            switch(stage){
            case 0 -> {
                if(age<35)return;
                int pick=slot(c,Items.STONE_PICKAXE);
                if(pick<36||p.getInventory().countItem(Items.FURNACE)>0||p.getBlockZ()!=-264){
                    stop(c,"check tools or foot position");return;
                }
                p.getInventory().selected=pick-36;next(1);
            }
            case 1 -> {
                boolean forward=p.getX()<-43.65;
                walk(c,-90,forward);
                if(!forward&&p.onGround()&&p.getDeltaMovement().horizontalDistance()<.03){
                    if(!corner.equals(p.blockPosition())){stop(c,"turn not found");return;}
                    next(2);
                }else if(age>145)stop(c,"descent stopped");
            }
            case 2 -> {
                drive(c,false,false);
                if(age<4||!p.onGround()||p.getDeltaMovement().horizontalDistance()>.035)return;
                if(stone(c)>=8){next(4);return;}
                if(cutNorth>9){stop(c,"no more exposed stone");return;}
                var wall=corner.north(cutNorth);
                for(var b:new BlockPos[]{wall.above(),wall}){
                    var state=c.level.getBlockState(b);
                    if(state.isAir())continue;
                    var hit=aim(c,Vec3.atCenterOf(b));
                    if(hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(b)){
                        if(age>80)stop(c,"wall obscured "+hit.getBlockPos());
                        return;
                    }
                    if(!state.getFluidState().isEmpty()||state.getBlock() instanceof FallingBlock
                            ||!p.hasCorrectToolForDrops(state)||state.is(Blocks.BEDROCK)){
                        stop(c,"different tool or hazard "+state);return;
                    }
                    if(!b.equals(last)){last=b;log("cut "+b+" "+state);}
                    drive(c,false,true);return;
                }
                var floor=wall.below();
                if(!c.level.getBlockState(floor).isCollisionShapeFullBlock(c.level,floor)){
                    stop(c,"floor gap");return;
                }
                next(3);
            }
            case 3 -> {
                boolean go=p.getZ()>corner.north(cutNorth).getZ()+.6;
                walk(c,180,go);
                if(!go){cutNorth++;next(2);}
                else if(age>55)stop(c,"wall not open");
            }
            case 4 -> {
                boolean go=p.getZ()<-263.75;
                walk(c,0,go);
                if(!go)next(5);
                else if(age>110)stop(c,"lost corner");
            }
            case 5 -> {
                boolean go=p.getX()>-51.35;
                gait(c,true,go);
                if(!go&&p.onGround())next(6);
                else if(age>230)stop(c,"ascent blocked");
            }
            case 6 -> {
                if(age<15)return;
                var hit=aim(c,Vec3.atCenterOf(bench));
                if(!hit.getBlockPos().equals(bench)||!c.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)
                        ||stone(c)<8){stop(c,"bench or cobbles missing");return;}
                log("open "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));next(7);
            }
            case 7 -> {
                if(age>5&&p.containerMenu instanceof CraftingMenu){
                    put(c,Items.COBBLESTONE,1,2,3,4,6,7,8,9);next(8);
                }else if(age>45)stop(c,"bench did not open");
            }
            case 8 -> finish(c,Items.FURNACE,10);
            case 10 -> {
                if(age==6)p.closeContainer();
                if(age==24){
                    int furnace=slot(c,Items.FURNACE);
                    if(furnace>=36)p.getInventory().selected=furnace-36;
                }
                if(age>=38)stop(c,"crafted furnace="+p.getInventory().countItem(Items.FURNACE));
            }
            }
        }catch(Throwable error){stop(c,"error "+error);}
    }
}
