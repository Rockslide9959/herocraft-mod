package com.projecthero.mod.city.big;

import com.projecthero.mod.city.cars.CarKind;
import com.projecthero.mod.city.cars.CityCars;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Puts a painted chunk into the world: while it generates, or into a finished chunk for {@code /place}. */
final class CityWriter {
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private CityWriter() {
	}

	static void write(ChunkCanvas c, WorldGenLevel level) {
		ChunkAccess chunk = level.getChunk(c.chunkX, c.chunkZ);
		boolean generating = chunk instanceof ProtoChunk;
		int top = Integer.MIN_VALUE;
		int[] ceiling = new int[256];
		for (int i = 0; i < 256; i++) {
			// (one higher than the ground: plants)
			ceiling[i] = c.clearAbove[i] == Integer.MAX_VALUE ? Integer.MIN_VALUE
					: chunk.getHeight(generating ? Heightmap.Types.WORLD_SURFACE_WG : Heightmap.Types.WORLD_SURFACE, i & 15, i >> 4) + 1;
			top = Math.max(top, ceiling[i]);
		}
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int x0 = c.chunkX << 4;
		int z0 = c.chunkZ << 4;
		int minY = Math.max(c.minY, level.getMinBuildHeight());
		int maxY = Math.min(Math.max(c.minY + c.height - 1, top), level.getMaxBuildHeight() - 1);
		for (int y = minY; y <= maxY; y++) {
			int row = y - c.minY;
			for (int i = 0; i < 256; i++) {
				BlockState s = row < c.height ? c.cells[(row << 8) | i] : null;
				if (s == null) {
					if (y <= c.clearAbove[i] || y > ceiling[i]) {
						continue;
					}
					s = AIR;
				}
				p.set(x0 + (i & 15), y, z0 + (i >> 4));
				BlockState was = chunk.getBlockState(p);
				if (was == s) {
					continue;
				}
				if (generating && !s.hasBlockEntity() && !was.hasBlockEntity() && s.getFluidState().isEmpty() && !PoiTypes.hasPoi(s) && !PoiTypes.hasPoi(was)) {
					chunk.setBlockState(p, s, false);
				} else {
					level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					CompoundTag t = c.data.isEmpty() ? null : c.data.get((row << 8) | i);
					if (t != null) {
						BlockEntity be = level.getBlockEntity(p);
						if (be != null) {
							be.loadWithComponents(t, level.registryAccess());
						}
					}
				}
			}
		}
		people(c, level);
	}

	/** On the villagers that come with the buildings, so that a later version can tell them from anybody a player brought. */
	static final String FOUNDER_TAG = "projecthero_city_founder";

	private static void people(ChunkCanvas c, WorldGenLevel level) {
		for (ChunkCanvas.Car a : c.cars) {
			if (a.x() >> 4 == c.chunkX && a.z() >> 4 == c.chunkZ) {
				long r = Rng.mix(a.x() * 31L + a.z() * 17L + a.y()) & Long.MAX_VALUE;
				level.addFreshEntity(CityCars.create(level.getLevel(), new BlockPos(a.x(), a.y(), a.z()), a.turn() * 90f,
						a.kind() != null ? a.kind() : CarKind.street((int) (r % 100)), (int) (r / 100 % 1000)));
			}
		}
		for (ChunkCanvas.WorldSpot s : c.spots) {
			if (s.mark() == Model.Mark.VILLAGER && Citizens.active()) {
				continue; // the people of the City come by themselves: see Citizens
			}
			Entity e = switch (s.mark()) {
				case VILLAGER -> EntityType.VILLAGER.create(level.getLevel());
				case IRON_GOLEM -> EntityType.IRON_GOLEM.create(level.getLevel());
				case CART -> EntityType.MINECART.create(level.getLevel());
				case BOAT -> EntityType.BOAT.create(level.getLevel());
				default -> null;
			};
			if (e == null) {
				continue;
			}
			e.moveTo(s.x() + 0.5, s.y(), s.z() + 0.5, (Rng.mix(s.x() * 13L + s.z()) & 3) * 90f, 0);
			if (e instanceof Villager v) {
				v.finalizeSpawn(level, level.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.STRUCTURE, null);
				v.setVillagerData(v.getVillagerData().setType(VillagerType.byBiome(level.getBiome(e.blockPosition()))));
				if (s.lot() >= 0 && CityPlan.benches(c.plan.lots.get(s.lot())) > 0) {
					// the City has its builders from the start; without the point of experience the job would be lost before the bench is found
					v.setVillagerData(v.getVillagerData().setProfession(com.projecthero.mod.city.CityBlocks.REPAIR_WORKER));
					v.setVillagerXp(1);
				}
				v.addTag(FOUNDER_TAG);
				v.setPersistenceRequired();
			} else if (e instanceof IronGolem g) {
				g.finalizeSpawn(level, level.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.STRUCTURE, null);
				g.setPersistenceRequired();
			}
			level.addFreshEntityWithPassengers(e);
		}
	}
}
