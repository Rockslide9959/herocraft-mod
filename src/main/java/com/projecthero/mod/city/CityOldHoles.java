package com.projecthero.mod.city;

import java.util.ArrayDeque;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/**
 * v0.18.11 City v2: holes a City already had before it remembered its ground (older worlds). Each chunk is searched once.
 *
 * <p>Nothing recorded those holes, so they are worked out from what is still there, and only where that is certain:
 * <ul>
 * <li><b>Streets bent onto the land.</b> The street's columns are known, its height isn't. The height comes from the
 * street around the gap. A column whose ground now lies lower is a hole.</li>
 * <li><b>Under pavement and floors.</b> A missing block at street level with nothing below it: the ground under it goes
 * back too.</li>
 * <li><b>The grass beside them.</b> A pit that touches such a hole and is closed all around is part of the same crater.
 * A slope, a valley or a pond isn't closed, or holds water to its rim, and stays.</li>
 * </ul>
 * A column with anything built in it (a ladder, a torch, planks, a chest) is someone's cellar and stays. A dip in open
 * grass, away from streets and buildings, stays too: nothing says it wasn't always there.
 */
final class CityOldHoles {
	private static final int MAX_DEPTH = 24;
	private static final int LOOK_AROUND = 9;
	/** How far a crater may reach into the grass, and how many columns of it. */
	private static final int PIT_RADIUS = 14;
	private static final int PIT_COLUMNS = 500;

	private CityOldHoles() {
	}

	static boolean canSearch(ServerLevel level, ChunkPos cp) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (!level.hasChunk(cp.x + dx, cp.z + dz)) {
					return false;
				}
			}
		}
		return true;
	}

	static int search(ServerLevel level, CityArea city, TemplateCityLayout layout, ChunkPos cp, CitySavedData data, long now) {
		// column -> the height its surface should have
		Long2IntOpenHashMap holes = new Long2IntOpenHashMap();
		int queued = 0;
		Long2IntOpenHashMap heights = new Long2IntOpenHashMap(); // the street's columns looked up so far
		CitySavedData.DamageArea area = data.city(city.id()).areas.get(cp.toLong());
		if (area != null) {
			for (long p : area.layers.values().stream().flatMapToLong(s -> s.longStream()).toArray()) {
				int x = BlockPos.getX(p), y = BlockPos.getY(p), z = BlockPos.getZ(p);
				if (Math.abs(y - layout.streetLevel(x, z)) <= 2 && !area.contains(BlockPos.asLong(x, y - 1, z))
						&& CityDamageTracker.airish(level.getBlockState(new BlockPos(x, y - 1, z)))) {
					holes.put(ChunkPos.asLong(x, z), y - 1);
				}
			}
		}
		for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) {
			for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
				BlockState road = road(level, layout, x, z);
				if (road == null || roadY(level, road, x, z) != Integer.MIN_VALUE) {
					continue;
				}
				int y = heightAround(level, layout, heights, x, z);
				BlockPos at = new BlockPos(x, y, z);
				if (y == Integer.MIN_VALUE || floor(level, x, z) >= y || !empty(level, x, z, y)
						|| !data.addDamage(city.id(), at, now, CityLayout.Kind.ROAD, road)) {
					continue;
				}
				queued++;
				holes.put(ChunkPos.asLong(x, z), y - 1);
			}
		}
		if (holes.isEmpty()) {
			return queued;
		}
		addPit(level, city, layout, holes);
		for (Long2IntMap.Entry e : holes.long2IntEntrySet()) {
			int x = ChunkPos.getX(e.getLongKey()), z = ChunkPos.getZ(e.getLongKey());
			queued += fill(level, city, data, x, z, e.getIntValue(), now);
		}
		return queued;
	}

	private static BlockState road(ServerLevel level, TemplateCityLayout layout, int x, int z) {
		for (StructurePiece piece : layout.piecesOver(x, z)) {
			BlockState s = CityBlueprint.bentSurface(level, piece, x, z);
			if (s != null) {
				return s;
			}
		}
		return null;
	}

	/** The top solid block of a column (what one stands on), trees not counted. */
	private static int floor(ServerLevel level, int x, int z) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, z);
		if (level.getBlockState(p).is(BlockTags.LEAVES)) {
			BlockState s = level.getBlockState(p);
			while (p.getY() > level.getMinBuildHeight() && (s.is(BlockTags.LEAVES) || CityDamageTracker.airish(s) || s.canBeReplaced())) {
				s = level.getBlockState(p.move(0, -1, 0));
			}
		}
		return p.getY();
	}

	/** Where the street's surface is in this column, or MIN_VALUE if it is gone. Lamps stand on it, so it looks a bit down. */
	private static int roadY(ServerLevel level, BlockState road, int x, int z) {
		int top = floor(level, x, z);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int y = top; y > top - 8; y--) {
			BlockState s = level.getBlockState(p.set(x, y, z));
			if (s.is(road.getBlock())) {
				return y;
			}
		}
		return Integer.MIN_VALUE;
	}

	/** The street's height at a gap, from the street that is left around it (nearer counts for more), or MIN_VALUE. */
	private static int heightAround(ServerLevel level, TemplateCityLayout layout, Long2IntOpenHashMap heights, int x, int z) {
		double sum = 0, weight = 0;
		int found = 0;
		for (int dx = -LOOK_AROUND; dx <= LOOK_AROUND; dx++) {
			for (int dz = -LOOK_AROUND; dz <= LOOK_AROUND; dz++) {
				int px = x + dx, pz = z + dz;
				int y = heights.computeIfAbsent(ChunkPos.asLong(px, pz), k -> {
					BlockState road = road(level, layout, px, pz);
					return road == null ? Integer.MIN_VALUE : roadY(level, road, px, pz);
				});
				if (y != Integer.MIN_VALUE && (dx != 0 || dz != 0)) {
					double w = 1.0 / (dx * dx + dz * dz);
					sum += y * w;
					weight += w;
					found++;
				}
			}
		}
		return found < 4 ? Integer.MIN_VALUE : (int) Math.round(sum / weight);
	}

	/** True if nothing anyone built is in the column from its floor up to {@code top}. */
	private static boolean empty(ServerLevel level, int x, int z, int top) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int from = floor(level, x, z);
		for (int y = Math.min(from, top) + 1; y <= top; y++) {
			BlockState s = level.getBlockState(p.set(x, y, z));
			if (!CityDamageTracker.airish(s) && !s.canBeReplaced()) {
				return false;
			}
		}
		BlockState floor = level.getBlockState(p.set(x, from, z));
		return from >= top || CityDamageTracker.isGround(floor) || floor.is(Blocks.COBBLESTONE) || floor.is(Blocks.OBSIDIAN);
	}

	/** Adds the grass columns of a closed pit that touches {@code holes}. */
	private static void addPit(ServerLevel level, CityArea city, TemplateCityLayout layout, Long2IntOpenHashMap holes) {
		ArrayDeque<long[]> open = new ArrayDeque<>();
		Long2IntOpenHashMap pit = new Long2IntOpenHashMap();
		for (Long2IntMap.Entry e : holes.long2IntEntrySet()) {
			open.add(new long[] {e.getLongKey(), e.getIntValue(), 0});
		}
		while (!open.isEmpty()) {
			long[] c = open.poll();
			int cx = ChunkPos.getX(c[0]), cz = ChunkPos.getZ(c[0]);
			for (int side = 0; side < 4; side++) {
				int x = cx + (side == 0 ? 1 : side == 1 ? -1 : 0), z = cz + (side == 2 ? 1 : side == 3 ? -1 : 0);
				long key = ChunkPos.asLong(x, z);
				if (holes.containsKey(key) || pit.containsKey(key) || !level.hasChunk(x >> 4, z >> 4)) {
					continue;
				}
				int rim = (int) c[1];
				int floor = floor(level, x, z);
				if (floor >= rim || road(level, layout, x, z) != null || !city.reaches(x, z)) {
					continue; // the edge of the pit
				}
				BlockPos top = new BlockPos(x, rim, z);
				if (c[2] >= PIT_RADIUS || pit.size() >= PIT_COLUMNS || rim - floor > MAX_DEPTH || !empty(level, x, z, rim)
						|| level.getBlockState(top).getBlock() instanceof LiquidBlock || level.getBlockState(top.below()).getBlock() instanceof LiquidBlock) {
					return; // open land, a pond or someone's work: leave all of it
				}
				pit.put(key, rim);
				open.add(new long[] {key, rim, c[2] + 1});
			}
		}
		holes.putAll(pit);
	}

	/** Queues earth and stone from the floor of a column up to {@code top}. */
	private static int fill(ServerLevel level, CityArea city, CitySavedData data, int x, int z, int top, long now) {
		int n = 0;
		int floor = top;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		while (floor > top - MAX_DEPTH && CityDamageTracker.airish(level.getBlockState(p.set(x, floor, z)))) {
			floor--;
		}
		// a cave under the hole: put a thick lid on it instead of filling the cave
		int from = floor <= top - MAX_DEPTH ? top - 4 : floor + 1;
		boolean grass = level.canSeeSky(p.set(x, top + 1, z)) && !data.isQueued(city.id(), p.set(x, top + 1, z));
		for (int y = from; y <= top; y++) {
			BlockState s = (y > top - 4 ? y == top && grass ? Blocks.GRASS_BLOCK : Blocks.DIRT : y < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
			if (data.addDamage(city.id(), new BlockPos(x, y, z), now, CityLayout.Kind.GROUND, s)) {
				n++;
			}
		}
		return n;
	}
}
