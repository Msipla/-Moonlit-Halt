package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The section mesher always sees the rail as a socket, even at rest.
 * It runs on workers: publish immutable bounds, never read a Drive there.
 * Selection, skylight, physics and server state still see the actual blocks. */
public final class MovingSurfaces {
    private MovingSurfaces(){}
    private static final Area[] NONE=new Area[0];
    private static volatile Area[] areas=NONE;
    private record Area(BlockPos keel,SlidePlan plan,BlockPos min,BlockPos max) {
        Area(BlockPos k,SlidePlan p){
            this(k,p,k.offset(p.low()).relative(p.face(),p.face().getAxisDirection().getStep()<0?p.travel():0),
                k.offset(p.high()).relative(p.face(),p.face().getAxisDirection().getStep()>0?p.travel():0));
        }
        boolean contains(BlockPos p){
            return p.getX()>=min.getX()&&p.getX()<=max.getX()&&p.getZ()>=min.getZ()&&p.getZ()<=max.getZ()
                &&p.getY()>=min.getY()&&p.getY()<=max.getY();
        }
        void invalidate(LevelRenderer r){
            r.setBlocksDirty(min.getX()-1,min.getY()-1,min.getZ()-1,max.getX()+1,max.getY()+1,max.getZ()+1);
        }
    }
    static void clear(){areas=NONE;}
    static void update(){
        var world=Minecraft.getInstance().level;
        int count=0;
        for(var d:Waterline.visible){
            if(d.isRemoved()||d.getLevel()!=world||d.slide.plan==null)continue;
            if(count>=areas.length||!areas[count].keel.equals(d.getBlockPos())||
                !areas[count].plan.equals(d.slide.plan)){rebuild();return;}
            count++;
        }
        if(count!=areas.length)rebuild();
    }
    private static void rebuild(){
        var mc=Minecraft.getInstance();
        var next=new ArrayList<Area>();
        for(var d:Waterline.visible){
            if(!d.isRemoved()&&d.getLevel()==mc.level&&d.slide.plan!=null)
                next.add(new Area(d.getBlockPos(),d.slide.plan));
        }
        var old=Arrays.asList(areas);
        areas=next.toArray(Area[]::new);
        for(var a:old)if(!next.contains(a))a.invalidate(mc.levelRenderer);
        for(var a:next)if(!old.contains(a))a.invalidate(mc.levelRenderer);
    }

    static boolean carries(BlockState s){
        return !s.isAir()&&SlidePlan.code(s)>0&&(!s.hasBlockEntity()||s.getBlock() instanceof Furniture);
    }
    static boolean managed(BlockPos pos){
        for(var area:areas)if(area.contains(pos))return true;
        return false;
    }
    public static BlockState terrain(BlockPos pos,BlockState actual){
        if(areas.length==0||actual.isAir()||!managed(pos))return actual;
        return actual.is(Wayfarer.SHOE)||carries(actual)?Loft.EMPTY:actual;
    }
}
