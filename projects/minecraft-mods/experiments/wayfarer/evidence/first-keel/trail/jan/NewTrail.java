package dev.mispla.wayfarer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Continue the independent birch survival world after the initial walk. Client input only. */
public final class NewTrail implements ClientModInitializer {
    SurvivalTrail sequence=new SurvivalTrail();
    int pause;
    @Override public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(this::step);
    }
    private void step(Minecraft client){
        if(sequence.stage!=9||sequence instanceof HomeStairs||client.player==null){
            // Re-aim at the section in the pause screenshot if it is still in reach.
            if(!(sequence instanceof FirstTools)&&sequence.stage==2&&sequence.age==0&&sequence.goal!=null){
                var trunk=new net.minecraft.core.BlockPos(-52,80,-264);
                sequence.look(client,trunk,true);
                var hit=client.player.pick(4.4,1,false);
                if(hit instanceof BlockHitResult ray&&hit.getType()==HitResult.Type.BLOCK
                        &&ray.getBlockPos().equals(trunk)&&client.level.getBlockState(trunk).is(Blocks.BIRCH_LOG))
                    sequence.goal=trunk;
            }
            sequence.run(client);return;
        }
        if(++pause<22)return;
        var p=client.player;
        var bag=p.getInventory();
        if(!p.isAlive()||p.getHealth()<17||client.screen!=null||p.isInWater()){
            client.stop();return;
        }
        if(sequence instanceof FirstTools tools){
            if(!client.level.getBlockState(tools.stump.west()).is(Blocks.CRAFTING_TABLE)
                    ||bag.countItem(Items.WOODEN_PICKAXE)!=1){client.stop();return;}
            if(sequence instanceof FirstStairs stair){
                if(stair.stone(client)<3){client.stop();return;}
                sequence=new HomeStairs();
            }else sequence=new FirstStairs();
        }else{
            if(bag.countItem(Items.BIRCH_PLANKS)!=4){client.stop();return;}
            sequence=new FirstTools();
        }
        sequence.boot=true;
        pause=0;
        SurvivalTrail.log("continue "+sequence.getClass().getSimpleName()+" time="+client.level.getGameTime());
    }
}
