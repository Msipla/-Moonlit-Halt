package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

/** Follow the old stair to the foot, turn south away from the two gravel faces.
 * Use only the crosshair and key input. Do not punch the floor we stand on. */
public class SouthCut extends Quarry {
    final int limit=Integer.parseInt(System.getenv().getOrDefault("CUT","14"));
    int ledge;
    int lastLight=-10;
    BlockPos marker;
    int trials;
    void hand(Minecraft c,Item i){
        var at=slot(c,i);
        if(at>=0&&i==Items.STONE_PICKAXE){
            var menu=c.player.containerMenu;
            for(var offer:menu.slots){
                var item=offer.getItem();
                if(offer.container==c.player.getInventory()&&item.is(i)&&
                   item.getDamageValue()<menu.getSlot(at).getItem().getDamageValue())at=offer.index;
            }
        }
        if(at<0)throw new IllegalStateException("missing "+i);
        if(at<36){
            tap(c,at,1,net.minecraft.world.inventory.ClickType.SWAP);
            at=37;
        }
        c.player.getInventory().selected=at-36;
    }
    boolean inReach(BlockHitResult hit,BlockPos at){
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(at);
    }
    // Turn west one step above the water. Ten level steps, then resume the staircase.
    BlockPos stair(int n){
        if(n<=25)return corner.south(n).below(n);
        return corner.south(25).below(25).west(n-25).below(Math.max(0,n-35));
    }
    void expose(Minecraft c){
        var feet=c.player.blockPosition();
        for(var side:new Direction[]{Direction.EAST,Direction.WEST,Direction.SOUTH}){
            for(int h=0;h<=1;h++){
                var face=feet.relative(side).above(h);
                var hit=aim(c,Vec3.atCenterOf(face));
                if(!inReach(hit,face))continue;
                var b=c.level.getBlockState(face);
                if(b.is(BlockTags.IRON_ORES)||b.is(BlockTags.COAL_ORES)||b.is(BlockTags.COPPER_ORES)||b.is(BlockTags.REDSTONE_ORES)){
                    log("exposed "+face+" "+b);stop(c,"inspect ore");return;
                }
            }
        }
    }
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen){
            super.run(c);return;
        }
        var p=c.player;
        if(++step==1)start=System.nanoTime();
        age++;
        if(stage==9){if(age>26)c.stop();return;}
        if(step>1850||!p.isAlive()||p.isInWater()||p.getHealth()<19||p.isOnFire()||p.getY()<69.8-limit){
            stop(c,"unsafe");return;
        }
        if(step%90==0)log("west "+stage+" "+p.position()+" stone="+stone(c));
        try{
            switch(stage){
            case 0 -> {
                if(age<64||!p.onGround()||c.getOverlay()!=null)return;
                if(!p.getInventory().contains(new ItemStack(Items.TORCH))||p.getBlockZ()<-264){
                    stop(c,"need lights or starting point");return;
                }
                hand(c,Items.STONE_PICKAXE);
                if(p.getBlockZ()>-264||p.blockPosition().equals(corner)){
                    ledge=p.getBlockZ()+264;next(2);
                }else if(p.getBlockX()>=-52&&p.getBlockX()<=-44)next(1);
                else stop(c,"wrong start");
            }
            case 1 -> {
                boolean go=p.getX()<-43.66;
                walk(c,-90,go);
                if(!go&&p.onGround()&&p.getDeltaMovement().horizontalDistance()<.03){
                    if(!p.blockPosition().equals(corner)){stop(c,"lost turn");return;}
                    next(2);
                }
                if(age>160)stop(c,"descent blocked");
            }
            case 2 -> {
                drive(c,false,false);
                if(age<4||!p.onGround()||p.getDeltaMovement().horizontalDistance()>.03)return;
                if(ledge<25||!p.blockPosition().equals(stair(ledge))){stop(c,"lost step");return;}
                if(age==4||age==5){
                    expose(c);
                    if(stage==9)return;
                }
                if(ledge>=limit){stop(c,"finished stair");return;}
                if((ledge%7==0)&&ledge!=lastLight){
                    lastLight=ledge;
                    if(c.level.getBlockState(p.blockPosition().above()).isAir()&&slot(c,Items.TORCH)>=0){
                        marker=p.blockPosition().above();
                        hand(c,Items.TORCH);next(4);return;
                    }
                }
                if(age>160){stop(c,"resistant");return;}
                var target=stair(ledge+1);
                for(int h=ledge<35?1:2;h>=0;h--){
                    var b=target.above(h);
                    if(c.level.getBlockState(b).isAir())continue;
                    var hit=aim(c,Vec3.atCenterOf(b));
                    if(!inReach(hit,b)){
                        if(age>75)stop(c,"aim blocked by "+hit.getBlockPos());return;
                    }
                    var state=c.level.getBlockState(b);
                    if(!state.getFluidState().isEmpty()||state.is(Blocks.BEDROCK)||state.getBlock() instanceof FallingBlock
                        ||!p.hasCorrectToolForDrops(state)||!p.getMainHandItem().is(Items.STONE_PICKAXE)){
                        stop(c,"stop face "+b+" "+state);return;
                    }
                    if(!b.equals(last)){last=b;log("cut "+b+" "+state);}
                    drive(c,false,true);return;
                }
                var land=target.below();
                // Cracks may still be on screen on the last mining tick. Reacquire the upper face.
                var floor=aim(c,Vec3.atCenterOf(land).add(-.26,.485,0));
                if(!inReach(floor,land)||floor.getDirection()!=Direction.UP||
                        !c.level.getBlockState(land).isCollisionShapeFullBlock(c.level,land)){
                    trials++;
                    if(trials==1||trials==17)log("landing "+floor.getType()+" "+floor.getBlockPos()+" "+floor.getDirection());
                    if(trials>18)stop(c,"no visible landing");
                    return;
                }
                trials=0;
                log("floor "+land+" "+floor.getDirection());next(3);
            }
            case 3 -> {
                boolean go=p.getX()>stair(ledge+1).getX()+.70;
                walk(c,90,go);
                if(!go&&p.onGround()&&p.getDeltaMovement().horizontalDistance()<.03){ledge++;next(2);}
                if(age>55)stop(c,"step blocked");
            }
            case 4 -> {
                if(age<5)return;
                if(ledge==0){
                    marker=corner.north();
                    var foot=marker.below();
                    var floor=aim(c,Vec3.atCenterOf(foot));
                    if(c.level.getBlockState(marker).isAir()&&inReach(floor,foot)&&floor.getDirection()==Direction.UP){
                        log("ground light "+marker+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,floor));
                        next(5);return;
                    }
                    marker=p.blockPosition().above();
                }
                for(var side:new Direction[]{Direction.NORTH,Direction.SOUTH}){
                    var base=marker.relative(side);
                    var hit=aim(c,Vec3.atCenterOf(base));
                    if(!inReach(hit,base)||hit.getDirection()!=side.getOpposite())continue;
                    log("light "+marker+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));
                    next(5);return;
                }
                log("no mounting point "+marker);
                hand(c,Items.STONE_PICKAXE);next(2);
            }
            case 5 -> {
                if(age<9)return;
                if(!c.level.getBlockState(marker).is(Blocks.WALL_TORCH)&&!c.level.getBlockState(marker).is(Blocks.TORCH)){stop(c,"light missing");return;}
                hand(c,Items.STONE_PICKAXE);next(2);
            }
            }
        }catch(Throwable ex){stop(c,"error "+ex);}
    }
}
