package com.projecthero.mod.space.worldgen;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * v0.17.7 space travel: the chunk generator of the three surface dimensions ({@code "type": "projecthero:planet"}, with
 * {@code "planet": "moon" | "mars" | "icy_moon"}). The shape and the blocks come from {@link PlanetTerrain}; this class only
 * writes them into chunks.
 *
 * <p>Phase 2 hooks: structures and features come from the biome JSONs and structure sets as usual (vanilla's
 * {@code ChunkGenerator.applyBiomeDecoration} / {@code createStructures} run on top of this generator unchanged), so a
 * structure is added with a {@code worldgen/structure} + {@code structure_set} whose biome tag lists the planet's biome, and a
 * feature (boulders, geysers, crystal clusters) with a placed feature in the biome's {@code features} list.
 */
public final class PlanetChunkGenerator extends ChunkGenerator {
	public static final MapCodec<PlanetChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource),
			Codec.STRING.fieldOf("planet").forGetter(g -> g.planet.id)).apply(i, (b, p) -> new PlanetChunkGenerator(b, PlanetTerrain.Planet.byId(p))));

	private final PlanetTerrain.Planet planet;
	private volatile PlanetTerrain terrain;

	public PlanetChunkGenerator(BiomeSource biomeSource, PlanetTerrain.Planet planet) {
		super(biomeSource);
		this.planet = planet;
	}

	public PlanetTerrain.Planet planet() {
		return planet;
	}

	/** The terrain for this world's seed (made once; the seed comes from the world's random state). */
	public PlanetTerrain terrain(RandomState rs) {
		PlanetTerrain t = terrain;
		if (t == null) {
			long seed = rs.getOrCreateRandomFactory(ProjectHeroMod.id("space_terrain_" + planet.id)).at(0, 0, 0).nextLong();
			t = new PlanetTerrain(planet, seed);
			terrain = t;
		}
		return t;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState rs, StructureManager structures, ChunkAccess chunk) {
		PlanetTerrain t = terrain(rs);
		int minY = chunk.getMinBuildHeight();
		int maxY = chunk.getMaxBuildHeight() - 1;
		ChunkPos cp = chunk.getPos();
		Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = cp.getMinBlockX() + lx, z = cp.getMinBlockZ() + lz;
				int top = Math.min(maxY, t.surfaceHeight(x, z));
				for (int y = minY; y <= top; y++) {
					BlockState s = t.blockAt(x, y, z, top, minY);
					LevelChunkSection sec = chunk.getSection(chunk.getSectionIndex(y));
					sec.setBlockState(lx, y & 15, lz, s, false);
					ocean.update(lx, y, lz, s);
					surface.update(lx, y, lz, s);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void applyCarvers(WorldGenRegion region, long seed, RandomState rs, BiomeManager biomes, StructureManager structures, ChunkAccess chunk,
			GenerationStep.Carving step) {
	}

	@Override
	public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState rs, ChunkAccess chunk) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
		// phase 3: per-dimension spawns go through SpaceSpawnRules (a tick spawner), not chunk generation
	}

	@Override
	public int getGenDepth() {
		return 384;
	}

	@Override
	public int getSeaLevel() {
		return -64;
	}

	@Override
	public int getMinY() {
		return -64;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState rs) {
		return Math.min(level.getMaxBuildHeight(), terrain(rs).surfaceHeight(x, z) + 1);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState rs) {
		PlanetTerrain t = terrain(rs);
		int minY = level.getMinBuildHeight();
		int top = Math.min(level.getMaxBuildHeight() - 1, t.surfaceHeight(x, z));
		BlockState[] states = new BlockState[level.getHeight()];
		for (int i = 0; i < states.length; i++) {
			int y = minY + i;
			states[i] = y <= top ? t.blockAt(x, y, z, top, minY) : Blocks.AIR.defaultBlockState();
		}
		return new NoiseColumn(minY, states);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState rs, BlockPos pos) {
		lines.add("Project Hero planet: " + planet.id + " (surface " + terrain(rs).surfaceHeight(pos.getX(), pos.getZ()) + ")");
	}
}
