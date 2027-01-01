package dev.mispla.wayfarer.probes;

import dev.mispla.wayfarer.Probe;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.valkyrienskies.core.api.ships.LoadedShip;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;

@Mixin(value=EntityShipCollisionUtils.class,priority=1300,remap=false)
abstract class IndexHooks {
    @Unique private static int calls;
    @ModifyExpressionValue(method="getShipPolygonsCollidingWithEntity",at=@At(value="INVOKE",
        target="Lorg/valkyrienskies/core/internal/ships/VsiQueryableShipData;getIntersecting(Lorg/joml/primitives/AABBdc;Ljava/lang/String;)Ljava/lang/Iterable;"),
        remap=false,require=1,allow=1)
    private Iterable<LoadedShip> trace(Iterable<LoadedShip> nativeResult,Entity entity){
        if(!(entity instanceof LocalPlayer))return nativeResult;
        int i=calls++;
        int age=entity.tickCount-Probe.walkAt;
        boolean omit=Probe.walkAt!=0 && age>=4 && age<(Probe.JUMP ? 7 : 22);
        System.out.println("CHECK/ index,"+System.nanoTime()+","+entity.tickCount+","+i+","+
                nativeResult.iterator().hasNext()+","+omit);
        return omit?List.of():nativeResult;
    }
}
