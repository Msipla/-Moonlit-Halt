package dev.mispla.clock;
import dev.mispla.wayfarer.LaunchTime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="org.valkyrienskies.mod.common.assembly.ShipAssembler",remap=false)
abstract class TransferHook {
    @Inject(method="moveBlocksFromTo",at=@At("HEAD"))
    private static void move(CallbackInfoReturnable<?> c){LaunchTime.stamp("move");}
    @Inject(method="moveBlocksFromTo",at=@At(value="INVOKE",target="Lorg/valkyrienskies/mod/common/assembly/ShipAssembler;getDistinctChunksFromBlockPosSet(Ljava/util/Set;)Ljava/util/Set;"))
    private static void chunks(CallbackInfoReturnable<?> c){LaunchTime.stamp("chunks");}
    @Inject(method="moveBlocksFromTo",at=@At(value="INVOKE",target="Lnet/minecraft/class_3218;method_8321(Lnet/minecraft/class_2338;)Lnet/minecraft/class_2586;",ordinal=0))
    private static void clearing(CallbackInfoReturnable<?> c){LaunchTime.once("clear");}
    @Inject(method="moveBlocksFromTo",at=@At(value="INVOKE",target="Lnet/minecraft/class_3499;method_15172(Lnet/minecraft/class_5425;Lnet/minecraft/class_2338;Lnet/minecraft/class_2338;Lnet/minecraft/class_3492;Lnet/minecraft/class_5819;I)Z"))
    private static void paste(CallbackInfoReturnable<?> c){LaunchTime.stamp("paste");}
    @Inject(method="moveBlocksFromTo",at=@At("RETURN"))
    private static void moved(CallbackInfoReturnable<?> c){LaunchTime.stamp("moved");}
}
