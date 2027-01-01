package dev.mispla.wayfarer;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.primitives.AABBd;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;

/** Keep the mechanism in ship coordinates. Only its swept volume visits the world. */
final class DeckMotion {
    private static final WeakHashMap<LoadedServerShip,BlockPos> keels=new WeakHashMap<>();
    private static final double RIDER_SLIP=2;

    private List<BlockPos> waiting=List.of();
    private long deadline;

    // A departure request may secure machinery but never schedules a departure.
    // Recheck the live hull when the pilot actually starts, including any additions.
    boolean prepare(Drive d,ServerPlayer pilot,LoadedServerShip ship){
        var w=pilot.serverLevel();
        waiting=List.of();
        var chunks=w.getChunkSource();
        class Survey {
            final List<BlockPos> moving=new ArrayList<>();
            boolean missing;
            void check(int x,int z){
                var chunk=chunks.getChunkNow(x,z);
                if(chunk==null){missing=true;return;}
                for(var entity:chunk.getBlockEntities().values()){
                    if(entity instanceof DeckFixture fixture&&!entity.isRemoved()&&fixture.needsStow())
                        moving.add(entity.getBlockPos());
                }
            }
        }
        var survey=new Survey();
        ship.getActiveChunksSet().forEach(survey::check);
        if(survey.missing){d.say(pilot,"请等船上区块加载完再出发");return false;}
        if(survey.moving.isEmpty())return true;
        for(var pos:survey.moving){
            if(!(w.getBlockEntity(pos) instanceof DeckFixture fixture)||!w.mayInteract(pilot,pos)
                ||!fixture.requestStow(pilot)){
                d.say(pilot,"无法收回机构，请检查联动和权限 · 距龙骨 "+pos.subtract(d.getBlockPos()).toShortString());
                return false;
            }
        }
        waiting=survey.moving;
        deadline=w.getGameTime()+600;
        d.say(pilot,"正在收回船上机构，收妥后请再次操作");
        return false;
    }

    // Only track the specific moving bases for this short-lived notification.
    // A missing block, unload or disembarkation cancels the notification.
    void tick(Drive d,ServerLevel w,ServerPlayer pilot){
        if(waiting.isEmpty()||w.getGameTime()%5!=0)return;
        if(pilot==null||!d.docked()||w.getGameTime()>deadline){waiting=List.of();return;}
        boolean moving=false;
        for(var pos:waiting){
            if(!w.hasChunkAt(pos)||!(w.getBlockEntity(pos) instanceof DeckFixture fixture)){
                waiting=List.of();
                return;
            }
            if(fixture.stowed())continue;
            moving=true;
            var blocked=fixture.blockedAt();
            if(blocked!=null){
                if(w.getGameTime()%40==0)d.say(pilot,"收纳受阻，请让开行程 · 距龙骨 "+blocked.subtract(d.getBlockPos()).toShortString());
                return;
            }
        }
        if(!moving){
            waiting=List.of();
            d.say(pilot,"机构已收妥，可以出发了");
        }
    }

    static boolean moored(ServerLevel w,LoadedServerShip ship){
        if(!ship.isStatic())return false;
        var drive=drive(w,ship);
        return drive!=null&&drive.docked();
    }

    private static Drive drive(ServerLevel w,LoadedServerShip ship){
        var k=keels.get(ship);
        if(k!=null && w.hasChunkAt(k) && w.getBlockEntity(k) instanceof Drive d && !d.isRemoved()
            && VSGameUtilsKt.getLoadedShipManagingPos(w,k)==ship)return d;
        var chunks=w.getChunkSource();
        Drive[] found={null};
        ship.getActiveChunksSet().forEach((x,z)->{
            if(found[0]!=null)return;
            var chunk=chunks.getChunkNow(x,z);
            if(chunk!=null)for(var entity:chunk.getBlockEntities().values())
                if(entity instanceof Drive d&&!d.isRemoved()&&VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos())==ship){
                    found[0]=d;
                    keels.put(ship,d.getBlockPos());
                    return;
                }
        });
        return found[0];
    }

    // The lamps mark the outside corners. The whole stroke, not just
    // its destination, must lie strictly inside the pressure hull.
    static boolean inside(Room room,BlockPos keel,BlockPos cell){
        var p=cell.subtract(keel);
        return room.inside(p.getX()+.5,p.getY()+.5,p.getZ()+.5);
    }

    // Test on the local axes too. The world AABB of a diagonal track
    // encloses empty corners in which a passenger can stand safely.
    static boolean touches(Matrix4dc inverse,BlockPos cell,AABB box,double headroom){
        var b=new AABBd(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ).transform(inverse);
        return b.minX<cell.getX()+.998&&b.maxX>cell.getX()+.002
            && b.minZ<cell.getZ()+.998&&b.maxZ>cell.getZ()+.002
            && b.minY<cell.getY()+.998+headroom&&b.maxY>cell.getY()+.002;
    }

    // A horizontal gate doubles as a walkable bridge. The feet of someone
    // standing on its top face do not intersect the block's open volume.
    static double footRoom(boolean gate,BlockPos anchor,BlockPos cell){
        return gate||cell.getY()!=anchor.getY()?.06:0;
    }

    // The last world position can be a ship step behind the deck. A recent
    // contact on this hull may veto a stroke, never clear a world obstruction.
    private static Vector3dc contact(ServerPlayer player,LoadedServerShip ship,int age){
        if(!(player instanceof IEntityDraggingInformationProvider rider))return null;
        var ride=rider.getDraggingInformation();
        if(!recent(ride.isEntityBeingDraggedByAShip(),ride.getLastShipStoodOn(),ship.getId(),
                ride.getTicksSinceStoodOnShip(),age))return null;
        return ride.getServerRelativePlayerPosition();
    }

    static boolean recent(boolean dragged,Long lastShip,long id,int elapsed,int limit){
        return dragged && lastShip!=null && lastShip==id && elapsed>=0 && elapsed<=limit;
    }

    // Turning on the outer stair can leave the feet almost two blocks above
    // the lower deck. This is a membership check only, never a ground contact.
    // A normal fall from rest clears two blocks on the seventh tick.
    // VS increments contact age before the next walk, so age four at END
    // can be five when that walk still starts above the very same tread.
    static final int DESCENT_TICKS=6;

    static boolean aboveLanding(ServerPlayer p,LoadedServerShip ship,Vector3d feet){
        if(ship.isStatic()||!p.isAlive()||p.isSpectator()||p.isPassenger()||p.isSleeping()
                ||p.getAbilities().flying||p.isFallFlying()||p.isInWater())return false;
        var cell=landing(feet,contact(p,ship,DESCENT_TICKS));
        var w=p.serverLevel();
        if(cell==null||!w.hasChunkAt(cell)||VSGameUtilsKt.getLoadedShipManagingPos(w,cell)!=ship)return false;
        // Test the actual upper face under the feet, including the upper
        // tread of a stair. Air and the low side cannot fill this gap.
        var top=new Vector3d(feet.x,cell.getY()+1,feet.z);
        return Boarding.supported(w.getBlockState(cell),w,cell,top);
    }

    static BlockPos landing(Vector3dc feet,Vector3dc contact){
        if(contact==null||!(contact.distanceSquared(feet)<=1))return null;
        return BlockPos.containing(feet.x(),feet.y()-2.01,feet.z());
    }

    static AABB carriedBox(Vector3dc feet,Matrix4dc toWorld,AABB body){
        if(feet==null)return null;
        var delta=toWorld.transformPosition(feet,new Vector3d())
            .sub((body.minX+body.maxX)*.5,body.minY,(body.minZ+body.maxZ)*.5);
        return delta.lengthSquared()<=RIDER_SLIP*RIDER_SLIP?body.move(delta.x,delta.y,delta.z):null;
    }

    // A player packet and a physics step may use different deck poses.
    // Recover support only at a real top face under the rider's local feet.
    static boolean onTop(Vector3dc feet,double radius,AABB shape){
        double x=Math.max(0,Math.max(shape.minX-feet.x(),feet.x()-shape.maxX));
        double z=Math.max(0,Math.max(shape.minZ-feet.z(),feet.z()-shape.maxZ));
        return Math.abs(feet.y()-shape.maxY)<1.0/64&&x*x+z*z<radius*radius;
    }

    static void support(net.minecraft.server.MinecraftServer server){
        for(var p:server.getPlayerList().getPlayers()){
            if(p.onGround()||!p.isAlive()||p.isSpectator()||p.isPassenger()||p.isSleeping()||p.isSwimming()
                ||p.getAbilities().flying||p.isFallFlying()||p.getDeltaMovement().y>.08||p.fallDistance>.5)continue;
            var d=Drive.aboard(p);
            if(d==null)continue;
            var w=p.serverLevel();
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
            if(ship!=null&&supported(w,ship,p))p.setOnGround(true);
        }
    }

    private static boolean supported(ServerLevel w,LoadedServerShip ship,ServerPlayer p){
        var feet=contact(p,ship,1);
        var body=carriedBox(feet,ship.getShipToWorld(),p.getBoundingBox());
        if(body==null||Math.abs(body.minY-p.getY())>.45)return false;
        double r=p.getBbWidth()*.5;
        var min=BlockPos.containing(feet.x()-r,feet.y()-1.0/64,feet.z()-r);
        var max=BlockPos.containing(feet.x()+r,feet.y()-1.0/64,feet.z()+r);
        for(var cell:BlockPos.betweenClosed(min.below(),max)){
            if(!w.hasChunkAt(cell)||VSGameUtilsKt.getLoadedShipManagingPos(w,cell)!=ship)continue;
            var state=w.getBlockState(cell);
            if(state.isAir())continue;
            for(var part:state.getCollisionShape(w,cell,net.minecraft.world.phys.shapes.CollisionContext.of(p)).toAabbs()){
                if(onTop(feet,r,part.move(cell)))return true;
            }
        }
        return false;
    }

    // The caller checks its own track and reservations. Return the local offending
    // cell so clearing a blockage can resume the same job after reload or rotation.
    static BlockPos blockedAt(ServerLevel w,BlockPos anchor,Iterable<BlockPos> sweep){
        if(!VSGameUtilsKt.isBlockInShipyard(w,anchor))return null;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,anchor);
        if(ship==null)return anchor;
        var d=drive(w,ship);
        if(d==null||d.shift!=null||d.approach!=null||d.slide.moving()||d.terrace.moving()||d.bridge.moving()
            ||d.patio.moving()||d.wings.moving())return anchor;
        boolean dock=d.docked()&&ship.isStatic();
        boolean cabin=d.isSealed()&&inside(d.room,d.getBlockPos(),anchor);
        if(!dock&&(!cabin||(!d.cruising()&&d.form()!=Hull.Mode.DIVE)))return anchor;
        boolean gate=w.getBlockState(anchor).is(Shuttle.GATE);
        for(var cell:sweep){
            boolean dry=cabin&&inside(d.room,d.getBlockPos(),cell);
            if(!dock&&!dry)return cell;
            if(w.isOutsideBuildHeight(cell)||!w.hasChunkAt(cell)||VSGameUtilsKt.getLoadedShipManagingPos(w,cell)!=ship)return cell;
            if(d.rig.obstruction(cell.subtract(d.getBlockPos()),d.form())!=null)return cell;
            var area=DeckMount.footprint(ship,cell,.002,1);
            var inverse=ship.getWorldToShip();
            double clearance=footRoom(gate,anchor,cell);
            var people=clearance==0?area:DeckMount.footprint(ship,cell,.002,1+clearance);
            // People are tracked in world space. A player who just boarded may
            // not be in the correct entity section for the first server tick.
            var nearby=dock?people:people.inflate(RIDER_SLIP);
            for(var player:w.players()){
                if(player.isSpectator())continue;
                var box=player.getBoundingBox();
                if(box.intersects(people)&&touches(inverse,cell,box,clearance))return cell;
                if(!dock&&box.intersects(nearby)){
                    var carried=carriedBox(contact(player,ship,2),ship.getShipToWorld(),box);
                    if(carried!=null&&touches(inverse,cell,carried,clearance))return cell;
                }
            }
            if(!w.getEntitiesOfClass(LivingEntity.class,people,e->!e.isSpectator()
                &&touches(inverse,cell,e.getBoundingBox(),clearance)).isEmpty())return cell;
            for(var other:VSGameUtilsKt.getShipsIntersecting(w,area))
                if(other.getId()!=ship.getId())return cell;
            for(var p:BlockPos.betweenClosed(BlockPos.containing(area.minX,area.minY,area.minZ),
                                             BlockPos.containing(area.maxX,area.maxY,area.maxZ))){
                if(w.isOutsideBuildHeight(p)||!w.hasChunkAt(p)||!w.getWorldBorder().isWithinBounds(p))return cell;
                var state=w.getBlockState(p);
                if(state.isAir())continue;
                if(!dry&&!state.getFluidState().isEmpty()&&touches(inverse,cell,new AABB(p),0))return cell;
                for(var box:state.getCollisionShape(w,p).toAabbs()){
                    var bounds=box.move(p);
                    if(bounds.intersects(area)&&touches(inverse,cell,bounds,0))return cell;
                }
            }
        }
        return null;
    }
}
