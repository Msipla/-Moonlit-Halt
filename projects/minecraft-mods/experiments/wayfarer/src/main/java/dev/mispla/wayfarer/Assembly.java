package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;
import static dev.mispla.wayfarer.Wayfarer.*;

final class Assembly {
    static final int LIMIT=2048;
    record Plan(BlockPos origin, Map<BlockPos,BlockState> blocks, List<BlockPos> motors, Room room) {}
    private record Pending(String dimension,long until,Plan plan) {}
    private static final Map<ServerPlayer,Pending> previews=new WeakHashMap<>();
    private static void note(ServerPlayer p,String s) {p.displayClientMessage(Component.literal(s),false);}
    private static void require(boolean ok,String reason) {
        if(!ok)throw new IllegalArgumentException(reason);
    }

    private static Plan scan(ServerPlayer p,BlockPos origin) {
        ServerLevel w=p.serverLevel();
        require(!p.isSpectator() && p.mayBuild() && p.getMainHandItem().is(KIT),"主手拿展开器，右击控制台预览自造船");
        require(origin.above().closerToCenterThan(p.position(),6) && !VSGameUtilsKt.isBlockInShipyard(w,origin),"请靠近待装配的控制台");
        require(w.getBlockState(origin).is(Blocks.IRON_BLOCK) && w.getBlockState(origin.above()).is(HELM),"控制台下方需要一个铁块作为龙骨");
        var blocks=new LinkedHashMap<BlockPos,BlockState>();
        var queue=new ArrayDeque<BlockPos>();
        var seen=new HashSet<BlockPos>();
        var lamps=new ArrayList<BlockPos>();
        var motors=new ArrayList<BlockPos>();
        queue.add(origin);
        while(!queue.isEmpty()){
            var pos=queue.removeFirst();
            if(!seen.add(pos))continue;
            require(!w.isOutsideBuildHeight(pos) && w.hasChunkAt(pos) && w.getWorldBorder().isWithinBounds(pos),"超出已加载的可建造区域");
            var s=w.getBlockState(pos);
            if(s.isAir())continue;
            var rel=pos.subtract(origin);
            if(rel.getY()<0 || Math.abs(rel.getX())>15 || Math.abs(rel.getZ())>15 || rel.getY()>15)
                throw new IllegalArgumentException("船底须悬空，四周断开 · 检查 "+pos.toShortString());
            require(w.mayInteract(p,pos) && s.getDestroySpeed(w,pos)>=0 && s.getFluidState().isEmpty()
                && !s.is(Blocks.NETHER_PORTAL) && !s.is(Blocks.MOVING_PISTON) && !s.is(Blocks.FIRE)
                && !(s.getBlock() instanceof BedBlock) && !(s.getBlock() instanceof PistonBaseBlock)
                && !(s.getBlock() instanceof PistonHeadBlock),"请移走流体、床、活塞或受保护方块");
            if(s.hasBlockEntity()){
                var be=w.getBlockEntity(pos);
                if(be instanceof Galley.Oven oven)
                    require(oven.isEmpty() && !s.getValue(Galley.LIT),"请先取出舷灯灶内的全部物品并等火熄灭，再装配");
                require(be instanceof BarrelBlockEntity || be instanceof ChestBlockEntity || be instanceof AbstractFurnaceBlockEntity
                    || be instanceof SignBlockEntity,"暂不支持这种方块实体 · "+pos.toShortString());
            }
            if(s.is(MOTOR))motors.add(rel);
            if(s.is(BEACON))lamps.add(rel);
            blocks.put(pos,s);
            require(blocks.size()<=LIMIT,"相连方块超过 2048，请检查支架、码头和船体");
            for(var dir:Direction.values())queue.addLast(pos.relative(dir));
        }
        require(blocks.size()>=5,"先搭好甲板再装配");
        require(!motors.isEmpty() && motors.size()<=16,"请在船体上安装 1 至 16 台推进器，桨叶朝南");
        Room room=Room.OPEN;
        if(!lamps.isEmpty()){
            require(lamps.size()==2,"使用两盏舱界灯标出密封舱相对的两个角，或全部取下");
            var bounds=ShipAssembler.findMinAndMax(new HashSet<>(lamps));
            room=new Room(bounds.getFirst(),bounds.getSecond());
            require(room.valid(),"舱界灯应位于长方体外壳的两个对角，外尺寸至少 3 × 4 × 3");
        }
        var ends=ShipAssembler.findMinAndMax(blocks.keySet());
        var area=new AABB(ends.getFirst(),ends.getSecond().offset(1,2,1)).deflate(.01);
        require(!VSGameUtilsKt.getShipsIntersecting(w,area).iterator().hasNext(),"其他载具占用装配区域");
        require(w.getEntities((net.minecraft.world.entity.Entity)null,area,e->!e.isSpectator()).isEmpty(),"请站在船体范围外，移走船内生物、物品和展示框");
        return new Plan(origin,blocks,motors,room);
    }

    static void inspect(ServerPlayer p,BlockPos base) {
        previews.remove(p);
        try {
            var plan=scan(p,base);
            var buf=PacketByteBufs.create();
            buf.writeVarInt(plan.blocks.size());
            plan.blocks.forEach((pos,state)->{
                buf.writeBlockPos(pos.subtract(base));
                buf.writeVarInt(Block.getId(state));
            });
            buf.writeVarInt(plan.motors.size());
            buf.writeBoolean(plan.room.valid());
            if (plan.room.valid()) {
                var fault = plan.room.inspect(p.serverLevel(), base);
                buf.writeBoolean(fault != null);
                if (fault != null) fault.write(buf);
            }
            previews.put(p,new Pending(p.level().dimension().location().toString(),p.level().getGameTime()+1200,plan));
            ServerPlayNetworking.send(p,PREVIEW,buf);
        } catch(IllegalArgumentException ex) {note(p,ex.getMessage());}
    }

    static void confirm(ServerPlayer p) {
        var pending=previews.remove(p);
        var w=p.serverLevel();
        if(pending==null || pending.until<w.getGameTime() || !pending.dimension.equals(w.dimension().location().toString())){
            note(p,"预览已过期，请重新右击控制台");return;
        }
        Plan plan;
        try {
            plan=scan(p,pending.plan.origin);
            require(plan.equals(pending.plan),"船体已变化，请重新预览");
        } catch(IllegalArgumentException ex) {note(p,ex.getMessage());return;}
        var base=plan.origin;
        if(!w.setBlock(base,CORE.defaultBlockState(),Block.UPDATE_CLIENTS)){note(p,"无法安装龙骨");return;}
        try {
            var drive=(Drive)w.getBlockEntity(base);
            drive.claim(p);
            drive.custom(plan.room,plan.motors);
            var ship=ShipAssembler.assembleToShip(w,new HashSet<>(plan.blocks.keySet()),1.0);
            ship.setStatic(true);
        } catch(RuntimeException ex){
            if(w.getBlockState(base).is(CORE))w.setBlock(base,Blocks.IRON_BLOCK.defaultBlockState(),Block.UPDATE_CLIENTS);
            org.slf4j.LoggerFactory.getLogger("wayfarer").error("Custom assembly failed",ex);
            note(p,"物理装配中断，请检查存档和日志");return;
        }
        if(!p.isCreative())p.getMainHandItem().shrink(1);
        note(p,"自造船装配完成 · 登船后右击控制台或龙骨，船头朝北");
    }
}
