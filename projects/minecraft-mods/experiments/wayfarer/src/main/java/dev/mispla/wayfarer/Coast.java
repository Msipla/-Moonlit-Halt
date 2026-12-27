package dev.mispla.wayfarer;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/** A chart of loaded surface columns only. It is never used for collision decisions. */
final class Coast {
    static final int SIZE = 192;
    private static final int UNKNOWN = -1, LAND = 0, CAP = 20;
    private static final int[] WATER = {0x438c90, 0x30767f, 0x225b6a, 0x184353, 0x123242};
    private final int[] depth = new int[SIZE * SIZE];
    private final int[] elevation = new int[SIZE * SIZE];
    private final int[] tint = new int[SIZE * SIZE];
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    int x0, z0;

    // World reads stay on the client thread. Draw the ship's own surroundings first.
    static final int CHUNKS_PER_TICK = 16;
    private final ArrayList<ChunkPos> pending = new ArrayList<>();
    private int total;

    void begin(int x, int z) {
        x0 = x - SIZE / 2;
        z0 = z - SIZE / 2;
        Arrays.fill(depth, UNKNOWN);
        pending.clear();
        for (int cx = x0 >> 4; cx <= (x0 + SIZE - 1) >> 4; cx++)
            for (int cz = z0 >> 4; cz <= (z0 + SIZE - 1) >> 4; cz++)
                pending.add(new ChunkPos(cx, cz));
        total = pending.size();
        pending.sort(Comparator.comparingInt(c -> {
            int dx = c.getMiddleBlockX() - x, dz = c.getMiddleBlockZ() - z;
            return -(dx * dx + dz * dz);
        }));
    }

    int progress() { return total == 0 ? 0 : 100 * (total - pending.size()) / total; }

    boolean advance(LevelReader world) {
        if (pending.isEmpty()) return false;
        for (int n = 0; n < CHUNKS_PER_TICK && !pending.isEmpty(); n++) {
            var cell = pending.remove(pending.size() - 1);
            int cx = cell.x, cz = cell.z;
            var chunk = world.getChunk(cx, cz, ChunkStatus.FULL, false);
            if (chunk == null) continue;
            int xmax = Math.min(x0 + SIZE, (cx + 1) << 4), zmax = Math.min(z0 + SIZE, (cz + 1) << 4);
            for (int b = Math.max(z0, cz << 4); b < zmax; b++) {
                for (int a = Math.max(x0, cx << 4); a < xmax; a++) {
                    int i = (b - z0) * SIZE + (a - x0);
                    int h = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, a & 15, b & 15);
                    if (chunk.isOutsideBuildHeight(h)) continue;
                    elevation[i] = h;
                    var state = chunk.getBlockState(pos.set(a, h, b));
                    if (state.getFluidState().is(FluidTags.WATER) && !state.blocksMotion()) {
                        int d = 1;
                        while (d < CAP && !chunk.isOutsideBuildHeight(h - d)) {
                            var below = chunk.getBlockState(pos.set(a, h - d, b));
                            if (below.blocksMotion() || !below.getFluidState().is(FluidTags.WATER)) break;
                            d++;
                        }
                        depth[i] = d;
                    } else {
                        depth[i] = LAND;
                        tint[i] = state.getMapColor(world, pos).col;
                    }
                }
            }
        }
        return true;
    }

    void paint(DynamicTexture tile) {
        var pixels = tile.getPixels();
        for (int b = 0; b < SIZE; b++) for (int a = 0; a < SIZE; a++) {
            int rgb = color(a, b);
            pixels.setPixelRGBA(a, b, 0xff000000 | (rgb >> 16) | (rgb & 0xff00) | ((rgb & 255) << 16));
        }
        tile.upload();
    }

    private static int band(int d) {
        return d <= 2 ? 0 : d <= 5 ? 1 : d <= 9 ? 2 : d <= 15 ? 3 : 4;
    }

    private int color(int x, int z) {
        int i = z * SIZE + x, d = depth[i];
        if (d == UNKNOWN) return ((x + z) & 7) == 0 ? 0x2a393b : 0x1b282d;
        int up = z == 0 ? i : i - SIZE, left = x == 0 ? i : i - 1;
        if (d == LAND) {
            int relief = depth[up] == LAND ? Integer.compare(elevation[i], elevation[up]) : 0;
            int base = relief > 0 ? 0xaaa377 : relief < 0 ? 0x655c4d : 0x817c59;
            int rgb = tint[i] == 0 ? 0x607064 : tint[i];
            return ((base & 0xfefefe) >> 1) + ((rgb & 0xfefefe) >> 1);
        }
        if (depth[up] == LAND || depth[left] == LAND || x < SIZE - 1 && depth[i + 1] == LAND
                || z < SIZE - 1 && depth[i + SIZE] == LAND) return 0x9ac7ae;
        boolean contour = depth[up] > 0 && band(depth[up]) != band(d)
                       || depth[left] > 0 && band(depth[left]) != band(d);
        return WATER[band(d)] + (contour ? 0x102129 : 0);
    }

    int waterAt(int dx, int dz) {
        return dx < 0 || dx >= SIZE || dz < 0 || dz >= SIZE ? UNKNOWN : depth[dz * SIZE + dx];
    }

    // Only a surface advisory. Do not infer navigable volume from the colour of a pixel.
    String caution(double x, double z, java.util.List<BlockPos> stops) {
        int segment = 0;
        for (var stop : stops) {
            segment++;
            double dx = stop.getX() + .5 - x, dz = stop.getZ() + .5 - z;
            int n = Math.max(1, (int)Math.ceil(Math.max(Math.abs(dx), Math.abs(dz))));
            for (int i = 1; i <= n; i++) {
                int d = waterAt((int)Math.floor(x + dx * i / n) - x0, (int)Math.floor(z + dz * i / n) - z0);
                if (d <= 2) return "第 " + segment + " 段" +
                    (d < 0 ? "超出测区" : d == 0 ? "经过非水面" : "有浅水") + "  ·  不会自动绕障";
            }
            x = stop.getX() + .5;
            z = stop.getZ() + .5;
        }
        return "";
    }

    String reading(int x, int z) {
        int i = z * SIZE + x;
        return switch (depth[i]) {
            case UNKNOWN -> "未测";
            case LAND -> "地表 Y" + elevation[i];
            case CAP -> "水深 20+";
            default -> "水深 " + depth[i];
        };
    }
}
