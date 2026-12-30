package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.block.Block;
import org.joml.Quaternionf;
import static net.minecraft.world.level.block.Blocks.*;

/** Local +X points away from the hull. Dimensions and moving centres are in blocks. */
record CoastalGear(PoseStack p,RigMesh mesh,int light,boolean detail){
    private static final Block INK=POLISHED_DEEPSLATE,JADE=OXIDIZED_CUT_COPPER,
        IVORY=SMOOTH_QUARTZ,COPPER=EXPOSED_CUT_COPPER,RUBBER=POLISHED_BLACKSTONE,
        EDGE=DARK_PRISMARINE,LAMP=SEA_LANTERN,BRASS=RAW_GOLD_BLOCK;
    private void box(Block b,float x,float y,float z,float w,float h,float d){
        mesh.box(p.last(),b,b==LAMP?LightTexture.FULL_BRIGHT:light,x,y,z,w,h,d);
    }

    // Sliding fork carries the ring on two lateral trunnions. The outer
    // louvres clear the blades before the opposed rotors spin up.
    void duct(RigMotion r,float spin){
        float x=.98f+1.20f*r.tray();
        box(EDGE,.58f,.25f,0,.27f,.67f,.76f);
        box(INK,.69f,.47f,0,.23f,.25f,2.13f);
        for(int s=-1;s<=1;s+=2){
            box(COPPER,.76f,.47f,s*1.005f,.50f,.26f,.235f);
            box(EDGE,.88f+r.tray()*.51f,.47f,s*1.005f,.55f+r.tray()*.67f,.193f,.18f);
            box(IVORY,x-.29f,.47f,s*1.005f,.66f,.13f,.12f);
            box(INK,x,.47f,s*.945f,.33f,.32f,.29f);
            box(r.clutch()>.5?LAMP:COPPER,x,.47f,s*1.101f,.15f,.15f,.05f);
        }
        p.pushPose();p.translate(x,.47,0);
        p.mulPose(Axis.ZP.rotationDegrees(90*(r.tilt()-1)));
        int n=detail?16:12;
        for(int i=0;i<n;i++){
            p.pushPose();p.mulPose(Axis.YP.rotationDegrees(i*360f/n));
            float chord=detail?.34f:.46f;
            box(i%4==0?COPPER:IVORY,.795f,0,0,.128f,.35f,chord);
            box(i%4==0&&r.clutch()>.1f?LAMP:JADE,.822f,.188f,0,.096f,.072f,chord);
            if(detail)box(INK,.765f,-.187f,0,.112f,.058f,chord);
            p.popPose();
        }
        for(int s=-1;s<=1;s+=2){
            p.pushPose();p.mulPose(Axis.YP.rotationDegrees(s*spin));
            for(int i=0;i<6;i++){
                p.mulPose(Axis.YP.rotationDegrees(60));
                p.pushPose();p.translate(.42,s*.075,0);
                p.mulPose(Axis.XP.rotationDegrees(18*s));
                box(s>0?EDGE:INK,0,0,0,.56f,.047f,.155f);
                if(detail)box(s>0?IVORY:JADE,.236f,0,0,.061f,.052f,.156f);
                p.popPose();
            }
            p.popPose();
        }
        box(COPPER,0,0,0,.31f,.365f,.31f);
        box(LAMP,0,.194f,0,.131f,.032f,.131f);
        for(int i=-3;i<=3;i++){
            float x0=i*.196f;
            float span=2*(float)Math.sqrt(.724f*.724f-x0*x0);
            p.pushPose();p.translate(x0,.315,0);
            p.mulPose(Axis.ZP.rotationDegrees((i<0?-1:1)*82*r.louvre()));
            box(i==0?COPPER:JADE,0,0,0,.188f,.043f,span);
            p.popPose();
        }
        p.popPose();
    }

    // An articulated pair of crossbeams carries a displacement float.
    // The foil retracts into its keel before the dive plane slides out.
    void foil(RigMotion r){
        float a=r.floatArm(),x=1.065f+1.46f*a,y=-.34f*a;
        for(int s=-1;s<=1;s+=2){
            float z=s*.91f;
            box(INK,.67f,.125f,z,.39f,.46f,.31f);
            box(EDGE,.69f,.09f,z/2,.26f,.24f,1.01f);
            link(.74f,.21f,z,x,y+.18f,z,.143f);
            link(.74f,-.12f,z,x,y-.08f,z,.095f);
            box(COPPER,x,y+.25f,z,.31f,.15f,.32f);
        }
        p.pushPose();p.translate(x,y,0);
        box(EDGE,0,-.12f,0,.64f,.29f,3.42f);
        box(IVORY,0,.045f,0,.73f,.22f,3.54f);
        box(JADE,0,.186f,0,.54f,.086f,3.43f);
        for(int s=-1;s<=1;s+=2){
            box(INK,0,-.011f,s*1.46f,.77f,.39f,.16f);
            box(IVORY,0,.088f,s*1.91f,.46f,.24f,.33f);
            box(s<0?LAMP:COPPER,0,.148f,s*2.113f,.28f,.118f,.12f);
        }
        float depth=r.sword()*.74f;
        box(COPPER,0,-.265f-depth/2,0,.137f,depth+.083f,.66f);
        box(INK,0,-.336f-depth,0,.85f,.11f,.59f);
        box(JADE,0,-.335f-depth,.307f,.83f,.089f,.16f);
        for(int i=0;i<3;i++){
            float e=r.plane()*(i+1)*.48f;
            box(i==2?JADE:IVORY,e,.06f,.13f*i,.61f,.095f-i*.013f,1.62f-i*.28f);
            box(i==2&&e>1?LAMP:COPPER,e,.06f,-.81f+.27f*i,.60f,.077f-i*.01f,.08f);
        }
        p.popPose();
    }

    // Pin-to-pin line with an outer sleeve, inner rod and two ferrules.
    private void link(float ax,float ay,float az,float bx,float by,float bz,float w){
        float x=bx-ax,y=by-ay,z=bz-az;
        float l=(float)Math.sqrt(x*x+y*y+z*z);
        p.pushPose();p.translate(ax,ay,az);
        p.mulPose(new Quaternionf().rotationTo(1,0,0,x/l,y/l,z/l));
        box(EDGE,l*.295f,0,0,l*.59f,w,w);
        box(IVORY,l*.78f,0,0,l*.44f,w*.61f,w*.61f);
        box(COPPER,l*.575f,0,0,.07f,w*1.13f,w*1.13f);
        if(detail)box(INK,l*.16f,0,0,.085f,w*1.075f,w*1.075f);
        p.popPose();
    }

    void stride(RigMotion r,int side,double distance,Stride.Pad[] feet,float walking){
        box(INK,.65f,.13f,0,.35f,.34f,1.64f);
        box(JADE,.87f,.13f,0,.12f,.20f,.61f);
        for(int s=-1;s<=1;s+=2){
            var pad=feet==null?null:feet[s<0?0:1];
            var q=Stride.pose(r.stowed(),side,s,distance,walking,pad==null?0:pad.drop,pad==null?0:pad.inset);
            float z=.68f*s;
            link(Stride.HIP,Stride.HEIGHT,z,q.kneeX(),q.kneeY(),q.kneeZ(),.235f);
            link(q.kneeX(),q.kneeY(),q.kneeZ(),q.x(),q.y(),q.z(),.197f);
            if(detail)link(.82f,.09f,z+s*.15f,q.kneeX(),q.kneeY(),q.kneeZ()+s*.15f,.081f);
            box(COPPER,Stride.HIP,Stride.HEIGHT,z,.34f,.37f,.36f);
            box(INK,q.kneeX(),q.kneeY(),q.kneeZ(),.32f,.32f,.405f);
            box(COPPER,q.kneeX(),q.kneeY(),q.kneeZ()+s*.212f,.248f,.248f,.061f);
            box(r.stowed()>.9?BRASS:LAMP,q.kneeX(),q.kneeY(),q.kneeZ()+s*.249f,.109f,.109f,.026f);
            box(IVORY,q.x(),q.y(),q.z(),.366f,.157f,.37f);
            box(RUBBER,q.x(),q.y()-.12f,q.z(),.518f,.12f,.535f);
            if(detail)for(int j=-1;j<=1;j++)
                box(JADE,q.x()+.245f,q.y()-.066f,q.z()+.17f*j,.081f,.085f,.105f);
        }
    }
}
