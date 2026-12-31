package dev.mispla.wayfarer.probes;
import dev.mispla.wayfarer.Probe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="dev.mispla.wayfarer.RigMesh",remap=false)
abstract class BoxHooks {
    @Inject(method="box", at=@At("HEAD"), remap=false, require=1)
    private void count(CallbackInfo ci){Probe.boxes++;}
}
