package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** VS collision can become available a few ticks after login. Only correct a fall
 * directly through the original full floor of the owner's stationary base. */
final class Boarding {
    private record Entry(Vec3 feet,int tick,String dimension){}
    private static final Map<ServerPlayer,Entry> arriving=new WeakHashMap<>();

    static void join(ServerPlayer p){
        arriving.put(p,new Entry(p.position(),p.tickCount,p.level().dimension().location().toString()));
    }
    static boolean dropped(Vec3 from,Vec3 now){
        double dx=from.x-now.x,dz=from.z-now.z,fall=from.y-now.y;
        return dx*dx+dz*dz<=.16&&fall>=1.05&&fall<=7.5;
    }
    static void check(Drive d,LoadedServerShip ship,ServerPlayer p){
        var entry=arriving.get(p);
        if(entry==null)return;
        var w=p.serverLevel();var feet=entry.feet;
        if(p.tickCount-entry.tick>120||!p.isAlive()||p.isPassenger()||p.isSpectator()||p.getAbilities().flying||
            !w.dimension().location().toString().equals(entry.dimension)||
            Math.hypot(p.getX()-feet.x,p.getZ()-feet.z)>.4||p.getY()>feet.y+.5){
            arriving.remove(p);return;
        }
        if(!ship.isStatic()||!d.ownedBy(p)||d.slide.moving()||!dropped(feet,p.position()))return;
        var local=ship.getWorldToShip().transformPosition(new Vector3d(feet.x,feet.y,feet.z));
        var floor=BlockPos.containing(local.x,local.y-.1,local.z);
        if(Math.abs(local.y-floor.getY()-1)>.08||!w.hasChunkAt(floor)
            ||VSGameUtilsKt.getLoadedShipManagingPos(w,floor)!=ship)return;
        var state=w.getBlockState(floor);
        if(!state.isCollisionShapeFullBlock(w,floor)||state.is(Wayfarer.SHOE))return;
        var target=p.getBoundingBox().move(feet.subtract(p.position())).move(0,.04,0);
        if(!w.noCollision(p,target))return;
        arriving.remove(p);
        p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
        p.connection.teleport(feet.x,feet.y+.04,feet.z,p.getYRot(),p.getXRot());
        d.say(p,"基地已就绪 · 已回到登录位置");
    }
}
