package com.projecthero.mod.city;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * v0.16.2 City part B: finds City damage.
 *
 * <ol>
 * <li><b>Block-change hook</b> ({@code CityLevelChunkMixin} on {@code LevelChunk.setBlockState}): in a City chunk (one
 * hash lookup anywhere else) the change is queued and looked at at the end of the tick, for at most
 * {@value #BUDGET_MICROS} microseconds a tick, so a huge blast is worked through over a few ticks.</li>
 * <li><b>What counts as damage</b> (v0.18.11: ground and roads too). A block of the City that turns into air, fluid or
 * fire. Its {@link CityLayout} knows the buildings and most roads. For natural ground, and streets bent onto the land,
 * the block that was there is remembered as it breaks. So caves, ponds and dips that were always there never count.</li>
 * <li><b>What is a player's.</b> A spot where a player placed a block is theirs. So is ground a player dug out by hand,
 * unless it lies right under a broken street or building (a hole dug down through the street is a hole in the street).
 * Those spots are never repaired. Buildings and streets are, however they were broken. A player's block in a broken
 * building spot, or three of them close together in a crater, makes that whole 4x4x4 cell theirs (a renovation).
 * Putting the City's own block (or any earth in a hole) back just counts as fixed.</li>
 * <li><b>Audit sweep</b> ({@link #sweep}): one loaded City chunk every {@code sweepIntervalTicks}, each at most once per
 * {@code sweepChunkEveryTicks}, is compared with the layout, to catch damage done while this was off. The first time it
 * also looks for holes from before the City remembered its ground ({@link CityOldHoles}).</li>
 * </ol>
 */
public final class CityDamageTracker {
	private record Change(long pos, BlockState old, BlockState neu, byte player) {
	}

	private static final byte NOBODY = 0, PLACED = 1, DUG = 2;
	/** Changes kept waiting at most (about 16 MB); a blast bigger than this loses the rest to the audit sweep. */
	private static final int MAX_PENDING = 400_000;
	private static final int BUDGET_MICROS = 2000;
	private static final int SWEEP_MAX_POSITIONS = 4096;
	/** Ground this far under street level is still the City's. Deeper is a mine, not a street. */
	public static final int GROUND_DEPTH = 32;

	private static final Map<ResourceKey<Level>, ArrayDeque<Change>> PENDING = new ConcurrentHashMap<>();
	private static final Map<ResourceKey<Level>, LongOpenHashSet> FIRES = new ConcurrentHashMap<>();
	private static int suppress;
	private static int playerPlacing;
	private static int playerDigging;

	private CityDamageTracker() {
	}

	/** True for what a repair may fill: air, a fluid block, fire. */
	public static boolean airish(BlockState s) {
		return s.isAir() || s.getBlock() instanceof LiquidBlock || s.getBlock() instanceof BaseFireBlock;
	}

	/** Natural ground: earth, stone, sand, gravel, clay, ore. */
	public static boolean isGround(BlockState s) {
		return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(BlockTags.TERRACOTTA)
				|| s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.CALCITE)
				|| s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.DIRT_PATH)
				|| s.getBlock() instanceof InfestedBlock || s.is(ConventionalBlockTags.ORES);
	}

	/** What broken ground comes back as: ore as plain rock (nobody mines the same vein twice), infested stone as stone. */
	static BlockState groundBack(BlockState s) {
		if (s.is(ConventionalBlockTags.ORES)) {
			return (BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("deepslate") ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
		}
		if (s.getBlock() instanceof InfestedBlock infested) {
			return infested.hostStateByInfested(s);
		}
		return s.is(Blocks.SUSPICIOUS_SAND) ? Blocks.SAND.defaultBlockState() : s;
	}

	/** Runs {@code r} without recording its block changes (repairs, scaffolding). */
	public static void suppressed(Runnable r) {
		suppress++;
		try {
			r.run();
		} finally {
			suppress--;
		}
	}

	/** {@code CityBlockItemMixin}: a player's block placement starts / ends. */
	public static void playerPlacing(boolean start) {
		playerPlacing = Math.max(0, playerPlacing + (start ? 1 : -1));
	}

	/** {@code CityHandDigMixin}: a player's own digging (not a power, not an explosion) starts / ends. */
	public static void playerDigging(boolean start) {
		playerDigging = Math.max(0, playerDigging + (start ? 1 : -1));
	}

	/** {@code CityLevelChunkMixin}: a block changed in a loaded chunk. Must stay cheap outside Cities. */
	public static void onBlockChanged(Level level, BlockPos pos, BlockState old, BlockState neu) {
		if (suppress > 0 || level.isClientSide() || old == neu || !CityLocator.isCityChunk(level, ChunkPos.asLong(pos))) {
			return;
		}
		ArrayDeque<Change> q = PENDING.computeIfAbsent(level.dimension(), k -> new ArrayDeque<>());
		if (q.size() < MAX_PENDING) {
			q.add(new Change(pos.asLong(), old, neu, playerPlacing > 0 ? PLACED : playerDigging > 0 ? DUG : NOBODY));
		}
	}

	/** End of every server tick: look at the queued changes. */
	static void tick(MinecraftServer server) {
		playerPlacing = 0; // (nobody is halfway through a click at the end of a tick)
		playerDigging = 0;
		for (ServerLevel level : server.getAllLevels()) {
			ArrayDeque<Change> q = PENDING.get(level.dimension());
			if (q != null && !q.isEmpty()) {
				process(level, q, System.nanoTime() + BUDGET_MICROS * 1000L);
			}
			int every = Math.max(1, CityConfig.repair().sweepIntervalTicks);
			if (server.getTickCount() % every == 0 && City.repairActive(level)) {
				sweep(level);
			}
		}
	}

	/** Looks at every queued change of this level now (the server is stopping; tests). */
	public static void flush(ServerLevel level) {
		ArrayDeque<Change> q = PENDING.get(level.dimension());
		if (q != null) {
			process(level, q, Long.MAX_VALUE);
		}
	}

	static void flushAll(MinecraftServer server) {
		server.getAllLevels().forEach(CityDamageTracker::flush);
	}

	/** Changes still waiting to be looked at. */
	public static int waiting(ServerLevel level) {
		ArrayDeque<Change> q = PENDING.get(level.dimension());
		return q == null ? 0 : q.size();
	}

	private static void process(ServerLevel level, ArrayDeque<Change> q, long deadline) {
		CitySavedData data = CitySavedData.get(level);
		long now = level.getGameTime();
		boolean repair = City.repairActive(level);
		Map<Long, List<CityArea>> cities = new HashMap<>();
		Change c;
		int n = 0;
		while ((++n & 15) != 0 || deadline == Long.MAX_VALUE || System.nanoTime() < deadline) {
			if ((c = q.poll()) == null) {
				return;
			}
			BlockPos pos = BlockPos.of(c.pos);
			CityArea city = null;
			for (CityArea a : cities.computeIfAbsent(ChunkPos.asLong(pos), k -> CityLocator.citiesInChunk(level, new ChunkPos(k)))) {
				if (a.reaches(pos.getX(), pos.getZ())) {
					city = a;
					break;
				}
			}
			if (data.hasNoDropEntries() && !c.old.is(c.neu.getBlock())) {
				data.consumeRepaired(pos, now);
			}
			if (city == null) {
				continue;
			}
			if (c.neu.getBlock() instanceof BaseFireBlock) {
				LongOpenHashSet fires = FIRES.computeIfAbsent(level.dimension(), k -> new LongOpenHashSet());
				if (fires.size() < 8192) {
					fires.add(c.pos);
				}
			}
			if (!repair) {
				continue;
			}
			boolean gone = airish(c.neu);
			if (c.player == PLACED && !gone) {
				placed(level, data, city, pos, c.neu, now);
			} else if (!gone) {
				arrived(level, data, city, pos, c.neu);
			} else if (!airish(c.old)) {
				broken(level, data, city, pos, c.old, c.player == DUG, now);
			}
		}
	}

	/** What belongs at a spot that is waiting for repair, or null. */
	static BlockState wanted(ServerLevel level, CitySavedData data, CityArea city, BlockPos pos) {
		CitySavedData.DamageArea area = data.city(city.id()).areaOf(pos.asLong());
		if (area == null || !area.contains(pos.asLong())) {
			return null;
		}
		BlockState s = area.stateAt(pos.asLong());
		if (s != null) {
			return s;
		}
		CityLayout.Part part = city.layout().at(level, pos);
		return part == null ? null : part.state();
	}

	/** A player placed {@code neu}. */
	private static void placed(ServerLevel level, CitySavedData data, CityArea city, BlockPos pos, BlockState neu, long now) {
		long id = city.id();
		CityLayout.Kind kind = data.queuedKind(id, pos);
		BlockState wanted = wanted(level, data, city, pos);
		if (wanted == null) {
			CityLayout.Part part = city.layout().at(level, pos);
			wanted = part == null ? null : part.state();
		}
		boolean earth = isGround(neu);
		if (wanted != null && neu.is(wanted.getBlock()) || earth && (kind == CityLayout.Kind.GROUND || kind == null && data.isByHand(id, pos))) {
			data.removeDamage(id, pos); // the City's own block, or earth in a hole: the player fixed it
			data.setByHand(id, pos, false);
			return;
		}
		data.removeDamage(id, pos);
		int theirs = data.setByHand(id, pos, true);
		if (kind == CityLayout.Kind.BUILDING || now - data.lastCellDamage(id, pos) <= CityConfig.repair().renovationWindowTicks
				|| theirs >= 3 && data.cellHasDamage(id, pos)) {
			data.optOut(id, pos); // a renovation: this cell is the player's now
		}
	}

	/** Something that no player placed is at {@code pos} now: gravel that slid in, grass that grew, another power's restore. */
	private static void arrived(ServerLevel level, CitySavedData data, CityArea city, BlockPos pos, BlockState neu) {
		CityLayout.Kind kind = data.queuedKind(city.id(), pos);
		if (kind == null) {
			return;
		}
		BlockState wanted = wanted(level, data, city, pos);
		if (wanted == null || neu.is(wanted.getBlock()) || kind == CityLayout.Kind.GROUND && isGround(neu) && neu.is(BlockTags.DIRT) == wanted.is(BlockTags.DIRT)) {
			data.removeDamage(city.id(), pos);
		}
	}

	private static void broken(ServerLevel level, CitySavedData data, CityArea city, BlockPos pos, BlockState old, boolean byHand, long now) {
		long id = city.id();
		if (data.isByHand(id, pos) || old.getBlock() instanceof CropBlock) {
			return; // a player's own block (or a farmer's harvest)
		}
		CityLayout layout = city.layout();
		CityLayout.Part part = layout.at(level, pos);
		BlockState remember = null;
		if (part == null || !old.is(part.state().getBlock())) {
			part = layout.identify(level, pos, old);
			if (part == null && isGround(old) && pos.getY() >= layout.streetLevel(pos.getX(), pos.getZ()) - GROUND_DEPTH) {
				part = new CityLayout.Part(groundBack(old), old.is(Blocks.DIRT_PATH) ? CityLayout.Kind.ROAD : CityLayout.Kind.GROUND);
			}
			if (part == null) {
				return;
			}
			remember = part.state();
		}
		if (byHand && part.kind() == CityLayout.Kind.GROUND && !data.isQueued(id, pos.above())) {
			data.setByHand(id, pos, true); // dug on purpose
			return;
		}
		if (!CityRepair.spawnProtected(level, pos)) {
			data.addDamage(id, pos, now, part.kind(), remember);
		}
	}

	// ---------------------------------------------------------------- audit sweep

	/** Diffs the next due loaded City chunk against the layout. Returns how many positions were queued. */
	public static int sweep(ServerLevel level) {
		long now = level.getGameTime();
		long every = CityConfig.repair().sweepChunkEveryTicks;
		CitySavedData data = CitySavedData.get(level);
		LongIterator it = CityLocator.loadedCityChunks(level).iterator();
		while (it.hasNext()) {
			long chunk = it.nextLong();
			ChunkPos cp = new ChunkPos(chunk);
			if (!level.hasChunk(cp.x, cp.z)) {
				continue;
			}
			for (CityArea city : CityLocator.citiesInChunk(level, cp)) {
				CitySavedData.CityRecord rec = data.city(city.id());
				long last = rec.swept.getOrDefault(chunk, Long.MIN_VALUE);
				if (last != Long.MIN_VALUE && now - last < every) {
					continue;
				}
				rec.swept.put(chunk, now);
				return sweepChunk(level, city, cp, data, now);
			}
		}
		return 0;
	}

	/** Diffs one chunk of one City against the layout; queues every expected block that is now air/fluid/fire. */
	public static int sweepChunk(ServerLevel level, CityArea city, ChunkPos cp, CitySavedData data, long now) {
		BoundingBox clip = new BoundingBox(cp.getMinBlockX(), level.getMinBuildHeight(), cp.getMinBlockZ(), cp.getMaxBlockX(),
				level.getMaxBuildHeight() - 1, cp.getMaxBlockZ());
		int[] queued = {0};
		city.layout().forEach(level, clip, (pos, state, kind) -> {
			if (queued[0] >= SWEEP_MAX_POSITIONS || state.getBlock() instanceof LiquidBlock || state.getBlock() instanceof CropBlock) {
				return;
			}
			if (airish(level.getBlockState(pos)) && !data.isQueued(city.id(), pos) && !CityRepair.spawnProtected(level, pos)
					&& data.addDamage(city.id(), pos, now, kind, null)) {
				queued[0]++;
			}
		});
		CitySavedData.CityRecord rec = data.city(city.id());
		if (city.layout() instanceof TemplateCityLayout layout && !rec.searched.contains(cp.toLong()) && CityOldHoles.canSearch(level, cp)) {
			rec.searched.add(cp.toLong());
			data.setDirty();
			queued[0] += CityOldHoles.search(level, city, layout, cp, data, now);
		}
		return queued[0];
	}

	// ---------------------------------------------------------------- fires (for the firefighters)

	/** Fires recorded inside Cities of {@code level} (the live set; drop out-of-date entries as you read). */
	public static LongOpenHashSet fires(ServerLevel level) {
		return FIRES.computeIfAbsent(level.dimension(), k -> new LongOpenHashSet());
	}

	public static void clearSessionState() {
		PENDING.clear();
		FIRES.clear();
		suppress = 0;
		playerPlacing = 0;
		playerDigging = 0;
	}
}
