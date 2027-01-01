package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;
import static dev.mispla.wayfarer.Wayfarer.*;

final class Assembly {
    record Plan(BlockPos origin, Map<BlockPos,BlockState> blocks, List<BlockPos> motors, Room room) {}
    private record Pending(String dimension,long until,long ticket,Plan plan,Item tool) {}
    private static final Map<ServerPlayer,Pending> previews=new WeakHashMap<>();
    private static void note(ServerPlayer p,String s) {p.displayClientMessage(Component.literal(s),false);}
    private static void require(boolean ok,String reason) {
        if(!ok)throw new IllegalArgumentException(reason);
    }

    private static Plan clear(ServerPlayer p,Plan plan) {
        var w=p.serverLevel();
        var ends=ShipAssembler.findMinAndMax(plan.blocks.keySet());
        var a=ends.getFirst();var b=ends.getSecond();
        require(b.getX()-a.getX()<Loft.SPAN && b.getZ()-a.getZ()<Loft.SPAN,
            "这座基地横跨的区块超出 VS 单船船区，未移动任何方块");
        var area=new AABB(a,b.offset(1,2,1)).deflate(.01);
        require(!VSGameUtilsKt.getShipsIntersecting(w,area).iterator().hasNext(),"其他载具占用装配区域");
        require(w.getEntities((net.minecraft.world.entity.Entity)null,area,e->!e.isSpectator()).isEmpty(),"请站在基地范围外，移走内部生物、物品和展示框");
        return plan;
    }

    private static void atSite(ServerPlayer p,BlockPos origin) {
        ServerLevel w=p.serverLevel();
        var held=p.getMainHandItem();
        require(!p.isSpectator() && p.mayBuild() && (held.is(Shuttle.RULE)||held.is(KIT)),
            "站在基地外，主手拿联动尺或展开器右击控制台");
        require(origin.above().closerToCenterThan(p.position(),6) && !VSGameUtilsKt.isBlockInShipyard(w,origin),"请靠近待装配的控制台");
        require(w.getBlockState(origin).is(Blocks.IRON_BLOCK) && w.getBlockState(origin.above()).is(HELM),"控制台下方需要一个铁块作为龙骨");
    }

    // A new neighbour after preview must abort immediately, even if someone
    // has connected the quay in the meantime. Never chase beyond the order.
    private static Plan scan(ServerPlayer p,Plan expected){
        atSite(p,expected.origin);
        var survey=new Survey(p,expected.origin);
        survey.read(p,null,expected);
        return clear(p,survey.plan(false));
    }

    // Only first assembly moves blocks. A refit reads the connected ship in place,
    // including its active containers, and never transfers or recreates a block entity.
    static Plan layout(ServerPlayer p,BlockPos origin,LoadedServerShip ship) {
        var survey=new Survey(p,origin);
        survey.read(p,ship,null);
        return survey.plan(ship!=null);
    }

    // Allow for a second copy at confirmation, VS's voxel template and
    // neighbour data. This is a live heap warning, never a truncated plan.
    private static void reserve(int cells){
        var jvm=Runtime.getRuntime();
        long available=jvm.maxMemory()-jvm.totalMemory()+jvm.freeMemory();
        require(available>cells*2048L,"可用内存不足以安全装配，请先检查地形连接或释放内存");
    }

    private static final Direction[] SIDES=Direction.values();
    private static final class Survey {
        final BlockPos origin;
        final ServerLevel w;
        final Item tool;
        Set<BlockPos> allowed,additions;
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        final Map<BlockPos,DeckFixture> fixtures=new HashMap<>();
        final ArrayDeque<BlockPos> queue=new ArrayDeque<>();
        final it.unimi.dsi.fastutil.longs.LongOpenHashSet seen=new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        final List<BlockPos> lamps=new ArrayList<>(),motors=new ArrayList<>();

        Survey(ServerPlayer p,BlockPos origin){
            this.origin=origin.immutable();
            w=p.serverLevel();
            tool=p.getMainHandItem().getItem();
            queue.add(this.origin);
            seen.add(origin.asLong());
        }

        void read(ServerPlayer p,LoadedServerShip ship,Plan expected){
            while(!queue.isEmpty())step(p,ship,expected);
        }

        void step(ServerPlayer p,LoadedServerShip ship,Plan expected){
            boolean refit=ship!=null;
            for(int n=0;n<1536&&!queue.isEmpty();n++){
                var pos=queue.removeFirst();
                if(w.isOutsideBuildHeight(pos))continue;
                require(w.hasChunkAt(pos) &&
                    (refit || w.getWorldBorder().isWithinBounds(pos)), "已到世界边界或未加载区块，请检查周围连接并加载整座基地");
                var s=w.getBlockState(pos);
                if(s.isAir())continue;
                require(expected==null||expected.blocks.get(pos)==s,"主体已变化，请重新预览");
                if(s.is(Shuttle.STROKE)){
                    var anchor=Shuttle.Stroke.source(s,pos).subtract(origin);
                    throw new IllegalArgumentException("请先收回这组机构 · 距龙骨 "+anchor.toShortString());
                }
                require(!s.is(SHOE),"请等待滑轨复位");
                var rel=pos.subtract(origin);
                require(allowed==null||allowed.contains(pos)||additions.contains(rel),"连接范围已改变，请重新测绘");
                if(rel.getY()<0)throw new IllegalArgumentException("龙骨应在底层，请断开支架或地形 · "+pos.toShortString());
                require(Loft.fits(rel),"超出 VS 船区可容纳的坐标范围");
                var be=s.hasBlockEntity()?w.getBlockEntity(pos):null;
                if(be instanceof DeckFixture fixture){
                    require(refit ? fixture.stowed() : fixture.readyForAssembly(),
                        (refit ? "请先收回机构" : "请先收回机构并取出物品")+" · "+rel.toShortString());
                    fixtures.put(pos,fixture);
                }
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
                    if(s.hasBlockEntity() && !(be instanceof DeckFixture)){
                        if(be instanceof Galley.Oven oven)
                            require(oven.isEmpty() && !s.getValue(Galley.LIT),"请先取出舷灯灶内的全部物品并等火熄灭，再装配");
                        if (be instanceof ParlorDesk.Locker locker)
                            require(locker.contents.isEmpty(),"请先取空舱内储物柜，再装配");
                        if(s.is(Blocks.HOPPER) && be instanceof HopperBlockEntity hopper)
                            require(hopper.isEmpty(),"请先取空漏斗，再装配 · 距龙骨 "+rel.toShortString());
                        else if(s.is(Blocks.LECTERN) && be instanceof LecternBlockEntity lectern)
                            require(lectern.getBook().isEmpty() && !s.getValue(LecternBlock.HAS_BOOK),
                                "请先取下讲台上的书，再装配 · 距龙骨 "+rel.toShortString());
                        else require(be instanceof Furniture.Pivot && Furniture.ready(w,pos)
                            || be instanceof Recorder.Unit || be instanceof Helm.Station || be instanceof ParlorDesk.Locker
                            || be instanceof BarrelBlockEntity || be instanceof ChestBlockEntity || be instanceof AbstractFurnaceBlockEntity
                            || s.is(Blocks.COMPARATOR) && be instanceof ComparatorBlockEntity
                            || be instanceof SignBlockEntity,"暂不支持这种方块实体 · "+pos.toShortString());
                    }
                }
                if(Engine.motor(s))motors.add(rel);
                if(s.is(BEACON))lamps.add(rel);
                blocks.put(pos,s);
                if((blocks.size()&1023)==0)reserve(blocks.size());
                for(var dir:SIDES){
                    var next=pos.relative(dir);
                    if(!w.isOutsideBuildHeight(next)&&seen.add(next.asLong()))queue.addLast(next);
                }
            }
        }

        Plan plan(boolean refit){
            require(blocks.size()>=5,"先搭好甲板再装配");
            require(!motors.isEmpty(),"请在主体上至少装一台推进器、蒸汽机或日光电机");
            if (refit) require(blocks.values().stream().anyMatch(s -> s.is(HELM)), "请在相连主体上安装控制台");
            // A link is not a structural joint. Never pull a detached target into the scan.
            for(var entry:fixtures.entrySet())
                for(var target:entry.getValue().links())
                    require(fixtures.containsKey(target),"联动另一端未接入本船，请连接主体或解除联动 · "+entry.getKey().subtract(origin).toShortString());
            Room room=Room.OPEN;
            if(!lamps.isEmpty()){
                require(lamps.size()==2,"使用两盏舱界灯标出密封舱相对的两个角，或全部取下");
                var bounds=ShipAssembler.findMinAndMax(new HashSet<>(lamps));
                room=new Room(bounds.getFirst(),bounds.getSecond());
                require(room.valid(),"舱界灯应位于长方体外壳的两个对角，外尺寸至少 3 × 4 × 3");
            }
            return new Plan(origin,blocks,List.copyOf(motors),room);
        }
    }

    private static net.minecraft.network.FriendlyByteBuf preview(ServerPlayer p,Plan plan,long ticket) {
        var base=plan.origin;
        var buf=SurveyPages.write(plan,ticket,page->ServerPlayNetworking.send(p,PREVIEW,page));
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
        static final int BYTES=2*Long.BYTES+Integer.BYTES+1;
        void write(net.minecraft.network.FriendlyByteBuf buf) {
            buf.writeBlockPos(keel).writeLong(ticket).writeInt(previousMotors).writeBoolean(hadRoom);
        }
        static Revision read(net.minecraft.network.FriendlyByteBuf buf) {
            return new Revision(buf.readBlockPos(),buf.readLong(),buf.readInt(),buf.readBoolean());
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
            require(!plan.crosses(d.room)&&!plan.crosses(live.room()),"行程穿过密封舱，请调整舱界");
            d.slide.rooms.fit(plan,survey.rail());d.syncHull();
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

    // The initial walk is read-only. Switching tools or clicking again cancels it.
    // Confirmation runs on the server thread against exactly the previewed set.
    private static final Map<ServerPlayer,Survey> measuring=new WeakHashMap<>();
    static void inspect(ServerPlayer p,BlockPos base) {
        previews.remove(p);
        if(measuring.remove(p)!=null){note(p,"已取消测绘");return;}
        measuring.put(p,new Survey(p,base));
        advance(p);
    }
    static void tick(net.minecraft.server.MinecraftServer server){
        if(!measuring.isEmpty())for(var p:server.getPlayerList().getPlayers())if(measuring.containsKey(p))advance(p);
        if(server.getTickCount()%200==0){
            previews.entrySet().removeIf(e->e.getKey().serverLevel().getGameTime()>e.getValue().until);
            orders.entrySet().removeIf(e->e.getKey().serverLevel().getGameTime()>e.getValue().expires);
        }
    }
    static void forget(ServerPlayer p){
        measuring.remove(p);previews.remove(p);orders.remove(p);
    }
    private static void advance(ServerPlayer p){
        var survey=measuring.remove(p);
        try{
            require(p.isAlive()&&p.serverLevel()==survey.w,"测绘已停止");
            atSite(p,survey.origin);
            require(p.getMainHandItem().is(survey.tool),"已更换工具，请重新测绘");
            survey.step(p,null,null);
            if(!survey.queue.isEmpty()){
                measuring.put(p,survey);
                p.displayClientMessage(Component.literal("已测绘 "+survey.blocks.size()+" 格 · 换下工具取消"),true);
                return;
            }
            var plan=clear(p,survey.plan(false));
            ServerPlayNetworking.send(p,PREVIEW,issue(p,plan,null));
        }catch(IllegalArgumentException ex){note(p,ex.getMessage());}
    }

    // Every survey grants one fresh, player-bound ticket. A receipt travels
    // with the new survey, never as a second unsolicited "open screen" packet.
    private static net.minecraft.network.FriendlyByteBuf issue(ServerPlayer p,Plan plan,Drive drive){
        var w=p.serverLevel();
        long ticket=w.random.nextLong();
        var buf=preview(p,plan,ticket);
        if(drive==null){
            buf.writeLong(ticket);
            if(ServerPlayNetworking.canSend(p,BUILD))buf.writeBlockPos(plan.origin);
            previews.put(p,new Pending(w.dimension().location().toString(),w.getGameTime()+12000,ticket,plan,p.getMainHandItem().getItem()));
        }else{
            new Revision(plan.origin,ticket,drive.motors.size(),drive.room.valid()).write(buf);
            if(drive.slide.plan!=null)buf.writeBytes(drive.slide.plan.encode());
            orders.put(p,new WorkOrder(new java.lang.ref.WeakReference<>(drive),w.getGameTime()+12000,ticket,plan));
        }
        return buf;
    }

    private static Plan refresh(ServerPlayer p,Plan prior,Map<BlockPos,BlockState> edits){
        atSite(p,prior.origin);
        var survey=new Survey(p,prior.origin);
        survey.allowed=prior.blocks.keySet();
        survey.additions=edits.keySet();
        survey.read(p,null,null);
        return survey.plan(false);
    }

    static void construct(ServerPlayer p,boolean aboard,long ticket,Map<BlockPos,BlockState> changes){
        var w=p.serverLevel();
        Drive drive=null;
        BlockPos origin=null;
        Plan original=null;
        boolean applied=false;
        String why="";
        try{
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
                require(p.getMainHandItem().is(pending.tool),"已更换工具，请重新测绘");
                original=pending.plan;
                origin=original.origin;
                require(pending.until>=w.getGameTime(),"预览已过期");
            }
            require(original.equals(aboard?current(p,drive):scan(p,original)),"主体已变化");
            Shipwright.build(p,original,changes,aboard);
            applied=true;
        }catch(IllegalArgumentException e){why=e.getMessage();}

        // Survey failures do not imply the preceding transaction rolled back.
        net.minecraft.network.FriendlyByteBuf next=null;
        if(origin!=null)try{
            next=issue(p,aboard?current(p,drive):refresh(p,original,applied?changes:Map.of()),drive);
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
            require(p.getMainHandItem().is(pending.tool),"已更换工具，请重新测绘");
            plan=scan(p,pending.plan);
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
            var selection=new LinkedHashSet<BlockPos>();
            plan.blocks.forEach((pos,state)->Hull.select(selection,pos,state));
            var ship=ShipAssembler.assembleToShip(w,selection,1.0);
            ship.setStatic(true);
            id=ship.getId();
        } catch(RuntimeException | AssertionError ex){
            if(w.getBlockState(base).is(CORE))w.setBlock(base,Blocks.IRON_BLOCK.defaultBlockState(),Block.UPDATE_CLIENTS);
            org.slf4j.LoggerFactory.getLogger("wayfarer").error("Custom assembly failed",ex);
            note(p,"物理装配中断，请检查存档和日志");return null;
        }
        if(!p.isCreative() && pending.tool==KIT)p.getMainHandItem().shrink(1);
        note(p,"基地装配完成 · 登上后右击控制台或龙骨，正前方朝北");
        return id;
    }
}
