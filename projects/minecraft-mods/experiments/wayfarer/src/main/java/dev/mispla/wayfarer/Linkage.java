package dev.mispla.wayfarer;

import dev.mispla.wayfarer.mixin.ContainerLockAccess;
import dev.mispla.wayfarer.mixin.ContainerLootAccess;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.IntPredicate;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import static dev.mispla.wayfarer.Shuttle.Unit;

/** Teach the idle pose by example, then play outward in order and home in reverse.
 * One root issues orders. A missing reciprocal link pauses rather than skipping a step. */
final class Linkage {
    enum Job { IDLE, OUT, SERVE, BACK, PARK }
    enum Signal {
        PULSE, RETRACT, EXTEND;
        Signal next(){return switch(this){case PULSE->RETRACT;case RETRACT->EXTEND;case EXTEND->PULSE;};}
        String hint(){
            return switch(this){
                case PULSE->"按钮模式 · 每次通电切换开合";
                case RETRACT->"下次通电收回，断电伸出 · 再点可反向";
                case EXTEND->"下次通电伸出，断电收回 · 再点恢复按钮";
            };
        }
        Job target(boolean power,boolean rest,Job current,boolean paused,boolean loaded){
            if(this==PULSE||current==Job.PARK||paused||loaded||current==Job.SERVE)return current;
            boolean extended=(this==EXTEND)==power;
            return extended==rest?Job.BACK:Job.OUT;
        }
    }
    // The ruler has just one starting point, even when changing tools mid-link.
    // A replacement block at the same coordinates is never the original endpoint.
    private record Pick(WeakReference<BlockEntity> source,long tick) {}
    private static final Map<ServerPlayer,Pick> picks=new WeakHashMap<>();

    static void start(ServerPlayer p,BlockEntity from){
        picks.put(p,new Pick(new WeakReference<>(from),p.serverLevel().getGameTime()));
    }
    static BlockEntity take(ServerPlayer p){
        var pick=picks.remove(p);
        if(pick==null)return null;
        var w=p.serverLevel();
        var start=pick.source.get();
        long age=w.getGameTime()-pick.tick;
        if(age<0||age>=1200||start==null||start.isRemoved()||start.getLevel()!=w)return null;
        var pos=start.getBlockPos();
        return w.hasChunkAt(pos)&&w.getBlockEntity(pos)==start?start:null;
    }

    private static Unit neighbor(Unit u,boolean forward){
        var delta=forward?u.after:u.before;
        if(delta==null||delta.distSqr(BlockPos.ZERO)>16*16)return null;
        var pos=u.getBlockPos().offset(delta);
        var w=u.getLevel();
        if(!ShuttleSpace.local(w,u.getBlockPos(),pos)||!(w.getBlockEntity(pos) instanceof Unit v))return null;
        return delta.multiply(-1).equals(forward?v.before:v.after)?v:null;
    }
    private static List<Unit> chain(Unit u){
        var found=new HashSet<Unit>();
        while(u!=null&&u.before!=null&&found.add(u))u=neighbor(u,false);
        if(u==null||u.before!=null)return List.of();
        found.clear();
        var steps=new ArrayList<Unit>();
        while(u!=null&&found.add(u)){
            steps.add(u);
            if(u.after==null)return steps;
            u=neighbor(u,true);
        }
        return List.of();
    }
    static boolean idle(Unit u){
        var group=chain(u);
        return !group.isEmpty()&&group.stream().allMatch(v->v.job==Job.IDLE&&!v.moving());
    }
    static boolean stow(ServerPlayer player,Unit u){
        var w=u.getLevel();
        if(w==null||w!=player.serverLevel()||!player.mayBuild()||player.isSpectator())return false;
        var all=chain(u);
        if(all.isEmpty()||all.stream().anyMatch(v->!w.mayInteract(player,v.getBlockPos())))return false;
        if(all.get(0).job==Job.PARK||all.stream().allMatch(v->v.parked&&v.stowed()))return true;
        for(var v:all)v.latch(true);
        job(all.get(0),Job.PARK);
        return true;
    }
    static void select(ServerPlayer p,Unit u,BlockEntity origin){
        var w=u.getLevel();var pos=u.getBlockPos();
        if(p.isShiftKeyDown()){
            u.hint(p,u.requestStow(p)?"全组收妥后暂停进料 · 空手轻点恢复":"连接中断或受保护 · 请检查联动");return;
        }
        if(!(origin instanceof Unit first)){
            start(p,u);
            u.hint(p,"先动这一座 · 再点下一座，重复点这里解除连接");return;
        }
        var from=first.getBlockPos();
        if(first==u){
            if(u.moving()){u.hint(p,"等机构停下再拆联动");return;}
            for(boolean forward:new boolean[]{true,false}){
                var v=neighbor(u,forward);
                if(v==null)continue;
                if(!w.mayInteract(p,v.getBlockPos())||v.moving()){u.hint(p,"相邻机座正忙或受保护");return;}
            }
            var left=neighbor(u,false);var right=neighbor(u,true);
            if(left!=null){left.after=null;left.latch(false);}
            if(right!=null){right.before=null;right.latch(false);}
            u.before=null;u.after=null;u.job=Job.IDLE;u.rest=false;u.block(null);u.latch(false);
            u.hint(p,"已解除这座的前后联动");return;
        }
        if(pos.distSqr(from)>16*16||!ShuttleSpace.local(w,pos,from)||!w.mayInteract(p,from)){
            u.hint(p,"两座需在同一空间，相距不超过 16 格");return;
        }
        var left=chain(first);var right=chain(u);
        if(first.after!=null||u.before!=null||left.contains(u)||!idle(first)||!idle(u)){
            u.hint(p,"请从末座连到另一组首座 · 连点同座可拆开");return;
        }
        var all=new ArrayList<>(left);all.addAll(right);
        if(all.stream().anyMatch(v->!w.mayInteract(p,v.getBlockPos())||!v.gate()&&v.extended())){
            u.hint(p,"请先收回托盘，确认每座都能操作");return;
        }
        first.after=pos.subtract(from);u.before=from.subtract(pos);
        for(var v:all){v.rest=v.extended();v.latch(false);}
        u.hint(p,"已记住现在的位置 · 空手点任一座，依次动作、倒序复位");
    }
    private static void job(Unit root,Job next){root.job=next;root.setChanged();}
    static String relative(Direction face,BlockPos delta){
        int along=delta.getX()*face.getStepX()+delta.getZ()*face.getStepZ();
        int dy=delta.getY();
        String where="机座";
        if(along!=0)where+=(along>0?"前方 ":"后方 ")+Math.abs(along)+" 格";
        if(dy!=0)where+=(dy>0?"上方 ":"下方 ")+Math.abs(dy)+" 格";
        return where;
    }
    static String order(Unit u,boolean manual){
        var group=chain(u);
        if(group.isEmpty())return "连接中断 · 等待加载，或用联动尺连点同座解除";
        var root=group.get(0);
        for(var v:group)if(v.blockedAt()!=null){
            if(v.awaitingBin())return "沿途接不了货 · 检查盘下容器的留样和空位，潜行空手退回";
            return "等候 "+v.location(v.blockedAt())+" · 清障后续行，潜行空手退回";
        }
        if(root.job!=Job.IDLE||group.stream().anyMatch(Unit::moving))return "运行中 · 潜行空手可退回";
        if(root.parked){
            if(!manual)return "已暂停进料";
            for(var v:group)v.latch(false);
            job(root,Job.BACK);
            return "恢复初始姿势和自动进料";
        }
        boolean returning=group.stream().allMatch(v->v.extended()!=v.rest);
        if(!returning)for(var v:group)v.latch(false);
        job(root,returning?Job.BACK:Job.OUT);
        return returning?"倒序收回":"依次动作 · 潜行空手可取回或调行程";
    }
    // Follow power transitions. Neither active transfers nor a parking command may be preempted.
    static boolean follow(Unit gate,Signal mode,boolean power){
        var group=chain(gate);
        if(group.isEmpty())return false;
        var root=group.get(0);
        var next=mode.target(power,gate.rest,root.job,group.stream().anyMatch(v->v.parked),
                group.stream().anyMatch(v->!v.empty()));
        if(root.job!=next)job(root,next);
        return true;
    }
    static void startFeed(Unit u){
        if(idle(u))order(u,false);
    }
    // Reverse a completed empty stroke. A delivery waiting for its last recipient
    // still owns the whole chain, even if this particular tray looks empty.
    static boolean sendBack(ServerPlayer p,Unit tray){
        var group=chain(tray);
        if(group.isEmpty()||tray.gate()||!tray.extended())return false;
        var w=p.serverLevel();
        for(var v:group){
            if(!v.atEmptyStop()||v.getLevel()!=w||!w.mayInteract(p,v.getBlockPos()))return false;
            for(var cell:v.sweep())
                if(!ShuttleSpace.local(w,v.getBlockPos(),cell)||!w.mayInteract(p,cell))return false;
        }
        job(group.get(0),Job.BACK);
        return true;
    }
    static String returnHome(Unit u){
        var group=chain(u);
        if(group.isEmpty())return "连接中断 · 等待加载，或用联动尺连点同座解除";
        var root=group.get(0);
        if(root.job!=Job.PARK)job(root,Job.BACK);
        return "正在退回 · 遇阻先清路";
    }
    static void advance(Unit root){
        var group=chain(root);
        if(group.isEmpty())return;
        if(root.job==Job.SERVE){
            if(root.getLevel().getGameTime()%4!=0)return;
            for(var u:group)if(!u.unload())return;
            job(root,Job.BACK);
            return;
        }
        boolean back=root.job==Job.BACK||root.job==Job.PARK;
        for(int n=0;n<group.size();n++){
            Unit u=group.get(back?group.size()-1-n:n);
            if(!u.drive(root.job!=Job.PARK&&back==u.rest))return;
        }
        boolean cargo=!back&&group.stream().anyMatch(u->!u.gate()&&!u.empty());
        job(root,cargo?Job.SERVE:Job.IDLE);
    }

    /** 1-based ports. Advance the cursor only on a successful handoff. */
    static int nextStop(int length,int last,IntPredicate available){
        for(int i=0;i<length;i++){
            int n=1+(last+i)%length;
            if(available.test(n))return n;
        }
        return 0;
    }

    // Vanilla getItem can unpack loot before a slide has even reserved its path.
    // Check again at handoff: the same block entity can acquire a lock in transit.
    static boolean sealed(BaseContainerBlockEntity box){
        if(box instanceof ContainerLockAccess locked){
            if(!locked.wayfarer$lockKey().unlocksWith(ItemStack.EMPTY))return true;
            return box instanceof ContainerLootAccess loot&&loot.wayfarer$lootTable()!=null;
        }
        // Plain JVM checks run without the loader's field accessors.
        var tag=box.saveWithoutMetadata();
        return tag.contains("LootTable")||tag.contains("Lock");
    }
    static int receiver(Container box,ItemStack item,Direction side){
        if(item.isEmpty()||item.getCount()!=1)return -1;
        if(box instanceof BaseContainerBlockEntity block&&sealed(block))return -1;
        WorldlyContainer sided=box instanceof WorldlyContainer wc?wc:null;
        int[] slots=sided==null?null:sided.getSlotsForFace(side);
        // Save empty barrel slots for the next different item. Other inventories may depend on port order.
        boolean consolidate=box.getClass()==BarrelBlockEntity.class&&item.isStackable();
        int empty=-1;
        for(int n=0;n<(slots==null?box.getContainerSize():slots.length);n++){
            int i=slots==null?n:slots[n];
            if(i<0||i>=box.getContainerSize()||!box.canPlaceItem(i,item)
                    ||sided!=null&&!sided.canPlaceItemThroughFace(i,item,side))continue;
            var existing=box.getItem(i);
            if(!existing.isEmpty()&&!ItemStack.isSameItemSameTags(existing,item))continue;
            if(existing.getCount()>=Math.min(box.getMaxStackSize(),item.getMaxStackSize()))continue;
            if(consolidate&&existing.isEmpty()){
                if(empty<0)empty=i;
                continue;
            }
            return i;
        }
        return empty;
    }
    /** Recheck the actual destination at arrival. A preview never reserves an inventory slot. */
    static boolean deposit(Container box,ItemStack item,Direction side){
        int i=receiver(box,item,side);
        if(i<0)return false;
        var result=item.copyWithCount(box.getItem(i).getCount()+1);
        if(box instanceof PatternPress.Bed bed)bed.delivered(i,side,result);
        else box.setItem(i,result);
        if(box instanceof Carousel.Wheel wheel)wheel.showReceipt(i);
        box.setChanged();
        return true;
    }
}
