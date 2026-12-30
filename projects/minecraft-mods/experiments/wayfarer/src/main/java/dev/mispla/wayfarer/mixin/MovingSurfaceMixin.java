package dev.mispla.wayfarer.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.mispla.wayfarer.MovingSurfaces;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderChunkRegion.class)
abstract class MovingSurfaceMixin {
    @ModifyReturnValue(method="getBlockState",at=@At("RETURN"))
    private BlockState wayfarer$staticMesh(BlockState state,BlockPos pos){
        return MovingSurfaces.terrain(pos,state);
    }
}
