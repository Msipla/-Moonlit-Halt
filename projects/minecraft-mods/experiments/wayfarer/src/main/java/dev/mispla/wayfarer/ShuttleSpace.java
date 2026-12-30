package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** No path, link or inventory access should load a chunk or cross a ship boundary. */
final class ShuttleSpace {
    static boolean local(Level w,BlockPos from,BlockPos to){
        if(w.isOutsideBuildHeight(to)||!w.hasChunkAt(to))return false;
        if(!VSGameUtilsKt.isBlockInShipyard(w,from))
            return !VSGameUtilsKt.isBlockInShipyard(w,to)&&w.getWorldBorder().isWithinBounds(to);
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,from);
        return ship!=null&&ship==VSGameUtilsKt.getLoadedShipManagingPos(w,to);
    }
    static BlockPos check(ServerLevel w,Shuttle.Unit unit,List<BlockPos> path){
        var origin=unit.getBlockPos();
        // Until a hull has a departure interlock, keep that hull inert.
        if(VSGameUtilsKt.isBlockInShipyard(w,origin))return origin;
        for(var p:path){
            if(!local(w,origin,p))return p;
            if(!w.getEntitiesOfClass(LivingEntity.class,new AABB(p).deflate(.001).expandTowards(0,unit.gate()?.06:0,0),e->!e.isSpectator()).isEmpty())return p;
        }
        return null;
    }
}
