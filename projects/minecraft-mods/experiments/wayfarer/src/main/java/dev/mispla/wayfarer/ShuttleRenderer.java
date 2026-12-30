package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import static net.minecraft.world.level.block.Blocks.*;

/** Local +Z is the direction of travel. Nested guides overlap throughout the stroke. */
final class ShuttleRenderer implements BlockEntityRenderer<Shuttle.Unit> {
    @Override public boolean shouldRenderOffScreen(Shuttle.Unit u){return true;}
    @Override public void render(Shuttle.Unit u,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        if(u.getLevel()==null)return;
        var d=u.face();
        float travel=u.distance(u.getLevel().getGameTime()+partial);
        var mesh=new RigMesh(buffers,overlay);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        if(d.getAxis()==Direction.Axis.Y)pose.mulPose(Axis.XP.rotationDegrees(d==Direction.UP?-90:90));
        else pose.mulPose(Axis.YP.rotationDegrees(-d.toYRot()));
        var ink=pose.last();
        boolean blocked=u.blockedAt()!=null;
        mesh.box(ink,blocked?REDSTONE_BLOCK:u.moving()?HONEYCOMB_BLOCK:SEA_LANTERN,LightTexture.FULL_BRIGHT,
            0,u.gate()?.36f:-.2f,.508f,.32f,.065f,.034f);
        if(u.gate()){
            for(int n=0;n<u.length();n++){
                float step=travel/u.length(),z=.5f+(n+.5f)*step;
                float span=.95f-n*.055f;
                if(step<.001f)continue;
                mesh.box(ink,DARK_OAK_PLANKS,light,0,0,z,span,span,step);
                for(int side:new int[]{-1,1}){
                    mesh.box(ink,STRIPPED_SPRUCE_WOOD,light,0,side*span*.5f,z,span,.025f,step);
                    mesh.box(ink,DARK_PRISMARINE,light,side*span*.5f,0,z,.025f,span,step);
                    for(int rail:new int[]{-1,1})
                        mesh.box(ink,CUT_COPPER,light,side*(span*.5f-.048f),rail*(span*.5f-.048f),z,.14f,.14f,step);
                }
                for(int slat=0;slat<5;slat++)for(int side:new int[]{-1,1}){
                    float at=z+(slat-2)*step/5;
                    mesh.box(ink,SPRUCE_PLANKS,light,0,side*(span*.5f+.018f),at,span-.21f,.02f,.173f*step);
                    mesh.box(ink,STRIPPED_SPRUCE_WOOD,light,side*(span*.5f+.018f),0,at,.02f,span-.21f,.173f*step);
                }
            }
            mesh.box(ink,CUT_COPPER,light,0,0,.49f+travel,.97f,.97f,.05f);
            mesh.box(ink,DARK_PRISMARINE,light,0,0,.505f+travel,.80f,.80f,.04f);
        }else{
            for(int side:new int[]{-1,1}){
                for(int n=0;n<u.length();n++){
                    float z=(n+.5f)*travel/u.length();
                    float size=.14f-.014f*n;
                    mesh.box(ink,n%2==0?POLISHED_DEEPSLATE:IRON_BLOCK,light,side*.294f,-.105f,z,size,size,travel/u.length()+.45f);
                    mesh.box(ink,CUT_COPPER,light,side*.294f,-.105f,z+travel/(2*u.length())+.18f,size+.025f,size+.025f,.082f);
                }
            }
            pose.translate(0,0,travel);
            mesh.box(ink,DARK_PRISMARINE,light,0,-.017f,0,.91f,.1f,.85f);
            mesh.box(ink,STRIPPED_SPRUCE_WOOD,light,0,.049f,0,.827f,.054f,.765f);
            for(int side:new int[]{-1,1}){
                mesh.box(ink,CUT_COPPER,light,side*.424f,.075f,0,.063f,.12f,.873f);
                mesh.box(ink,CUT_COPPER,light,0,.056f,side*.405f,.801f,.071f,.06f);
                mesh.box(ink,DARK_OAK_PLANKS,light,side*.425f,.15f,0,.068f,.031f,.53f);
            }
            if(!u.empty()){
                pose.translate(0,.275,0);
                pose.mulPose(Axis.YP.rotationDegrees(24));
                pose.scale(.51f,.51f,.51f);
                Minecraft.getInstance().getItemRenderer().renderStatic(u.getItem(0),ItemDisplayContext.FIXED,
                    light,overlay,pose,buffers,u.getLevel(),0);
            }
        }
        pose.popPose();
    }
}
