package dev.mispla.wayfarer;

import net.minecraft.core.*;
import org.joml.*;
import java.lang.Math;

/** Pick the nearest visible voxel in orthographic space, including after a cut or pan. */
record BlockPick(BlockPos at,Direction side) {
    static BlockPick find(Matrix4f frame,Iterable<BlockPos> cells,int cut,double x,double y){
        var inv=new Matrix4f(frame).invert();
        var from=inv.transformPosition((float)x,(float)y,1024,new Vector3f());
        var dir=inv.transformDirection(0,0,-1,new Vector3f());
        var hits=new Vector2f();
        float best=Float.POSITIVE_INFINITY;
        BlockPos nearest=null;
        for(var cell:cells){
            if(cell.getY()>cut)continue;
            int a=cell.getX(),b=cell.getY(),c=cell.getZ();
            if(Intersectionf.intersectRayAab(from.x,from.y,from.z,dir.x,dir.y,dir.z,
                    a,b,c,a+1,b+1,c+1,hits) && hits.x<best && hits.x>=0){
                best=hits.x;
                nearest=cell;
            }
        }
        if(nearest==null)return null;
        var offset=from.fma(best,dir).sub(nearest.getX()+.5f,nearest.getY()+.5f,nearest.getZ()+.5f);
        return new BlockPick(nearest,Direction.getNearest(offset.x,offset.y,offset.z));
    }
}
