package dev.mispla.wayfarer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Work the exposed coal face, head back up the original stairs, smelt the two raw iron. */
public final class CoalReturn extends SouthCut {
    final BlockPos base=stair(15), furnace=stump.west().south();
    final Set<BlockPos> faces=new LinkedHashSet<>(List.of(base.west()));
    BlockPos ore;
    int broke;
    boolean seen(Minecraft c,BlockPos b){
        return b.getX()<base.getX()&&b.getY()>=base.getY()&&inReach(aim(c,Vec3.atCenterOf(b)),b)
            &&c.level.getBlockState(b).is(BlockTags.COAL_ORES);
    }
    void ascend(Minecraft c,int yaw){
        c.player.setYRot(yaw);c.player.setXRot(-6);
        c.options.keyUp.setDown(true);
        c.options.keyJump.setDown(c.player.horizontalCollision);
    }
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen){
            super.run(c);return;
        }
        var p=c.player;var bag=p.getInventory();
        if(++step==1)start=System.nanoTime();
        age++;
        if(stage==9){if(age>30)c.stop();return;}
        if(step>1550||p.isInWater()||!p.isAlive()||p.getY()<54.9||p.getHealth()<18||p.isOnFire()){
            stop(c,"unsafe");return;
        }
        if(step%90==0)log("coal "+stage+" "+p.position()+" "+bag.countItem(Items.COAL));
        try{
            switch(stage){
            case 0 -> {
                if(age<65||!p.onGround()||c.getOverlay()!=null)return;
                if(p.blockPosition().equals(base)&&bag.countItem(Items.COAL)==0){hand(c,Items.STONE_PICKAXE);next(1);}
                else if(p.getBlockX()==-44&&p.getBlockZ()>=-264)next(4);
                else if(p.getBlockZ()==-264&&p.getBlockX()<=-44)next(5);
                else stop(c,"unexpected position");
            }
            case 1 -> {
                drive(c,false,false);
                if(age<8)return;
                if(broke<6)for(var b:faces)if(seen(c,b)){
                    ore=b;log("coal face "+ore);next(2);return;
                }
                next(3);
            }
            case 2 -> {
                if(c.level.getBlockState(ore).isAir()){
                    drive(c,false,false);faces.remove(ore);
                    for(var face:Direction.values())faces.add(ore.relative(face));
                    broke++;next(1);return;
                }
                if(!seen(c,ore)||age>80||!p.getMainHandItem().is(Items.STONE_PICKAXE)){
                    stop(c,"lost face");return;
                }
                drive(c,false,true);
            }
            case 3 -> {
                walk(c,90,p.getX()>-43.66);
                if(age<30)return;
                log("mined "+broke+" picked "+bag.countItem(Items.COAL)+" at "+p.position());
                if(bag.countItem(Items.COAL)<1||p.getBlockX()!=-44){stop(c,"check pickups");return;}
                next(4);
            }
            case 4 -> {
                if(p.getZ()>-263.35)ascend(c,180);
                else{
                    drive(c,false,false);
                    if(p.onGround()&&p.getDeltaMovement().horizontalDistance()<.04){
                        if(!p.blockPosition().equals(corner)){stop(c,"missed turn");return;}
                        log("corner "+p.position());next(5);
                    }
                }
                if(age>300)stop(c,"north stairs");
            }
            case 5 -> {
                if(p.getX()<-51.32){
                    drive(c,false,false);
                    if(p.onGround()&&p.getDeltaMovement().horizontalDistance()<.04)next(6);
                }else ascend(c,90);
                if(age>155)stop(c,"west stairs");
            }
            case 6 -> {
                if(age<8)return;
                var hit=aim(c,Vec3.atCenterOf(furnace));
                if(!inReach(hit,furnace)||!c.level.getBlockState(furnace).is(Blocks.FURNACE)){stop(c,"check furnace");return;}
                log("furnace "+furnace+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));next(7);
            }
            case 7 -> {
                if(age>45){stop(c,"no furnace menu");return;}
                if(age<8||!(p.containerMenu instanceof FurnaceMenu menu))return;
                if(menu.getSlot(0).getItem().isEmpty()&&menu.getSlot(2).getItem().isEmpty())put(c,Items.RAW_IRON,0,0);
                if(!menu.isLit()&&menu.getSlot(1).getItem().isEmpty()&&menu.getSlot(2).getItem().isEmpty()){
                    if(slot(c,Items.COAL)>=0)put(c,Items.COAL,1);else put(c,Items.BIRCH_PLANKS,1,1);
                }
                log("charge "+c.level.getGameTime()+" "+menu.getSlot(0).getItem()+" "+menu.getSlot(1).getItem());next(8);
            }
            case 8 -> {
                if(!(p.containerMenu instanceof FurnaceMenu menu)){stop(c,"menu closed");return;}
                if(age>505){stop(c,"need more heat");return;}
                var bar=menu.getSlot(2).getItem();
                if(bar.is(Items.IRON_INGOT)&&bar.getCount()==2){
                    log("ingots "+c.level.getGameTime()+" "+bar);next(10);
                }
            }
            case 10 -> {
                if(age==6)shot(c,"bars");
                if(age==14)tap(c,2,0,ClickType.QUICK_MOVE);
                if(age==25)p.closeContainer();
                if(age>44)stop(c,"iron ingots="+bag.countItem(Items.IRON_INGOT));
            }
            }
        }catch(Throwable e){stop(c,"error "+e);}
    }
}
