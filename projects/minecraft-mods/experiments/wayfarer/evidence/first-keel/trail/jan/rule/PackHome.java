package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Follow the two dry flights back to the camp. Let the vanilla recipe book fill the grid. */
public final class PackHome extends SouthCut {
    final BlockPos furnace=stump.west().south();
    final ResourceLocation rule=new ResourceLocation("wayfarer","link_rule");
    void climb(Minecraft c,int yaw){
        c.player.setYRot(yaw);c.player.setXRot(-6);
        c.options.keyUp.setDown(true);
        c.options.keyJump.setDown(c.player.horizontalCollision);
    }
    boolean rested(Minecraft c){
        drive(c,false,false);
        return c.player.onGround()&&c.player.getDeltaMovement().horizontalDistance()<.025;
    }
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen||stage==9){
            super.run(c);return;
        }
        var p=c.player;
        if(++step==1)start=System.nanoTime();
        age++;
        if(step>2480||!p.isAlive()||p.getHealth()<19||p.isInWater()||p.isOnFire()){
            stop(c,"safety stop");return;
        }
        if(step<42||c.getOverlay()!=null)return;
        if(step%10==0&&p.getY()>74&&c.level.getEntitiesOfClass(Monster.class,
            p.getBoundingBox().inflate(11),m->m.isAlive()&&p.hasLineOfSight(m)).size()>0){
            stop(c,"hostile in sight");return;
        }
        var bag=p.getInventory();
        if(step%90==0)log("climb "+stage+" "+p.position()+" health "+p.getHealth()+" t="+c.level.getGameTime());
        try{
            switch(stage){
            case 0 -> {
                if(!rested(c))return;
                int n=Integer.parseInt(System.getenv("STAIR"));
                if(!p.blockPosition().equals(stair(n))||n<51||bag.countItem(Items.RAW_COPPER)!=5
                     ||bag.countItem(Items.IRON_INGOT)!=2){stop(c,"check start");return;}
                next(1);
            }
            case 1 -> {
                if(age>605){stop(c,"south blocked");return;}
                if(p.getZ()<-238.66)climb(c,0);
                else if(rested(c)){
                    if(!p.blockPosition().equals(stair(25))){stop(c,"missed junction");return;}
                    log("turn "+p.position());next(2);
                }
            }
            case 2 -> {
                if(age>100){stop(c,"east blocked");return;}
                if(p.getX()<-43.74)walk(c,-90,true);
                else if(rested(c)){
                    if(p.getBlockX()!=-44||p.getBlockZ()!=-239){stop(c,"missed old stairs");return;}
                    log("join "+p.position());next(3);
                }
            }
            case 3 -> {
                if(age>390){stop(c,"north blocked");return;}
                if(p.getZ()>-263.35)climb(c,180);
                else if(rested(c)){
                    if(!p.blockPosition().equals(corner)){stop(c,"missed turn");return;}
                    next(4);
                }
            }
            case 4 -> {
                walk(c,0,age==1&&p.getZ()<=-263.7);
                if(age<10)return;
                if(p.getZ()<=-263.7||p.getZ()>=-263.3){stop(c,"overhang");return;}
                next(5);
            }
            case 5 -> {
                if(age>155){stop(c,"west blocked");return;}
                if(p.getX()>=-51.32)climb(c,90);
                else if(rested(c))next(6);
            }
            case 6 -> {
                if(age<9)return;
                var hit=aim(c,Vec3.atCenterOf(furnace));
                if(!inReach(hit,furnace)||!c.level.getBlockState(furnace).is(Blocks.FURNACE)){stop(c,"lost furnace");return;}
                log("furnace "+furnace+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));next(7);
            }
            case 7 -> {
                if(age>48){stop(c,"furnace menu");return;}
                if(age<10||!(p.containerMenu instanceof FurnaceMenu menu))return;
                for(int i=0;i<3;i++)if(!menu.getSlot(i).getItem().isEmpty()){stop(c,"occupied");return;}
                log("book before copper "+p.getRecipeBook().contains(rule));
                put(c,Items.RAW_COPPER,0,0,0,0,0);put(c,Items.COAL,1);
                log("charge "+c.level.getGameTime()+" "+menu.getSlot(0).getItem()+" "+menu.getSlot(1).getItem());next(8);
            }
            case 8 -> {
                if(!(p.containerMenu instanceof FurnaceMenu menu)||age>1080){stop(c,"check fire");return;}
                var bar=menu.getSlot(2).getItem();
                if(bar.is(Items.COPPER_INGOT)&&bar.getCount()==5)next(10);
            }
            case 10 -> {
                if(age==5)shot(c,"copperBars");
                if(age==12)tap(c,2,0,ClickType.QUICK_MOVE);
                if(age==23)p.closeContainer();
                if(age<38)return;
                log("copper "+bag.countItem(Items.COPPER_INGOT)+" rule unlocked "+p.getRecipeBook().contains(rule));
                if(bag.countItem(Items.COPPER_INGOT)!=5||!p.getRecipeBook().contains(rule)){stop(c,"book");return;}
                c.setScreen(new InventoryScreen(p));next(11);
            }
            case 11 -> {
                if(age<10)return;
                var recipe=c.level.getRecipeManager().byKey(rule).orElseThrow();
                c.gameMode.handlePlaceRecipe(p.containerMenu.containerId,recipe,false);next(12);
            }
            case 12 -> {
                if(age==10)shot(c,"ruleBook");
                if(age<19)return;
                finish(c,Shuttle.RULE,13);
            }
            case 13 -> {
                if(age==10)p.closeContainer();
                if(age<21)return;
                hand(c,Shuttle.RULE);next(14);
            }
            case 14 -> {
                if(age<16)return;
                log("ruler "+bag.countItem(Shuttle.RULE)+" iron "+bag.countItem(Items.IRON_INGOT)+" copper "+bag.countItem(Items.COPPER_INGOT));
                stop(c,"inspect rule");
            }
            }
        }catch(Throwable e){stop(c,"error "+e);}
    }
}
