package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;

/** Hand geometry back to the asynchronously rebuilt chunk without showing a
 * frame of open sky. Never render stale cargo where a real block has changed. */
final class RailView {
    private SlidePlan plan;
    private Map<BlockPos,Integer> cells=Map.of();
    private double handoff;
    private int remaining;

    void draw(Drive d,double now,PoseStack pose,MultiBufferSource buffers,int overlay){
        var w=d.getLevel();
        var slide=d.slide;
        boolean live=slide.moving();
        if(live){
            plan=slide.plan;
            cells=slide.cargo();
            remaining=5;
            handoff=now+12;
        }else if(cells.isEmpty()||remaining--<=0||now>handoff||!plan.equals(slide.plan)){
            cells=Map.of();
            return;
        }
        var face=plan.face();
        float step=live?slide.position(now):slide.open?plan.travel():0;
        float folded=live?slide.leaf(now)/40:0;
        int mode=HelmRenderer.linked(d)?Cockpit.mode:-1;
        pose.pushPose();
        pose.translate(face.getStepX()*step,0,face.getStepZ()*step);
        for(var cell:cells.entrySet()){
            var pos=cell.getKey();
            var state=SlidePlan.material(cell.getValue());
            var at=d.getBlockPos().offset(plan.at(pos,slide.open));
            if(!live&&w.getBlockState(at)!=state)continue;
            // Sample the source per cell. The shoe keeps the room's light sources alive.
            int local=LevelRenderer.getLightColor(w,at);
            int block=Math.max(state.getLightEmission(),LightTexture.block(local));
            int sky=LightTexture.sky(local);
            if(state.isSolidRender(w,at)){
                // After latching the shoe is an opaque wall again. Its interior
                // has no light, even with the exposed face in full sunlight.
                // Sample the exposed cells while the section mesh catches up.
                if(!live){
                    for(var dir:net.minecraft.core.Direction.values()){
                        var neighbour=at.relative(dir);
                        if(!w.hasChunkAt(neighbour)||w.getBlockState(neighbour).isSolidRender(w,neighbour))continue;
                        int outside=LevelRenderer.getLightColor(w,neighbour);
                        sky=Math.max(sky,LightTexture.sky(outside));
                        block=Math.max(block,LightTexture.block(outside));
                    }
                }else{
                    int inside=LevelRenderer.getLightColor(w,at.above());
                    block=Math.max(block,LightTexture.block(inside)-1);
                }
            }
            int lit=LightTexture.pack(block,sky);
            pose.pushPose();
            pose.translate(pos.getX(),pos.getY(),pos.getZ());
            if(!live){
                // Behind normal surfaces once the section returns. Hinges are
                // already drawn by their new block entities, never repeat them.
                pose.translate(.002,.002,.002);
                pose.scale(.996f,.996f,.996f);
                net.minecraft.client.Minecraft.getInstance().getBlockRenderer()
                    .renderSingleBlock(state,pose,buffers,lit,overlay);
            }else FurnitureRenderer.display(state,folded,pose,buffers,lit,overlay,mode);
            pose.popPose();
        }
        pose.popPose();
    }
}
