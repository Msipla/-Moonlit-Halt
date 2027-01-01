package dev.mispla.wayfarer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Resume JanTrail1. Client raycasts and normal inventory operations only. */
public class FirstLight extends FirstTools {
    BlockPos fire,trunk;
    @Override void stop(Minecraft c,String why){
        drive(c,false,false);
        log(why+" t="+c.level.getGameTime()+" torches="+c.player.getInventory().countItem(Items.TORCH));
        shot(c,"light"+stage+"-"+step);next(9);
    }
    void select(Minecraft c,Item item){
        int i=slot(c,item);
        if(i<0)throw new IllegalArgumentException("missing "+item);
        if(i<36){tap(c,i,0,ClickType.SWAP);i=36;}
        c.player.getInventory().selected=i-36;
    }
    @Override void run(Minecraft c){
        if(System.getenv("RESUME")==null)throw new IllegalStateException("existing survival save only");
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen){super.run(c);return;}
        if(++step==1)start=System.nanoTime();
        age++;
        if(stage==9){if(age>25)c.stop();return;}
        var p=c.player;var bag=p.getInventory();
        if(step>1060||!p.isAlive()||p.getHealth()<17||p.isInWater()){stop(c,"pause");return;}
        if(step%80==0)log("light "+stage+" "+step+" "+p.position());
        try{
            switch(stage){
            case 0 -> {
                if(age<64||!p.onGround()||c.getOverlay()!=null)return;
                for(var side:Direction.Plane.HORIZONTAL){
                    var at=stump.west().relative(side);
                    if(c.level.getBlockState(at).is(Blocks.FURNACE)){fire=at;break;}
                }
                if(bag.countItem(Items.TORCH)>0){stop(c,"already lit");return;}
                if(bag.countItem(Items.CHARCOAL)>0){next(7);return;}
                if(fire!=null||bag.countItem(Items.BIRCH_LOG)>0){next(3);return;}
                for(int h=1;h<=6;h++){
                    var b=stump.above(h);
                    if(!c.level.getBlockState(b).is(Blocks.BIRCH_LOG))continue;
                    var hit=aim(c,Vec3.atCenterOf(b));
                    if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(b)){trunk=b;break;}
                }
                if(trunk==null){stop(c,"no trunk in reach");return;}
                for(int k=0;k<9;k++)if(bag.getItem(k).isEmpty()){bag.selected=k;break;}
                log("target "+trunk);next(1);
            }
            case 1 -> {
                if(!c.level.getBlockState(trunk).is(Blocks.BIRCH_LOG)){
                    drive(c,false,false);next(2);return;
                }
                var ray=aim(c,Vec3.atCenterOf(trunk));
                drive(c,false,ray.getType()==HitResult.Type.BLOCK&&ray.getBlockPos().equals(trunk));
            }
            case 2 -> {
                if(age<15)return;
                if(bag.countItem(Items.BIRCH_LOG)>0){drive(c,false,false);next(3);return;}
                look(c,stump,false);
                drive(c,age<20,false);
                if(age>45)stop(c,"inspect drops");
            }
            case 3 -> {
                if(age<8)return;
                if(fire==null){
                    select(c,Items.FURNACE);
                    for(var side:new Direction[]{Direction.SOUTH,Direction.WEST,Direction.NORTH}){
                        var b=stump.west().relative(side);
                        if(!c.level.getBlockState(b).isAir()||p.getBoundingBox().intersects(new AABB(b)))continue;
                        var hit=aim(c,Vec3.atBottomCenterOf(b).add(0,-.01,0));
                        if(hit.getDirection()!=Direction.UP||!hit.getBlockPos().equals(b.below()))continue;
                        log("furnace "+b+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));
                        fire=b;break;
                    }
                    if(fire==null){stop(c,"no free face");return;}
                }
                next(4);
            }
            case 4 -> {
                if(age<12)return;
                var hit=aim(c,Vec3.atCenterOf(fire));
                if(!hit.getBlockPos().equals(fire)||!c.level.getBlockState(fire).is(Blocks.FURNACE)){stop(c,"not placed");return;}
                log("open "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));next(5);
            }
            case 5 -> {
                if(age>45){stop(c,"menu timeout");return;}
                if(age<6||!(p.containerMenu instanceof FurnaceMenu menu))return;
                if(menu.getSlot(0).getItem().isEmpty()&&menu.getSlot(2).getItem().isEmpty())put(c,Items.BIRCH_LOG,0);
                if(!menu.isLit()&&menu.getSlot(1).getItem().isEmpty()&&menu.getSlot(2).getItem().isEmpty())put(c,Items.BIRCH_PLANKS,1);
                log("load t="+c.level.getGameTime()+" "+menu.getSlot(0).getItem()+" / "+menu.getSlot(1).getItem());next(6);
            }
            case 6 -> {
                if(!(p.containerMenu instanceof FurnaceMenu menu)){stop(c,"menu closed");return;}
                if(age==108)shot(c,"smelting");
                if(menu.getSlot(2).getItem().is(Items.CHARCOAL)){
                    tap(c,2,0,ClickType.QUICK_MOVE);
                    log("charcoal t="+c.level.getGameTime());next(7);
                }else if(age>280)stop(c,"smelt timeout");
            }
            case 7 -> {
                if(age==6&&c.screen!=null)p.closeContainer();
                if(age<14||c.screen!=null)return;
                put(c,Items.CHARCOAL,1);put(c,Items.STICK,3);next(8);
            }
            case 8 -> finish(c,Items.TORCH,10);
            case 10 -> {
                if(age==10)select(c,Items.TORCH);
                if(age<22)return;
                if(fire!=null)aim(c,Vec3.atCenterOf(fire));
                stop(c,"first light");
            }
            }
        }catch(Throwable e){stop(c,"error "+e);}
    }
}
