package dev.mispla.wayfarer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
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
        if(!(peer instanceof MinecraftPlayer sender) || !(sender.getPlayer() instanceof ServerPlayer p)
                || p.server.isSameThread())return original.call(motion,peer);
        p.server.execute(()->{
            if(!p.isRemoved() && p.server.getPlayerList().getPlayer(p.getUUID())==p)
                original.call(motion,peer);
        });
        return Unit.INSTANCE;
    }
}
