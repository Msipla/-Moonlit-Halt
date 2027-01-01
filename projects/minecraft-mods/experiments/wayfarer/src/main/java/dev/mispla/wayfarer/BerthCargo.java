package dev.mispla.wayfarer;

import dev.mispla.wayfarer.BerthLamp.Lens;
import java.util.UUID;
import net.fabricmc.fabric.api.transfer.v1.item.*;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.*;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import static dev.mispla.wayfarer.BerthLamp.FACING;

/** Quay to ship. No inventory of its own, no pending deliveries or chunk tickets. */
public final class BerthCargo {
    public interface Seal { UUID wayfarer$seal(boolean stamp); }
    private final UUID owner,seal;
    private final BlockPos offset;
    // Only the quay holds a destination. Several ports can supply the same vessel.
    private UUID target;
    // A sample is a filter and a count, never an item to return or drop.
    private ItemStack request=ItemStack.EMPTY;
    private long shipId=-1;

    private BerthCargo(UUID owner,UUID seal,BlockPos offset){
        this.owner=owner;this.seal=seal;this.offset=offset;
    }
    // Only the public label goes to the HUD. No player, barrel ID, destination or sample NBT.
    void label(CompoundTag tag){
        tag.putBoolean("Assigned",true);
        tag.putBoolean("Routed",target!=null);
        tag.putInt("Quota",request.getCount());
    }
    void save(CompoundTag tag){
        var n=new CompoundTag();
        n.putUUID("Owner",owner);
        n.putUUID("Seal",seal);
        n.put("Offset",NbtUtils.writeBlockPos(offset));
        if(target!=null){n.putUUID("Target",target);n.putLong("Ship",shipId);}
        if(!request.isEmpty())n.put("Request",request.save(new CompoundTag()));
        tag.put("Freight",n);
    }
    static BerthCargo read(CompoundTag tag){
        var n=tag.getCompound("Freight");
        if(!n.hasUUID("Owner")||!n.hasUUID("Seal"))return null;
        var delta=NbtUtils.readBlockPos(n.getCompound("Offset"));
        if(!near(delta))return null;
        var cargo=new BerthCargo(n.getUUID("Owner"),n.getUUID("Seal"),delta);
        if(n.hasUUID("Target")&&n.contains("Ship",Tag.TAG_LONG)){
            cargo.target=n.getUUID("Target");cargo.shipId=n.getLong("Ship");
        }
        if(n.contains("Request")){
            cargo.request=ItemStack.of(n.getCompound("Request"));
            if(cargo.request.isEmpty()||cargo.request.getCount()>cargo.request.getMaxStackSize())return null;
        }
        return cargo;
    }
    private static boolean near(BlockPos delta){
        return !delta.equals(BlockPos.ZERO)&&delta.distSqr(BlockPos.ZERO)<=36;
    }
    private static void hint(ServerPlayer p,String key){
        p.displayClientMessage(Component.translatable("message.wayfarer.berth."+key),true);
    }
    private static boolean canSet(ServerPlayer p,Lens lamp){
        var w=p.serverLevel();
        var pos=lamp.getBlockPos();
        if(!p.mayBuild()||!Interior.inReach(p,pos)||!w.mayInteract(p,pos)
                ||lamp.cargo!=null&&!p.getUUID().equals(lamp.cargo.owner))return false;
        if(!VSGameUtilsKt.isBlockInShipyard(w,pos))return true;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,pos);
        return ship!=null&&DeckMotion.moored(w,ship)&&DeckMotion.drive(w,ship).ownedBy(p);
    }
    static void request(ServerPlayer p,Lens lamp){
        Linkage.take(p);
        if(lamp.cargo==null||!VSGameUtilsKt.isBlockInShipyard(p.serverLevel(),lamp.getBlockPos())){
            hint(p,"ship_only");return;
        }
        if(!canSet(p,lamp)){
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),lamp.getBlockPos());
            boolean underway=p.getUUID().equals(lamp.cargo.owner)&&ship!=null&&!ship.isStatic();
            hint(p,underway?"underway":"denied");return;
        }
        var item=p.getOffhandItem();
        lamp.cargo.request=item.copy();
        lamp.cargoChanged();
        if(item.isEmpty())hint(p,"all");
        else p.displayClientMessage(Component.translatable("message.wayfarer.berth.until",
            item.getHoverName(),item.getCount()),true);
    }

    static boolean needs(Container dest,ItemStack request){
        if(request.isEmpty())return true;
        int wanted=request.getCount();
        for(int slot=0;slot<dest.getContainerSize();slot++){
            var item=dest.getItem(slot);
            if(ItemStack.isSameItemSameTags(item,request))wanted-=item.getCount();
            if(wanted<=0)return false;
        }
        return true;
    }

    static void select(ServerPlayer p,Lens lamp){
        var prev=Linkage.take(p);
        if(!canSet(p,lamp)){hint(p,"denied");return;}
        if(prev==lamp){
            lamp.cargo=null;lamp.cargoChanged();hint(p,"off");return;
        }
        if(prev instanceof Lens first){
            var w=p.serverLevel();
            var deck=VSGameUtilsKt.isBlockInShipyard(w,first.getBlockPos())?first:lamp;
            var pier=deck==first?lamp:first;
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,deck.getBlockPos());
            if(ship==null||VSGameUtilsKt.isBlockInShipyard(w,pier.getBlockPos())
                    ||!deck.facing(pier)||!p.mayBuild()||!w.mayInteract(p,first.getBlockPos())
                    ||!DeckMotion.moored(w,ship)||!DeckMotion.drive(w,ship).ownedBy(p)
                    ||barrel(p,deck)==null||barrel(p,pier)==null){
                hint(p,"pair");return;
            }
            pier.cargo.target=deck.cargo.seal;
            pier.cargo.shipId=ship.getId();
            pier.cargoChanged();hint(p,"on");return;
        }
        Linkage.start(p,lamp);
        hint(p,lamp.cargo==null?"select":"change");
    }
    static void attach(ServerPlayer p,BarrelBlockEntity box){
        if(!(Linkage.take(p) instanceof Lens lamp)){hint(p,"first");return;}
        var w=p.serverLevel();
        var pos=box.getBlockPos();
        var delta=pos.subtract(lamp.getBlockPos());
        if(!canSet(p,lamp)||!near(delta)||!ShuttleSpace.local(w,lamp.getBlockPos(),pos)
                ||!Interior.inReach(p,pos)||!w.mayInteract(p,pos)||Linkage.sealed(box)||!box.canOpen(p)
                ||box.getBlockState().getValue(BarrelBlock.FACING)!=lamp.getBlockState().getValue(FACING)
                ||!(box instanceof Seal token)){hint(p,"invalid");return;}
        UUID id=token.wayfarer$seal(true);
        if(id==null){hint(p,"invalid");return;}
        lamp.cargo=new BerthCargo(p.getUUID(),id,delta);
        lamp.cargoChanged();hint(p,VSGameUtilsKt.isBlockInShipyard(w,pos)?"aboard":"attached");
    }
    // A lamp polls without a player click. Never use a held key or ring the vanilla lock alarm.
    private static BarrelBlockEntity barrel(ServerPlayer p,Lens lamp){
        var w=p.serverLevel();
        var c=lamp.cargo;
        if(c==null||!c.owner.equals(p.getUUID())||lamp.isRemoved()||lamp.getLevel()!=w)return null;
        var lampPos=lamp.getBlockPos();
        var pos=lampPos.offset(c.offset);
        if(!ShuttleSpace.local(w,lampPos,pos)||!w.mayInteract(p,lampPos)||!w.mayInteract(p,pos)
                ||!(w.getBlockEntity(pos) instanceof BarrelBlockEntity box)||box.isRemoved()
                ||!(box instanceof Seal stamp)||!c.seal.equals(stamp.wayfarer$seal(false))
                ||box.getBlockState().getValue(BarrelBlock.OPEN)
                ||box.getBlockState().getValue(BarrelBlock.FACING)!=lamp.getBlockState().getValue(FACING)
                ||Linkage.sealed(box)||!box.canOpen(p))return null;
        return box;
    }

    // Optical contact tolerates drift. The actual barrel mouths must line up more closely.
    static boolean aligned(double gap,double side,double height,double dot){
        return gap>=1.75&&gap<=8&&Math.abs(side)<=.75&&Math.abs(height)<=.75&&dot<-.97;
    }
    // Result of the existing transfer attempt. No second transaction or inventory scan.
    enum Result {
        IDLE, PAIR, BARRELS, ENOUGH, STOCK, ALIGN, BLOCKED, SPACE, MOVED;
        private static final Result[] ALL=values();
        static Result read(int value){return value>0&&value<ALL.length?ALL[value]:IDLE;}
    }

    private static Result laneProblem(ServerLevel w,LoadedServerShip ship,BarrelBlockEntity from,BarrelBlockEntity to){
        var mat=ship.getShipToWorld();
        var q=to.getBlockPos();
        var face=to.getBlockState().getValue(BarrelBlock.FACING);
        var bow=mat.transformDirection(new Vector3d(face.getStepX(),0,face.getStepZ()));
        var point=mat.transformPosition(new Vector3d(q.getX()+.5,q.getY()+.5,q.getZ()+.5));
        var inland=from.getBlockState().getValue(BarrelBlock.FACING);
        var a=Vec3.atCenterOf(from.getBlockPos());
        var b=new Vec3(point.x,point.y,point.z);
        var delta=b.subtract(a);
        var normal=Vec3.atLowerCornerOf(inland.getNormal());
        if(!aligned(delta.dot(normal),delta.x*normal.z-delta.z*normal.x,delta.y,
                bow.x*normal.x+bow.z*normal.z))return Result.ALIGN;
        var axis=delta.normalize().scale(.75);
        var start=a.add(axis);var end=b.subtract(axis);
        var lane=new AABB(start,end).inflate(.16);
        if(!w.hasChunksAt(BlockPos.containing(lane.minX,lane.minY,lane.minZ),
                          BlockPos.containing(lane.maxX,lane.maxY,lane.maxZ)))return Result.IDLE;
        if(!w.getEntitiesOfClass(LivingEntity.class,lane,e->!e.isSpectator()).isEmpty()
            ||w.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,null)).getType()!=HitResult.Type.MISS)
            return Result.BLOCKED;
        return null;
    }

    static Result deliver(ServerLevel w,LoadedServerShip ship,Lens deck,Lens pier){
        var src=pier.cargo;
        var dst=deck.cargo;
        if(dst==null||!deck.facing(pier)||!DeckMotion.moored(w,ship))return Result.IDLE;
        if(src==null||src.shipId!=ship.getId()||!dst.seal.equals(src.target)
                ||!src.owner.equals(dst.owner))return Result.PAIR;
        var p=w.getServer().getPlayerList().getPlayer(src.owner);
        if(p==null||p.serverLevel()!=w||!p.isAlive()||!p.mayBuild()||!DeckMotion.drive(w,ship).ownedBy(p)
                ||!pier.getBlockPos().closerToCenterThan(p.position(),64))return Result.IDLE;
        var from=barrel(p,pier);var to=barrel(p,deck);
        if(from==null||to==null||from==to)return Result.BARRELS;
        if(!needs(to,dst.request))return Result.ENOUGH;
        if(from.isEmpty())return Result.STOCK;
        var problem=laneProblem(w,ship,from,to);
        if(problem!=null)return problem;
        var filter=dst.request.isEmpty()?null:ItemVariant.of(dst.request);
        var source=InventoryStorage.of(from,null);
        var sink=InventoryStorage.of(to,null);
        Result failure=Result.STOCK;
        for(var slot:source.getSlots()){
            var item=slot.getResource();
            if(item.isBlank()||filter!=null&&!filter.equals(item))continue;
            try(var tx=Transaction.openOuter()){
                if(StorageUtil.insertStacking(sink.getSlots(),item,1,tx)!=1){failure=Result.SPACE;continue;}
                if(slot.extract(item,1,tx)!=1){failure=Result.BARRELS;continue;}
                tx.commit();
            }
            var pos=from.getBlockPos();
            w.playSound(null,pos,Wayfarer.PAWL,net.minecraft.sounds.SoundSource.BLOCKS,.25f,1.12f);
            return Result.MOVED;
        }
        return failure;
    }
}
