package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.core.BlockPos;

/** Contract for machinery that stays on its own blocks in the shipyard. */
interface DeckFixture {
    // Initial assembly copies the block entity. Never transfer a live job or payload.
    boolean readyForAssembly();

    // Once aboard, the payload can travel, but moving parts must be secured.
    boolean stowed();

    // Direct mechanical links in the current level. Persist offsets, not these positions.
    default Iterable<BlockPos> links(){return List.of();}
}
