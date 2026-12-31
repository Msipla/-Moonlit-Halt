package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.core.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

public class WatchFour extends CargoTrial {
    final BlockPos anchor=new BlockPos(-28669952,119,12290048);
    Vec3 feet;
    int t,ct;
    @Override public void onInitializeClient(){
        ServerPlayConnectionEvents.JOIN.register((handler,sender,s)->{
            feet=handler.player.position();
            say("join "+feet+" playerTick="+handler.player.tickCount);
        });
        ServerTickEvents.START_SERVER_TICK.register(s->{
            if(feet==null||done||s.getPlayerList().getPlayers().isEmpty()||++t>140)return;
            var p=s.getPlayerList().getPlayers().get(0);
            var w=p.serverLevel();
            var h=VSGameUtilsKt.getLoadedShipManagingPos(w,anchor);
            var local=h==null?null:h.getWorldToShip().transformPosition(new Vector3d(feet.x,feet.y,feet.z));
            var base=local==null?null:Boarding.footing(local);
            boolean blocks=base!=null&&w.hasChunkAt(base);
            boolean supports=blocks&&Boarding.supported(w.getBlockState(base),w,base,local);
            boolean valid=blocks&&VSGameUtilsKt.getLoadedShipManagingPos(w,base)==h;
            boolean stat=h!=null&&h.isStatic();
            boolean drive=w.hasChunkAt(anchor)&&w.getBlockEntity(anchor) instanceof Drive motor&&motor.ownedBy(p);
            boolean free=blocks&&w.noCollision(p,p.getBoundingBox().move(feet.subtract(p.position())).move(0,.04,0));
            boolean inside=drive&&h!=null&&((Drive)w.getBlockEntity(anchor)).contains(h,p);
            boolean crew=Drive.aboard(p)!=null;
            say("watch "+t+" "+p.tickCount+" "+p.getY()+" "+p.onGround()+" "+p.getHealth()+" "+blocks+" "+supports+
                " "+valid+" "+stat+" "+drive+" "+free+" "+Boarding.dropped(feet,p.position())+" "+ready+" "+Math.hypot(p.getX()-feet.x,p.getZ()-feet.z)+" "+inside+" "+crew);
            if(t==140&&p.getY()<feet.y-1){check(false,"fall persisted");}
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(c.player!=null&&c.level!=null&&++ct<=100){
                boolean has=c.level.hasChunkAt(anchor);
                say("view "+ct+" "+c.player.getY()+" "+c.player.onGround()+" "+has+" "+(VSGameUtilsKt.getLoadedShipManagingPos(c.level,anchor)!=null)+" "+ready);
            }
        });
        super.onInitializeClient();
    }
    @Override void test(net.minecraft.server.level.ServerPlayer p){
        if(t>=140){check(Math.abs(p.getY()-feet.y)<.3&&p.isAlive(),"still aboard at 140");done=true;}
    }
}
