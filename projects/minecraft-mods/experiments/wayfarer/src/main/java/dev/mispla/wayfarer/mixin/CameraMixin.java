package dev.mispla.wayfarer.mixin;

import dev.mispla.wayfarer.Cabin;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Inject(method="getFluidInCamera",at=@At("RETURN"),cancellable=true)
    private void wayfarer$window(CallbackInfoReturnable<FogType> result) {
        Camera camera=(Camera)(Object)this;
        if(result.getReturnValue()==FogType.WATER && camera.getEntity() instanceof Player p
            && Cabin.dry(p,camera.getPosition()))result.setReturnValue(FogType.NONE);
    }
}
