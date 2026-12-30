package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.*;
import org.valkyrienskies.mod.common.entity.ShipMountingEntity;

/** A paired berth votes in vanilla sleep. Never put a shipyard coordinate in a
 * player's sleeping position or respawn point. Only a current sleeper gets the exception. */
final class CabinRest {
    private record Stay(ServerLevel world,BlockPos head,BlockPos foot,BlockState state,
                        Drive drive,BlockPos pillow,Direction direction,Vec3 standing){
        boolean valid(ServerPlayer p){
            if(p.level()!=world||!p.isAlive()||!world.hasChunkAt(head)||!world.hasChunkAt(foot)||
                world.getBlockState(head)!=state||world.getBlockState(foot)!=state||
                !overhead(world,head)||!overhead(world,foot))return false;
            if(p.getSleepingPos().filter(pillow::equals).isEmpty())return false;
            if(drive==null)return !VSGameUtilsKt.isBlockInShipyard(world,head);
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(world,head);
            // VS may still use the pre-sleep coordinates for Entity.distanceToSqr this tick.
            return ship!=null&&ship.isStatic()&&world.getBlockEntity(drive.getBlockPos())==drive&&
                VSGameUtilsKt.getLoadedShipManagingPos(world,foot)==ship&&drive.shift==null&&!drive.slide.moving()&&
                world.getBlockState(pillow).isAir()&&p.position().distanceToSqr(Vec3.atCenterOf(pillow))<4;
        }
    }
    private static final Map<ServerPlayer,Stay> SLEEP=new HashMap<>();
    static void init(){
        EntitySleepEvents.ALLOW_BED.register((entity,pos,state,vanilla)->{
            var stay=entity instanceof ServerPlayer p?SLEEP.get(p):null;
            return stay!=null&&stay.pillow.equals(pos)?InteractionResult.SUCCESS:InteractionResult.PASS;
        });
        EntitySleepEvents.SET_BED_OCCUPATION_STATE.register((entity,pos,state,occupied)->
            entity instanceof ServerPlayer p&&SLEEP.containsKey(p)&&SLEEP.get(p).pillow.equals(pos));
        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((entity,pos,direction)->{
            var stay=entity instanceof ServerPlayer p?SLEEP.get(p):null;
            return stay!=null&&stay.pillow.equals(pos)?stay.direction:direction;
        });
        EntitySleepEvents.STOP_SLEEPING.register((entity,pos)->{
            if(entity instanceof ServerPlayer p){
                var stay=SLEEP.remove(p);
                if(stay==null)return;
                var server=stay.world.getServer();
                server.tell(new net.minecraft.server.TickTask(server.getTickCount(),()->{
                    if(!p.isRemoved()&&p.isAlive()&&p.level()==stay.world&&!p.isSleeping()&&p.position().distanceToSqr(stay.standing)<81&&
                        stay.world.noCollision(p,p.getBoundingBox().move(stay.standing.subtract(p.position()))))
                        p.teleportTo(stay.standing.x,stay.standing.y,stay.standing.z);
                }));
            }
        });
        // A saved passenger can return after an empty chair already went quiet.
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            var p=handler.player;
            server.tell(new net.minecraft.server.TickTask(server.getTickCount(),()->{
                if(!p.isRemoved()&&p.getVehicle() instanceof ShipMountingEntity mount){
                    var w=p.serverLevel();
                    var pos=mount.blockPosition();
                    if(w.hasChunkAt(pos)&&w.getBlockState(pos).is(Furnishing.CHAIR.block()))watchChair(w,pos);
                }
            }));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->SLEEP.remove(handler.player));
        ServerTickEvents.END_WORLD_TICK.register(w->{
            if(SLEEP.isEmpty())return;
            for(var p:List.copyOf(SLEEP.keySet())){
                var stay=SLEEP.get(p);
                if(stay==null||stay.world!=w)continue;
                if(!p.isSleeping())SLEEP.remove(p);
                else if(!stay.valid(p))p.stopSleepInBed(true,true);
            }
        });
    }
    static boolean asleep(Drive drive){
        for(var stay:SLEEP.values())if(stay.drive==drive)return true;
        return false;
    }
    private static boolean seated(ServerPlayer p,BlockPos pos){
        return p.getVehicle() instanceof ShipMountingEntity mount&&mount.blockPosition().equals(pos);
    }
    private static boolean inBed(ServerPlayer p,BlockPos pos){
        var stay=SLEEP.get(p);
        return stay!=null&&(stay.head.equals(pos)||stay.foot.equals(pos));
    }
    static boolean busy(Level w,BlockPos pos){
        for(var p:w.players())if(p instanceof ServerPlayer sp&&(seated(sp,pos)||inBed(sp,pos)))return true;
        return false;
    }
    static void release(Level w,BlockPos pos){
        for(var p:w.players())if(p instanceof ServerPlayer sp){
            if(seated(sp,pos))sp.stopRiding();
            if(inBed(sp,pos))sp.stopSleepInBed(true,true);
        }
    }
    private static boolean overhead(Level w,BlockPos pos){
        var at=pos.above();
        var s=w.getBlockState(at);
        if(!s.getFluidState().isEmpty())return false;
        var shape=s.getCollisionShape(w,at);
        return shape.isEmpty()||s.is(Furnishing.SCONCE.block())||!net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(shape,
            net.minecraft.world.phys.shapes.Shapes.box(.22,0,.25,.78,.72,.75),
            net.minecraft.world.phys.shapes.BooleanOp.AND);
    }
    private static boolean clear(Level w,BlockPos pos){
        return w.getBlockState(pos.above()).getCollisionShape(w,pos.above()).isEmpty();
    }
    private static void hint(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);}
    static void sit(ServerPlayer p,BlockPos pos){
        var w=p.serverLevel();
        if(p.isPassenger()||p.isSleeping())return;
        if(busy(w,pos)||!clear(w,pos)){hint(p,"座位已占用");return;}
        var mount=ValkyrienSkiesMod.SHIP_MOUNTING_ENTITY_TYPE.create(w);
        if(mount==null)return;
        mount.setController(false);
        mount.moveTo(pos.getX()+.5,pos.getY()+.32,pos.getZ()+.5);
        if(!w.addFreshEntity(mount)||!p.startRiding(mount,true)){mount.discard();return;}
        watchChair(w,pos);
    }
    private static void watchChair(ServerLevel w,BlockPos pos){
        var chair=Furnishing.CHAIR.block();
        w.updateNeighbourForOutputSignal(pos,chair);
        w.scheduleTick(pos,chair,4);
    }
    static void sleep(ServerPlayer p,BlockPos pos,BlockState state){
        var w=p.serverLevel();
        if(p.isPassenger()||p.isSleeping())return;
        Direction side=state.getValue(Interior.FRONT).getClockWise();
        if(w.getBlockState(pos.relative(side))!=state)side=side.getOpposite();
        var other=pos.relative(side);
        if(w.getBlockState(other)!=state){hint(p,"把两段同向的卧铺并排，点枕边入睡");return;}
        if(busy(w,pos)||busy(w,other)||!overhead(w,pos)||!overhead(w,other)){hint(p,"卧铺已占用或上方有遮挡");return;}
        if(!w.dimensionType().bedWorks()||!w.dimensionType().natural()){hint(p,"这里不适合入睡");return;}
        if(w.isDay()&&!w.isThundering()){hint(p,"入夜后可以在这里休息");return;}
        var center=new Vector3d(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,pos);
        Drive drive=null;
        if(VSGameUtilsKt.isBlockInShipyard(w,pos)){
            drive=Drive.aboard(p);
            if(ship==null||!ship.isStatic()||drive==null||drive.shift!=null||drive.slide.moving()||
                VSGameUtilsKt.getLoadedShipManagingPos(w,other)!=ship){hint(p,"请先停稳基地");return;}
            ship.getShipToWorld().transformPosition(center);
        }
        var pillow=BlockPos.containing(center.x,center.y,center.z);
        if(ship!=null&&!w.getBlockState(pillow).isAir()){hint(p,"卧铺附近空间不足");return;}
        if(!p.isCreative()&&!w.getEntitiesOfClass(Monster.class,new net.minecraft.world.phys.AABB(pillow).inflate(8,5,8),
            m->m.isPreventingPlayerRest(p)).isEmpty()){hint(p,"附近有怪物在游荡");return;}
        var dir=side.getOpposite();
        if(ship!=null){
            var heading=ship.getShipToWorld().transformDirection(new Vector3d(dir.getStepX(),0,dir.getStepZ()));
            dir=Direction.getNearest(heading.x,0,heading.z);
        }
        SLEEP.put(p,new Stay(w,pos.immutable(),other,state,drive,pillow,dir,p.position()));
        p.startSleeping(pillow);
        p.connection.teleport(center.x,center.y+.03,center.z,p.getYRot(),p.getXRot());
        w.updateSleepingPlayerList();
    }
}
