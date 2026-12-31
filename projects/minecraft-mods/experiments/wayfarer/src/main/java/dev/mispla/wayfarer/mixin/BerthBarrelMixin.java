package dev.mispla.wayfarer.mixin;

import dev.mispla.wayfarer.BerthCargo;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only an explicitly selected barrel receives a seal. Replacing it breaks the link. */
@Mixin(BarrelBlockEntity.class)
abstract class BerthBarrelMixin extends RandomizableContainerBlockEntity implements BerthCargo.Seal {
    protected BerthBarrelMixin(BlockEntityType<?> type,BlockPos pos,BlockState state){super(type,pos,state);}
    @Unique private UUID wayfarer$seal;

    @Override public UUID wayfarer$seal(boolean stamp){
        if(lootTable!=null)return null;
        if(stamp){
            wayfarer$seal=UUID.randomUUID();
            setChanged();
        }
        return wayfarer$seal;
    }

    @Inject(method="saveAdditional",at=@At("TAIL"))
    private void wayfarer$writeSeal(CompoundTag n,CallbackInfo ci){
        if(wayfarer$seal!=null)n.putUUID("wayfarer:berth",wayfarer$seal);
    }

    @Inject(method="load",at=@At("TAIL"))
    private void wayfarer$readSeal(CompoundTag n,CallbackInfo ci){
        wayfarer$seal=n.hasUUID("wayfarer:berth")?n.getUUID("wayfarer:berth"):null;
    }
}
