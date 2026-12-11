package dev.mispla.abyss.mixin;

import dev.mispla.abyss.GlimmeringAbyss;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkRegion.class)
public abstract class LampWalkwayMixin {
    // ChunkRegion is a worldgen view. Players can freely mine, build and use water here after generation.
    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void abyss$keepLampWalkwayClear(BlockPos pos, BlockState state, int flags, int depth,
                                            CallbackInfoReturnable<Boolean> result) {
        if (pos.getY() < -57 || pos.getY() > 10) return;
        if (!state.isOf(Blocks.DRIPSTONE_BLOCK) && !state.isOf(Blocks.POINTED_DRIPSTONE)
                && !state.isOf(Blocks.WATER)) return;
        var region = (ChunkRegion) (Object) this;
        for (int below = 0; below <= 3; below++) {
            if (region.getBlockState(pos.down(below)).isOf(GlimmeringAbyss.LAMP_PAVING)) {
                result.setReturnValue(false);
                return;
            }
        }
    }
}
