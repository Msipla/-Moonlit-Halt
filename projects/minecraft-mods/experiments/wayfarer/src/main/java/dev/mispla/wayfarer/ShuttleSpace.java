package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.primitives.AABBd;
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
    // A pier lives in terrain coordinates. An empty world cell can still
    // contain a deck. Check the actual blocks, not the whole ship bounds.
    static boolean hullAt(ServerLevel w,BlockPos cell){
        var a=new AABB(cell).deflate(.002);
        for(var ship:VSGameUtilsKt.getShipsIntersecting(w,a)){
            var box=new AABBd(a.minX,a.minY,a.minZ,a.maxX,a.maxY,a.maxZ).transform(ship.getWorldToShip());
            var low=BlockPos.containing(box.minX,box.minY,box.minZ);
            var high=BlockPos.containing(box.maxX,box.maxY,box.maxZ);
            for(var p:BlockPos.betweenClosed(low.below(),high)){
                if(!w.hasChunkAt(p))return true;
                var state=w.getBlockState(p);
                if(state.isAir())continue;
                for(var part:state.getCollisionShape(w,p).toAabbs()){
                    var shape=part.move(p);
                    if(shape.minX>=box.maxX||shape.maxX<=box.minX||shape.minY>=box.maxY||shape.maxY<=box.minY
                        ||shape.minZ>=box.maxZ||shape.maxZ<=box.minZ)continue;
                    var world=new AABBd(shape.minX,shape.minY,shape.minZ,shape.maxX,shape.maxY,shape.maxZ)
                        .transform(ship.getShipToWorld());
                    if(a.intersects(world.minX,world.minY,world.minZ,world.maxX,world.maxY,world.maxZ))return true;
                }
            }
        }
        return false;
    }
    static BlockPos check(ServerLevel w,Shuttle.Unit unit,List<BlockPos> path){
        var origin=unit.getBlockPos();
        if(VSGameUtilsKt.isBlockInShipyard(w,origin))return DeckMotion.blockedAt(w,origin,path);
        for(var p:path){
            if(!local(w,origin,p)||hullAt(w,p))return p;
            if(!w.getEntitiesOfClass(LivingEntity.class,new AABB(p).deflate(.001).expandTowards(0,unit.gate()?.06:0,0),e->!e.isSpectator()).isEmpty())return p;
        }
        return null;
    }
}
