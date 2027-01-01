package dev.mispla.wayfarer.probes;

import dev.mispla.wayfarer.ContactTrace;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.valkyrienskies.core.internal.world.VsiPlayer;
import org.valkyrienskies.mod.common.networking.PacketPlayerShipMotion;
import org.valkyrienskies.mod.common.networking.VSGamePackets;
import org.valkyrienskies.mod.common.util.MinecraftPlayer;

// Observation only. These method names are pinned to Fabric MC 1.20.1 / VS 2.4.11.
@Mixin(value=VSGamePackets.class,remap=false)
abstract class MotionHooks {
    @Inject(method="registerHandlers$lambda$11$lambda$8",at=@At("HEAD"),remap=false,require=1)
    private static void begin(PacketPlayerShipMotion m,VsiPlayer peer,CallbackInfoReturnable<kotlin.Unit> ci){
        if(peer instanceof MinecraftPlayer s && s.getPlayer() instanceof ServerPlayer player)
            ContactTrace.message(player,"ship_in",m);
    }
    @Inject(method="registerHandlers$lambda$11$lambda$8",at=@At("RETURN"),remap=false,require=1)
    private static void finish(PacketPlayerShipMotion m,VsiPlayer peer,CallbackInfoReturnable<kotlin.Unit> ci){
        if(peer instanceof MinecraftPlayer s && s.getPlayer() instanceof ServerPlayer player)
            ContactTrace.message(player,"ship_out",m);
    }
}

@Mixin(value=ServerGamePacketListenerImpl.class,priority=1190)
abstract class PlayerHooks {
    @Inject(method="method_12063",at=@At("HEAD"),remap=false,require=1)
    private void begin(ServerboundMovePlayerPacket packet,CallbackInfo ci){
        ContactTrace.vanilla(((ServerGamePacketListenerImpl)(Object)this).player,"walk_in",packet);
    }
    @Inject(method="method_12063",at=@At("RETURN"),remap=false,require=1)
    private void finish(ServerboundMovePlayerPacket packet,CallbackInfo ci){
        ContactTrace.vanilla(((ServerGamePacketListenerImpl)(Object)this).player,"walk_out",packet);
    }
}

@Mixin(Entity.class)
abstract class PositionHooks {
    @Inject(method="method_23327(DDD)V",at=@At("HEAD"),remap=false,require=1)
    private void before(double x,double y,double z,CallbackInfo ci){
        if((Object)this instanceof ServerPlayer player)ContactTrace.set(player,"set_in",x,y,z);
    }
    @Inject(method="method_23327(DDD)V",at=@At("RETURN"),remap=false,require=1)
    private void after(double x,double y,double z,CallbackInfo ci){
        if((Object)this instanceof ServerPlayer player)ContactTrace.set(player,"set_out",x,y,z);
    }
}
