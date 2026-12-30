package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.primitives.AABBd;
import org.valkyrienskies.core.api.ships.ServerShip;
import static dev.mispla.wayfarer.Hull.Mode;

/** A vertical leg with the current gear still locked. Only the client gets
 * this tag. Loading a save always parks in the last physically locked form. */
record Approach(Mode target, double goal, long start) {
    static final int RANGE=32;
    static final double FLOAT=.42, GROUND=1.64, RISE=3;
    boolean lift(Mode current){return target==Mode.AIR && current==Mode.AIR;}
    boolean land(){return target==Mode.LAND;}
    String label(Mode current,double y){
        if(lift(current))return "离水爬升";
        if(land()&&current==Mode.LAND)return "支架复位";
        if(current==Mode.DIVE)return "上浮交接";
        if(land()&&current==Mode.SEA)return "浅滩落轮";
        if(!land()&&current==Mode.LAND)return "缓降入水";
        return land()?"缓降着陆":y-goal>2?"旋翼托降":"接水减速";
    }
    void write(CompoundTag tag){
        tag.putString("Approach",target.name());
        tag.putDouble("BerthY",goal);
        tag.putLong("BerthTick",start);
    }
    static Approach read(CompoundTag tag){
        if(tag.contains("BerthY",6)&&Double.isFinite(tag.getDouble("BerthY")))
            for(var m:Mode.values())if(m.name().equals(tag.getString("Approach")))
                return new Approach(m,tag.getDouble("BerthY"),tag.getLong("BerthTick"));
        return null;
    }
    // Lead the existing height servo by at most 1.44 m. Brake on measured
    // distance rather than a timer so a slow or very large ship cannot fold early.
    double command(double y){
        double error=goal-y;
        double limit=Mth.clamp(Math.sqrt(Math.abs(error)*.49),.22,1.44);
        return y+Mth.clamp(error,-limit,limit);
    }
    boolean settled(double y,double speed){
        return Math.abs(goal-y)<.04 && speed<.095;
    }
    // Include the next three ticks plus braking distance. No distant
    // chunk loads, and no claim that the whole column is clear.
    static double depthMargin(double verticalSpeed){
        return Mth.clamp(.48-.46*verticalSpeed,.48,2.8);
    }
    static boolean deep(ServerLevel w,double x,double z,double surface){
        var bed=BlockPos.containing(x,surface-2,z);
        return w.hasChunkAt(bed) && w.getFluidState(bed).is(FluidTags.WATER)
            && w.getFluidState(bed.above()).is(FluidTags.WATER);
    }
    // Check the whole vertical shaft once. While moving, check the next
    // three metres plus the working equipment. No chunk tickets or excavation.
    Clearance blocked(Drive d,ServerLevel w,ServerShip ship,double y,boolean initial){
        var box=ship.getShipAABB();
        if(box==null||box.maxX()<=box.minX()||box.maxY()<=box.minY()||box.maxZ()<=box.minZ())
            return new Clearance(target,Clearance.Kind.UNLOADED,BlockPos.ZERO,Clearance.world(ship.getShipToWorld(),d.getBlockPos()),
                net.minecraft.network.chat.Component.literal("船体范围未就绪"));
        double dy=initial?goal-y:Mth.clamp(goal-y,-3,3);
        var b=new AABBd(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ());
        b.transform(ship.getShipToWorld());
        if(Math.abs(dy)>.04){
            double edge=dy>0?b.maxY:b.minY;
            var area=new AABB(b.minX+.015,edge,b.minZ+.015,b.maxX-.015,edge+dy,b.maxZ-.015);
            var hit=Hull.obstacle(w,ship,area,target,BlockPos.ZERO,BlockPos.containing(area.getCenter()));
            if(hit!=null)return hit;
        }
        // During a moving shift verify the sockets as well. One swept volume
        // covers both the current equipment and its remaining vertical travel.
        if(d.shift!=null)return d.rig.check(w,ship,d.getBlockPos(),d.form(),target,dy);
        return d.rig.sweep(w,ship,d.getBlockPos(),d.form(),target,dy);
    }
}
