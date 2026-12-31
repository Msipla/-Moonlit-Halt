package dev.mispla.wayfarer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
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
    private long arrival=Long.MIN_VALUE;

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
    private final Map<BlockPos,Ambient> deckLight=new java.util.HashMap<>();
    private final java.util.List<BlockPos> risers=new java.util.ArrayList<>();
    private final Map<BlockPos,BlockState> fixed=new java.util.LinkedHashMap<>();
    private final class Carriage implements BlockAndTintGetter {
        final Level w;
        final BlockPos base;
        final float partial;
        final Map<BlockPos,Integer> samples=new java.util.HashMap<>();
        final double now;
        final boolean stationary;
        final float distance;
        Carriage(Drive drive,float step,double time,boolean anchored){
            stationary=anchored;
            distance=step;
            if(anchored)step=0;
            now=time;
            w=drive.getLevel();
            int whole=(int)step;
            base=drive.getBlockPos().relative(plan.face(),whole);
            partial=step-whole;
        }
        public BlockState getBlockState(BlockPos p){
            if(stationary){
                var at=base.offset(p);
                return MovingSurfaces.managed(at)||!w.hasChunkAt(at)?Loft.EMPTY:w.getBlockState(at);
            }
            if(plan.lid(p))return Loft.EMPTY;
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
            // The sky over the well and the light spilling off its moving
            // floor are independent of the source cell's physical placeholder.
            boolean well=stationary&&cell.getY()==plan.low().getY()&&MovingSurfaces.managed(at);
            if(well)at=at.above(plan.high().getY()-cell.getY()+1);
            int lo=sample(at),hi=partial==0?lo:sample(at.relative(plan.face()));
            float sky=net.minecraft.util.Mth.lerp(partial,LightTexture.sky(lo),LightTexture.sky(hi));
            float block=net.minecraft.util.Mth.lerp(partial,LightTexture.block(lo),LightTexture.block(hi));
            if(well){
                int stop=(int)distance;
                var p=cell.relative(plan.face(),-stop);
                int a=spill(p),b=spill(p.relative(plan.face(),-1));
                block=Math.max(block,net.minecraft.util.Mth.lerp(distance-stop,a,b));
            }
            int packed=(stationary?deckLight:ambient).computeIfAbsent(cell.immutable(),p->new Ambient())
                .expose(now,sky,block,stationary?0:fill.getOrDefault(cell,0));
            samples.put(cell.immutable(),packed);
            return packed;
        }
        private int spill(BlockPos p){
            var a=plan.low();var b=plan.high();
            int x=Math.max(a.getX(),Math.min(b.getX(),p.getX()));
            int z=Math.max(a.getZ(),Math.min(b.getZ(),p.getZ()));
            int light=fill.getOrDefault(new BlockPos(x,p.getY(),z),0);
            return Math.max(0,light-Math.abs(x-p.getX())-Math.abs(z-p.getZ()));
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
        if(travelling&&!s.moving()&&s.plan.equals(plan))arrival=tick;
        sampleTick=tick;
        if(!s.plan.equals(plan)){taps.clear();ambient.clear();deckLight.clear();arrival=Long.MIN_VALUE;bell.reset();fill=Map.of();cells=Map.of();}
        plan=s.plan;
        travelling=s.moving();wasOpen=s.open;
        surveyed.clear();fixed.clear();risers.clear();
        if(travelling)surveyed.putAll(s.cargo());
        var world=drive.getLevel();
        for(var p:plan.sweep()){
            var at=drive.getBlockPos().offset(p);
            if(!world.hasChunkAt(at))continue;
            if(p.getY()==plan.low().getY()){
                var deck=world.getBlockState(at.below());
                if(MovingSurfaces.decking(deck))fixed.put(p.below(),deck);
            }
            var state=world.getBlockState(at);
            if(state.is(Wayfarer.RISER)){if(p.getY()==plan.low().getY())risers.add(p.immutable());}
            else if(travelling&&plan.vacated(p)&&world.getBlockState(at.below()).is(Wayfarer.RAIL)){
                var id=s.cargo().get(p);
                if(id!=null&&SlidePlan.material(id).isCollisionShapeFullBlock(world,at))risers.add(p.immutable());
            }
            if(travelling&&state.is(Wayfarer.SHOE))continue;
            int id;
            if(state.is(Wayfarer.SHOE))id=state.getValue(SlideRail.Shoe.ID);
            else if(MovingSurfaces.carries(state))id=SlidePlan.code(state);
            else continue;
            var home=plan.home(p,s.open);
            if(travelling){
                // A late obstruction stays where it was placed. Ignore real
                // cargo that arrived just before the corresponding drive packet.
                var other=plan.home(p,!s.open);
                if(s.cargo().getOrDefault(home,-1)!=id&&s.cargo().getOrDefault(other,-1)!=id)
                    fixed.put(p.immutable(),state);
                continue;
            }
            if(!plan.port(p,s.open)){fixed.put(p.immutable(),state);continue;}
            surveyed.put(home,id);
            if(state.is(Furnishing.PENDANT.block())&&world.getBlockEntity(at) instanceof Furniture.Pivot pivot
                &&tick-pivot.tap<28)taps.put(home,pivot.tap);
        }
        // Server BE and section packets may straddle a client tick. Retain
        // the just-landed model only while its source still has a shoe or
        // its landing cells have not yet arrived. Edits win thereafter.
        if(!travelling&&arrival!=Long.MIN_VALUE){
            boolean waiting=tick>=arrival&&tick-arrival<3&&cells.entrySet().stream().anyMatch(e->{
                var pos=drive.getBlockPos().offset(plan.at(e.getKey(),wasOpen));
                var actual=world.getBlockState(pos);
                return actual.isAir()||actual.is(Wayfarer.SHOE);
            });
            if(waiting)return;
            arrival=Long.MIN_VALUE;
        }
        if(!surveyed.equals(cells)){
            cells=new java.util.LinkedHashMap<>(surveyed);
            fill=roomLight(plan,cells);
        }
        taps.values().removeIf(t->tick-t>=28);
    }

    // Never probe inside a newly locked wall or jack. Its light can be zero
    // even when all the exposed faces are in daylight.
    private static int exposed(Level w,BlockPos at){
        int b=0,s=0;
        for(var face:Direction.values()){
            var pos=at.relative(face);
            if(!w.hasChunkAt(pos))continue;
            int n=LevelRenderer.getLightColor(w,pos);
            b=Math.max(b,LightTexture.block(n));s=Math.max(s,LightTexture.sky(n));
        }
        return LightTexture.pack(b,s);
    }

    // One conservative test for the whole stroke in keel-local coordinates.
    // Include the deck underneath, the jack, both roof leaves and moving trim.
    private final Matrix4f clip=new Matrix4f();
    private final FrustumIntersection frustum=new FrustumIntersection();
    static boolean inView(SlidePlan room,FrustumIntersection view){
        var a=room.low();var b=room.high();
        int dx=room.face().getStepX()*room.travel();
        int dz=room.face().getStepZ()*room.travel();
        int left=room.split()?room.left():Math.max(-dx,0);
        int right=room.split()?room.right():Math.max(dx,0);
        return view.testAab(a.getX()-left-1,a.getY()-2,a.getZ()+Math.min(dz,0)-1,
            b.getX()+right+2,b.getY()+(room.vertical()?room.travel():0)+2,b.getZ()+Math.max(dz,0)+2);
    }

    void draw(Drive d,double now,PoseStack pose,MultiBufferSource buffers,int overlay){
        var w=d.getLevel();
        var slide=d.slide;
        if(slide.plan==null){plan=null;cells=Map.of();return;}
        survey(d,w.getGameTime());
        var face=plan.face();
        float step=travelling?slide.position(now):slide.open?plan.travel():0;
        float lift=slide.floor(now);
        float swing=bell.sample(now,step);
        // State, arrival handoff and pendulum time still advance off screen.
        frustum.set(clip.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).mul(pose.last().pose()));
        if(!inView(plan,frustum))return;
        boolean aboard=HelmRenderer.linked(d);
        float mode=aboard?FurnitureRenderer.dial(now):-1;
        var moving=new Carriage(d,step,now,false);
        var renderer=net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
        if(plan.vertical()){
            for(var pos:risers){
                var light=exposed(w,d.getBlockPos().offset(pos));
                LiftPost.draw(pose,buffers,light,overlay,pos,step,plan.travel());
            }
        }else if(lift>0)for(var pos:risers){
            pose.pushPose();
            pose.translate(pos.getX(),pos.getY()-1+lift,pos.getZ());
            var light=LevelRenderer.getLightColor(w,d.getBlockPos().offset(pos).above());
            renderer.renderSingleBlock(Wayfarer.RISER.defaultBlockState(),pose,buffers,light,overlay);
            pose.popPose();
        }
        if(!fixed.isEmpty()){
            // The exposed planks below the bay stay attached to the hull.
            // Never let their light follow a discrete section mesh upload.
            var deck=new Carriage(d,step,now,true);
            fixed.forEach((p,state)->{
                pose.pushPose();
                pose.translate(p.getX(),p.getY(),p.getZ());
                renderer.renderBatched(state,p,deck,pose,
                    buffers.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(state)),true,random);
                pose.popPose();
            });
        }
        pose.pushPose();
        pose.translate(face.getStepX()*step,face.getStepY()*step,face.getStepZ()*step);
        for(var cell:cells.entrySet()){
            var pos=cell.getKey();
            var state=SlidePlan.material(cell.getValue());
            pose.pushPose();
            pose.translate(pos.getX(),pos.getY(),pos.getZ());
            if(plan.lid(pos)){
                float sweep=plan.throwX(pos)*slide.roof(now);
                pose.translate(sweep,-step,0);
                int light=exposed(w,d.getBlockPos().offset(pos).offset(Math.round(sweep),0,0));
                renderer.renderSingleBlock(state,pose,buffers,light,overlay);
            }else if(state.is(Wayfarer.DESK)){
                RotorRenderer.desk(state,0,pose,buffers,moving.light(pos),overlay);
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
                        float fold=state.hasProperty(Furniture.FOLDED)&&state.getValue(Furniture.FOLDED)?1:0;
                        if(!travelling&&w.getBlockEntity(at) instanceof Furniture.Pivot pivot)fold=pivot.pose(now);
                        FurnitureRenderer.hinges(state,fold,mode,pose,buffers,moving.light(pos),overlay);
                        if(f.kind==Furnishing.CLOCK&&SlidePlan.material(cells.getOrDefault(pos.below(),0))
                            .is(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE)){
                            float rise=cells.containsKey(pos.above())?0:1-CabinMotion.fold(
                                plan.duration()*(double)step/plan.travel(),plan.duration());
                            Armillary.draw(state,at,pose,buffers,moving.light(pos),overlay,rise,(float)(now-w.getGameTime()));
                        }
                    }
                }
            }
            pose.popPose();
        }
        pose.popPose();
    }
}
