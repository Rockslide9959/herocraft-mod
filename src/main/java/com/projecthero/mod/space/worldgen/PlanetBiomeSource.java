package com.projecthero.mod.space.worldgen;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * v0.17.7 space travel, phase 2: the biome source of the three surface dimensions ({@code "type": "projecthero:planet"}). It
 * maps each {@link PlanetTerrain.Variant} (named by its biome path, e.g. {@code "moon_maria"}) to a biome, reading the same masks
 * as the ground, so a biome always matches the terrain under it (Moon highlands / maria, Mars plains / canyon / polar, icy
 * plains / geyser fields).
 *
 * <pre>
 *   "biome_source": { "type": "projecthero:planet", "biomes": { "moon": "projecthero:moon", "moon_maria": "projecthero:moon_maria" } }
 * </pre>
 * The terrain needs the world seed, which only the chunk generator knows: {@link PlanetChunkGenerator} binds its terrain here
 * before anything asks for a biome. Unbound (never in practice), it answers the first biome.
 */
public final class PlanetBiomeSource extends BiomeSource {
	public static final MapCodec<PlanetBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Biome.CODEC).fieldOf("biomes").forGetter(s -> s.biomes)).apply(i, PlanetBiomeSource::new));

	private final Map<String, Holder<Biome>> biomes;
	private final Holder<Biome> fallback;
	private volatile PlanetTerrain terrain;

	public PlanetBiomeSource(Map<String, Holder<Biome>> biomes) {
		this.biomes = Map.copyOf(biomes);
		this.fallback = biomes.values().iterator().next();
	}

	/** Called by the chunk generator once it knows the seed. */
	public void bind(PlanetTerrain terrain) {
		this.terrain = terrain;
	}

	public boolean bound() {
		return terrain != null;
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return List.copyOf(biomes.values()).stream();
	}

	@Override
	public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
		PlanetTerrain t = terrain;
		if (t == null) {
			return fallback;
		}
		Holder<Biome> b = biomes.get(t.variant(QuartPos.toBlock(qx) + 2, QuartPos.toBlock(qz) + 2).biome);
		return b == null ? fallback : b;
	}

	@Override
	public void addDebugInfo(List<String> lines, BlockPos pos, Climate.Sampler sampler) {
		PlanetTerrain t = terrain;
		if (t != null) {
			lines.add("Planet variant: " + t.variant(pos.getX(), pos.getZ()));
		}
	}
}
