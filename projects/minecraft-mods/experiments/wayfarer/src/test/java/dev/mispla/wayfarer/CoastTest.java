package dev.mispla.wayfarer;

import com.mojang.serialization.Lifecycle;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.material.Fluids;

/** A single in-memory chunk in the negative quadrant, surrounded by uncharted area. */
final class CoastTest {
    private static ProtoChunk shoal() {
        var biomes = new MappedRegistry<Biome>(Registries.BIOME, Lifecycle.stable());
        var effects = new BiomeSpecialEffects.Builder().skyColor(0).fogColor(0).waterColor(0).waterFogColor(0);
        Registry.register(biomes, Biomes.PLAINS, new Biome.BiomeBuilder().hasPrecipitation(true)
            .temperature(.5f).downfall(.5f).specialEffects(effects.build())
            .generationSettings(BiomeGenerationSettings.EMPTY).mobSpawnSettings(MobSpawnSettings.EMPTY).build());
        var chunk = new ProtoChunk(new ChunkPos(-1,-1), UpgradeData.EMPTY,
            LevelHeightAccessor.create(-64, 384), biomes.freeze(), null);
        for (int x = -16; x < 0; x++) for (int z = -16; z < 0; z++) {
            int depth = x == -1 ? 0 : x == -2 ? 2 : 25;
            chunk.setBlockState(new BlockPos(x, 62 - depth, z), Blocks.STONE.defaultBlockState(), false);
            for (int y = 63 - depth; y <= 62; y++)
                chunk.setBlockState(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState(), false);
        }
        return chunk;
    }

    private static void zoom() {
        var map = new Coast();
        var view = new Chart.View();
        for (int base : new int[]{-29999001, -1, 0, 420, 29999001}) {
            map.begin(base, -base);
            view.position(map, map.x0, map.z0);
            for (int i = 0; i < Coast.SIZE; i++) {
                int j = Coast.SIZE - 1 - i;
                int x = view.worldX(i), z = view.worldZ(j);
                for (int k = 0; k < 2; k++) {
                    view.zoom(map, i, j, true);
                    if (view.worldX(i) != x || view.worldZ(j) != z) throw new AssertionError("cursor drift");
                    if (view.x < map.x0 || view.z < map.z0 || view.x + view.span() > map.x0 + Coast.SIZE
                            || view.z + view.span() > map.z0 + Coast.SIZE) throw new AssertionError("texture bounds");
                    for (int n = 0; n < view.span(); n++) {
                        if (view.worldX(view.pixelX(view.x + n)) != view.x + n
                            || view.worldZ(view.pixelZ(view.z + n)) != view.z + n)
                            throw new AssertionError("click vs dot");
                    }
                }
                view.zoom(map, i, j, false);
                view.zoom(map, i, j, false);
                if (view.scale != 1 || view.x != map.x0 || view.z != map.z0) throw new AssertionError("reset");
            }
        }
    }

    static void check() {
        zoom();
        // No data-pack reload in this isolated JVM. Supply the vanilla water tag members.
        BuiltInRegistries.FLUID.bindTags(Map.of(FluidTags.WATER, List.of(
            BuiltInRegistries.FLUID.wrapAsHolder(Fluids.WATER),
            BuiltInRegistries.FLUID.wrapAsHolder(Fluids.FLOWING_WATER))));
        var chunk = shoal();
        var visits = new HashSet<ChunkPos>();
        LevelReader sea = (LevelReader)Proxy.newProxyInstance(CoastTest.class.getClassLoader(),
            new Class[]{LevelReader.class}, (p, method, a) -> {
                if (!method.getName().equals("getChunk") || a.length != 4 || !Boolean.FALSE.equals(a[3]))
                    throw new AssertionError("unexpected world access " + method);
                var pos = new ChunkPos((int)a[0], (int)a[1]);
                if (!visits.add(pos)) throw new AssertionError("read chunk twice");
                return pos.equals(chunk.getPos()) ? chunk : null;
            });
        var coast = new Coast();
        coast.begin(-3, -4);
        int ticks = 0, before = 0;
        while (coast.advance(sea)) {
            if (++ticks > 12 || visits.size() - before > Coast.CHUNKS_PER_TICK)
                throw new AssertionError("chart work per tick");
            before = visits.size();
            if (coast.waterAt(96, 96) != 20 || coast.waterAt(97, 96) != 2 || coast.waterAt(98, 96) != 0
                || coast.waterAt(99, 96) != -1) throw new AssertionError("depth, shore or missing chunk");
        }
        if (coast.progress() != 100 || visits.size() != 169) throw new AssertionError("incomplete");
        coast.begin(300, 300);
        if (coast.waterAt(96,96) != -1) throw new AssertionError("ghost shoal after recentering");
        System.out.println("Chart test passed in " + ticks + " batches, " + visits.size() + " chunk lookups");
    }
}
