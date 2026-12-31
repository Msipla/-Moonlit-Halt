package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import static net.minecraft.world.level.block.Blocks.*;

/** Mirrored shutters on real vertical pins. Local +Z faces the other lantern. */
final class BerthRenderer implements BlockEntityRenderer<BerthLamp.Lens> {
    @Override public void render(BerthLamp.Lens lamp,float dt,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var state=lamp.getBlockState();
        if(!state.is(BerthLamp.LAMP))return;
        var mesh=new RigMesh(buffers,overlay);
        float lift=SlidePlan.ease((lamp.prior+(lamp.opening-lamp.prior)*dt)/10f);
        int stage=state.getValue(BerthLamp.SIGNAL);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(Interior.FRONT).toYRot()));
        pose.scale(1/16f,1/16f,1/16f);
        if(stage>0){
            var glow=stage==1?OCHRE_FROGLIGHT:SEA_LANTERN;
            mesh.box(pose.last(),glow,LightTexture.FULL_BRIGHT,0,.35f,3.3f,6,6.6f,.52f);
            mesh.box(pose.last(),glow,LightTexture.FULL_BRIGHT,0,5.85f,0,4.1f,1.72f,4.1f);
        }
        for(int side:new int[]{-1,1}){
            pose.pushPose();
            pose.translate(3.9*side,.34,4.3);
            pose.mulPose(Axis.YP.rotationDegrees(72*lift*side));
            mesh.box(pose.last(),WAXED_OXIDIZED_COPPER,light,-1.67f*side,0,0,3.28f,6.8f,.34f);
            mesh.box(pose.last(),RAW_GOLD_BLOCK,light,-3.22f*side,0,0,.23f,6.98f,.54f);
            for(int y:new int[]{-2,0,2})
                mesh.box(pose.last(),CUT_COPPER,light,-1.52f*side,y,.22f,2.86f,.41f,.29f);
            pose.popPose();
        }
        pose.popPose();
    }
}
