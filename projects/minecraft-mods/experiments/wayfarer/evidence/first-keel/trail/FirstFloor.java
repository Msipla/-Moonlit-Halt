package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.core.registries.BuiltInRegistries;

public class FirstFloor extends FirstTools {
    final Item floor=BuiltInRegistries.ITEM.get(Wayfarer.id("teak_floor"));
    BlockPos log;
    @Override void stop(Minecraft c,String reason){
        drive(c,false,false);
        log(reason+" pos="+c.player.position()+" step="+step+" floor="+c.player.getInventory().countItem(floor));
        shot(c,"floor"+step);next(9);
    }
    @Override void run(Minecraft c){
        if(System.getenv("RESUME")==null)throw new IllegalStateException("Needs original save");
        if(!boot||c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen){super.run(c);return;}
        var p=c.player;age++;step++;
        if(step==1)start=System.nanoTime();
        if(stage==9){if(age>28)c.stop();return;}
        if(step>420||!p.isAlive()||p.getHealth()<17){stop(c,"stopped");return;}
        try{
            switch(stage){
            case 0 -> {
                if(age<30)return;
                if(p.getInventory().countItem(floor)>0){stop(c,"already made");return;}
                if(p.getInventory().countItem(Items.BIRCH_PLANKS)>=4){next(4);return;}
                for(int h=1;h<=6;h++){
                    var b=stump.above(h);
                    if(!c.level.getBlockState(b).is(Blocks.BIRCH_LOG))continue;
                    var hit=aim(c,Vec3.atCenterOf(b));
                    if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(b)){log=b;break;}
                }
                if(log==null){stop(c,"no trunk in reach");return;}
                for(int j=0;j<9;j++)if(p.getInventory().getItem(j).isEmpty()){p.getInventory().selected=j;break;}
                log("birch "+log);next(1);
            }
            case 1 -> {
                if(!c.level.getBlockState(log).is(Blocks.BIRCH_LOG)){drive(c,false,false);next(2);return;}
                var hit=aim(c,Vec3.atCenterOf(log));
                drive(c,false,hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(log));
            }
            case 2 -> {
                int i=slot(c,Items.BIRCH_LOG);
                if(i<0||age<12)return;
                tap(c,i,0,ClickType.PICKUP);tap(c,1,0,ClickType.PICKUP);next(3);
            }
            case 3 -> finish(c,Items.BIRCH_PLANKS,4);
            case 4 -> {
                if(age<8)return;
                if(p.getInventory().countItem(Items.STICK)>=2){next(6);return;}
                put(c,Items.BIRCH_PLANKS,1,3);next(5);
            }
            case 5 -> finish(c,Items.STICK,6);
            case 6 -> {
                if(age<8)return;
                put(c,Items.BIRCH_PLANKS,1,4);put(c,Items.STICK,2,3);next(7);
            }
            case 7 -> finish(c,floor,8);
            case 8 -> {
                if(age==8){
                    int i=slot(c,floor);
                    if(i<0){stop(c,"no floor");return;}
                    if(i<36){tap(c,i,0,ClickType.SWAP);p.getInventory().selected=0;}
                    else p.getInventory().selected=i-36;
                    aim(c,Vec3.atCenterOf(stump.west()));
                }
                if(age==28)stop(c,"first part");
            }
            }
        }catch(Throwable t){t.printStackTrace();stop(c,"error "+t);}
    }
}
