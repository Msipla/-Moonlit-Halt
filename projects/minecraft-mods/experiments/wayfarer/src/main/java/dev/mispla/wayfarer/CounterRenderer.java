package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Quaternionf;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;

/** Two parallel pairs of rockers carry a level plate through a shallow arc. */
final class CounterRenderer implements BlockEntityRenderer<ServingCounter.Tray> {
    private static final ResourceLocation PAIR=new ResourceLocation("wayfarer","block/counter_rockers");
    private static final ResourceLocation PLATE=new ResourceLocation("wayfarer","block/counter_plate");

    static void register(){
        ModelLoadingPlugin.register(ctx->ctx.addModels(PAIR,PLATE));
        BlockEntityRenderers.register(Wayfarer.TRAY_TYPE,ctx->new CounterRenderer());
    }

    private static void draw(ResourceLocation id,BlockState s,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var mc=Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.solid()),
            s,mc.getModelManager().getModel(id),1,1,1,light,overlay);
    }

    @Override public void render(ServingCounter.Tray t,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        if(t.getLevel()==null)return;
        var state=t.getBlockState();
        if(!state.is(Wayfarer.COUNTER))return;
        float progress=t.travel(partial);
        float angle=55*(2*SlidePlan.ease(progress)-1);
        double radians=Math.toRadians(angle);
        double y=8+3.6*Math.cos(radians),z=8+3.6*Math.sin(radians);
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(Interior.FRONT).toYRot()));
        pose.translate(-.5,0,-.5);
        pose.scale(1/16f,1/16f,1/16f);
        for(int anchor=6;anchor<=10;anchor+=4){
            pose.pushPose();
            pose.translate(0,8,anchor);
            pose.mulPose(Axis.XP.rotationDegrees(angle));
            pose.translate(0,-8,-8);
            pose.scale(16,16,16);
            draw(PAIR,state,pose,buffers,light,overlay);
            pose.popPose();
        }
        pose.translate(0,y-8,z-8);
        pose.scale(16,16,16);
        draw(PLATE,state,pose,buffers,light,overlay);
        var cargo=t.getItem(0);
        if(!cargo.isEmpty()){
            var renderer=Minecraft.getInstance().getItemRenderer();
            var model=renderer.getModel(cargo,t.getLevel(),null,0);
            boolean solid=model.isGui3d();
            seat(pose,solid,t.fromRail?progress*ServingCounter.Tray.TRAVEL:10,y,z);
            renderer.render(cargo,ItemDisplayContext.FIXED,false,pose,buffers,light,overlay,model);
        }
        pose.popPose();
    }

    // In plate space the incoming carrier is one cell back, at 12.4/16 height.
    // Keep its last pose through the first packet, then land on the moving plate.
    static void seat(PoseStack pose,boolean solid,float step,double y,double z){
        float f=SlidePlan.ease((step-1)/9);
        float src=1-f;
        double high=solid?10.68:9.28;
        pose.translate(.5,(high*f+(12.4-(y-8))*src)/16+.69*src*f,.5-src*z/16-src*.5);
        var rotation=new Quaternionf();
        if(!solid)rotation.rotateX((float)(-Math.PI/2));
        rotation.rotateY((float)Math.PI);
        if(src>0)rotation.slerp(Axis.YP.rotationDegrees(24),src);
        pose.mulPose(rotation);
        float size=.51f*src+(solid?.21f:.46f)*f;
        pose.scale(size,size,size);
    }
}
