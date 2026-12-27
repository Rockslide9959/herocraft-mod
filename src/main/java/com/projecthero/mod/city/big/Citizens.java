package com.projecthero.mod.city.big;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityBlocks;
import com.projecthero.mod.city.CityConfig;
import com.projecthero.mod.city.CityCops;
import com.projecthero.mod.city.CityRepair;
import com.projecthero.mod.city.CityServices;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.Crimes;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 3: the people of the big Cities. Everybody has a name, a home, usually a job, and a day of their own
 * ({@link DayPlan}).
 *
 * <p><b>Near a player</b> a citizen is a real villager, and {@link #steer} walks them along the pavements to wherever
 * their day says. <b>Far away</b> they are only a record: where they are follows from the clock, so somebody who left for
 * work across town arrives on time although nobody was there to see it, and costs the server nothing on the way.
 *
 * <p><b>Nobody is ever there twice.</b> A villager carries a tag with its City, its number and how many times it has been
 * put into the world. Whatever turns up from an old chunk with a smaller count is an old copy, and goes.
 */
public final class Citizens extends SavedData {
	private static final String FILE = "projecthero_citizens";
	private static final SavedData.Factory<Citizens> FACTORY = new SavedData.Factory<>(Citizens::new, Citizens::load, null);
	private static final String TAG = "projecthero_citizen:";
	private static final int SLICES = 20;
	private static final int HOUR = 1000;

	/** One City's people. */
	public static final class Town {
		public final long id;
		private final List<Citizen> people = new ArrayList<>();
		private final Map<Integer, Citizen> byId = new HashMap<>();
		private int nextId;
		private long lastHour = Long.MIN_VALUE;
		/** 0 to 1. Deaths and crimes take from it, quiet days give it back; a safe City fills up faster. */
		private double safety = CityOffice.SAFE;
		private int births;
		private int movedIn;
		private int deaths;

		private Town(long id) {
			this.id = id;
		}

		public List<Citizen> people() {
			return people;
		}

		public double safety() {
			return safety;
		}

		/** Something happened that makes the City feel safer, or less safe. */
		void feel(double by) {
			safety = Math.clamp(safety + by, 0, 1);
		}

		public int births() {
			return births;
		}

		public int movedIn() {
			return movedIn;
		}

		public int deaths() {
			return deaths;
		}

		private Citizen add() {
			Citizen c = new Citizen(nextId++);
			people.add(c);
			byId.put(c.id, c);
			return c;
		}
	}

	private record Live(Town town, CityPlan plan, CityPlaces places, Citizen who) {
	}

	private static final Map<UUID, Live> LIVE = new ConcurrentHashMap<>();

	/** Part 7: something that makes everybody drop what they are doing: off to the shelters, or to the square to celebrate. */
	private record Drill(boolean party, BlockPos at, double reach, long until, int no) {
	}

	private static final Map<Long, Drill> DRILLS = new ConcurrentHashMap<>();
	private static int drills;

	/** The sirens go: to the metro stations, or home, until {@link #calm}. */
	public static void shelter(long city, BlockPos at, double reach) {
		DRILLS.put(city, new Drill(false, at.immutable(), reach, Long.MAX_VALUE, ++drills));
	}

	/** It is over: back to their own day. */
	public static void calm(long city) {
		DRILLS.remove(city);
	}

	/** Out on the street and together: the City has won. */
	public static void celebrate(ServerLevel level, long city, BlockPos at, int ticks) {
		DRILLS.put(city, new Drill(true, at.immutable(), 90, level.getGameTime() + ticks, ++drills));
	}

	/** Is this one on the way to a shelter, or down there? (tests, films) */
	public static boolean sheltered(Citizen c) {
		return c.shelter != null;
	}

	private static Drill drill(ServerLevel level, Town t, Citizen c, double x, double z) {
		Drill d = DRILLS.isEmpty() || c.officer || c.profession == CityBlocks.CITY_COP || c.profession == CityBlocks.REPAIR_WORKER ? null : DRILLS.get(t.id);
		if (d != null && level.getGameTime() > d.until) {
			DRILLS.remove(t.id);
			return null;
		}
		return d == null || Math.hypot(x - d.at.getX(), z - d.at.getZ()) > d.reach ? null : d;
	}

	/** Where they go in a drill, or null if there is nowhere to go: then they go on as they were. */
	private static DayPlan.Part drillPart(ServerLevel level, Villager v, Live l, Drill d) {
		Citizen c = l.who;
		Citizen.Walk w = c.walk;
		if (w.drill == d.no) {
			return w.drillPart;
		}
		w.drill = d.no;
		w.drillPart = null;
		if (d.party) {
			for (int i = 0; i < 8 && w.drillPart == null; i++) {
				double a = c.id * 2.399 + i;
				double r = 5 + Math.floorMod(c.id * 7 + i * 3, 12);
				BlockPos p = com.projecthero.mod.crime.CrimeVillages.groundAt(level, d.at.getX() + (int) (Math.cos(a) * r), d.at.getZ() + (int) (Math.sin(a) * r), d.at.getY(), 2);
				if (p != null) {
					w.drillPart = new DayPlan.Part(DayPlan.Doing.PARK, 0, -2, p, null, null);
				}
			}
			return w.drillPart;
		}
		CityPlaces.Spot best = null;
		double least = 120 * 120;
		for (CityPlaces.Spot s : l.places.outings.get(CityPlaces.Outing.SHELTER)) {
			double far = s.pos().distSqr(v.blockPosition());
			if (far < least) {
				least = far;
				best = s;
			}
		}
		if (best != null) {
			int lot = best.lot();
			List<CityPlaces.Spot> all = l.places.outings.get(CityPlaces.Outing.SHELTER).stream().filter(s -> s.lot() == lot).toList();
			w.drillPart = new DayPlan.Part(DayPlan.Doing.SHOP, 0, lot, all.get(Math.floorMod(c.id, all.size())).pos(), null, null);
		} else if (c.homeStand != null && c.homeStand.distSqr(v.blockPosition()) < 130 * 130) {
			w.drillPart = new DayPlan.Part(DayPlan.Doing.HOME, 0, c.homeLot, c.homeStand, null, null);
		}
		return w.drillPart;
	}

	/** In the shelter or at the feast. True if they are gone below. */
	private static void inDrill(ServerLevel level, Villager v, Live l, Drill d, DayPlan.Part part) {
		Citizen c = l.who;
		if ((level.getGameTime() + c.id * 7L) % 40 != 0) {
			return;
		}
		if (d.party) {
			v.getLookControl().setLookAt(d.at.getX() + 0.5, d.at.getY() + 6, d.at.getZ() + 0.5);
			if (v.onGround() && level.random.nextInt(3) == 0) {
				v.getJumpControl().jump();
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 2, v.getZ(), 3, 0.3, 0.2, 0.3, 0);
			}
		} else if (part.doing() != DayPlan.Doing.HOME && mayGo(v) && level.getEntitiesOfClass(Villager.class, v.getBoundingBox().inflate(9, 3, 9)).size() > 9) {
			snapshot(level, c, v); // further down the platform: there is room for everybody
			c.real = false;
			c.shelter = v.blockPosition();
			LIVE.remove(c.uuid);
			v.discard();
		}
	}
	/** Villagers to look at once the tick is over: taking one out of the world while it is just coming in is not safe. */
	private static final ArrayDeque<Villager> ARRIVED = new ArrayDeque<>();

	private final Map<Long, Town> towns = new HashMap<>();

	private Citizens() {
	}

	public static Citizens get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, FILE);
	}

	public static boolean active() {
		return CityConfig.get().bigCity.villagerLives;
	}

	/** The people of a City, or null if nobody has been near it yet. */
	public Town town(long city) {
		return towns.get(city);
	}

	/** How many people a City is meant to have. */
	public static int full(CityPlan p) {
		return (int) Math.round(CityPlan.people * (p.size / 600.0) * (p.size / 600.0));
	}

	/** The same with the police officers players have paid for. */
	public static int full(ServerLevel level, CityPlan p) {
		return full(p) + CityLedger.get(level).book(p.id()).officers;
	}

	// ---------------------------------------------------------------- saving

	static Citizens load(CompoundTag t, HolderLookup.Provider reg) {
		Citizens d = new Citizens();
		for (Tag x : t.getList("Towns", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			Town town = new Town(c.getLong("Id"));
			town.nextId = c.getInt("Next");
			town.lastHour = c.getLong("Hour");
			town.safety = c.getDouble("Safety");
			town.births = c.getInt("Births");
			town.movedIn = c.getInt("MovedIn");
			town.deaths = c.getInt("Deaths");
			for (Tag y : c.getList("People", Tag.TAG_COMPOUND)) {
				Citizen who = Citizen.load((CompoundTag) y);
				town.people.add(who);
				town.byId.put(who.id, who);
			}
			d.towns.put(town.id, town);
		}
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
		ListTag list = new ListTag();
		for (Town town : towns.values()) {
			CompoundTag c = new CompoundTag();
			c.putLong("Id", town.id);
			c.putInt("Next", town.nextId);
			c.putLong("Hour", town.lastHour);
			c.putDouble("Safety", town.safety);
			c.putInt("Births", town.births);
			c.putInt("MovedIn", town.movedIn);
			c.putInt("Deaths", town.deaths);
			ListTag people = new ListTag();
			town.people.forEach(p -> people.add(p.save()));
			c.put("People", people);
			list.add(c);
		}
		t.put("Towns", list);
		return t;
	}

	// ---------------------------------------------------------------- events

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(Citizens::tick);
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof Villager v && !LIVE.containsKey(v.getUUID()) && (tagOf(v) != null || BigCities.at(level, v.blockPosition()) != null)) {
				ARRIVED.add(v);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
			if (e instanceof Villager v) {
				left(level, v);
			}
		});
		Crimes.addListener((level, crime) -> {
			CityPlan p = BigCities.at(level, crime.center());
			Town t = p == null || !active() ? null : get(level).town(p.id());
			if (t != null) {
				t.safety = Math.max(0, t.safety - 0.01);
			}
		});
	}

	private static void tick(MinecraftServer server) {
		for (int n = ARRIVED.size(); n > 0; n--) {
			Villager v = ARRIVED.poll();
			if (active() && v.isAlive() && v.level() instanceof ServerLevel level) {
				arrived(level, v);
			}
		}
		if (!active()) {
			return;
		}
		for (ServerLevel level : server.getAllLevels()) {
			CitySites sites = CitySites.of(level);
			if (sites == null || level.players().isEmpty()) {
				continue;
			}
			for (CityPlan p : sites.known()) {
				run(level, p, server.getTickCount());
			}
		}
	}

	private static double toCity(ServerLevel level, CityPlan p) {
		double best = Double.MAX_VALUE;
		for (ServerPlayer pl : level.players()) {
			best = Math.min(best, Math.max(Math.abs(pl.getX() - p.cx), Math.abs(pl.getZ() - p.cz)) - p.half);
		}
		return best;
	}

	private static void run(ServerLevel level, CityPlan p, int tick) {
		boolean near = toCity(level, p) < 200;
		Citizens data = get(level);
		Town town = data.towns.get(p.id());
		if (town == null && !near) {
			return;
		}
		CityPlaces places = CityPlaces.of(p);
		if (places == null) {
			return;
		}
		if (town == null) {
			town = found(p, places, level.getGameTime());
			data.towns.put(town.id, town);
			data.setDirty();
			ProjectHeroMod.LOGGER.info("[City] {} people live in the City at {} {}", town.people.size(), p.cx, p.cz);
		}
		if (level.getGameTime() - town.lastHour >= HOUR || town.lastHour > level.getGameTime()) {
			town.lastHour = level.getGameTime();
			hour(level, p, places, town);
			data.setDirty();
		}
		if (near) {
			for (int i = tick % SLICES; i < town.people.size(); i += SLICES) {
				look(level, p, places, town, town.people.get(i));
			}
			if (tick % 200 == 0) {
				CityMap.of(p); // drawn by the time somebody opens the City Table
				data.setDirty();
			}
		}
	}

	// ---------------------------------------------------------------- the first people, newcomers, births

	static Town found(CityPlan p, CityPlaces places, long now) {
		Town t = new Town(p.id());
		t.lastHour = now;
		Rng rng = new Rng(p.id() * 31 + 17);
		int n = full(p);
		// whole households: a few beds in each building, one surname to a house
		Map<Integer, List<CityPlaces.Home>> by = new java.util.LinkedHashMap<>();
		places.homes.forEach(h -> by.computeIfAbsent(h.lot(), k -> new ArrayList<>()).add(h));
		List<CityPlaces.Home> beds = new ArrayList<>();
		for (int round = 0; beds.size() < 2 * n && round < 400; round++) {
			boolean any = false;
			for (List<CityPlaces.Home> h : by.values()) {
				for (int k = 0; k < 2 && round * 2 + k < h.size(); k++) {
					beds.add(h.get(round * 2 + k));
					any = true;
				}
			}
			if (!any) {
				break;
			}
		}
		int jobs = Math.min(places.jobs.size(), n - n / 10 - n / 20); // the rest are children, and people who have retired
		for (int i = 0; i < n; i++) {
			Citizen c = t.add();
			c.uuid = new UUID(Rng.mix(p.id() + i * 2L), Rng.mix(p.id() * 17 + i * 2L + 1) & 0x3fffffffffffffffL | 0x8000000000000000L);
			c.first = rng.below(CitizenNames.firsts());
			c.last = rng.below(CitizenNames.lasts());
			if (i < jobs) {
				c.job(places.jobs.get(i));
			} else if (i >= n - n / 10) {
				c.born = now - rng.below(20000);
			}
			CityPlaces.Home best = null;
			double least = Double.MAX_VALUE;
			for (int k = 0; k < 8 && !beds.isEmpty(); k++) { // some live round the corner from work, some at the other end of town
				CityPlaces.Home h = beds.get(rng.below(beds.size()));
				double far = CityPlaces.quiet(p, h.stand()) * p.half / 3 + (c.jobStand == null ? 0 : Math.sqrt(h.stand().distSqr(c.jobStand)));
				if (far < least) {
					least = far;
					best = h;
				}
			}
			if (best != null) {
				beds.remove(best);
				c.home(best);
				family(p, t, c);
			}
		}
		return t;
	}

	private static boolean family(CityPlan p, Town t, Citizen c) {
		String type = c.homeLot < 0 ? "" : p.lots.get(c.homeLot).type();
		if (!type.contains("house") && !type.equals("villa")) {
			return false;
		}
		for (Citizen o : t.people) {
			if (o != c && o.homeLot == c.homeLot) {
				c.last = o.last;
				return true;
			}
		}
		return false;
	}

	private static CityPlaces.Home freeHome(CityPlaces places, Town t, int lot) {
		Set<BlockPos> taken = new HashSet<>();
		t.people.forEach(c -> taken.add(c.bed));
		List<CityPlaces.Home> free = places.homes.stream().filter(h -> !taken.contains(h.bed()) && (lot < 0 || h.lot() == lot)).toList();
		return free.isEmpty() ? null : free.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(free.size()));
	}

	/** The most needed job nobody has. */
	private static CityPlaces.Job freeJob(CityPlaces places, Town t) {
		Set<BlockPos> taken = new HashSet<>();
		t.people.forEach(c -> taken.add(c.site));
		for (CityPlaces.Job j : places.jobs) {
			if (!taken.contains(j.site())) {
				return j;
			}
		}
		return null;
	}

	/** Every hour of the day: a City that lost people fills up again, with newcomers by train and children. */
	private static void hour(ServerLevel level, CityPlan p, CityPlaces places, Town t) {
		CityLedger.Book book = CityLedger.get(level).book(p.id());
		CityLights.light(level, p, book);
		// it settles where its police can keep it
		double rest = Math.min(1, CityOffice.SAFE + CityOffice.SAFE_OFFICER * book.officers) - com.projecthero.mod.city.lair.Lairs.fear(level, p.id());
		t.safety = t.safety < rest ? Math.min(rest, t.safety + 0.1 / 24) : Math.max(rest, t.safety - 0.05 / 24);
		if (t.people.stream().filter(c -> c.officer).count() < book.officers) {
			hire(level, p, places, t, 1); // one of them died
			return;
		}
		int missing = full(level, p) - t.people.size();
		if (missing <= 0) {
			return;
		}
		double chance = Math.min(1, (0.2 + missing / 40.0) * (0.3 + 0.7 * t.safety / CityOffice.SAFE));
		if (level.random.nextDouble() < chance) {
			welcome(level, p, places, t, level.random.nextInt(3) == 0);
		}
	}

	/** Police officers somebody paid for: they come by train and walk the avenues all day. */
	static void hire(ServerLevel level, CityPlan p, CityPlaces places, Town t, int n) {
		for (int i = 0; i < n; i++) {
			Citizen c = welcome(level, p, places, t, false);
			if (c == null) {
				return;
			}
			c.job(null);
			c.officer = true;
			c.profession = CityBlocks.CITY_COP;
			for (CityPlaces.Job j : places.jobs) {
				if (j.profession() == CityBlocks.CITY_COP) {
					c.jobLot = j.lot();
					c.jobStand = j.stand();
				}
			}
		}
	}

	static Citizen welcome(ServerLevel level, CityPlan p, CityPlaces places, Town t, boolean child) {
		long now = level.getGameTime();
		Citizen parent = null;
		CityPlaces.Home home = null;
		if (child) {
			List<Citizen> grown = t.people.stream().filter(c -> !c.child(now) && c.homeLot >= 0).toList();
			for (int k = 0; k < 8 && home == null && !grown.isEmpty(); k++) {
				parent = grown.get(level.random.nextInt(grown.size()));
				home = freeHome(places, t, parent.homeLot);
			}
		}
		if (home == null) {
			parent = null;
			home = freeHome(places, t, -1);
		}
		if (home == null) {
			return null;
		}
		CityPlaces.Job job = parent == null ? freeJob(places, t) : null;
		Citizen c = t.add();
		c.uuid = UUID.randomUUID();
		c.first = level.random.nextInt(CitizenNames.firsts());
		c.last = level.random.nextInt(CitizenNames.lasts());
		c.home(home);
		if (parent != null) {
			c.last = parent.last;
			c.born = now;
			t.births++;
			CityLedger.note(level, p.id(), CityLedger.Entry.BORN);
		} else {
			c.job(job);
			family(p, t, c);
			long at = level.getDayTime() + 200;
			int time = (int) (at % DayPlan.DAY);
			if (time > 11000) { // the last train has gone: tomorrow morning
				at += DayPlan.DAY - time + 500;
			}
			c.arriveDay = at / DayPlan.DAY;
			c.arriveAt = (int) (at % DayPlan.DAY);
			t.movedIn++;
			CityLedger.note(level, p.id(), CityLedger.Entry.MOVED_IN);
		}
		get(level).setDirty();
		return c;
	}

	// ---------------------------------------------------------------- record or villager

	private static DayPlan dayOf(CityPlaces places, Citizen c, long day, long now) {
		if (c.plan != null && c.plan.day == day) {
			return c.plan;
		}
		if (c.planning == null) {
			boolean child = c.child(now);
			int arriving = c.arriveDay == day ? c.arriveAt : c.arriveDay > day ? DayPlan.DAY : -1;
			c.planning = CompletableFuture.supplyAsync(() -> DayPlan.make(places, c, child, day, arriving), net.minecraft.Util.backgroundExecutor());
			return null;
		}
		if (!c.planning.isDone()) {
			return null;
		}
		try {
			c.plan = c.planning.join();
		} catch (RuntimeException e) {
			ProjectHeroMod.LOGGER.error("[City] can't plan {}'s day", c.name(), e);
		}
		c.planning = null;
		return c.plan != null && c.plan.day == day ? c.plan : null;
	}

	private static double nearestPlayer(ServerLevel level, double x, double z) {
		double best = Double.MAX_VALUE;
		for (ServerPlayer p : level.players()) {
			best = Math.min(best, Math.hypot(p.getX() - x, p.getZ() - z));
		}
		return best;
	}

	private static int simulated(ServerLevel level) {
		return level.getServer().getPlayerList().getSimulationDistance() * 16;
	}

	/** Once a second for everybody: is this one a villager, and should they be? */
	private static void look(ServerLevel level, CityPlan p, CityPlaces places, Town t, Citizen c) {
		long now = level.getGameTime();
		if (c.away > 0) { // in somebody's cell: nowhere to be seen until they are let out, or get out by themselves
			if (now < c.away) {
				return;
			}
			c.away = 0;
		}
		DayPlan plan = dayOf(places, c, level.getDayTime() / DayPlan.DAY, now);
		if (!c.child(now) && c.site == null && !c.officer && c.born >= 0 && (now / SLICES) % 30 == 0) {
			c.job(freeJob(places, t)); // grown up
		}
		if (c.real) {
			if (!(level.getEntity(c.uuid) instanceof Villager v)) {
				// its chunk is gone, and with it the villager: from here on the clock says where they are
				if (c.missingSince < 0) {
					c.missingSince = now;
				} else if (now - c.missingSince > 200) {
					c.real = false;
					c.missingSince = -1;
					LIVE.remove(c.uuid);
				}
				return;
			}
			c.missingSince = -1;
			double far = nearestPlayer(level, v.getX(), v.getZ());
			c.pace = c.profession == CityBlocks.CITY_COP || c.profession == CityBlocks.REPAIR_WORKER || v.getTarget() != null ? 1 : far < 24 ? 1 : far < 56 ? 2 : 3;
			remember(level, p, c, v);
			if (now - c.bodyAt > 2400) {
				snapshot(level, c, v);
			}
			// (a builder stays as long as the place is awake; standing in land that is asleep nobody could go on with their day)
			if ((!level.isPositionEntityTicking(v.blockPosition())
					|| c.profession != CityBlocks.REPAIR_WORKER && nearestPlayer(level, v.getX(), v.getZ()) > Math.min(160, simulated(level) - 16)) && mayGo(v)) {
				snapshot(level, c, v);
				c.real = false;
				LIVE.remove(c.uuid);
				v.discard();
			}
			return;
		}
		if (plan == null) {
			return;
		}
		int time = (int) (level.getDayTime() % DayPlan.DAY);
		BlockPos at = plan.whereAt(time);
		if (at != null) {
			Drill d = drill(level, t, c, at.getX(), at.getZ());
			if (d != null && !d.party) {
				return; // whoever nobody has seen yet stays indoors while the sirens go
			}
		}
		if (c.shelter != null) { // up again, not all at once
			if (DRILLS.get(t.id) instanceof Drill d && !d.party || (now / SLICES + c.id) % 14 != 0) {
				return;
			}
			CityPlaces.Stairs up = places.stairsAbove(c.shelter);
			BlockPos out = up == null ? c.shelter : up.steps().get(0); // at the top of the stairs: they are narrow
			at = level.isPositionEntityTicking(out) ? out : at;
			c.shelter = null;
		}
		if (at == null || !level.isPositionEntityTicking(at)) {
			return;
		}
		// (a builder is there wherever the City is awake: repairs look for builders among the villagers)
		if (c.profession == CityBlocks.REPAIR_WORKER || nearestPlayer(level, at.getX(), at.getZ()) < Math.min(128, simulated(level) - 40)) {
			appear(level, p, places, t, c, plan, time, at);
		}
	}

	private static boolean mayGo(Villager v) {
		return !v.isTrading() && !v.isPassenger() && !v.isLeashed() && v.getTarget() == null && !v.getTags().contains(CrimeAI.VICTIM_TAG);
	}

	private static void snapshot(ServerLevel level, Citizen c, Villager v) {
		CompoundTag t = new CompoundTag();
		v.saveWithoutId(t);
		for (String k : new String[] {"SleepingX", "SleepingY", "SleepingZ", "Passengers"}) {
			t.remove(k);
		}
		c.body = t;
		c.bodyAt = level.getGameTime();
	}

	private static BlockPos room(ServerLevel level, BlockPos at) {
		for (int r = 0; r <= 2; r++) {
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -1, -r), at.offset(r, 1, r))) {
				if (level.getBlockState(p).getFluidState().isEmpty() && level.getBlockState(p.below()).getFluidState().isEmpty()
						&& !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()
						&& level.noCollision(EntityType.VILLAGER.getDimensions().makeBoundingBox(p.getX() + 0.5, p.getY() + 0.52, p.getZ() + 0.5))) {
					return p.immutable();
				}
			}
		}
		return null;
	}

	private static Villager appear(ServerLevel level, CityPlan p, CityPlaces places, Town t, Citizen c, DayPlan plan, int time, BlockPos at) {
		BlockPos spot = room(level, at);
		Villager v = spot == null ? null : EntityType.VILLAGER.create(level);
		if (v == null) {
			return null;
		}
		long now = level.getGameTime();
		boolean fresh = c.body == null;
		if (!fresh) {
			v.load(c.body);
		}
		v.setUUID(c.uuid);
		v.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, (c.id * 73 + time) % 360, 0);
		v.setDeltaMovement(Vec3.ZERO);
		if (fresh) {
			v.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), MobSpawnType.STRUCTURE, null);
			v.setVillagerData(v.getVillagerData().setType(VillagerType.byBiome(level.getBiome(spot))));
		}
		if (c.child(now)) {
			v.setAge((int) (now - c.born) - 24000);
		} else if (v.isBaby()) {
			v.setAge(0);
		}
		if (!v.isBaby() && c.profession != VillagerProfession.NONE && v.getVillagerData().getProfession() == VillagerProfession.NONE) {
			v.setVillagerData(v.getVillagerData().setProfession(c.profession));
			v.setVillagerXp(Math.max(1, v.getVillagerXp())); // (without any, the job would be lost again before the workplace is found)
		}
		v.setPersistenceRequired();
		v.refreshBrain(level);
		c.serial++;
		mark(v, t, c);
		c.real = true;
		c.missingSince = -1;
		c.walk = new Citizen.Walk();
		LIVE.put(c.uuid, new Live(t, p, places, c));
		remember(level, p, c, v);
		if (!level.addFreshEntity(v)) {
			c.real = false;
			LIVE.remove(c.uuid);
			return null;
		}
		if (plan.at(time).doing() == DayPlan.Doing.HOME && level.isNight() && c.bed != null && level.getBlockState(c.bed).getBlock() instanceof BedBlock
				&& !level.getBlockState(c.bed).getValue(BedBlock.OCCUPIED)) {
			v.startSleeping(c.bed);
			v.getBrain().setMemory(MemoryModuleType.LAST_SLEPT, now);
		}
		return v;
	}

	private static void mark(Villager v, Town t, Citizen c) {
		v.getTags().stream().filter(s -> s.startsWith(TAG)).toList().forEach(v::removeTag);
		v.removeTag(CityWriter.FOUNDER_TAG);
		v.addTag(TAG + t.id + ":" + c.id + ":" + c.serial);
		label(v, c);
	}

	private static void label(Villager v, Citizen c) {
		VillagerProfession p = v.getVillagerData().getProfession();
		Component name = Component.literal(c.name());
		if (!v.isBaby() && p != VillagerProfession.NONE) {
			name = Component.translatable("entity.projecthero.citizen", c.name(),
					Component.translatable(EntityType.VILLAGER.getDescriptionId() + "." + net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(p).getPath()));
		}
		if (!name.equals(v.getCustomName())) {
			v.setCustomName(name);
		}
	}

	/** Part 5, in a City from before it: whoever works where the City now has a trade of its own takes that up, unless somebody has traded with them. */
	private static void cityTrade(CityPlan p, Citizen c, Villager v) {
		CityPlaces places = c.site == null ? null : CityPlaces.of(p);
		CityPlaces.Job j = places == null ? null : places.bySite.get(c.site);
		if (j == null || j.profession() == c.profession || !com.projecthero.mod.city.jobs.CityProfessions.is(j.profession()) || c.profession == VillagerProfession.NONE || v.isBaby() || v.isTrading()
				|| v.getVillagerXp() > 1 || v.getVillagerData().getLevel() > 1 || c.officer) {
			return;
		}
		c.profession = j.profession();
		v.setVillagerData(v.getVillagerData().setProfession(c.profession));
		v.setVillagerXp(1);
		label(v, c);
	}

	/** Keeps the villager's own memory of its bed and workplace in step with the record. */
	private static void remember(ServerLevel level, CityPlan p, Citizen c, Villager v) {
		cityTrade(p, c, v);
		var brain = v.getBrain();
		VillagerProfession job = v.getVillagerData().getProfession();
		if (c.profession != VillagerProfession.NONE && job == VillagerProfession.NONE && !v.isBaby()) {
			v.setVillagerData(v.getVillagerData().setProfession(c.profession));
			v.setVillagerXp(Math.max(1, v.getVillagerXp()));
			v.refreshBrain(level);
			brain = v.getBrain();
		}
		GlobalPos site = brain.getMemory(MemoryModuleType.JOB_SITE).orElse(null);
		if (site != null && site.dimension() == level.dimension() && job != VillagerProfession.NONE && (job != c.profession || !site.pos().equals(c.site))) {
			c.profession = job; // they found themselves another job
			c.site = site.pos();
			BlockPos stand = room(level, site.pos().above(0));
			c.jobStand = stand == null ? site.pos().above() : stand;
			c.jobLot = p.lotIndexAt(site.pos().getX() - p.cx, site.pos().getZ() - p.cz);
			c.plan = null;
		} else if (site == null && c.site != null && !v.isBaby() && there(level, c.site)) {
			brain.setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), c.site));
			claim(level, c.site);
		}
		GlobalPos bed = brain.getMemory(MemoryModuleType.HOME).orElse(null);
		if (bed == null && c.bed != null && there(level, c.bed)) {
			brain.setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), c.bed));
			claim(level, c.bed);
		} else if (bed != null && c.bed == null) {
			c.bed = bed.pos();
			BlockPos stand = room(level, bed.pos());
			c.homeStand = stand == null ? bed.pos().above() : stand;
			c.homeLot = p.lotIndexAt(bed.pos().getX() - p.cx, bed.pos().getZ() - p.cz);
			c.plan = null;
		}
		label(v, c);
	}

	/** True unless the spot is loaded and the bed or workplace isn't there any more. */
	private static boolean there(ServerLevel level, BlockPos pos) {
		return !level.isLoaded(pos) || net.minecraft.world.entity.ai.village.poi.PoiTypes.hasPoi(level.getBlockState(pos));
	}

	private static void claim(ServerLevel level, BlockPos pos) {
		if (level.isLoaded(pos)) {
			level.getPoiManager().take(h -> true, (h, p) -> p.equals(pos), pos, 1);
		}
	}

	private static long[] tagOf(Villager v) {
		for (String s : v.getTags()) {
			if (s.startsWith(TAG)) {
				String[] x = s.substring(TAG.length()).split(":");
				return new long[] {Long.parseLong(x[0]), Long.parseLong(x[1]), Long.parseLong(x[2])};
			}
		}
		return null;
	}

	/** A villager came into the world by some other way than {@link #appear}: from an old chunk, or born. */
	private static void arrived(ServerLevel level, Villager v) {
		if (LIVE.containsKey(v.getUUID())) {
			return;
		}
		CityPlan p = BigCities.at(level, v.blockPosition());
		long[] tag = tagOf(v);
		Citizens data = get(level);
		if (tag != null) {
			Town t = data.towns.get(tag[0]);
			Citizen c = t == null ? null : t.byId.get((int) tag[1]);
			CitySites sites = CitySites.of(level);
			CityPlan home = sites == null ? null : sites.byId(tag[0]);
			CityPlaces places = home == null ? null : CityPlaces.of(home);
			if (home != null && places == null) {
				ARRIVED.add(v); // (the City is still being worked out)
				return;
			}
			if (c == null || tag[2] < c.serial || !c.real && tag[2] == c.serial) {
				v.discard();
				return;
			}
			if (home != null) {
				c.real = true;
				c.serial = (int) tag[2];
				c.missingSince = -1;
				c.walk = new Citizen.Walk();
				LIVE.put(v.getUUID(), new Live(t, home, places, c));
			}
			return;
		}
		if (p == null) {
			return;
		}
		if (v.getTags().contains(CityWriter.FOUNDER_TAG)) {
			v.discard(); // everybody who lives here has a record of their own now
			return;
		}
		Town t = data.towns.get(p.id());
		CityPlaces places = CityPlaces.of(p);
		boolean builder = v.getVillagerData().getProfession() == CityBlocks.REPAIR_WORKER && !v.getTags().contains(CityRepair.RELIEF_TAG);
		if (t == null || places == null || !v.isBaby() && !builder) {
			return; // somebody a player brought here keeps to themselves
		}
		Citizen c = t.add();
		c.uuid = v.getUUID();
		c.first = level.random.nextInt(CitizenNames.firsts());
		c.last = level.random.nextInt(CitizenNames.lasts());
		c.home(freeHome(places, t, -1));
		if (v.isBaby()) {
			c.born = level.getGameTime() - 24000 - v.getAge();
			t.births++;
			CityLedger.note(level, p.id(), CityLedger.Entry.BORN);
		} else { // a new builder for one who died
			t.movedIn++;
			CityLedger.note(level, p.id(), CityLedger.Entry.MOVED_IN);
		}
		c.real = true;
		c.walk = new Citizen.Walk();
		mark(v, t, c);
		LIVE.put(c.uuid, new Live(t, p, places, c));
		data.setDirty();
	}

	/** A villager left the world: its chunk was unloaded, or it is dead. */
	private static void left(ServerLevel level, Villager v) {
		Live l = LIVE.get(v.getUUID());
		if (l == null || !l.who.real) {
			return;
		}
		Entity.RemovalReason why = v.getRemovalReason();
		if (why == null || why.shouldSave()) {
			snapshot(level, l.who, v);
			if (why == Entity.RemovalReason.UNLOADED_TO_CHUNK && level.getServer().isRunning()) {
				l.who.real = false;
			}
			LIVE.remove(v.getUUID());
			get(level).setDirty();
			return;
		}
		LIVE.remove(v.getUUID());
		CityLedger ledger = CityLedger.get(level);
		CityLedger.Book book = ledger.book(l.town.id);
		if (book.hospital && why == Entity.RemovalReason.KILLED && level.random.nextBoolean()) {
			// the bigger hospital: half of them pull through, and are home again the day after
			Citizen c = l.who;
			snapshot(level, c, v);
			for (String k : new String[] {"DeathTime", "HurtTime", "Fire", "active_effects"}) {
				c.body.remove(k);
			}
			c.body.putFloat("Health", 20);
			c.real = false;
			c.walk = null;
			c.plan = null;
			c.planning = null;
			c.arriveDay = level.getDayTime() / DayPlan.DAY + 1;
			c.arriveAt = 500;
			book.saved++;
			ledger.setDirty();
			get(level).setDirty();
			return;
		}
		CityLedger.note(level, l.town.id, CityLedger.Entry.DIED);
		l.town.people.remove(l.who);
		l.town.byId.remove(l.who.id);
		l.town.deaths++;
		l.town.safety = Math.max(0, l.town.safety - 0.08);
		get(level).setDirty();
	}

	/** Is this City as full as it should be, so that nobody needs to have children? */
	public static boolean isFull(ServerLevel level, CityPlan p) {
		Town t = get(level).town(p.id());
		return t != null && t.people.size() >= full(level, p);
	}

	/** How many Repair Workers live in a City, near or far, or 0 if its people aren't known. */
	public static int builders(ServerLevel level, long city) {
		Town t = active() ? get(level).town(city) : null;
		return t == null ? 0 : (int) t.people.stream().filter(c -> c.profession == CityBlocks.REPAIR_WORKER).count();
	}

	/** Somebody has been taken: out of the world, for {@code ticks} at most. Their number, or -1 if this is nobody the City knows. */
	public static int take(ServerLevel level, Villager v, long ticks) {
		Live l = LIVE.get(v.getUUID());
		if (l == null) {
			return -1;
		}
		snapshot(level, l.who, v);
		for (String k : new String[] {"leash", "ActiveEffects", "active_effects"}) {
			l.who.body.remove(k);
		}
		l.who.real = false;
		l.who.missingSince = -1;
		l.who.away = level.getGameTime() + ticks;
		LIVE.remove(v.getUUID());
		v.discard();
		get(level).setDirty();
		return l.who.id;
	}

	/** Somebody who isn't in the world just now has gone missing. Their number, or -1. */
	public static int snatch(ServerLevel level, long city, long ticks) {
		Town t = get(level).town(city);
		long now = level.getGameTime();
		List<Citizen> free = t == null ? List.of() : t.people.stream().filter(c -> !c.real && c.born < 0 && !c.officer && c.away == 0 && c.arriveDay <= CityLedger.today(level) && c.body != null).toList();
		if (free.isEmpty()) {
			return -1;
		}
		Citizen c = free.get(level.random.nextInt(free.size()));
		c.away = now + ticks;
		get(level).setDirty();
		return c.id;
	}

	/** One of a City's people by number, or null. */
	public static Citizen byId(ServerLevel level, long city, int id) {
		Town t = get(level).town(city);
		return t == null ? null : t.byId.get(id);
	}

	/** They stay away for this long from now on. */
	public static void keep(ServerLevel level, long city, int id, long ticks) {
		Citizen c = byId(level, city, id);
		if (c != null) {
			c.away = level.getGameTime() + ticks;
			get(level).setDirty();
		}
	}

	/** Everybody feels a little safer, or less safe. */
	public static void feel(ServerLevel level, long city, double by) {
		Town t = get(level).town(city);
		if (t != null) {
			t.feel(by);
			get(level).setDirty();
		}
	}

	/** Everybody of a City who was taken and is not back yet. */
	public static List<Citizen> taken(ServerLevel level, long city) {
		Town t = get(level).town(city);
		return t == null ? List.of() : t.people.stream().filter(c -> c.away > level.getGameTime()).toList();
	}

	/** Free again: they are back in their own day. */
	public static void giveBack(ServerLevel level, long city, int id) {
		Town t = get(level).town(city);
		Citizen c = t == null ? null : t.byId.get(id);
		if (c != null) {
			c.away = 0;
			get(level).setDirty();
		}
	}

	/** Who a villager is, or null. */
	public static Citizen of(Villager v) {
		Live l = LIVE.get(v.getUUID());
		return l == null ? null : l.who;
	}

	/** What a citizen is up to right now, or null if that isn't known yet. */
	public static DayPlan.Part doing(ServerLevel level, Citizen c) {
		return c.plan == null ? null : c.plan.at((int) (level.getDayTime() % DayPlan.DAY));
	}

	public static BlockPos whereabouts(ServerLevel level, Citizen c) {
		return c.plan == null ? null : c.plan.whereAt((int) (level.getDayTime() % DayPlan.DAY));
	}

	// ---------------------------------------------------------------- walking

	private static boolean busy(ServerLevel level, Villager v, Live l) {
		if (com.projecthero.mod.city.jobs.CityJobs.held(v) || v.isNoAi() || v.isTrading() || v.isPassenger() || v.isLeashed() || !v.isAlive() || v.getTags().contains(CrimeAI.VICTIM_TAG)) {
			return true;
		}
		var brain = v.getBrain();
		if (brain.isActive(Activity.PANIC) || brain.isActive(Activity.HIDE) || brain.isActive(Activity.RAID) || brain.isActive(Activity.PRE_RAID)) {
			return true;
		}
		VillagerProfession p = v.getVillagerData().getProfession();
		if (p == CityBlocks.CITY_COP) {
			return v.getTarget() != null || CityCops.responding(v);
		}
		if (p == CityBlocks.REPAIR_WORKER) {
			for (CityRepair.Job j : CityRepair.jobs(level, l.town.id)) {
				if (v.getUUID().equals(j.worker())) {
					return true;
				}
			}
			return false;
		}
		return p == VillagerProfession.LEATHERWORKER && CityServices.atAFire(v);
	}

	/** After the brain's own tick: keep them on their way. Cheap for anybody who isn't a citizen. */
	public static void steer(Villager v, ServerLevel level) {
		Live l = LIVE.get(v.getUUID());
		if (l == null) {
			return;
		}
		Citizen c = l.who;
		Citizen.Walk w = c.walk;
		long now = level.getGameTime();
		if (busy(level, v, l)) {
			w.route = null;
			w.part = -1;
			return;
		}
		long day = level.getDayTime() / DayPlan.DAY;
		DayPlan plan = c.plan;
		if (plan == null || plan.day != day) {
			return; // (made within the second)
		}
		int time = (int) (level.getDayTime() % DayPlan.DAY);
		int i = plan.indexAt(time);
		Drill drill = drill(level, l.town, c, v.getX(), v.getZ());
		DayPlan.Part instead = drill == null ? null : drillPart(level, v, l, drill);
		if (instead == null) {
			drill = null;
		} else {
			i = 1000 + drill.no;
		}
		DayPlan.Part part = instead != null ? instead : plan.parts().get(i);
		BlockPos goal = part.spot();
		if (i != w.part || day != w.day) {
			boolean same = w.part >= 0 && day == w.day && w.route != null && w.route.get(w.route.size() - 1).equals(goal);
			w.part = i;
			w.day = day;
			w.stroll = null;
			if (!same) {
				w.route = null;
			}
		}
		double off = Math.hypot(v.getX() - goal.getX() - 0.5, v.getZ() - goal.getZ() - 0.5);
		boolean level3 = Math.abs(v.getY() - goal.getY()) < 2.6;
		if (drill != null && !drill.party && !(level3 && off < 4) && (now + c.id * 7L) % 40 == 0 && l.places.stairsAbove(v.blockPosition()) != null) {
			inDrill(level, v, l, drill, part); // on the stairs, and it is full below: they go through to the back
			if (v.isRemoved()) {
				return;
			}
		}
		if (w.route == null && drill != null && level3 && off < 4) {
			inDrill(level, v, l, drill, part);
			return;
		}
		if (w.route == null) {
			boolean own = drill != null ? false : part.doing() == DayPlan.Doing.HOME || part.doing() == DayPlan.Doing.WORK;
			if (drill == null && level3 && off < (part.walk() ? 1.5 : own ? 12 : part.doing() == DayPlan.Doing.STROLL ? 42 : 16) || drill == null && v.isSleeping() && part.doing() == DayPlan.Doing.HOME) {
				if (part.doing() == DayPlan.Doing.HOME && time > 12500 && !v.isSleeping() && !bed(v, level, c, w, now)) {
					return;
				}
				if (!own && !part.walk()) {
					strollAbout(v, level, l, part, w, now);
				}
				return; // at home and at work the villager's own habits take over
			}
			set(w, wayFrom(l, v, part), now);
		}
		if (v.isSleeping()) {
			v.stopSleeping();
		}
		BlockPos to = lane(level, c, w);
		double d = Math.hypot(v.getX() - to.getX() - 0.5, v.getZ() - to.getZ() - 0.5);
		boolean last = w.next == w.route.size() - 1;
		if (d < (last ? 1.3 : 2.2) && Math.abs(v.getY() - to.getY()) < 2.2) {
			if (last) {
				w.route = null;
				v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
				return;
			}
			w.next++;
			w.nearest = Double.MAX_VALUE;
			w.movedAt = now;
			w.mark = null;
			to = lane(level, c, w);
		} else if (d + Math.abs(v.getY() - to.getY()) < w.nearest - 0.5) {
			w.nearest = d + Math.abs(v.getY() - to.getY());
			w.movedAt = now;
			w.mark = null;
		} else if (now - w.movedAt >= 40 && (now - w.movedAt) % 20 == 0) {
			if ((w.mark == null || w.mark.distManhattan(v.blockPosition()) > 2) && now - w.movedAt < 700) {
				w.mark = v.blockPosition(); // no nearer, but on the move: round a pond, or along a counter
				w.markAt = now;
			} else if (last && part.doing() == DayPlan.Doing.WORK && d < 4 && Math.abs(v.getY() - to.getY()) < 1.5) {
				w.route = null; // on the other side of their own counter: near enough
				return;
			} else if (now - w.markAt == 20 || now - w.markAt == 80) {
				free(level, v, to);
			} else if (now - w.markAt >= 140) {
				help(level, v, w, to, now);
			}
		}
		WalkTarget t = v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
		if (t == null || !t.getTarget().currentBlockPosition().equals(to)) {
			v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new BlockPosTracker(to), (drill == null ? 0.5f : drill.party ? 0.65f : 0.85f) + (c.id & 7) * 0.01f, last ? 0 : 1));
		}
	}

	/** Bedtime: over to the bed and in. False while there is still a way to go. */
	private static boolean bed(Villager v, ServerLevel level, Citizen c, Citizen.Walk w, long now) {
		if (c.bed == null || (now + c.id) % 20 != 0) {
			return true;
		}
		if (v.blockPosition().distSqr(c.homeStand) > 3 * 3) {
			set(w, List.of(v.blockPosition(), c.homeStand), now);
			return false;
		}
		BlockState s = level.getBlockState(c.bed);
		if (s.getBlock() instanceof BedBlock && !s.getValue(BedBlock.OCCUPIED) && v.getBrain().isActive(Activity.REST)) {
			v.startSleeping(c.bed);
			v.getBrain().setMemory(MemoryModuleType.LAST_SLEPT, now);
			v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
		}
		return true;
	}

	/** The next point of the way; out on the pavement a little to the left or right of it, each their own. */
	private static double off(BlockPos a, BlockPos b) {
		return a.distSqr(b) + 3 * Math.pow(a.getY() - b.getY(), 2);
	}

	private static BlockPos lane(ServerLevel level, Citizen c, Citizen.Walk w) {
		if (w.toFor == w.next) {
			return w.to;
		}
		BlockPos p = w.route.get(w.next);
		w.toFor = w.next;
		w.to = p;
		int side = c.id % 3 - 1;
		if (side != 0 && w.next > 0 && w.next < w.route.size() - 1 && p.distSqr(w.route.get(w.next - 1)) > 25 && p.distSqr(w.route.get(w.next + 1)) > 25) {
			BlockPos q = p.offset(side, 0, side);
			if (level.isLoaded(q) && level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty()
					&& !level.getBlockState(q.below()).getCollisionShape(level, q.below()).isEmpty()) {
				w.to = q;
			}
		}
		return w.to;
	}

	private static void set(Citizen.Walk w, List<BlockPos> route, long now) {
		w.toFor = -1;
		w.route = route;
		w.next = route.size() > 1 ? 1 : 0;
		w.nearest = Double.MAX_VALUE;
		w.movedAt = now;
		w.mark = null;
	}

	/** The way to where they should be, from wherever they happen to be: the day's own way if they are on it. */
	private static List<BlockPos> wayFrom(Live l, Villager v, DayPlan.Part part) {
		BlockPos at = v.blockPosition();
		CityPlaces.Stairs s = l.places.stairsAbove(at);
		if (s != null && l.plan.groundAt(at.getX() - l.plan.cx, at.getZ() - l.plan.cz) > at.getY() + 1) { // in the metro: by its stairs, up or down
			List<BlockPos> steps = s.steps();
			int near = 0;
			for (int k = 1; k < steps.size(); k++) {
				if (off(steps.get(k), at) < off(steps.get(near), at)) {
					near = k;
				}
			}
			List<BlockPos> way = new ArrayList<>();
			way.add(at);
			if (part.lot() == s.lot() && part.spot().getY() < at.getY() + 3 && part.spot().getY() <= steps.get(steps.size() - 1).getY()) {
				way.addAll(steps.subList(near, steps.size()));
				way.add(part.spot());
			} else {
				way.addAll(steps.subList(0, near + 1).reversed());
				List<BlockPos> rest = DayPlan.way(l.places, s.lot(), steps.get(0), part.lot(), part.spot());
				way.addAll(rest.subList(1, rest.size()));
			}
			return way;
		}
		if (part.walk()) {
			int best = -1;
			double far = 14 * 14;
			for (int k = 0; k < part.route().size(); k++) {
				double d = part.route().get(k).distSqr(at) + 8 * Math.pow(part.route().get(k).getY() - at.getY(), 2);
				if (d < far) {
					far = d;
					best = k;
				}
			}
			if (best >= 0) {
				List<BlockPos> rest = new ArrayList<>();
				rest.add(at);
				rest.addAll(part.route().subList(best, part.route().size()));
				return rest;
			}
		}
		return DayPlan.way(l.places, l.plan.lotIndexAt(at.getX() - l.plan.cx, at.getZ() - l.plan.cz), at, part.lot(), part.spot());
	}

	/** At the market or in the park: from stall to stall, from bench to bench. */
	private static void strollAbout(Villager v, ServerLevel level, Live l, DayPlan.Part part, Citizen.Walk w, long now) {
		if (w.stroll == null || now > w.strollUntil) {
			CityPlaces.Outing o = switch (part.doing()) {
				case LUNCH -> CityPlaces.Outing.LUNCH;
				case SHOP -> CityPlaces.Outing.SHOP;
				case SCHOOL -> CityPlaces.Outing.SCHOOL;
				case ARRIVE -> CityPlaces.Outing.STATION;
				case STROLL -> CityPlaces.Outing.AVENUE;
				default -> CityPlaces.Outing.PARK;
			};
			boolean avenue = o == CityPlaces.Outing.AVENUE;
			List<BlockPos> near = new ArrayList<>();
			for (CityPlaces.Spot s : l.places.outings.get(o)) {
				if (s.lot() == part.lot() && s.pos().distSqr(v.blockPosition()) < (avenue ? 30 * 30 : 14 * 14) && (!avenue || s.pos().distSqr(v.blockPosition()) > 8 * 8)) {
					near.add(s.pos());
				}
			}
			w.stroll = near.isEmpty() ? part.spot() : near.get(level.random.nextInt(near.size()));
			w.strollUntil = now + 120 + level.random.nextInt(avenue ? 120 : 200);
		}
		if (!v.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
			v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new BlockPosTracker(w.stroll), 0.42f, 1));
		}
	}

	private static boolean seen(ServerLevel level, Villager v, BlockPos to) {
		for (ServerPlayer p : level.players()) {
			double d = Math.min(p.distanceToSqr(v), p.distanceToSqr(Vec3.atBottomCenterOf(to)));
			if (d > 80 * 80) {
				continue;
			}
			if (d < 6 * 6 || p.hasLineOfSight(v) || level.clip(new ClipContext(p.getEyePosition(), Vec3.atCenterOf(to).add(0, 0.8, 0), ClipContext.Block.VISUAL,
					ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Does this villager's brain get its turn this tick? A City's people out of everybody's sight decide less often where to go;
	 * their legs move on every tick all the same. Anybody hurt or frightened thinks at once.
	 */
	public static boolean thinks(Villager v) {
		if (com.projecthero.mod.city.jobs.CityJobs.held(v)) {
			return false; // a paramedic's patient
		}
		if (com.projecthero.mod.city.crime.CityCrimes.led(v)) {
			return false; // on a rope
		}
		Live l = LIVE.get(v.getUUID());
		return l == null || l.who.pace == 1 || (v.tickCount + v.getId()) % l.who.pace == 0 || v.hurtTime > 0 || v.isTrading() || v.getBrain().isActive(Activity.PANIC);
	}

	/** The search for a bed, a workplace or a bell, and the look round for somebody better at the same work: two seconds a minute for a City's own people, as always for all others. */
	public record SeldomSearch<E extends net.minecraft.world.entity.PathfinderMob>(net.minecraft.world.entity.ai.behavior.BehaviorControl<E> search)
			implements net.minecraft.world.entity.ai.behavior.BehaviorControl<E> {
		@Override
		public net.minecraft.world.entity.ai.behavior.Behavior.Status getStatus() {
			return search.getStatus();
		}

		@Override
		public boolean tryStart(ServerLevel level, E mob, long time) {
			return (!(mob instanceof Villager) || (time / 40 + mob.getId()) % 30 == 0 || !LIVE.containsKey(mob.getUUID())) && search.tryStart(level, mob, time);
		}

		@Override
		public void tickOrStop(ServerLevel level, E mob, long time) {
			search.tickOrStop(level, mob, time);
		}

		@Override
		public void doStop(ServerLevel level, E mob, long time) {
			search.doStop(level, mob, time);
		}

		@Override
		public String debugString() {
			return search.debugString();
		}
	}

	/** Do these two let each other through? (One of them has not got any further for a while.) */
	public static boolean passing(Villager a, Villager b) {
		Live x = LIVE.get(a.getUUID());
		Live y = x == null ? null : LIVE.get(b.getUUID());
		return y != null && (held(x, a) || held(y, b));
	}

	private static boolean held(Live l, Villager v) {
		return l.who.walk.route != null && v.level().getGameTime() - l.who.walk.movedAt > 25;
	}

	/** Caught in a double door, or up on somebody's desk: one step on, down on the floor. Everybody else looks for the way anew. */
	private static void free(ServerLevel level, Villager v, BlockPos to) {
		BlockPos at = v.blockPosition();
		var block = level.getBlockState(at).getBlock();
		boolean door = block instanceof net.minecraft.world.level.block.DoorBlock;
		if (door || block instanceof net.minecraft.world.level.block.TrapDoorBlock || v.getNavigation().createPath(to, 1) == null) {
			BlockPos best = null;
			double least = Double.MAX_VALUE;
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 1, 2))) {
				BlockState s = level.getBlockState(p);
				double far = Math.sqrt(p.distSqr(to)) + 0.6 * Math.sqrt(p.distSqr(at));
				if (far < least && !p.equals(at) && !(s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) && s.getFluidState().isEmpty()
						&& level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)
						&& level.noCollision(EntityType.VILLAGER.getDimensions().makeBoundingBox(p.getX() + 0.5, p.getY() + 0.07, p.getZ() + 0.5))
						&& (door || level.clip(new ClipContext(v.getEyePosition(), Vec3.atBottomCenterOf(p).add(0, 1.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, v)).getType() == HitResult.Type.MISS)) {
					best = p.immutable();
					least = far;
				}
			}
			if (best != null) {
				v.teleportTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5);
			}
		}
		v.getNavigation().stop();
	}

	/** No way through (a flat on the tenth floor, a crate in the door): once nobody is looking they are past it. */
	private static void help(ServerLevel level, Villager v, Citizen.Walk w, BlockPos to, long now) {
		if (!level.isPositionEntityTicking(to) || seen(level, v, to) && now - w.movedAt < 1200) {
			return;
		}
		BlockPos spot = room(level, to);
		if (BigCities.FORCED) { // only in our own test runs
			var path = v.getNavigation().createPath(to, 1);
			StringBuilder way = new StringBuilder();
			for (int i = 0; i <= 3; i++) {
				BlockPos p = BlockPos.containing(v.position().lerp(Vec3.atBottomCenterOf(to), i / 3.0).add(0, 0.1, 0));
				way.append(' ').append(level.getBlockState(p.below()).getBlock().getDescriptionId().replace("block.", "")).append('/').append(level.getBlockState(p).getBlock().getDescriptionId().replace("block.", "")).append('/')
						.append(level.getBlockState(p.above()).getBlock().getDescriptionId().replace("block.", ""));
			}
			ProjectHeroMod.LOGGER.info("[City] stuck near {} others, ground {}, target {}, cant reach {}, moving {}, way{}", level.getEntitiesOfClass(Villager.class, v.getBoundingBox().inflate(0.4)).size() - 1, v.onGround(),
					v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(t -> t.getTarget().currentBlockPosition().toShortString()).orElse("none"), v.getBrain().hasMemoryValue(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE),
					v.getNavigation().isInProgress(), way);
			ProjectHeroMod.LOGGER.info("[City] stuck: {} {} at {} ({}) on the way to {} ({}, room {}), point {} of {}, path {}, end {}", c0(v), v.getBrain().getActiveNonCoreActivity().orElse(null),
					v.blockPosition().toShortString(), level.getBlockState(v.blockPosition()).getBlock(), to.toShortString(), level.getBlockState(to).getBlock(), spot, w.next, w.route.size(),
					path == null ? null : path.canReach() + " " + path.getNodeCount(), path == null || path.getEndNode() == null ? null : path.getEndNode().asBlockPos().toShortString());
		}
		if (spot != null) {
			v.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
			v.getNavigation().stop();
		} else if (w.next < w.route.size() - 1) {
			w.next++;
		}
		helped++;
		w.movedAt = now;
		w.mark = null;
		w.nearest = Double.MAX_VALUE;
	}

	private static String c0(Villager v) {
		return v.getName().getString();
	}

	/** How often somebody had to be helped on since the server started (tests and films). */
	static int helped;

	static void clear() {
		LIVE.clear();
		DRILLS.clear();
		ARRIVED.clear();
	}
}
