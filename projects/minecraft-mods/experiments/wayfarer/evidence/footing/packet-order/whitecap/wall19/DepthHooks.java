package dev.mispla.wayfarer.probes;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.core.internal.collision.VsiConvexPolygonc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;

@Mixin(value=EntityShipCollisionUtils.class,remap=false)
abstract class DepthHooks {
    @Unique private static final ThreadLocal<Integer> count=ThreadLocal.withInitial(()->-1);
    @Inject(method="getShipPolygonsCollidingWithEntity",at=@At("RETURN"),remap=false,require=1)
    private void surfaces(Entity e,Vec3 v,AABB box,Level w,CallbackInfoReturnable<List<VsiConvexPolygonc>> result){
        if(!(e instanceof LocalPlayer || e instanceof ServerPlayer) || e.tickCount>100)return;
        var all=result.getReturnValue();
        count.set(all.size());
        double highest=Double.NEGATIVE_INFINITY;
        for(var shape:all){
            var bounds=shape.getEnclosingAABB(new org.joml.primitives.AABBd());
            if(bounds.minX()<=e.getX() && bounds.maxX()>=e.getX() &&
                    bounds.minZ()<=e.getZ() && bounds.maxZ()>=e.getZ() && bounds.maxY()<=e.getY()+.10)
                highest=Math.max(highest,bounds.maxY());
        }
        System.out.println("CHECK/ faces,"+System.nanoTime()+","+w.isClientSide+","+e.tickCount+","+
                e.getY()+","+highest+","+all.size());
    }
    @Inject(method="adjustEntityMovementForShipCollisions",at=@At("RETURN"),remap=false,require=1)
    private void resolve(Entity e,Vec3 v,AABB box,Level w,CallbackInfoReturnable<Vec3> result){
        if(!(e instanceof LocalPlayer || e instanceof ServerPlayer) || e.tickCount>100)return;
        var core=new BlockPos(-28669952,119,12290048);
        var hull=VSGameUtilsKt.getLoadedShipManagingPos(w,core);
        var local=hull==null?new Vector3d(Double.NaN):hull.getWorldToShip().transformPosition(
            new Vector3d(e.getX(),e.getY(),e.getZ())).sub(core.getX(),core.getY(),core.getZ());
        if(hull!=null && e instanceof LocalPlayer && e.tickCount<=100){
            var bounds=hull.getWorldAABB();
            boolean nearby=false;
            for(var candidate:VSGameUtilsKt.getShipsIntersecting(w,e.getBoundingBox().inflate(.01)))
                nearby|=candidate==hull;
            System.out.println("CHECK/ hull,"+System.nanoTime()+","+e.tickCount+","+nearby+","+
                    hull.getVelocity().lengthSquared()+","+hull.getAngularVelocity().lengthSquared()+","+
                    bounds.minX()+","+bounds.minY()+","+bounds.minZ()+","+
                    bounds.maxX()+","+bounds.maxY()+","+bounds.maxZ());
        }
        var after=result.getReturnValue();
        System.out.println("CHECK/ depth,"+System.nanoTime()+","+w.isClientSide+","+e.tickCount+","+
                e.getX()+","+e.getY()+","+e.getZ()+","+local.x+","+local.y+","+local.z+","+
                box.minY+","+v.x+","+v.y+","+v.z+","+count.get()+","+after.x+","+after.y+","+after.z);
        count.set(-1);
    }
}

@Mixin(ClientPacketListener.class)
abstract class CorrectionHooks {
    @Inject(method="method_11157",at=@At("HEAD"),remap=false,require=1)
    private void correction(ClientboundPlayerPositionPacket p,CallbackInfo ci){
        var mc=Minecraft.getInstance();
        if(mc.isSameThread()&&mc.player!=null)
            System.out.println("CHECK/ correction "+System.nanoTime()+" "+mc.player.tickCount+" "+
                mc.player.position()+" -> "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.getRelativeArguments());
    }
}
