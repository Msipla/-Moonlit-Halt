package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Climb back out, clear the overhang, and make a second pick on the original crafting table. */
public final class StairHome extends SouthCut {
    void up(Minecraft c,int yaw){
        c.player.setYRot(yaw);c.player.setXRot(-6);
        c.options.keyUp.setDown(true);
        c.options.keyJump.setDown(c.player.horizontalCollision);
    }
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen||stage==9){
            super.run(c);return;
        }
        var p=c.player;
        var bag=p.getInventory();
        if(++step==1)start=System.nanoTime();
        age++;
        if(step>1100||p.isInWater()||!p.isAlive()||p.getHealth()<18||p.isOnFire()){
            stop(c,"stop ascent");return;
        }
        if(step%80==0)log("return "+stage+" at "+p.position()+" health "+p.getHealth());
        try{
            switch(stage){
            case 0 -> {
                if(age<65||!p.onGround()||c.getOverlay()!=null)return;
                if(p.getBlockX()!=-44||p.getBlockZ()<-264){stop(c,"unexpected start");return;}
                log("start "+p.position()+" t="+c.level.getGameTime());
                next(1);
            }
            case 1 -> {
                if(p.getZ()>-263.35)up(c,180);
                else{
                    drive(c,false,false);
                    if(p.onGround()&&p.getDeltaMovement().horizontalDistance()<.04){
                        if(!p.blockPosition().equals(corner)){stop(c,"missed turn");return;}
                        log("corner "+p.position());next(2);
                    }
                }
                if(age>615)stop(c,"north blocked");
            }
            case 2 -> {
                walk(c,0,age==1&&p.getZ()<=-263.7);
                if(age<10)return;
                if(p.getZ()<=-263.7||p.getZ()>=-263.3){stop(c,"not clear");return;}
                next(3);
            }
            case 3 -> {
                if(p.getX()<-51.32){
                    drive(c,false,false);
                    if(p.onGround()&&p.getDeltaMovement().horizontalDistance()<.04)next(4);
                }else up(c,90);
                if(age>160)stop(c,"west blocked");
            }
            case 4 -> {
                if(age<10)return;
                if(bag.countItem(Items.BIRCH_PLANKS)<2||bag.countItem(Items.STONE_PICKAXE)!=1||stone(c)<3){
                    stop(c,"check inventory");return;
                }
                put(c,Items.BIRCH_PLANKS,1,3);next(5);
            }
            case 5 -> finish(c,Items.STICK,6);
            case 6 -> {
                if(age<10)return;
                var hit=aim(c,Vec3.atCenterOf(bench));
                if(!inReach(hit,bench)||!c.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)){
                    stop(c,"bench");return;
                }
                log("bench "+bench+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));next(7);
            }
            case 7 -> {
                if(age>50){stop(c,"table missing");return;}
                if(age<8||!(p.containerMenu instanceof CraftingMenu))return;
                put(c,Items.COBBLESTONE,1,2,3);put(c,Items.STICK,5,8);next(8);
            }
            case 8 -> finish(c,Items.STONE_PICKAXE,10);
            case 10 -> {
                if(age==7)p.closeContainer();
                if(age<25)return;
                if(bag.countItem(Items.STONE_PICKAXE)!=2){stop(c,"check pick");return;}
                if(bag.countItem(Items.COAL)>2&&bag.countItem(Items.STICK)>=1){
                    put(c,Items.COAL,1);put(c,Items.STICK,3);next(11);
                }else next(12);
            }
            case 11 -> finish(c,Items.TORCH,12);
            case 12 -> {
                if(age<14)return;
                log("tools "+bag.countItem(Items.STONE_PICKAXE)+" torches "+bag.countItem(Items.TORCH)+" t="+c.level.getGameTime());
                stop(c,"provisioned");
            }
            }
        }catch(Throwable t){stop(c,"return "+t);}
    }
}
