package com.projecthero.mod.city;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.2 City part B, rebuilt for v0.18.11 City v2: the builders (Repair Workers) that put City damage right.
 *
 * <p><b>The order.</b> Damage is kept in 16x16 areas. In each one the hole is filled layer by layer from the bottom, then
 * the road is laid, then the buildings go up from the bottom. A building waits while an area next to it still has a hole.
 *
 * <p><b>The crew.</b> Once a second {@link #plan} looks at every City with damage. The worst areas come first, each with up
 * to {@value #MAX_PER_AREA} builders, and several areas are worked at once. A City has a builder for every 50 blocks it is
 * wide (12 for a 600-block City). After a big attack, or when no builder is around, relief builders come and leave again
 * when the work is done. A builder who dies is replaced. One who gets nothing done for {@value #STUCK_TICKS} ticks is
 * relieved; an area that beat {@value #STUCK_FAR} builders is worked from afar, so every repair gets finished.
 *
 * <p><b>Nobody gets sealed in.</b> A builder only works from a safe spot: solid ground outside the damage, never on or
 * under a block still to come. Holes are filled from their rim, the earth is thrown in. Villagers and mobs in the way are
 * lifted out. Around a player in the hole the fill never rises above their feet, so they can always step out.
 *
 * <p><b>Safety.</b> A spot is only filled while it is empty or holds loose earth; a player's block opts its cell out.
 * Nothing goes in spawn protection. Containers come back empty, the bank vault's treasure as stone bricks, ore as rock,
 * and a rebuilt block drops nothing for a day.
 */
public final class CityRepair {
	/** A worker frozen on a job (no AI while it builds). Cleared on load if its job is gone. */
	public static final String FROZEN_TAG = "projecthero_repair_frozen";
	/** A relief builder: leaves when the big repair is done. */
	public static final String RELIEF_TAG = "projecthero_relief_builder";
	/** Blocks that come back as {@link #FILLER} (the bank vault is "cleaned out"). */
	public static final Set<Block> VALUABLES = Set.of(Blocks.EMERALD_BLOCK, Blocks.GOLD_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.IRON_BLOCK,
			Blocks.NETHERITE_BLOCK, Blocks.LAPIS_BLOCK, Blocks.RAW_GOLD_BLOCK, Blocks.RAW_IRON_BLOCK, Blocks.COPPER_BLOCK, Blocks.RAW_COPPER_BLOCK,
			Blocks.ANCIENT_DEBRIS, Blocks.BEACON);
	public static final Block FILLER = Blocks.STONE_BRICKS;

	static final int MAX_PER_AREA = 4;
	static final int STUCK_TICKS = 1200;
	static final int STUCK_FAR = 2;
	private static final double REACH = 5.5;
	/** How far a builder throws earth into a hole from its rim, or a last block up onto a building. */
	private static final int THROW = 26;
	/** How far above a spot a block still to be rebuilt makes it "inside" the damage (someone there would be roofed in). */
	private static final int ROOF_CHECK = 8;
	private static final int MAX_SCAFFOLD = 40;
	/** A builder getting no nearer to its work spot for this long clambers over to it. */
	private static final int NO_PROGRESS_TICKS = 100;
	/** How long a stuck builder waves for help, and how long the one who comes says so. */
	private static final int STUCK_MARK_TICKS = 60, TAKE_OVER_MARK_TICKS = 50;
	/** Buildings: this many layers are open at once, so a builder needn't run round the house for every row. */
	private static final int OPEN_LAYERS = 2;
	/** Searches for a work spot in one tick, all builders together (one costs up to half a millisecond). */
	private static final int SEARCHES_PER_TICK = 3;
	/** After this long the area is repaired even with monsters about. */
	private static final int DANGER_PATIENCE = 6000;

	private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<List<Job>>> JOBS = new ConcurrentHashMap<>();
	/** Relieved builders, resting until this game time. */
	private static final Map<UUID, Long> RESTING = new ConcurrentHashMap<>();
	/** Builders called in by a stuck teammate this tick. */
	private static final List<Job> JOINING = new ArrayList<>();
	private static int searches;

	private CityRepair() {
	}

	// ---------------------------------------------------------------- the job

	enum Phase {
		WALK, BUILD, CLIMB, DESCEND, STUCK
	}

	/** One builder at work in one area (or a self-repair run when {@code worker} is null). */
	public static final class Job {
		final long cityId;
		final UUID worker;
		long chunk;
		int placed;
		Phase phase = Phase.WALK;
		int phaseTicks;
		int cooldown;
		/** Ticks since it last got something done. */
		int idle;
		int fails;
		Vec3 hold;
		final List<BlockPos> scaffold = new ArrayList<>();
		BlockPos target;
		/** The work spot it is heading for / standing on, and its reach from there. */
		BlockPos stand;
		double reach = REACH;
		int fromHere;
		double nearest = Double.MAX_VALUE;
		int noProgress;
		boolean resume;
		int scaffoldsPlaced;
		/** The spot it took over from a stuck teammate (it isn't handed on again). */
		BlockPos tookOver;
		/** Stuck, and a teammate has its spot: it goes back to the street. */
		boolean relieved;

		Job(long cityId, UUID worker, long chunk) {
			this.cityId = cityId;
			this.worker = worker;
			this.chunk = chunk;
		}

		public UUID worker() {
			return worker;
		}

		/** Blocks rebuilt on this job so far. */
		public int placed() {
			return placed;
		}

		/** The spot it is working on, or null between two. */
		public BlockPos target() {
			return target;
		}

		/** Scaffolding blocks put up on this trip so far (they are all taken down again). */
		public int scaffoldsPlaced() {
			return scaffoldsPlaced;
		}
	}

	/** The steps of a repair, in order (the City Table shows them per team). */
	public enum Step {
		HOLE, GROUND, STREET, WALLS
	}

	/** The builders at work in one area: where, which step they are on, and how much of the area's repair is done (0-99). */
	public record Team(BlockPos pos, Step step, int percent, int builders, int blocksLeft) {
	}

	private static Team team(CitySavedData.DamageArea area, int builders) {
		int first = area.layers.firstIntKey();
		CityLayout.Kind kind = CitySavedData.DamageArea.layerKind(first);
		Step step = kind == CityLayout.Kind.ROAD ? Step.STREET : kind == CityLayout.Kind.BUILDING ? Step.WALLS : Step.HOLE;
		if (step == Step.HOLE) { // the last three layers of earth are "the ground"
			int top = first;
			for (int layer : area.layers.keySet()) {
				if (CitySavedData.DamageArea.layerKind(layer) == CityLayout.Kind.GROUND) {
					top = layer;
				}
			}
			step = CitySavedData.DamageArea.layerY(first) > CitySavedData.DamageArea.layerY(top) - 3 ? Step.GROUND : Step.HOLE;
		}
		int percent = area.total <= 0 ? 0 : Math.clamp((area.total - area.size()) * 100L / area.total, 0, 99);
		return new Team(focus(area), step, percent, builders, area.size());
	}

	/** What a City's builders are doing (the Repair Bench, {@code /projecthero city status}, the Mayor's City Table). */
	public record Stats(int buildersAlive, int buildersWanted, List<AtWork> atWork, List<Team> teams, int groundLeft, int roadLeft, int buildingLeft, int areasLeft,
			int repairsFinished, long blocksRebuilt) {
		public int blocksLeft() {
			return groundLeft + roadLeft + buildingLeft;
		}
	}

	/** One builder at work: where, on what ({@code null} while walking to a new area) and how many blocks it has placed there. */
	public record AtWork(UUID builder, BlockPos pos, CityLayout.Kind kind, int placed) {
	}

	/** The City's repair numbers right now. Cheap enough to ask once a second. */
	public static Stats stats(ServerLevel level, CityArea city) {
		CitySavedData.CityRecord rec = CitySavedData.get(level).city(city.id());
		List<AtWork> work = new ArrayList<>();
		Map<Long, Integer> crews = new java.util.LinkedHashMap<>();
		for (Job j : jobs(level, city.id())) {
			if (j.worker != null) {
				var e = level.getEntity(j.worker);
				CitySavedData.DamageArea area = rec.areas.get(j.chunk);
				CityLayout.Kind kind = area == null || area.layers.isEmpty() ? null : CitySavedData.DamageArea.layerKind(area.layers.firstIntKey());
				if (kind != null) {
					crews.merge(j.chunk, 1, Integer::sum);
				}
				work.add(new AtWork(j.worker, e != null ? e.blockPosition() : j.stand, kind, j.placed));
			}
		}
		List<Team> teams = new ArrayList<>();
		crews.forEach((chunk, n) -> teams.add(team(rec.areas.get(chunk.longValue()), n)));
		return new Stats(rec.builders.size(), buildersFor(city), work, teams, rec.pending(CityLayout.Kind.GROUND), rec.pending(CityLayout.Kind.ROAD),
				rec.pending(CityLayout.Kind.BUILDING), rec.areas.size(), rec.repairsFinished, rec.blocksRebuilt);
	}

	/** How many builders a City keeps: one for every 50 blocks it is wide, unless the config says a number. */
	public static int buildersFor(CityArea city) {
		int set = CityConfig.repair().builders;
		return set > 0 ? set : Math.max(2, Math.round(Math.max(city.bounds().getXSpan(), city.bounds().getZSpan()) / 50f));
	}

	static void tick(MinecraftServer server) {
		searches = SEARCHES_PER_TICK;
		for (ServerLevel level : server.getAllLevels()) {
			Long2ObjectOpenHashMap<List<Job>> cities = JOBS.get(level.dimension());
			if (cities != null && !cities.isEmpty()) {
				for (List<Job> jobs : cities.values()) {
					jobs.removeIf(job -> !tickJob(level, job));
				}
				for (Job j : JOINING) {
					cities.computeIfAbsent(j.cityId, k -> new ArrayList<>()).add(j);
				}
				JOINING.clear();
				cities.values().removeIf(List::isEmpty);
			}
			if (server.getTickCount() % 20 == 0) {
				plan(level);
			}
			if (server.getTickCount() % 200 == 0) {
				CitySavedData data = CitySavedData.get(level);
				data.prune(level.getGameTime());
				cleanupScaffolds(level, data);
			}
		}
	}

	/** The running jobs of a City (a live list; empty if there are none). */
	public static List<Job> jobs(ServerLevel level, long cityId) {
		Long2ObjectOpenHashMap<List<Job>> cities = JOBS.get(level.dimension());
		List<Job> jobs = cities == null ? null : cities.get(cityId);
		return jobs == null ? List.of() : jobs;
	}

	/** One running job of a City, or null. */
	public static Job job(ServerLevel level, long cityId) {
		List<Job> jobs = jobs(level, cityId);
		return jobs.isEmpty() ? null : jobs.get(0);
	}

	public static boolean isWorkHours(ServerLevel level) {
		long t = level.getDayTime() % 24000L;
		return t < 12000;
	}

	private static boolean danger(ServerLevel level, BlockPos pos) {
		return level.isRaided(pos) || !level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(10.0, 6.0, 10.0), LivingEntity::isAlive).isEmpty();
	}

	/** Repair Workers living in (or right next to) {@code city}, in loaded chunks. */
	public static List<Villager> workers(ServerLevel level, CityArea city) {
		return level.getEntitiesOfClass(Villager.class, AABB.of(city.bounds()).inflate(16.0), CityRepair::isBuilder);
	}

	private static boolean isBuilder(Villager v) {
		return v.isAlive() && !v.isBaby() && v.getVillagerData().getProfession() == CityBlocks.REPAIR_WORKER;
	}

	private static Job jobOf(ServerLevel level, UUID worker) {
		Long2ObjectOpenHashMap<List<Job>> cities = JOBS.get(level.dimension());
		if (cities != null) {
			for (List<Job> jobs : cities.values()) {
				for (Job j : jobs) {
					if (worker.equals(j.worker)) {
						return j;
					}
				}
			}
		}
		return null;
	}

	// ---------------------------------------------------------------- planning

	/** Once a second: send builders to each City's worst areas, keep the staff up. */
	static void plan(ServerLevel level) {
		if (!City.repairActive(level)) {
			return;
		}
		CitySavedData data = CitySavedData.get(level);
		long now = level.getGameTime();
		boolean staffCheck = (now / 20) % 10 == 0; // the depot looks at its staff every 10 s
		List<CitySavedData.CityRecord> records = new ArrayList<>();
		data.allCities().forEach(records::add);
		for (CitySavedData.CityRecord rec : records) {
			if (rec.areas.isEmpty() && !staffCheck) {
				continue;
			}
			CityArea city = CityLocator.byId(level, rec.id);
			if (city == null) {
				continue;
			}
			List<Villager> workers = workers(level, city);
			if (staffCheck) {
				checkStaff(level, city, data, rec, workers, now);
			}
			if (!rec.areas.isEmpty()) {
				send(level, city, data, rec, workers, now, false);
			}
		}
	}

	/** True once the area and everything around it has been quiet for the configured time. */
	private static boolean quiet(CitySavedData.CityRecord rec, CitySavedData.DamageArea area, long now, long delay) {
		if (now - area.lastDamage < delay) {
			return false;
		}
		for (CitySavedData.DamageArea n : CitySavedData.neighbours(rec, area.chunk)) {
			if (now - n.lastDamage < delay) {
				return false;
			}
		}
		return true;
	}

	/** Its road waits while an area next to it still has a hole that can be worked on, and its buildings wait for both. */
	private static boolean waitsForGround(ServerLevel level, CitySavedData.CityRecord rec, CitySavedData.DamageArea area, long now) {
		CityLayout.Kind kind = CitySavedData.DamageArea.layerKind(area.layers.firstIntKey());
		if (kind == CityLayout.Kind.GROUND) {
			return false;
		}
		for (CitySavedData.DamageArea n : CitySavedData.neighbours(rec, area.chunk)) {
			boolean earlier = n.count(CityLayout.Kind.GROUND) > 0 || kind == CityLayout.Kind.BUILDING && n.count(CityLayout.Kind.ROAD) > 0;
			if (earlier && n.stuck == 0 && n.nextTry <= now && loaded(level, n.chunk)) {
				return true;
			}
		}
		return false;
	}

	private static boolean loaded(ServerLevel level, long chunk) {
		return level.isPositionEntityTicking(new ChunkPos(chunk).getMiddleBlockPosition(0)) && CityOldHoles.canSearch(level, new ChunkPos(chunk));
	}

	private static BlockPos focus(CitySavedData.DamageArea area) {
		return BlockPos.of(area.layers.get(area.layers.firstIntKey()).iterator().nextLong());
	}

	/** Gives every free builder an area. {@code rightNow} (the op command, tests) skips the quiet time and the clock. */
	private static int send(ServerLevel level, CityArea city, CitySavedData data, CitySavedData.CityRecord rec, List<Villager> workers, long now,
			boolean rightNow) {
		CityConfig.Repair cfg = CityConfig.repair();
		int pending = rec.pendingBlocks();
		if (!rightNow && cfg.workHoursOnly && !isWorkHours(level) && pending < cfg.roundTheClockBlocks) {
			return 0;
		}
		List<Job> jobs = JOBS.computeIfAbsent(level.dimension(), k -> new Long2ObjectOpenHashMap<>()).computeIfAbsent(rec.id, k -> new ArrayList<>());
		List<CitySavedData.DamageArea> open = new ArrayList<>();
		for (CitySavedData.DamageArea a : rec.areas.values()) {
			if (a.nextTry <= now && loaded(level, a.chunk) && (rightNow || quiet(rec, a, now, cfg.repairDelayTicks)) && !waitsForGround(level, rec, a, now)
					&& (now - a.lastDamage > DANGER_PATIENCE || !danger(level, focus(a)))) {
				open.add(a);
			}
		}
		if (open.isEmpty()) {
			return 0;
		}
		open.sort(Comparator.comparingInt(a -> -a.size())); // the worst first
		List<Villager> free = new ArrayList<>();
		for (Villager v : workers) {
			if (jobOf(level, v.getUUID()) == null && RESTING.getOrDefault(v.getUUID(), 0L) <= now && !v.isPassenger()) {
				free.add(v);
			}
		}
		int crew = Math.min(MAX_PER_AREA * open.size(), 1 + pending / 100);
		int most = buildersFor(city) * 2;
		int started = 0;
		while (!free.isEmpty()) { // each builder goes where the most is left to do for every builder there
			CitySavedData.DamageArea worst = null;
			double share = 0;
			for (CitySavedData.DamageArea a : open) {
				int here = 0;
				for (Job j : jobs) {
					here += j.chunk == a.chunk && j.worker != null ? 1 : 0;
				}
				if (here < MAX_PER_AREA && a.size() >= here * 60 && a.size() / (here + 1.0) > share) {
					share = a.size() / (here + 1.0);
					worst = a;
				}
			}
			if (worst == null) {
				break;
			}
			Vec3 at = Vec3.atCenterOf(focus(worst));
			Villager v = free.stream().min(Comparator.comparingDouble(w -> w.distanceToSqr(at))).orElseThrow();
			free.remove(v);
			start(level, jobs, new Job(rec.id, v.getUUID(), worst.chunk), v);
			started++;
		}
		if (free.isEmpty() && cfg.reliefBuilders && jobs.size() < Math.min(crew, most) && now - rec.lastRelief >= cfg.reliefEveryTicks) {
			rec.lastRelief = now;
			CitySavedData.DamageArea worst = open.get(0);
			if (jobs.isEmpty() || jobs.size() >= workers.size()) {
				callIn(level, city, data, rec, focus(worst));
			}
		}
		if (jobs.isEmpty() && workers.isEmpty() && now - open.get(0).lastDamage >= (long) cfg.repairDelayTicks + cfg.selfRepairAfterTicks
				|| rightNow && jobs.isEmpty()) {
			start(level, jobs, new Job(rec.id, null, open.get(0).chunk), null);
			started++;
		}
		return started;
	}

	private static void start(ServerLevel level, List<Job> jobs, Job job, Villager worker) {
		if (jobs != null) {
			jobs.add(job);
		}
		if (worker != null) {
			if (worker.isSleeping()) {
				worker.stopSleeping();
			}
			worker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SHOVEL));
			worker.setDropChance(EquipmentSlot.MAINHAND, 0f);
		}
	}

	/** Sends every free builder of {@code city} to its damage now, whatever the time ({@code /projecthero city repair}, tests). */
	public static int startNow(ServerLevel level, CityArea city) {
		CitySavedData data = CitySavedData.get(level);
		CitySavedData.CityRecord rec = data.city(city.id());
		rec.areas.values().forEach(a -> a.nextTry = 0);
		return rec.areas.isEmpty() ? 0 : send(level, city, data, rec, workers(level, city), level.getGameTime(), true);
	}

	// ---------------------------------------------------------------- what goes in

	/**
	 * The state to rebuild at {@code p}, or null if it can't go in: the spot is no longer a repair (and is dropped from the
	 * queue; a player's block there opts the cell out), or has to wait.
	 */
	static BlockState validate(ServerLevel level, CityArea city, CitySavedData data, CitySavedData.DamageArea area, BlockPos p) {
		CityLayout.Kind kind = area.kindAt(p.asLong());
		BlockState wanted = kind == null ? null : CityDamageTracker.wanted(level, data, city, p);
		if (wanted == null || data.isOptedOut(city.id(), p) || data.isByHand(city.id(), p)) {
			data.removeDamage(city.id(), p);
			return null;
		}
		BlockState current = level.getBlockState(p);
		if (current.is(wanted.getBlock())) {
			data.removeDamage(city.id(), p);
			return null;
		}
		if (!CityDamageTracker.airish(current) && !current.canBeReplaced()) {
			if (data.scaffolds().contains(p.asLong())) {
				area.later.put(p.asLong(), level.getGameTime() + 100); // another builder's scaffold: it comes down soon
				return null;
			}
			// (cobblestone and obsidian: lava and water met in the hole; a player's own block is known by now)
			boolean loose = CityDamageTracker.isGround(current) || current.getBlock() instanceof FallingBlock || current.is(Blocks.COBBLESTONE) || current.is(Blocks.OBSIDIAN);
			if (!loose) {
				data.optOut(city.id(), p); // someone else's block is there now: never overwrite it
				return null;
			}
			if (kind == CityLayout.Kind.GROUND && CityDamageTracker.isGround(current) && level.getBlockState(p.above()).isCollisionShapeFullBlock(level, p.above())) {
				data.removeDamage(city.id(), p); // earth slid in and it is buried: as good as filled
				return null;
			}
		}
		if (wanted.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(p.below()))) {
			wanted = (wanted.is(Blocks.SAND) ? Blocks.SANDSTONE : wanted.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE : Blocks.STONE).defaultBlockState();
		}
		return restored(wanted);
	}

	/** What a rebuilt block becomes: valuables (the bank vault) come back as {@link #FILLER}. */
	public static BlockState restored(BlockState expected) {
		return VALUABLES.contains(expected.getBlock()) ? FILLER.defaultBlockState() : expected;
	}

	static boolean spawnProtected(ServerLevel level, BlockPos pos) {
		MinecraftServer server = level.getServer();
		if (CityConfig.repair().repairInsideSpawnProtection || !server.isDedicatedServer() || level.dimension() != Level.OVERWORLD) {
			return false;
		}
		int r = server.getSpawnProtectionRadius();
		BlockPos spawn = level.getSharedSpawnPos();
		return r > 0 && Math.max(Math.abs(pos.getX() - spawn.getX()), Math.abs(pos.getZ() - spawn.getZ())) <= r;
	}

	/** The next block for this builder in its area, or null (nothing left, or all of it has to wait). */
	private static BlockPos pick(ServerLevel level, Job job, CitySavedData.CityRecord rec, CitySavedData.DamageArea area, Villager v, long now) {
		if (area.layers.isEmpty()) {
			return null;
		}
		int first = area.layers.firstIntKey();
		CityLayout.Kind kind = CitySavedData.DamageArea.layerKind(first);
		boolean building = kind == CityLayout.Kind.BUILDING;
		List<Player> below = building ? List.of() : playersInHole(level, rec, area);
		LongOpenHashSet taken = new LongOpenHashSet();
		for (Job j : jobs(level, job.cityId)) {
			if (j != job && j.target != null) {
				taken.add(j.target.asLong());
			}
		}
		BlockPos best = null;
		double bestScore = Double.MAX_VALUE;
		int layers = 0;
		for (Int2ObjectMap.Entry<LongOpenHashSet> e : area.layers.int2ObjectEntrySet()) {
			int y = CitySavedData.DamageArea.layerY(e.getIntKey());
			if (CitySavedData.DamageArea.layerKind(e.getIntKey()) != kind || best != null && layers >= (building ? OPEN_LAYERS : 1)) {
				break; // a later layer is only looked at while everything below it has to wait
			}
			layers++;
			for (LongIterator it = e.getValue().iterator(); it.hasNext();) {
				long l = it.nextLong();
				if (taken.contains(l) || area.later.get(l) > now || area.contains(BlockPos.asLong(BlockPos.getX(l), y - 1, BlockPos.getZ(l)))) {
					continue;
				}
				double x = BlockPos.getX(l) + 0.5, z = BlockPos.getZ(l) + 0.5;
				double score = v == null ? 0 : (x - v.getX()) * (x - v.getX()) + (z - v.getZ()) * (z - v.getZ());
				if (building) {
					BlockPos p = BlockPos.of(l);
					score += (y - CitySavedData.DamageArea.layerY(first)) * 9.0;
					if (score < bestScore && !touches(level, p)) {
						score += 10000; // hanging in the air: only when nothing else is left
					}
				} else if (score < bestScore && holdsUp(below, x, y, z)) {
					continue;
				}
				if (score < bestScore) {
					bestScore = score;
					best = BlockPos.of(l);
				}
			}
		}
		return best;
	}

	/** Players standing in this area's hole. */
	private static List<Player> playersInHole(ServerLevel level, CitySavedData.CityRecord rec, CitySavedData.DamageArea area) {
		List<Player> out = List.of();
		ChunkPos cp = new ChunkPos(area.chunk);
		for (Player p : level.players()) {
			if (!p.isSpectator() && p.isAlive() && Math.abs(p.getX() - cp.getMiddleBlockX()) < 24 && Math.abs(p.getZ() - cp.getMiddleBlockZ()) < 24
					&& insideDamage(p.blockPosition(), rec)) {
				if (out.isEmpty()) {
					out = new ArrayList<>();
				}
				out.add(p);
			}
		}
		return out;
	}

	/** Around a player in the hole the fill never rises above their feet, so there is never more than one step to climb. */
	private static boolean holdsUp(List<Player> below, double x, int y, double z) {
		for (Player p : below) {
			if (y > p.getBlockY() && Math.abs(p.getX() - x) < 12 && Math.abs(p.getZ() - z) < 12) {
				return true;
			}
		}
		return false;
	}

	private static boolean touches(ServerLevel level, BlockPos p) {
		for (Direction d : Direction.values()) {
			if (!CityDamageTracker.airish(level.getBlockState(p.relative(d)))) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- one builder's tick

	/** One tick of a job. False when it is over. */
	private static boolean tickJob(ServerLevel level, Job job) {
		CityArea city = CityLocator.byId(level, job.cityId);
		CitySavedData data = CitySavedData.get(level);
		CityConfig.Repair cfg = CityConfig.repair();
		Villager v = null;
		if (job.worker != null) {
			if (!(level.getEntity(job.worker) instanceof Villager found) || !found.isAlive()) {
				removeScaffold(level, job, data, null);
				return false; // dead or gone: the area is free for the next builder
			}
			v = found;
		}
		if (city == null || !City.repairActive(level)) {
			return finish(level, job, data, v);
		}
		CitySavedData.CityRecord rec = data.city(job.cityId);
		CitySavedData.DamageArea area = rec.areas.get(job.chunk);
		long now = level.getGameTime();
		job.phaseTicks++;
		job.idle++;
		if (v != null && job.phase == Phase.DESCEND) {
			return descend(level, job, data, v);
		}
		if (v != null && job.phase == Phase.STUCK) {
			return waitForHelp(level, job, rec, v, now);
		}
		if (v != null && job.phaseTicks % 20 == 0) {
			boolean night = cfg.workHoursOnly && !isWorkHours(level) && rec.pendingBlocks() < cfg.roundTheClockBlocks;
			boolean danger = (area == null || now - area.lastDamage <= DANGER_PATIENCE) && danger(level, v.blockPosition());
			if (night || danger) {
				return stop(job);
			}
		}
		if (area == null) {
			return v == null ? false : stop(job); // all done here; the next plan sends him on
		}
		if (job.idle > STUCK_TICKS && v != null) {
			area.stuck++;
			RESTING.put(job.worker, now + 600);
			if (job.scaffold.isEmpty()) {
				callForHelp(level, job, v);
				job.relieved = true;
				return true;
			}
			mark(v, CityBuilderMarkPayload.STUCK, STUCK_MARK_TICKS);
			handOver(level, job, v);
			return stop(job);
		}
		if (job.cooldown > 0 && --job.cooldown > 0) {
			if (v != null && job.phase != Phase.WALK) {
				hold(v, job);
			}
			return true;
		}
		if (job.target != null && !area.contains(job.target.asLong())) {
			job.target = null;
		}
		if (job.target == null) {
			if (waitsForGround(level, rec, area, now)) {
				return v == null ? false : stop(job); // first the hole next door
			}
			job.target = pick(level, job, rec, area, v, now);
			if (job.target == null) {
				return nothingToDo(level, job, rec, area, v, now);
			}
		}
		if (v == null) {
			int n = 1 + rec.pendingBlocks() / 500;
			for (int i = 0; i < n && job.target != null; i++) {
				build(level, city, data, rec, area, job, null, now);
				job.target = area.size() == 0 ? null : pick(level, job, rec, area, null, now);
			}
			job.cooldown = Math.max(1, cfg.selfRepairTicksPerBlock);
			return true;
		}
		switch (job.phase) {
			case WALK -> walk(level, job, rec, area, v, now);
			case CLIMB -> climb(level, job, data, rec, area, v, now);
			case BUILD -> {
				hold(v, job);
				CityLayout.Kind kind = area.kindAt(job.target.asLong());
				if (!inReach(v, job.target, job.reach) || job.reach > REACH && job.fromHere >= 120 && kind != CityLayout.Kind.BUILDING
						|| insideDamage(v.blockPosition(), rec) && job.scaffold.isEmpty()) {
					toNextStretch(job, v);
					return true;
				}
				holdTool(v, kind);
				lookAt(v, job.target);
				// a crater of thousands of blocks goes faster: up to three times as much in a swing
				int n = kind == CityLayout.Kind.GROUND ? Math.max(1, cfg.groundBlocksPerSwing) * (1 + Math.min(2, rec.pending(CityLayout.Kind.GROUND) / 1500)) : 1;
				boolean did = false;
				for (int i = 0; i < n && job.target != null && inReach(v, job.target, job.reach); i++) {
					did |= build(level, city, data, rec, area, job, v, now);
					job.target = area.size() == 0 || area.count(kind) == 0 ? null : pick(level, job, rec, area, v, now);
				}
				// the next block of the street or the house in its arms (earth goes in by the shovel)
				carry(v, job.target == null || kind == CityLayout.Kind.GROUND ? null : CityDamageTracker.wanted(level, data, city, job.target));
				if (did) {
					v.swing(InteractionHand.MAIN_HAND, true);
					level.playSound(null, v.blockPosition(), kind == CityLayout.Kind.GROUND ? SoundEvents.SHOVEL_FLATTEN : SoundEvents.ANVIL_PLACE,
							SoundSource.NEUTRAL, kind == CityLayout.Kind.GROUND ? 0.4f : 0.15f, 1.6f);
				}
				job.cooldown = did ? Math.max(1, cfg.ticksPerBlock) : 2;
			}
			default -> {
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- stuck builders (user: like the video)

	private static void mark(Villager v, int kind, int ticks) {
		CityBuilderMarkPayload p = new CityBuilderMarkPayload(v.getId(), kind, ticks);
		PlayerLookup.tracking(v).forEach(player -> ServerPlayNetworking.send(player, p));
	}

	/** It stops where it is and waves; a teammate takes over its spot. */
	private static void callForHelp(ServerLevel level, Job job, Villager v) {
		mark(v, CityBuilderMarkPayload.STUCK, STUCK_MARK_TICKS);
		carry(v, null);
		freeze(v, job);
		job.relieved = handOver(level, job, v);
		setPhase(job, Phase.STUCK);
	}

	/** Tests: this builder is stuck now. True if a teammate took over its spot. */
	public static boolean stuckForTest(ServerLevel level, Villager v) {
		Job job = jobOf(level, v.getUUID());
		if (job == null || job.target == null) {
			return false;
		}
		callForHelp(level, job, v);
		return job.relieved;
	}

	/** Tests: moves a builder that is held at its spot. */
	public static void moveForTest(Villager v, Vec3 to) {
		if (v.level() instanceof ServerLevel level) {
			v.teleportTo(to.x, to.y, to.z);
			Job job = jobOf(level, v.getUUID());
			if (job != null) {
				job.hold = to;
			}
		}
	}

	/** Gives {@code job}'s spot to the nearest teammate: one at work in the same area or with nothing to do, else one from close by. */
	private static boolean handOver(ServerLevel level, Job job, Villager v) {
		BlockPos spot = job.target;
		if (spot == null || spot.equals(job.tookOver)) {
			return false;
		}
		CityArea city = CityLocator.byId(level, job.cityId);
		List<Job> jobs = jobs(level, job.cityId);
		Villager best = null;
		Job bestJob = null;
		double bestDist = Double.MAX_VALUE;
		for (Villager mate : city == null ? List.<Villager>of() : workers(level, city)) {
			Job j = jobOf(level, mate.getUUID());
			boolean can = mate != v && JOINING.stream().noneMatch(x -> mate.getUUID().equals(x.worker)) && (j == null ? RESTING.getOrDefault(mate.getUUID(), 0L) <= level.getGameTime() && !mate.isPassenger()
					: j.scaffold.isEmpty() && !j.relieved && (j.phase == Phase.WALK || j.phase == Phase.BUILD));
			double d = mate.distanceToSqr(Vec3.atCenterOf(spot));
			if (can && j != null && j.chunk != job.chunk) {
				can = d < 32 * 32;
				d += 32 * 32; // it leaves its own area for this one
			}
			if (can && d < bestDist && d < 64 * 64) {
				best = mate;
				bestJob = j;
				bestDist = d;
			}
		}
		if (best == null) {
			return false;
		}
		if (bestJob == null) {
			bestJob = new Job(job.cityId, best.getUUID(), job.chunk);
			JOINING.add(bestJob); // (the list of jobs is being worked through right now)
			start(level, null, bestJob, best);
		}
		unfreeze(best);
		bestJob.chunk = job.chunk;
		job.target = null;
		bestJob.target = bestJob.tookOver = spot;
		bestJob.stand = null;
		bestJob.reach = REACH;
		bestJob.fromHere = 0;
		setPhase(bestJob, Phase.WALK);
		mark(best, CityBuilderMarkPayload.TAKES_OVER, TAKE_OVER_MARK_TICKS);
		return true;
	}

	/** A stuck builder's turn: it waves for three seconds, then stands on the street again. */
	private static boolean waitForHelp(ServerLevel level, Job job, CitySavedData.CityRecord rec, Villager v, long now) {
		hold(v, job);
		if (job.phaseTicks < STUCK_MARK_TICKS) {
			return true;
		}
		BlockPos to = job.relieved ? street(level, rec, v) : job.stand;
		if (to != null) {
			puff(level, v);
			v.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
			v.fallDistance = 0f;
			job.hold = v.position();
			puff(level, v);
		}
		if (job.relieved) {
			RESTING.merge(job.worker, now + 200, Math::max);
			return stop(job);
		}
		if (job.stand == null || job.target == null) {
			unfreeze(v);
			setPhase(job, Phase.WALK);
			return true;
		}
		arrive(v, job); // nobody could come: it clambers over by itself
		return true;
	}

	/** The nearest safe spot in the open air. */
	private static BlockPos street(ServerLevel level, CitySavedData.CityRecord rec, Villager v) {
		BlockPos p = rimSpot(level, rec, v.blockPosition(), v.position(), null);
		return p != null ? p : liftSpot(level, v.blockPosition(), rec);
	}

	private static void puff(ServerLevel level, Villager v) {
		level.sendParticles(ParticleTypes.CLOUD, v.getX(), v.getY() + 0.8, v.getZ(), 14, 0.35, 0.6, 0.35, 0.02);
	}

	private static boolean stop(Job job) {
		job.resume = false;
		job.target = null;
		setPhase(job, Phase.DESCEND);
		return true;
	}

	/** Nothing in the area can be done right now. */
	private static boolean nothingToDo(ServerLevel level, Job job, CitySavedData.CityRecord rec, CitySavedData.DamageArea area, Villager v, long now) {
		List<Player> players = playersInHole(level, rec, area);
		for (Player p : players) {
			p.displayClientMessage(Component.translatable("message.projecthero.city.builders_waiting").withStyle(ChatFormatting.GOLD), true);
		}
		if (v == null) {
			return false;
		}
		job.cooldown = 20;
		if (!players.isEmpty()) {
			job.idle = Math.min(job.idle, STUCK_TICKS / 2); // that isn't the builder's fault
		}
		if (++job.fails > (players.isEmpty() ? 3 : 15)) {
			area.nextTry = now + 60;
			return stop(job);
		}
		if (job.phase == Phase.BUILD) {
			hold(v, job);
		}
		return true;
	}

	/** Puts {@code job.target} in. False if it couldn't be done (then it is dropped or put off). */
	private static boolean build(ServerLevel level, CityArea city, CitySavedData data, CitySavedData.CityRecord rec, CitySavedData.DamageArea area,
			Job job, Villager v, long now) {
		BlockPos p = job.target;
		BlockState state = validate(level, city, data, area, p);
		if (state == null) {
			return false;
		}
		if (occupied(level, p) || !clearHole(level, rec, p)) {
			area.later.put(p.asLong(), now + 40);
			return false;
		}
		if (v != null && v.getEyePosition().distanceToSqr(Vec3.atCenterOf(p)) > 16) {
			throwEarth(level, v, p, state);
		}
		place(level, city, data, p, state, null);
		job.placed++;
		job.fromHere++;
		job.idle = 0;
		job.fails = 0;
		rec.blocksRebuilt++;
		if (area.size() == 0 && CitySavedData.neighbours(rec, area.chunk).isEmpty()) {
			rec.repairsFinished++;
		}
		return true;
	}

	private static void toNextStretch(Job job, Villager v) {
		job.stand = null;
		job.reach = REACH;
		job.fromHere = 0;
		if (job.scaffold.isEmpty()) {
			unfreeze(v);
			setPhase(job, Phase.WALK);
		} else if (high(v, job.target)) {
			setPhase(job, Phase.CLIMB); // a little higher up the same column
		} else {
			job.resume = true; // down the scaffold, then on to the next work spot
			setPhase(job, Phase.DESCEND);
		}
	}

	// ---------------------------------------------------------------- safe spots

	/** True if a block still to be rebuilt is at {@code p}'s feet or head, or anywhere above it in its column. */
	private static boolean insideDamage(BlockPos p, CitySavedData.CityRecord rec) {
		for (int dy = 0; dy <= ROOF_CHECK; dy++) {
			if (rec.isPending(p.getX(), p.getY() + dy, p.getZ())) {
				return true;
			}
		}
		return false;
	}

	/** Somewhere to stand that the repair can never close in: sturdy floor, room for a body, outside the damage. */
	private static boolean safeSpot(ServerLevel level, BlockPos p, CitySavedData.CityRecord rec) {
		BlockPos below = p.below();
		BlockState feet = level.getBlockState(p);
		return feet.getCollisionShape(level, p).isEmpty() && feet.getFluidState().isEmpty() && !(feet.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock)
				&& level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
				&& level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && !insideDamage(p, rec);
	}

	/** Finds the work spot for {@code job.target} and the reach from there. Null if there is none. */
	private static BlockPos workSpot(ServerLevel level, Job job, CitySavedData.CityRecord rec, CitySavedData.DamageArea area, Vec3 from) {
		BlockPos target = job.target;
		boolean building = area.kindAt(target.asLong()) == CityLayout.Kind.BUILDING;
		if (area.stuck < STUCK_FAR) {
			Vec3 centre = Vec3.atCenterOf(target);
			BlockPos best = null, base = null;
			double bestScore = Double.MAX_VALUE, baseDist = Double.MAX_VALUE;
			for (BlockPos p : BlockPos.betweenClosed(target.offset(-5, building ? -12 : -4, -5), target.offset(5, 5, 5))) {
				double eye = Math.sqrt(centre.distanceToSqr(p.getX() + 0.5, p.getY() + 1.62, p.getZ() + 0.5));
				double dx = p.getX() - target.getX(), dz = p.getZ() - target.getZ();
				if (eye <= REACH - 0.2) {
					double rise = p.getY() - from.y; // climbing up to a spot is the last resort
					double score = Vec3.atBottomCenterOf(p).distanceToSqr(from) + eye * eye * 0.25 + rise * rise * 6.0;
					if (score < bestScore && safeSpot(level, p, rec) && !taken(level, job, p)) {
						bestScore = score;
						best = p.immutable();
					}
				} else if (building && centre.y > p.getY() + 1.62 && dx * dx + dz * dz <= 4.0 && dx * dx + dz * dz < baseDist
						&& safeSpot(level, p, rec) && clearAbove(level, p, target.getY() - 3, rec) && !taken(level, job, p)) {
					baseDist = dx * dx + dz * dz; // above him: the foot of a scaffold
					base = p.immutable();
				}
			}
			job.reach = REACH;
			// a scaffold beats clambering up onto something higher (a roof, a neighbour's wall) to reach it
			if (best != null && (base == null || best.getY() <= from.y + 2.0)) {
				return best;
			}
			if (base != null) {
				return base;
			}
		}
		BlockPos rim = rimSpot(level, rec, target, from, job);
		if (rim != null) {
			job.reach = new Vec3(rim.getX() + 0.5, rim.getY() + 1.62, rim.getZ() + 0.5).distanceTo(Vec3.atCenterOf(target)) + 2.0;
		}
		return rim;
	}

	private static boolean clearAbove(ServerLevel level, BlockPos from, int to, CitySavedData.CityRecord rec) {
		for (int y = from.getY() + 2; y <= to + 1; y++) { // his head, when his feet are at the top
			if (rec.isPending(from.getX(), y, from.getZ()) || !level.getBlockState(new BlockPos(from.getX(), y, from.getZ())).isAir()) {
				return false;
			}
		}
		return true;
	}

	/** The nearest safe spot in the open air around {@code target}'s column: the rim of the hole, the street by the house. */
	private static BlockPos rimSpot(ServerLevel level, CitySavedData.CityRecord rec, BlockPos target, Vec3 from, Job job) {
		for (int r = 1; r <= THROW; r++) {
			BlockPos best = null;
			double bestDist = Double.MAX_VALUE;
			for (int i = -r; i <= r; i++) {
				for (int side = 0; side < 4; side++) {
					int x = target.getX() + (side == 0 ? i : side == 1 ? -i : side == 2 ? r : -r);
					int z = target.getZ() + (side == 0 ? -r : side == 1 ? r : i);
					if (!level.hasChunk(x >> 4, z >> 4)) {
						continue;
					}
					BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
					double d = p.distToCenterSqr(from);
					if (d < bestDist && safeSpot(level, p, rec) && !taken(level, job, p)) {
						bestDist = d;
						best = p;
					}
				}
			}
			if (best != null) {
				return best;
			}
		}
		return null;
	}

	/** Another builder stands there (or is on the way), or someone else does. */
	private static boolean taken(ServerLevel level, Job job, BlockPos p) {
		if (job == null) {
			return false;
		}
		for (Job j : jobs(level, job.cityId)) {
			if (j != job && j.stand != null && j.stand.distManhattan(p) <= 1) {
				return true;
			}
		}
		return !level.getEntitiesOfClass(LivingEntity.class, new AABB(p), e -> e.isAlive() && !e.isSpectator() && !e.getUUID().equals(job.worker)).isEmpty();
	}

	/**
	 * v0.16.2 (user): before {@code x} goes in, everyone standing inside the damage around it gets out -- villagers and
	 * mobs (builders too) are lifted onto the nearest safe spot; a player is never moved, so the block waits instead.
	 * False when the block must wait.
	 */
	private static boolean clearHole(ServerLevel level, CitySavedData.CityRecord rec, BlockPos x) {
		AABB around = new AABB(x.getX() - 2, x.getY() - ROOF_CHECK, x.getZ() - 2, x.getX() + 3, x.getY() + 2, x.getZ() + 3);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, around, e -> e.isAlive() && !e.isSpectator() && !e.isPassenger())) {
			BlockPos feet = e.blockPosition();
			if (!insideDamage(feet, rec)) {
				continue;
			}
			if (e instanceof Player) {
				if (feet.getX() == x.getX() && feet.getZ() == x.getZ() || x.getY() > feet.getY()) {
					return false;
				}
				continue; // level with their feet: a step to climb out on
			}
			if (e.getBbWidth() > 2.0f) {
				return false; // nobody lifts a giant
			}
			BlockPos out = liftSpot(level, feet, rec);
			if (out == null) {
				if (!e.getBoundingBox().intersects(new AABB(x))) {
					continue;
				}
				out = x.above(); // nowhere to go (a huge crater): it rises with the fill
				if (!level.getBlockState(out).getCollisionShape(level, out).isEmpty()) {
					return false;
				}
			}
			level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 0.3, e.getZ(), 6, 0.3, 0.2, 0.3, 0.02);
			e.teleportTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
			e.setDeltaMovement(Vec3.ZERO);
			e.fallDistance = 0f;
			level.playSound(null, out, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 0.6f, 1.2f);
			Job lifted = jobOf(level, e.getUUID());
			if (lifted != null) {
				lifted.hold = e.position();
				lifted.stand = out;
			}
		}
		return true;
	}

	/** The nearest safe spot to climb out to from {@code feet}. */
	private static BlockPos liftSpot(ServerLevel level, BlockPos feet, CitySavedData.CityRecord rec) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(feet.offset(-5, -2, -5), feet.offset(5, ROOF_CHECK, 5))) {
			double d = p.distSqr(feet);
			if (d < bestDist && safeSpot(level, p, rec)) {
				bestDist = d;
				best = p.immutable();
			}
		}
		return best != null ? best : rimSpot(level, rec, feet, Vec3.atBottomCenterOf(feet), null);
	}

	/** True if a player is inside the block space at {@code p} (a block is never rebuilt into someone). */
	private static boolean occupied(ServerLevel level, BlockPos p) {
		AABB box = new AABB(p);
		for (Player player : level.players()) {
			if (player.isAlive() && !player.isSpectator() && player.getBoundingBox().intersects(box)) {
				return true;
			}
		}
		return false;
	}

	private static void setPhase(Job job, Phase phase) {
		job.phase = phase;
		job.phaseTicks = 0;
		job.noProgress = 0;
		job.nearest = Double.MAX_VALUE;
	}

	private static boolean inReach(Villager v, BlockPos p, double reach) {
		return v.getEyePosition().distanceToSqr(Vec3.atCenterOf(p)) <= reach * reach;
	}

	private static boolean high(Villager v, BlockPos p) {
		double dx = p.getX() + 0.5 - v.getX();
		double dz = p.getZ() + 0.5 - v.getZ();
		return p.getY() > v.getY() + 3.0 && dx * dx + dz * dz <= 3.0 * 3.0;
	}

	// ---------------------------------------------------------------- walking and climbing

	private static void walk(ServerLevel level, Job job, CitySavedData.CityRecord rec, CitySavedData.DamageArea area, Villager v, long now) {
		if (job.stand == null || job.phaseTicks % 40 == 0 && !safeSpot(level, job.stand, rec)) {
			if (searches <= 0) {
				return; // next tick
			}
			searches--;
			job.stand = workSpot(level, job, rec, area, v.position());
			if (job.stand == null) {
				area.later.put(job.target.asLong(), now + 200); // nowhere safe to work it from yet
				job.target = null;
				if (++job.fails > 6) {
					area.stuck++;
					area.nextTry = now + 100;
					stop(job);
				}
				return;
			}
		}
		BlockPos stand = job.stand;
		Vec3 spot = Vec3.atBottomCenterOf(stand);
		double dist = v.position().distanceToSqr(spot);
		boolean there = dist < 0.8 * 0.8 && Math.abs(v.getY() - stand.getY()) < 0.6;
		boolean safeHere = job.phaseTicks % 5 == 0 && inReach(v, job.target, job.reach) && v.onGround() && safeSpot(level, v.blockPosition(), rec);
		if (dist < job.nearest - 1.0) {
			job.nearest = dist;
			job.noProgress = 0;
		} else {
			job.noProgress++;
		}
		boolean stuck = job.noProgress > NO_PROGRESS_TICKS || job.phaseTicks > CityConfig.repair().reachTimeoutTicks;
		if (stuck && !there && !safeHere) {
			callForHelp(level, job, v);
			return;
		}
		if (there || safeHere) {
			if (!safeHere) {
				v.setPos(spot.x, spot.y, spot.z); // only the spot's centre is sure to be in reach
			}
			arrive(v, job);
			return;
		}
		if (job.phaseTicks % 20 == 1) {
			carry(v, CityDamageTracker.wanted(level, CitySavedData.get(level), CityLocator.byId(level, job.cityId), job.target));
		}
		job.idle = Math.min(job.idle, STUCK_TICKS / 2); // a long way to walk isn't being stuck
		if (job.phaseTicks % 10 == 1) {
			v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(stand, 0.65f, 0));
			v.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(job.target));
		}
	}

	private static void arrive(Villager v, Job job) {
		freeze(v, job);
		job.fromHere = 0;
		job.cooldown = 4;
		setPhase(job, job.reach <= REACH && !inReach(v, job.target, REACH) && high(v, job.target) ? Phase.CLIMB : Phase.BUILD);
	}

	private static void climb(ServerLevel level, Job job, CitySavedData data, CitySavedData.CityRecord rec, CitySavedData.DamageArea area, Villager v,
			long now) {
		hold(v, job);
		if (job.phaseTicks % 8 != 0) {
			return;
		}
		if (inReach(v, job.target, REACH)) {
			job.reach = REACH;
			job.cooldown = 2;
			setPhase(job, Phase.BUILD);
			return;
		}
		BlockPos feet = v.blockPosition();
		boolean room = level.getBlockState(feet.above(2)).isAir() && CityDamageTracker.airish(level.getBlockState(feet)) && !rec.isPending(feet.getX(), feet.getY(), feet.getZ());
		if (!high(v, job.target) || job.scaffold.size() >= MAX_SCAFFOLD || !room) {
			area.later.put(job.target.asLong(), now + 100); // can't climb to it from here: try it from another spot later
			job.target = null;
			job.resume = ++job.fails <= 6;
			if (!job.resume) {
				area.stuck++;
			}
			setPhase(job, Phase.DESCEND);
			return;
		}
		job.hold = new Vec3(feet.getX() + 0.5, feet.getY() + 1.0, feet.getZ() + 0.5);
		v.teleportTo(job.hold.x, job.hold.y, job.hold.z);
		BlockState s = Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0).setValue(ScaffoldingBlock.BOTTOM, false);
		CityDamageTracker.suppressed(() -> level.setBlock(feet, s, Block.UPDATE_ALL));
		job.scaffold.add(feet);
		job.scaffoldsPlaced++;
		data.scaffolds().add(feet.asLong());
		data.setDirty();
		v.swing(InteractionHand.MAIN_HAND, true);
		level.playSound(null, feet, s.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.9f, 1.0f);
	}

	private static boolean descend(ServerLevel level, Job job, CitySavedData data, Villager v) {
		hold(v, job);
		if (job.scaffold.isEmpty()) {
			if (job.resume) {
				job.resume = false;
				job.stand = null;
				unfreeze(v);
				setPhase(job, Phase.WALK);
				return true;
			}
			return finish(level, job, data, v);
		}
		if (job.phaseTicks % 5 != 0) {
			return true;
		}
		BlockPos top = job.scaffold.remove(job.scaffold.size() - 1);
		if (level.getBlockState(top).is(Blocks.SCAFFOLDING)) {
			CityDamageTracker.suppressed(() -> level.setBlock(top, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
		}
		data.scaffolds().remove(top.asLong());
		data.setDirty();
		job.hold = new Vec3(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
		v.teleportTo(job.hold.x, job.hold.y, job.hold.z);
		return true;
	}

	private static boolean finish(ServerLevel level, Job job, CitySavedData data, Villager v) {
		removeScaffold(level, job, data, v);
		if (v != null) {
			unfreeze(v);
			putToolAway(v);
			Optional<GlobalPos> site = v.getBrain().getMemory(MemoryModuleType.JOB_SITE);
			site.ifPresent(g -> v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(g.pos(), 0.6f, 1)));
		}
		return false;
	}

	private static void removeScaffold(ServerLevel level, Job job, CitySavedData data, Villager v) {
		for (int i = job.scaffold.size() - 1; i >= 0; i--) {
			BlockPos p = job.scaffold.get(i);
			if (!level.isLoaded(p)) {
				continue; // cleanupScaffolds takes it down when the chunk is back
			}
			if (level.getBlockState(p).is(Blocks.SCAFFOLDING)) {
				CityDamageTracker.suppressed(() -> level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
			}
			data.scaffolds().remove(p.asLong());
		}
		if (v != null && !job.scaffold.isEmpty()) {
			BlockPos base = job.scaffold.get(0);
			v.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
		}
		job.scaffold.clear();
		data.setDirty();
	}

	private static void cleanupScaffolds(ServerLevel level, CitySavedData data) {
		if (data.scaffolds().isEmpty()) {
			return;
		}
		LongOpenHashSet owned = new LongOpenHashSet();
		Long2ObjectOpenHashMap<List<Job>> cities = JOBS.get(level.dimension());
		if (cities != null) {
			cities.values().forEach(jobs -> jobs.forEach(j -> j.scaffold.forEach(p -> owned.add(p.asLong()))));
		}
		for (long l : data.scaffolds().toLongArray()) {
			BlockPos p = BlockPos.of(l);
			if (owned.contains(l) || !level.isLoaded(p)) {
				continue;
			}
			if (level.getBlockState(p).is(Blocks.SCAFFOLDING)) {
				CityDamageTracker.suppressed(() -> level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
			}
			data.scaffolds().remove(l);
			data.setDirty();
		}
	}

	private static void freeze(Villager v, Job job) {
		v.getNavigation().stop();
		v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
		v.setNoAi(true);
		v.addTag(FROZEN_TAG);
		job.hold = v.position();
	}

	private static void unfreeze(Villager v) {
		v.setNoAi(false);
		v.removeTag(FROZEN_TAG);
	}

	private static void hold(Villager v, Job job) {
		if (job.hold != null && v.isNoAi()) {
			v.setPos(job.hold.x, job.hold.y, job.hold.z);
			v.setDeltaMovement(Vec3.ZERO);
		}
	}

	private static void holdTool(Villager v, CityLayout.Kind kind) {
		Item tool = kind == CityLayout.Kind.GROUND ? Items.IRON_SHOVEL : kind == CityLayout.Kind.ROAD ? Items.IRON_PICKAXE : Items.MACE;
		if (!v.getMainHandItem().is(tool)) {
			v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(tool));
			v.setDropChance(EquipmentSlot.MAINHAND, 0f);
		}
	}

	/** Puts the block it is about to place in its other hand (the client draws it in both arms), or nothing. */
	private static void carry(Villager v, BlockState state) {
		Item item = state == null || CityDamageTracker.isGround(state) ? Items.AIR : restored(state).getBlock().asItem();
		if (!v.getOffhandItem().is(item)) {
			v.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(item));
			v.setDropChance(EquipmentSlot.OFFHAND, 0f);
		}
	}

	private static void putToolAway(Villager v) {
		carry(v, null);
		ItemStack held = v.getMainHandItem();
		if (held.is(Items.MACE) || held.is(Items.IRON_SHOVEL) || held.is(Items.IRON_PICKAXE)) {
			v.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		}
	}

	private static void lookAt(Villager v, BlockPos p) {
		double dx = p.getX() + 0.5 - v.getX();
		double dz = p.getZ() + 0.5 - v.getZ();
		double dy = p.getY() + 0.5 - v.getEyeY();
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		v.setYRot(yaw);
		v.setYHeadRot(yaw);
		v.setYBodyRot(yaw);
		v.setXRot(Math.max(-60f, Math.min(60f, pitch)));
	}

	/** A shovelful in an arc from the builder to where it lands. */
	private static void throwEarth(ServerLevel level, Villager v, BlockPos to, BlockState state) {
		Vec3 a = v.getEyePosition(), b = Vec3.atCenterOf(to);
		double up = 0.6 + a.distanceTo(b) * 0.12;
		BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, state);
		for (int i = 1; i <= 7; i++) {
			double t = i / 8.0;
			Vec3 p = a.lerp(b, t);
			level.sendParticles(dust, p.x, p.y + Math.sin(t * Math.PI) * up, p.z, 2, 0.08, 0.08, 0.08, 0.0);
		}
	}

	/** Rebuilds one block (empty block entity, effects, no-drop window). {@code by} swings its hammer if present. */
	public static void place(ServerLevel level, CityArea city, CitySavedData data, BlockPos pos, BlockState state, Villager by) {
		CityDamageTracker.suppressed(() -> level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
		BlockEntity be = level.getBlockEntity(pos);
		if (be instanceof Container c) {
			c.clearContent(); // containers always come back empty: no loot is ever re-rolled
		}
		data.removeDamage(city.id(), pos);
		data.markRepaired(pos, level.getGameTime() + CityConfig.repair().noDropTicks);
		level.playSound(null, pos, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8f, 0.85f + level.random.nextFloat() * 0.2f);
		if (!state.isAir() && state.getFluidState().isEmpty()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10,
					0.3, 0.3, 0.3, 0.05);
		}
		if (!CityDamageTracker.isGround(state)) {
			level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.5);
		}
		if (by != null) {
			by.swing(InteractionHand.MAIN_HAND, true);
		}
	}

	// ---------------------------------------------------------------- the staff

	/** Every 10 s: who is alive, who is missing, and which relief builders can go home. */
	private static void checkStaff(ServerLevel level, CityArea city, CitySavedData data, CitySavedData.CityRecord rec, List<Villager> workers, long now) {
		for (Villager v : workers) {
			CitySavedData.Builder b = rec.builders.computeIfAbsent(v.getUUID(), id -> new CitySavedData.Builder(id, v.getTags().contains(RELIEF_TAG), 0));
			b.lastPos = v.blockPosition().asLong();
			b.missed = 0;
		}
		rec.builders.values().removeIf(b -> {
			if (level.getEntity(b.id) instanceof Villager v && isBuilder(v)) {
				b.idle = jobOf(level, b.id) == null ? b.idle + 1 : 0;
				if (b.relief && b.idle >= (rec.areas.isEmpty() ? 1 : 6)) {
					level.sendParticles(ParticleTypes.CLOUD, v.getX(), v.getY() + 0.8, v.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
					v.discard(); // the big repair is done: the relief crew goes home
					return true;
				}
				return false;
			}
			// not here although the place where it was last seen is loaded: gone for good (it may be in an unloaded chunk otherwise)
			return level.isPositionEntityTicking(BlockPos.of(b.lastPos)) && ++b.missed >= 3;
		});
		data.setDirty();
		CityConfig.Repair cfg = CityConfig.repair();
		// (the builders of a big City who are too far away to be villagers right now count as well)
		long staff = Math.max(rec.builders.values().stream().filter(b -> !b.relief).count(), com.projecthero.mod.city.big.Citizens.builders(level, city.id()));
		if (staff >= buildersFor(city) || rec.lastHire < 0) {
			rec.lastHire = now; // the clock only runs while the City is short of builders
			return;
		}
		if (now - rec.lastHire < (rec.areas.isEmpty() ? cfg.hireDelayTicks : cfg.hireDelayDamagedTicks)) {
			return;
		}
		rec.lastHire = now;
		Villager hired = hireAt(level, city);
		if (hired == null) { // every bench is taken: this one shares
			hired = bench(level, city, PoiManager.Occupancy.ANY).map(b -> spotBeside(level, b)).map(s -> newBuilder(level, s, null)).orElse(null);
		}
		if (hired != null) {
			rec.builders.put(hired.getUUID(), new CitySavedData.Builder(hired.getUUID(), false, hired.blockPosition().asLong()));
			com.projecthero.mod.ProjectHeroMod.LOGGER.info("[City] the depot hired a Repair Worker at {}", hired.blockPosition());
		}
	}

	/** A relief builder arrives on a street near {@code work}. */
	private static void callIn(ServerLevel level, CityArea city, CitySavedData data, CitySavedData.CityRecord rec, BlockPos work) {
		for (int i = 0; i < 24; i++) {
			double angle = level.random.nextDouble() * Math.PI * 2;
			int r = 14 + level.random.nextInt(14);
			int x = work.getX() + (int) (Math.cos(angle) * r), z = work.getZ() + (int) (Math.sin(angle) * r);
			if (!level.hasChunk(x >> 4, z >> 4) || !city.reaches(x, z)) {
				continue;
			}
			BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			if (Math.abs(p.getY() - city.layout().streetLevel(x, z)) > 6 || !safeSpot(level, p, rec) || !level.isPositionEntityTicking(p)) {
				continue;
			}
			Villager v = newBuilder(level, p, RELIEF_TAG);
			if (v != null) {
				rec.builders.put(v.getUUID(), new CitySavedData.Builder(v.getUUID(), true, p.asLong()));
				data.setDirty();
			}
			return;
		}
	}

	private static Optional<BlockPos> bench(ServerLevel level, CityArea city, PoiManager.Occupancy occupancy) {
		// loaded chunks only: asking about the others reads them from the disk
		BoundingBox b = city.bounds();
		for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
			for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
				if (level.hasChunk(cx, cz)) {
					Optional<BlockPos> found = level.getPoiManager().getInChunk(h -> h.is(CityBlocks.REPAIR_BENCH_POI), new ChunkPos(cx, cz), occupancy)
							.map(PoiRecord::getPos).filter(city::contains).findFirst();
					if (found.isPresent()) {
						return found;
					}
				}
			}
		}
		return Optional.empty();
	}

	private static BlockPos spotBeside(ServerLevel level, BlockPos b) {
		for (BlockPos p : BlockPos.betweenClosed(b.offset(-2, -1, -2), b.offset(2, 1, 2))) {
			if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
					&& level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
				return p.immutable();
			}
		}
		return null;
	}

	private static Villager newBuilder(ServerLevel level, BlockPos spot, String tag) {
		Villager v = EntityType.VILLAGER.create(level);
		if (v == null) {
			return null;
		}
		v.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
		v.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), MobSpawnType.EVENT, null);
		v.setVillagerData(v.getVillagerData().setProfession(CityBlocks.REPAIR_WORKER).setLevel(1));
		v.setVillagerXp(1); // keeps the profession without a bench of its own
		v.refreshBrain(level); // its job behaviours are built for the profession
		if (tag != null) {
			v.addTag(tag);
		}
		level.addFreshEntity(v);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 1.0, v.getZ(), 10, 0.4, 0.6, 0.4, 0.02);
		return v;
	}

	/** Spawns a Repair Worker at a free Repair Bench in {@code city} and gives it that bench. Null if there is none. */
	public static Villager hireAt(ServerLevel level, CityArea city) {
		BlockPos b = bench(level, city, PoiManager.Occupancy.HAS_SPACE).orElse(null);
		BlockPos spot = b == null ? null : spotBeside(level, b);
		Villager v = spot == null ? null : newBuilder(level, spot, null);
		if (v != null) {
			level.getPoiManager().take(h -> h.is(CityBlocks.REPAIR_BENCH_POI), (h, p) -> p.equals(b), b, 1);
			v.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), b));
		}
		return v;
	}

	// ---------------------------------------------------------------- hooks

	/** {@code CityBlockDropMixin}: true if a block popping drops at {@code pos} was rebuilt recently (drops nothing). */
	public static boolean suppressDrop(Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel sl) || !CityLocator.isCityChunk(sl, ChunkPos.asLong(pos))) {
			return false;
		}
		CitySavedData data = CitySavedData.get(sl);
		return data.hasNoDropEntries() && data.noDropAt(pos, sl.getGameTime());
	}

	/** Entity load: a worker frozen by a job that no longer exists (server restart) gets its AI back. */
	static void onVillagerLoad(Villager v, ServerLevel level) {
		if (jobOf(level, v.getUUID()) == null) {
			if (v.getTags().contains(FROZEN_TAG)) {
				unfreeze(v);
				putToolAway(v);
			} else if (isBuilder(v)) {
				putToolAway(v);
			}
		}
	}

	/** A builder died: the City's count goes down at once, and its area is free for the next one. */
	static void onVillagerDeath(Villager v, ServerLevel level) {
		if (v.getVillagerData().getProfession() == CityBlocks.REPAIR_WORKER) {
			CitySavedData data = CitySavedData.get(level);
			for (CitySavedData.CityRecord rec : data.allCities()) {
				if (rec.builders.remove(v.getUUID()) != null) {
					data.setDirty();
				}
			}
		}
	}

	/** The repair board line the Repair Bench shows. */
	public static Component statusLine(ServerLevel level, BlockPos pos) {
		CityArea city = CityLocator.cityAround(level, pos);
		if (city == null) {
			return Component.translatable("block.projecthero.repair_bench.no_city").withStyle(ChatFormatting.GRAY);
		}
		Stats s = stats(level, city);
		if (s.blocksLeft() == 0) {
			return Component.translatable("block.projecthero.repair_bench.clear", s.buildersAlive(), s.repairsFinished()).withStyle(ChatFormatting.GREEN);
		}
		return Component.translatable(s.atWork().isEmpty() ? "block.projecthero.repair_bench.pending" : "block.projecthero.repair_bench.working",
				s.blocksLeft(), s.groundLeft(), s.roadLeft(), s.buildingLeft(), s.atWork().size(), s.buildersAlive())
				.withStyle(s.atWork().isEmpty() ? ChatFormatting.YELLOW : ChatFormatting.GOLD);
	}

	public static void clearSessionState() {
		JOBS.clear();
		RESTING.clear();
		JOINING.clear();
	}
}
