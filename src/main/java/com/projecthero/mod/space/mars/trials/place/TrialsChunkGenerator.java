package com.projecthero.mod.space.mars.trials.place;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;

import net.minecraft.Util;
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
 * v0.18.2 Trials of Ares: the chunks of {@code projecthero:trials} ({@code "type": "projecthero:trials"}). Every slot is the same
 * arena and prison ({@link ArenaShape}, {@link TrialsDetail}); the chunks are never saved ({@code TrialsChunkSaveMixin}), so a slot is
 * always as new.
 */
public final class TrialsChunkGenerator extends ChunkGenerator {
	public static final MapCodec<TrialsChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, TrialsChunkGenerator::new));

	public TrialsChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState rs, StructureManager structures, ChunkAccess chunk) {
		ChunkPos cp = chunk.getPos();
		int slot = TrialsPlan.slotOf(cp.getMiddleBlockX());
		int ox = cp.getMinBlockX() - TrialsPlan.originX(slot), oz = cp.getMinBlockZ();
		double near = Math.hypot(Math.max(0, Math.max(ox, -ox - 15)), Math.max(0, Math.max(oz, -oz - 15)));
		if (near > TrialsPlan.ROCK_R || slot < 0 || slot >= TrialsPlan.MAX_SLOTS) {
			return CompletableFuture.completedFuture(chunk);
		}
		return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("trials_chunk", () -> {
			fill(chunk, ox, oz);
			return chunk;
		}), Util.backgroundExecutor());
	}

	private static void fill(ChunkAccess chunk, int ox, int oz) {
		Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		Long2ObjectMap<BlockState> detail = TrialsDetail.chunk(ox >> 4, oz >> 4);
		ArenaShape.Col[] cols = new ArenaShape.Col[256];
		for (int i = 0; i < 256; i++) {
			cols[i] = ArenaShape.col(ox + (i & 15), oz + (i >> 4));
		}
		for (int si = 0; si < chunk.getSectionsCount(); si++) {
			LevelChunkSection sec = chunk.getSection(si);
			int y0 = chunk.getMinBuildHeight() + si * 16;
			sec.acquire();
			try {
				for (int dy = 0; dy < 16; dy++) {
					int y = y0 + dy;
					for (int i = 0; i < 256; i++) {
						int lx = i & 15, lz = i >> 4;
						BlockState s = detail == null ? null : detail.get(BlockPos.asLong(ox + lx, y, oz + lz));
						if (s == null) {
							s = ArenaShape.at(cols[i], y);
						}
						if (!s.isAir()) {
							sec.setBlockState(lx, dy, lz, s, false);
							ocean.update(lx, y, lz, s);
							surface.update(lx, y, lz, s);
							if (s.hasBlockEntity() && chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto) {
								net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
								BlockPos p = new BlockPos(chunk.getPos().getMinBlockX() + lx, y, chunk.getPos().getMinBlockZ() + lz);
								tag.putInt("x", p.getX());
								tag.putInt("y", p.getY());
								tag.putInt("z", p.getZ());
								tag.putString("id", "DUMMY");
								proto.setBlockEntityNbt(tag);
							}
							if (s.getLightEmission() != 0 && chunk instanceof net.minecraft.world.level.chunk.ProtoChunk) {
								// the light engine finds it from the section itself
							}
						}
					}
				}
			} finally {
				sec.release();
			}
		}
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
		return 256;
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
		return TrialsPlan.FLOOR;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState rs) {
		BlockState[] states = new BlockState[level.getHeight()];
		java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
		return new NoiseColumn(level.getMinBuildHeight(), states);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState rs, BlockPos pos) {
		lines.add("Trials of Mars, slot " + TrialsPlan.slotOf(pos.getX()));
	}
}
