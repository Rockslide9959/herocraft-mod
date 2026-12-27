package com.projecthero.mod.incursion.battleworld;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.storage.loot.LootTable;

/** v0.18.11: the chunks of {@code projecthero:battleworld}, from {@link Lands} and {@link LandsPainter}; outside there is nothing at all. */
public final class BattleworldGenerator extends ChunkGenerator {
	public static final MapCodec<BattleworldGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, BattleworldGenerator::new));
	public static final ResourceKey<LootTable> RUIN = ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/battleworld_ruin"));

	public BattleworldGenerator(BiomeSource biomes) {
		super(biomes);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState rs, StructureManager structures, ChunkAccess chunk) {
		ChunkPos cp = chunk.getPos();
		int ox = cp.getMinBlockX() - Lands.originX(Lands.epoch(cp.getMiddleBlockX())), oz = cp.getMinBlockZ();
		return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("battleworld_chunk", () -> {
			LandsPainter p = LandsPainter.paint(ox, oz);
			if (p != null) {
				fill(chunk, p);
			}
			return chunk;
		}), Util.backgroundExecutor());
	}

	private static void fill(ChunkAccess chunk, LandsPainter p) {
		Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG), surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		for (int si = 0; si < chunk.getSectionsCount(); si++) {
			LevelChunkSection sec = chunk.getSection(si);
			int y0 = chunk.getMinBuildHeight() + si * 16;
			sec.acquire();
			try {
				for (int y = Math.max(0, y0); y < y0 + 16 && y < LandsPainter.HEIGHT; y++) {
					for (int i = 0; i < 256; i++) {
						BlockState s = p.cells[y << 8 | i];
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
	}

	/** The chests of the ruins get their loot. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		for (BlockPos at : List.copyOf(chunk.getBlockEntitiesPos())) {
			if (chunk.getBlockState(at).is(Blocks.CHEST) && level.getBlockEntity(at) instanceof RandomizableContainerBlockEntity be) {
				be.setLootTable(RUIN, level.getRandom().nextLong());
			}
		}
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
		return LandsPainter.HEIGHT;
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
		return Lands.top(x - Lands.originX(Lands.epoch(x)), z) + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState rs) {
		BlockState[] states = new BlockState[level.getHeight()];
		int top = Lands.top(x - Lands.originX(Lands.epoch(x)), z);
		for (int i = 0; i < states.length; i++) {
			states[i] = (i <= top ? Blocks.STONE : Blocks.AIR).defaultBlockState();
		}
		return new NoiseColumn(level.getMinBuildHeight(), states);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState rs, BlockPos pos) {
		Lands.Column c = Lands.column(pos.getX() - Lands.originX(Lands.epoch(pos.getX())), pos.getZ());
		lines.add("Battleworld " + Lands.epoch(pos.getX()) + ", land " + c.land());
	}
}
