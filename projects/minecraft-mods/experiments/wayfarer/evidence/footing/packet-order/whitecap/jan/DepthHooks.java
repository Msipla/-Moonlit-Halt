package dev.mispla.wayfarer.probes;

import java.util.List;
import dev.mispla.wayfarer.Probe;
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
    private void surfaces(Entity e,Vec3 v,AABB box,Level w,CallbackInfoReturnable<List<?>> result){
        if(e instanceof LocalPlayer||e instanceof ServerPlayer)count.set(result.getReturnValue().size());
    }
    @Inject(method="adjustEntityMovementForShipCollisions",at=@At("RETURN"),remap=false,require=1)
    private void resolve(Entity e,Vec3 v,AABB box,Level w,CallbackInfoReturnable<Vec3> result){
        if(!(e instanceof LocalPlayer || e instanceof ServerPlayer))return;
        var core=Probe.CORE;
        var hull=VSGameUtilsKt.getLoadedShipManagingPos(w,core);
        var local=hull==null?new Vector3d(Double.NaN):hull.getWorldToShip().transformPosition(
            new Vector3d(e.getX(),e.getY(),e.getZ())).sub(core.getX(),core.getY(),core.getZ());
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
