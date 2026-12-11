package dev.mispla.abyss;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.nbt.NbtElement;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/** The final vanilla decoration step supplies carved terrain and a bounded write region. */
public final class ShelfDwellingsFeature extends Feature<DefaultFeatureConfig> {
    private static final int WIDTH = 48;
    private static final int LOW = -56;
    private static final int HIGH = LOW + Long.SIZE - 1;
    private static final int MAX_FOOTINGS = 24;
    private static final int OPTIONS = 32;
    private static final boolean AUDIT = Boolean.getBoolean("abyss.shelf.audit");
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final Direction[] TERRACE_SIDES = {Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
    private static final int WRITE_FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private record Asset(String name, int doorX, int doorZ, Direction front) { }

    private static final Asset RESIDENCE = new Asset("east_residence", 1, 7, Direction.WEST);
    private static final Asset GARDEN = new Asset("garden_residence", 7, 1, Direction.NORTH);
    private static final Asset WORKSHOP = new Asset("weaving_workshop", 8, 1, Direction.NORTH);
    private static final Asset GOTHIC_RESIDENCE = new Asset("gothic_residence", 1, 7, Direction.WEST);
    private static final Asset LANTERN_WORKSHOP = new Asset("lantern_workshop", 3, 9, Direction.SOUTH);

    private record Footprint(long[] required, long[] occupied) { }
    private record Foundation(int footings, BlockPos roofContact) { }
    private record House(Asset asset, StructureTemplate template, StructurePlacementData data,
                         BlockBox box, BlockPos origin, BlockPos door, Direction front,
                         BlockPos approach, Footprint footprint, Foundation foundation, int score) { }

    private record Link(List<BlockPos> path, Map<BlockPos, BlockState> blocks, int stairs, int span) { }

    public ShelfDwellingsFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        var source = context.getGenerator().getBiomeSource();
        if (!(source instanceof NaturalAbyssBiomeSource abyss) || !abyss.buildsShelves()) return false;

        StructureWorldAccess world = context.getWorld();
        int x = context.getOrigin().getX() & -16;
        int z = context.getOrigin().getZ() & -16;
        long seed = world.getSeed();
        // Every anchor gets its own 3x3 block-write window with a chunk between windows.
        if (Math.floorMod(x >> 4, 4) != (seed & 3) ||
                Math.floorMod(z >> 4, 4) != ((seed >>> 8) & 3)) return false;
        if (!NaturalAbyssBiomeSource.isShelfBiome(world.getBiome(new BlockPos(x + 8, -28, z + 8)))) {
            return false;
        }

        boolean styled = abyss.styledShelves();
        boolean terraces = styled && abyss.terracedLinks();
        var shelf = new Shelf(world, x - 16, z - 16, styled, terraces);
        if (AUDIT) {
            System.out.printf("ABYSS_SHELF_WINDOW seed=%d chunk=%d,%d writable=%s%n",
                    seed, x >> 4, z >> 4, Arrays.toString(shelf.writable));
        }
        if (shelf.hasDwelling) return false;
        List<House> homes = shelf.find(styled ? GOTHIC_RESIDENCE : RESIDENCE);
        List<House> neighbors = null;
        List<House> workshop = null;
        List<House> chosen = List.of();
        Map<BlockPos, BlockPos> access = Map.of();
        Link link = null;
        Link fallback = null;
        List<House> fallbackPair = List.of();
        for (House home : homes) {
            List<House> plan = List.of(home);
            var routes = shelf.routes(home.approach, plan);
            if (routes.size() < 16 || furthest(routes, home.approach).getManhattanDistance(home.approach) < 5) {
                continue;
            }
            if (chosen.isEmpty() && home.foundation.roofContact == null) {
                chosen = plan;
                access = routes;
            }
            if (neighbors == null) {
                neighbors = shelf.find(styled ? LANTERN_WORKSHOP : GARDEN);
                if (!styled) workshop = shelf.find(WORKSHOP);
            }
            if (terraces) {
                for (House neighbor : neighbors) {
                    int rise = Math.abs(neighbor.origin.getY() - home.origin.getY());
                    boolean preferredRise = rise >= 5 && rise <= 20;
                    if (rise < 3 || !preferredRise && fallback != null || neighbor.box.intersects(home.box)
                            || home.door.getManhattanDistance(neighbor.door) < 15
                            || home.foundation.roofContact != null
                            && !world.getBlockState(home.foundation.roofContact).isOf(Blocks.DEEPSLATE)) continue;
                    var pair = List.of(home, neighbor);
                    var candidate = shelf.connect(pair);
                    if (candidate == null || candidate.blocks.keySet().stream()
                            .anyMatch(pos -> !world.getBlockState(pos).isAir())) continue;
                    if (!preferredRise) {
                        fallback = candidate;
                        fallbackPair = pair;
                        continue;
                    }
                    link = candidate;
                    chosen = pair;
                    access = shelf.routes(home.approach, pair);
                    break;
                }
                if (link != null) break;
                continue;
            }
            var expanded = new ArrayList<>(plan);
            shelf.addConnected(neighbors, expanded);
            if (!styled && expanded.size() == 2) shelf.addConnected(workshop, expanded);
            if (expanded.size() > chosen.size()) {
                chosen = List.copyOf(expanded);
                access = shelf.routes(home.approach, chosen);
            }
            if (chosen.size() == (styled ? 2 : 3)) break;
        }

        if (link == null && fallback != null) {
            link = fallback;
            chosen = fallbackPair;
            access = shelf.routes(chosen.get(0).approach, chosen);
        }
        if (abyss.lampStations() && chosen.size() == 1 && neighbors != null) {
            var expanded = new ArrayList<>(chosen);
            shelf.addConnected(neighbors, expanded);
            chosen = List.copyOf(expanded);
            access = shelf.routes(chosen.get(0).approach, chosen);
        }
        if (chosen.isEmpty()) {
            if (AUDIT) {
                System.out.printf("ABYSS_SHELF_SKIP seed=%d chunk=%d,%d candidates=%d%n", seed, x >> 4, z >> 4, homes.size());
            }
            return false;
        }

        if (AUDIT && terraces && link == null) {
            System.out.printf("ABYSS_TERRACE_SINGLE seed=%d chunk=%d,%d homeY=%s workshopY=%s reason=no-safe-height-link%n",
                    seed, x >> 4, z >> 4, heights(homes), heights(neighbors));
        }
        // Use the existing garden-house asset for a bunkhouse only when all three doors
        // remain connected and its envelope leaves the previously fitted stairs clear.
        if (abyss.lampStations() && chosen.size() == 2) {
            List<House> expanded = new ArrayList<>(chosen);
            Link built = link;
            var bunkhouses = shelf.find(GARDEN).stream().filter(h -> built == null
                    || built.path.stream().noneMatch(p -> h.box.contains(p) || h.box.contains(p.up()))
                    && built.blocks.keySet().stream().noneMatch(h.box::contains)).toList();
            shelf.addConnected(bunkhouses, expanded);
            if (expanded.size() == 3) {
                chosen = List.copyOf(expanded);
                access = shelf.routes(chosen.get(0).approach, chosen);
            }
        }
        BlockPos approach = chosen.get(0).approach;
        BlockPos start = furthest(access, approach);
        if (AUDIT) System.out.printf("ABYSS_SHELF_SITE seed=%d chunk=%d,%d houses=%d start=%s%n",
                seed, x >> 4, z >> 4, chosen.size(), position(start));
        for (House house : chosen) {
            shelf.place(house, context);
            if (abyss.lampStations()) {
                String supplies = house.asset == GARDEN ? "bunkhouse" : house.asset == LANTERN_WORKSHOP ? "dye_shop"
                        : chosen.size() > 1 ? "keepers_house" : "outpost";
                var barrels = house.template.getInfosForBlock(house.origin, house.data, Blocks.BARREL);
                if (!barrels.isEmpty()) {
                    var pos = barrels.get(0).pos();
                    if (world.getBlockEntity(pos) instanceof net.minecraft.block.entity.LootableContainerBlockEntity barrel) {
                        barrel.setLootTable(GlimmeringAbyss.id("chests/" + supplies), seed ^ pos.asLong());
                    }
                }
            }
            if (AUDIT) System.out.printf("ABYSS_SHELF_HOUSE kind=%s origin=%s from=%s door=%s front=%s footings=%d route=%s%n",
                    house.asset.name, position(house.origin), position(house.approach), position(house.door),
                    house.front.getName(), house.foundation.footings, path(access, house.approach));
            if (AUDIT && house.foundation.roofContact != null) {
                System.out.printf("ABYSS_TERRACE_ROOF_CONTACT at=%s%n", position(house.foundation.roofContact));
            }
        }
        if (link != null) {
            link.blocks.forEach((pos, state) -> world.setBlockState(pos, state, WRITE_FLAGS));
            if (AUDIT) System.out.printf("ABYSS_TERRACE_LINK rise=%d steps=%d placed=%d stairs=%d span=%d nodes=%s blocks=%s%n",
                    chosen.get(1).origin.getY() - chosen.get(0).origin.getY(), link.path.size() - 1,
                    link.blocks.size(), link.stairs, link.span,
                    String.join(";", link.path.stream().map(ShelfDwellingsFeature::position).toList()),
                    String.join(";", link.blocks.keySet().stream().map(ShelfDwellingsFeature::position).toList()));
        }
        if (abyss.lampStations()) {
            List<BlockPos> path = link != null ? link.path : chosen.size() > 1
                    ? points(access, chosen.get(1).approach) : List.of();
            shelf.pave(path);
            if (chosen.size() == 3) shelf.pave(points(access, chosen.get(2).approach));
            // One shaft per group. The landing must connect to the door on foot.
            var sites = access.keySet().stream().filter(p -> {
                int distance = p.getManhattanDistance(approach);
                return distance >= 5 && distance <= 20;
            }).sorted(Comparator.comparingInt((BlockPos p) -> Math.abs(10 - p.getManhattanDistance(approach)))
                    .thenComparingLong(BlockPos::asLong)).toList();
            for (BlockPos landing : sites) {
                int lx = landing.getX(), lz = landing.getZ();
                if (!shelf.inside(lx-2, lz-2) || !shelf.inside(lx+2, lz+2)
                        || !shelf.emptyChunks(lx-2, lz-2, lx+2, lz+2)) continue;
                var walk = points(access, landing);
                if (walk.stream().anyMatch(p -> !shelf.emptyChunks(p.getX(), p.getZ(), p.getX(), p.getZ()))) continue;
                var previous = walk.get(walk.size()-2);
                var backing = Direction.fromVector(lx-previous.getX(), 0, lz-previous.getZ());
                if (backing == null || path.contains(landing) || path.contains(landing.offset(backing))
                        || chosen.stream().anyMatch(h -> lx >= h.box.getMinX()-1 && lx <= h.box.getMaxX()+1
                        && lz >= h.box.getMinZ()-1 && lz <= h.box.getMaxZ()+1)) continue;
                if (LampStation.tryPlace(world, landing, backing)) {
                    shelf.pave(walk);
                    if (AUDIT) System.out.printf("ABYSS_LAMP_SHAFT landing=%s approach=%s route=%s%n",
                            position(landing), position(approach), path(access, landing));
                    break;
                }
            }
        }
        if (AUDIT) System.out.printf("ABYSS_SHELF_ENTRY route=%s%n", path(access, start));
        return true;
    }

    private static List<Integer> heights(List<House> houses) {
        return houses == null ? List.of() : houses.stream().map(house -> house.origin.getY()).distinct().sorted().toList();
    }

    private static String position(BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    private static BlockPos furthest(Map<BlockPos, BlockPos> routes, BlockPos start) {
        return routes.keySet().stream().max(Comparator.<BlockPos>comparingInt(start::getManhattanDistance)
                .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getY)
                .thenComparingInt(BlockPos::getZ)).orElse(start);
    }

    private static String path(Map<BlockPos, BlockPos> parents, BlockPos end) {
        var nodes = new ArrayDeque<String>();
        for (BlockPos pos = end; pos != null; pos = parents.get(pos)) nodes.addFirst(position(pos));
        return String.join(";", nodes);
    }

    private static List<BlockPos> points(Map<BlockPos, BlockPos> parents, BlockPos end) {
        var nodes = new ArrayDeque<BlockPos>();
        for (BlockPos p = end; p != null; p = parents.get(p)) nodes.addFirst(p);
        return new ArrayList<>(nodes);
    }

    private static final class Shelf {
        private final StructureWorldAccess world;
        private final int minX;
        private final int minZ;
        private final long[] air = new long[WIDTH * WIDTH];
        private final long[] solid = new long[WIDTH * WIDTH];
        private final boolean[] writable = new boolean[9];
        private final long[] lava;
        private final boolean terraces;
        private boolean hasDwelling;

        Shelf(StructureWorldAccess world, int minX, int minZ, boolean styled, boolean terraces) {
            this.world = world;
            this.minX = minX;
            this.minZ = minZ;
            this.terraces = terraces;
            lava = styled ? new long[WIDTH * WIDTH] : null;
            for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 3; dz++) {
                var chunk = world.getChunk((minX >> 4) + dx, (minZ >> 4) + dz, ChunkStatus.EMPTY, false);
                // A fully promoted neighboring chunk can contain player work.
                writable[dx * 3 + dz] = chunk != null && !chunk.getStatus().isAtLeast(ChunkStatus.FULL);
            }
            var pos = new BlockPos.Mutable();
            for (int dx = 0; dx < WIDTH; dx++) for (int dz = 0; dz < WIDTH; dz++) {
                int column = dx * WIDTH + dz;
                for (int y = LOW; y <= HIGH; y++) {
                    pos.set(minX + dx, y, minZ + dz);
                    var state = world.getBlockState(pos);
                    hasDwelling |= state.isOf(GlimmeringAbyss.WARM_WINDOW);
                    long bit = 1L << (y - LOW);
                    if (styled && state.getFluidState().isIn(FluidTags.LAVA)) lava[column] |= bit;
                    if (state.isAir()) {
                        air[column] |= bit;
                    } else if (state.getFluidState().isEmpty() && !state.hasBlockEntity()
                            && !(state.getBlock() instanceof FallingBlock)
                            && state.isSideSolidFullSquare(world, pos, Direction.UP)) {
                        solid[column] |= bit;
                    }
                }
            }
        }

        private int column(int x, int z) {
            return (x - minX) * WIDTH + (z - minZ);
        }

        private boolean inside(int x, int z) {
            return x >= minX && x < minX + WIDTH && z >= minZ && z < minZ + WIDTH;
        }

        private boolean skyFree(int x, int y, int z, int height) {
            long mask = ((1L << height) - 1) << (y - LOW);
            return (air[column(x, z)] & mask) == mask;
        }

        private boolean support(int x, int y, int z) {
            return (solid[column(x, z)] & (1L << (y - LOW))) != 0;
        }

        private boolean walkable(BlockPos p) {
            return inside(p.getX(), p.getZ()) && p.getY() > LOW && p.getY() < HIGH
                    && skyFree(p.getX(), p.getY(), p.getZ(), 2) && support(p.getX(), p.getY() - 1, p.getZ());
        }

        List<House> find(Asset asset) {
            var template = world.toServerWorld().getStructureTemplateManager()
                    .getTemplate(GlimmeringAbyss.id("shelf_" + asset.name)).orElseThrow();
            var candidates = new ArrayList<House>();
            int height = template.getSize().getY();
            for (BlockRotation rotation : BlockRotation.values()) {
                var data = new StructurePlacementData().setRotation(rotation).setIgnoreEntities(true).setUpdateNeighbors(true);
                var local = template.calculateBoundingBox(data, BlockPos.ORIGIN);
                Direction front = rotation.rotate(asset.front);
                BlockPos localDoor = StructureTemplate.transformAround(new BlockPos(asset.doorX, 1, asset.doorZ),
                        data.getMirror(), rotation, data.getPosition());
                int width = local.getBlockCountX();
                int depth = local.getBlockCountZ();
                Footprint footprint = clearance(template, data, local, depth);
                int interval = terraces ? 1 : 2;
                for (int x = minX + 2; x + width < minX + WIDTH - 1; x += interval) {
                    for (int z = minZ + 2; z + depth < minZ + WIDTH - 1; z += interval) {
                        int endX = x + width - 1;
                        int endZ = z + depth - 1;
                        if (!emptyChunks(x, z, endX, endZ)) continue;
                        boolean fineAlignment = terraces && (((x - minX) | (z - minZ)) & 1) != 0;
                        int bottom = fineAlignment ? -47 : LOW + 4;
                        for (int y = HIGH - height + 1; y >= bottom; y--) {
                            if (!support(x + width / 2, y - 1, z + depth / 2)) continue;
                            Foundation base = foundation(x, y, z, endX, endZ, footprint,
                                    terraces && asset == GOTHIC_RESIDENCE && y >= -47);
                            if (base == null) continue;
                            BlockPos origin = new BlockPos(x - local.getMinX(), y, z - local.getMinZ());
                            BlockPos door = origin.add(localDoor);
                            BlockPos approach = door.offset(front, 2);
                            // The template has a one-block covered doorstep outside its door.
                            if (!walkable(approach)) approach = approach.down();
                            if (!walkable(approach)) continue;
                            if (approach.getY() < door.getY() && !emptyChunks(approach.getX(), approach.getZ(),
                                    approach.getX(), approach.getZ())) continue;
                            BlockBox box = new BlockBox(x, y, z, endX, y + height - 1, endZ);
                            if (!withinBiome(box, door)) continue;
                            int score = 6 * (y - LOW) - 3 * base.footings - (base.roofContact == null ? 0 : 25)
                                    - Math.abs(x + width / 2 - minX - WIDTH / 2)
                                    - Math.abs(z + depth / 2 - minZ - WIDTH / 2);
                            if (lava != null) score -= nearbyLava(approach) * 5;
                            candidates.add(new House(asset, template, data, box, origin, door, front, approach, footprint, base, score));
                        }
                    }
                }
            }
            candidates.sort(Comparator.comparingInt(House::score).reversed());
            var spread = new ArrayList<House>();
            for (House candidate : candidates) {
                if (spread.stream().anyMatch(p -> p.door.getManhattanDistance(candidate.door) < 6)) continue;
                spread.add(candidate);
                if (spread.size() == OPTIONS) break;
            }
            return spread;
        }

        private int nearbyLava(BlockPos approach) {
            int columns = 0;
            long height = 15L << (approach.getY() - LOW - 2);
            for (int x = approach.getX() - 4; x <= approach.getX() + 4; x++)
                for (int z = approach.getZ() - 4; z <= approach.getZ() + 4; z++)
                    if (inside(x, z) && (lava[column(x, z)] & height) != 0) columns++;
            return columns;
        }

        private boolean emptyChunks(int x, int z, int endX, int endZ) {
            for (int dx = (x - minX) >> 4; dx <= (endX - minX) >> 4; dx++)
                for (int dz = (z - minZ) >> 4; dz <= (endZ - minZ) >> 4; dz++)
                    if (!writable[dx * 3 + dz]) return false;
            return true;
        }

        private boolean withinBiome(BlockBox box, BlockPos door) {
            if (!NaturalAbyssBiomeSource.isShelfBiome(world.getBiome(door))) return false;
            for (int x : new int[]{box.getMinX(), box.getMaxX()})
                for (int z : new int[]{box.getMinZ(), box.getMaxZ()}) {
                    if (!NaturalAbyssBiomeSource.isShelfBiome(world.getBiome(new BlockPos(x, box.getMinY(), z)))
                            || !NaturalAbyssBiomeSource.isShelfBiome(world.getBiome(new BlockPos(x, box.getMaxY(), z)))) return false;
                }
            return true;
        }

        /** Floor columns keep their interior clear. Projecting eaves only need their actual space. */
        private Footprint clearance(StructureTemplate template, StructurePlacementData data, BlockBox box, int depth) {
            long[] footprint = new long[box.getBlockCountX() * depth];
            for (var raw : template.writeNbt(new NbtCompound()).getList("blocks", NbtElement.COMPOUND_TYPE)) {
                var xyz = ((NbtCompound) raw).getList("pos", NbtElement.INT_TYPE);
                var pos = StructureTemplate.transformAround(new BlockPos(xyz.getInt(0), xyz.getInt(1), xyz.getInt(2)),
                        data.getMirror(), data.getRotation(), data.getPosition());
                int index = (pos.getX() - box.getMinX()) * depth + pos.getZ() - box.getMinZ();
                footprint[index] |= 1L << pos.getY();
            }
            long[] occupied = footprint.clone();
            for (int i = 0; i < footprint.length; i++) {
                long mask = footprint[i];
                if ((mask & 1L) != 0) {
                    footprint[i] = (Long.highestOneBit(mask) << 1) - 1;
                }
            }
            return new Footprint(footprint, occupied);
        }

        private Foundation foundation(int x, int y, int z, int endX, int endZ, Footprint footprint, boolean upperEave) {
            int footings = 0;
            BlockPos roofContact = null;
            for (int xx = x; xx <= endX; xx++) for (int zz = z; zz <= endZ; zz++) {
                int index = (xx - x) * (endZ - z + 1) + zz - z;
                long mask = footprint.required[index];
                long solidInRoom = mask << (y - LOW) & ~air[column(xx, zz)];
                if (solidInRoom != 0) {
                    if (!upperEave || roofContact != null || Long.bitCount(solidInRoom) != 1
                            || xx != x && xx != endX && zz != z && zz != endZ) return null;
                    int blockY = LOW + Long.numberOfTrailingZeros(solidInRoom);
                    if (blockY - y < 11 || (footprint.occupied[index] & (1L << (blockY - y))) == 0) return null;
                    var contact = new BlockPos(xx, blockY, zz);
                    if (!world.getBlockState(contact).isOf(Blocks.DEEPSLATE)
                            || !world.getBlockState(contact.down()).isAir()) return null;
                    roofContact = contact;
                }
                if ((mask & 1L) == 0) continue;
                if (support(xx, y - 1, zz) && support(xx, y - 2, zz)) continue;
                if (!skyFree(xx, y - 1, zz, 1) || !support(xx, y - 2, zz)
                        || !support(xx, y - 3, zz) || ++footings > MAX_FOOTINGS) return null;
            }
            return new Foundation(footings, roofContact);
        }

        void addConnected(List<House> options, List<House> plan) {
            if (lava != null) {
                int entryHeight = plan.get(0).approach.getY();
                options = options.stream().sorted(Comparator.comparingInt(house -> {
                    int rise = Math.abs(house.approach.getY() - entryHeight);
                    return rise >= 1 && rise <= 5 ? 0 : 1;
                })).toList();
            }
            for (House house : options) {
                if (plan.stream().anyMatch(other -> house.box.intersects(other.box)
                        || house.door.getManhattanDistance(other.door) < 15)) continue;
                plan.add(house);
                var network = routes(plan.get(0).approach, plan);
                if (plan.stream().allMatch(p -> network.containsKey(p.approach))) return;
                plan.remove(plan.size() - 1);
            }
        }

        Map<BlockPos, BlockPos> routes(BlockPos from, List<House> plan) {
            var visited = new HashMap<BlockPos, BlockPos>();
            var queue = new ArrayDeque<BlockPos>();
            if (obstructed(from, plan) || terraces && besideLava(from)) return visited;
            visited.put(from, null);
            queue.add(from);
            while (!queue.isEmpty()) {
                BlockPos current = queue.remove();
                for (Direction side : terraces ? TERRACE_SIDES : SIDES) {
                    BlockPos adjacent = current.offset(side);
                    for (int rise = -1; rise <= 1; rise++) {
                        BlockPos next = adjacent.up(rise);
                        if (visited.containsKey(next) || !walkable(next) || obstructed(next, plan)) continue;
                        if (terraces && besideLava(next)) continue;
                        if (rise > 0 && (current.getY() + 2 > HIGH
                                || !skyFree(current.getX(), current.getY() + 2, current.getZ(), 1))) continue;
                        if (rise < 0 && !skyFree(next.getX(), next.getY() + 2, next.getZ(), 1)) continue;
                        visited.put(next, current);
                        queue.add(next);
                    }
                }
            }
            return visited;
        }

        // Only the opt-in exercise uses this connector. The existing surface walk supplies
        // both ends; a new span can join them across at most four intervening columns.
        Link connect(List<House> pair) {
            BlockPos home = pair.get(0).approach;
            BlockPos workshop = pair.get(1).approach;
            var from = routes(home, pair);
            var to = routes(workshop, pair);
            if (from.size() < 16 || to.size() < 8) return null;
            List<BlockPos> direct = from.containsKey(workshop) ? points(from, workshop) : List.of();
            Link best = null;
            for (BlockPos bank : from.keySet()) {
                if (bank.getManhattanDistance(home) < 3 || bank.getManhattanDistance(workshop) < 3) continue;
                for (Direction direction : SIDES) for (int length = 2; length <= 5; length++) {
                    BlockPos other = bank.offset(direction, length);
                    if (!to.containsKey(other) || other.getManhattanDistance(workshop) < 3
                            || other.getManhattanDistance(home) < 3) continue;
                    if (!inside(bank.getX(), bank.getZ()) || !inside(other.getX(), other.getZ())) continue;
                    var blocks = bridge(pair, bank, direction, length);
                    if (blocks.isEmpty()) continue;
                    var path = points(from, bank);
                    for (int i = 1; i < length; i++) path.add(bank.offset(direction, i));
                    var exit = points(to, other);
                    Collections.reverse(exit);
                    path.addAll(exit);
                    if (path.size() > 100 || !direct.isEmpty() && path.size() > direct.size() + 8
                            || new HashSet<>(path).size() != path.size()
                            || path.stream().anyMatch(p -> blocks.containsKey(p) || blocks.containsKey(p.up()))) continue;
                    if (best == null || path.size() < best.path.size()) {
                        Link candidate = fitStairs(pair, new Link(path, blocks, 0, length - 1));
                        if (candidate != null) best = candidate;
                    }
                }
            }
            if (best != null) return best;
            if (direct.isEmpty() || direct.size() > 100) return null;
            return fitStairs(pair, new Link(direct, new LinkedHashMap<>(), 0, 0));
        }

        private Map<BlockPos, BlockState> bridge(List<House> pair, BlockPos bank, Direction direction, int length) {
            var blocks = new LinkedHashMap<BlockPos, BlockState>();
            Direction side = direction.rotateYClockwise();
            // Both abutments must bear on natural rock across the whole width.
            for (int end : new int[]{0, length}) for (int width = -1; width <= 1; width++) {
                BlockPos p = bank.offset(direction, end).offset(side, width).down();
                if (!inside(p.getX(), p.getZ()) || !support(p.getX(), p.getY(), p.getZ())) return Map.of();
            }
            boolean gap = false;
            var rail = rail(direction);
            for (int i = 1; i < length; i++) {
                BlockPos tread = bank.offset(direction, i);
                if (besideLava(tread) || !vacant(tread, 2, pair)) return Map.of();
                for (int width = -1; width <= 1; width++) {
                    BlockPos lane = tread.offset(side, width);
                    if (!vacant(lane, 2, pair)) return Map.of();
                    BlockPos deck = lane.down();
                    if (!support(deck.getX(), deck.getY(), deck.getZ())) {
                        if (!vacant(deck, 1, pair)) return Map.of();
                        blocks.put(deck, Blocks.DEEPSLATE_TILES.getDefaultState());
                        if (width == 0) gap = true;
                    }
                    if (width != 0) blocks.put(lane, rail);
                }
            }
            return gap ? blocks : Map.of();
        }

        private BlockState rail(Direction direction) {
            boolean eastWest = direction.getAxis() == Direction.Axis.X;
            return Blocks.IRON_BARS.getDefaultState().with(PaneBlock.EAST, eastWest)
                    .with(PaneBlock.WEST, eastWest).with(PaneBlock.NORTH, !eastWest).with(PaneBlock.SOUTH, !eastWest);
        }

        private boolean guardLedges(List<House> pair, List<BlockPos> path, Map<BlockPos, BlockState> blocks) {
            var walkingSpace = new HashSet<BlockPos>();
            for (BlockPos p : path) {
                walkingSpace.add(p.down());
                walkingSpace.add(p);
                walkingSpace.add(p.up());
            }
            int added = 0;
            for (int i = 1; i < path.size() - 1; i++) {
                BlockPos p = path.get(i);
                if (!walkable(p) || p.getY() < LOW + 3) continue;
                BlockPos next = path.get(i + 1);
                Direction heading = Direction.fromVector(next.getX() - p.getX(), 0, next.getZ() - p.getZ());
                if (heading == null) continue;
                for (Direction side : new Direction[]{heading.rotateYClockwise(), heading.rotateYCounterclockwise()}) {
                    BlockPos edge = p.offset(side);
                    if (!inside(edge.getX(), edge.getZ()) || !skyFree(edge.getX(), edge.getY() - 3, edge.getZ(), 5)
                            || walkingSpace.contains(edge) || walkingSpace.contains(edge.down())
                            || blocks.containsKey(edge)) continue;
                    // The short catwalk bears directly against the natural rock under the tread.
                    if (!vacant(edge.down(), 3, pair) || besideLava(edge) || ++added > 4) return false;
                    blocks.put(edge.down(), Blocks.DEEPSLATE_TILES.getDefaultState());
                    blocks.put(edge, rail(heading));
                }
            }
            return true;
        }

        private Link fitStairs(List<House> pair, Link link) {
            List<BlockPos> path = link.path;
            var blocks = new LinkedHashMap<>(link.blocks);
            var steps = new HashSet<BlockPos>();
            for (int direction : new int[]{1, -1}) {
                for (int i = direction > 0 ? 1 : path.size() - 2; i > 0 && i < path.size() - 1; i += direction) {
                    BlockPos lower = path.get(i);
                    BlockPos higher = path.get(i + direction);
                    BlockPos previous = path.get(i - direction);
                    if (higher.getY() != lower.getY() + 1 || previous.getY() > lower.getY()
                            || previous.getY() < lower.getY() && !steps.contains(previous)) continue;
                    if (pair.stream().anyMatch(house -> house.approach.getManhattanDistance(lower) < 3)
                            || !walkable(lower) || besideLava(lower) || !vacant(lower, 3, pair)) continue;
                    Direction facing = Direction.fromVector(higher.getX() - lower.getX(), 0, higher.getZ() - lower.getZ());
                    if (facing == null || blocks.containsKey(lower)) continue;
                    // The threshold stair uses the same native tread and directly supported base.
                    blocks.put(lower, Blocks.COBBLED_DEEPSLATE_STAIRS.getDefaultState().with(StairsBlock.FACING, facing));
                    steps.add(lower);
                }
            }
            if (steps.isEmpty() || !guardLedges(pair, path, blocks) || blocks.size() > 40) return null;
            return new Link(path, blocks, steps.size(), link.span);
        }

        private boolean vacant(BlockPos p, int height, List<House> pair) {
            int x = p.getX(), y = p.getY(), z = p.getZ();
            return inside(x, z) && y >= LOW && y + height - 1 <= HIGH && emptyChunks(x, z, x, z)
                    && skyFree(x, y, z, height) && !obstructed(p, pair)
                    && NaturalAbyssBiomeSource.isShelfBiome(world.getBiome(p));
        }

        private boolean besideLava(BlockPos pos) {
            long levels = 15L << Math.max(0, pos.getY() - LOW - 2);
            for (Direction side : SIDES) {
                BlockPos p = pos.offset(side);
                if (inside(p.getX(), p.getZ()) && (lava[column(p.getX(), p.getZ())] & levels) != 0) return true;
            }
            return false;
        }

        private boolean obstructed(BlockPos pos, List<House> plan) {
            return plan.stream().anyMatch(p -> p.box.contains(pos) || p.box.contains(pos.up()));
        }

        // Mark only the narrow tread. Neighbor-chunk decoration can still run after this feature.
        void pave(List<BlockPos> path) {
            for (BlockPos feet : path) {
                var floor = feet.down();
                var state = world.getBlockState(floor);
                if (emptyChunks(floor.getX(), floor.getZ(), floor.getX(), floor.getZ())
                        && (state.isIn(net.minecraft.registry.tag.BlockTags.BASE_STONE_OVERWORLD)
                        || state.isOf(Blocks.DRIPSTONE_BLOCK) || state.isOf(Blocks.CALCITE))) {
                    world.setBlockState(floor, GlimmeringAbyss.LAMP_PAVING.getDefaultState(), WRITE_FLAGS);
                }
            }
        }

        void place(House house, FeatureContext<DefaultFeatureConfig> context) {
            var box = house.box;
            int y = box.getMinY() - 1;
            for (int x = box.getMinX(); x <= box.getMaxX(); x++)
                for (int z = box.getMinZ(); z <= box.getMaxZ(); z++) {
                    long mask = house.footprint.required[(x - box.getMinX()) * box.getBlockCountZ() + z - box.getMinZ()];
                    if ((mask & 1L) != 0 && skyFree(x, y, z, 1)) {
                        world.setBlockState(new BlockPos(x, y, z), Blocks.COBBLED_DEEPSLATE.getDefaultState(), WRITE_FLAGS);
                    }
                }
            if (house.approach.getY() < house.door.getY()) {
                // The single stair occupies already-checked air at the threshold.
                world.setBlockState(house.approach, Blocks.COBBLED_DEEPSLATE_STAIRS.getDefaultState()
                        .with(StairsBlock.FACING, house.front.getOpposite()), WRITE_FLAGS);
            }
            if (!house.template.place(world, house.origin, house.origin, house.data, context.getRandom(), WRITE_FLAGS)) {
                throw new IllegalStateException("Cannot place shelf template " + house.asset.name);
            }
        }
    }
}
