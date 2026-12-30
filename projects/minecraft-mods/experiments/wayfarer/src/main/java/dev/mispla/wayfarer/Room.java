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
            && Loft.fits(min) && Loft.fits(max);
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
    // Inspect only loaded sections. The palette can prove a dry interior in
    // one operation, but the shell always needs the actual collision shapes.
    Fault inspect(LevelReader world, BlockPos origin) {
        if (!valid()) return OPEN_DECK;
        var a=origin.offset(min);
        var b=origin.offset(max);
        if(world.isOutsideBuildHeight(a)||world.isOutsideBuildHeight(b))return new Fault(null,"舱室超出世界高度");
        var pos=new BlockPos.MutableBlockPos();
        for(int cz=a.getZ()>>4;cz<=b.getZ()>>4;cz++)for(int cx=a.getX()>>4;cx<=b.getX()>>4;cx++){
            var chunk=world.getChunk(cx,cz,net.minecraft.world.level.chunk.ChunkStatus.FULL,false);
            if(chunk==null)return new Fault(null,"船体区块尚未就绪");
            int x0=Math.max(a.getX(),cx*16),x1=Math.min(b.getX(),cx*16+15);
            int z0=Math.max(a.getZ(),cz*16),z1=Math.min(b.getZ(),cz*16+15);
            for(int cy=a.getY()>>4;cy<=b.getY()>>4;cy++){
                var section=chunk.getSection(world.getSectionIndexFromSectionY(cy));
                int y0=Math.max(a.getY(),cy*16),y1=Math.min(b.getY(),cy*16+15);
                boolean dry=!section.maybeHas(s->!s.getFluidState().isEmpty());
                for(int j=y0;j<=y1;j++)for(int k=z0;k<=z1;k++){
                    boolean wall=j==a.getY()||j==b.getY()||k==a.getZ()||k==b.getZ();
                    if(dry&&!wall){
                        if(x0==a.getX()){
                            var fault=check(world,origin,a,b,pos.set(x0,j,k));
                            if(fault!=null)return fault;
                        }
                        if(x1==b.getX()){
                            var fault=check(world,origin,a,b,pos.set(x1,j,k));
                            if(fault!=null)return fault;
                        }
                    }else for(int i=x0;i<=x1;i++){
                        var fault=check(world,origin,a,b,pos.set(i,j,k));
                        if(fault!=null)return fault;
                    }
                }
            }
        }
        return null;
    }
    private Fault check(LevelReader world,BlockPos origin,BlockPos a,BlockPos b,BlockPos pos){
        var state=world.getBlockState(pos);
        if (!state.getFluidState().isEmpty()) return new Fault(pos.subtract(origin), "舱内有流体");
        boolean x = pos.getX() == a.getX() || pos.getX() == b.getX();
        boolean y = pos.getY() == a.getY() || pos.getY() == b.getY();
        boolean z = pos.getZ() == a.getZ() || pos.getZ() == b.getZ();
        if (!x && !y && !z) return null;
        if (state.isCollisionShapeFullBlock(world, pos)) return null;
        if (!y && x != z && state.getBlock() instanceof DoorBlock) {
            if (state.getValue(DoorBlock.OPEN)) return new Fault(pos.subtract(origin), "舱门未关");
            if (state.getValue(DoorBlock.FACING).getAxis() != (x ? Direction.Axis.X : Direction.Axis.Z))
                return new Fault(pos.subtract(origin), "舱门方向不对");
            return null;
        }
        return new Fault(pos.subtract(origin), state.isAir() ? "舱壁有缺口" : "需要完整方块");
    }
}
