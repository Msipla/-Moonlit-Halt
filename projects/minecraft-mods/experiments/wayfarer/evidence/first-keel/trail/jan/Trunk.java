package dev.mispla.wayfarer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** After a log dropped beyond reach, cut the lower trunk before crafting. Client only. */
public class Trunk implements ClientModInitializer {
    FirstTools work=new FirstTools();
    int delay;
    @Override public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(this::run);
    }
    void run(Minecraft c){
        if(work.stage!=9||c.player==null||work instanceof HomeStairs){
            work.run(c);return;
        }
        if(++delay<22)return;
        var player=c.player;
        var bag=player.getInventory();
        if(!player.isAlive()||player.getHealth()<17||c.screen!=null||player.isInWater()){
            c.stop();return;
        }
        if(work instanceof FirstStairs stairs){
            if(stairs.stone(c)<3){c.stop();return;}
            work=new HomeStairs();
        }else{
            if(!c.level.getBlockState(work.stump.west()).is(Blocks.CRAFTING_TABLE)
                    ||bag.countItem(Items.WOODEN_PICKAXE)!=1){c.stop();return;}
            work=new FirstStairs();
        }
        work.boot=true;delay=0;
        SurvivalTrail.log("continue "+work.getClass().getSimpleName()+" t="+c.level.getGameTime());
    }
}
