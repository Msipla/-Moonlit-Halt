package dev.mispla.wayfarer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** First exposed iron. Work only the face and neighbours that the crosshair reaches from this step. */
public final class FirstVein extends SouthCut {
    final BlockPos landing=new BlockPos(-44,64,-258);
    final BlockPos first=landing.south().above();
    final Set<BlockPos> nextFaces=new LinkedHashSet<>();
    BlockPos ore;
    int mined;
    void count(Minecraft c){
        log("broke="+mined+" picked="+c.player.getInventory().countItem(Items.RAW_IRON)+" t="+c.level.getGameTime());
    }
    boolean see(Minecraft c,BlockPos b){
        if(b.getY()<landing.getY()||b.getZ()<landing.getZ())return false;
        if(!inReach(aim(c,Vec3.atCenterOf(b)),b))return false;
        var state=c.level.getBlockState(b);
        return state.is(BlockTags.IRON_ORES)&&c.player.hasCorrectToolForDrops(state);
    }
    @Override void run(Minecraft c){
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen){
            super.run(c);return;
        }
        var p=c.player;
        if(++step==1)start=System.nanoTime();
        age++;
        if(stage==9){if(age>24)c.stop();return;}
        if(step>790||!p.isAlive()||p.isInWater()||p.getHealth()<19||p.isOnFire()||!p.blockPosition().equals(landing)){
            stop(c,"unsafe or moved");return;
        }
        try{
            switch(stage){
            case 0 -> {
                if(age<55||!p.onGround()||c.getOverlay()!=null)return;
                hand(c,Items.TORCH);next(1);
            }
            case 1 -> {
                if(age<8)return;
                marker=landing.above();
                for(var side:new Direction[]{Direction.WEST,Direction.EAST}){
                    var base=marker.relative(side);
                    var hit=aim(c,Vec3.atCenterOf(base));
                    if(!inReach(hit,base)||hit.getDirection()!=side.getOpposite())continue;
                    log("wall torch "+base+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));
                    next(2);return;
                }
                stop(c,"check torch");
            }
            case 2 -> {
                if(age==9){
                    if(!c.level.getBlockState(marker).is(Blocks.WALL_TORCH)){stop(c,"not lit");return;}
                    hand(c,Items.STONE_PICKAXE);
                    aim(c,Vec3.atCenterOf(first));
                }
                if(age==23){shot(c,"iron");nextFaces.add(first);next(3);}
            }
            case 3 -> {
                drive(c,false,false);
                if(age<7)return;
                for(var b:nextFaces)if(see(c,b)){
                    ore=b;log("aimed at "+ore+" "+c.level.getBlockState(ore));next(4);return;
                }
                count(c);next(5);
            }
            case 4 -> {
                if(c.level.getBlockState(ore).isAir()){
                    drive(c,false,false);mined++;
                    nextFaces.remove(ore);
                    for(var d:Direction.values())nextFaces.add(ore.relative(d));
                    count(c);next(3);return;
                }
                if(!see(c,ore)||age>65){stop(c,"cannot reach");return;}
                drive(c,false,true);
            }
            case 5 -> {
                if(age<27)return;
                count(c);aim(c,Vec3.atCenterOf(first.below()));stop(c,"end of visible ore");
            }
            }
        }catch(Throwable e){stop(c,"error "+e);}
    }
}
