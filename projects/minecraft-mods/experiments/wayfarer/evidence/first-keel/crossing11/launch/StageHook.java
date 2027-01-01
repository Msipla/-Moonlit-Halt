package dev.mispla.clock;
import dev.mispla.wayfarer.LaunchTime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Read-only markers in the intermediary build, never shipped. */
@Mixin(targets="dev.mispla.wayfarer.Hull",remap=false)
abstract class StageHook {
    @Inject(method="launch",at=@At("HEAD"))
    private static void start(CallbackInfoReturnable<String> c){LaunchTime.stamp("kit");}
    @Inject(method="launch",at=@At(value="INVOKE",target="Ldev/mispla/wayfarer/Hull;survey(Lnet/minecraft/class_1937;Lnet/minecraft/class_2338;Lnet/minecraft/class_1657;Ldev/mispla/wayfarer/Design;Ldev/mispla/wayfarer/Hull$Blueprint;)Ldev/mispla/wayfarer/Hull$Site;"))
    private static void surveyStart(CallbackInfoReturnable<String> c){LaunchTime.stamp("survey");}
    @Inject(method="launch",at=@At(value="INVOKE",target="Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"))
    private static void placing(CallbackInfoReturnable<String> c){LaunchTime.stamp("place");}
    @Inject(method="launch",at=@At(value="INVOKE",target="Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V",shift=At.Shift.AFTER))
    private static void fitting(CallbackInfoReturnable<String> c){LaunchTime.stamp("equip");}
    @Inject(method="launch",at=@At(value="INVOKE",target="Lorg/valkyrienskies/mod/common/assembly/ShipAssembler;assembleToShip(Lnet/minecraft/class_3218;Ljava/util/Set;D)Lorg/valkyrienskies/core/api/ships/ServerShip;"))
    private static void startVS(CallbackInfoReturnable<String> c){LaunchTime.stamp("assemble");}
    @Inject(method="launch",at=@At("RETURN"))
    private static void finish(CallbackInfoReturnable<String> c){LaunchTime.stamp(c.getReturnValue()==null?"done":"failed");}
}
