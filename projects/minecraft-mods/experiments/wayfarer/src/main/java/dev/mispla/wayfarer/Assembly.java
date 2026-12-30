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
    private record Pending(String dimension,long until,long ticket,Plan plan) {}
    private static final Map<ServerPlayer,Pending> previews=new WeakHashMap<>();
    private static void note(ServerPlayer p,String s) {p.displayClientMessage(Component.literal(s),false);}
    private static void require(boolean ok,String reason) {
        if(!ok)throw new IllegalArgumentException(reason);
    }

    private static Plan scan(ServerPlayer p,BlockPos origin) {
        var plan=surveySite(p,origin);
        var w=p.serverLevel();
        var ends=ShipAssembler.findMinAndMax(plan.blocks.keySet());
        var area=new AABB(ends.getFirst(),ends.getSecond().offset(1,2,1)).deflate(.01);
        require(!VSGameUtilsKt.getShipsIntersecting(w,area).iterator().hasNext(),"其他载具占用装配区域");
        require(w.getEntities((net.minecraft.world.entity.Entity)null,area,e->!e.isSpectator()).isEmpty(),"请站在基地范围外，移走内部生物、物品和展示框");
        return plan;
    }

    // Read geometry after a refusal even if the obstruction is still there.
    // Both construction and launch must pass scan(), including clearance.
    private static Plan surveySite(ServerPlayer p,BlockPos origin) {
        ServerLevel w=p.serverLevel();
        require(!p.isSpectator() && p.mayBuild() && p.getMainHandItem().is(KIT),"主手拿展开器，右击控制台预览自建基地");
        require(origin.above().closerToCenterThan(p.position(),6) && !VSGameUtilsKt.isBlockInShipyard(w,origin),"请靠近待装配的控制台");
        require(w.getBlockState(origin).is(Blocks.IRON_BLOCK) && w.getBlockState(origin.above()).is(HELM),"控制台下方需要一个铁块作为龙骨");
        return layout(p,origin,null);
    }

    // Only first assembly moves blocks. A refit reads the connected ship in place,
    // including its active containers, and never transfers or recreates a block entity.
    static Plan layout(ServerPlayer p, BlockPos origin, org.valkyrienskies.core.api.ships.LoadedServerShip ship) {
        var w = p.serverLevel();
        boolean refit = ship != null;
        var blocks=new LinkedHashMap<BlockPos,BlockState>();
        var queue=new ArrayDeque<BlockPos>();
        var seen=new HashSet<BlockPos>();
        var lamps=new ArrayList<BlockPos>();
        var motors=new ArrayList<BlockPos>();
        queue.add(origin);
        while(!queue.isEmpty()){
            var pos=queue.removeFirst();
            if(!seen.add(pos))continue;
            if (w.isOutsideBuildHeight(pos) && refit) continue;
            require(!w.isOutsideBuildHeight(pos) && w.hasChunkAt(pos) &&
                (refit || w.getWorldBorder().isWithinBounds(pos)), "超出已加载的可建造区域");
            var s=w.getBlockState(pos);
            if(s.isAir())continue;
            require(!s.is(SHOE),"请等待滑轨复位");
            var rel=pos.subtract(origin);
            if(rel.getY()<0 || Math.abs(rel.getX())>15 || Math.abs(rel.getZ())>15 || rel.getY()>15)
                throw new IllegalArgumentException(refit ? "超出整备范围 · 龙骨左右前后各 15 格，向上 15 格"
                    : "底盘须悬空，四周断开 · 检查 "+pos.toShortString());
            if (refit) {
                require(VSGameUtilsKt.getLoadedShipManagingPos(w,pos)==ship, "发现不属于本船的连接");
                require(!s.is(CORE) || pos.equals(origin), "发现第二根龙骨");
                require(!s.is(Wayfarer.STEP) && !s.is(Wayfarer.LEAF) && !s.is(Wayfarer.PANE) && !s.is(Wayfarer.WING), "请先收起甲板部件");
            } else {
                require(w.mayInteract(p,pos) && s.getDestroySpeed(w,pos)>=0 && s.getFluidState().isEmpty()
                    && !s.is(Blocks.NETHER_PORTAL) && !s.is(Blocks.MOVING_PISTON) && !s.is(Blocks.FIRE)
                    && !(s.getBlock() instanceof BedBlock) && !(s.getBlock() instanceof PistonBaseBlock)
                    && !(s.getBlock() instanceof PistonHeadBlock),"请移走流体、床、活塞或受保护方块");
                require(!CabinRest.busy(w,pos)&&!CabinStorage.busy(w,pos),"请先结束对舱内家具的使用");
                if(s.hasBlockEntity()){
                    var be=w.getBlockEntity(pos);
                    if(be instanceof Galley.Oven oven)
                        require(oven.isEmpty() && !s.getValue(Galley.LIT),"请先取出舷灯灶内的全部物品并等火熄灭，再装配");
                    if (be instanceof ParlorDesk.Locker locker)
                        require(locker.contents.isEmpty(),"请先取空舱内储物柜，再装配");
                    require(be instanceof Furniture.Pivot && Furniture.ready(w,pos) || be instanceof Recorder.Unit || be instanceof Helm.Station || be instanceof ParlorDesk.Locker || be instanceof BarrelBlockEntity || be instanceof ChestBlockEntity || be instanceof AbstractFurnaceBlockEntity
                        || be instanceof SignBlockEntity,"暂不支持这种方块实体 · "+pos.toShortString());
                }
            }
            if(Engine.motor(s))motors.add(rel);
            if(s.is(BEACON))lamps.add(rel);
            blocks.put(pos,s);
            require(blocks.size()<=LIMIT,"相连方块超过 2048，请检查支架、码头和主体");
            for(var dir:Direction.values())queue.addLast(pos.relative(dir));
        }
        require(blocks.size()>=5,"先搭好甲板再装配");
        require(!motors.isEmpty() && motors.size()<=16,"请在主体上装 1 至 16 台推进器、蒸汽机或日光电机");
        if (refit) require(blocks.values().stream().anyMatch(s -> s.is(HELM)), "请在相连主体上安装控制台");
        Room room=Room.OPEN;
        if(!lamps.isEmpty()){
            require(lamps.size()==2,"使用两盏舱界灯标出密封舱相对的两个角，或全部取下");
            var bounds=ShipAssembler.findMinAndMax(new HashSet<>(lamps));
            room=new Room(bounds.getFirst(),bounds.getSecond());
            require(room.valid(),"舱界灯应位于长方体外壳的两个对角，外尺寸至少 3 × 4 × 3");
        }
        return new Plan(origin,blocks,List.copyOf(motors),room);
    }

    private static net.minecraft.network.FriendlyByteBuf preview(ServerPlayer p,Plan plan) {
        var base=plan.origin;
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
        return buf;
    }

    record Revision(BlockPos keel, long ticket, int previousMotors, boolean hadRoom) {
        static final int BYTES=2*Long.BYTES+2;
        void write(net.minecraft.network.FriendlyByteBuf buf) {
            buf.writeBlockPos(keel).writeLong(ticket).writeByte(previousMotors).writeBoolean(hadRoom);
        }
        static Revision read(net.minecraft.network.FriendlyByteBuf buf) {
            return new Revision(buf.readBlockPos(),buf.readLong(),buf.readUnsignedByte(),buf.readBoolean());
        }
    }
    private record WorkOrder(java.lang.ref.WeakReference<Drive> drive, long expires, long ticket, Plan plan) {}
    private static final Map<ServerPlayer,WorkOrder> orders = new WeakHashMap<>();

    private static Plan current(ServerPlayer player, Drive drive) {
        var w=player.serverLevel();
        var origin=drive.getBlockPos();
        require(player.isAlive() && player.mayBuild() && drive.ownedBy(player) && Drive.aboard(player)==drive,
            "请由基地主人在基地上整备");
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,origin);
        require(ship!=null && ship.isStatic() && drive.readyForWork(), "请停稳自建基地，退出潜航并收起停驻部件");
        return layout(player,origin,ship);
    }

    static void refit(ServerPlayer player,Drive drive) {
        orders.remove(player);
        try {
            ServerPlayNetworking.send(player,PREVIEW,issue(player,current(player,drive),drive));
        } catch (IllegalArgumentException ex) {drive.say(player,ex.getMessage());}
    }

    static Map<BlockPos,BlockState> relative(Plan plan){
        var model=new LinkedHashMap<BlockPos,BlockState>();
        plan.blocks.forEach((p,state)->model.put(p.subtract(plan.origin),state));
        return model;
    }

    static void rail(ServerPlayer p,long ticket,SlidePlan plan,boolean deploy){
        var order=orders.get(p);
        if(order==null||order.ticket!=ticket)return;
        orders.remove(p);
        var d=order.drive.get();
        try{
            var w=p.serverLevel();
            require(d!=null&&d.getLevel()==w&&w.getGameTime()<=order.expires,"整备已过期，请重读蓝图");
            var live=current(p,d);
            require(order.plan.equals(live),"主体已变化，请重读蓝图");
            var survey=plan.survey(relative(live),false);
            require(survey.error()==null,survey.error());
            d.slide.plan=plan;d.syncHull();
            if(deploy)d.slide.toggle(d,p);
            else d.say(p,"滑轨已定程 · 空手操作滑轨座或从蓝图展开");
        }catch(IllegalArgumentException ex){note(p,ex.getMessage());}
    }

    private static RigPlan fitted(Plan plan,Hull.Mode mode){
        var model=relative(plan);
        var rig=RigPlan.survey(model);
        var issue=rig.inspect(model::containsKey,mode,mode);
        if(issue!=null)throw new IllegalArgumentException(issue.message());
        return rig;
    }

    static void applyRefit(ServerPlayer player,BlockPos keel,long ticket) {
        var order=orders.get(player);
        if (order==null || ticket!=order.ticket || !keel.equals(order.plan.origin)) return;
        orders.remove(player);
        try {
            var world=player.serverLevel();
            var drive=order.drive.get();
            require(drive!=null && world==drive.getLevel() && world.getGameTime()<=order.expires, "整备已过期，请重新检查");
            var plan=current(player,drive);
            require(order.plan.equals(plan), "主体已变化，请重新检查");
            if (plan.room.valid()) {
                var fault=plan.room.inspect(world,keel);
                if (fault!=null) throw new IllegalArgumentException(fault.describe());
            }
            var rig=fitted(plan,drive.form());
            rig.requireSpace(world,VSGameUtilsKt.getLoadedShipManagingPos(world,keel),keel,drive.form(),drive.rig);
            drive.rig=rig;
            drive.terrace.survey(plan);
            drive.refit(plan.room,plan.motors);
            drive.say(player,"整备完成  ·  "+(drive.rig.manual()?"手装 × "+drive.rig.mounts().size():"自动配装")+"  ·  机组 × "+plan.motors.size()+(plan.room.valid()?"  ·  舱室密封":"  ·  开放甲板"));
        } catch (IllegalArgumentException ex) {note(player,ex.getMessage());}
    }

    static void inspect(ServerPlayer p,BlockPos base) {
        previews.remove(p);
        try {
            ServerPlayNetworking.send(p,PREVIEW,issue(p,scan(p,base),null));
        } catch(IllegalArgumentException ex) {note(p,ex.getMessage());}
    }

    // Every survey grants one fresh, player-bound ticket. A receipt travels
    // with the new survey, never as a second unsolicited "open screen" packet.
    private static net.minecraft.network.FriendlyByteBuf issue(ServerPlayer p,Plan plan,Drive drive){
        var w=p.serverLevel();
        long ticket=w.random.nextLong();
        var buf=preview(p,plan);
        if(drive==null){
            buf.writeLong(ticket);
            if(ServerPlayNetworking.canSend(p,BUILD))buf.writeBlockPos(plan.origin);
            previews.put(p,new Pending(w.dimension().location().toString(),w.getGameTime()+12000,ticket,plan));
        }else{
            new Revision(plan.origin,ticket,drive.motors.size(),drive.room.valid()).write(buf);
            if(drive.slide.plan!=null)buf.writeBytes(drive.slide.plan.encode());
            orders.put(p,new WorkOrder(new java.lang.ref.WeakReference<>(drive),w.getGameTime()+12000,ticket,plan));
        }
        return buf;
    }

    static void construct(ServerPlayer p,boolean aboard,long ticket,Map<BlockPos,BlockState> changes){
        var w=p.serverLevel();
        Drive drive=null;
        BlockPos origin=null;
        boolean applied=false;
        String why="";
        try{
            Plan original;
            if(aboard){
                var order=orders.get(p);
                if(order==null||ticket!=order.ticket)return;
                orders.remove(p);
                drive=order.drive.get();
                require(drive!=null&&drive.getLevel()==w,"基地已离开，请重新整备");
                original=order.plan;
                origin=original.origin;
                require(order.expires>=w.getGameTime(),"整备已过期");
            }else{
                var pending=previews.get(p);
                if(pending==null||ticket!=pending.ticket)return;
                previews.remove(p);
                require(pending.dimension.equals(w.dimension().location().toString()),"已切换维度");
                original=pending.plan;
                origin=original.origin;
                require(pending.until>=w.getGameTime(),"预览已过期");
            }
            require(original.equals(aboard?current(p,drive):scan(p,origin)),"主体已变化");
            Shipwright.build(p,original,changes,aboard);
            applied=true;
        }catch(IllegalArgumentException e){why=e.getMessage();}

        // Survey failures do not imply the preceding transaction rolled back.
        net.minecraft.network.FriendlyByteBuf next=null;
        if(origin!=null)try{
            next=issue(p,aboard?current(p,drive):surveySite(p,origin),drive);
        }catch(IllegalArgumentException e){if(applied)why=e.getMessage();}
        if(ServerPlayNetworking.canSend(p,BUILD)){
            var reply=PacketByteBufs.create();
            reply.writeLong(ticket).writeBoolean(applied);
            reply.writeUtf(why);
            if(next!=null){reply.writeBytes(next);next.release();}
            ServerPlayNetworking.send(p,BUILD,reply);
        }else if(applied&&next!=null)ServerPlayNetworking.send(p,PREVIEW,next);
        else if(next!=null)next.release();
        note(p,applied?"施工完成  ·  "+changes.size()+" 格"+(next==null?"  ·  需重新测绘":""):"未施工  ·  "+why);
    }

    static void confirm(ServerPlayer p) {
        var pending=previews.remove(p);
        if(pending==null){note(p,"预览已过期，请重新右击控制台");return;}
        Long id=launch(p,pending);
        if(ServerPlayNetworking.canSend(p,LAUNCH)){
            var reply=PacketByteBufs.create();
            reply.writeLong(pending.ticket).writeBoolean(id!=null);
            if(id!=null)reply.writeLong(id);
            ServerPlayNetworking.send(p,LAUNCH,reply);
        }
    }
    private static Long launch(ServerPlayer p,Pending pending){
        var w=p.serverLevel();
        if(pending.until<w.getGameTime() || !pending.dimension.equals(w.dimension().location().toString())){
            note(p,"预览已过期，请重新右击控制台");return null;
        }
        Plan plan;
        RigPlan rig;
        try {
            plan=scan(p,pending.plan.origin);
            require(plan.equals(pending.plan),"主体已变化，请重新预览");
            rig=fitted(plan,Hull.Mode.LAND);
            rig.requireSpace(w,null,plan.origin,Hull.Mode.LAND,RigPlan.AUTO);
        } catch(IllegalArgumentException ex) {note(p,ex.getMessage());return null;}
        var base=plan.origin;
        if(!w.setBlock(base,CORE.defaultBlockState(),Block.UPDATE_CLIENTS)){note(p,"无法安装龙骨");return null;}
        long id;
        try {
            var drive=(Drive)w.getBlockEntity(base);
            drive.claim(p);
            drive.custom(plan.room,plan.motors);
            drive.rig=rig;
            drive.terrace.survey(plan);
            var ship=ShipAssembler.assembleToShip(w,new HashSet<>(plan.blocks.keySet()),1.0);
            ship.setStatic(true);
            id=ship.getId();
        } catch(RuntimeException ex){
            if(w.getBlockState(base).is(CORE))w.setBlock(base,Blocks.IRON_BLOCK.defaultBlockState(),Block.UPDATE_CLIENTS);
            org.slf4j.LoggerFactory.getLogger("wayfarer").error("Custom assembly failed",ex);
            note(p,"物理装配中断，请检查存档和日志");return null;
        }
        if(!p.isCreative())p.getMainHandItem().shrink(1);
        note(p,"基地装配完成 · 登上后右击控制台或龙骨，正前方朝北");
        return id;
    }
}
