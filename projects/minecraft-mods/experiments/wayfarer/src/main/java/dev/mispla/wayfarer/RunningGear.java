package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import static dev.mispla.wayfarer.Track.*;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.Ship;

/** Visual suspension only. Contact never changes the hull, collision boxes or navigation. */
final class RunningGear {
    private static final Block TYRE=POLISHED_BLACKSTONE, RIM=DARK_PRISMARINE, EDGE=EXPOSED_CUT_COPPER;
    private final double[] distance=new double[2];
    private final float[] travel=new float[6];
    private double last=Double.NaN;

    static float strut(float[] travel,int i,Level level,Ship ship,BlockPos keel,double x,double z,float dt){
        float gap=gap(level,ship,keel,x,z);
        float target=Float.isFinite(gap)?Mth.clamp(gap,-.31f,.87f):0;
        return travel[i]=Mth.lerp(1-(float)Math.exp(-dt*1.25),travel[i],target);
    }

    // Sample in the same interpolated frame as the cabin, not the most recent
    // simulation packet. Zero is the nominal extension on a level road.
    static float gap(Level level,Ship ship,BlockPos keel,double x,double z){
        var frame=ship instanceof ClientShip client?client.getRenderTransform():ship.getTransform();
        var center=frame.getShipToWorld().transformPosition(new Vector3d(keel.getX()+.5+x,keel.getY()+.5,keel.getZ()+.5+z));
        var pos=BlockPos.containing(center.x,center.y-.4,center.z).mutable();
        if(level.hasChunkAt(pos))for(int step=0;step<4;step++,pos.move(0,-1,0)){
            var shape=level.getBlockState(pos).getCollisionShape(level,pos);
            if(shape.isEmpty())continue;
            double top=pos.getY()+shape.max(net.minecraft.core.Direction.Axis.Y);
            return (float)(center.y-top-Approach.GROUND);
        }
        return Float.POSITIVE_INFINITY;
    }
    void render(Drive d,Ship ship,double now,double velocity,float progress,Shift.Rig rig,
                float spin,float roll,PoseStack p,MultiBufferSource out,int light,int overlay,boolean detail){
        float dt=Double.isFinite(last)?Mth.clamp((float)(now-last),0,3):0;
        float settle=Double.isFinite(last)?dt:40;
        last=now;
        float retract=d.shift==null?(d.form()==Hull.Mode.LAND?0:1):stow(d.shift,progress);
        var unit=new Outrigger(p,out,light,overlay,detail);
        var mesh=new RigMesh(out,overlay);
        boolean local=Cockpit.ticks>0&&d.getBlockPos().equals(Cockpit.keel);
        boolean brake=local && Cockpit.log.loss()>.12f;
        boolean back=velocity<-.12;
        p.pushPose();p.translate(.5,.5,.5);
        for(int side=-1;side<=1;side+=2){
            int index=side<0?0:1;
            float drop=0;
            if(retract<1){
                double v=Track.speed(velocity,ship.getAngularVelocity().y(),2.89*side);
                if(d.shift==null)distance[index]+=dt*v/20;
                for(int axle=0;axle<2;axle++){
                    int z=axle==0?-4:4;
                    float offset=strut(travel,2*index+axle,d.getLevel(),ship,d.getBlockPos(),2.89*side,z,settle);
                    // Each shoe remains rigid. Raise the bogie into its well and slide it behind the skirt.
                    p.pushPose();
                    float depth=(1.64f-FOOT+offset)*(1-retract)+.19f*retract;
                    p.translate(side*(2.89-1.77*Shift.cam(retract,.1f,.96f)),0,z);
                    suspension(p,mesh,side,light,depth,detail);
                    p.translate(0,-depth,0);
                    bogie(p,mesh,side,light,distance[index],detail);
                    p.popPose();
                }
                drop=strut(travel,4+index,d.getLevel(),ship,d.getBlockPos(),side*3.86,7.73,settle)*(1-retract);
            }
            p.pushPose();p.translate(2*side,0,7.73);
            unit.draw(foot(rig,drop),spin,roll,side);
            p.popPose();
            // A high stop lamp is readable even with the wings out. Reverse is white.
            if(d.getLevel().getBlockState(d.getBlockPos().offset(2*side,1,6)).is(SHROOMLIGHT)){
                mesh.box(p.last(),TYRE,light,side*2,1,6.535f,.91f,.58f,.12f);
                mesh.box(p.last(),brake?RED_CONCRETE:RED_TERRACOTTA,brake?LightTexture.FULL_BRIGHT:light,
                    side*2,1.112f,6.615f,.77f,.236f,.056f);
                mesh.box(p.last(),back?SEA_LANTERN:GRAY_TERRACOTTA,back?LightTexture.FULL_BRIGHT:light,
                    side*2,.866f,6.615f,.77f,.112f,.056f);
            }
        }
        p.popPose();
    }
    // Two hinged arms swing in opposite directions. Their ends stay on the
    // chassis and axle pins even as the eye-to-eye distance changes.
    private static void suspension(PoseStack p,RigMesh m,int side,int lit,float depth,boolean detail){
        m.box(p.last(),RIM,lit,0,-.386f,0,1.26f,.294f,2.95f);
        m.box(p.last(),EDGE,lit,side*.65f,-.443f,0,.064f,.107f,2.9f);
        m.box(p.last(),TYRE,lit,0,-.522f,0,1.31f,.081f,3.02f);
        float half=(depth-.26f)*.5f;
        float span=Track.linkSpan(half);
        for(int i=-1;i<=1;i+=2){
            if(detail){
                m.box(p.last(),DARK_PRISMARINE,lit,side*.621f,-.085f,.73f*i,.066f,.47f,.145f);
                m.box(p.last(),CUT_COPPER,lit,side*.67f,-.11f,.73f*i,.078f,.139f,.176f);
                if(i>0)m.box(p.last(),SEA_LANTERN,LightTexture.FULL_BRIGHT,side*.64f,-.12f,0,.07f,.096f,.6f);
            }
            p.pushPose();
            p.translate(.26*side,-.26,1.02*i);
            for(int end=-1;end<=1;end+=2){
                p.pushPose();
                p.translate(0,-half*(1+end),0);
                p.mulPose(Axis.XP.rotation((float)Math.atan2(-span*i,half*end)));
                m.box(p.last(),end<0?POLISHED_DEEPSLATE:IRON_BLOCK,lit,0,.45f,0,.44f,.90f,.18f);
                p.popPose();
            }
            m.box(p.last(),EDGE,lit,0,-half,-span*i,.53f,.26f,.26f);
            m.box(p.last(),TYRE,lit,side*.272f,-half,-span*i,.068f,.143f,.143f);
            p.popPose();
        }
    }
    static void bogie(PoseStack p,RigMesh m,int side,int lit,double run,boolean near){
        m.box(p.last(),TYRE,lit,0,.02f,0,.84f,.58f,2.39f);
        int links=near?LINKS:LINKS/2;
        for(int i=0;i<links;i++){
            var shoe=Track.at(run+LOOP*i/links);
            p.pushPose();
            p.translate(0,shoe.y(),shoe.z());
            p.mulPose(Axis.XP.rotation(-shoe.radians()));
            m.box(p.last(),TYRE,lit,0,0,0,1.16f,.13f,near?.224f:.453f);
            if(near){
                m.box(p.last(),POLISHED_DEEPSLATE,lit,0,-.061f,0,1.19f,.04f,.105f);
                m.box(p.last(),i%7==0?EDGE:RIM,lit,.593f*side,0,0,.048f,.095f,.168f);
            }
            p.popPose();
        }
        for(int i=-1;i<=1;i++){
            p.pushPose();
            p.translate(.488*side,0,i*HALF);
            p.mulPose(Axis.XP.rotation((float)(-run/.354)));
            for(int j=0;j<8;j++){
                m.box(p.last(),RIM,lit,0,.292f,0,.19f,.124f,.244f);
                if(near && j%2==0)m.box(p.last(),j==0?CUT_COPPER:SMOOTH_QUARTZ,lit,
                    .087f*side,.173f,0,.08f,.264f,.076f);
                p.mulPose(Axis.XP.rotationDegrees(45));
            }
            m.box(p.last(),EDGE,lit,.074f*side,0,0,.18f,.25f,.25f);
            m.box(p.last(),IRON_BLOCK,lit,.163f*side,0,0,.066f,.121f,.121f);
            p.popPose();
        }
    }
}
