package dev.mispla.wayfarer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.util.Mth;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;

final class Passage {
    static final String ARRIVED = "抵达  ·  自动制动";
    static final int SLOTS = 4;
    final BlockPos[] log = new BlockPos[SLOTS];
    final Pilotage pilot = new Pilotage();
    private List<BlockPos> course = List.of(), home = List.of();
    // Only coordinates survive a stop or reload. No throttle, live target,
    // return privilege, or pending instruction crosses that boundary.
    private List<BlockPos> unfinished = List.of();
    private long start, lookAt;
    private boolean advancing;
    private int leg;
    private double peak, departureHeading, homeHeading = Double.NaN, approach;
    // The chart still carries cells. Recorded sea marks have a server-side
    // pose, separate from the origin of the last completed voyage.
    private record Berth(double x, double z) {
        boolean in(BlockPos cell) {
            return Math.floor(x) == cell.getX() && Math.floor(z) == cell.getZ();
        }
    }
    private Berth castOff, berth, destination;
    private record Mooring(Berth point, double heading) {}
    private final Mooring[] moorings = new Mooring[SLOTS];

    void mark(int slot, double x, double z, double heading, Hull.Mode mode) {
        log[slot] = BlockPos.containing(x, 0, z);
        moorings[slot] = mode == Hull.Mode.SEA ? new Mooring(new Berth(x,z), heading) : null;
    }

    // The packet identifies only a cell. Do not guess between duplicate slots.
    private Mooring mooring(BlockPos end) {
        int slot = -1;
        for (int i = 0; i < SLOTS; i++) if (end.equals(log[i])) {
            if (slot >= 0) return null;
            slot = i;
        }
        return slot < 0 ? null : moorings[slot];
    }
    private VoyageBook.Entry latest;
    private final List<LogStamp> stamps = new ArrayList<>();
    BlockPos target;
    String warning = "";
    int warningTime;

    void write(CompoundTag tag) {
        for (int i = 0; i < SLOTS; i++) {
            if (log[i] != null) tag.putLong("Mooring" + i, log[i].asLong());
            var m = moorings[i];
            if (m == null) tag.remove("MooringPose" + i);
            else {
                var pose = new CompoundTag();
                pose.putDouble("X", m.point.x);
                pose.putDouble("Z", m.point.z);
                pose.putDouble("Heading", m.heading);
                tag.put("MooringPose" + i, pose);
            }
        }
        if (latest != null) latest.write(tag);
        if (unfinished.isEmpty()) tag.remove("UnfinishedStops");
        else tag.putLongArray("UnfinishedStops", unfinished.stream().mapToLong(BlockPos::asLong).toArray());
        // Return privileges belong only to a completed passage.
        if (!home.isEmpty() && Double.isFinite(homeHeading)) tag.putDouble("ReturnHeading", homeHeading);
        if (berth != null && !home.isEmpty() && berth.in(home.get(home.size() - 1))) {
            tag.putDouble("ReturnX", berth.x);
            tag.putDouble("ReturnZ", berth.z);
        } else {
            tag.remove("ReturnX");
            tag.remove("ReturnZ");
        }
        if (!home.isEmpty()) tag.putLongArray("ReturnTrack", home.stream().mapToLong(BlockPos::asLong).toArray());
    }

    void read(CompoundTag tag) {
        for (int i = 0; i < SLOTS; i++) {
            log[i] = tag.contains("Mooring" + i, net.minecraft.nbt.Tag.TAG_LONG)
                ? BlockPos.of(tag.getLong("Mooring" + i)) : null;
            moorings[i] = null;
            if (log[i] == null || log[i].getY() != 0 || !tag.contains("MooringPose" + i)) continue;
            var pose = tag.getCompound("MooringPose" + i);
            if (!pose.contains("X", net.minecraft.nbt.Tag.TAG_DOUBLE)
                    || !pose.contains("Z", net.minecraft.nbt.Tag.TAG_DOUBLE)
                    || !pose.contains("Heading", net.minecraft.nbt.Tag.TAG_DOUBLE)) continue;
            var point = new Berth(pose.getDouble("X"), pose.getDouble("Z"));
            double yaw = pose.getDouble("Heading");
            if (point.in(log[i]) && yaw >= 0 && yaw < 360) moorings[i] = new Mooring(point, yaw);
        }
        latest = VoyageBook.Entry.read(tag);
        target = null;
        leg = warningTime = 0;
        course = unfinished = List.of();
        stamps.clear();
        if (tag.get("UnfinishedStops") instanceof net.minecraft.nbt.LongArrayTag savedStops
                && savedStops.size() > 0 && savedStops.size() <= Pilotage.MAX_LEGS) {
            var points = Arrays.stream(savedStops.getAsLongArray()).mapToObj(BlockPos::of).toList();
            if (points.stream().allMatch(p -> p.getY() == 0)) unfinished = points;
        }
        double saved = tag.getDouble("ReturnHeading");
        homeHeading = tag.contains("ReturnHeading", 99) && saved >= 0 && saved < 360 ? saved : Double.NaN;
        long[] track = tag.getLongArray("ReturnTrack");
        home = track.length >= 2 && track.length <= SailingPlan.MAX_POINTS
            ? Arrays.stream(track).mapToObj(BlockPos::of).toList() : List.of();
        berth = castOff = destination = null;
        if (!home.isEmpty() && tag.contains("ReturnX", net.minecraft.nbt.Tag.TAG_DOUBLE)
                && tag.contains("ReturnZ", net.minecraft.nbt.Tag.TAG_DOUBLE)) {
            var savedPoint = new Berth(tag.getDouble("ReturnX"), tag.getDouble("ReturnZ"));
            if (savedPoint.in(home.get(home.size() - 1))) berth = savedPoint;
        }
    }

    String copyBook(net.minecraft.server.level.ServerPlayer player, Design design) {
        return VoyageBook.copy(player, design, latest, home);
    }

    List<BlockPos> returnTrack(double x, double z) {
        return !home.isEmpty() && SailingPlan.distance(x, z, home.get(0)) <= 3 ? home : List.of();
    }

    // Stopping for the last obstruction can leave less than a normal leg.
    // Offer only a local approach to a *completed* voyage's exact berth.
    // A draft alone never supplies a berth, a distant stop or a book.
    List<BlockPos> chartTrack(double x, double z, boolean allowApproach) {
        var track = returnTrack(x, z);
        if (!track.isEmpty() || !allowApproach || target != null || berth == null
                || !Double.isFinite(homeHeading) || unfinished.size() != 1) return track;
        var last = unfinished.get(0);
        if (!last.equals(home.get(home.size() - 1)) || !SailingPlan.shortApproach(x, z, last)) return track;
        return List.of(BlockPos.containing(x, 0, z), last);
    }

    void sync(FriendlyByteBuf buf, double x, double z, long now, boolean showDraft, Hull.Mode mode) {
        buf.writeDouble(x).writeDouble(z);
        buf.writeNullable(target, FriendlyByteBuf::writeBlockPos);
        for (var mark : log) buf.writeNullable(mark, FriendlyByteBuf::writeBlockPos);
        buf.writeUtf(warningTime > 0 ? warning : "");
        buf.writeVarInt(target == null ? 0 : (int)((now - start) / 20));
        // Append after the original status fields, leaving the 0.5 prefix intact.
        var track = target == null ? chartTrack(x, z, showDraft && mode == Hull.Mode.SEA) : course;
        buf.writeByte(leg).writeByte(track.size());
        for (var point : track) buf.writeBlockPos(point);
        // Include a zero count before an optional live compartment fault.
        if (target == null) {
            buf.writeByte(showDraft ? unfinished.size() : 0);
            if (showDraft) for (var point : unfinished) buf.writeBlockPos(point);
        }
    }

    void start(BlockPos origin, List<BlockPos> stops, long tick, LogStamp departure,
               double heading, boolean alignBerth) {
        start(origin.getX() + .5, origin.getZ() + .5, stops, tick, departure, heading, alignBerth, Hull.Mode.SEA);
    }

    void start(double x, double z, List<BlockPos> stops, long tick, LogStamp departure,
               double heading, boolean returning, Hull.Mode mode) {
        castOff = new Berth(x, z);
        var origin = BlockPos.containing(x, 0, z);
        departureHeading = (Pilotage.wrap(heading) + 360) % 360;
        var mark = !returning && mode == Hull.Mode.SEA ? mooring(stops.get(stops.size()-1)) : null;
        destination = mark != null ? mark.point : returning && mode == Hull.Mode.SEA ? berth : null;
        approach = mark != null ? mark.heading : returning && mode == Hull.Mode.SEA ? homeHeading : Double.NaN;
        stamps.clear();
        stamps.add(departure);
        var path = new ArrayList<BlockPos>(stops.size() + 1);
        path.add(origin);
        path.addAll(stops);
        course = List.copyOf(path);
        leg = 1;
        target = course.get(leg);
        unfinished = course.subList(leg, course.size());
        pilot.beginLeg(approach);
        start = tick;
        lookAt = tick;
        advancing = false;
        peak = 0;
        warningTime = 0;
    }

    void end(String reason) {
        target = null;
        course = List.of();
        stamps.clear();
        leg = 0;
        warning = reason;
        warningTime = 100;
    }

    boolean preciseBerth(Hull.Mode mode) {
        return target != null && leg == course.size() - 1 && mode == Hull.Mode.SEA
                && Double.isFinite(approach) && destination != null && destination.in(target);
    }

    String steer(LevelAccessor w, Ship ship, Hull.Mode mode, double heading) {
        long now = w.getLevelData().getGameTime();
        var pt = ship.getTransform().getPositionInWorld();
        var velocity = ship.getVelocity();
        double speed = Math.hypot(velocity.x(), velocity.z());
        peak = Math.max(peak, speed);
        boolean last = leg == course.size() - 1;
        boolean precise = preciseBerth(mode);
        double x = precise ? destination.x : target.getX() + .5;
        double z = precise ? destination.z : target.getZ() + .5;
        var step = pilot.step(x - pt.x(), z - pt.z(), heading, speed, last, precise);
        if (step == Pilotage.Step.NEXT || step == Pilotage.Step.ARRIVED)
            stamps.add(LogStamp.observe(w, BlockPos.containing(pt.x(), pt.y(), pt.z())));
        switch (step) {
            case ARRIVED -> {
                var reverse = new ArrayList<>(course);
                Collections.reverse(reverse);
                home = List.copyOf(reverse);
                unfinished = List.of();
                homeHeading = departureHeading;
                berth = castOff;
                latest = new VoyageBook.Entry(w.dayTime(), (int)((now - start) / 20), mode.ordinal(), peak, stamps);
                return ARRIVED;
            }
            case STALLED -> { return "航程受阻  ·  请接管"; }
            case SETTLE -> { return null; }
            case NEXT -> {
                target = course.get(++leg);
                unfinished = course.subList(leg, course.size());
                lookAt = now;
                advancing = false;
                pilot.beginLeg(approach);
                return null;
            }
            case SAIL -> { }
        }
        // Wheel-height steps can be followed by the suspension. Check the body and roof.
        boolean road=mode==Hull.Mode.LAND;
        // Check before the first rotation and before engaging thrust after a pivot.
        boolean engaging = pilot.gear != 0 && !advancing;
        advancing = pilot.gear != 0;
        if (!engaging && now < lookAt) return null;
        lookAt = now + 4;
        double delta = Pilotage.wrap(pilot.bearing - heading);
        if (Math.abs(delta) > 2 && sweptTurn(w, ship, delta, road))
            return "转向净空不足  ·  已制动";
        if (advancing && blocked(w, ship, road, precise, engaging)) {
            if(road)return pilot.astern?"后方受阻  ·  已制动":"前方受阻  ·  已制动，停稳后可勘路";
            return pilot.astern ? "船尾受阻  ·  已制动" : "前方受阻  ·  已制动";
        }
        return null;
    }

    private static boolean obstructed(LevelReader world, Vector3d point, BlockPos.MutableBlockPos pos) {
        pos.set(Mth.floor(point.x), Mth.floor(point.y), Mth.floor(point.z));
        if (!world.hasChunkAt(pos) || !world.getWorldBorder().isWithinBounds(pos)) return true;
        var state = world.getBlockState(pos);
        return !state.isAir() && !state.getCollisionShape(world, pos).isEmpty();
    }

    // A tall mast should not multiply air lookups all the way up the hull.
    // Only skip the rest if both endpoints are in the same loaded world column.
    private static boolean column(LevelReader w, Ship ship, double x, double z, int y, int h,
                                  boolean road, Vector3d v, BlockPos.MutableBlockPos cell) {
        var pose=ship.getShipToWorld();
        int first=road&&h>1?1:0;
        pose.transformPosition(v.set(x,y+first+.5,z));
        if(obstructed(w,v,cell))return true;
        // A waterline can be above the lowest sample. Inspect the submerged
        // part too, then stop at the first guaranteed air block.
        int air=Integer.MAX_VALUE;
        if(h>6){
            pose.transformPosition(v.set(x,y+h-.5,z));
            if(Mth.floor(v.x)==cell.getX() && Mth.floor(v.z)==cell.getZ() && v.y>=cell.getY()){
                air=w.getHeight(Heightmap.Types.WORLD_SURFACE,cell.getX(),cell.getZ());
                if(cell.getY()>=air)return false;
            }
        }
        for(int j=first+1;j<h;j++){
            pose.transformPosition(v.set(x,y+j+.5,z));
            if(v.y>=air)return false;
            if(obstructed(w,v,cell))return true;
        }
        return false;
    }

    // For a commanded turn inspect the outside rows at successive yaw offsets.
    // Rotate around the centre of mass, which can be far from a custom keel.
    private boolean sweptTurn(LevelReader w, Ship ship, double delta,boolean road) {
        var box = ship.getShipAABB();
        if (box == null) return true;
        int width = box.maxX() - box.minX(), length = box.maxZ() - box.minZ();
        int height = box.maxY() - box.minY();
        if (width <= 0 || length <= 0 || height <= 0)
            return true;
        var pivot = ship.getTransform().getPositionInWorld();
        var centre = ship.getWorldToShip().transformPosition(new Vector3d(pivot.x(), pivot.y(), pivot.z()));
        double radius = Math.hypot(Math.max(centre.x - box.minX(), box.maxX() - centre.x),
                                   Math.max(centre.z - box.minZ(), box.maxZ() - centre.z));
        double angle = Math.toRadians(Mth.clamp(delta, -15, 15));
        int samples = Math.max(1, (int)Math.ceil(Math.abs(angle) * radius / .85));
        var p = new Vector3d();
        var cell = new BlockPos.MutableBlockPos();
        for (int n = 1; n <= samples; n++) {
            double a = angle * n / samples, s = Math.sin(a), c = Math.cos(a);
            for (int side = 0; side < 4; side++) {
                boolean end = side < 2;
                for (int i = end ? 0 : 1; i < (end ? width : length - 1); i++) {
                    double dx = box.minX() + .5 + (end ? i : side == 2 ? 0 : width - 1) - centre.x;
                    double dz = box.minZ() + .5 + (!end ? i : side == 0 ? 0 : length - 1) - centre.z;
                    double x = centre.x + c * dx - s * dz;
                    double z = centre.z + s * dx + c * dz;
                    if (column(w, ship, x, z, box.minY(), height, road, p, cell)) return true;
                }
            }
        }
        return false;
    }

    private boolean blocked(LevelReader w, Ship ship, boolean road, boolean precise, boolean engaging) {
        var box = ship.getShipAABB();
        if (box == null) return true;
        var v = new Vector3d();
        var cell = new BlockPos.MutableBlockPos();
        // On re-engagement inspect the whole short approach before thrust.
        // The saved position may be up to half a diagonal beyond its chart centre.
        int minimum = precise && engaging ? SailingPlan.MIN_LEG + 1 : 3;
        int reach = Mth.clamp((int)Math.ceil(ship.getVelocity().length() * .8) + 2, minimum, 10);
        int width = box.maxX() - box.minX(), high = box.maxY() - box.minY();
        if (width <= 0 || high <= 0) return true;
        // A precise return coasts into the original berth. Check the last
        // fractional cell too, without projecting through the quay beyond it.
        double travel = Math.min(reach, precise ? pilot.distance
                : pilot.distance - Pilotage.radius(leg == course.size() - 1) + .3);
        for (int z = 1; z <= Math.ceil(travel); z++) {
            double step = Math.min(z, travel);
            double front = pilot.astern ? box.maxZ() - .5 + step : box.minZ() + .5 - step;
            for (int i = 0; i < width; i++)
                if (column(w, ship, box.minX() + i + .5, front, box.minY(), high, road, v, cell)) return true;
        }
        return false;
    }
}
