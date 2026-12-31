package dev.mispla.wayfarer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;

public class SurvivalTrail implements ClientModInitializer {
    final String scene=System.getenv("TRAIL");
    boolean boot;
    int step,stage,age;
    long start;
    BlockPos goal;
    static void log(String s){System.out.println("TRAIL "+s);}
    void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,scene+"-"+name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
    void next(int s){stage=s;age=0;log("stage "+s+" step="+step+" ms="+(System.nanoTime()-start)/1000000);}
    int first(Minecraft c,net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag){
        for(int i=0;i<36;i++)if(c.player.getInventory().getItem(i).is(tag))return i;
        return -1;
    }
    void drive(Minecraft c,boolean walk,boolean hit){
        c.options.keyUp.setDown(walk);c.options.keyJump.setDown(walk&&(c.player.horizontalCollision||c.player.isInWater()));
        c.options.keyAttack.setDown(hit);
    }
    void look(Minecraft c,BlockPos p,boolean tilt){
        var v=Vec3.atCenterOf(p).subtract(c.player.getEyePosition());
        c.player.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
        c.player.setXRot(tilt?(float)Math.toDegrees(-Math.atan2(v.y,v.horizontalDistance())):0);
    }
    void click(Minecraft c,int slot,ClickType action){
        c.gameMode.handleInventoryMouseClick(c.player.inventoryMenu.containerId,slot,0,action,c.player);
    }
    void run(Minecraft c){
        if(!boot&&c.screen instanceof TitleScreen){
            boot=true;
            var flow=c.createWorldOpenFlows();
            if(System.getenv("RESUME")!=null)flow.loadLevel(c.screen,scene);
            else flow.createFreshLevel(scene,new LevelSettings(scene,GameType.SURVIVAL,false,Difficulty.NORMAL,
                false,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(20261231L,true,false),
                WorldPresets::createNormalWorldDimensions);
            return;
        }
        if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
        var p=c.player;
        if(++step==1)start=System.nanoTime();
        age++;
        if(step%60==0)log("at "+step+" "+p.position()+" hit="+(c.hitResult instanceof BlockHitResult b?b.getBlockPos():null)+" stage="+stage);
        if(stage==9){if(age>28)c.stop();return;}
        if(step>620||!p.isAlive()){drive(c,false,false);log("incomplete");shot(c,"pause");next(9);return;}
        if(stage==0&&age==40){
            var data=c.getSingleplayerServer().getWorldData();
            log("start "+p.position()+" mode="+data.getGameType()+" empty="+p.getInventory().isEmpty()+
                " cheat="+data.getAllowCommands()+" seed="+data.worldGenOptions().seed()+" bonus="+data.worldGenOptions().generateBonusChest());
            shot(c,"start");next(1);return;
        }
        if(stage==1&&age==15){
            double best=Double.MAX_VALUE;
            for(var b:BlockPos.betweenClosed(p.blockPosition().offset(-24,-4,-24),p.blockPosition().offset(24,4,24))){
                if(!c.level.hasChunkAt(b)||!c.level.getBlockState(b).is(BlockTags.LOGS))continue;
                var target=Vec3.atCenterOf(b);
                var ray=c.level.clip(new ClipContext(p.getEyePosition(),target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
                double value=p.getEyePosition().distanceToSqr(target)+(b.equals(ray.getBlockPos())?0:130);
                if(value<best){best=value;goal=b.immutable();}
            }
            log("tree="+goal);
            if(goal==null){next(9);return;}
            next(2);return;
        }
        if(stage==2){
            var v=Vec3.atCenterOf(goal).subtract(p.getEyePosition());
            boolean reach=v.length()<4.25;
            look(c,goal,reach);
            boolean swing=c.hitResult instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK&&
                (hit.getBlockPos().equals(goal)||c.level.getBlockState(hit.getBlockPos()).is(BlockTags.LEAVES));
            drive(c,v.horizontalDistance()>1.18,reach&&swing);
            if(!c.level.getBlockState(goal).is(BlockTags.LOGS)||first(c,ItemTags.LOGS)>=0){
                drive(c,false,false);next(3);
            }
        }else if(stage==3){
            look(c,goal,true);
            drive(c,age<23,false);
            int slot=first(c,ItemTags.LOGS);
            if(slot>=0){
                log("picked "+p.getInventory().getItem(slot));drive(c,false,false);
                click(c,slot<9?36+slot:slot,ClickType.PICKUP);
                click(c,1,ClickType.PICKUP);next(4);
            }
        }else if(stage==4&&age>3&&!p.inventoryMenu.getSlot(0).getItem().isEmpty()){
            log("craft "+p.inventoryMenu.getSlot(0).getItem());
            click(c,0,ClickType.QUICK_MOVE);next(5);
        }else if(stage==5&&age>18){
            int slot=first(c,ItemTags.PLANKS);
            if(slot<0)return;
            log("planks "+p.getInventory().getItem(slot));shot(c,"wood");next(9);
        }
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::run);}
}
