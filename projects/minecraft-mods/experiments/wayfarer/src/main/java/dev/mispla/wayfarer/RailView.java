package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.client.renderer.*;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.RandomSource;

/** Hand geometry back to the asynchronously rebuilt chunk without showing a
 * frame of open sky. Never render stale cargo where a real block has changed. */
final class RailView {
    private SlidePlan plan;
    private Map<BlockPos,Integer> cells=Map.of();
    private Map<BlockPos,Integer> fill=Map.of();
    private double handoff;
    private int remaining;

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
    private final class Carriage implements BlockAndTintGetter {
        final Level w;
        final BlockPos base;
        final float partial;
        final Map<BlockPos,Integer> samples=new java.util.HashMap<>();
        Carriage(Drive drive,float step){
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
            int sky=Math.round(net.minecraft.util.Mth.lerp(partial,LightTexture.sky(lo),LightTexture.sky(hi)));
            int block=Math.round(net.minecraft.util.Mth.lerp(partial,LightTexture.block(lo),LightTexture.block(hi)));
            int packed=LightTexture.pack(Math.max(block,fill.getOrDefault(cell,0)),sky);
            samples.put(cell.immutable(),packed);
            return packed;
        }
        public int getBrightness(LightLayer layer,BlockPos p){
            int color=light(p);
            return layer==LightLayer.SKY?LightTexture.sky(color):LightTexture.block(color);
        }
    }
    private final RandomSource random=RandomSource.create();
    void draw(Drive d,double now,PoseStack pose,MultiBufferSource buffers,int overlay){
        var w=d.getLevel();
        var slide=d.slide;
        boolean live=slide.moving();
        if(live){
            plan=slide.plan;
            if(cells!=slide.cargo()){
                cells=slide.cargo();
                fill=roomLight(plan,cells);
            }
            remaining=5;
            handoff=now+12;
        }else if(cells.isEmpty()||remaining--<=0||now>handoff||!plan.equals(slide.plan)){
            cells=Map.of();fill=Map.of();
            return;
        }
        var face=plan.face();
        float step=live?slide.position(now):slide.open?plan.travel():0;
        float folded=live?slide.leaf(now)/40:0;
        int mode=HelmRenderer.linked(d)?Cockpit.mode:-1;
        var moving=new Carriage(d,step);
        var renderer=net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        pose.translate(face.getStepX()*step,0,face.getStepZ()*step);
        for(var cell:cells.entrySet()){
            var pos=cell.getKey();
            var state=SlidePlan.material(cell.getValue());
            var at=d.getBlockPos().offset(plan.at(pos,slide.open));
            if(!live&&w.getBlockState(at)!=state)continue;
            pose.pushPose();
            pose.translate(pos.getX(),pos.getY(),pos.getZ());
            if(!live){
                // Behind normal surfaces once the section returns. Hinges are
                // already drawn by their new block entities, never repeat them.
                pose.translate(.002,.002,.002);
                pose.scale(.996f,.996f,.996f);
            }
            if(live&&(state.getBlock() instanceof Interior.Desk||
                state.getBlock() instanceof Furniture f&&(f.kind.moving()||f.kind==Furnishing.BUNK))){
                FurnitureRenderer.display(state,folded,pose,buffers,moving.light(pos),overlay,mode);
            }else{
                renderer.renderBatched(state,pos,moving,pose,
                    buffers.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(state)),true,random);
            }
            pose.popPose();
        }
        pose.popPose();
    }
}
