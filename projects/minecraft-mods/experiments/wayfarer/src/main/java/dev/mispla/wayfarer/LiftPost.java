package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import static net.minecraft.world.level.block.Blocks.*;

/** Concentric sleeves, one visible collar per metre of travel. */
final class LiftPost {
    static void draw(PoseStack pose,MultiBufferSource buffers,int light,int overlay,BlockPos pos,float stroke,int travel){
        if(stroke<.001f)return;
        var mesh=new RigMesh(buffers,overlay);
        pose.pushPose();
        pose.translate(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        float step=stroke/travel;
        for(int i=0;i<travel;i++){
            float width=.77f-.072f*i;
            mesh.box(pose.last(),i%2==0?DARK_PRISMARINE:IRON_BLOCK,light,0,(i+.5f)*step,0,width,step,width);
            float lip=Math.min(.123f,step*.36f);
            mesh.box(pose.last(),EXPOSED_CUT_COPPER,light,0,i*step+lip/2,0,width+.085f,lip,width+.085f);
            if(step>.5f)for(int side:new int[]{-1,1})
                mesh.box(pose.last(),SEA_LANTERN,LightTexture.FULL_BRIGHT,side*width*.5f,(i+.33f)*step,0,.016f,.16f,.088f);
        }
        float head=Math.min(stroke,.117f);
        mesh.box(pose.last(),POLISHED_DEEPSLATE,light,0,stroke-head/2,0,.91f,head,.91f);
        pose.popPose();
    }
}
