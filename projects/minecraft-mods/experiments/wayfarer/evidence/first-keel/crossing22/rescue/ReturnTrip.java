package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Only for the two named disposable copies of Meal17. Not used in the fresh survival world. */
public final class ReturnTrip extends MarinerProbe {
    final boolean prepare="Ashore22".equals(world);
    static final BlockPos SPAWN=new BlockPos(42,70,-14);
    static final BlockPos QUAY=new BlockPos(22,70,-14);
    int dead,after;
    volatile boolean began,ready;
    @Override public void onInitializeClient(){
        if(!prepare&&!"Bell22".equals(world))throw new IllegalStateException("wrong test");
        path=prepare?new Spot[]{path[0],path[1],path[2],new Spot(22.5,-13.5,"landing")}:
            new Spot[]{new Spot(22.5,-13.5,"recover"),path[2],path[3],path[4],
                       new Spot(8.6,-13.5,"deck"),path[5]};
        super.onInitializeClient();
    }
    static void require(boolean ok,String step){
        if(!ok)throw new IllegalStateException(step);
    }
    void setup(ServerPlayer p){
        var w=p.serverLevel();
        require(w.getGameTime()>=10600&&w.getGameTime()<13000,"source");
        require("Mariner".equals(p.getGameProfile().getName())&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                &&w.getGameRules().getInt(GameRules.RULE_SPAWN_RADIUS)==0
                &&!w.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY),"survival fixture");
        require(p.getRespawnPosition()==null&&p.getInventory().countItem(Items.COOKED_SALMON)==1
                &&p.getInventory().countItem(Items.GLOW_BERRIES)==1,"old bag");
        if(prepare){
            require(p.position().distanceToSqr(7.537,69.920,-13.319)<.01,"entry");
            super.site(p);
            // The flat sea has no shore. Extend only the end of the existing birch walkway.
            require(w.getBlockState(new BlockPos(16,69,-14)).is(Blocks.BIRCH_PLANKS),"old edge");
            for(var cell:BlockPos.betweenClosed(17,69,-16,44,71,-12))require(w.getBlockState(cell).isAir(),"no replacement "+cell);
            for(var cell:BlockPos.betweenClosed(17,69,-16,44,69,-12))
                w.setBlockAndUpdate(cell.immutable(),Blocks.BIRCH_PLANKS.defaultBlockState());
            w.setDefaultSpawnPos(SPAWN,90);
            log("fixture sharedSpawn "+w.getSharedSpawnPos()+" at "+p.position());
        }else{
            require(w.getSharedSpawnPos().equals(SPAWN)&&p.position().distanceToSqr(22.5,70,-13.5)<.16
                    &&Drive.aboard(p)==null&&w.hasChunkAt(saved),"saved shore");
            require(w.getBlockEntity(saved) instanceof Drive vessel&&vessel.ownedBy(p)&&vessel.docked()
                    &&vessel.bridge.length==2,"moored captain");
            d=(Drive)w.getBlockEntity(saved);k=saved;
            log("death-test "+p.getUUID()+" at "+p.position()+" t="+w.getGameTime()+" sharedSpawn="+w.getSharedSpawnPos());
            began=true;
            p.kill();
        }
        ready=true;
    }
    @Override void sample(ServerPlayer p){
        var w=p.serverLevel();
        int loose=0;
        if(!prepare){
            for(var e:w.getEntitiesOfClass(ItemEntity.class,new AABB(QUAY).inflate(5))){
                loose+=e.getItem().getCount();
            }
        }
        var bag=p.getInventory();
        log("trip "+w.getGameTime()+" "+tick+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.onGround()+" "+p.isInWater()
                +" "+(Drive.aboard(p)==d)+" "+p.getHealth()+" "+d.bridge.length+" "+d.bridge.moving()
                +" "+bag.countItem(Items.COOKED_SALMON)+" "+bag.countItem(Items.GLOW_BERRIES)
                +" "+bag.countItem(Shuttle.RULE)+" "+loose+" "+d.ownedBy(p));
    }
    @Override void run(Minecraft c){
        if(c.getOverlay()!=null)return;
        if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
        if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
        tick++;
        if(tick<=105)log("arrival "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.getDeltaMovement().y);
        if(tick==135)server(c,this::setup);
        if(tick>1400||tick>185&&!ready){c.options.keyUp.setDown(false);log("FAIL timeout");c.stop();return;}
        if(tick<=160||!ready)return;
        if(prepare){go(c);return;}
        if(!began)return;
        if(c.screen instanceof DeathScreen||c.player.isDeadOrDying()){
            if(++dead==28){log("respawn button "+tick);c.player.respawn();}
            return;
        }
        if(dead<28)return;
        if(++after==1){
            log("respawned "+tick+" "+c.player.position()+" uuid="+c.player.getUUID());
            check(c.player.position().distanceToSqr(42.5,70,-13.5)<.1,"spawn");
        }
        if(after<=34){
            c.player.setYRot(90);c.player.setXRot(10);
            if(after==30)shoot(c,"notice");
            return;
        }
        go(c);
    }
}
