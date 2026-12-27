package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** Identical poses in the workshop and on deck. The wings rotate about their top inside edges. */
final class BalconyRenderer {
    static void render(BlockPos mount,Direction side,float progress,PoseStack pose,
                       MultiBufferSource buffers,int light,int overlay) {
        var renderer=Minecraft.getInstance().getBlockRenderer();
        for (int i=0;i<Balcony.TILES;i++) {
            pose.pushPose();
            if (position(mount,side,i,progress,pose))
                renderer.renderSingleBlock(Balcony.floor(Direction.NORTH,i),pose,buffers,light,overlay);
            pose.popPose();
        }
    }

    static boolean position(BlockPos mount,Direction side,int tile,float progress,PoseStack pose) {
        int row=tile/3, wing=tile%3-1;
        float slide=2*Gangway.Span.ease(Mth.clamp(progress*2,0,1));
        float length=Mth.clamp(slide-row,0,1);
        if (length<.001f) return false;
        float folded=1-Gangway.Span.ease(Mth.clamp(progress*2-1,0,1));
        pose.translate(mount.getX()+.5,mount.getY()+1,mount.getZ()+.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-side.toYRot()));
        pose.translate(.5*wing,0,-.5-row);
        pose.scale(1,1,length);
        if (wing!=0) pose.mulPose(Axis.ZP.rotationDegrees(90*wing*folded));
        pose.translate(wing==0?-.5:wing<0?-1:0,-1,-1);
        return true;
    }
}
