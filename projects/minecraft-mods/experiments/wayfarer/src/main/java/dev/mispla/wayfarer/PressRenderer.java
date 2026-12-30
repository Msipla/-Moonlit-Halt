package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Hinged platen and flywheels driven by the same clamping phase as the recipe. */
final class PressRenderer implements BlockEntityRenderer<PatternPress.Bed> {
    @Override public void render(PatternPress.Bed bed,float partial,PoseStack m,MultiBufferSource buf,int light,int overlay){
        if(bed.getLevel()==null)return;
        var mesh=new RigMesh(buf,overlay);
        m.pushPose();
        m.translate(.5,0,.5);
        m.mulPose(Axis.YP.rotationDegrees(-bed.getBlockState().getValue(PatternPress.FRONT).toYRot()));
        float t=bed.closed(bed.getLevel().getGameTime()+partial);
        int out=bed.output();
        mesh.box(m.last(),out>=0?SEA_LANTERN:bed.taught()?HONEYCOMB_BLOCK:DARK_PRISMARINE,
            LightTexture.FULL_BRIGHT,0,.13f,.505f,.27f,.064f,.024f);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            int i=(z+1)*3+x+1;
            var item=bed.getItem(i);
            var tile=!item.isEmpty()?CUT_COPPER:bed.wants(i)!=Items.AIR?HONEYCOMB_BLOCK:DARK_PRISMARINE;
            mesh.box(m.last(),tile,light,x*.283f,.244f,.03f+z*.283f,.267f,.024f,.267f);
            mesh.box(m.last(),STRIPPED_SPRUCE_WOOD,light,x*.283f,.25f,.03f+z*.283f,.229f,.025f,.229f);
        }
        for(int sign:new int[]{-1,1}){
            m.pushPose();m.translate(.447*sign,.315,-.354);m.mulPose(Axis.XP.rotationDegrees(270*t));
            mesh.box(m.last(),POLISHED_DEEPSLATE,light,0,0,0,.092f,.18f,.18f);
            for(int i=0;i<6;i++){
                m.mulPose(Axis.XP.rotationDegrees(60));
                mesh.box(m.last(),CUT_COPPER,light,0,.103f,0,.087f,.067f,.08f);
            }
            mesh.box(m.last(),IRON_BLOCK,light,0,0,0,.13f,.08f,.08f);
            m.popPose();
        }
        m.pushPose();m.translate(0,.31,-.368);
        m.mulPose(Axis.XP.rotationDegrees(-88*(1-t)));
        // A lattice keeps the small samples visible through the standing lid.
        for(int i=0;i<=3;i++){
            mesh.box(m.last(),CUT_COPPER,light,(i-1.5f)*.25f,0,.345f,.05f,.058f,.71f);
            mesh.box(m.last(),DARK_PRISMARINE,light,0,0,.231f*i,.79f,.075f,.045f);
        }
        mesh.box(m.last(),DARK_OAK_PLANKS,light,0,.045f,.644f,.39f,.055f,.064f);
        m.popPose();
        if(out>=0)draw(bed.getItem(out),m,buf,light,overlay,0,.41f,.04f,.42f*(1-t),false);
        else for(int i=0;i<9;i++){
            var s=bed.getItem(i);
            boolean sample=s.isEmpty();
            if(sample&&bed.wants(i)!=Items.AIR)s=new ItemStack(bed.wants(i));
            if(s.isEmpty())continue;
            draw(s,m,buf,light,overlay,(i%3-1)*.283f,.306f,.03f+(i/3-1)*.283f,
                (sample?.135f:.247f)*(1-t),true);
        }
        m.popPose();
    }
    private static void draw(ItemStack item,PoseStack m,MultiBufferSource buf,int light,int overlay,
                             float x,float y,float z,float scale,boolean flat){
        if(scale<.01f)return;
        m.pushPose();
        m.translate(x,y,z);
        if(flat)m.mulPose(Axis.XP.rotationDegrees(-90));
        else m.mulPose(Axis.YP.rotationDegrees(19));
        m.scale(scale,scale,scale);
        var mc=Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(item,ItemDisplayContext.FIXED,light,overlay,m,buf,mc.level,0);
        m.popPose();
    }
}
