package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Checks the exact client transforms against the cells that the server places. */
final class BalconyTest {
    private static final BlockPos ROOT = new BlockPos(-4, 1, 3);
    private static final float EPS = .0001f;

    private static void require(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }

    static void check() {
        for (var side : Direction.Plane.HORIZONTAL) {
            preview(side, true);
            preview(side, false);
            clearance(side);
            restore(side, 0);
            restore(side, 1);
            restore(side, -1);
            for (int step = 0; step <= 2 * Balcony.TICKS; step++)
                pose(side, step / (2f * Balcony.TICKS));
        }
        System.out.println("Balcony checks passed: clearance, save interruptions, hinges and landings on four sides");
    }

    private static void preview(Direction side, boolean balcony) {
        var view = new DockView();
        view.faceMount(side, balcony, 100);
        view.update(500);
        var pose = new PoseStack();
        var hull = new Hull.Blueprint(java.util.Map.of(), ROOT.offset(-3, 0, -3), ROOT.offset(3, 4, 3));
        view.apply(pose, hull, 5, ROOT, 180, 144, 1);
        var tip = pose.last().pose().transformDirection(side.getStepX(), 0, side.getStepZ(), new Vector3f());
        require(tip.y > 0 && tip.z > 0, "part obscured behind cabin");
    }

    private static void clearance(Direction side) {
        var cells = new HashSet<BlockPos>();
        for (int i = 0; i < Balcony.TILES; i++) {
            BlockPos cell = Balcony.offset(ROOT, side, i);
            require(cells.add(cell) && !cell.equals(ROOT), "six distinct cells");
            if (i == Balcony.BENCH) require(cell.equals(ROOT.relative(side, 2)), "workbench position");
            for (int y = 0; y <= 3; y++) {
                var hit = cell.above(y);
                var problem = Balcony.obstruction(ROOT, side, hit::equals);
                require(y < 3 ? hit.equals(problem) : problem == null, "wing clearance");
            }
        }
        require(Balcony.obstruction(ROOT, side, ROOT::equals) == null, "mount obstructs itself");
        require(ROOT.above().equals(Balcony.obstruction(ROOT, side, ROOT.above()::equals)), "mount passage");
    }

    private static void restore(Direction side, int motion) {
        var data = new CompoundTag();
        data.putLong("Root", ROOT.asLong());
        data.putInt("Side", side.get2DDataValue());
        data.putBoolean("Open", motion == 0);
        data.putInt("Motion", motion);
        data.putLong("Due", 100 + Balcony.TICKS);
        var packet = new CompoundTag();
        packet.put("WayfarerBalcony", data);
        var deck = new Balcony();
        deck.read(packet, true);
        require(deck.out() && deck.moving() == (motion != 0) && deck.facing == side, "dock update");
        if (motion != 0) {
            require(deck.progress(99) == (motion > 0 ? 0 : 1), "early packet");
            require(deck.progress(100 + Balcony.TICKS / 2) == .5f, "halfway");
            require(deck.progress(101 + Balcony.TICKS) == (motion > 0 ? 1 : 0), "late packet");
        }
        var save = new CompoundTag();
        deck.write(save, false);
        deck.read(save, false);
        require(!deck.moving() && deck.out() == (motion == 0), "no phantom floor on reload");
        if (deck.out()) require(deck.root.equals(ROOT) && deck.facing == side, "reopened on other side");
        data.putLong("Root", new BlockPos(-Loft.SPAN, 0, 0).asLong());
        deck.read(packet, true);
        require(!deck.out(), "invalid socket");
    }

    private static Vector3f point(Matrix4f pose, float x) {
        return pose.transformPosition(x, 1, .5f, new Vector3f());
    }

    private static void pose(Direction side, float progress) {
        for (int row = 0; row < 2; row++) {
            var centre = new PoseStack();
            int mid = 3 * row + 1;
            boolean slid = BalconyRenderer.position(ROOT, side, mid, progress, centre);
            require(slid == (progress > row * .25f), "slide sequence");
            for (int wing = -1; wing <= 1; wing++) {
                int i = mid + wing;
                var stack = new PoseStack();
                require(BalconyRenderer.position(ROOT, side, i, progress, stack) == slid, "split row");
                if (!slid) continue;
                var matrix = stack.last().pose();
                if (progress == 1) {
                    var cell = Balcony.offset(ROOT, side, i);
                    require(point(matrix, .5f).distance(cell.getX()+.5f, cell.getY()+1, cell.getZ()+.5f) < EPS,
                        "server/client landing");
                }
                if (wing == 0) continue;
                var hinge = point(centre.last().pose(), wing < 0 ? 0 : 1);
                var tip = point(matrix, wing < 0 ? 0 : 1);
                require(hinge.distance(point(matrix, wing < 0 ? 1 : 0)) < EPS, "detached hinge");
                require(Math.abs(tip.distance(hinge) - 1) < EPS, "wing stretched");
                require(tip.y >= hinge.y - EPS && tip.y <= hinge.y + 1 + EPS, "wing inverted");
                if (progress <= .5f) require(Math.abs(tip.y - hinge.y - 1) < EPS, "premature unfolding");
            }
        }
    }
}
