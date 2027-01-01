package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

public class FirstTools extends SurvivalTrail {
    final BlockPos stump=new BlockPos(-52,78,-264);
    final int[] cuts={1,0,3,4};
    int cut;
    BlockPos table;
    int slot(Minecraft c,Item item){
        var p=c.player;
        var menu=p.containerMenu;
        for(int i=0;i<menu.slots.size();i++){
            var s=menu.getSlot(i);
            if(s.container==p.getInventory()&&s.getItem().is(item))return i;
        }
        return -1;
    }
    void tap(Minecraft c,int i,int button,ClickType how){
        c.gameMode.handleInventoryMouseClick(c.player.containerMenu.containerId,i,button,how,c.player);
    }
    void put(Minecraft c,Item item,int... cells){
        int at=slot(c,item);
        if(at<0)throw new IllegalStateException("missing "+item);
        tap(c,at,0,ClickType.PICKUP);
        for(int i:cells)tap(c,i,1,ClickType.PICKUP);
        if(!c.player.containerMenu.getCarried().isEmpty())tap(c,at,0,ClickType.PICKUP);
    }
    void finish(Minecraft c,Item item,int next){
        if(age>45){stop(c,"no result "+item);return;}
        if(age<4||!c.player.containerMenu.getSlot(0).getItem().is(item))return;
        log("result "+c.player.containerMenu.getSlot(0).getItem());
        tap(c,0,0,ClickType.QUICK_MOVE);
        next(next);
    }
    void stop(Minecraft c,String text){
        log(text);drive(c,false,false);shot(c,"tools"+stage);next(9);
    }
    BlockHitResult aim(Minecraft c,Vec3 v) {
        var d=v.subtract(c.player.getEyePosition());
        c.player.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        c.player.setXRot((float)Math.toDegrees(-Math.atan2(d.y,d.horizontalDistance())));
        return (BlockHitResult)c.player.pick(4.4,1,false);
    }
    @Override void run(Minecraft c){
        if(System.getenv("RESUME")==null)throw new IllegalStateException("Use the existing Trail01 world");
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen){super.run(c);return;}
        var p=c.player;age++;step++;
        if(step==1)start=System.nanoTime();
        if(stage==9){if(age>32)c.stop();return;}
        if(step>750||!p.isAlive()){stop(c,"incomplete");return;}
        if(step%60==0)log("at "+step+" "+p.position()+" stage="+stage+" log="+p.getInventory().countItem(Items.BIRCH_LOG));
        try{
            switch(stage){
            case 0 -> {if(age==35)next(1);}
            case 1 -> {
                if(p.getInventory().countItem(Items.BIRCH_LOG)>=3||cut>=cuts.length){
                    drive(c,false,false);next(2);return;
                }
                var b=stump.above(cuts[cut]);
                if(!c.level.getBlockState(b).is(Blocks.BIRCH_LOG)){
                    drive(c,false,false);cut++;return;
                }
                var hit=aim(c,Vec3.atCenterOf(b));
                drive(c,false,hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(b));
            }
            case 2 -> {
                look(c,stump,true);drive(c,age<5,false);
                if(age>=20){
                    int logs=slot(c,Items.BIRCH_LOG);
                    if(logs<0){stop(c,"no pickups");return;}
                    log("wood "+p.getInventory().countItem(Items.BIRCH_LOG));
                    tap(c,logs,0,ClickType.PICKUP);tap(c,1,0,ClickType.PICKUP);next(3);
                }
            }
            case 3 -> finish(c,Items.BIRCH_PLANKS,4);
            case 4 -> {if(age==8){put(c,Items.BIRCH_PLANKS,1,2,3,4);next(5);}}
            case 5 -> finish(c,Items.CRAFTING_TABLE,6);
            case 6 -> {if(age==8){put(c,Items.BIRCH_PLANKS,1,3);next(7);}}
            case 7 -> finish(c,Items.STICK,8);
            case 8 -> {
                if(age<8)return;
                int si=slot(c,Items.CRAFTING_TABLE);
                if(si<0){stop(c,"no bench");return;}
                if(si<36){tap(c,si,0,ClickType.SWAP);return;}
                p.getInventory().selected=si-36;
                for(int offset:new int[]{-1,1,0,2,-2}){
                    var pos=stump.offset(offset,0,0);
                    if(!c.level.getBlockState(pos).canBeReplaced()||p.getBoundingBox().intersects(new AABB(pos)))continue;
                    var hit=aim(c,Vec3.atBottomCenterOf(pos).add(0,-.01,0));
                    if(hit.getType()!=HitResult.Type.BLOCK||hit.getDirection()!=Direction.UP||!hit.getBlockPos().equals(pos.below()))continue;
                    table=pos;log("place "+pos+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));next(10);return;
                }
                stop(c,"no bench site");
            }
            case 10 -> {
                if(age<13)return;
                var hit=aim(c,Vec3.atCenterOf(table));
                if(!hit.getBlockPos().equals(table)||!c.level.getBlockState(table).is(Blocks.CRAFTING_TABLE)){stop(c,"placement failed");return;}
                log("open "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));next(11);
            }
            case 11 -> {
                if(age>5&&p.containerMenu instanceof CraftingMenu){
                    put(c,Items.BIRCH_PLANKS,1,2,3);put(c,Items.STICK,5,8);next(12);
                }
            }
            case 12 -> finish(c,Items.WOODEN_PICKAXE,13);
            case 13 -> {
                if(age==8)p.closeContainer();
                if(age==24){
                    int pick=slot(c,Items.WOODEN_PICKAXE);
                    if(pick>=36)p.getInventory().selected=pick-36;
                    log("wooden pickaxe "+p.getInventory().countItem(Items.WOODEN_PICKAXE)+" bench "+table);
                }
                if(age==37)stop(c,"checkpoint");
            }
            }
        }catch(Throwable t){t.printStackTrace();stop(c,"test error "+t);}
    }
}
