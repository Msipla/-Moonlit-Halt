package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** The deck runs out first, then the upper frames lift on nested posts. Roof leaves meet at the ridge. */
final class ParlorRenderer {
    static void render(BlockPos root, Direction side, float progress, boolean interior,
                       PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var renderer=Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        orient(root,side,pose);
        for (var piece:Parlor.PARTS) {
            if (interior && (piece.y()>=4 || piece.depth()==1 && piece.y()>0)) continue;
            pose.pushPose();
            if (position(piece,progress,pose))
                renderer.renderSingleBlock(piece.state(Direction.NORTH),pose,buffers,light,overlay);
            pose.popPose();
        }
        pose.popPose();
    }

    static void orient(BlockPos root,Direction side,PoseStack pose) {
        pose.translate(root.getX()+.5,root.getY(),root.getZ()+.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-side.toYRot()));
    }

    private static float phase(float tick,int start,int end) {
        return Gangway.Span.ease(Mth.clamp((tick-start)/(end-start),0,1));
    }

    static boolean position(Parlor.Piece piece,float progress,PoseStack pose) {
        float tick=Parlor.TICKS*progress;
        int x=piece.x(), depth=piece.depth(), y=piece.y();
        float width=1,height=1,length=1,base=y;
        if (y==0) {
            // Extend the centre spine first. Each bay emerges from its own guide.
            int delay=2*Math.abs(x);
            length=Mth.clamp(Parlor.DEPTH*phase(tick,delay,delay+22)-depth+1,0,1);
        } else if (y<4) {
            boolean builtIn=Math.abs(x)<3 && depth>1 && depth<5;
            int start=builtIn?38:23+depth;
            int count=builtIn?2:3;
            float top=y+count*phase(tick,start,builtIn?59:48)-count;
            height=Mth.clamp(top,0,1);
            base=1+top-height;
        } else if (piece.part()==Parlor.Part.PENDANT) {
            height=phase(tick,66+depth,76);
            base=5-height;
        } else if (piece.part()==Parlor.Part.BEAM) {
            height=phase(tick,48,59);
        } else if (x==0) {
            length=Mth.clamp(Parlor.DEPTH*phase(tick,64,72)-depth+1,0,1);
        } else {
            int start=48+6*(3-Math.abs(x));
            width=phase(tick,start,start+6);
        }
        if (Math.min(width,Math.min(height,length))<.001f) return false;
        pose.translate(x-.5+(x>0?1-width:0),base,.5-depth-length);
        pose.scale(width,height,length);
        return true;
    }
}
