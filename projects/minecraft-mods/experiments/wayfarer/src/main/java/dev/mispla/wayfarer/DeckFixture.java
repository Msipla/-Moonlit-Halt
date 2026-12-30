package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Contract for machinery that stays on its own blocks in the shipyard. */
interface DeckFixture {
    // Initial assembly copies the block entity. Never transfer a live job or payload.
    boolean readyForAssembly();

    // Once aboard, the payload can travel, but moving parts must be secured.
    boolean stowed();

    // An idle automatic machine can still start the next job. Pause it on
    // departure without treating it as a moving part during assembly.
    default boolean needsStow(){return !stowed();}
    default boolean requestStow(ServerPlayer pilot){return true;}
    default BlockPos blockedAt(){return null;}

    // Direct mechanical links in the current level. Persist offsets, not these positions.
    default Iterable<BlockPos> links(){return List.of();}
}
