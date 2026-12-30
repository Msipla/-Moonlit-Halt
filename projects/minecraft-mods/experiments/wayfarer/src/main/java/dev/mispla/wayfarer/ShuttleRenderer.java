package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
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
        var player=Minecraft.getInstance().player;
        boolean rule=player!=null&&player.getMainHandItem().is(Shuttle.RULE);
        float tick=u.getLevel().getGameTime()%120+partial;
        pose.pushPose();
        pose.translate(.5,.5,.5);
        if(u.blockedAt()!=null)mark(mesh,pose,u.blockedAt().subtract(u.getBlockPos()),true,tick);
        if(rule){
            for(int i=1;i<=u.length();i++)mark(mesh,pose,BlockPos.ZERO.relative(d,i),false,tick);
            if(u.after!=null){
                for(int i=0;i<14;i++){
                    float t=(i+tick%12/12)/14f;
                    mesh.box(pose.last(),i%3==0?HONEYCOMB_BLOCK:SEA_LANTERN,LightTexture.FULL_BRIGHT,
                        t*u.after.getX(),t*u.after.getY()+.65f,t*u.after.getZ(),.055f,.055f,.055f);
                }
            }
        }
        if(d.getAxis()==Direction.Axis.Y)pose.mulPose(Axis.XP.rotationDegrees(d==Direction.UP?-90:90));
        else pose.mulPose(Axis.YP.rotationDegrees(-d.toYRot()));
        if(u.distributing()&&rule){
            for(int i=1;i<=u.length();i++){
                boolean target=!u.empty()&&i==u.reach()&&!u.awaitingBin();
                var lamp=target?SEA_LANTERN:HONEYCOMB_BLOCK;
                for(int side:new int[]{-1,1}){
                    mesh.box(pose.last(),lamp,LightTexture.FULL_BRIGHT,side*.34f,-.452f,i,.05f,.045f,.64f);
                    mesh.box(pose.last(),lamp,LightTexture.FULL_BRIGHT,0,-.452f,i+side*.30f,.69f,.045f,.05f);
                }
            }
        }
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
            if(u.distributing())for(int side:new int[]{-1,1})for(int i=-1;i<=1;i++)
                mesh.box(pose.last(),i==0?SEA_LANTERN:HONEYCOMB_BLOCK,LightTexture.FULL_BRIGHT,
                    side*.46f,.075f,i*.146f,.026f,.052f,.084f);
            mesh.box(ink,DARK_PRISMARINE,light,0,-.017f,0,.91f,.1f,.85f);
            mesh.box(ink,STRIPPED_SPRUCE_WOOD,light,0,.049f,0,.827f,.054f,.765f);
            for(int side:new int[]{-1,1}){
                mesh.box(ink,CUT_COPPER,light,side*.424f,.075f,0,.063f,.12f,.873f);
                mesh.box(ink,CUT_COPPER,light,0,.056f,side*.405f,.801f,.071f,.06f);
                mesh.box(ink,DARK_OAK_PLANKS,light,side*.425f,.15f,0,.068f,.031f,.53f);
            }
            if(!u.empty()){
                CarouselRenderer.placeOnTray(u,pose,partial);
                Minecraft.getInstance().getItemRenderer().renderStatic(u.getItem(0),ItemDisplayContext.FIXED,
                    light,overlay,pose,buffers,u.getLevel(),0);
            }
        }
        pose.popPose();
    }

    // Identical guides for the adjustment preview and the exact cell that blocked work.
    private void mark(RigMesh mesh,PoseStack pose,BlockPos cell,boolean fault,float tick){
        float r=fault?.532f+.012f*Mth.sin(tick*Mth.PI/10):.476f;
        var tile=fault?REDSTONE_BLOCK:SEA_LANTERN;
        for(int i=0;i<8;i++){
            float x=(i&1)==0?r:-r,y=(i&2)==0?r:-r,z=(i&4)==0?r:-r;
            float size=fault?.075f:.047f;
            mesh.box(pose.last(),tile,LightTexture.FULL_BRIGHT,cell.getX()+x,cell.getY()+y,cell.getZ()+z,size,size,size);
            if(fault)mesh.box(pose.last(),HONEYCOMB_BLOCK,LightTexture.FULL_BRIGHT,
                cell.getX()+x,cell.getY()+.78f*y,cell.getZ()+z,.034f,.19f,.034f);
        }
    }
}
