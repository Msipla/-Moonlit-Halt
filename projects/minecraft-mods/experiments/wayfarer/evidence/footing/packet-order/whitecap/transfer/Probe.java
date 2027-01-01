package dev.mispla.wayfarer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;
import org.valkyrienskies.mod.mixinducks.world.entity.PlayerDuck;

public final class Probe implements ClientModInitializer {
    private static final boolean DIMENSION="1".equals(System.getenv("NETHER"));
    private boolean boot,sent;
    private volatile boolean stop;
    private int ticks,arrived;
    private ServerLevel dest;
    private Vec3 target;
    private long from;
    private void sample(MinecraftServer s){
        var players=s.getPlayerList().getPlayers();
        if(players.isEmpty())return;
        var p=players.get(0);
        if(++ticks>420||p.getHealth()!=20){stop=true;return;}
        var drive=Drive.aboard(p);
        if(ticks==70){
            if(drive==null)throw new IllegalStateException("no departure");
            from=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),drive.getBlockPos()).getId();
            if(DIMENSION){
                dest=s.getLevel(Level.NETHER);
                for(var b:BlockPos.betweenClosed(1,72,1,5,76,5))
                    dest.setBlock(b,(b.getY()==72?Blocks.STONE:b.getY()==76?Blocks.GLASS:Blocks.AIR).defaultBlockState(),3);
                target=new Vec3(3.5,73.04,3.5);
            }else{
                dest=s.overworld();
                var click=p.blockPosition().offset(24,0,6);
                var kit=Hull.build(0);
                var origin=Hull.survey(dest,click,p,Design.ROVER,kit).origin();
                var why=Hull.launch(dest,click,p,0);
                if(why!=null)throw new IllegalStateException(why);
                target=Vec3.atBottomCenterOf(origin.offset(0,1,-2)).add(0,.04,0);
            }
            System.out.println("CHECK/ depart "+from+" target "+dest.dimension().location()+" "+target);
        }
        if(ticks==130)ContactTrace.stage=1;
        if(ContactTrace.stage==1){
            var q=((PlayerDuck)p).vs_getQueuedPositionUpdate();
            if(q==null)return;
            ContactTrace.set(p,"queued",q.x,q.y,q.z);
            p.teleportTo(dest,target.x,target.y,target.z,180,0);
            ContactTrace.set(p,"transferred",target.x,target.y,target.z);
            ContactTrace.stage=2;
            return;
        }
        if(ContactTrace.stage!=2)return;
        var owner=drive!=null&&drive.ownedBy(p);
        long id=drive==null?-1:VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),drive.getBlockPos()).getId();
        ContactTrace.set(p,"sample",id,owner?1:0,p.position().distanceTo(target));
        if(++arrived>=160)stop=true;
    }
    public void onInitializeClient(){
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(!stop)try{sample(s);}catch(Exception e){e.printStackTrace();stop=true;}
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(!boot&&c.getOverlay()==null&&c.screen instanceof TitleScreen){
                boot=true;
                c.createWorldOpenFlows().loadLevel(c.screen,"Whitecap");
                return;
            }
            var p=c.player;
            if(p==null)return;
            if(ContactTrace.stage==1&&!sent){
                sent=true;
                DeckUse.report(p);
                p.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                        p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot(),p.onGround()));
            }
            if(ContactTrace.stage==2){
                var ride=((IEntityDraggingInformationProvider)p).getDraggingInformation();
                System.out.println("CHECK/ client,"+System.nanoTime()+","+p.level().dimension().location()+","+
                    p.getX()+","+p.getY()+","+p.getZ()+","+p.onGround()+","+p.getHealth()+","+
                    ride.getLastShipStoodOn()+","+Cockpit.ticks+","+Cockpit.pilot);
            }
            if(stop)c.stop();
        });
    }
}
