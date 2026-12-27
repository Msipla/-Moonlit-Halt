package dev.mispla.wayfarer;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.biome.Biome;

/** One observation at a real stop. Never request terrain to decorate a book. */
record LogStamp(long time, ResourceLocation biome, String sky) {
    static LogStamp observe(LevelAccessor level, BlockPos here) {
        long now = level.dayTime();
        var chunk = level.getChunk(here.getX() >> 4, here.getZ() >> 4, ChunkStatus.FULL, false);
        if (chunk == null) return new LogStamp(now, null, "");
        var holder = chunk.getNoiseBiome(QuartPos.fromBlock(here.getX()), QuartPos.fromBlock(here.getY()),
                                         QuartPos.fromBlock(here.getZ()));
        var id = holder.unwrapKey().map(k -> k.location()).orElse(null);
        String sky = "";
        if (level.dimensionType().hasSkyLight()) {
            var weather = level.getLevelData().isRaining() ? holder.value().getPrecipitationAt(here) : Biome.Precipitation.NONE;
            sky = switch (weather) {
                case SNOW -> "雪";
                case RAIN -> {
                    // ClientLevelData.isThundering() is always false in 1.20.1.
                    boolean storm = level.isClientSide() && level instanceof net.minecraft.world.level.Level world
                        ? world.isThundering() : level.getLevelData().isThundering();
                    yield storm ? "雷雨" : "雨";
                }
                case NONE -> "晴";
            };
        }
        return new LogStamp(now, id, sky);
    }

    CompoundTag write() {
        var tag = new CompoundTag();
        tag.putLong("Time", time);
        if (biome != null) tag.putString("Biome", biome.toString());
        if (!sky.isEmpty()) tag.putString("Sky", sky);
        return tag;
    }

    static LogStamp read(CompoundTag tag) {
        String id = tag.getString("Biome"), sky = tag.getString("Sky");
        return new LogStamp(tag.getLong("Time"), id.isEmpty() ? null : ResourceLocation.tryParse(id),
            switch (sky) { case "晴", "雨", "雷雨", "雪" -> sky; default -> ""; });
    }

    String clock() {
        int minutes = (int)((Math.floorMod(time, 24000L) + 6000) % 24000 * 60 / 1000);
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    Component landscape() {
        if (biome == null) return Component.literal("地貌未录");
        return Component.translatableWithFallback(biome.toLanguageKey("biome"), "未命名地域");
    }
}
