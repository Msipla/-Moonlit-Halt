package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;

/** Two parallel pairs of rockers carry a level plate through a shallow arc. */
final class CounterRenderer implements BlockEntityRenderer<ServingCounter.Tray> {
    private static final ResourceLocation PAIR=Wayfarer.id("block/counter_rockers");
    private static final ResourceLocation PLATE=Wayfarer.id("block/counter_plate");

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
        float angle=55*(2*SlidePlan.ease(t.travel(partial))-1);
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
            float scale=solid?.24f:.46f;
            pose.translate(.5,(solid?10.83:9.28)/16,.5);
            if(!solid)pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(scale,scale,scale);
            renderer.render(cargo,ItemDisplayContext.FIXED,false,pose,buffers,light,overlay,model);
        }
        pose.popPose();
    }
}
