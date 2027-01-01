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
    float walking=1;
    Stride.Pad[] feet;
    RigRenderer(PoseStack p,MultiBufferSource out,int light,int overlay,boolean detail){
        this(p,out,light,overlay,detail,null);
    }
    private RigRenderer(PoseStack p,MultiBufferSource out,int light,int overlay,boolean detail,MachineView view){
        this.p=p;
        this.detail=detail;
        lit=light;
        mesh=new RigMesh(out,overlay,view);
        arm=new Outrigger(p,out,light,overlay,detail);
    }
    static final class Travel {
        private final MachineView view=new MachineView();
        private final Shaft fan=new Shaft();
        float angle(){return fan.angle();}
        Stride.Pad[] pads(int index){return index>=0&&index<pads.length?pads[index]:null;}
        private double last=Double.NaN,run,turn;
        private RigPlan fitted=RigPlan.AUTO;
        private float[] springs=new float[0];
        private Stride.Pad[][] pads=new Stride.Pad[0][];
        void draw(Drive d,Ship ship,double now,double speed,double load,RigMotion r,float spin,float roll,
                  PoseStack pose,MultiBufferSource out,int lit,int overlay,boolean near){
            double dt=Double.isFinite(last)?Math.max(0,Math.min(3,now-last))/20:0;
            float settle=d.shift!=null&&d.shift.groundFlight()||!fitted.equals(d.rig)?40:(float)(dt*20);
            if(!fitted.equals(d.rig)){
                fitted=d.rig;
                springs=new float[fitted.mounts().size()];
                pads=new Stride.Pad[springs.length][];
            }
            last=now;
            if(d.shift==null&&d.form()==Hull.Mode.LAND){
                run+=speed*dt;
                turn+=ship.getAngularVelocity().y()*dt;
            }
            float rotation=fan.advance(now,r.clutch()*(2.35+Math.abs(load)*.38));
            view.update(pose);
            var renderer=new RigRenderer(pose,out,lit,overlay,near,view);
            renderer.walking=Math.min(1,(float)(Math.abs(speed)*2+Math.abs(ship.getAngularVelocity().y())*3));
            for(int i=0;i<fitted.mounts().size();i++){
                var m=fitted.mounts().get(i);
                var pos=d.getBlockPos().offset(m.root());
                var socket=d.getLevel().getBlockState(pos);
                if(!m.matches(socket))continue;
                boolean wheel=m.kind()==RigPlan.Kind.ARM;
                double x=m.root().getX()+(wheel?2.56:1.26)*m.side();
                float drop=0;
                if(m.kind()==RigPlan.Kind.WALK){
                    if(pads[i]==null)pads[i]=new Stride.Pad[]{new Stride.Pad(),new Stride.Pad()};
                    renderer.feet=pads[i];
                    x=m.root().getX()+Stride.REACH*m.side();
                    if(r.stowed()<1)for(int j=0;j<2;j++){
                        double z=m.root().getZ()+(j==0?-.68:.68);
                        float outer=RunningGear.gap(d.getLevel(),ship,d.getBlockPos(),x,z);
                        float inner=outer>.34f?RunningGear.gap(d.getLevel(),ship,d.getBlockPos(),x-Stride.INSET*m.side(),z):outer;
                        pads[i][j].plant(outer,inner,settle);
                    }
                }else if(!m.kind().elevated()&&m.kind()!=RigPlan.Kind.FOIL&&r.stowed()<1){
                    drop=RunningGear.strut(springs,i,d.getLevel(),ship,d.getBlockPos(),x,m.root().getZ(),settle);
                    if(wheel)drop*=1-Shift.cam(r.arm().shoulder(),-35,0);
                    else drop=Math.min(.34f,drop); // respect both .8-block links
                }
                // Suspension and stride history must advance even behind the camera.
                if(!view.visible(m))continue;
                // Axles on the outside of a turn cover more ground. Keep the
                // extra phase through folding, even with the road wheels idle.
                float bias=wheel?(float)(Math.toDegrees(-turn*x/.73)%360):0;
                renderer.draw(m,r,spin+bias,roll+bias,rotation,run+turn*x,drop,
                    socket.hasProperty(Interior.LIGHT)?socket.getValue(Interior.LIGHT):0);
            }
        }
    }
    void draw(RigPlan.Mount mount,RigMotion r,float spin,float roll,float fan,double distance){
        draw(mount,r,spin,roll,fan,distance,0,2);
    }
    void draw(RigPlan.Mount mount,RigMotion r,float spin,float roll,float fan,double distance,float drop,int light){
        var pos=mount.root();
        p.pushPose();
        p.translate(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
        switch(mount.kind()){
            case ARM -> arm.side(mount.side(),Track.foot(r.arm(),drop*(1-r.stowed())),spin,roll);
            case BELT -> track(mount.side(),r,distance,drop);
            case DUCT,FOIL,WALK -> {
                p.mulPose(Axis.YP.rotationDegrees(270-mount.face().toYRot()));
                var tools=new CoastalGear(p,mesh,lit,detail);
                switch(mount.kind()){
                    case DUCT -> tools.duct(r,fan*mount.side());
                    case FOIL -> tools.foil(r.linked(mount.link()));
                    case WALK -> tools.stride(r,mount.side(),distance,feet,walking);
                }
            }
            case FAN -> {
                p.mulPose(Axis.YP.rotationDegrees(270-mount.face().toYRot()));
                crown(r,fan*mount.side(),light,mount.telescopic());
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
    private void spar(RigMotion r){
        // Each next section fits under the previous cuff, even at full stroke.
        for(int i=0;i<3;i++){
            float x=i*r.boom()/3f;
            float chord=1.01f-.14f*i;
            box(i==1?DARK:ENAMEL,.86f+x,0,0,.97f,.52f-.045f*i,chord);
            box(RIM,1.30f+x,0,0,.084f,.55f-.045f*i,chord+.045f);
            for(int side:new int[]{-1,1})
                box(STEEL,.9f+x,.064f,side*chord*.5f,.77f,.145f,.053f);
        }
    }
    private void crown(RigMotion r,float rotation,int light,boolean telescopic){
        p.pushPose();
        if(telescopic){
            spar(r);
            p.translate(r.boom(),0,0);
        }
        // Nested square sleeves. Stroke never exceeds the combined overlap.
        float extension=r.reach()-1.04f;
        box(DARK,.73f,0,0,.98f,.39f,.59f);
        box(RIM,1.18f,0,0,.1f,.45f,.65f);
        box(ENAMEL,.79f+extension*.5f,0,0,.98f,.295f,.463f);
        box(RIM,1.22f+extension*.5f,0,0,.11f,.34f,.52f);
        box(STEEL,r.reach()-.33f,0,0,.89f,.193f,.29f);
        box(r.fan()>.6f?SEA_LANTERN:light>0?SHROOMLIGHT:STEEL,.82f,.20f,0,.42f,.046f,.12f);
        if(detail)for(int s=-1;s<=1;s+=2){
            box(STEEL,.79f,-.041f,s*.301f,.56f,.106f,.076f);
            box(RIM,.64f,-.041f,s*.305f,.068f,.198f,.10f);
            box(IRON_BLOCK,.8f+extension*.49f,-.14f,s*.205f,.89f,.07f,.07f);
        }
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
        // Within the stowed 1 × 1 column, the elbow bows out and the
        // tip curves back in. Both spans become one pitched blade in flight.
        float open=r.fan();
        box(open>.8f?SEA_LANTERN:RIM,0,.227f,0,.19f,.077f,.19f);
        for(int i=0;i<4;i++){
            p.pushPose();
            p.translate(.2,.05,0);
            box(RIM,0,0,0,.153f,.184f,.275f);
            if(detail)box(STEEL,0,0,0,.083f,.088f,.301f);
            p.mulPose(Axis.ZP.rotationDegrees(RigMotion.rootAngle(open)));
            p.mulPose(Axis.XP.rotationDegrees(11*open));
            box(STEEL,.23f,0,0,.46f,.096f,.175f);
            box(DARK,.378f,0,0,.439f,.093f,.316f);
            inlay(light,open,.387f,.33f,.23f,false);
            p.translate(.58,0,0);
            box(RIM,0,0,0,.084f,.122f,.347f);
            p.mulPose(Axis.ZP.rotationDegrees(RigMotion.elbowAngle(open)));
            if(telescopic){
                for(int j=0;j<3;j++){
                    float chord=.475f-.04f*j;
                    box(j==1?DARK:OXIDE,.355f,0,0,.73f,.145f-.016f*j,chord);
                    box(ENAMEL,.366f,.063f-.007f*j,-.05f,.68f,.038f,chord-.11f);
                    box(RIM,.69f,0,0,.054f,.158f-.015f*j,chord+.017f);
                    p.translate(r.spar(),0,0);
                }
            }
            box(OXIDE,.351f,0,0,.718f,.092f,.351f);
            box(ENAMEL,.386f,.036f,.026f,.664f,.061f,.261f);
            inlay(light,open,.343f,.567f,.26f,true);
            box(DARK,.732f,0,0,.185f,.105f,.253f);
            box(RIM,.708f,0,0,.082f,.137f,.309f);
            box(open>.7f?SEA_LANTERN:light>0?SHROOMLIGHT:STEEL,.806f,-.009f,0,.088f,.115f,.18f);
            if(detail){
                box(RIM,.335f,-.062f,0,.035f,.026f,.26f);
                box(RIM,.335f,-.063f,0,.083f,.034f,.095f);
                box(RIM,.351f,.066f,-.12f,.674f,.025f,.035f);
            }
            p.popPose();
            p.mulPose(Axis.YP.rotationDegrees(90));
        }
        p.popPose();
        p.popPose();
    }
    private void inlay(int light,float open,float x,float length,float width,boolean longSpan){
        // The glow travels with each leaf. Only the real socket and linked
        // lamps emit world light, with no moving light blocks or chunk writes.
        Block pane=open>.52f?DARK:light==2?OCHRE_FROGLIGHT:light==1&&longSpan?SHROOMLIGHT:STEEL;
        int brightness=pane==OCHRE_FROGLIGHT?LightTexture.FULL_BRIGHT:
            pane==SHROOMLIGHT?LightTexture.pack(10,8):lit;
        mesh.box(p.last(),pane,brightness,x,-.048f,0,length,.023f,width);
        if(detail)for(int i=-1;i<=1;i+=2)box(RIM,x,-.049f,i*width*.5f,length+.04f,.032f,.027f);
    }
}
