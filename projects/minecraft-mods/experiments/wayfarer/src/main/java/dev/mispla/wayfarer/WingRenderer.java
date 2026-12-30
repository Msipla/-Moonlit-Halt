package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** All rotations use the actual seam between the locked plates. Scrubbing and stowing
 * sample the very same path as deployment, including the pauses between strokes. */
final class WingRenderer {
    static void render(Drive d,double now,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var stroke=d.wings.animation();
        for(var m:d.wings.visible()){
            if(stroke!=null&&stroke.mount().root().equals(m.root())){
                draw(pose,buffers,light,overlay,m.root(),m.face(),m.plan(),stroke.tiles(),stroke.tick(now));
                continue;
            }
            var root=d.getBlockPos().offset(m.root());
            pose.pushPose();
            ParlorRenderer.orient(m.root(),m.face(),pose);
            var renderer=Minecraft.getInstance().getBlockRenderer();
            for(var tile:d.wings.tiles(m)){
                var pos=tile.pos(root,m.face());
                var w=d.getLevel();
                if(!w.hasChunkAt(pos))continue;
                var actual=w.getBlockState(pos);
                if(!actual.is(Wayfarer.WING))continue;
                pose.pushPose();
                position(pose,m.plan(),tile,m.plan().ticks());
                var s=actual.setValue(WingPanel.FACING,Direction.NORTH);
                renderer.renderSingleBlock(s,pose,buffers,light,overlay);
                pose.popPose();
            }
            pose.popPose();
        }
    }
    static void draw(PoseStack pose,MultiBufferSource buffers,int light,int overlay,BlockPos root,Direction face,
                     WingPlan plan,List<WingPlan.Tile> tiles,float tick) {
        var renderer=Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        ParlorRenderer.orient(root,face,pose);
        for(var tile:tiles) {
            pose.pushPose();
            if(position(pose,plan,tile,tick))
                renderer.renderSingleBlock(WingPanel.state(tile,Direction.NORTH),pose,buffers,light,overlay);
            pose.popPose();
        }
        pose.popPose();
    }

    static boolean position(PoseStack pose,WingPlan plan,WingPlan.Tile tile,float tick) {
        int stage=tile.stage();
        float phase=plan.phase(stage,tick);
        boolean swing=plan.swing(stage);
        float travel=Gangway.Span.ease(swing ? Math.min(1,phase/.45f) : phase);
        int index=tile.row()-plan.start(stage);
        float amount=Mth.clamp(travel*plan.length(stage)-index,0,1);
        if(amount<.001f)return false;
        if(swing && phase<1) {
            float angle=-90*Gangway.Span.ease(Math.min(1,(1-phase)/.55f));
            float y=stage==1?1:1+plan.rise(),z=-.5f-plan.deck();
            pose.translate(0,y,z);
            pose.mulPose(Axis.XP.rotationDegrees(angle));
            pose.translate(0,-y,-z);
        }
        pose.translate(tile.x()-.5,tile.y(),-.5-tile.depth()+(stage==0?1-amount:0));
        if(stage==1)pose.scale(1,amount,1);
        else pose.scale(1,1,amount);
        return true;
    }
}
