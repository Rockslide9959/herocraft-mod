package com.projecthero.mod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** v0.18.11 City v2 part 5: a player with a builder's trowel does what the City's builders do, from the same list of damage. */
public final class CityHandRepair {
	/** A damaged part of the City: a broken spot in it, and how many there are. */
	public record Damage(BlockPos pos, int left) {
	}

	private CityHandRepair() {
	}

	/** The nearest loaded part of the City with at least {@code least} broken blocks, or null. */
	public static Damage nearest(ServerLevel level, CityArea city, BlockPos from, double within, int least) {
		if (!City.repairActive(level)) {
			return null;
		}
		Damage best = null;
		double most = within * within;
		for (CitySavedData.DamageArea a : CitySavedData.get(level).city(city.id()).areas.values()) {
			if (a.size() < least || a.layers.isEmpty()) {
				continue;
			}
			BlockPos p = BlockPos.of(a.layers.get(a.layers.firstIntKey()).iterator().nextLong());
			double d = Math.pow(p.getX() - from.getX(), 2) + Math.pow(p.getZ() - from.getZ(), 2);
			if (d < most && level.isLoaded(p)) {
				most = d;
				best = new Damage(p, a.size());
			}
		}
		return best;
	}

	/** Puts back up to {@code most} blocks within {@code reach} of a spot, in the builders' order: hole, street, house. How many. */
	public static int fix(ServerLevel level, CityArea city, BlockPos near, double reach, int most) {
		if (!City.repairActive(level)) {
			return 0;
		}
		CitySavedData data = CitySavedData.get(level);
		CitySavedData.CityRecord rec = data.city(city.id());
		int done = 0;
		java.util.Set<Long> no = new java.util.HashSet<>();
		while (done < most) {
			CitySavedData.DamageArea from = null;
			long best = 0;
			int layer = Integer.MAX_VALUE;
			double least = reach * reach;
			for (int cx = near.getX() - 8 >> 4; cx <= near.getX() + 8 >> 4; cx++) {
				for (int cz = near.getZ() - 8 >> 4; cz <= near.getZ() + 8 >> 4; cz++) {
					CitySavedData.DamageArea a = rec.areas.get(net.minecraft.world.level.ChunkPos.asLong(cx, cz));
					if (a == null) {
						continue;
					}
					for (var e : a.layers.int2ObjectEntrySet()) {
						if (e.getIntKey() > layer) {
							break;
						}
						for (long l : e.getValue()) {
							double d = BlockPos.of(l).distSqr(near);
							if (d <= reach * reach && (e.getIntKey() < layer || d < least) && !no.contains(l)) {
								from = a;
								best = l;
								layer = e.getIntKey();
								least = d;
							}
						}
					}
				}
			}
			if (from == null) {
				return done;
			}
			BlockPos p = BlockPos.of(best);
			no.add(best);
			BlockState s = CityRepair.validate(level, city, data, from, p);
			if (s != null && put(level, city, p, CityRepair.restored(s))) {
				done++;
			}
		}
		return done;
	}

	/** Puts one block back, unless somebody stands in the way. */
	public static boolean put(ServerLevel level, CityArea city, BlockPos p, BlockState s) {
		if (!s.getCollisionShape(level, p).isEmpty() && !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(p).deflate(0.05)).isEmpty()) {
			return false;
		}
		CityRepair.place(level, city, CitySavedData.get(level), p, s, null);
		return true;
	}

	/** The top of a street at this column: the block the City has there, if it is still in place. */
	public static BlockState street(ServerLevel level, CityArea city, BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (s.isAir() || !s.isCollisionShapeFullBlock(level, p) || !level.getBlockState(p.above()).isAir()) {
			return null;
		}
		CityLayout.Part part = city.layout().identify(level, p, s);
		return part != null && part.kind() == CityLayout.Kind.ROAD ? s : null;
	}
}
