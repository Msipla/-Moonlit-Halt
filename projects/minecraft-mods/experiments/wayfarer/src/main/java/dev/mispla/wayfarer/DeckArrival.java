package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;

/** A loaded, stationary keel can be missing from the spatial query even
 * several ticks after the first successful contact. Track only the login
 * wait at the saved feet. Movement, leaving the world or timeout retires it. */
public final class DeckArrival {
    public static final DeckArrival INSTANCE=new DeckArrival();
    private static final int LOGIN_TICKS=100;
    private LocalPlayer rider;
    private Vec3 held;
    private boolean done;

    private DeckArrival(){}

    void tick(Minecraft mc){
        var p=mc.player;
        if(rider!=p){rider=p;held=null;done=false;}
        if(p==null || done || mc.isPaused())return;
        if(held==null){
            if(EntityShipCollisionUtils.isCollidingWithUnloadedShips(p))held=p.position();
            else done=true;
        }
        if(p.tickCount>=LOGIN_TICKS || held!=null && !atRest(p))done=true;
    }

    private boolean atRest(LocalPlayer p){
        var v=p.getDeltaMovement();
        return p.position().distanceToSqr(held)<=1e-6 && v.horizontalDistanceSqr()<=1e-6 && v.y<=.001
            && p.isAlive() && !p.isSleeping() && !p.isPassenger() && !p.isSpectator()
            && !p.getAbilities().flying && !p.isFallFlying() && !p.isInWater()
            && p.input.forwardImpulse==0 && p.input.leftImpulse==0 && !p.input.jumping;
    }

    public Iterable<LoadedShip> candidates(Iterable<LoadedShip> ships,Entity entity){
        if(!(entity instanceof LocalPlayer p) || rider!=p || done || held==null
                || ships.iterator().hasNext() || !atRest(p))return ships;
        var w=p.level();
        var dimension=VSGameUtilsKt.getDimensionId(w);
        for(var ship:VSGameUtilsKt.getShipObjectWorld(w).getLoadedShips()){
            if(!dimension.equals(ship.getChunkClaimDimension())
                    || ship.getVelocity().lengthSquared()>1e-8 || ship.getAngularVelocity().lengthSquared()>1e-8)continue;
            var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
            var floor=Boarding.footing(local);
            if(!w.hasChunkAt(floor) || VSGameUtilsKt.getLoadedShipManagingPos(w,floor)!=ship
                    || !Boarding.supported(w.getBlockState(floor),w,floor,local))continue;
            // Inspect already loaded chunks only. VS will perform its own exact
            // block shape and movement tests even if the floor changed.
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
            if(found[0])return List.of(ship);
        }
        return ships;
    }
}
