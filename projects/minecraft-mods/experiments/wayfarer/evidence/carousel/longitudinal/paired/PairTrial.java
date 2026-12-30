package dev.mispla.wayfarer;

import net.minecraft.server.level.ServerPlayer;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;
import org.valkyrienskies.mod.mixinducks.world.entity.PlayerDuck;

/** Isolated integrated-server experiment for one observer. No release entry point. */
final class PairTrial {
    private static ServerPlayer last;
    private static long hull;
    private static boolean fresh;

    static void observed(ServerPlayer player,long ship){
        last=player;
        hull=ship;
        fresh=true;
    }
    static boolean after(ServerPlayer p,Probe probe){
        if(!fresh||last!=p)return false;
        fresh=false;
        if(probe==null||probe.k==null||probe.d==null||p.server.isDedicatedServer()
                ||p.isPassenger()||p.isSleeping()||p.isSpectator()||!p.isAlive()
                ||p.getAbilities().flying||p.isSwimming()||p.isFallFlying())return false;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),probe.k);
        if(ship==null||ship.getId()!=hull||Drive.aboard(p)!=probe.d)return false;
        var info=((IEntityDraggingInformationProvider)p).getDraggingInformation();
        if(!info.isEntityBeingDraggedByAShip()||info.getLastShipStoodOn()!=hull
                ||info.getTicksSinceStoodOnShip()>1||info.getServerRelativePlayerPosition()==null)return false;
        var state=(PlayerDuck)p;
        if(!state.vs_handledMovePacket()||state.vs_getQueuedPositionUpdate()!=null)return false;
        state.vs_setHandledMovePacket(false);
        return true;
    }
}
