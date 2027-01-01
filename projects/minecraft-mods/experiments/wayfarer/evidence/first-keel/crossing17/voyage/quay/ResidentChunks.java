package dev.mispla.clock;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ChunkHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
/** Read only the current visible holder map. Never request another chunk. */
@Mixin(value=ServerChunkCache.class,remap=false)
public interface ResidentChunks {
    @Invoker("method_14131") ChunkHolder trial$visible(long key);
}
