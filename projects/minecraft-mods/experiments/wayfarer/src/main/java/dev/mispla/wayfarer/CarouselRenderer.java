package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import static net.minecraft.world.level.block.Blocks.*;

/** The four enamel spoons turn on a common shaft. The brass shoe points at the outlet. */
final class CarouselRenderer implements BlockEntityRenderer<Carousel.Wheel> {
    @Override public void render(Carousel.Wheel wheel,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var level=wheel.getLevel();
        if(level==null)return;
        var mc=Minecraft.getInstance();
        int mark=mc.player==null||mc.options.hideGui?-1:PocketHint.markedSlot(wheel,mc.player.tickCount);
        if(wheel.receipt()>=0)mark=wheel.receipt();
        float index=wheel.index(partial), push=wheel.push(partial);
        var mesh=new RigMesh(buffers,overlay);
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-wheel.outlet().toYRot()));
        var fixed=pose.last();
        var lamp=wheel.waiting()?REDSTONE_BLOCK:wheel.stowed()?SEA_LANTERN:HONEYCOMB_BLOCK;
        mesh.box(fixed,lamp,LightTexture.FULL_BRIGHT,0,.24f,.498f,.212f,.064f,.03f);
        mesh.box(fixed,DARK_PRISMARINE,light,0,.45f,0,.146f,.21f,.146f);
        if(wheel.filtered()){
            var collar=wheel.hasMarks()?LAPIS_BLOCK:REDSTONE_BLOCK;
            mesh.box(fixed,collar,LightTexture.FULL_BRIGHT,0,.57f,0,.218f,.063f,.218f);
        }else mesh.box(fixed,CUT_COPPER,light,0,.57f,0,.166f,.055f,.166f);
        mesh.box(fixed,lamp,LightTexture.FULL_BRIGHT,0,.602f,0,.10f,.016f,.10f);
        // The ivory arrow stays fixed even when all four places are occupied.
        for(int n=0;n<3;n++)
            mesh.box(fixed,BIRCH_PLANKS,light,0,.619f,.02f+n*.033f,.128f-.04f*n,.026f,.035f);
        pose.mulPose(Axis.YP.rotationDegrees(90*index));
        for(int i=0;i<4;i++){
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-90*i));
            var head=pose.last();
            mesh.box(head,POLISHED_DEEPSLATE,light,0,.397f,.19f,.141f,.093f,.365f);
            mesh.box(head,CUT_COPPER,light,0,.446f,.217f,.064f,.02f,.317f);
            mesh.box(head,i==wheel.target()?lamp:STRIPPED_SPRUCE_WOOD,i==wheel.target()?LightTexture.FULL_BRIGHT:light,
                -.104f,.495f,.21f,.047f,.033f,.061f);
            mesh.box(head,DARK_PRISMARINE,light,0,.467f,.321f,.312f,.062f,.296f);
            mesh.box(head,BIRCH_PLANKS,light,0,.506f,.321f,.28f,.022f,.269f);
            for(int side:new int[]{-1,1})
                mesh.box(head,CUT_COPPER,light,side*.151f,.515f,.321f,.022f,.04f,.242f);
            if(i==mark)for(int side:new int[]{-1,1}){
                mesh.box(head,SEA_LANTERN,LightTexture.FULL_BRIGHT,side*.151f,.543f,.321f,.027f,.016f,.242f);
                mesh.box(head,SEA_LANTERN,LightTexture.FULL_BRIGHT,side*.099f,.532f,.442f,.105f,.023f,.022f);
            }
            if(wheel.rest(i)!=null){
                // Two enamel stops frame the vacant place without drawing a second tool.
                for(int side:new int[]{-1,1})
                    mesh.box(head,PRISMARINE_BRICKS,light,side*.116f,.549f,.32f,.028f,.066f,.119f);
                mesh.box(head,SEA_LANTERN,LightTexture.FULL_BRIGHT,0,.526f,.412f,.135f,.022f,.031f);
            }
            if(wheel.clipped(i)){
                mesh.box(head,CUT_COPPER,light,.144f,.56f,.317f,.029f,.075f,.089f);
                mesh.box(head,GOLD_BLOCK,light,.107f,.596f,.317f,.099f,.023f,.062f);
            }
            float slide=i==wheel.target()?push:i==wheel.front()?wheel.handoff(partial):0;
            mesh.box(head,STRIPPED_DARK_OAK_WOOD,light,0,.54f,.195f+.121f*slide,.181f,.055f,.046f);
            pose.popPose();
        }
        // Submit all solid geometry before switching the buffer source for item models.
        var renderer=mc.getItemRenderer();
        for(int i=0;i<4;i++){
            var stack=wheel.getItem(i);
            if(stack.isEmpty())continue;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-90*i));
            float slide=i==wheel.target()?push:0;
            boolean solid=renderer.getModel(stack,level,null,0).isGui3d();
            pose.translate(0,solid?.624:.576,.331+.118*slide);
            if(!solid)pose.mulPose(Axis.XP.rotationDegrees(-68));
            float size=solid?.204f:.302f;
            pose.scale(size,size,size);
            renderer.renderStatic(stack,ItemDisplayContext.FIXED,light,overlay,pose,buffers,level,0);
            pose.popPose();
        }
        pose.popPose();
    }

    /** A single visible item follows a short arc over the tray lip after acceptance. */
    static void placeOnTray(Shuttle.Unit tray,PoseStack pose,float partial) {
        var level=tray.getLevel();
        var rear=tray.getBlockPos().relative(tray.face().getOpposite());
        float from=0;
        if(level.hasChunkAt(rear)&&level.getBlockEntity(rear) instanceof Carousel.Wheel wheel&&wheel.outlet()==tray.face())
            from=wheel.handoff(partial);
        boolean solid=from>0&&Minecraft.getInstance().getItemRenderer().getModel(tray.getItem(0),level,null,0).isGui3d();
        float height=.275f-(solid?.151f:.199f)*from+.58f*from*(1-from);
        pose.translate(0,height,-.551f*from);
        pose.mulPose(Axis.YP.rotationDegrees(24*(1-from)));
        if(from>0&&!solid)pose.mulPose(Axis.XP.rotationDegrees(-68*from));
        float size=.51f-(solid?.306f:.208f)*from;
        pose.scale(size,size,size);
    }
}
