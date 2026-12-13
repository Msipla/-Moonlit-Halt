package dev.mispla.wayfarer.mixin;

import dev.mispla.wayfarer.Cabin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
abstract class CabinParticlesMixin {
    @Inject(method="createParticle",at=@At("HEAD"),cancellable=true)
    private void wayfarer$dryVolume(ParticleOptions options, double x, double y, double z,
                                     double dx, double dy, double dz, CallbackInfoReturnable<Particle> result) {
        var type=options.getType();
        if(type!=ParticleTypes.BUBBLE && type!=ParticleTypes.BUBBLE_POP && type!=ParticleTypes.SPLASH
            && type!=ParticleTypes.BUBBLE_COLUMN_UP && type!=ParticleTypes.UNDERWATER) return;
        var p=Minecraft.getInstance().player;
        if(p!=null && p.distanceToSqr(x,y,z)<144 && Cabin.dry(p,new Vec3(x,y,z)))result.setReturnValue(null);
    }
}
