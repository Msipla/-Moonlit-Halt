package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.client.renderer.*;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.RandomSource;

/** One local model at both stops and in transit. The server remains the source
 * of truth: at rest read actual blocks, in motion read its signed-off load. */
final class RailView {
    private SlidePlan plan;
    private Map<BlockPos,Integer> cells=Map.of();
    private Map<BlockPos,Integer> fill=Map.of();
    private final CabinMotion.Pendulum bell=new CabinMotion.Pendulum();
    private final Map<BlockPos,Long> taps=new java.util.HashMap<>();
    private final Map<BlockPos,Integer> surveyed=new java.util.TreeMap<>();
    private long sampleTick=Long.MIN_VALUE;
    private boolean travelling,wasOpen;

    // Ambient light travels through the local columns. A cabin lamp travels
    // with its contents. Flood the little room once, never once per frame.
    static Map<BlockPos,Integer> roomLight(SlidePlan plan,Map<BlockPos,Integer> cargo){
        var lit=new java.util.HashMap<BlockPos,Integer>();
        var queue=new java.util.ArrayDeque<BlockPos>();
        cargo.forEach((pos,id)->{
            int level=SlidePlan.material(id).getLightEmission();
            if(level>0){lit.put(pos,level);queue.add(pos);}
        });
        var sides=net.minecraft.core.Direction.values();
        while(!queue.isEmpty()){
            var pos=queue.removeFirst();
            int next=lit.get(pos)-1;
            if(next<1)continue;
            for(var dir:sides){
                var p=pos.relative(dir);
                if(!plan.contains(p)||lit.getOrDefault(p,0)>=next)continue;
                lit.put(p,next);
                var id=cargo.get(p);
                if(id==null||!SlidePlan.material(id).isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,p))
                    queue.add(p);
            }
        }
        return lit;
    }
    // Present the real cargo neighbourhood to vanilla's terrain renderer.
    // Coordinates here are the room's home cells. Only ambient lookups move.
    private final Map<BlockPos,Ambient> ambient=new java.util.HashMap<>();
    // The client light engine relights a whole column in a single upload
    // when a shoe becomes air. Let the eye adapt over a few ticks. The
    // room's own light is applied separately so the switch remains instant.
    private static final class Ambient {
        double last=Double.NaN,sky,block;
        int expose(double now,float sun,float lamp,int local){
            double dt=now-last;
            double blend=dt>=0&&dt<12?1-Math.exp(-dt/3):1;
            sky+=(sun-sky)*blend;
            block+=(lamp-block)*blend;
            last=now;
            return LightTexture.pack(Math.max((int)Math.round(block),local),(int)Math.round(sky));
        }
    }
    private final class Carriage implements BlockAndTintGetter {
        final Level w;
        final BlockPos base;
        final float partial;
        final Map<BlockPos,Integer> samples=new java.util.HashMap<>();
        final double now;
        Carriage(Drive drive,float step,double time){
            now=time;
            w=drive.getLevel();
            int whole=(int)step;
            base=drive.getBlockPos().relative(plan.face(),whole);
            partial=step-whole;
        }
        public BlockState getBlockState(BlockPos p){
            var id=cells.get(p);
            return id==null?Loft.EMPTY:SlidePlan.material(id);
        }
        public net.minecraft.world.level.material.FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}
        public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos p){return null;}
        public net.minecraft.world.level.lighting.LevelLightEngine getLightEngine(){return w.getLightEngine();}
        public float getShade(Direction side,boolean shade){return w.getShade(side,shade);}
        public int getBlockTint(BlockPos pos,ColorResolver resolver){return w.getBlockTint(base.offset(pos),resolver);}
        public int getHeight(){return w.getHeight();}
        public int getMinBuildHeight(){return w.getMinBuildHeight();}
        private int sample(BlockPos at){return w.hasChunkAt(at)?LevelRenderer.getLightColor(w,at):0;}
        int light(BlockPos cell){
            Integer cached=samples.get(cell);
            if(cached!=null)return cached;
            var at=base.offset(cell);
            int lo=sample(at),hi=partial==0?lo:sample(at.relative(plan.face()));
            float sky=net.minecraft.util.Mth.lerp(partial,LightTexture.sky(lo),LightTexture.sky(hi));
            float block=net.minecraft.util.Mth.lerp(partial,LightTexture.block(lo),LightTexture.block(hi));
            int packed=ambient.computeIfAbsent(cell.immutable(),p->new Ambient())
                .expose(now,sky,block,fill.getOrDefault(cell,0));
            samples.put(cell.immutable(),packed);
            return packed;
        }
        public int getBrightness(LightLayer layer,BlockPos p){
            int color=light(p);
            return layer==LightLayer.SKY?LightTexture.sky(color):LightTexture.block(color);
        }
    }
    private final RandomSource random=RandomSource.create();
    Map<BlockPos,Integer> contents(Drive d){
        survey(d,d.getLevel().getGameTime());
        return cells;
    }
    private void survey(Drive drive,long tick){
        var s=drive.slide;
        if(plan==s.plan&&sampleTick==tick&&travelling==s.moving()&&wasOpen==s.open)return;
        sampleTick=tick;
        if(!s.plan.equals(plan)){taps.clear();ambient.clear();bell.reset();fill=Map.of();cells=Map.of();}
        plan=s.plan;
        travelling=s.moving();wasOpen=s.open;
        surveyed.clear();
        if(travelling){
            surveyed.putAll(s.cargo());
        }else{
            var world=drive.getLevel();
            for(var p:plan.sweep()){
                var at=drive.getBlockPos().offset(p);
                if(!world.hasChunkAt(at))continue;
                var state=world.getBlockState(at);
                int id;
                if(state.is(Wayfarer.SHOE))id=state.getValue(SlideRail.Shoe.ID);
                else if(MovingSurfaces.carries(state))id=SlidePlan.code(state);
                else continue;
                var home=s.open?p.relative(plan.face(),-plan.travel()):p.immutable();
                surveyed.put(home,id);
                if(state.is(Furnishing.PENDANT.block())&&world.getBlockEntity(at) instanceof Furniture.Pivot pivot
                    &&tick-pivot.tap<28)taps.put(home,pivot.tap);
            }
        }
        if(!surveyed.equals(cells)){
            cells=new java.util.LinkedHashMap<>(surveyed);
            fill=roomLight(plan,cells);
        }
        taps.values().removeIf(t->tick-t>=28);
    }

    void draw(Drive d,double now,PoseStack pose,MultiBufferSource buffers,int overlay){
        var w=d.getLevel();
        var slide=d.slide;
        if(slide.plan==null){plan=null;cells=Map.of();return;}
        survey(d,w.getGameTime());
        var face=plan.face();
        float step=travelling?slide.position(now):slide.open?plan.travel():0;
        float folded=travelling?slide.leaf(now)/40:0;
        float swing=bell.sample(now,step);
        boolean aboard=HelmRenderer.linked(d);
        float mode=aboard?FurnitureRenderer.dial(now):-1;
        var moving=new Carriage(d,step,now);
        var renderer=net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        pose.translate(face.getStepX()*step,0,face.getStepZ()*step);
        for(var cell:cells.entrySet()){
            var pos=cell.getKey();
            var state=SlidePlan.material(cell.getValue());
            pose.pushPose();
            pose.translate(pos.getX(),pos.getY(),pos.getZ());
            if(state.is(Wayfarer.DESK)){
                RotorRenderer.desk(state,folded*40,pose,buffers,moving.light(pos),overlay);
            }else{
                if(!state.is(Furnishing.BUNK.block()))renderer.renderBatched(state,pos,moving,pose,
                    buffers.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(state)),true,random);
                if(state.getBlock() instanceof Furniture f){
                    var at=d.getBlockPos().offset(plan.at(pos,slide.open));
                    if(f.kind==Furnishing.PENDANT){
                        CabinBell.draw(w.getGameTime(),at,taps.getOrDefault(pos,-100L),aboard,
                            -face.getStepZ()*swing,face.getStepX()*swing,(float)(now-w.getGameTime()),
                            pose,buffers,moving.light(pos),overlay);
                    }else if(f.kind.moving()||f.kind==Furnishing.BUNK){
                        float fold=state.hasProperty(Furniture.FOLDED)&&state.getValue(Furniture.FOLDED)?1:folded;
                        if(!travelling&&w.getBlockEntity(at) instanceof Furniture.Pivot pivot)fold=pivot.pose(now);
                        FurnitureRenderer.hinges(state,fold,mode,pose,buffers,moving.light(pos),overlay);
                    }
                }
            }
            pose.popPose();
        }
        pose.popPose();
    }
}
