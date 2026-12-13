package com.projecthero.mod.space.viltrum;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * v0.18.7 Planet Viltrum's chunk generator ({@code "type": "projecthero:viltrum"}). The ground is {@link ViltrumTerrain}; on top of it
 * this writes the basalt hoodoos, dead bushes and crimson roots, the landing yard's ring, the cities ({@link ViltrumCityBuilder}) and the
 * Imperial Arena ({@link ViltrumArenaBuilder}). {@code /locate structure projecthero:imperial_arena} is answered here.
 */
public final class ViltrumChunkGenerator extends ChunkGenerator {
	public static final MapCodec<ViltrumChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, ViltrumChunkGenerator::new));

	private volatile ViltrumTerrain terrain;

	public ViltrumChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	public static long terrainSeed(RandomState rs) {
		return rs.getOrCreateRandomFactory(ProjectHeroMod.id("space_terrain_viltrum")).at(0, 0, 0).nextLong();
	}

	public ViltrumTerrain terrain(RandomState rs) {
		ViltrumTerrain t = terrain;
		if (t == null) {
			t = new ViltrumTerrain(terrainSeed(rs));
			terrain = t;
		}
		return t;
	}

	/** The terrain of a live Viltrum level, or null when it isn't one. */
	public static ViltrumTerrain of(ServerLevel level) {
		return level.getChunkSource().getGenerator() instanceof ViltrumChunkGenerator g ? g.terrain(level.getChunkSource().randomState()) : null;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState rs, StructureManager structures, ChunkAccess chunk) {
		ViltrumTerrain t = terrain(rs);
		int minY = chunk.getMinBuildHeight(), maxY = chunk.getMaxBuildHeight() - 1;
		ChunkPos cp = chunk.getPos();
		int x0 = cp.getMinBlockX(), z0 = cp.getMinBlockZ(), x1 = cp.getMaxBlockX(), z1 = cp.getMaxBlockZ();
		Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = x0 + lx, z = z0 + lz;
				ViltrumTerrain.Column c = t.column(x, z);
				int top = Math.min(maxY, c.top);
				for (int y = minY; y <= top; y++) {
					put(chunk, ocean, surface, lx, y, lz, t.blockAt(x, y, z, c, minY));
				}
				// small things on the ground
				double r = t.hash(x, z, 71);
				if (c.kind == 0 && !c.road && top < maxY) {
					BlockState topState = t.blockAt(x, top, z, c, minY);
					if (topState.is(Blocks.CRIMSON_NYLIUM) && r < 0.12) {
						put(chunk, ocean, surface, lx, top + 1, lz, r < 0.03 ? Blocks.CRIMSON_FUNGUS.defaultBlockState() : Blocks.CRIMSON_ROOTS.defaultBlockState());
					} else if (topState.is(Blocks.RED_SAND) && r < 0.004) {
						put(chunk, ocean, surface, lx, top + 1, lz, Blocks.DEAD_BUSH.defaultBlockState());
					}
				}
				if (c.kind == 2 && !c.road) {
					// the landing yard: a paved ring and cross to aim for
					double d = Math.hypot(x - ViltrumPlan.YARD_X, z - ViltrumPlan.YARD_Z);
					if (d >= 22 && d < 24.5 || d < 24 && (Math.abs(x - ViltrumPlan.YARD_X) <= 0 || Math.abs(z - ViltrumPlan.YARD_Z) <= 0)) {
						put(chunk, ocean, surface, lx, top, lz, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
					} else if (d < 3) {
						put(chunk, ocean, surface, lx, top, lz, Blocks.GILDED_BLACKSTONE.defaultBlockState());
					}
				}
			}
		}
		// basalt hoodoos
		int hc = ViltrumTerrain.HOODOO_CELL;
		for (long i = Math.floorDiv(x0 - 3, hc); i <= Math.floorDiv(x1 + 3, hc); i++) {
			for (long j = Math.floorDiv(z0 - 3, hc); j <= Math.floorDiv(z1 + 3, hc); j++) {
				int[] h = t.hoodoo(i, j);
				if (h == null) {
					continue;
				}
				for (int x = h[0] - h[3]; x <= h[0] + h[3]; x++) {
					for (int z = h[1] - h[3]; z <= h[1] + h[3]; z++) {
						if (x < x0 || x > x1 || z < z0 || z > z1) {
							continue;
						}
						int tall = h[2] - (x != h[0] || z != h[1] ? 2 + (int) (t.hash(x, z, 66) * 3) : 0);
						for (int k = 1; k <= tall; k++) {
							put(chunk, ocean, surface, x - x0, h[4] + k, z - z0, k > tall - 2 && x == h[0] && z == h[1] ? Blocks.BLACKSTONE.defaultBlockState()
									: k % 4 == 0 ? Blocks.RED_TERRACOTTA.defaultBlockState() : Blocks.BASALT.defaultBlockState());
						}
					}
				}
			}
		}
		// the cities and the arena
		ViltrumDraw draw = new ViltrumDraw(x0, z0, x1, z1, minY, maxY, (x, y, z, s) -> put(chunk, ocean, surface, x - x0, y, z - z0, s),
				(x, y, z, s, table, seed) -> {
					CompoundTag be = new CompoundTag();
					be.putString("id", table == null ? "DUMMY" : BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
					be.putInt("x", x);
					be.putInt("y", y);
					be.putInt("z", z);
					if (table != null) {
						be.putString("LootTable", table);
						be.putLong("LootTableSeed", seed);
					}
					chunk.setBlockEntityNbt(be);
				});
		for (ViltrumTerrain.City city : t.citiesNear((x0 + x1) / 2, (z0 + z1) / 2, ViltrumCityBuilder.WALL_OUT + 40)) {
			ViltrumCityBuilder.build(draw, city);
		}
		ViltrumArenaBuilder.build(draw);
		return CompletableFuture.completedFuture(chunk);
	}

	private static void put(ChunkAccess chunk, Heightmap ocean, Heightmap surface, int lx, int y, int lz, BlockState s) {
		if (y < chunk.getMinBuildHeight() || y >= chunk.getMaxBuildHeight()) {
			return;
		}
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
		// Viltrum's mobs come from ViltrumSpawns (a tick spawner)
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
		return Math.min(level.getMaxBuildHeight(), terrain(rs).column(x, z).top + 1);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState rs) {
		ViltrumTerrain t = terrain(rs);
		int minY = level.getMinBuildHeight();
		ViltrumTerrain.Column c = t.column(x, z);
		BlockState[] states = new BlockState[level.getHeight()];
		for (int i = 0; i < states.length; i++) {
			int y = minY + i;
			states[i] = y <= c.top ? t.blockAt(x, y, z, c, minY) : Blocks.AIR.defaultBlockState();
		}
		return new NoiseColumn(minY, states);
	}

	/** The arena has one fixed spot, so finding it ({@code /locate}, the Locator) is answered here. */
	@Override
	public Pair<BlockPos, Holder<Structure>> findNearestMapStructure(ServerLevel level, HolderSet<Structure> wanted, BlockPos from, int radius,
			boolean skipKnown) {
		for (Holder<Structure> h : wanted) {
			if (h.value() instanceof ImperialArenaStructure) {
				return Pair.of(ViltrumArena.CENTRE, h);
			}
		}
		return super.findNearestMapStructure(level, wanted, from, radius, skipKnown);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState rs, BlockPos pos) {
		lines.add("Project Hero planet: viltrum (surface " + terrain(rs).surfaceHeight(pos.getX(), pos.getZ()) + ")");
	}
}
