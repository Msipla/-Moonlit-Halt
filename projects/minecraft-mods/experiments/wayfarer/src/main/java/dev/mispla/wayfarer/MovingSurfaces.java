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
    private record Mask(List<Area> rooms,Set<BlockPos> plates,Set<BlockPos> wings,Set<BlockPos> panels){}
    private static final Mask EMPTY=new Mask(List.of(),Set.of(),Set.of(),Set.of());
    private static volatile Mask current=EMPTY;
    private record Shell(Design design,SlidePlan rail,List<Wings.Mount> mounts,Terrace.Bay bay){
        Shell(Drive d){this(d.plan(),d.slide.plan,d.wings.visible(),d.terrace.bay);}
        boolean matches(Drive d){return design==d.plan()&&Objects.equals(rail,d.slide.plan)&&mounts.equals(d.wings.visible())&&Objects.equals(bay,d.terrace.bay);}
    }
    private static final Map<BlockPos,Shell> hulls=new HashMap<>();
    private record Area(BlockPos keel,SlidePlan plan,BlockPos min,BlockPos max) {
        Area(BlockPos k,SlidePlan p){
            this(k,p,k.offset(p.low()).relative(p.face(),p.face().getAxisDirection().getStep()<0?p.travel():0),
                k.offset(p.high()).relative(p.face(),p.face().getAxisDirection().getStep()>0?p.travel():0));
        }
        boolean column(BlockPos p){
            return p.getX()>=min.getX()&&p.getX()<=max.getX()&&p.getZ()>=min.getZ()&&p.getZ()<=max.getZ();
        }
        boolean contains(BlockPos p){
            return column(p)&&p.getY()>=min.getY()&&p.getY()<=max.getY()-(plan.split()?1:0)
                ||plan.split()&&plan.roofPath(p.subtract(keel));
        }
        void invalidate(LevelRenderer r){
            r.setBlocksDirty(min.getX()-1-(plan.split()?plan.left():0),min.getY()-1,min.getZ()-1,
                max.getX()+1+(plan.split()?plan.right():0),max.getY()+1,max.getZ()+1);
        }
    }
    static void clear(){current=EMPTY;hulls.clear();}
    static void update(){
        var mc=Minecraft.getInstance();
        int count=0;
        for(var d:Waterline.visible){
            if(d.isRemoved()||d.getLevel()!=mc.level)continue;
            var shell=hulls.get(d.getBlockPos());
            if(shell==null||!shell.matches(d)){rebuild(mc);return;}
            count++;
        }
        if(count!=hulls.size())rebuild(mc);
    }
    private static void rebuild(Minecraft mc){
        hulls.clear();
        var rooms=new ArrayList<Area>();
        var plates=new HashSet<BlockPos>();
        var wings=new HashSet<BlockPos>();
        var panels=new HashSet<BlockPos>();
        for(var d:Waterline.visible){
            if(d.isRemoved()||d.getLevel()!=mc.level)continue;
            var k=d.getBlockPos();
            hulls.put(k,new Shell(d));
            if(d.slide.plan!=null)rooms.add(new Area(k,d.slide.plan));
            var bay=d.terrace.bay;
            if(bay!=null)for(int i=0;i<Terrace.COUNT;i++){
                panels.add(k.offset(bay.at(i,false)));
                panels.add(k.offset(bay.at(i,true)));
            }
            for(var p:FrameMotion.slots(d.plan()))plates.add(k.offset(p));
            for(var wing:d.wings.visible()){
                var root=k.offset(wing.root());
                for(var tile:wing.plan().layout())wings.add(tile.pos(root,wing.face()));
            }
        }
        var old=current;
        current=new Mask(List.copyOf(rooms),Set.copyOf(plates),Set.copyOf(wings),Set.copyOf(panels));
        for(var a:old.rooms)if(!rooms.contains(a))a.invalidate(mc.levelRenderer);
        for(var a:rooms)if(!old.rooms.contains(a))a.invalidate(mc.levelRenderer);
        refresh(mc.levelRenderer,old.plates,plates);
        refresh(mc.levelRenderer,old.wings,wings);
        refresh(mc.levelRenderer,old.panels,panels);
    }
    private static void refresh(LevelRenderer r,Set<BlockPos> before,Set<BlockPos> after){
        if(before.equals(after))return;
        var sections=new HashSet<net.minecraft.core.SectionPos>();
        for(var p:before)if(!after.contains(p))sections.add(net.minecraft.core.SectionPos.of(p));
        for(var p:after)if(!before.contains(p))sections.add(net.minecraft.core.SectionPos.of(p));
        for(var s:sections)r.setBlocksDirty(s.minBlockX()-1,s.minBlockY()-1,s.minBlockZ()-1,
            s.maxBlockX()+1,s.maxBlockY()+1,s.maxBlockZ()+1);
    }

    static boolean carries(BlockState s){
        return !s.isAir()&&SlidePlan.code(s)>0&&(!s.hasBlockEntity()||s.getBlock() instanceof Furniture);
    }
    static boolean decking(BlockState s){
        return !s.hasBlockEntity()&&s.getLightEmission()==0&&s.isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,BlockPos.ZERO)
            &&SlidePlan.code(s)>0;
    }
    static boolean managed(BlockPos pos){
        for(var area:current.rooms)if(area.contains(pos))return true;
        return false;
    }
    public static BlockState terrain(BlockPos pos,BlockState actual){
        if(actual.isAir())return actual;
        var mask=current;
        if(mask.panels.contains(pos)&&Terrace.material(actual)>0)return Loft.EMPTY;
        if(actual.getBlock() instanceof FramePlate&&mask.plates.contains(pos))return Loft.EMPTY;
        if(actual.is(Wayfarer.WING)&&mask.wings.contains(pos))return Loft.EMPTY;
        for(var a:mask.rooms){
            if(pos.getY()==a.min.getY()-1&&a.column(pos)&&decking(actual))return Loft.EMPTY;
            if(a.contains(pos)&&(actual.is(Wayfarer.SHOE)||actual.is(Wayfarer.RISER)||carries(actual)))return Loft.EMPTY;
        }
        return actual;
    }
}
