package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/** The folding mechanism and the server must use the same workshop coordinates. */
final class ParlorTest {
    private static final BlockPos ROOT = new BlockPos(-3, 2, 5);
    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }

    static void check() {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var placed = new HashSet<BlockPos>();
            var frames = new ArrayList<ArrayList<AABB>>();
            for (int i = 0; i <= 2 * Parlor.TICKS; i++) frames.add(new ArrayList<>());
            int desks = 0, floor = 0;
            for (var piece : Parlor.PARTS) {
                var destination = piece.at(ROOT, side);
                check(placed.add(destination), "overlapping panels");
                if (piece.part().desk()) desks++;
                if (piece.y() == 0) {
                    var crown = destination.above(Parlor.RIDGE+1);
                    check(crown.equals(Parlor.obstruction(ROOT, side, crown::equals)), "roof clearance");
                }
                if (piece.y() == 0) floor++;
                check(destination.equals(Parlor.obstruction(ROOT, side, destination::equals)), "envelope");
                boolean emerged = false;
                var previous = new Vector3f();
                for (int halfTick = 0; halfTick <= 2 * Parlor.TICKS; halfTick++) {
                    var pose = new PoseStack();
                    ParlorRenderer.orient(ROOT, side, pose);
                    float progress = halfTick / (2f * Parlor.TICKS);
                    boolean visible = ParlorRenderer.position(piece, progress, pose);
                    if (!visible) {
                        check(!emerged && progress < 1, "piece blinked out");
                        continue;
                    }
                    var transform = pose.last().pose();
                    var centre = transform.transformPosition(.5f, .5f, .5f, new Vector3f());
                    check(progress > 0 && centre.isFinite() && transform.determinant() > 0, "inverted frame");
                    // Axis-aligned telescoping frames. Shared faces may meet, solids must not cross.
                    var a = transform.transformPosition(0, 0, 0, new Vector3f());
                    var b = transform.transformPosition(1, 1, 1, new Vector3f());
                    var box = new AABB(a.x, a.y, a.z, b.x, b.y, b.z).deflate(.00001);
                    var frame = frames.get(halfTick);
                    for (var other : frame) if (box.intersects(other))
                        throw new AssertionError("panel overlap at half-tick " + halfTick + " on " + side + ": " + piece);
                    frame.add(box);
                    if (emerged) check(previous.distance(centre) < .26f, "jump between half-ticks");
                    previous.set(centre);
                    emerged = true;
                    if (progress == 1) {
                        check(centre.distance(destination.getX()+.5f, destination.getY()+.5f, destination.getZ()+.5f)
                            < .0001f, "model does not lock into block");
                        var initial = piece.face(Direction.NORTH);
                        var dir = transform.transformDirection(initial.getStepX(), 0, initial.getStepZ(), new Vector3f());
                        var facing = piece.face(side);
                        check(dir.distance(facing.getStepX(), 0, facing.getStepZ()) < .0001f, "wrong facade");
                    }
                }
            }
            check(desks == 3 && floor == 35, "work stations and footprint");
            for (int d = 1; d <= 3; d++) for (int x = -1; x <= 1; x++) {
                var pos = Parlor.cell(ROOT, side, x, d);
                check(!placed.contains(pos.above()) && !placed.contains(pos.above(2)), "walkway");
            }
            for (int motion : new int[]{-1, 0, 1}) {
                var saved = new CompoundTag();
                var data = new CompoundTag();
                data.putLong("Root", ROOT.asLong());
                data.putInt("Side", side.get2DDataValue());
                data.putBoolean("Parlor", true);
                data.putBoolean("Open", motion == 0);
                data.putInt("Motion", motion);
                data.putLong("Due", 100 + Parlor.TICKS);
                saved.put("WayfarerBalcony", data);
                var state = new Balcony();
                state.read(saved, true);
                check(state.parlor && state.status() == (motion == 0 ? 3 : 4), "wire state");
                if (motion != 0) check(state.progress(100 + Parlor.TICKS / 2) == .5f, "wrong clock");
                var disk = new CompoundTag();
                state.write(disk, false);
                state.read(disk, false);
                check(!state.moving() && state.out() == (motion == 0) && state.status() == (motion == 0 ? 3 : 0), "stale room after reload");
                if (state.out()) check(state.parlor && state.root.equals(ROOT) && state.facing == side, "wrong socket");
            }
        }
        System.out.println("Parlor checks passed on four sides, all half-ticks, doorway and interrupted saves");
    }
}
