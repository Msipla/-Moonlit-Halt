package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.LightLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** All rotations use the actual seam between the locked plates. Scrubbing and stowing
 * sample the very same path as deployment, including the pauses between strokes. */
final class WingRenderer {
    static void render(Drive d,double now,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var stroke=d.wings.animation();
        for(var m:d.wings.visible()){
            boolean moving=stroke!=null&&stroke.mount().root().equals(m.root());
            var tiles=moving?stroke.tiles():d.wings.tiles(m);
            float tick=moving?stroke.tick(now):m.plan().ticks();
            var mast=d.getBlockPos().offset(m.root());
            int sky=d.getLevel().getBrightness(LightLayer.SKY,mast.above(WingPlan.SIZE+1));
            int ambient=LightTexture.pack(LightTexture.block(light),Math.max(LightTexture.sky(light),sky));
            draw(pose,buffers,ambient,overlay,m.root(),m.face(),m.plan(),tiles,tick,moving?null:d);
        }
    }
    static void draw(PoseStack pose,MultiBufferSource buffers,int light,int overlay,BlockPos root,Direction face,
                     WingPlan plan,List<WingPlan.Tile> tiles,float tick) {
        draw(pose,buffers,light,overlay,root,face,plan,tiles,tick,null);
    }
    private static void draw(PoseStack pose,MultiBufferSource buffers,int light,int overlay,BlockPos root,Direction face,
                             WingPlan plan,List<WingPlan.Tile> tiles,float tick,Drive locked){
        var renderer=Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        ParlorRenderer.orient(root,face,pose);
        BlockPos mount=locked==null?null:locked.getBlockPos().offset(root);
        for(var tile:tiles){
            var state=WingPanel.state(tile,Direction.NORTH);
            if(locked!=null){
                var pos=tile.pos(mount,face);
                var w=locked.getLevel();
                if(!w.hasChunkAt(pos))continue;
                var actual=w.getBlockState(pos);
                if(!actual.is(Wayfarer.WING))continue;
                state=actual.setValue(WingPanel.FACING,Direction.NORTH);
            }
            pose.pushPose();
            if(position(pose,plan,tile,tick)){
                int lit=illumination(plan,tiles,tile,tick,light);
                renderer.renderSingleBlock(state,pose,buffers,lit,overlay);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    // Light travels along the folded strip. Each luminous tile comes on
    // with its own row instead of lighting the whole wing at the latch.
    static int illumination(WingPlan plan,List<WingPlan.Tile> tiles,WingPlan.Tile tile,float tick,int ambient){
        int level=LightTexture.block(ambient);
        if(level>=14)return ambient;
        for(var lamp:tiles){
            if(lamp.ink()!=5)continue;
            int range=Math.abs(tile.x()-lamp.x())+Math.abs(tile.row()-lamp.row());
            if(14-range<=level)continue;
            level=Math.max(level,Math.round(14*extension(plan,lamp,tick))-range);
        }
        return LightTexture.pack(level,LightTexture.sky(ambient));
    }
    private static float extension(WingPlan plan,WingPlan.Tile tile,float tick){
        int stage=tile.stage();
        float phase=plan.phase(stage,tick);
        float travel=Gangway.Span.ease(plan.swing(stage)?Math.min(1,phase/.45f):phase);
        return Mth.clamp(travel*plan.length(stage)-(tile.row()-plan.start(stage)),0,1);
    }

    static boolean position(PoseStack pose,WingPlan plan,WingPlan.Tile tile,float tick) {
        int stage=tile.stage();
        float phase=plan.phase(stage,tick);
        boolean swing=plan.swing(stage);
        float amount=extension(plan,tile,tick);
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
