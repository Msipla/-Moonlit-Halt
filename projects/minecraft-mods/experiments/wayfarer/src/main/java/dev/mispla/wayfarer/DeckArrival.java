package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;

/** Inspect the first release of a stationary player held by VS during login. */
final class DeckArrival {
    private LocalPlayer rider;
    private Vec3 held;
    private boolean done;
    private static final int LOGIN_TICKS=100;

    void tick(Minecraft mc){
        var p=mc.player;
        if(rider!=p){rider=p;held=null;done=false;}
        if(p==null || done || mc.isPaused())return;
        if(p.tickCount>LOGIN_TICKS || held!=null && p.position().distanceToSqr(held)>1e-6){
            done=true;
            return;
        }
        if(EntityShipCollisionUtils.isCollidingWithUnloadedShips(p)){
            if(held==null)held=p.position();
            return;
        }
        // VS can hold position but leave gravity running for many ticks.
        // After the initial load, never intervene on later chunk crossings.
        done=true;
        if(held==null)return;
        var v=p.getDeltaMovement();
        if(v.y>=0 || !p.isAlive() || p.isSleeping()
                || p.isPassenger() || p.isSpectator() || p.getAbilities().flying || p.isFallFlying()
                || p.isInWater() || !supported(p))return;
        p.setDeltaMovement(v.x,0,v.z);
    }

    private static boolean supported(LocalPlayer p){
        var w=p.level();
        for(var ship:VSGameUtilsKt.getShipsIntersecting(w,p.getBoundingBox().inflate(.01))){
            if(ship.getVelocity().lengthSquared()>1e-8 || ship.getAngularVelocity().lengthSquared()>1e-8)continue;
            var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
            var floor=Boarding.footing(local);
            if(!w.hasChunkAt(floor) || VSGameUtilsKt.getLoadedShipManagingPos(w,floor)!=ship
                    || !Boarding.supported(w.getBlockState(floor),w,floor,local))continue;
            // A plain world floor or a ship from another mod is not enough.
            // Inspect loaded ship chunks once without requesting missing ones.
            boolean[] found={false};
            ship.getActiveChunksSet().forEach((x,z)->{
                if(found[0])return;
                var c=w.getChunkSource().getChunkNow(x,z);
                if(c==null)return;
                for(var b:c.getBlockEntities().values()){
                    if(b instanceof Drive d && !d.isRemoved() && VSGameUtilsKt.getLoadedShipManagingPos(w,b.getBlockPos())==ship
                            && d.contains(ship,p)){found[0]=true;break;}
                }
            });
            if(found[0])return true;
        }
        return false;
    }
}
