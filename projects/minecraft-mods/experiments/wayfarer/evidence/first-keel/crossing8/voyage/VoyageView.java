package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Observe the vessel lamp with a rule. The camera only turns when moored. */
public class VoyageView extends SeaRun {
    volatile int card;
    int prior,frames,saved;
    BerthCargo.Result last;
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            int at=card;
            if(at==0||c.player==null||c.level==null||done||saved==at)return;
            if(at!=prior){prior=at;frames=0;}
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,lamp);
            if(ship==null||!(c.level.getBlockEntity(lamp) instanceof BerthLamp.Lens deck))return;
            var point=ship.getShipToWorld().transformPosition(new Vector3d(lamp.getX()+.5,lamp.getY()+.5,lamp.getZ()+.5));
            var v=new Vec3(point.x,point.y,point.z).subtract(c.player.getEyePosition());
            c.player.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
            c.player.setXRot((float)Math.toDegrees(-Math.atan2(v.y,v.horizontalDistance())));
            var expect=at==10?BerthCargo.Result.PAIR:BerthCargo.Result.ENOUGH;
            if(deck.result!=expect||deck.cargo!=null||!deck.assigned)return;
            if(++frames<6)return;
            say("HUD "+at+" "+deck.result+" "+deck.quota+" "+c.hitResult);
            Screenshot.grab(c.gameDirectory,world+"-"+at+".png",c.getMainRenderTarget(),m->say(m.getString()));
            saved=at;
        });
    }
    @Override void test(ServerPlayer p){
        super.test(p);
        if(stage<5||done)return;
        var deck=lens(p,lamp);
        if(deck.result!=last){
            last=deck.result;
            var tag=deck.getUpdateTag();
            if(tag.contains("Freight")||tag.size()>4)throw new IllegalStateException("private data");
            say("delivery "+tick+" "+stage+" "+last+" "+tag);
        }
        card=(stage==6&&age>22||stage==10&&age>16&&age<42||stage==12&&age>76)?stage:0;
    }
}
