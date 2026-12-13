package dev.mispla.wayfarer;

import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;

// Opposite exterior corners, relative to the keel. The same box feeds physics, fog and shaders.
record Room(BlockPos min, BlockPos max) {
    static final Room OPEN=new Room(BlockPos.ZERO,BlockPos.ZERO);
    static Room stock(Design d) {
        return d==Design.CUSTOM ? OPEN : new Room(new BlockPos(-d.width,0,-d.length),new BlockPos(d.width,4,d.length));
    }
    boolean valid() {
        return max.getX()-min.getX()>=2 && max.getY()-min.getY()>=3 && max.getZ()-min.getZ()>=2
            && min.getX()>=-15 && max.getX()<=15 && min.getZ()>=-15 && max.getZ()<=15
            && min.getY()>=0 && max.getY()<=15;
    }
    boolean inside(double x,double y,double z) {
        return x>min.getX()+.95 && x<max.getX()+.05 && y>min.getY()+.72 && y<max.getY()+.05
            && z>min.getZ()+.95 && z<max.getZ()+.05;
    }
    void write(FriendlyByteBuf buf) {buf.writeBlockPos(min).writeBlockPos(max);}
    static Room read(FriendlyByteBuf buf) {return new Room(buf.readBlockPos(),buf.readBlockPos());}

    boolean sealed(ServerLevel world,BlockPos origin) {
        if(!valid())return false;
        var a=origin.offset(min);var b=origin.offset(max);
        for(var pos:BlockPos.betweenClosed(a,b)){
            if(!world.hasChunkAt(pos)) return false;
            var state=world.getBlockState(pos);
            if(!state.getFluidState().isEmpty())return false;
            boolean x=pos.getX()==a.getX() || pos.getX()==b.getX();
            boolean y=pos.getY()==a.getY() || pos.getY()==b.getY();
            boolean z=pos.getZ()==a.getZ() || pos.getZ()==b.getZ();
            if(!x && !y && !z)continue;
            if(!y && x!=z && state.getBlock() instanceof DoorBlock && !state.getValue(DoorBlock.OPEN)
                && state.getValue(DoorBlock.FACING).getAxis()==(x?Direction.Axis.X:Direction.Axis.Z))continue;
            if(!state.isCollisionShapeFullBlock(world,pos))return false;
        }
        return true;
    }
}
