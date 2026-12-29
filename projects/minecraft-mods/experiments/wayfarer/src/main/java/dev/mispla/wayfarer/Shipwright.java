package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** The server owns both the material ledger and the survey. Never accept an absolute build target. */
final class Shipwright {
    private static void check(boolean ok,String reason){if(!ok)throw new IllegalArgumentException(reason);}
    static void build(ServerPlayer p,Assembly.Plan plan,Map<BlockPos,BlockState> changes,boolean aboard) {
        var w=p.serverLevel();
        var keel=plan.origin();
        var ship=aboard?VSGameUtilsKt.getLoadedShipManagingPos(w,keel):null;
        check(!aboard||ship!=null,"基地尚未就绪");
        var local=new LinkedHashMap<BlockPos,BlockState>();
        plan.blocks().forEach((pos,s)->local.put(pos.subtract(keel),s));
        var draft=new Loft(local);
        var problem=draft.stage(changes);
        check(problem==null,problem);
        problem=draft.problem();
        check(problem==null,problem);
        var drive=aboard&&w.getBlockEntity(keel) instanceof Drive d?d:null;
        var rig=RigPlan.survey(draft.model);
        var mode=drive==null?Hull.Mode.LAND:drive.form();
        var hit=rig.inspect(draft.model::containsKey,mode,mode);
        if(hit!=null)throw new IllegalArgumentException(hit.message());
        if(drive!=null)rig.requireSpace(w,ship,keel,mode,drive.rig);
        var slots=p.getInventory().items;
        var quote=p.isCreative()?null:draft.quote(slots);
        if(quote!=null)check(quote.fault()==null,quote.fault());
        var before=new LinkedHashMap<BlockPos,BlockState>();
        var after=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:draft.changes().entrySet()){
            var rel=e.getKey();
            var pos=keel.offset(rel);
            var old=draft.original(rel);
            var next=e.getValue();
            check(!w.isOutsideBuildHeight(pos)&&w.hasChunkAt(pos)&&w.getBlockState(pos)==old
                    && Furniture.ready(w,pos)&&!CabinRest.busy(w,pos)&&!CabinStorage.busy(w,pos),"施工处已经变化，请重读蓝图");
            check(old==Loft.EMPTY||old.getDestroySpeed(w,pos)>=0,"方块受保护");
            if(old.getBlock() instanceof Interior.Desk)check(!ParlorDesk.occupied(w,pos),"有人正在使用书桌");
            var area=aboard?DeckMount.footprint(ship,pos,0,1):new AABB(pos).deflate(.002);
            if(aboard){
                check(VSGameUtilsKt.getLoadedShipManagingPos(w,pos)==ship,"超出本船已加载范围");
                String fault=DeckMount.terrain(p,area);
                check(fault==null,fault);
            }else check(w.getWorldBorder().isWithinBounds(pos)&&w.mayInteract(p,pos)
                && !VSGameUtilsKt.isBlockInShipyard(w,pos),"施工区域不可用");
            for(var other:VSGameUtilsKt.getShipsIntersecting(w,area))
                check(ship!=null&&other.getId()==ship.getId(),"施工区域与其他基地重叠");
            if(next==Loft.EMPTY)area=area.expandTowards(0,.14,0);
            check(w.getEntities((net.minecraft.world.entity.Entity)null,area,x->!x.isSpectator()).isEmpty(),
                "施工处有人或物品  ·  "+rel.toShortString());
            for(var dir:Direction.values()){
                var n=pos.relative(dir);
                if(w.isOutsideBuildHeight(n))continue;
                check(w.hasChunkAt(n),"施工边缘尚未加载");
                var adjacent=w.getBlockState(n);
                if(adjacent.isAir())continue;
                check(plan.blocks().containsKey(n),"请与周围建筑断开连接");
                // A removal must not pop a torch, sign, door or other attached block.
                if(old!=Loft.EMPTY&&(next==Loft.EMPTY||!next.isCollisionShapeFullBlock(w,pos)))check(Loft.code(adjacent)>0||Loft.fixedStep(adjacent)||adjacent.isCollisionShapeFullBlock(w,n)
                    && !(adjacent.getBlock() instanceof FallingBlock),"请先移开旁边的附着物");
            }
            before.put(pos,old);after.put(pos,next);
        }
        boolean sealed=plan.room().valid() && plan.room().inspect(w,keel)==null;
        var debited=new LinkedHashMap<Integer,ItemStack>();
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
        var written=new ArrayList<BlockPos>();
        try {
            for(var e:after.entrySet()){
                var at=e.getKey();
                check(w.getBlockState(at)==before.get(at),"施工过程中现场有变化");
                written.add(at);
                check(w.setBlock(at,e.getValue(),flags)&&w.getBlockState(at)==e.getValue(),"基地写入失败");
            }
            if(sealed)check(plan.room().inspect(w,keel)==null,"这次拆除会破坏密封舱");
            if(quote!=null)for(int i=0;i<slots.size();i++){
                var stack=quote.slots().get(i);
                if(!ItemStack.matches(stack,slots.get(i))){
                    debited.put(i,slots.get(i));
                    slots.set(i,stack);
                }
            }
        }catch(RuntimeException failure){
            debited.forEach(slots::set);
            Collections.reverse(written);
            for(var pos:written)if(w.getBlockState(pos)==after.get(pos))w.setBlock(pos,before.get(pos),flags);
            throw failure;
        }
        if(drive!=null&&!drive.rig.equals(rig)){
            drive.rig=rig;
            drive.syncHull();
        }
        if(!debited.isEmpty()){
            p.getInventory().setChanged();
            p.inventoryMenu.broadcastChanges();
        }
        // Delay neighbor signals until the whole connected structure has been placed.
        for(var pos:after.keySet()){
            w.blockUpdated(pos,before.get(pos).getBlock());
            after.get(pos).updateNeighbourShapes(w,pos,Block.UPDATE_CLIENTS);
        }
    }
}
