package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** The motor owns geometry, never an inventory. Survey real blocks anew at either stop. */
final class Slide {
    final Cabins rooms=new Cabins(this);
    SlidePlan plan;
    boolean open;
    private long start,brake=Long.MIN_VALUE;
    private Map<BlockPos,Integer> cargo=Map.of();
    private boolean interrupted;
    private Map<BlockPos,BlockState> fixed=Map.of();
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    private static final Set<Drive> running=Collections.newSetFromMap(new WeakHashMap<>());

    boolean moving(){return !cargo.isEmpty();}
    boolean out(){return open||moving()||rooms.out();}
    Map<BlockPos,Integer> cargo(){return cargo;}
    boolean returning(){return brake!=Long.MIN_VALUE;}
    private int timeout(){return (returning()?2:1)*plan.duration()+12;}
    // On a veto freeze at the last authorised pose. Ease into reverse
    // without taking one more step into the occupied space.
    private double clock(double now){
        if(!returning()||now<=brake)return now-start;
        double back=now-brake;
        double rewind=back<4?back*back/8:back-2;
        return Math.max(0,Math.min(brake-start,plan.duration())-rewind);
    }
    float position(double now){
        if(!moving())return open?plan.travel():0;
        return plan.stroke(openingTime(now))*plan.travel();
    }
    private double openingTime(double now){return open?plan.duration()-clock(now):clock(now);}
    float roof(double now){return moving()?plan.roof(openingTime(now)):open?1:0;}
    float floor(double now){
        if(!moving())return open?1:0;
        double t=clock(now);
        return CabinMotion.floor(open?plan.duration()-t:t,plan.duration());
    }
    // Latch stroke. Fittings keep their own selected pose.
    float leaf(double now){
        if(!moving())return 0;
        return 40*CabinMotion.fold(clock(now),plan.duration());
    }
    static boolean busy(ServerLevel level,BlockPos pos){
        for(var d:running){
            var s=d.slide;
            if(d.isRemoved()||d.getLevel()!=level||!s.moving()||level.getGameTime()-s.start>s.timeout())continue;
            var rel=pos.subtract(d.getBlockPos());
            if(s.cargo.containsKey(s.plan.home(rel,s.open)))return true;
        }
        return false;
    }
    void write(CompoundTag tag){
        rooms.write(tag);
        if(plan==null)return;
        tag.putByteArray("Rail",plan.encode());
        tag.putBoolean("RailOpen",open);
        if(!moving())return;
        tag.putLong("RailStart",start);
        if(returning())tag.putLong("RailBrake",brake);
        var stock=java.nio.ByteBuffer.allocate(cargo.size()*9);
        cargo.forEach((p,id)->stock.putLong(p.asLong()).put(id.byteValue()));
        tag.putByteArray("RailLoad",stock.array());
    }
    void read(CompoundTag tag,boolean client){
        plan=SlidePlan.decode(tag.getByteArray("Rail"));
        open=plan!=null&&tag.getBoolean("RailOpen");
        rooms.read(tag);
        cargo=Map.of();fixed=Map.of();interrupted=false;brake=Long.MIN_VALUE;
        boolean legacy=!tag.contains("RailLoad");
        var bytes=tag.getByteArray(legacy?"RailStock":"RailLoad");
        int stride=legacy?4:9;
        if(plan==null||bytes.length==0||bytes.length>stride*SlidePlan.LIMIT||bytes.length%stride!=0)return;
        var stock=java.nio.ByteBuffer.wrap(bytes);
        Map<BlockPos,Integer> saved=new LinkedHashMap<>();
        while(stock.hasRemaining()){
            var p=legacy?new BlockPos(stock.get(),stock.get(),stock.get()):BlockPos.of(stock.getLong());
            int id=stock.get()&255;
            if(!plan.contains(p)||id<1||id>(legacy?Loft.LAST:SlidePlan.LAST)||saved.put(p,id)!=null)return;
        }
        start=tag.getLong("RailStart");cargo=saved;
        long stop=tag.getLong("RailBrake");
        if(tag.contains("RailBrake")&&stop>=start&&stop-start<=plan.duration()+12)brake=stop;
        // After a server restart restore only surviving shoes. Never spawn cargo from a tag.
        interrupted=!client;
    }
    private BlockState shoe(int id){
        return Wayfarer.SHOE.defaultBlockState().setValue(SlideRail.Shoe.ID,id);
    }
    private BlockPos home(BlockPos p){return plan.home(p,open);}
    private String clearance(Drive d,ServerPlayer p,LoadedServerShip ship,boolean underway,boolean full){
        var w=p.serverLevel();var keel=d.getBlockPos();
        for(var cell:plan.sweep()){
            var pos=keel.offset(cell);
            if(w.isOutsideBuildHeight(pos)||!w.hasChunkAt(pos)||VSGameUtilsKt.getLoadedShipManagingPos(w,pos)!=ship||
                !w.mayInteract(p,pos))return "滑道越过基地边界";
            var id=cargo.get(home(cell));
            var expected=id==null?Loft.EMPTY:underway?shoe(id):SlidePlan.material(id);
            if(open&&plan.jack(cell)&&w.getBlockState(pos).is(Wayfarer.RISER)&&
                w.getBlockState(keel.offset(plan.foot(cell)).below()).is(Wayfarer.RAIL))
                expected=Wayfarer.RISER.defaultBlockState();
            if(CabinRest.busy(w,pos)||CabinStorage.busy(w,pos))return "请先离开座椅、卧铺或关闭储物柜";
            if(w.getBlockState(pos)!=expected||!Furniture.ready(w,pos))return "滑道有变化 · "+cell.toShortString();
            if(!underway&&expected.getBlock() instanceof Interior.Desk&&ParlorDesk.occupied(w,pos))
                return "有人正在使用书桌，请先收好手边的物品";
            if(full&&id!=null){
                for(var dir:Direction.values()){
                    var n=pos.relative(dir);
                    if(w.isOutsideBuildHeight(n))continue;
                    if(!w.hasChunkAt(n))return "滑道附近尚未加载";
                    var s=w.getBlockState(n);
                    if(!s.isAir()&&!s.is(Wayfarer.HELM)&&!s.is(Wayfarer.SHOE)&&SlidePlan.code(s)<1&&!Loft.fixedStep(s)&&
                        (!s.isCollisionShapeFullBlock(w,n)||s.getBlock() instanceof FallingBlock))
                        return "请移走舱外附着物 · "+n.subtract(keel).toShortString();
                }
            }
            String reason=DeckMount.outside(p,ship,pos,full,"滑道占用",0,1.12);
            if("滑道占用".equals(reason))return "请让开滑道和舱顶 · "+cell.toShortString()+" · 退到固定甲板";
            if(reason!=null)return reason;
        }
        return null;
    }
    void toggle(Drive d,ServerPlayer p){
        var w=p.serverLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
        if(d.terrace.out()){d.say(p,"请先收起露台");return;}
        if(plan==null||moving()||ship==null||!ship.isStatic()||!d.docked()||!p.isAlive()||!p.mayBuild()||
            !d.ownedBy(p)||Drive.aboard(p)!=d||d.patio.out()||d.wings.out()||d.bridge.out()){
            d.say(p,"请由基地主人停稳、退出潜航并收起其他部件");return;
        }
        Assembly.Plan hull;
        try{hull=Assembly.layout(p,d.getBlockPos(),ship);}
        catch(IllegalArgumentException ex){d.say(p,ex.getMessage());return;}
        var survey=plan.survey(Assembly.relative(hull),open);
        if(survey.error()!=null){d.say(p,survey.error());return;}
        if(plan.crosses(d.room)||plan.crosses(hull.room())){
            d.say(p,"滑道穿过密封舱，请调整舱界");return;
        }
        cargo=survey.cargo();
        var fault=clearance(d,p,ship,false,true);
        if(fault!=null){cargo=Map.of();d.say(p,fault);return;}
        fixed=new HashMap<>(hull.blocks());
        for(var cell:cargo.keySet())fixed.remove(d.getBlockPos().offset(plan.at(cell,open)));
        start=w.getGameTime();brake=Long.MIN_VALUE;running.add(d);
        var reserve=new LinkedHashMap<BlockPos,BlockState>();
        cargo.forEach((cell,id)->reserve.put(d.getBlockPos().offset(plan.at(cell,open)),shoe(id)));
        if(!replace(w,reserve)){
            cancel(d,w);d.say(p,"滑轨未能锁定");return;
        }
        sound(d,ship,Wayfarer.PAWL,open?.86f:1.02f);
        d.syncHull();
    }
    static boolean replace(ServerLevel w,Map<BlockPos,BlockState> targets){
        var before=new LinkedHashMap<BlockPos,BlockState>();
        for(var pos:targets.keySet())before.put(pos,w.getBlockState(pos));
        var touched=new ArrayList<BlockPos>();
        try{
            for(var e:targets.entrySet()){
                var pos=e.getKey();
                if(w.getBlockState(pos)!=before.get(pos))throw new IllegalStateException();
                touched.add(pos);
                if(!w.setBlock(pos,e.getValue(),FLAGS)||w.getBlockState(pos)!=e.getValue())throw new IllegalStateException();
            }
            return true;
        }catch(RuntimeException error){
            Collections.reverse(touched);
            for(var pos:touched)if(w.getBlockState(pos)==targets.get(pos))w.setBlock(pos,before.get(pos),FLAGS);
            return false;
        }
    }
    private void clear(Drive d){
        running.remove(d);cargo=Map.of();fixed=Map.of();interrupted=false;brake=Long.MIN_VALUE;
        rooms.settle();d.syncHull();
    }
    private void cancel(Drive d,ServerLevel w){
        rooms.stop();
        cargo.forEach((cell,id)->{
            var pos=d.getBlockPos().offset(plan.at(cell,open));
            if(w.hasChunkAt(pos)&&w.getBlockState(pos)==shoe(id))w.setBlock(pos,SlidePlan.material(id),FLAGS);
        });
        clear(d);
    }
    void reverse(Drive d,LoadedServerShip ship,ServerPlayer pilot,String cause){
        if(!moving()||returning())return;
        rooms.stop();
        brake=d.getLevel().getGameTime();
        d.syncHull();
        sound(d,ship,Wayfarer.BRAKE,1.21f);
        d.say(pilot,cause+" · 正在退回");
    }
    // The fixed deck stays in place. Clocks can move blinds and dim lamps. A
    // planted cutting can ripen. Do not accept harvesting, swapping or rotation.
    static boolean unchanged(BlockState before,BlockState now){
        if(before==now)return true;
        if(before.getBlock()!=now.getBlock())return false;
        if(before.getBlock() instanceof BerryBox){
            var crop=before.getValue(BerryBox.CROP);
            return crop.growing()&&before.setValue(BerryBox.CROP,crop.bloom())==now;
        }
        if(before.getBlock() instanceof Furniture f&&f.kind==Furnishing.BLIND)
            return before.setValue(Furniture.FOLDED,now.getValue(Furniture.FOLDED))==now;
        if(before.getBlock() instanceof Interior.Lamp||before.getBlock() instanceof Furniture f&&
            (f.kind==Furnishing.SCONCE||f.kind==Furnishing.PENDANT))
            return before.setValue(Interior.LIGHT,now.getValue(Interior.LIGHT))==now;
        return before.getBlock() instanceof Valance&&before.setValue(Valance.STAGE,now.getValue(Valance.STAGE))==now;
    }
    void tick(Drive d,ServerLevel w,LoadedServerShip ship,ServerPlayer pilot){
        if(!moving())return;
        long elapsed=w.getGameTime()-start;
        boolean end=elapsed>=plan.duration();
        if(interrupted||pilot==null||!pilot.mayBuild()||!d.docked()||elapsed<0||elapsed>timeout()){
            cancel(d,w);return;
        }
        if(returning()){
            if(clock(w.getGameTime())>0)return;
            sound(d,ship,Wayfarer.CLUTCH,.89f);
            cancel(d,w);
            d.say(pilot,"已退回原位 · 让出滑道后可重试");
            return;
        }
        if(!end&&elapsed%3!=0)return;
        var fault=clearance(d,pilot,ship,true,end);
        if(fault!=null){reverse(d,ship,pilot,fault);return;}
        if(!end)return;
        for(var e:fixed.entrySet()){
            if(!w.hasChunkAt(e.getKey())||!unchanged(e.getValue(),w.getBlockState(e.getKey()))){
                reverse(d,ship,pilot,"滑轨或固定结构发生变化");return;
            }
        }
        var after=new LinkedHashMap<BlockPos,BlockState>();
        cargo.forEach((cell,id)->after.put(d.getBlockPos().offset(plan.at(cell,open)),Loft.EMPTY));
        cargo.forEach((cell,id)->after.put(d.getBlockPos().offset(plan.at(cell,!open)),SlidePlan.material(id)));
        // Include the captive heads in the same rollback as the room.
        // Only a real rail can lift, and only under a vacated solid plank.
        if(!open)for(var e:cargo.entrySet()){
            var cell=e.getKey();
            if(!plan.vacated(cell))continue;
            var pos=d.getBlockPos().offset(cell);
            if(fixed.getOrDefault(pos.below(),Loft.EMPTY).is(Wayfarer.RAIL)&&
                SlidePlan.material(e.getValue()).isCollisionShapeFullBlock(w,pos))
                for(int i=0;i<(plan.vertical()?plan.travel():1);i++)
                    after.put(pos.above(i),Wayfarer.RISER.defaultBlockState());
        }
        if(open)for(var cell:plan.sweep())if(plan.jack(cell)){
            var pos=d.getBlockPos().offset(cell);
            if(w.getBlockState(pos).is(Wayfarer.RISER))after.putIfAbsent(pos,Loft.EMPTY);
        }
        if(!replace(w,after)){reverse(d,ship,pilot,"未能锁定");return;}
        open=!open;
        String receipt=plan.title()+(open?"已展开 · 现在可以入舱":"已归位");
        sound(d,ship,Wayfarer.CLUTCH,1.12f);
        clear(d);
        for(var pos:after.keySet()){
            w.blockUpdated(pos,Wayfarer.SHOE);
            w.getBlockState(pos).updateNeighbourShapes(w,pos,Block.UPDATE_CLIENTS);
        }
        d.say(pilot,receipt);
    }
    private void sound(Drive d,LoadedServerShip ship,SoundEvent sound,float pitch){
        var pos=d.getBlockPos().offset(plan.low());
        var high=d.getBlockPos().offset(plan.high());
        var side=plan.face();
        var step=position(d.getLevel().getGameTime());
        var v=ship.getShipToWorld().transformPosition(new Vector3d(
            .5*(pos.getX()+high.getX()+1)+side.getStepX()*step,pos.getY()+side.getStepY()*step,
            .5*(pos.getZ()+high.getZ()+1)+side.getStepZ()*step));
        d.getLevel().playSound(null,v.x,v.y,v.z,sound,SoundSource.BLOCKS,sound==Wayfarer.CLUTCH?.25f:.17f,pitch);
    }
}
