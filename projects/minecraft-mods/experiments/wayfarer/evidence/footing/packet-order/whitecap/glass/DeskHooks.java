package dev.mispla.wayfarer.probes;
import dev.mispla.wayfarer.Probe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="dev.mispla.wayfarer.HelmRenderer",remap=false)
abstract class DeskHooks {
    @Inject(method="render", at=@At("HEAD"), remap=false, require=1)
    private void start(CallbackInfo ci){Probe.atHelm=true;}
    @Inject(method="render", at=@At("RETURN"), remap=false, require=1)
    private void end(CallbackInfo ci){Probe.atHelm=false;}
}
