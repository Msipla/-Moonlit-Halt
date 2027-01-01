package dev.mispla.wayfarer.probes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.mispla.wayfarer.MarinerProbe;

// Count calls on the integrated server. Do not redirect or replace lookups.
@Mixin(targets="dev.mispla.wayfarer.Passage",remap=false)
abstract class SoundingHooks {
    @Inject(method="column",at=@At("HEAD"),remap=false,require=1)
    private static void sample(CallbackInfoReturnable<Boolean> ci){MarinerProbe.columns++;}
    @Inject(method="obstructed",at=@At("HEAD"),remap=false,require=1)
    private static void block(CallbackInfoReturnable<Boolean> ci){MarinerProbe.blocks++;}
    @Inject(method="sweptTurn",at=@At("HEAD"),remap=false,require=1)
    private void start(CallbackInfoReturnable<Boolean> ci){MarinerProbe.start=System.nanoTime();}
    @Inject(method="sweptTurn",at=@At("RETURN"),remap=false,require=1)
    private void end(CallbackInfoReturnable<Boolean> ci){MarinerProbe.sweep=System.nanoTime()-MarinerProbe.start;}
}
