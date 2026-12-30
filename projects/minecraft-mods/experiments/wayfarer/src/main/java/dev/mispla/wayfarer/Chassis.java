package dev.mispla.wayfarer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Find mounting rows at keel height, independent of roof, room and extended rail bounds.
 * Cosmetic units share the motor's gearing. They are never placed in a player's build. */
final class Chassis {
    record Row(int left,int right,int z){}
    private long next;
    private List<Row> rows=List.of();
    List<Row> mounts(Level world,BlockPos base){
        long time=world.getGameTime();
        if(time<next && next-time<=40)return rows;
        next=time+40;
        var at=new BlockPos.MutableBlockPos();
        var ship=org.valkyrienskies.mod.common.VSGameUtilsKt.getLoadedShipManagingPos(world,base);
        var box=ship==null?null:ship.getShipAABB();
        if(box==null)return rows=List.of();
        rows=find(box.minX()-base.getX(),box.maxX()-base.getX(),box.minZ()-base.getZ(),box.maxZ()-base.getZ(),(x,z)->{
            at.setWithOffset(base,x,0,z);
            if(!world.hasChunkAt(at))return false;
            var s=world.getBlockState(at);
            return !s.isAir() && !s.is(Wayfarer.STEP) && !s.is(Wayfarer.LEAF) &&
                !s.is(Wayfarer.WING) && !s.is(Wayfarer.PANE);
        });
        return rows;
    }
    static List<Row> find(int x0,int x1,int z0,int z1,BiPredicate<Integer,Integer> floor){
        var all=new ArrayList<Row>();
        for(int z=z0;z<z1;z++){
            int left=x0,right=x1-1;
            while(left<right&&!floor.test(left,z))left++;
            while(right>left&&!floor.test(right,z))right--;
            if(right-left>=2)all.add(new Row(left,right,z));
        }
        if(all.isEmpty())return List.of();
        var middle=all.get(all.size()/2);
        var first=all.get(0);var last=all.get(all.size()-1);
        int length=last.z-first.z;
        if(length<4)return List.of(middle);
        // Inset wheels from bumpers, but keep enough space for both rotors to tilt.
        int inset=Math.min(3,(length-4)/2);
        var front=first;var rear=last;
        for(var r:all){
            if(r.z<=first.z+inset)front=r;
            if(r.z>=last.z-inset){rear=r;break;}
        }
        return List.of(front,rear);
    }
}
