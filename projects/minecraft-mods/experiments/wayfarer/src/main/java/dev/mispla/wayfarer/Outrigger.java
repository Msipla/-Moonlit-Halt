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
    private final MultiBufferSource out;
    private final int light,overlay;
    private final boolean detail;
    Outrigger(PoseStack p,MultiBufferSource out,int light,int overlay,boolean detail){
        this.p=p;this.out=out;this.light=light;this.overlay=overlay;this.detail=detail;
    }
    private void box(Block b,float x,float y,float z,float w,float h,float depth){
        RotorRenderer.part(p,out,b==SEA_LANTERN||b==SHROOMLIGHT?LightTexture.FULL_BRIGHT:light,
            overlay,b,x,y,z,w,h,depth);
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
    private void arm(int s,Shift.Rig rig,float spin,float roll){
        float x=rig.reach(),y=rig.rise();
        float r=(float)Math.hypot(x,y);
        p.pushPose();
        p.mulPose(Axis.ZP.rotation((float)Math.atan2(y*s,x)));
        box(INK,s*r*.5f,0,0,r,.24f,.32f);
        box(SKIN,s*r*.31f,0,0,r*.49f,.37f,.53f);
        box(BAND,s*r*.54f,0,0,.14f,.42f,.57f);
        if(detail)box(IRON_BLOCK,s*r*.77f,.03f,.17f,r*.42f,.09f,.07f);
        // A split spar telescopes from the shoulder before the fan guard opens.
        if(rig.wing()>.005f){
            float chord=rig.wing();
            box(FIN,s*r*.49f,0,-.32f*chord,r*.8f,.20f,1.32f*chord);
            box(SKIN,s*r*.49f,0,-.97f*chord,r*.8f,.16f,.16f*chord);
            box(SKIN,s*r*.31f,.025f,.38f*chord,r*.38f,.17f,.41f*chord);
            if(detail)box(BAND,s*r*.27f,.12f,-.48f*chord,.14f,.04f,1.19f*chord);
        }
        p.popPose();
        p.pushPose();
        p.translate(s*x,y,0);
        if(rig.wheel()>.005f)wheel(s,rig.wheel(),roll);
        if(rig.floatBox()>.005f)floatTank(s,rig.floatBox());
        if(rig.plane()>.005f)divePlane(s,rig.plane());
        p.mulPose(Axis.XP.rotationDegrees(-rig.tilt()));
        float size=rig.wing()+.58f*rig.floatBox()+.70f*rig.plane();
        box(INK,0,0,0,.54f,.50f,.55f);
        box(BAND,0,0,.24f,.42f,.42f,.14f);
        if(size>.005f){
            p.translate(0,0,.35f+.51f*rig.floatBox());
            box(INK,0,0,-.29f,.26f,.26f,.61f);
            float radius=.26f+.93f*size;
            if(rig.wing()+rig.plane()>.01f)ring(s,radius,rig.plane()>.01f);
            p.mulPose(Axis.ZP.rotationDegrees(spin*s));
            int blades=rig.wing()>.01f?3:rig.plane()>.01f?5:4;
            for(int i=0;i<blades;i++){
                p.mulPose(Axis.ZP.rotationDegrees(360f/blades));
                p.pushPose();
                p.mulPose(Axis.YP.rotationDegrees(s*21f));
                box(rig.wing()>.01f?INK:BAND,0,.47f*radius,0,.19f*size,.77f*radius,.085f);
                if(detail)box(SKIN,.018f*s,.81f*radius,0,.2f*size,.10f*radius,.09f);
                p.popPose();
            }
            box(BAND,0,0,.1f,.28f,.28f,.18f);
        }
        p.popPose();
    }
    private void wheel(int s,float t,float roll){
        p.pushPose();
        p.mulPose(Axis.XP.rotationDegrees(roll));
        float r=.19f+.45f*t;
        int n=detail?12:8;
        box(INK,0,0,0,.61f,1.55f*r,1.55f*r);
        for(int i=0;i<n;i++){
            p.mulPose(Axis.XP.rotationDegrees(360f/n));
            box(Wayfarer.TREAD,0,r,0,.68f,.18f,(detail?.34f:.52f)*r/.64f);
            if(detail&&i%2==0)box(RIM,s*.28f,r*.71f,0,.12f,.43f*r,.13f);
        }
        box(BAND,s*.35f,0,0,.14f,.72f*r,.72f*r);
        box(IRON_BLOCK,s*.43f,0,0,.05f,.34f*r,.34f*r);
        p.popPose();
        box(FIN,0,r+.15f,0,.83f,.11f,t*1.12f);
        box(SKIN,0,r+.19f,0,.79f,.09f,t*.88f);
        if(detail)box(SHROOMLIGHT,0,r+.13f,.56f*t,.35f,.075f,.07f);
    }
    private void floatTank(int s,float t){
        p.pushPose();
        p.scale(t,t,t);
        box(RIM,0,-.05f,-.19f,1.03f,.64f,1.88f);
        box(SKIN,0,.2f,-.27f,1.12f,.47f,1.95f);
        box(FIN,0,.48f,-.27f,.9f,.15f,1.86f);
        box(BAND,0,.05f,.48f,1.16f,.82f,.13f);
        box(BAND,0,.05f,-.90f,1.16f,.82f,.13f);
        box(INK,0,.16f,.73f,.78f,.44f,.21f);
        box(SEA_LANTERN,0,.41f,.77f,.65f,.12f,.11f);
        if(detail)box(RIM,s*.54f,.21f,-.25f,.09f,.085f,1.88f);
        p.popPose();
    }
    private void divePlane(int s,float t){
        p.pushPose();
        p.mulPose(Axis.ZP.rotationDegrees(s*(1-t)*76));
        box(FIN,s*.84f*t,0,-.31f,1.69f*t,.13f,.91f);
        box(SKIN,s*1.29f*t,0,-.32f,.83f*t,.14f,.59f);
        box(BAND,s*1.67f*t,0,-.29f,.1f*t,.18f,.66f);
        p.popPose();
        box(RIM,0,.57f*t,-.46f,.16f,1.15f*t,.69f);
        box(FIN,0,1.15f*t,-.32f,.15f,.42f*t,.51f);
        box(SEA_LANTERN,0,1.39f*t,-.28f,.17f,.12f*t,.28f);
    }
    private void ring(int s,float radius,boolean dive){
        int n=detail?12:8;
        p.pushPose();
        for(int i=0;i<n;i++){
            box(i%3==0?BAND:dive?RIM:SKIN,0,radius,0,(detail?.54f:.83f)*radius,.145f,dive?.46f:.23f);
            p.mulPose(Axis.ZP.rotationDegrees(360f/n));
        }
        p.popPose();
        box(s==1?SEA_LANTERN:SHROOMLIGHT,s*radius,0,.13f,.17f,.28f,.25f);
    }
}
