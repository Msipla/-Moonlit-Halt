package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

public class FirstStairs extends FirstTools {
    final BlockPos startPos=new BlockPos(-52,78,-264);
    final BlockPos bench=startPos.west();
    int depth=1;
    BlockPos last;
    int stone(Minecraft c){return c.player.getInventory().countItem(Items.COBBLESTONE);}
    void gait(Minecraft c,boolean up,boolean forward){
        var p=c.player;
        p.setYRot(up?90:-90);p.setXRot(up?-8:16);
        c.options.keyAttack.setDown(false);
        c.options.keyUp.setDown(forward);
        c.options.keyJump.setDown(up&&forward&&p.horizontalCollision);
    }
    @Override void stop(Minecraft c,String reason){
        c.options.keyJump.setDown(false);
        drive(c,false,false);log(reason+" at="+c.player.position()+" step="+step+" stone="+stone(c));
        shot(c,"mine"+step);next(9);
    }
    @Override void run(Minecraft c){
        if(System.getenv("RESUME")==null)throw new IllegalStateException("Needs Trail01");
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen){super.run(c);return;}
        var p=c.player;age++;step++;
        if(step==1)start=System.nanoTime();
        if(stage==9){if(age>30)c.stop();return;}
        if(step>1100||!p.isAlive()||p.isInWater()||p.getHealth()<17){stop(c,"stopped");return;}
        if(step%70==0)log("step="+step+" pos="+p.position()+" depth="+depth+" stone="+stone(c)+" stage="+stage);
        try{
            if(stage==0&&age>=35){
                int i=slot(c,Items.WOODEN_PICKAXE);
                if(i<36){stop(c,"wooden pick not on hotbar");return;}
                p.getInventory().selected=i-36;
                depth=Math.max(1,p.getBlockX()-startPos.getX()+1);
                next(stone(c)>=11?3:1);return;
            }
            if(stage==1){
                drive(c,false,false);
                if(depth>15||stone(c)>=11){next(3);return;}
                if(!p.onGround()||p.getDeltaMovement().horizontalDistance()>.032)return;
                var b=startPos.east(depth).below(depth);
                for(int height=2;height>=0;height--){
                    var q=b.above(height);
                    var state=c.level.getBlockState(q);
                    if(state.isAir()||state.canBeReplaced()&&state.getFluidState().isEmpty())continue;
                    if(!state.getFluidState().isEmpty()||state.is(Blocks.GRAVEL)||state.is(Blocks.SAND)
                            ||!p.hasCorrectToolForDrops(state)){stop(c,"unsafe or different tool "+state);return;}
                    var hit=aim(c,Vec3.atCenterOf(q));
                    if(hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(q)){
                        if(age>100)stop(c,"occluded "+q+" by "+hit.getBlockPos());
                        return;
                    }
                    if(!q.equals(last)){log("dig "+q+" "+state);last=q;}
                    drive(c,false,true);return;
                }
                if(!c.level.getBlockState(b.below()).isCollisionShapeFullBlock(c.level,b.below())){
                    stop(c,"no safe footing at "+b);return;
                }
                next(2);return;
            }
            if(stage==2){
                boolean go=p.getX()<startPos.getX()+depth+.32;
                gait(c,false,go);
                if(!go&&p.onGround()){depth++;next(1);}
                if(age>50)stop(c,"descent blocked");
            }
            if(stage==3){
                boolean go=p.getX()>startPos.getX()+.65;
                gait(c,true,go);
                if(!go&&p.onGround())next(4);
                if(age>250)stop(c,"ascent blocked");
            }
            if(stage==4&&age>=12){
                var hit=aim(c,Vec3.atCenterOf(bench));
                if(!hit.getBlockPos().equals(bench)||stone(c)<3){stop(c,"bench or stone missing");return;}
                log("open "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));next(5);return;
            }
            if(stage==5&&age>=5&&p.containerMenu instanceof CraftingMenu){
                put(c,Items.COBBLESTONE,1,2,3);put(c,Items.STICK,5,8);next(6);return;
            }
            if(stage==6){finish(c,Items.STONE_PICKAXE,7);return;}
            if(stage==7&&age>=8){
                if(stone(c)>=8){put(c,Items.COBBLESTONE,1,2,3,4,6,7,8,9);next(8);}
                else next(10);
                return;
            }
            if(stage==8){finish(c,Items.FURNACE,10);return;}
            if(stage==10){
                if(age==6)p.closeContainer();
                if(age==20){
                    int i=slot(c,Items.STONE_PICKAXE);
                    if(i>=36)p.getInventory().selected=i-36;
                }
                if(age>36)stop(c,"pick="+p.getInventory().countItem(Items.STONE_PICKAXE)+" furnace="+p.getInventory().countItem(Items.FURNACE));
            }
        }catch(Throwable t){t.printStackTrace();stop(c,"error "+t);}
    }
}
