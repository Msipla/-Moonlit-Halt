package dev.mispla.wayfarer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.mispla.wayfarer.DeckPacket;
import kotlin.Unit;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.valkyrienskies.core.internal.world.VsiPlayer;
import org.valkyrienskies.mod.common.networking.PacketPlayerShipMotion;
import org.valkyrienskies.mod.common.networking.VSGamePackets;
import org.valkyrienskies.mod.common.util.MinecraftPlayer;

/**
 * Fabric VS 2.4.11 receives player motion on Netty. Its handler can call
 * setPos while the server is iterating the same entity section. Schedule
 * the whole pairing with vanilla movement, including the pending-position
 * flags. The packet is already decoded. No buffer crosses the thread boundary.
 */
@Mixin(value=VSGamePackets.class,remap=false)
abstract class ShipMotionMixin {
    // Kotlin handler name in the pinned VS build. Recheck when upgrading VS.
    @WrapMethod(method="registerHandlers$lambda$11$lambda$8",remap=false,require=1)
    private static Unit wayfarer$onServer(PacketPlayerShipMotion motion,VsiPlayer peer,Operation<Unit> original){
        if(!(peer instanceof MinecraftPlayer sender) || !(sender.getPlayer() instanceof ServerPlayer p))
            return original.call(motion,peer);
        if(p.server.isSameThread())return wayfarer$apply(p,motion,peer,original);
        p.server.execute(()->{
            if(!p.isRemoved() && p.server.getPlayerList().getPlayer(p.getUUID())==p)
                wayfarer$apply(p,motion,peer,original);
        });
        return Unit.INSTANCE;
    }

    @org.spongepowered.asm.mixin.Unique
    private static Unit wayfarer$apply(ServerPlayer p,PacketPlayerShipMotion motion,VsiPlayer peer,Operation<Unit> original){
        if(p.connection instanceof DeckPacket.Receiver receiver && receiver.wayfarer$inTransit(motion.getShipID()))
            return Unit.INSTANCE;
        var result=original.call(motion,peer);
        if(p.connection instanceof DeckPacket.Receiver receiver)receiver.wayfarer$shipMotion(motion.getShipID());
        return result;
    }
}
