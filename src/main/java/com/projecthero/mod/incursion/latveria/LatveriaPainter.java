package com.projecthero.mod.incursion.latveria;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/** v0.18.11: writes one chunk of Latveria over the land the generator made. Runs on the world generation's threads. */
public final class LatveriaPainter {
	private LatveriaPainter() {
	}

	/** True: the chunk is Latveria's and nothing else may grow in it. */
	public static boolean paint(WorldGenLevel level, ChunkAccess chunk, LatveriaSite.Place place) {
		ChunkPos cp = chunk.getPos();
		int cu = cp.x - (place.x() >> 4), cv = cp.z - (place.z() >> 4);
		if (cu < 0 || cv < 0 || cu >= LatveriaPlan.CHUNKS || cv >= LatveriaPlan.CHUNKS) {
			return false;
		}
		LatveriaPlan plan = LatveriaPlan.get();
		int least = plan.leastBlend(cu, cv);
		if (least == 255) {
			return false;
		}
		int[] ground = new int[256], old = new int[256];
		int low = 319, high = plan.highest(cu, cv);
		for (int i = 0; i < 256; i++) {
			int u = (cu << 4) + (i & 15), v = (cv << 4) + (i >> 4), b = plan.blend(u, v), h = plan.height(u, v);
			old[i] = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, i & 15, i >> 4);
			ground[i] = b == 0 ? h : (int) Math.round(h + (old[i] - h) * (b / 255.0));
			low = Math.min(low, plan.guarded(u, v) ? LatveriaPlan.LOWEST : Math.min(ground[i] - 10, old[i] + 1));
			high = Math.max(high, Math.max(ground[i], chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, i & 15, i >> 4) + 1));
		}
		low = Math.max(low, level.getMinBuildHeight() + 6);
		high = Math.min(high, level.getMaxBuildHeight() - 1);
		BlockState[] cells = new BlockState[high - low + 1 << 8];
		for (int i = 0; i < 256; i++) {
			int u = (cu << 4) + (i & 15), v = (cv << 4) + (i >> 4), b = plan.blend(u, v), g = ground[i];
			if (b == 255) {
				continue;
			}
			boolean ours = b < 255 * LatveriaPlan.hash(u, 91, v);
			BlockState was = b == 0 ? null : chunk.getBlockState(new BlockPos(i & 15, old[i], i >> 4));
			int from = plan.guarded(u, v) ? LatveriaPlan.LOWEST : Math.min(g - 10, old[i] + 1);
			for (int y = Math.max(low, from); y <= high; y++) {
				BlockState s;
				if (y > g) {
					s = b > 0 && y < 63 ? null : LatveriaPlan.AIR; // the old land's water stays
				} else if (y == g && b > 0 && !ours && was.isSolid()) {
					s = was;
				} else {
					s = plan.ground(u, y, v, g);
				}
				cells[y - low << 8 | i] = s;
			}
		}
		plan.fill(cu, cv, low, cells);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int k = 0; k < cells.length; k++) {
			BlockState s = cells[k];
			if (s == null) {
				continue;
			}
			p.set(cp.getMinBlockX() + (k & 15), low + (k >> 8), cp.getMinBlockZ() + (k >> 4 & 15));
			BlockState was = chunk.getBlockState(p);
			if (was == s) {
				continue;
			}
			if (s.hasBlockEntity() || was.hasBlockEntity() || PoiTypes.hasPoi(s) || PoiTypes.hasPoi(was)) {
				level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			} else {
				chunk.setBlockState(p, s, false);
			}
		}
		biome(level, chunk, plan, cu, cv);
		people(level, cp, plan, cu, cv);
		return least < LatveriaPlan.OURS;
	}

	private static void biome(WorldGenLevel level, ChunkAccess chunk, LatveriaPlan plan, int cu, int cv) {
		Holder<Biome> ours = level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(Latveria.BIOME).orElse(null);
		if (ours == null) {
			return;
		}
		chunk.fillBiomesFromNoise((x, y, z, sampler) -> plan.blend((cu << 4) + ((x & 3) << 2) + 2, (cv << 4) + ((z & 3) << 2) + 2) < LatveriaPlan.OURS ? ours
				: chunk.getNoiseBiome(x, y, z), level.getLevel().getChunkSource().randomState().sampler());
	}

	/** Somebody lives in every other house. */
	private static void people(WorldGenLevel level, ChunkPos cp, LatveriaPlan plan, int cu, int cv) {
		for (int i = 0; i < plan.homes.length; i += 2) {
			int[] h = plan.homes[i];
			if (h[0] >> 4 != cu || h[2] >> 4 != cv) {
				continue;
			}
			Villager e = EntityType.VILLAGER.create(level.getLevel());
			if (e != null) {
				e.moveTo(cp.getMinBlockX() + (h[0] & 15) + 0.5, h[1], cp.getMinBlockZ() + (h[2] & 15) + 0.5, 0, 0);
				e.finalizeSpawn(level, level.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.STRUCTURE, null);
				e.setVillagerData(e.getVillagerData().setType(VillagerType.SNOW));
				e.setPersistenceRequired();
				level.addFreshEntityWithPassengers(e);
			}
		}
	}

	/** Is this what the plan calls the same: snow that fell, a door that stands open, a lamp that went out? */
	static boolean same(BlockState want, BlockState is) {
		return want.getBlock() == is.getBlock() || want.isAir() && (is.isAir() || is.is(Blocks.SNOW)) || want.is(Blocks.PACKED_MUD) && is.is(Blocks.MUD);
	}
}
