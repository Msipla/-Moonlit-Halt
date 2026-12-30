package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** VS collision can become available a few ticks after login. Only correct a fall
 * directly through the original floor of the owner's stationary base. */
final class Boarding {
    private record Entry(Vec3 feet,int tick,String dimension,int retries){}
    private static final Map<ServerPlayer,Entry> arriving=new WeakHashMap<>();

    static void join(ServerPlayer p){
        arriving.put(p,new Entry(p.position(),p.tickCount,p.level().dimension().location().toString(),1));
    }
    static boolean dropped(Vec3 from,Vec3 now){
        double dx=from.x-now.x,dz=from.z-now.z,fall=from.y-now.y;
        return dx*dx+dz*dz<=.16&&fall>=1.05&&fall<=32;
    }
    // An old save on a moving deck can reopen 0.16 above its supporting
    // face. Sample just below the entire gap, including at integer heights.
    private static final double MAX_GAP=.20;
    static BlockPos footing(Vector3d local){
        return BlockPos.containing(local.x,local.y-MAX_GAP-.01,local.z);
    }
    private static boolean nearTop(double y,double top){
        return top>0&&y>=top-.08&&y<=top+MAX_GAP;
    }
    static boolean supported(BlockState state,BlockGetter w,BlockPos floor,Vector3d local){
        double y=local.y-floor.getY();
        if(Loft.fixedStep(state)){
            double x=local.x-floor.getX(),z=local.z-floor.getZ(),top=0;
            for(var b:state.getCollisionShape(w,floor).toAabbs())
                if(x>=b.minX&&x<=b.maxX&&z>=b.minZ&&z<=b.maxZ)top=Math.max(top,b.maxY);
            return nearTop(y,top);
        }
        return nearTop(y,1)&&state.isCollisionShapeFullBlock(w,floor)&&!(state.getBlock() instanceof SlideRail.Shoe);
    }
    // Check the owner independently of the crew box: a late hull can leave
    // their feet well below it. Never broaden the pilot or passenger search.
    static void check(Drive d,LoadedServerShip ship,ServerLevel w,UUID owner){
        if(owner==null||arriving.isEmpty()||!(w.getEntity(owner) instanceof ServerPlayer p))return;
        var entry=arriving.get(p);
        if(entry==null)return;
        var feet=entry.feet;
        if(p.tickCount-entry.tick>120||!p.isAlive()||p.isSleeping()||p.isPassenger()||p.isSpectator()||p.getAbilities().flying||
            !w.dimension().location().toString().equals(entry.dimension)||
            Math.hypot(p.getX()-feet.x,p.getZ()-feet.z)>.4||p.getY()>feet.y+.5){
            arriving.remove(p);return;
        }
        if(!ship.isStatic()||!d.ownedBy(p)||d.slide.moving()||!dropped(feet,p.position()))return;
        var local=ship.getWorldToShip().transformPosition(new Vector3d(feet.x,feet.y,feet.z));
        var floor=footing(local);
        if(!w.hasChunkAt(floor)
            ||VSGameUtilsKt.getLoadedShipManagingPos(w,floor)!=ship)return;
        if(!supported(w.getBlockState(floor),w,floor,local))return;
        var target=p.getBoundingBox().move(feet.subtract(p.position())).move(0,.04,0);
        if(!w.noCollision(p,target))return;
        // The client may still lack collision on the first acknowledgement.
        // Allow one more correction, without moving the original deadline.
        if(entry.retries==0)arriving.remove(p);
        else arriving.put(p,new Entry(feet,entry.tick,entry.dimension,entry.retries-1));
        p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
        p.connection.teleport(feet.x,feet.y+.04,feet.z,p.getYRot(),p.getXRot());
        d.say(p,"基地已就绪 · 已回到登录位置");
    }
}
