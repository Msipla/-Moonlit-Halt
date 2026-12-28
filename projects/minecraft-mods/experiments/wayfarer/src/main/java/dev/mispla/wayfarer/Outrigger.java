package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;

/** Local origin is the aft spindle. The same linkage drives the helm model and the exterior. */
final class Outrigger {
    private static final Block INK=POLISHED_DEEPSLATE, BAND=EXPOSED_CUT_COPPER,
        SKIN=SMOOTH_QUARTZ, FIN=OXIDIZED_CUT_COPPER, RIM=DARK_PRISMARINE;
    private final PoseStack p;
    private final RigMesh mesh;
    private final int light;
    private final boolean detail;
    Outrigger(PoseStack p,MultiBufferSource out,int light,int overlay,boolean detail){
        this.p=p;mesh=new RigMesh(out,overlay);this.light=light;this.detail=detail;
    }
    private void box(Block b,float x,float y,float z,float w,float h,float depth){
        mesh.box(p.last(),b,b==SEA_LANTERN||b==SHROOMLIGHT?LightTexture.FULL_BRIGHT:light,
            x,y,z,w,h,depth);
    }
    void draw(Shift.Rig rig,float spin,float roll,int side){
        box(INK,0,0,-.44f,.54f,.54f,1.26f);
        box(BAND,0,0,-.78f,.62f,.62f,.17f);
        box(FIN,0,0,0,.82f,.57f,.69f);
        box(INK,0,0,.34f,.63f,.41f,.11f);
        box(SEA_LANTERN,0,0,.41f,.34f,.1f,.055f);
        if(side<=0)arm(-1,rig,spin,roll);
        if(side>=0)arm(1,rig,spin,roll);
    }
    void side(int s,Shift.Rig rig,float spin,float roll){
        box(INK,s*.28f,0,0,.74f,.49f,.59f);
        box(BAND,s*.55f,0,0,.14f,.55f,.71f);
        box(FIN,s*.69f,0,0,.23f,.43f,.58f);
        p.pushPose();
        p.translate(s*.70f,0,0);
        arm(s,rig,spin,roll);
        p.popPose();
    }
    private void arm(int s,Shift.Rig r,float spin,float roll){
        // Trunnion and latch stay on the chassis. Only the bright locking dog slides.
        box(INK,s*.12f,-.18f,0,.30f,.60f,.37f);
        box(BAND,s*.08f,0,.235f,.32f,.32f,.13f);
        box(IRON_BLOCK,s*.08f,0,.31f,.17f,.17f,.055f);
        box(BAND,s*.085f,-.39f,.27f,.28f,.20f,.31f);
        box(INK,s*.12f,-.24f,.34f,.18f,.18f,.19f);
        box(SHROOMLIGHT,s*.12f,-.21f+r.bolt()*.19f,.392f,.102f,.26f,.105f);
        p.pushPose();
        p.mulPose(Axis.ZP.rotationDegrees(s*r.shoulder()));
        // Three coaxial, constant-section extrusions. The next stage comes out
        // of the previous one. Even fully extended there is overlap at both lips.
        box(RIM,s*.59f,0,0,1.18f,.35f,.40f);
        box(SKIN,s*.60f,0,.19f,.74f,.20f,.06f);
        box(BAND,s*1.12f,0,0,.12f,.41f,.44f);
        box(INK,s*(r.middle()+.56f),0,0,1.12f,.27f,.31f);
        box(BAND,s*(r.middle()+1.07f),0,0,.10f,.31f,.34f);
        box(IRON_BLOCK,s*(r.length()-.54f),0,0,1.08f,.175f,.19f);
        for(int fore=-1;fore<=1;fore+=2)flap(s,fore,r);
        p.popPose();
        if(detail)ram(s,r);
        p.pushPose();
        p.translate(s*r.reach(),r.rise(),0);
        box(INK,0,0,0,.31f,.32f,.33f);
        box(BAND,0,0,-.163f,.235f,.235f,.08f);
        // Nested orthogonal bearings. The axle, tread and impeller share one centre.
        p.mulPose(Axis.XP.rotationDegrees(-r.pitch()));
        box(FIN,0,0,0,.24f,.43f,.31f);
        box(BAND,0,.235f,0,.15f,.065f,.16f);
        p.mulPose(Axis.YP.rotationDegrees(s*r.yaw()));
        box(IRON_BLOCK,0,0,.29f,.18f,.18f,.43f);
        box(BAND,0,0,.31f,.28f,.28f,.12f);
        p.translate(0,0,.585f);
        wheel(s,spin,roll);
        p.popPose();
    }
    private void ram(int s,Shift.Rig r){
        // Independent pin ends on the fixed bracket and at station .94 on the boom.
        p.pushPose();
        p.translate(0,-.39,.349);
        p.mulPose(Axis.ZP.rotation((float)Math.atan2(.39+.94*r.rise()/r.length(),.94*r.reach()/r.length())*s));
        float len=r.ramLength();
        box(INK,s*.31f,0,0,.62f,.119f,.12f);
        box(BAND,s*.587f,0,0,.11f,.14f,.15f);
        box(IRON_BLOCK,s*(len-.33f),0,0,.66f,.074f,.075f);
        box(BAND,s*len,0,-.094f,.145f,.145f,.34f);
        box(INK,s*len,0,.09f,.082f,.081f,.05f);
        p.popPose();
    }
    private void flap(int s,int fore,Shift.Rig r){
        // The two leaves form a cowling, floats, lifting surface or trimmed dive plane.
        p.pushPose();
        p.translate(s*.753f,.173,fore*.261);
        box(BAND,0,0,0,.62f,.14f,.20f);
        p.mulPose(Axis.XP.rotationDegrees(-fore*r.fold()+r.trim()));
        box(RIM,0,0,fore*.407f,.89f,.14f,.76f);
        box(SKIN,0,.058f,fore*.422f,.94f,.105f,.625f);
        box(FIN,-s*.08f,0,fore*.838f,.72f,.155f,.16f);
        if(detail){
            box(BAND,s*.212f,.015f,fore*.445f,.062f,.205f,.778f);
            box(SEA_LANTERN,-s*.14f,0,fore*.921f,.29f,.081f,.063f);
        }
        p.popPose();
    }
    private void wheel(int s,float spin,float roll){
        // Outboard gold index, five pitched blades and the same sixteen tread shoes
        // stay visible through the entire stroke. Only the inner rotor freewheels.
        p.pushPose();
        p.mulPose(Axis.ZP.rotationDegrees(s*roll));
        for(int i=0;i<16;i++){
            box(INK,0,.659f,0,.266f,.127f,.36f);
            if(detail)box(RIM,0,.719f,0,.181f,.042f,.32f);
            box(i==0?GOLD_BLOCK:i%4==0?BAND:SKIN,0,.613f,.177f,.239f,.083f,.07f);
            if(i==0)box(SHROOMLIGHT,0,.68f,.178f,.135f,.085f,.067f);
            if(i%4==0)box(BAND,0,.368f,-.139f,.09f,.505f,.08f);
            p.mulPose(Axis.ZP.rotationDegrees(22.5f));
        }
        p.popPose();
        p.mulPose(Axis.ZP.rotationDegrees(s*spin));
        for(int i=0;i<5;i++){
            p.pushPose();
            p.mulPose(Axis.YP.rotationDegrees(23*s));
            box(FIN,0,.312f,.031f,.154f,.43f,.066f);
            box(SKIN,.051f*s,.437f,.047f,.178f,.195f,.073f);
            if(detail)box(BAND,.07f*s,.518f,.047f,.13f,.041f,.091f);
            p.popPose();
            p.mulPose(Axis.ZP.rotationDegrees(72));
        }
        box(INK,0,0,0,.309f,.309f,.39f);
        box(BAND,0,0,.187f,.232f,.232f,.12f);
        box(SEA_LANTERN,0,0,.245f,.112f,.112f,.052f);
    }
}
