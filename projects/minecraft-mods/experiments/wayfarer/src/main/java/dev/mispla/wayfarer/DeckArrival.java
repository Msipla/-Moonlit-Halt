package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;

/** A loaded keel can disappear from the spatial query several ticks after
 * login. Before the first step, identify the deck under the saved feet.
 * After walking, only follow uninterrupted contact with that same ship. */
public final class DeckArrival {
    public static final DeckArrival INSTANCE=new DeckArrival();
    private static final int LOGIN_TICKS=100;
    private LocalPlayer rider;
    private Vec3 held;
    private Long originalDeck;
    private boolean done;
    // Chunk updates can rebuild a block entity without changing the deck.
    private record Keel(long shipId, BlockPos pos) {}
    private Keel keel;

    private DeckArrival(){}

    void tick(Minecraft mc){
        var p=mc.player;
        if(rider!=p){rider=p;held=null;originalDeck=null;keel=null;done=false;}
        if(p==null || done || mc.isPaused())return;
        if(held==null){
            if(EntityShipCollisionUtils.isCollidingWithUnloadedShips(p))held=p.position();
            else done=true;
        }
        if(p.tickCount>=LOGIN_TICKS || !standing(p)){
            keel=null;
            done=true;
        }else if(held!=null){
            if(!moved(p)){
                if(originalDeck==null)originalDeck=contact(p);
            }else if(keel==null && (originalDeck==null || !originalDeck.equals(contact(p)))){
                done=true;
            }
        }
    }

    // EntityDragger increments the counter between the last ground solve
    // and the next movement. Do not adopt the longer VS airborne grace.
    private static Long contact(LocalPlayer p){
        if(!p.onGround() || !(p instanceof IEntityDraggingInformationProvider rider))return null;
        var ride=rider.getDraggingInformation();
        return ride.getTicksSinceStoodOnShip()<=1 ? ride.getLastShipStoodOn() : null;
    }

    private boolean moved(LocalPlayer p){
        return p.position().distanceToSqr(held)>1e-6;
    }

    private static boolean standing(LocalPlayer p){
        return p.isAlive() && !p.isSleeping() && !p.isPassenger() && !p.isSpectator()
            && !p.getAbilities().flying && !p.isFallFlying() && !p.isInWater()
            && p.getDeltaMovement().y<=.001 && !p.input.jumping;
    }

    private static boolean supported(LoadedShip ship,LocalPlayer p){
        if(ship==null || ship.getVelocity().lengthSquared()>1e-8
                || ship.getAngularVelocity().lengthSquared()>1e-8)return false;
        var w=p.level();
        var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
        var floor=Boarding.footing(local);
        return w.hasChunkAt(floor) && VSGameUtilsKt.getLoadedShipManagingPos(w,floor)==ship
            && Boarding.supported(w.getBlockState(floor),w,floor,local);
    }

    public Iterable<LoadedShip> candidates(Iterable<LoadedShip> ships,Entity entity){
        if(!(entity instanceof LocalPlayer p) || rider!=p || done || held==null)return ships;
        if(ships.iterator().hasNext() || !standing(p)){
            keel=null;
            return ships;
        }
        var w=p.level();
        if(keel!=null){
            var pos=keel.pos;
            if(w.hasChunkAt(pos) && w.getBlockEntity(pos) instanceof Drive d && !d.isRemoved()){
                var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,pos);
                if(ship!=null && ship.getId()==keel.shipId && supported(ship,p) && d.contains(ship,p))
                    return List.of(ship);
            }
            keel=null;
            return ships;
        }
        if(moved(p) && (originalDeck==null || !originalDeck.equals(contact(p))))return ships;
        var dimension=VSGameUtilsKt.getDimensionId(w);
        for(var ship:VSGameUtilsKt.getShipObjectWorld(w).getLoadedShips()){
            if(originalDeck!=null && ship.getId()!=originalDeck)continue;
            if(!dimension.equals(ship.getChunkClaimDimension()) || !supported(ship,p))continue;
            // Search loaded chunks once per gap. The ordinary VS narrow phase
            // still checks the actual shapes and resolves the requested motion.
            ship.getActiveChunksSet().forEach((x,z)->{
                if(keel!=null)return;
                var c=w.getChunkSource().getChunkNow(x,z);
                if(c==null)return;
                for(var b:c.getBlockEntities().values()){
                    if(b instanceof Drive d && !d.isRemoved() && VSGameUtilsKt.getLoadedShipManagingPos(w,b.getBlockPos())==ship
                            && d.contains(ship,p)){
                        keel=new Keel(ship.getId(),d.getBlockPos());
                        break;
                    }
                }
            });
            if(keel!=null)return List.of(ship);
        }
        return ships;
    }
}
