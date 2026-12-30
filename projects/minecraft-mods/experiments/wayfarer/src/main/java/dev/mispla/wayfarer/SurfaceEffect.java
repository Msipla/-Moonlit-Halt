package dev.mispla.wayfarer;

import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;
import static dev.mispla.wayfarer.Hull.Mode;

/** Short-lived water contact sampled in world space. Shares the existing wake
 * budget. A mode change on land never produces water or sets a wet timer. */
final class SurfaceEffect {
    private static final WeakHashMap<Drive,SurfaceEffect> spray=new WeakHashMap<>();
    private final long[] wetUntil;
    private long contact,until,nextWave;
    private final RigPlan layout;
    private SurfaceEffect(RigPlan layout){
        this.layout=layout;
        wetUntil=new long[layout.mounts().size()];
    }

    static int update(ClientLevel w,Drive d,Ship ship,int budget){
        var leg=d.approach;
        boolean skim=leg!=null&&!leg.land()&&d.form()==Mode.AIR;
        var burst=spray.get(d);
        long now=w.getGameTime();
        if(!skim&&(d.shift==null||!d.rig.manual())){
            if(burst==null)return 0;
            if(now>burst.until){spray.remove(d);return 0;}
        }
        if(burst==null||!burst.layout.equals(d.rig)){
            burst=new SurfaceEffect(d.rig);spray.put(d,burst);
        }
        int used=skim?burst.ripples(w,d,ship,Math.min(18,budget)):0;
        if(used<budget&&d.rig.manual())used+=burst.drips(w,d,ship,Math.min(6,budget-used));
        return used;
    }
    private int ripples(ClientLevel w,Drive d,Ship ship,int limit){
        var k=d.getBlockPos();
        var tr=ship.getShipToWorld();
        var c=tr.transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
        var leg=d.approach;
        double surface=Math.rint(leg.goal()-Approach.FLOAT-(leg.lift(d.form())?Approach.RISE:0));
        double height=c.y-surface;
        if(height>4.5||height<0)return 0;
        long now=w.getGameTime();
        boolean landing=!leg.lift(d.form())&&height<.93;
        boolean impact=landing&&now>=contact;
        int used=0;
        var box=ship.getShipAABB();
        if(box==null)return 0;
        var sample=new Vector3d();
        for(int i=0;i<limit;i++){
            double a=(i+now*.23)*Math.PI*2/limit;
            double x=Math.cos(a),z=Math.sin(a);
            double radius=.36+w.random.nextDouble()*.37;
            sample.set((box.minX()+box.maxX())*.5+x*(box.maxX()-box.minX())*radius,k.getY(),
                (box.minZ()+box.maxZ())*.5+z*(box.maxZ()-box.minZ())*radius);
            tr.transformPosition(sample);
            var cell=BlockPos.containing(sample.x,surface-.1,sample.z);
            if(!w.hasChunkAt(cell)||!w.getFluidState(cell).is(FluidTags.WATER)||!w.isEmptyBlock(cell.above()))continue;
            if(landing&&now>=contact){
                contact=now+40;
                w.playLocalSound(c.x,surface,c.z,SoundEvents.GENERIC_SPLASH,SoundSource.BLOCKS,.38f,.76f,false);
            }
            double speed=.04+.018*(4.5-height);
            w.addParticle(i%3==0?ParticleTypes.BUBBLE_POP:ParticleTypes.SPLASH,sample.x,surface+.018,sample.z,
                x*speed,landing?.12+.08*w.random.nextFloat():.025,z*speed);
            used++;
        }
        if(used>0&&(impact||now>=nextWave)){
            Wash.kick(ship,now,surface,impact?1:.6f-.07f*(float)height);
            nextWave=now+14;
        }
        return used;
    }
    private int drips(ClientLevel w,Drive d,Ship ship,int limit){
        long now=w.getGameTime();
        var r=d.shift==null?Shift.Rig.locked(d.form()):Shift.Rig.sample(d.shift,d.shift.position(now));
        float pitch=r.pitch()*Mth.DEG_TO_RAD;
        double bottom=r.rise()+.585*Mth.sin(pitch)-.68*Mth.cos(pitch)-.1;
        var v=new Vector3d();
        int used=0;
        for(int i=0;i<layout.mounts().size()&&used<limit;i++){
            var m=layout.mounts().get(i);
            if(m.kind()!=RigPlan.Kind.ARM)continue;
            var pos=d.getBlockPos().offset(m.root());
            if(!w.hasChunkAt(pos)||!m.matches(w.getBlockState(pos)))continue;
            v.set(pos.getX()+.5+m.side()*(.70+r.reach()),pos.getY()+.5+bottom,pos.getZ()+.5+.585*Mth.cos(pitch));
            ship.getShipToWorld().transformPosition(v);
            var water=BlockPos.containing(v.x,v.y,v.z);
            if(!w.hasChunkAt(water))continue;
            if(w.getFluidState(water).is(FluidTags.WATER)){
                if(d.shift!=null&&d.shift.to()==Mode.AIR&&!d.shift.returning())
                    until=wetUntil[i]=now+39;
            }else if(wetUntil[i]>now&&w.isEmptyBlock(water)&&w.random.nextInt(40)<wetUntil[i]-now){
                w.addParticle(ParticleTypes.FALLING_WATER,v.x+w.random.nextDouble()*.52-.26,v.y,v.z,0,0,0);
                used++;
            }
        }
        return used;
    }
}
