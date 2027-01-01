package dev.mispla.wayfarer;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.LevelData;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.joml.primitives.AABBi;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.ships.properties.ShipTransform;

/** Scripted poses, not a physics simulation. Feed production clearance and log code
 * a 5 by 13 hull, a single obstacle and real vanilla block states. */
final class PassageTest {
    private final Vector3d centre = new Vector3d(), velocity = new Vector3d();
    private final Matrix4d pose = new Matrix4d(), inverse = new Matrix4d();
    private final WorldBorder border = new WorldBorder();
    private final AABBi hull = new AABBi(-2, 0, -6, 3, 5, 7);
    private long now;
    private int reads, heights;
    private boolean water;
    private BlockPos rock;
    private boolean loaded = true;
    private double heading;
    private final Passage trip = new Passage();

    private static <T> T fixture(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class[]{type}, handler));
    }

    private final ShipTransform transform = fixture(ShipTransform.class, (p, method, a) -> {
        if (method.getName().equals("getPositionInWorld")) return centre;
        throw new AssertionError(method);
    });

    private final Ship ship = fixture(Ship.class, (p, method, a) -> switch (method.getName()) {
        case "getVelocity" -> velocity;
        case "getTransform" -> transform;
        case "getShipAABB" -> hull;
        case "getShipToWorld" -> pose;
        case "getWorldToShip" -> inverse;
        default -> throw new AssertionError(method);
    });

    private final LevelData clock = fixture(LevelData.class, (p, method, a) -> {
        if (method.getName().equals("getGameTime")) return now;
        throw new AssertionError(method);
    });

    private final LevelAccessor sea = fixture(LevelAccessor.class, (p, method, a) -> switch (method.getName()) {
        case "getLevelData" -> clock;
        case "dayTime" -> 12000L + now;
        case "getWorldBorder" -> border;
        case "hasChunkAt" -> loaded;
        case "getHeight" -> {
            if (!loaded || a[0] != net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE)
                throw new AssertionError("unexpected height query");
            heights++;
            int top = water ? 66 : -64;
            if (rock != null && rock.getX() == (int)a[1] && rock.getZ() == (int)a[2])
                top = Math.max(top, rock.getY() + 1);
            yield top;
        }
        case "getBlockState" -> {
            if (!loaded) throw new AssertionError("loaded terrain for clearance check");
            reads++;
            var pos = (BlockPos)a[0];
            yield (pos.equals(rock) ? Blocks.STONE : water && pos.getY() < 66 ?
                Blocks.WATER : Blocks.AIR).defaultBlockState();
        }
        case "getChunk" -> {
            if (a.length != 4 || !Boolean.FALSE.equals(a[3])) throw new AssertionError("forced biome lookup");
            yield null;
        }
        default -> throw new AssertionError(method);
    });

    private void dock(BlockPos point, double yaw) {
        heading = yaw;
        centre.set(point.getX() + .5, 63.5, point.getZ() + .5);
        pose.translation(centre).rotateY(-Math.toRadians(yaw)).translate(-.5, -.5, -.5);
        pose.invert(inverse);
    }

    private String tick() {
        now++;
        return trip.steer(sea, ship, Hull.Mode.SEA, heading);
    }

    private void stopBefore(BlockPos from, BlockPos to, BlockPos obstacle, String reason) {
        dock(from, 0);
        rock = obstacle;
        trip.start(from, List.of(to), now, LogStamp.observe(sea, from), 0, false);
        String message = tick();
        if (message == null || !message.startsWith(reason)) throw new AssertionError(reason + " / " + message);
        trip.end(message);
        if (!trip.returnTrack(centre.x, centre.z).isEmpty()) throw new AssertionError("logged failed voyage");
    }

    void check(List<BlockPos> route) {
        BlockPos origin = route.get(0);
        stopBefore(origin, origin.north(40), origin.north(7).above(63), "前方受阻");
        stopBefore(origin, origin.south(40), origin.south(7).above(67), "船尾受阻");
        stopBefore(origin, origin.east(40), origin.offset(3, 66, -6), "转向净空不足");
        for(int y:new int[]{63,64,67}){
            dock(origin,0);rock=origin.north(7).above(y);
            trip.start(origin,List.of(origin.north(30)),now,LogStamp.observe(sea,origin),0,false);
            now++;
            var result=trip.steer(sea,ship,Hull.Mode.LAND,0);
            if((y==63&&result!=null)||(y!=63&&(result==null||!result.startsWith("前方受阻"))))
                throw new AssertionError("land clearance at "+y+" "+result);
            trip.end("test");
        }
        hull.setMin(-35,0,-48).setMax(36,56,49);
        dock(origin,0);
        rock=null;
        water=true;
        for(var dest:List.of(origin.north(80),origin.east(80))){
            trip.start(origin,List.of(dest),now,LogStamp.observe(sea,origin),0,false);
            reads=heights=0;
            if(tick()!=null)throw new AssertionError("wide hull stopped in clear water");
            System.out.println("Clear water columns "+heights+", block reads "+reads);
            if(heights==0 || reads!=3*heights)throw new AssertionError("scanned above water");
            trip.end("test");
        }
        for(int y:new int[]{63,65,66,118})
            stopBefore(origin,origin.north(80),origin.offset(35,y,-49),"前方受阻");
        // A tilted mast leaves the water column. The first column's height
        // cannot rule out a suspended block further up the slope.
        dock(origin,0);
        pose.m10(.1);
        pose.invert(inverse);
        rock=origin.offset(40,118,-49);
        trip.start(origin,List.of(origin.north(80)),now,LogStamp.observe(sea,origin),0,false);
        if(tick()==null)throw new AssertionError("tilted mast missed overhead rock");
        trip.end("test");
        water=false;
        hull.setMin(-2,0,-6).setMax(3,5,7);
        loaded = false;
        stopBefore(origin, origin.north(40), null, "前方受阻");
        loaded = true;
        trip.start(origin, route.subList(1, route.size()), now, LogStamp.observe(sea, origin), 0, false);
        for (int leg = 1; leg < route.size(); leg++) {
            BlockPos a = route.get(leg - 1), b = route.get(leg);
            dock(a, Pilotage.azimuth(b.getX() - a.getX(), b.getZ() - a.getZ()));
            if (tick() != null || trip.pilot.gear <= 0) throw new AssertionError("clear channel");
            dock(b, heading);
            velocity.set(0, .5, -2);
            if (tick() != null || trip.pilot.gear != 0) throw new AssertionError("coasting");
            velocity.set(0, .5, 0);
            for (int i = 0; i < 3; i++) if (tick() != null) throw new AssertionError("early finish");
            var message = tick();
            if (leg + 1 < route.size()) {
                if (message != null || !trip.target.equals(route.get(leg + 1))) throw new AssertionError("next");
            } else {
                if (message == null || !message.startsWith("抵达")) throw new AssertionError("arrival");
                trip.end(message);
            }
        }
        var tag = new CompoundTag();
        trip.write(tag);
        var restored = new Passage();
        restored.read(tag);
        var expected = new ArrayList<>(route);
        Collections.reverse(expected);
        if (!restored.returnTrack(centre.x, centre.z).equals(expected) || restored.target != null
            || !restored.returnTrack(centre.x + 4, centre.z).isEmpty()) throw new AssertionError("return");
        var entry = VoyageBook.Entry.read(tag);
        if (entry == null || entry.stamps().size() != route.size() || entry.peak() != 2)
            throw new AssertionError("incomplete log after braking");
        if (!tag.contains("ReturnHeading") || tag.getDouble("ReturnHeading") != 0)
            throw new AssertionError("departure bearing");
        var pilot = new Pilotage();
        pilot.beginLeg(tag.getDouble("ReturnHeading"));
        pilot.step(0, 20, 180, 0, true);
        if (!pilot.astern || pilot.gear != 0) throw new AssertionError("turn before backing in");
        pilot.step(0, 20, 0, 0, true);
        if (pilot.gear >= 0) throw new AssertionError("stern approach");
        pilot.beginLeg(90);
        pilot.step(0, 20, 180, 0, true);
        if (pilot.gear <= 0) throw new AssertionError("lateral berth must use normal approach");
        pilot.beginLeg(0);
        pilot.step(0, 20, 180, 0, false);
        if (pilot.gear <= 0) throw new AssertionError("nonfinal turn");
        pilot.beginLeg();
        pilot.step(0, 20, 180, 0, true);
        if (pilot.gear <= 0) throw new AssertionError("old voyage without heading");
        checkBerth();
        checkMooring();
        System.out.println("Passage checks passed: bow, stern, turn, unloaded, four stops, cold return, fractional berth");
    }

    private void checkMooring() {
        var mark = new BlockPos(0, 0, -119);
        var from = mark.north(264);
        var source = new Passage();
        source.mark(1, .47, -118.64, .62, Hull.Mode.SEA);
        var original = new CompoundTag();
        source.write(original);
        if (original.getLong("Mooring1") != mark.asLong() || original.contains("ReturnTrack"))
            throw new AssertionError("mark must not publish a return voyage");
        rock = null;
        velocity.zero();
        for (var edit : List.of("saved","legacy","nan","crossCell","heading","wrongType","duplicate","land")) {
            var tag = original.copy();
            var pose = tag.getCompound("MooringPose1");
            switch (edit) {
                case "legacy" -> tag.remove("MooringPose1");
                case "nan" -> pose.putDouble("Z", Double.NaN);
                case "crossCell" -> pose.putDouble("Z", -119.1);
                case "heading" -> pose.putDouble("Heading", 360);
                case "wrongType" -> pose.putInt("X", 0);
                case "duplicate" -> tag.putLong("Mooring2", mark.asLong());
                case "land" -> {
                    source.mark(1, .43, -118.66, 2, Hull.Mode.LAND);
                    source.write(tag);
                    if (tag.contains("MooringPose1")) throw new AssertionError("stale mark");
                }
            }
            trip.read(tag);
            dock(from,0);
            trip.start(from,List.of(mark),now,LogStamp.observe(sea,from),0,false);
            boolean exact = edit.equals("saved");
            if (trip.preciseBerth(Hull.Mode.SEA)!=exact || trip.preciseBerth(Hull.Mode.LAND)
                    || tick()!=null || Math.abs(trip.pilot.distance-(exact ?
                    Math.hypot(.47-centre.x,-118.64-centre.z):264))>1e-8)
                throw new AssertionError("mark target " + edit);
            trip.end("test");
            if (!trip.returnTrack(centre.x,centre.z).isEmpty()) throw new AssertionError("false return");
        }
    }

    private void checkBerth() {
        var from = new BlockPos(0, 0, -32);
        var to = from.north(88);
        dock(from, 0);
        rock = null;
        velocity.zero();
        trip.start(.47759, -31.087219, List.of(to), now, LogStamp.observe(sea, from), 0, false, Hull.Mode.SEA);
        var tag = new CompoundTag();
        trip.write(tag);
        if (tag.getDouble("ReturnZ") == -31.087219) throw new AssertionError("published unfinished berth");
        dock(to, 0);
        for (int i = 0; i < 4; i++) if (tick() != null) throw new AssertionError("early stop");
        String result = tick();
        if (!Passage.ARRIVED.equals(result)) throw new AssertionError(result);
        trip.end(result);
        trip.write(tag);
        if (tag.getDouble("ReturnX") != .47759 || tag.getDouble("ReturnZ") != -31.087219)
            throw new AssertionError("lost cast-off position");

        // A chart return retraces the completed voyage, even when another
        // landing has since been logged in the very same chart cell.
        trip.read(tag);
        trip.mark(2, .9, -31.90, 45, Hull.Mode.SEA);
        var overlap = tag.copy();
        trip.write(overlap);
        trip.read(overlap);
        trip.start(to, List.of(from), now, LogStamp.observe(sea, to), 0, true);
        if (tick() != null || Math.abs(trip.pilot.distance -
                Math.hypot(.47759-centre.x, -31.087219-centre.z)) > 1e-8)
            throw new AssertionError("mark replaced voyage origin");
        trip.end("manual brake");

        // Last .26 blocks before the saved berth. Each end of the hull can
        // enter one more cell before coming to rest, even when backing in.
        // A new approach from rest must see the same obstacle before moving.
        checkEdge(tag, to, from, -31.92, -35.22, -26, "船尾受阻");
        checkEdge(tag, to, from, -31.08, -27.78, -38, "前方受阻");
        checkEdge(tag, to, from, -31.92, -35.22, -25, null);
        checkEdge(tag, to, from, -31.08, -27.78, -39, null);
        checkEdge(tag, to, from, -31.92, -32.18, -26, "船尾受阻");
        checkEdge(tag, to, from, -31.08, -30.82, -38, "前方受阻");
        checkEdge(tag, to, from, -31.08, -31.34, -25, null);
        checkEdge(tag, to, from, -31.92, -31.66, -39, null);
        rock = null;
        for (String edit : List.of("intact", "manual", "old", "half", "invalid", "outside", "type", "noHeading")) {
            var saved = tag.copy();
            switch (edit) {
                case "old" -> { saved.remove("ReturnX"); saved.remove("ReturnZ"); }
                case "half" -> saved.remove("ReturnX");
                case "invalid" -> saved.putDouble("ReturnX", Double.NaN);
                case "outside" -> saved.putDouble("ReturnZ", -30.99);
                case "type" -> saved.putInt("ReturnX", 0);
                case "noHeading" -> saved.remove("ReturnHeading");
            }
            trip.read(saved);
            dock(to, 0);
            if (trip.target != null || !trip.returnTrack(centre.x, centre.z).equals(List.of(to, from)))
                throw new AssertionError("reload " + edit);
            trip.start(to, List.of(from), now, LogStamp.observe(sea, to), 0, !edit.equals("manual"));
            dock(from, 0);
            centre.set(.478, 63.5, -31.75);
            double expected = edit.equals("intact") ? Math.hypot(.47759 - centre.x, -31.087219 - centre.z)
                                                    : Math.hypot(.5 - centre.x, -31.5 - centre.z);
            if (tick() != null || Math.abs(trip.pilot.distance - expected) > 1e-8)
                throw new AssertionError("wrong final point " + edit);
            trip.end("manual brake");
            trip.write(saved);
            if (edit.equals("intact") && saved.getDouble("ReturnZ") != -31.087219)
                throw new AssertionError("manual stop replaced berth");
        }
    }

    private void checkEdge(CompoundTag snapshot, BlockPos start, BlockPos end,
                           double savedZ, double z, int obstacleZ, String reason) {
        var tag = snapshot.copy();
        tag.putDouble("ReturnZ", savedZ);
        trip.read(tag);
        trip.start(start, List.of(end), now, LogStamp.observe(sea, start), 0, true);
        centre.set(tag.getDouble("ReturnX"), 63.5, z);
        heading = 0;
        pose.translation(centre).translate(-.5, -.5, -.5);
        pose.invert(inverse);
        rock = new BlockPos(0, 63, obstacleZ);
        String result = tick();
        if (reason == null ? result != null || trip.pilot.gear == 0 : result == null || !result.startsWith(reason))
            throw new AssertionError("berth edge " + z + " -> " + savedZ + " at " + rock + " / " + result);
        trip.end("test");
    }
}
