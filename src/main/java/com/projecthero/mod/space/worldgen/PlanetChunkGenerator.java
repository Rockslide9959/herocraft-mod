package com.projecthero.mod.space.worldgen;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.structure.SpacePads;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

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
			if (biomeSource instanceof PlanetBiomeSource pbs) {
				pbs.bind(t);
			}
		}
		return t;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/** The terrain for this world's seed, and the biome source bound to it, before structures look for a spot. */
	@Override
	public void createStructures(RegistryAccess access, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk,
			StructureTemplateManager templates) {
		terrain(state.randomState());
		super.createStructures(access, state, structures, chunk, templates);
	}

	@Override
	public CompletableFuture<ChunkAccess> createBiomes(RandomState rs, Blender blender, StructureManager structures, ChunkAccess chunk) {
		terrain(rs);
		return super.createBiomes(rs, blender, structures, chunk);
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState rs, StructureManager structures, ChunkAccess chunk) {
		PlanetTerrain t = terrain(rs);
		int minY = chunk.getMinBuildHeight();
		int maxY = chunk.getMaxBuildHeight() - 1;
		ChunkPos cp = chunk.getPos();
		List<SpacePads.Pad> pads = SpacePads.near(structures, cp);
		Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockState[] col = new BlockState[maxY - minY + 1];
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = cp.getMinBlockX() + lx, z = cp.getMinBlockZ() + lz;
				PlanetTerrain.Column c = t.column(x, z);
				if (!pads.isEmpty() && SpacePads.touches(pads, x, z, 0)) {
					c.height = SpacePads.apply(pads, x, z, c.height);
					c.spire = 0;
					c.vent = false;
				}
				int top = Math.min(maxY, c.top());
				java.util.Arrays.fill(col, null);
				t.fillColumn(x, z, c, minY, top, col);
				if (c.vent && top > minY) {
					col[top - minY] = SpaceBlocks.CRYO_GEYSER.defaultBlockState();
					CompoundTag be = new CompoundTag();
					be.putString("id", "DUMMY");
					be.putInt("x", x);
					be.putInt("y", top);
					be.putInt("z", z);
					chunk.setBlockEntityNbt(be);
				}
				for (int y = minY; y <= top; y++) {
					BlockState s = col[y - minY];
					if (s == null || s.isAir()) {
						continue;
					}
					put(chunk, ocean, surface, lx, y, lz, s);
				}
			}
		}
		int x0 = cp.getMinBlockX(), z0 = cp.getMinBlockZ(), x1 = cp.getMaxBlockX(), z1 = cp.getMaxBlockZ();
		t.boulders(x0, x1, z0, z1, b -> {
			if (!pads.isEmpty() && SpacePads.touches(pads, b.x(), b.z(), 3)) {
				return;
			}
			int px = (int) Math.ceil(b.rx()) + 1, py = (int) Math.ceil(b.ry()) + 1, pz = (int) Math.ceil(b.rz()) + 1;
			for (int x = Math.max(x0, (int) Math.floor(b.x()) - px); x <= Math.min(x1, (int) Math.floor(b.x()) + px); x++) {
				for (int z = Math.max(z0, (int) Math.floor(b.z()) - pz); z <= Math.min(z1, (int) Math.floor(b.z()) + pz); z++) {
					for (int y = Math.max(minY, (int) Math.floor(b.y()) - py); y <= Math.min(maxY, (int) Math.floor(b.y()) + py); y++) {
						if (b.contains(t, x, y, z)) {
							put(chunk, ocean, surface, x - x0, y, z - z0, b.block());
						}
					}
				}
			}
		});
		return CompletableFuture.completedFuture(chunk);
	}

	private static void put(ChunkAccess chunk, Heightmap ocean, Heightmap surface, int lx, int y, int lz, BlockState s) {
		LevelChunkSection sec = chunk.getSection(chunk.getSectionIndex(y));
		sec.setBlockState(lx, y & 15, lz, s, false);
		ocean.update(lx, y, lz, s);
		surface.update(lx, y, lz, s);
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
		PlanetTerrain.Column c = t.column(x, z);
		int top = Math.min(level.getMaxBuildHeight() - 1, c.top());
		BlockState[] states = new BlockState[level.getHeight()];
		t.fillColumn(x, z, c, minY, top, states);
		for (int i = 0; i < states.length; i++) {
			if (states[i] == null) {
				states[i] = Blocks.AIR.defaultBlockState();
			}
		}
		return new NoiseColumn(minY, states);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState rs, BlockPos pos) {
		lines.add("Project Hero planet: " + planet.id + " (surface " + terrain(rs).surfaceHeight(pos.getX(), pos.getZ()) + ")");
	}
}
