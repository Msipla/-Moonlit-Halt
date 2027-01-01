package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;

/** Drive-local work. A coupled engine has no block ticker or separate renderer. */
final class EngineRenderer {
    private final MachineView view=new MachineView();
    private float[] leaves=new float[0];
    private double last=Double.NaN;
    void draw(Drive d,PoseStack p,MultiBufferSource out,double now,float rotation,int lit,int overlay){
        var world=d.getLevel();
        float dt=Double.isFinite(last)?Mth.clamp((float)(now-last),0,3):100;
        last=now;
        if(leaves.length!=d.motors.size())leaves=new float[d.motors.size()];
        view.update(p);
        float blend=1-(float)Math.exp(-dt*.20f);
        RigMesh mesh=null;
        for(int i=0;i<d.motors.size();i++){
            var off=d.motors.get(i);
            var pos=d.getBlockPos().offset(off);
            if(!world.hasChunkAt(pos)||!(world.getBlockState(pos).getBlock() instanceof Engine unit))continue;
            boolean sun=unit.kind!=Power.STEAM&&d.sunlit(i);
            if(unit.kind!=Power.STEAM)
                leaves[i]=Mth.lerp(blend,leaves[i],sun?1:0);
            if(!view.visible(off,1))continue;
            if(mesh==null)mesh=new RigMesh(out,overlay,view);
            p.pushPose();
            p.translate(off.getX()+.5,off.getY(),off.getZ()+.5);
            p.scale(.0625f,.0625f,.0625f);
            if(unit.kind==Power.STEAM)steam(p,mesh,lit,rotation);
            else solar(p,mesh,lit,leaves[i],sun);
            p.popPose();
        }
    }
    private static final Block EDGE=EXPOSED_CUT_COPPER, FACE=SMOOTH_QUARTZ, DARK=POLISHED_BLACKSTONE;
    private static void solar(PoseStack p,RigMesh m,int light,float open,boolean sun){
        for(int s=-1;s<=1;s+=2){
            p.pushPose();
            p.translate(s*.86,8.78,0);
            p.mulPose(Axis.ZP.rotationDegrees(s*(64-60*open)));
            m.box(p.last(),FACE,light,s*3.45f,0,0,6.9f,.67f,15.46f);
            m.box(p.last(),DARK,light,s*3.45f,.36f,0,6.48f,.19f,15.12f);
            for(int a=0;a<2;a++)for(int b=-2;b<=2;b++)
                m.box(p.last(),a==0?BLUE_TERRACOTTA:LAPIS_BLOCK,light,s*(1.87f+a*3.18f),.50f,b*2.96f,3.04f,.13f,2.79f);
            m.box(p.last(),EDGE,light,s*3.43f,.54f,0,.11f,.11f,15);
            m.box(p.last(),sun?SEA_LANTERN:GRAY_TERRACOTTA,LightTexture.FULL_BRIGHT,s*6.83f,0,0,.27f,.61f,5.7f);
            p.popPose();
        }
    }
    private static void steam(PoseStack p,RigMesh m,int light,float angle){
        for(int side=-1;side<=1;side+=2){
            p.pushPose();
            p.translate(0,5.95,0);
            p.mulPose(Axis.YP.rotationDegrees(side*90));
            float rot=angle+(side<0?90:0);
            p.pushPose();
            p.mulPose(Axis.ZP.rotationDegrees(rot));
            for(int i=0;i<12;i++){
                m.box(p.last(),EDGE,light,0,2.72f,6.04f,1.49f,.64f,1.08f);
                if(i%2==0)m.box(p.last(),DARK,light,0,1.38f,6.08f,.42f,2.36f,.68f);
                p.mulPose(Axis.ZP.rotationDegrees(30));
            }
            m.box(p.last(),FACE,light,0,0,6.1f,1.35f,1.35f,1.38f);
            p.popPose();
            float x=-1.74f*Mth.sin(rot*Mth.DEG_TO_RAD), y=1.74f*Mth.cos(rot*Mth.DEG_TO_RAD);
            float h=y+(float)Math.sqrt(12.25f-x*x);
            for(int s=-1;s<=1;s+=2)m.box(p.last(),IRON_BLOCK,light,s*1.45f,3.45f,7.08f,.26f,4.15f,.37f);
            m.box(p.last(),DARK_PRISMARINE,light,0,h,7.05f,2.65f,.95f,.79f);
            p.translate(x,y,7.57);
            p.mulPose(Axis.ZP.rotation((float)Math.asin(x/3.5f)));
            m.box(p.last(),IRON_BLOCK,light,0,1.75f,0,.49f,3.5f,.32f);
            m.box(p.last(),CUT_COPPER,light,0,0,-.38f,.89f,.89f,1.44f);
            m.box(p.last(),SHROOMLIGHT,LightTexture.FULL_BRIGHT,0,0,.36f,.48f,.48f,.1f);
            p.popPose();
        }
    }
}
