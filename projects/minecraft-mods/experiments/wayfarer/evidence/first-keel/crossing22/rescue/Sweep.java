package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

/** Same player, next launch. Reach the two drops at the south edge of the pier on foot. */
public final class Sweep extends MarinerProbe {
    volatile boolean ready,open;
    @Override public void onInitializeClient(){
        if(!"Sweep22".equals(world))throw new IllegalStateException("wrong test");
        path=new Spot[]{path[0],path[2],new Spot(20.05,-12.05,"edge"),path[3],path[4],path[5]};
        super.onInitializeClient();
    }
    void setup(ServerPlayer p){
        var vessel=Drive.aboard(p);
        if(p.serverLevel().getGameTime()<11659||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL
                ||!p.position().closerThan(new net.minecraft.world.phys.Vec3(7.408,69.92,-13.50),.08)
                ||vessel==null||!vessel.ownedBy(p)||vessel.bridge.out()||!vessel.docked()
                ||p.getInventory().countItem(Items.GLOW_BERRIES)!=1)
            throw new IllegalStateException("wrong entry");
        k=saved;d=vessel;ready=true;
    }
    @Override void sample(ServerPlayer p){
        var w=p.serverLevel();
        int loose=0;
        for(var e:w.getEntitiesOfClass(ItemEntity.class,new AABB(new BlockPos(22,70,-14)).inflate(12)))
            loose+=e.getItem().getCount();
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
        if(tick==135)server(c,this::setup);
        if(tick>820||tick>180&&!ready||tick>270&&!open){
            c.options.keyUp.setDown(false);log("FAIL timeout");c.stop();return;
        }
        if(!ready)return;
        if(tick<=235){
            c.player.getInventory().selected=8;
            gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
            if(tick==174)click(c);
            if(tick==217)server(c,p->check(open=d.bridge.length==2&&!d.bridge.moving(),"extended"));
        }else if(open)go(c);
    }
}
