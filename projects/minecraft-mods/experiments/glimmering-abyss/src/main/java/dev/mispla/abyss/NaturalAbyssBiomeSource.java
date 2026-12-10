package dev.mispla.abyss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.MultiNoiseBiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.gen.densityfunction.DensityFunction;

/** The opt-in preset uses vanilla biome placement outside the deep inland band. */
public final class NaturalAbyssBiomeSource extends BiomeSource {
    public static final RegistryKey<Biome> BIOME =
            RegistryKey.of(RegistryKeys.BIOME, GlimmeringAbyss.id("natural_abyss"));

    private static final RegistryKey<Biome> SHELF_BIOME =
            RegistryKey.of(RegistryKeys.BIOME, GlimmeringAbyss.id("shelf_abyss"));

    public static boolean isAbyssBiome(RegistryEntry<Biome> biome) {
        return biome.matchesKey(BIOME) || biome.matchesKey(SHELF_BIOME);
    }

    public static final Codec<NaturalAbyssBiomeSource> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    MultiNoiseBiomeSource.CODEC.fieldOf("overworld").forGetter(source -> source.overworld),
                    Biome.REGISTRY_CODEC.fieldOf("abyss").forGetter(source -> source.abyss),
                    Codec.BOOL.optionalFieldOf("build_shelves", false).forGetter(source -> source.buildShelves),
                    Codec.BOOL.optionalFieldOf("styled_shelves", false).forGetter(NaturalAbyssBiomeSource::styledShelves),
                    Codec.BOOL.optionalFieldOf("terraced_links", false).forGetter(NaturalAbyssBiomeSource::terracedLinks),
                    Codec.BOOL.optionalFieldOf("lamp_stations", false).forGetter(NaturalAbyssBiomeSource::lampStations)
            ).apply(instance, NaturalAbyssBiomeSource::new));

    private final MultiNoiseBiomeSource overworld;
    private final RegistryEntry<Biome> abyss;
    private final boolean buildShelves;
    private final boolean styledShelves;
    private final boolean terracedLinks;

    private final boolean lampStations;

    boolean lampStations() {
        return lampStations;
    }

    boolean styledShelves() {
        return styledShelves;
    }

    boolean terracedLinks() {
        return terracedLinks;
    }

    boolean buildsShelves() {
        return buildShelves && abyss.matchesKey(SHELF_BIOME);
    }

    static boolean isShelfBiome(RegistryEntry<Biome> biome) {
        return biome.matchesKey(SHELF_BIOME);
    }

    private NaturalAbyssBiomeSource(MultiNoiseBiomeSource overworld, RegistryEntry<Biome> abyss,
                                   boolean buildShelves, boolean styledShelves, boolean terracedLinks, boolean lampStations) {
        this.overworld = overworld;
        this.abyss = abyss;
        this.buildShelves = buildShelves;
        this.styledShelves = styledShelves;
        this.terracedLinks = terracedLinks;
        this.lampStations = lampStations;
    }

    @Override
    protected Codec<? extends BiomeSource> getCodec() {
        return CODEC;
    }

    @Override
    protected Stream<RegistryEntry<Biome>> biomeStream() {
        return Stream.concat(overworld.getBiomes().stream(), Stream.of(abyss));
    }

    @Override
    public RegistryEntry<Biome> getBiome(int x, int y, int z, MultiNoiseUtil.MultiNoiseSampler sampler) {
        int blockY = BiomeCoords.toBlock(y);
        if (blockY >= -56 && blockY < 16) {
            var position = new DensityFunction.UnblendedNoisePos(BiomeCoords.toBlock(x), blockY, BiomeCoords.toBlock(z));
            double inland = sampler.continentalness().sample(position);
            if (inland >= 0.11 && inland < 0.74) {
                return abyss;
            }
        }
        return overworld.getBiome(x, y, z, sampler);
    }

    @Override
    public void addDebugInfo(List<String> info, BlockPos pos, MultiNoiseUtil.MultiNoiseSampler sampler) {
        overworld.addDebugInfo(info, pos, sampler);
    }
}
