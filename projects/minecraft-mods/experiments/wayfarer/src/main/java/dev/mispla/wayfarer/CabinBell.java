package dev.mispla.wayfarer;

import java.util.HashSet;
import java.util.Set;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import static net.minecraft.world.level.block.Blocks.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** One damped pendulum and one acoustic voice per occupied cabin, irrespective
 * of the number of light fittings. No time or sound advances in the renderer. */
final class CabinBell {
    private static final Set<BlockPos> exposed=new HashSet<>();
    private static final CabinSway sway=new CabinSway();
    private static Drive aboard;
    private static float angle,last,velocity,wind,oldWind,heave;
    private static boolean wet;
    private static int quiet;

    static void reset(){
        aboard=null;exposed.clear();sway.reset();
        angle=last=velocity=wind=oldWind=heave=0;
        wet=false;quiet=0;
    }
    static void tick(Minecraft mc,Drive d){
        if(d!=aboard){reset();aboard=d;}
        if(d==null)return;
        var w=mc.level;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
        if(ship==null)sway.reset();
        else{
            var transform=ship.getTransform();
            sway.sample(ship.getVelocity(),ship.getAngularVelocity().y(),
                transform.getShipToWorldRotation(),transform.getPositionInShip());
        }
        long now=w.getGameTime();
        var leg=d.approach;
        boolean entry=leg!=null&&d.form()==Hull.Mode.AIR&&!leg.land()&&!leg.lift(d.form());
        boolean contact=entry&&Cockpit.height-leg.goal()<.46;
        boolean strike=contact&&!wet;
        wet=contact;
        float lift=Cockpit.log.lift();
        float kick=Mth.clamp((lift-heave)*1.15f,-2,2);
        heave=lift;
        last=angle;
        velocity=velocity*.89f-angle*.091f+kick+(strike?4.9f:0);
        angle=Mth.clamp(angle+velocity,-22,22);
        var shift=d.shift;
        boolean flight=d.form()==Hull.Mode.AIR||shift!=null&&shift.to()==Hull.Mode.AIR;
        float turn=!flight?0:shift==null?1:RigMotion.sample(d.form(),shift,shift.position(now)).clutch();
        if(quiet>0)quiet--;
        oldWind=wind;
        if(turn==0)exposed.clear();
        else if(now%5==0||strike){
            exposed.clear();
            for(var m:d.rig.mounts()){
                if(m.kind()!=RigPlan.Kind.FAN)continue;
                var at=d.getBlockPos().offset(m.root());
                if(!w.hasChunkAt(at)||!m.matches(w.getBlockState(at)))continue;
                LanternLine.trace(at,m.face(),p->w.hasChunkAt(p)?w.getBlockState(p):null,true,p->{
                    var lamp=w.getBlockState(p);
                    if(lamp.is(Furnishing.PENDANT.block())&&lamp.getValue(Interior.LIGHT)>0)exposed.add(p);
                });
            }
        }
        float force=exposed.isEmpty()?0:turn*(.54f+.46f*Cockpit.log.effort());
        wind=Mth.lerp(.26f,wind,force);
        // A single note on the first gust or the change in load at the surface.
        // A steady rotor does not ding on every pass.
        if(!exposed.isEmpty()&&quiet==0&&(strike||oldWind<.31f&&wind>=.31f)){
            w.playLocalSound(mc.player.getX(),mc.player.getEyeY(),mc.player.getZ(),
                Wayfarer.CHIME,SoundSource.BLOCKS,strike?.185f:.115f,strike?.91f:1.11f,false);
            quiet=45;
        }
    }

    static void draw(Furniture.Pivot lamp,float dt,PoseStack p,MultiBufferSource out,int light,int overlay){
        draw(lamp.getLevel().getGameTime(),lamp.getBlockPos(),lamp.tap,aboard!=null&&HelmRenderer.linked(lamp),
            0,0,dt,p,out,light,overlay);
    }

    static void draw(long now,BlockPos mount,long tap,boolean here,float swingX,float swingZ,float dt,
                     PoseStack p,MultiBufferSource out,int light,int overlay){
        float tilt=here?Mth.lerp(dt,last,angle):0;
        if(here){
            double x=mount.getX()+.5,z=mount.getZ()+.5;
            swingX+=sway.pitch(x,z,dt);
            swingZ+=sway.roll(x,z,dt);
        }
        float elapsed=now-tap+dt;
        if(elapsed>=0&&elapsed<28){
            float fall=1-elapsed/28;
            tilt+=23*fall*fall*Mth.sin(elapsed*.75f);
        }
        long phase=Math.floorMod(now,2400);
        float beat=(float)((phase+dt)*Math.PI/12+mount.getX()%17);
        float gust=here&&exposed.contains(mount)?Mth.lerp(dt,oldWind,wind):0;
        var mesh=new RigMesh(out,overlay);
        p.pushPose();
        p.translate(.5,5.07/16,.5);
        p.mulPose(Axis.XP.rotationDegrees(Mth.clamp(swingX+tilt+gust*(9+12*Mth.sin(beat)),-42,42)));
        p.mulPose(Axis.ZP.rotationDegrees(Mth.clamp(swingZ+tilt*.45f+gust*(14+12*Mth.cos(beat)),-42,42)));
        mesh.box(p.last(),EXPOSED_CUT_COPPER,light,0,-.023f,0,.255f,.049f,.255f);
        for(int i=0;i<4;i++){
            p.mulPose(Axis.YP.rotationDegrees(90));
            mesh.box(p.last(),i%2==0?CUT_COPPER:OXIDIZED_CUT_COPPER,light,.095f,-.113f,0,.04f,.16f+i*.017f,.04f);
        }
        p.mulPose(Axis.ZP.rotationDegrees(-swingZ*.47f-tilt*.7f+gust*16*Mth.sin(beat)));
        mesh.box(p.last(),DARK_PRISMARINE,light,0,-.139f,0,.026f,.232f,.026f);
        mesh.box(p.last(),GOLD_BLOCK,light,0,-.175f,0,.068f,.061f,.068f);
        mesh.box(p.last(),WARPED_PLANKS,light,0,-.26f,0,.095f,.074f,.035f);
        p.popPose();
    }
}
