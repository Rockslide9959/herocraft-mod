package com.projecthero.mod.space.worldgen;

import java.util.List;
import java.util.concurrent.CompletableFuture;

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
 * v0.17.7 space travel: the chunk generator of {@code projecthero:space} ({@code "type": "projecthero:space"}). Empty void except
 * the asteroid belt and the ringed giant's ring band ({@link SpaceRocks}); most chunks return at once.
 */
public final class SpaceChunkGenerator extends ChunkGenerator {
	public static final MapCodec<SpaceChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, SpaceChunkGenerator::new));

	private volatile SpaceRocks rocks;

	public SpaceChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	public SpaceRocks rocks(RandomState rs) {
		SpaceRocks r = rocks;
		if (r == null) {
			r = new SpaceRocks(rs.getOrCreateRandomFactory(ProjectHeroMod.id("space_rocks")).at(0, 0, 0).nextLong());
			rocks = r;
		}
		return r;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState rs, StructureManager structures, ChunkAccess chunk) {
		SpaceRocks r = rocks(rs);
		ChunkPos cp = chunk.getPos();
		int x0 = cp.getMinBlockX(), x1 = cp.getMaxBlockX(), z0 = cp.getMinBlockZ(), z1 = cp.getMaxBlockZ();
		int minY = chunk.getMinBuildHeight(), maxY = chunk.getMaxBuildHeight() - 1;
		Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		r.asteroidsNear(x0, x1, z0, z1, a -> {
			int pad = (int) Math.ceil(a.r() * 1.4);
			for (int x = Math.max(x0, (int) Math.floor(a.x() - pad)); x <= Math.min(x1, (int) Math.ceil(a.x() + pad)); x++) {
				for (int z = Math.max(z0, (int) Math.floor(a.z() - pad)); z <= Math.min(z1, (int) Math.ceil(a.z() + pad)); z++) {
					for (int y = Math.max(minY, (int) Math.floor(a.y() - pad)); y <= Math.min(maxY, (int) Math.ceil(a.y() + pad)); y++) {
						BlockState s = r.asteroidBlock(a, x, y, z);
						if (s != null) {
							put(chunk, ocean, surface, x - x0, y, z - z0, s);
						}
					}
				}
			}
		});
		r.ringChunksNear(x0, x1, z0, z1, c -> {
			int pad = (int) Math.ceil(c.r()) + 1;
			for (int x = Math.max(x0, (int) Math.floor(c.x() - pad)); x <= Math.min(x1, (int) Math.ceil(c.x() + pad)); x++) {
				for (int z = Math.max(z0, (int) Math.floor(c.z() - pad)); z <= Math.min(z1, (int) Math.ceil(c.z() + pad)); z++) {
					for (int y = (int) Math.floor(c.y() - pad); y <= (int) Math.ceil(c.y() + pad); y++) {
						if (y >= minY && y <= maxY && SpaceRocks.inRingChunk(c, x, y, z)) {
							put(chunk, ocean, surface, x - x0, y, z - z0, c.block());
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
	}

	@Override
	public int getGenDepth() {
		return 1024;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState rs) {
		return level.getMinBuildHeight();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState rs) {
		BlockState[] states = new BlockState[level.getHeight()];
		java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
		return new NoiseColumn(level.getMinBuildHeight(), states);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState rs, BlockPos pos) {
		lines.add("Project Hero space");
	}
}
