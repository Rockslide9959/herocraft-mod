package com.projecthero.mod.incursion.other;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/** v0.18.11: the chunks of {@code projecthero:other_earth}, from {@link OtherPainter}. */
public final class OtherGenerator extends ChunkGenerator {
	public static final MapCodec<OtherGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, OtherGenerator::new));

	public OtherGenerator(BiomeSource biomes) {
		super(biomes);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState rs, StructureManager structures, ChunkAccess chunk) {
		return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("other_earth_chunk", () -> {
			OtherPainter p = OtherPainter.paint(chunk.getPos().x, chunk.getPos().z);
			Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG), surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
			for (int si = 0; si < chunk.getSectionsCount(); si++) {
				LevelChunkSection sec = chunk.getSection(si);
				int y0 = chunk.getMinBuildHeight() + si * 16;
				sec.acquire();
				try {
					for (int y = Math.max(OtherPainter.MIN_Y, y0); y < y0 + 16 && y < OtherPainter.MIN_Y + OtherPainter.HEIGHT; y++) {
						for (int i = 0; i < 256; i++) {
							BlockState s = p.cells[y - OtherPainter.MIN_Y << 8 | i];
							if (s == null || s.isAir()) {
								continue;
							}
							int lx = i & 15, lz = i >> 4;
							sec.setBlockState(lx, y - y0, lz, s, false);
							ocean.update(lx, y, lz, s);
							surface.update(lx, y, lz, s);
							if (s.hasBlockEntity() && chunk instanceof ProtoChunk proto) {
								CompoundTag tag = new CompoundTag();
								tag.putInt("x", chunk.getPos().getMinBlockX() + lx);
								tag.putInt("y", y);
								tag.putInt("z", chunk.getPos().getMinBlockZ() + lz);
								tag.putString("id", "DUMMY");
								proto.setBlockEntityNbt(tag);
							}
						}
					}
				} finally {
					sec.release();
				}
			}
			return chunk;
		}), Util.backgroundExecutor());
	}

	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
	}

	@Override
	public void applyCarvers(WorldGenRegion region, long seed, RandomState rs, BiomeManager biomes, StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
	}

	@Override
	public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState rs, ChunkAccess chunk) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getGenDepth() {
		return OtherPainter.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return OtherPlan.SEA;
	}

	@Override
	public int getMinY() {
		return OtherPainter.MIN_Y;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState rs) {
		return (int) OtherPlan.height(x - OtherPlan.numberAt(x) * OtherPlan.SPACING, z) + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState rs) {
		return new NoiseColumn(level.getMinBuildHeight(), new BlockState[0]);
	}

	@Override
	public void addDebugScreenInfo(List<String> info, RandomState rs, BlockPos pos) {
	}
}
