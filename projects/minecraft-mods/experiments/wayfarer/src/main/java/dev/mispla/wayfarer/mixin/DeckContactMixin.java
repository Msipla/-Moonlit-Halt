package dev.mispla.wayfarer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.mispla.wayfarer.DeckArrival;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.valkyrienskies.core.api.ships.LoadedShip;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;

/** Supply the missing deck to the usual VS 2.4.11 shape query, never a synthetic collision. */
@Mixin(value=EntityShipCollisionUtils.class,remap=false)
abstract class DeckContactMixin {
    @ModifyExpressionValue(method="getShipPolygonsCollidingWithEntity",at=@At(value="INVOKE",
        target="Lorg/valkyrienskies/core/internal/ships/VsiQueryableShipData;getIntersecting(Lorg/joml/primitives/AABBdc;Ljava/lang/String;)Ljava/lang/Iterable;"),
        remap=false,require=1,allow=1)
    private Iterable<LoadedShip> wayfarer$deck(Iterable<LoadedShip> ships, Entity entity){
        return DeckArrival.INSTANCE.candidates(ships,entity);
    }
}
