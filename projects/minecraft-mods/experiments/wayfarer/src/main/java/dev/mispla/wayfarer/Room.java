package dev.mispla.wayfarer;

import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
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

    record Fault(BlockPos offset, String cause) {
        void write(FriendlyByteBuf buf) {
            buf.writeNullable(offset, FriendlyByteBuf::writeBlockPos);
            buf.writeUtf(cause);
        }

        static Fault read(FriendlyByteBuf buf) {
            return new Fault(buf.readNullable(FriendlyByteBuf::readBlockPos), buf.readUtf());
        }

        String describe() {
            if (offset == null) return cause;
            int x = offset.getX(), y = offset.getY(), z = offset.getZ();
            return cause + " · 龙骨" + (x == 0 ? "" : (x < 0 ? "左" : "右") + Math.abs(x))
                + (z == 0 ? "" : (z < 0 ? "前" : "后") + Math.abs(z)) + " 上" + y;
        }
    }

    private static final Fault OPEN_DECK = new Fault(null, "未设干舱 · 用两盏舱界灯标出对角");

    boolean sealed(ServerLevel world, BlockPos origin) {
        return inspect(world, origin) == null;
    }

    // The preview and the running ship use the same server-side rule.
    // Capture only the first failing cell; betweenClosed reuses its mutable cursor.
    Fault inspect(LevelReader world, BlockPos origin) {
        if (!valid()) return OPEN_DECK;
        var a = origin.offset(min);
        var b = origin.offset(max);
        for (var pos : BlockPos.betweenClosed(a,b)) {
            if (!world.hasChunkAt(pos)) return new Fault(null, "船体区块尚未就绪");
            var state = world.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) return new Fault(pos.subtract(origin), "舱内有流体");
            boolean x = pos.getX() == a.getX() || pos.getX() == b.getX();
            boolean y = pos.getY() == a.getY() || pos.getY() == b.getY();
            boolean z = pos.getZ() == a.getZ() || pos.getZ() == b.getZ();
            if (!x && !y && !z) continue;
            if (state.isCollisionShapeFullBlock(world, pos)) continue;
            if (!y && x != z && state.getBlock() instanceof DoorBlock) {
                if (state.getValue(DoorBlock.OPEN)) return new Fault(pos.subtract(origin), "舱门未关");
                if (state.getValue(DoorBlock.FACING).getAxis() != (x ? Direction.Axis.X : Direction.Axis.Z))
                    return new Fault(pos.subtract(origin), "舱门方向不对");
                continue;
            }
            return new Fault(pos.subtract(origin), state.isAir() ? "舱壁有缺口" : "需要完整方块");
        }
        return null;
    }
}
