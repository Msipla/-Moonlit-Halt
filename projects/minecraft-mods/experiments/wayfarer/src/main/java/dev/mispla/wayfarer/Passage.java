package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;

// Chart fixes track the horizontal centre of mass. Only moorings persist across sessions.
final class Passage {
    static final int SLOTS=4;
    private static final double ARRIVAL_RADIUS=.85;
    final BlockPos[] log=new BlockPos[SLOTS];
    BlockPos target;
    boolean astern;
    private int stalled;
    private double best;
    private long start;
    double distance,bearing;
    String warning="";
    int warningTime;

    void write(CompoundTag tag) {
        for(int i=0;i<SLOTS;i++)if(log[i]!=null)tag.putLong("Mooring"+i,log[i].asLong());
    }
    void read(CompoundTag tag) {
        for(int i=0;i<SLOTS;i++)log[i]=tag.contains("Mooring"+i)?BlockPos.of(tag.getLong("Mooring"+i)):null;
    }
    void sync(FriendlyByteBuf buf,Ship ship,long now){
        var pt=ship.getTransform().getPositionInWorld();
        buf.writeDouble(pt.x()).writeDouble(pt.z());
        buf.writeNullable(target,FriendlyByteBuf::writeBlockPos);
        for(var mark:log)buf.writeNullable(mark,FriendlyByteBuf::writeBlockPos);
        buf.writeUtf(warningTime>0?warning:"");
        buf.writeVarInt(target==null?0:(int)((now-start)/20));
    }
    void start(BlockPos pos,long tick){
        target=pos;best=Double.POSITIVE_INFINITY;stalled=warningTime=0;start=tick;
    }
    void end(String reason){target=null;warning=reason;warningTime=100;}
    String steer(ServerLevel w,Ship ship,Hull.Mode mode,double heading){
        var pt=ship.getTransform().getPositionInWorld();
        double dx=target.getX()+.5-pt.x(),dz=target.getZ()+.5-pt.z();
        distance=Math.hypot(dx,dz);
        if(distance<ARRIVAL_RADIUS)return "抵达  ·  自动制动";
        bearing=(Math.toDegrees(Math.atan2(dx,-dz))+360)%360;
        // Back away from a berth instead of pivoting a long hull through the pier.
        if(best==Double.POSITIVE_INFINITY)astern=Math.abs(Mth.wrapDegrees(bearing-heading))>145;
        if(astern)bearing=(bearing+180)%360;
        if(distance<best-.25){best=distance;stalled=0;}
        if(++stalled>200)return "航程受阻  ·  请接管";
        if(mode!=Hull.Mode.LAND && Math.abs(Mth.wrapDegrees(bearing-heading))<12
                && w.getGameTime()%4==0 && blocked(w,ship))return "前方受阻  ·  已制动";
        return null;
    }
    private boolean blocked(ServerLevel w,Ship ship){
        var box=ship.getShipAABB();
        if(box==null)return true;
        var v=new Vector3d();
        int reach=Mth.clamp((int)Math.ceil(ship.getVelocity().length()*.8)+2,3,10);
        int width=box.maxX()-box.minX(), high=box.maxY()-box.minY();
        if(width>64 || high>48)return true;
        // VS bounds are half-open. Sweep the leading row of block centres,
        // stopping at the berth with a little allowance for braking drift.
        double travel=Math.min(reach,distance-ARRIVAL_RADIUS+.3);
        for(int z=1;z<=Math.ceil(travel);z++)for(int i=0;i<width;i++)for(int j=0;j<high;j++){
            double step=Math.min(z,travel);
            double forward=astern ? box.maxZ()-.5+step : box.minZ()+.5-step;
            ship.getShipToWorld().transformPosition(v.set(box.minX()+i+.5,box.minY()+j+.5,forward));
            var p=BlockPos.containing(v.x,v.y,v.z);
            if(!w.hasChunkAt(p) || !w.getWorldBorder().isWithinBounds(p))return true;
            var state=w.getBlockState(p);
            if(!state.isAir() && !state.getCollisionShape(w,p).isEmpty())return true;
        }
        return false;
    }
}
