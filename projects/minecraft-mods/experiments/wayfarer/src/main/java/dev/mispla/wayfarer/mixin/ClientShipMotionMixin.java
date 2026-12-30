package dev.mispla.wayfarer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import kotlin.Unit;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.valkyrienskies.mod.common.networking.PacketEntityShipMotion;
import org.valkyrienskies.mod.common.networking.PacketMobShipRotation;
import org.valkyrienskies.mod.common.networking.VSGamePackets;

/** Client half of ShipMotionMixin for Fabric VS 2.4.11. Entity motion can
 * move an entity between sections during the picking ray's iteration.
 * Keep rotation in packet order. Never replay a packet into a new level. */
@Mixin(value=VSGamePackets.class,remap=false)
abstract class ClientShipMotionMixin {
    @WrapMethod(method="registerHandlers$lambda$11$lambda$6",remap=false,require=1)
    private static Unit wayfarer$motion(PacketEntityShipMotion packet,Operation<Unit> original){
        return wayfarer$dispatch(packet,original);
    }

    @WrapMethod(method="registerHandlers$lambda$11$lambda$7",remap=false,require=1)
    private static Unit wayfarer$rotation(PacketMobShipRotation packet,Operation<Unit> original){
        return wayfarer$dispatch(packet,original);
    }

    @org.spongepowered.asm.mixin.Unique
    private static Unit wayfarer$dispatch(Object packet,Operation<Unit> original){
        var mc=Minecraft.getInstance();
        if(mc==null)return Unit.INSTANCE;
        if(mc.isSameThread())return original.call(packet);
        var level=mc.level;
        if(level!=null)mc.execute(()->{
            if(mc.level==level)original.call(packet);
        });
        return Unit.INSTANCE;
    }
}
