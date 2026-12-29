package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.world.level.block.Block;
import org.valkyrienskies.core.api.ships.Ship;
import static net.minecraft.world.level.block.Blocks.*;

/** The base of each mechanism is the socket centre in ship coordinates. */
final class RigRenderer {
    private static final Block STEEL=POLISHED_DEEPSLATE, OXIDE=OXIDIZED_CUT_COPPER,
        RIM=EXPOSED_CUT_COPPER, ENAMEL=SMOOTH_QUARTZ, DARK=DARK_PRISMARINE;
    private final PoseStack p;
    private final RigMesh mesh;
    private final Outrigger arm;
    private final boolean detail;
    private final int lit;
    RigRenderer(PoseStack p,MultiBufferSource out,int light,int overlay,boolean detail){
        this.p=p;
        this.detail=detail;
        lit=light;
        mesh=new RigMesh(out,overlay);
        arm=new Outrigger(p,out,light,overlay,detail);
    }
    static final class Travel {
        private final Shaft fan=new Shaft();
        private double last=Double.NaN,run,turn;
        private RigPlan fitted=RigPlan.AUTO;
        private final float[] springs=new float[RigPlan.LIMIT];
        void draw(Drive d,Ship ship,double now,double speed,double load,RigMotion r,float spin,float roll,
                  PoseStack pose,MultiBufferSource out,int lit,int overlay,boolean near){
            double dt=Double.isFinite(last)?Math.max(0,Math.min(3,now-last))/20:0;
            float settle=fitted.equals(d.rig)?(float)(dt*20):40;
            fitted=d.rig;
            last=now;
            if(d.shift==null&&d.form()==Hull.Mode.LAND){
                run+=speed*dt;
                turn+=ship.getAngularVelocity().y()*dt;
            }
            float rotation=fan.advance(now,r.clutch()*(2.35+Math.abs(load)*.38));
            var renderer=new RigRenderer(pose,out,lit,overlay,near);
            for(int i=0;i<fitted.mounts().size();i++){
                var m=fitted.mounts().get(i);
                var pos=d.getBlockPos().offset(m.root());
                if(!m.matches(d.getLevel().getBlockState(pos)))continue;
                boolean wheel=m.kind()==RigPlan.Kind.ARM;
                double x=m.root().getX()+(wheel?2.56:1.26)*m.side();
                float drop=0;
                if(m.kind()!=RigPlan.Kind.FAN&&r.stowed()<1){
                    drop=RunningGear.strut(springs,i,d.getLevel(),ship,d.getBlockPos(),x,m.root().getZ(),settle);
                    if(!wheel)drop=Math.min(.34f,drop); // respect both .8-block links
                }
                // Axles on the outside of a turn cover more ground. Keep the
                // extra phase through folding, even with the road wheels idle.
                float bias=wheel?(float)(Math.toDegrees(-turn*x/.73)%360):0;
                renderer.draw(m,r,spin+bias,roll+bias,rotation,run+turn*x,drop);
            }
        }
    }
    void draw(RigPlan.Mount mount,RigMotion r,float spin,float roll,float fan,double distance){
        draw(mount,r,spin,roll,fan,distance,0);
    }
    private void draw(RigPlan.Mount mount,RigMotion r,float spin,float roll,float fan,double distance,float drop){
        var pos=mount.root();
        p.pushPose();
        p.translate(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
        switch(mount.kind()){
            case ARM -> arm.side(mount.side(),Track.foot(r.arm(),drop*(1-r.stowed())),spin,roll);
            case BELT -> track(mount.side(),r,distance,drop);
            case FAN -> {
                p.mulPose(Axis.YP.rotationDegrees(270-mount.face().toYRot()));
                crown(r,fan*mount.side());
            }
        }
        p.popPose();
    }
    private void box(Block b,float x,float y,float z,float w,float h,float l){
        mesh.box(p.last(),b,b==SEA_LANTERN||b==SHROOMLIGHT?LightTexture.FULL_BRIGHT:lit,x,y,z,w,h,l);
    }
    private void track(int side,RigMotion r,double distance,float drop){
        float depth=(1.64f-Track.FOOT+drop)*(1-r.stowed())+.16f*r.stowed();
        box(DARK,.68f*side,.04f,0,.55f,.43f,.8f);
        box(RIM,.87f*side,.04f,0,.12f,.51f,.96f);
        box(STEEL,1.04f*side,.1f,0,.26f,.24f,2.08f);
        for(int end=-1;end<=1;end+=2){
            // Two crank ends with a central knee and fixed length .80.
            float half=(depth+.10f)*.5f;
            float span=(float)Math.sqrt(.64f-half*half);
            p.pushPose();
            p.translate(side*1.04,.1,end*.92);
            box(RIM,0,0,0,.32f,.28f,.22f);
            for(int i=0;i<2;i++){
                p.pushPose();
                p.translate(.13*i*side,-half*i,-end*span*i);
                p.mulPose(Axis.XP.rotation((float)Math.atan2(-end*span*(1-2*i),-half)));
                box(i==0?OXIDE:ENAMEL,0,.4f,0,.15f,.84f,.13f);
                p.popPose();
            }
            box(RIM,.07f*side,-half,-end*span,.36f,.20f,.21f);
            p.popPose();
        }
        p.pushPose();p.translate(1.26*side,-depth,0);
        RunningGear.bogie(p,mesh,side,lit,distance,detail);
        box(OXIDE,.60f*side,0,0,.108f,.19f,2.32f);
        box(ENAMEL,.66f*side,0,0,.04f,.11f,1.56f);
        box(r.arm().bolt()>.5f?SHROOMLIGHT:SEA_LANTERN,.69f*side,0,-.87f,.05f,.12f,.28f);
        p.popPose();
    }
    private void crown(RigMotion r,float rotation){
        // Nested square sleeves. Stroke never exceeds the combined overlap.
        float extension=r.reach()-1.04f;
        box(DARK,.73f,0,0,.98f,.39f,.59f);
        box(RIM,1.18f,0,0,.1f,.45f,.65f);
        box(ENAMEL,.79f+extension*.5f,0,0,.98f,.295f,.463f);
        box(RIM,1.22f+extension*.5f,0,0,.11f,.34f,.52f);
        box(STEEL,r.reach()-.33f,0,0,.89f,.193f,.29f);
        box(r.arm().bolt()>.4f?SHROOMLIGHT:SEA_LANTERN,.82f,.20f,0,.42f,.046f,.12f);
        p.pushPose();p.translate(r.reach(),0,0);
        box(OXIDE,0,0,0,.55f,.47f,.56f);
        box(RIM,0,-.22f,0,.44f,.12f,.45f);
        box(STEEL,0,.27f,0,.36f,.61f,.36f);
        box(RIM,0,.54f,0,.4f,.10f,.4f);
        float up=r.height()-.50f;
        box(ENAMEL,0,.29f+up*.5f,0,.26f,.66f,.26f);
        box(RIM,0,.59f+up*.5f,0,.30f,.09f,.30f);
        box(IRON_BLOCK,0,r.height()-.29f,0,.16f,.68f,.16f);
        p.translate(0,r.height(),0);
        p.mulPose(Axis.YP.rotationDegrees(rotation));
        box(DARK,0,0,0,.43f,.30f,.43f);
        box(RIM,0,.16f,0,.32f,.082f,.32f);
        box(SEA_LANTERN,0,.227f,0,.19f,.077f,.19f);
        for(int i=0;i<4;i++){
            p.pushPose();p.translate(.21,.03,0);
            box(RIM,0,0,0,.15f,.16f,.23f);
            p.mulPose(Axis.ZP.rotationDegrees(89*(1-r.fan())));
            p.mulPose(Axis.XP.rotationDegrees(11*r.fan()));
            box(STEEL,.30f,0,0,.62f,.102f,.115f);
            box(OXIDE,.72f,0,0,1.01f,.083f,.28f);
            box(ENAMEL,.98f,.009f,.04f,.77f,.086f,.24f);
            if(detail)box(RIM,1.22f,0,.036f,.085f,.12f,.28f);
            box(i==0?SHROOMLIGHT:SEA_LANTERN,1.38f,0,.042f,.065f,.10f,.203f);
            p.popPose();p.mulPose(Axis.YP.rotationDegrees(90));
        }
        p.popPose();
    }
}
