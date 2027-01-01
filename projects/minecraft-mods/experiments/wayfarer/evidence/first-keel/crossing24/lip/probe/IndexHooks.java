package dev.mispla.wayfarer.probes;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.valkyrienskies.core.api.ships.LoadedShip;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;

// Same client query hook as A's longSky. No change to server queries, ship state or player movement.
@Mixin(value=EntityShipCollisionUtils.class,priority=1300,remap=false)
abstract class IndexHooks {
    @ModifyExpressionValue(method="getShipPolygonsCollidingWithEntity",at=@At(value="INVOKE",
        target="Lorg/valkyrienskies/core/internal/ships/VsiQueryableShipData;getIntersecting(Lorg/joml/primitives/AABBdc;Ljava/lang/String;)Ljava/lang/Iterable;"),
        remap=false,require=1,allow=1)
    private Iterable<LoadedShip> raw(Iterable<LoadedShip> nativeResult,Entity entity){
        if(!(entity instanceof LocalPlayer)||entity.tickCount>100)return nativeResult;
        boolean omit=entity.tickCount>=32&&entity.tickCount<44;
        System.out.println("CHECK/ origin "+entity.tickCount+" "+nativeResult.iterator().hasNext()+" "+omit);
        return omit?List.of():nativeResult;
    }
}
