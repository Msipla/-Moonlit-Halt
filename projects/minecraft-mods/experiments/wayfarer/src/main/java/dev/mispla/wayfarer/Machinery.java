package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

final class Machinery extends AbstractTickableSoundInstance {
    private static Machinery engine;
    private static boolean engaged;
    private static int lastMode=-1;
    private Machinery(){
        super(Wayfarer.ENGINE,SoundSource.BLOCKS,RandomSource.create());
        looping=true;
        relative=true;
        attenuation=Attenuation.NONE;
        volume=.01f;
    }
    public void tick(){
        if(Cockpit.ticks<=0){stop();return;}
        float speed=Math.min(1,Cockpit.speed/7);
        float gain=Cockpit.running?.18f+.32f*speed:0;
        volume=Mth.lerp(.13f,volume,gain*(Cockpit.mode==3?.68f:1));
        pitch=Mth.lerp(.1f,pitch,.72f+.52f*speed+(Cockpit.mode==2?.13f:0));
        if(!Cockpit.running && volume<.008f)stop();
    }
    static void update(Minecraft mc){
        if(mc.level==null || mc.player==null){engaged=false;lastMode=-1;engine=null;return;}
        if(mc.isPaused())return;
        if(Cockpit.ticks>0){
            var sounds=mc.getSoundManager();
            if(engaged!=Cockpit.running || (lastMode!=-1 && lastMode!=Cockpit.mode)){
                boolean start=Cockpit.running || lastMode!=Cockpit.mode;
                mc.player.playSound(start?Wayfarer.CLUTCH:Wayfarer.BRAKE,.52f,1f);
            }
            if(Cockpit.running && (engine==null || engine.isStopped() || !sounds.isActive(engine))){
                engine=new Machinery();sounds.play(engine);
            }
            engaged=Cockpit.running;
            lastMode=Cockpit.mode;
        }
        if(mc.level.getGameTime()%2!=0)return;
        var world=mc.level;
        var random=world.random;
        for(var d:Waterline.visible){
            if(d.isRemoved() || d.getLevel()!=world)continue;
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(world,d.getBlockPos());
            if(ship==null)continue;
            var center=ship.getTransform().getPositionInWorld();
            var box=ship.getShipAABB();
            double speed=ship.getVelocity().length();
            if(box==null || speed<.35 || mc.player.distanceToSqr(center.x(),center.y(),center.z())>96*96)continue;
            var tr=ship.getShipToWorld();
            var aft=tr.transformDirection(new Vector3d(0,0,1));
            boolean reverse=aft.dot(ship.getVelocity())>0;
            for(int s:new int[]{-1,1}){
                double x=s<0?box.minX()+.5:box.maxX()-.5;
                double z=reverse?box.minZ():box.maxZ();
                var pt=tr.transformPosition(new Vector3d(x,d.getBlockPos().getY()+.5,z));
                var pos=BlockPos.containing(pt.x,pt.y-1,pt.z);
                if(!world.hasChunkAt(pos))continue;
                boolean wet=world.getFluidState(pos).is(FluidTags.WATER);
                boolean submerged=wet && world.getFluidState(pos.above(2)).is(FluidTags.WATER);
                for(int i=0;i<Math.min(6,1+speed);i++){
                    double dx=(random.nextDouble()-.5)*1.2,dz=(random.nextDouble()-.5)*1.2;
                    double spread=s*(.04+random.nextDouble()*.13);
                    double vx=aft.z*spread,vz=-aft.x*spread;
                    if(submerged)world.addParticle(ParticleTypes.BUBBLE,pt.x+dx,pt.y-1,pt.z+dz,vx,.01,vz);
                    else if(wet){
                        double y=pos.getY()+1.05;
                        if(world.getFluidState(pos.above()).is(FluidTags.WATER))y++;
                        world.addParticle(i%2==0?ParticleTypes.SPLASH:ParticleTypes.BUBBLE_POP,pt.x+dx,y,pt.z+dz,vx,.07,vz);
                        if(i==0)world.addParticle(ParticleTypes.CLOUD,pt.x,y,pt.z,vx,.006,vz);
                    }else if(i==0 && speed>3) {
                        world.addParticle(ParticleTypes.POOF,pt.x+dx,pt.y-.4,pt.z+dz,vx*.22,-.01,vz*.22);
                    }
                }
            }
        }
    }
}
