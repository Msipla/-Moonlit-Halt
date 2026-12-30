package dev.mispla.wayfarer;

import java.nio.ByteBuffer;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** The original rail controller moves one room at a time. All other rooms
 * are real, editable construction at a locked stop, never a stored inventory. */
final class Cabins {
    static final int TOGGLE=0, OPEN=1, CLOSE=2, FORGET=3;
    private final Slide active;
    private final Map<SlidePlan,Boolean> parked=new LinkedHashMap<>();
    private final Deque<SlidePlan> queue=new ArrayDeque<>();
    private boolean opening;

    Cabins(Slide slide){active=slide;}
    boolean multiple(){return !parked.isEmpty();}
    boolean out(){return parked.containsValue(true);}
    boolean open(SlidePlan plan){return plan.equals(active.plan)?active.open:Boolean.TRUE.equals(parked.get(plan));}
    boolean known(SlidePlan plan){return plan.equals(active.plan)||parked.containsKey(plan);}
    List<SlidePlan> plans(){
        var result=new ArrayList<>(parked.keySet());
        if(active.plan!=null)result.add(active.plan);
        result.sort(Comparator.comparing(SlidePlan::low));
        return result;
    }
    SlidePlan at(BlockPos bearing){
        var floor=bearing.above();
        for(var plan:plans())if(plan.low().getY()==floor.getY()&&plan.contains(floor))return plan;
        return null;
    }
    void write(CompoundTag tag){
        if(parked.isEmpty()){tag.remove("Berths");return;}
        var buf=ByteBuffer.allocate(parked.size()*(SlidePlan.BYTES+1));
        parked.forEach((p,open)->buf.put(p.encode()).put((byte)(open?1:0)));
        tag.putByteArray("Berths",buf.array());
    }
    void read(CompoundTag tag){
        queue.clear();parked.clear();
        var buf=ByteBuffer.wrap(tag.getByteArray("Berths"));
        var bytes=new byte[SlidePlan.BYTES];
        while(buf.remaining()>=bytes.length+1){
            buf.get(bytes);
            var plan=SlidePlan.decode(bytes);
            boolean open=buf.get()!=0;
            if(plan!=null&&!plan.equals(active.plan))parked.put(plan,open);
        }
    }
    private void select(SlidePlan plan){
        if(plan.equals(active.plan))return;
        if(active.plan!=null)parked.put(active.plan,active.open);
        active.open=Boolean.TRUE.equals(parked.remove(plan));
        active.plan=plan;
    }
    // Keep the ordinary single "stow" button pointing to an open room.
    void settle(){
        if(active.open||active.moving())return;
        SlidePlan pick=null;
        for(var e:parked.entrySet())if(e.getValue())pick=e.getKey();
        if(pick==null&&active.plan==null&&!parked.isEmpty())pick=parked.keySet().iterator().next();
        if(pick!=null)select(pick);
    }
    void remove(SlidePlan plan){
        if(plan.equals(active.plan)){active.plan=null;active.open=false;}
        else parked.remove(plan);
        settle();
    }
    void fit(SlidePlan plan,BlockPos rail){
        var prior=at(rail);
        for(var other:plans()){
            if(other.equals(prior))continue;
            if(plan.low().getX()<=other.high().getX()&&plan.high().getX()>=other.low().getX()
                &&plan.low().getY()<=other.high().getY()&&plan.high().getY()>=other.low().getY()
                &&plan.low().getZ()<=other.high().getZ()&&plan.high().getZ()>=other.low().getZ())
                throw new IllegalArgumentException("已框入"+other.title()+" · "+other.low().toShortString());
        }
        if(prior!=null)remove(prior);
        select(plan);
    }

    void stop(){queue.clear();}
    void order(Drive d,ServerPlayer p,SlidePlan plan,int action){
        if(!known(plan)||active.moving()||d.terrace.out()||!d.docked()||!p.mayBuild()||
            !d.ownedBy(p)||!p.isAlive()||Drive.aboard(p)!=d||d.patio.out()||d.wings.out()||d.bridge.out())return;
        queue.clear();
        if(action==FORGET){
            if(open(plan)){d.say(p,"请先收回这一间");return;}
            remove(plan);d.syncHull();d.say(p,"已撤销这一间的定程，建筑保留");return;
        }
        opening=action==OPEN||action==TOGGLE&&!open(plan);
        if(action==TOGGLE)queue.add(plan);
        else if(action==OPEN||action==CLOSE){
            var list=plans();
            if(!opening)Collections.reverse(list);
            queue.addAll(list);
        }
        advance(d,p);
    }
    void advance(Drive d,ServerPlayer p){
        if(active.moving()||queue.isEmpty())return;
        if(p==null){queue.clear();return;}
        while(!queue.isEmpty()){
            var plan=queue.removeFirst();
            if(!known(plan)){queue.clear();return;}
            if(open(plan)==opening)continue;
            select(plan);
            active.toggle(d,p);
            if(!active.moving()){queue.clear();settle();d.syncHull();}
            return;
        }
    }
}
