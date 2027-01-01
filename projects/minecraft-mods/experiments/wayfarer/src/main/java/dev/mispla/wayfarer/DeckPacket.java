package dev.mispla.wayfarer;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4dc;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.EntityDraggingInformation;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;
import org.valkyrienskies.mod.mixinducks.world.entity.PlayerDuck;

/** One VS dispatch, scoped to the connection that will receive the next move. */
public record DeckPacket(ServerPlayer rider, ServerLevel level, LoadedServerShip ship, int tick,
                         int teleport, Vec3 queued, Vector3dc feet) {
    public interface Receiver {
        boolean wayfarer$inTransit(long ship);
        void wayfarer$shipMotion(long ship);
    }

    // A jump can leave the deck for several ticks. Follow the normal VS dragging
    // lifetime, but require the real Wayfarer hull to still contain this player.
    private static LoadedServerShip aboard(ServerPlayer p,long id){
        if(id<0||p.isRemoved()||!p.isAlive()||p.isPassenger()||p.isSleeping()||p.isSpectator()
            ||p.getAbilities().flying||p.isSwimming()||p.isFallFlying()
            ||!(p instanceof IEntityDraggingInformationProvider provider))return null;
        var ride=provider.getDraggingInformation();
        if(!ride.isEntityBeingDraggedByAShip()||ride.getLastShipStoodOn()==null
            ||ride.getLastShipStoodOn()!=id||ride.getServerRelativePlayerPosition()==null)return null;
        var drive=Drive.aboard(p);
        if(drive==null)return null;
        var hull=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),drive.getBlockPos());
        return hull!=null&&hull.getId()==id?hull:null;
    }

    public static long departure(ServerPlayer p){
        var drive=Drive.aboard(p);
        if(drive==null)return -1;
        var hull=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),drive.getBlockPos());
        return hull==null?-1:hull.getId();
    }

    private static Vector3dc contact(ServerPlayer p){
        return ((IEntityDraggingInformationProvider)p).getDraggingInformation().getServerRelativePlayerPosition();
    }

    public static DeckPacket receive(ServerPlayer p,long id,int teleport){
        var hull=aboard(p,id);
        if(hull==null)return null;
        var state=(PlayerDuck)p;
        return state.vs_handledMovePacket()?null:new DeckPacket(p,p.serverLevel(),hull,
                p.server.getTickCount(),teleport,state.vs_getQueuedPositionUpdate(),contact(p));
    }

    // Bound the receipt as well as the contact. Standing still on a ship
    // can keep the VS contact alive indefinitely.
    static boolean fresh(int age,Vec3 queue){
        return age==0 || age>0 && age<EntityDraggingInformation.TICKS_TO_DRAG_ENTITIES && queue!=null;
    }

    public boolean current(ServerPlayer p,int lastTeleport){
        int age=p.server.getTickCount()-tick;
        return p==rider && p.serverLevel()==level && teleport==lastTeleport
            && fresh(age,queued) && aboard(p,ship.getId())==ship;
    }

    // A server tick may separate two adjacent packets. VS queued a world point
    // before the hull advanced. Only refresh that exact, unconsumed queue entry.
    public DeckPacket prepare(ServerPlayer p,int lastTeleport,PlayerDuck state){
        if(state.vs_handledMovePacket() || state.vs_getQueuedPositionUpdate()!=queued
                || !current(p,lastTeleport))return null;
        if(p.server.getTickCount()==tick)return this;
        if(contact(p)!=feet)return null;
        var target=project(feet,ship.getShipToWorld(),p.getBoundingBox());
        if(target==null)return null;
        state.vs_setQueuedPositionUpdate(target);
        return new DeckPacket(rider,level,ship,tick,teleport,target,feet);
    }

    static Vec3 project(Vector3dc feet,Matrix4dc transform,AABB body){
        var carried=DeckMotion.carriedBox(feet,transform,body);
        if(carried==null)return null;
        return new Vec3((carried.minX+carried.maxX)*.5,carried.minY,(carried.minZ+carried.maxZ)*.5);
    }
}
