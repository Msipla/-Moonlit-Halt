package dev.mispla.wayfarer;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;

/** One VS dispatch, scoped to the connection that will receive the next move. */
public record DeckPacket(ServerPlayer rider, ServerLevel level, long ship, int tick, int teleport, Vec3 queued) {
    public interface Receiver {
        void wayfarer$shipMotion(long ship);
    }

    // A jump can leave the deck for several ticks. Follow the normal VS dragging
    // lifetime, but require the real Wayfarer hull to still contain this player.
    public static boolean aboard(ServerPlayer p,long id){
        if(id<0||p.isRemoved()||!p.isAlive()||p.isPassenger()||p.isSleeping()||p.isSpectator()
            ||p.getAbilities().flying||p.isSwimming()||p.isFallFlying()
            ||!(p instanceof IEntityDraggingInformationProvider provider))return false;
        var ride=provider.getDraggingInformation();
        if(!ride.isEntityBeingDraggedByAShip()||ride.getLastShipStoodOn()==null
            ||ride.getLastShipStoodOn()!=id||ride.getServerRelativePlayerPosition()==null)return false;
        var drive=Drive.aboard(p);
        if(drive==null)return false;
        var hull=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),drive.getBlockPos());
        return hull!=null&&hull.getId()==id;
    }

    public boolean current(ServerPlayer p,int lastTeleport){
        return p==rider && p.serverLevel()==level && teleport==lastTeleport
            && tick==p.server.getTickCount() && aboard(p,ship);
    }
}
