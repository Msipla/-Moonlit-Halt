package dev.mispla.wayfarer.mixin;

import dev.mispla.wayfarer.Cabin;
import net.minecraft.tags.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class WaterMixin {
    @Inject(method="isEyeInFluid",at=@At("HEAD"),cancellable=true)
    private void wayfarer$eye(TagKey<Fluid> fluid,CallbackInfoReturnable<Boolean> result) {
        if(fluid==FluidTags.WATER && (Object)this instanceof Player p && Cabin.dry(p,p.getEyePosition()))result.setReturnValue(false);
    }
    @Inject(method="updateFluidHeightAndDoFluidPushing",at=@At("HEAD"),cancellable=true)
    private void wayfarer$hull(TagKey<Fluid> fluid,double scale,CallbackInfoReturnable<Boolean> result) {
        if(fluid==FluidTags.WATER && (Object)this instanceof Player p && Cabin.dry(p,p.getEyePosition()))result.setReturnValue(false);
    }
}
