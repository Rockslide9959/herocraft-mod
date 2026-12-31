package com.projecthero.mod.city.lair;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.city.big.BigCities;
import com.projecthero.mod.city.big.Citizen;
import com.projecthero.mod.city.big.Citizens;
import com.projecthero.mod.city.big.CityLedger;
import com.projecthero.mod.city.big.CityOffice;
import com.projecthero.mod.city.big.CityPlan;
import com.projecthero.mod.city.big.CityStreets;
import com.projecthero.mod.city.big.LairPlaces;
import com.projecthero.mod.city.crime.CityCrimes;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeConfig;
import com.projecthero.mod.crime.CrimeEvent;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.crime.Crimes;
import com.projecthero.mod.dampener.Arrests;
import com.projecthero.mod.syndicate.SyndicateEntityTypes;
import com.projecthero.mod.waypoint.SoftMark;
import com.projecthero.mod.waypoint.SoftMarks;
import com.projecthero.mod.syndicate.entity.SyndicateGunman;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.syndicate.entity.SyndicateThug;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 6: the hidden bases of the big Cities. There are at most two in a City. Each hides in one of its buildings, in the
 * sewers or the metro until its boss is beaten; a day after that everything is as it was, and another one opens somewhere else.
 *
 * <p>Three clues give its address away: strange lights and noises at night, strangers carrying things in, crooks who talk when they
 * are caught, a detective's case, a map somebody sells. But whoever stands in the right place finds the way in without them.
 */
public final class Lairs extends SavedData {
	/** How many clues it takes. */
	public static final int CLUES = 3;
	public static final int LIGHTS = 0;
	public static final int STRANGERS = 1;
	public static final int TALK = 2;
	public static final int CASE = 3;
	public static final int MAP = 4;
	public static final String CREW_TAG = "projecthero_lair";

	private static final String FILE = "projecthero_city_lairs";
	private static final SavedData.Factory<Lairs> FACTORY = new SavedData.Factory<>(Lairs::new, Lairs::load, null);
	private static final long DAY = 24000;

	private final List<Lair> all = new ArrayList<>();
	/** When a City gets its next base, by game time. */
	private final Map<Long, Long> next = new HashMap<>();
	private int ids;

	/** Set while there is one at all, to keep {@link #covers} cheap. */
	private static volatile boolean any;
	private static final Map<UUID, Integer> CREW = new java.util.concurrent.ConcurrentHashMap<>();

	private Lairs() {
	}

	public static Lairs get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, FILE);
	}

	private static CrimeConfig.Bases config() {
		return CrimeConfig.bases();
	}

	public List<Lair> all() {
		return all;
	}

	/** The bases of a City that are in business. */
	public static List<Lair> open(ServerLevel level, long city) {
		return get(level).all.stream().filter(l -> l.city == city && l.state == Lair.State.OPEN).toList();
	}

	/** Does this place belong to a hidden base just now? Asked for every City block that breaks. */
	public static boolean covers(ServerLevel level, BlockPos p) {
		if (!any) {
			return false;
		}
		for (Lair l : get(level).all) {
			if (l.covers(p)) {
				return true;
			}
		}
		return false;
	}

	/** What the bases left alone take from a City's safety (0 to 1). */
	public static double fear(ServerLevel level, long city) {
		double f = 0;
		for (Lair l : open(level, city)) {
			f += Math.min(1, Math.max(0, (level.getGameTime() - l.opened) / (double) DAY - 1) / 3) * config().fearEach;
		}
		return f;
	}

	/** Is there a base near enough to make this a bad neighbourhood? */
	public static boolean badCorner(ServerLevel level, BlockPos pos) {
		if (!any) {
			return false;
		}
		return get(level).all.stream().anyMatch(l -> l.state == Lair.State.OPEN && level.getGameTime() - l.opened > DAY && l.site.near().distSqr(pos) < 140 * 140);
	}

	/** The lock of a vault in a base whose boss still stands. */
	public static boolean locked(ServerLevel level, BlockPos pos) {
		return any && get(level).all.stream().anyMatch(l -> l.state == Lair.State.OPEN && l.covers(pos));
	}

	// ---------------------------------------------------------------- the clock

	public static void initialize() {
		LairItems.initialize();
		LairBoss.initialize();
		ServerTickEvents.END_SERVER_TICK.register(Lairs::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e.level() instanceof ServerLevel level && CREW.containsKey(e.getUUID())) {
				down(level, e, source.getEntity() instanceof ServerPlayer p ? p : null);
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (e.level() instanceof ServerLevel level && source.getEntity() instanceof ServerPlayer p && CREW.get(e.getUUID()) instanceof Integer id) {
				Lair l = get(level).byId(id);
				if (l != null) {
					l.heroes.add(p.getUUID());
				}
			}
		});
		// one of them from an earlier visit: a base mans itself
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e.getTags().contains(CREW_TAG) && !CREW.containsKey(e.getUUID())) {
				level.getServer().execute(e::discard);
			}
		});
		Crimes.addListener(new Crimes.CrimeListener() {
			@Override
			public void onBegin(ServerLevel level, CrimeEvent crime) {
			}

			@Override
			public void onCrookDown(ServerLevel level, CrimeEvent crime, Mob crook, ServerPlayer by) {
				if (by != null && any && level.random.nextDouble() < config().talkChance) {
					long city = CityStreets.cityOf(level, crook.blockPosition());
					tip(level, city, TALK, by);
				}
			}

			@Override
			public void onEnd(ServerLevel level, CrimeEvent crime, boolean stopped) {
			}
		});
	}

	Lair byId(int id) {
		for (Lair l : all) {
			if (l.id == id) {
				return l;
			}
		}
		return null;
	}

	private static void tick(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			if (level.players().isEmpty()) {
				continue;
			}
			if (server.getTickCount() % 100 == 0 && config().enabled) {
				get(level).plan(level);
			}
			Lairs data = level.getDataStorage().get(FACTORY, FILE);
			if (data == null) {
				continue;
			}
			data.look(level);
			any |= !data.all.isEmpty();
			for (Lair l : List.copyOf(data.all)) {
				data.run(level, l);
				if (server.getTickCount() % 20 == 5) {
					showTheWay(level, l);
				}
			}
		}
	}

	/** How far off a base that has been found is still marked, and one that is only half found out. */
	private static final double MARKED = 160, SENSED = 220;

	/**
	 * v0.18.11 (user): a base whose address is known has a marker for whoever is in that part of the City; with one clue missing there
	 * is only a circle on the radar. Inside, its boss and its prisoners are marked.
	 */
	private static void showTheWay(ServerLevel level, Lair l) {
		String source = "lair:" + l.id;
		boolean rough = l.clues.size() == CLUES - 1;
		if (l.state != Lair.State.OPEN || !l.known() && !rough && l.crew.isEmpty()) {
			return; // (what was shown goes out by itself)
		}
		Component name = l.known() ? Component.translatable("event.projecthero.lair.kind." + l.kind().key()) : Component.translatable("city.projecthero.map.base");
		List<ServerPlayer> in = new ArrayList<>();
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (l.inside(p.position())) {
				in.add(p);
			} else if (!p.isSpectator() && Math.sqrt(l.site.near().distToCenterSqr(p.position())) < (l.known() ? MARKED : SENSED)) {
				out.add(p);
			}
		}
		if (!out.isEmpty() && (l.known() || rough)) {
			BlockPos door = l.doorstep();
			SoftMark m = l.known() ? SoftMark.at(SoftMark.Icon.BASE, door, name) : SoftMark.secret(SoftMark.Icon.BASE, l.site.near(), 60, name);
			boolean near = l.known() && out.stream().anyMatch(p -> door.distToCenterSqr(p.position()) < 24 * 24);
			SoftMarks.show(out, level, source, List.of(m), near ? Component.translatable("event.projecthero.lair.step.enter", name) : Component.empty(), 50);
		}
		if (!in.isEmpty() && l.manned) {
			List<SoftMark> marks = new ArrayList<>();
			int guards = 0;
			for (UUID id : l.crew) {
				if (level.getEntity(id) instanceof LivingEntity e && e.isAlive()) {
					if (id.equals(l.boss)) {
						marks.add(0, SoftMark.on(SoftMark.Icon.VILLAIN, e, e.getDisplayName()));
					} else {
						guards++;
					}
				}
			}
			for (UUID id : l.captives) {
				if (level.getEntity(id) instanceof LivingEntity e && e.isAlive()) {
					marks.add(SoftMark.on(SoftMark.Icon.CAPTIVE, e, Component.translatable("event.projecthero.lair.mark.prisoner")));
				}
			}
			SoftMarks.show(in, level, source, marks, Component.translatable("event.projecthero.lair.step." + (l.captives.isEmpty() ? "boss" : "boss_prisoners"), Component.translatable("entity.projecthero.lair_boss." + l.kind().boss.key()), guards), 50);
		}
	}

	/** Looking for a place, by City. */
	private final java.util.Map<Long, LairPlaces.Search> search = new java.util.LinkedHashMap<>();

	/** Is it time for a new base in a City somebody is in? */
	private void plan(ServerLevel level) {
		if (level.getDifficulty() == Difficulty.PEACEFUL || !Crimes.enabled(level)) {
			return;
		}
		long now = level.getGameTime();
		java.util.Set<Long> seen = new java.util.HashSet<>();
		for (ServerPlayer p : level.players()) {
			CityPlan plan = p.isSpectator() ? null : BigCities.at(level, p.blockPosition());
			if (plan == null || !seen.add(plan.id())) {
				continue;
			}
			Long at = next.get(plan.id());
			if (at == null) {
				next.put(plan.id(), now + config().firstAfterTicks);
				setDirty();
			} else if (now >= at) {
				if (all.stream().filter(l -> l.city == plan.id()).count() < config().perCity) {
					search.computeIfAbsent(plan.id(), k -> new LairPlaces.Search(level, plan, kinds(level, plan), taken(), 44));
				}
				next.put(plan.id(), now + 600);
				setDirty();
			}
		}
	}

	/** Two milliseconds of looking a tick. */
	private void look(ServerLevel level) {
		var it = search.entrySet().iterator();
		if (it.hasNext()) {
			var e = it.next();
			if (e.getValue().step(level, 2_000_000)) {
				it.remove();
				CityPlan plan = e.getValue().plan();
				if (e.getValue().found != null && all.stream().filter(l -> l.city == plan.id()).count() < config().perCity) {
					open(level, plan, e.getValue().found);
					next.put(plan.id(), level.getGameTime() + rest(level));
				}
			}
		}
	}

	private List<BlockPos> taken() {
		return all.stream().map(l -> l.site.zero()).toList();
	}

	private static long rest(ServerLevel level) {
		return config().againAfterTicks + level.random.nextInt(Math.max(1, config().againAfterTicks));
	}

	/** A new base, of this kind or any; null if there is no place for one near the players. */
	public Lair create(ServerLevel level, CityPlan plan, LairKind kind, double away) {
		for (LairKind k : kind != null ? List.of(kind) : kinds(level, plan)) {
			LairPlaces.Site s = LairPlaces.find(level, plan, k, taken(), away);
			if (s != null) {
				return open(level, plan, s);
			}
		}
		return null;
	}

	/** Up to three kinds the City hasn't got, some more likely than others. */
	private List<LairKind> kinds(ServerLevel level, CityPlan plan) {
		List<LairKind> order = new ArrayList<>();
		List<LairKind> bag = new ArrayList<>();
		for (LairKind k : LairKind.values()) {
			if (all.stream().noneMatch(l -> l.city == plan.id() && l.kind() == k)) {
				for (int i = 0; i < k.weight; i++) {
					bag.add(k);
				}
			}
		}
		while (!bag.isEmpty() && order.size() < 3) {
			LairKind k = bag.get(level.random.nextInt(bag.size()));
			order.add(k);
			bag.removeIf(o -> o == k);
		}
		return order;
	}

	private Lair open(ServerLevel level, CityPlan plan, LairPlaces.Site s) {
		Lair l = new Lair(++ids, plan.id(), s, level.random.nextLong(), level.getGameTime());
		int who = Citizens.snatch(level, plan.id(), 10 * DAY);
		if (who >= 0) {
			l.prisoners.add(who);
		}
		all.add(l);
		any = true;
		setDirty();
		return l;
	}

	// ---------------------------------------------------------------- one base

	private void run(ServerLevel level, Lair l) {
		long now = level.getGameTime();
		boolean slow = (now + l.id) % 10 == 0;
		switch (l.state) {
			case DIGGING -> {
				if (l.loaded(level) && l.dig(level)) {
					l.state = Lair.State.OPEN;
				}
				setDirty();
			}
			case OPEN, BEATEN -> {
				if (slow) {
					visitors(level, l);
				}
				if (l.state == Lair.State.OPEN && l.manned) {
					traps(level, l);
				}
				if (slow && l.state == Lair.State.OPEN) {
					signs(level, l);
				}
				if (slow && l.state == Lair.State.BEATEN && now - l.beatenAt >= config().beatenStaysTicks) {
					l.state = Lair.State.CLOSING;
					setDirty();
				}
			}
			case CLOSING -> close(level, l);
		}
	}

	private void close(ServerLevel level, Lair l) {
		if (!l.loaded(level)) {
			return;
		}
		for (ServerPlayer p : level.players()) {
			if (l.inside(p.position()) || l.site.flat() == null && l.box().isInside(p.blockPosition())) {
				BlockPos out = l.doorstep();
				p.teleportTo(level, out.getX() + 0.5, out.getY(), out.getZ() + 0.5, p.getYRot(), 0);
				p.displayClientMessage(Component.translatable("event.projecthero.lair.closed"), true);
			}
		}
		leave(level, l);
		l.hatch(level, false);
		if (l.fillIn(level)) {
			for (int who : l.prisoners) {
				Citizens.giveBack(level, l.city, who);
			}
			all.remove(l);
			any = !all.isEmpty();
			next.put(l.city, level.getGameTime() + rest(level));
		}
		setDirty();
	}

	/** Who is near: the way in opens, the crew takes its places, or goes when nobody is left. */
	private void visitors(ServerLevel level, Lair l) {
		if (!l.loaded(level)) {
			return;
		}
		BlockPos door = l.doorstep();
		boolean at = false;
		boolean in = false;
		double nearest = Double.MAX_VALUE;
		List<ServerPlayer> inside = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator()) {
				continue;
			}
			nearest = Math.min(nearest, p.distanceToSqr(Vec3.atCenterOf(l.one("middle"))));
			if (l.inside(p.position())) {
				in = true;
				inside.add(p);
			}
			at |= l.site.flat() == null && Math.abs(p.getY() - door.getY()) < 2.5 && l.at("hatch").stream().anyMatch(h -> Math.hypot(p.getX() - h.getX() - 0.5, p.getZ() - h.getZ() - 0.5) < 2.2);
		}
		if (l.site.flat() == null) {
			if (!l.hatchOpen) {
				l.hatchWait = at || in ? l.hatchWait + 1 : 0;
				if (l.hatchWait == 1 && at) {
					sound(level, door, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, 0.8f, 0.7f);
				}
				if (l.hatchWait >= 3) {
					l.hatch(level, true);
					l.hatchIdle = 0;
					sound(level, door, SoundEvents.PISTON_EXTEND, 1.1f, 0.6f);
					sound(level, door, SoundEvents.GRINDSTONE_USE, 0.9f, 0.5f);
					level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, door.getX() + 0.5, door.getY() + 0.3, door.getZ() + 0.5, 12, 1.2, 0.2, 1.2, 0.01);
				}
			} else {
				l.hatchIdle = at || in ? 0 : l.hatchIdle + 1;
				if (l.hatchIdle > 12) {
					l.hatch(level, false);
					l.hatchWait = 0;
					sound(level, door, SoundEvents.PISTON_CONTRACT, 1, 0.6f);
				}
			}
		}
		if (l.state != Lair.State.OPEN) {
			return;
		}
		if (!l.manned && (in || l.hatchOpen || l.site.flat() != null && nearest < 26 * 26)) {
			man(level, l, inside.size());
		}
		if (l.manned) {
			l.empty = nearest < 64 * 64 ? 0 : l.empty + 1;
			if (l.empty > 40) {
				leave(level, l);
				return;
			}
			for (UUID id : List.copyOf(l.crew)) { // in Power Cuffs is as good as down
				if (level.getEntity(id) instanceof Mob m && Arrests.arrested(m)) {
					m.removeTag(CREW_TAG);
					down(level, m, level.getNearestPlayer(m, 20) instanceof ServerPlayer p ? p : null);
				} else if (level.getEntity(id) instanceof Mob m && m.distanceToSqr(Vec3.atCenterOf(l.one("middle"))) > 56 * 56 && !id.equals(l.boss)) {
					BlockPos home = l.one("foot");
					m.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
				}
			}
			if (in && !l.alarm) {
				l.alarm = true;
				for (ServerPlayer p : inside) {
					p.displayClientMessage(Component.translatable("event.projecthero.lair.found", Component.translatable("event.projecthero.lair.kind." + l.kind().key())).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
				}
				sound(level, l.one("middle"), SoundEvents.BELL_BLOCK, 3, 0.5f);
				sound(level, l.one("middle"), SoundEvents.NOTE_BLOCK_BIT.value(), 3, 0.5f);
				while (l.clues.size() < CLUES) { // now they know anyway
					l.clues.add(LIGHTS);
				}
				setDirty();
			}
		}
	}

	/** The crew takes its places. */
	private void man(ServerLevel level, Lair l, int players) {
		l.manned = true;
		l.empty = 0;
		l.alarm = false;
		if (l.guards == 0) {
			l.guards = config().guards + 2 * Math.max(0, players - 1);
		}
		List<BlockPos> spots = l.at("guard");
		SyndicateSkin skin = SyndicateSkin.LAIR_GUARD;
		for (int i = l.guardsDown; i < l.guards; i++) {
			BlockPos at = spots.get(i % spots.size());
			Mob m;
			if (i % 3 == 1) {
				SyndicateGunman g = SyndicateEntityTypes.GUNMAN.create(level);
				place(level, g, at);
				g.setKind(i % 2 == 0 ? SyndicateGunman.Kind.SHOTGUN : SyndicateGunman.Kind.PISTOL);
				g.setSkin(skin);
				m = g;
			} else {
				SyndicateThug t = SyndicateEntityTypes.THUG.create(level);
				place(level, t, at);
				t.setSkin(skin);
				if (i % 3 == 2) {
					t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
				}
				m = t;
			}
			enlist(level, l, m);
		}
		LairBoss b = LairBoss.TYPE.create(level);
		b.setKind(l.kind().boss);
		place(level, b, l.one("boss"));
		b.home(l.one("middle"));
		b.forPlayers(players);
		l.boss = b.getUUID();
		enlist(level, l, b);
		captives(level, l);
	}

	private static void place(ServerLevel level, Mob m, BlockPos at) {
		m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
		m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
	}

	private static void enlist(ServerLevel level, Lair l, Mob m) {
		m.setPersistenceRequired();
		m.addTag(CREW_TAG);
		m.restrictTo(l.one("middle"), 22);
		CREW.put(m.getUUID(), l.id);
		l.crew.add(m.getUUID());
		level.addFreshEntity(m);
	}

	/** One of the boss's own who came running (not one of the base's guards: they don't count). */
	static void reinforce(ServerLevel level, LairBoss boss, Mob m) {
		if (CREW.get(boss.getUUID()) instanceof Integer id && get(level).byId(id) instanceof Lair l) {
			m.addTag(CREW_TAG);
			CREW.put(m.getUUID(), l.id);
		}
	}

	private static void captives(ServerLevel level, Lair l) {
		List<BlockPos> cells = l.at("cell");
		for (int i = 0; i < Math.min(cells.size(), l.prisoners.size()); i++) {
			Citizen c = Citizens.byId(level, l.city, l.prisoners.get(i));
			Villager v = EntityType.VILLAGER.create(level);
			place(level, v, cells.get(i));
			if (c != null) {
				v.setCustomName(Component.literal(c.name()));
				v.setVillagerData(v.getVillagerData().setProfession(c.profession()));
			}
			v.addTag(CREW_TAG);
			v.addTag(CrimeAI.VICTIM_TAG);
			v.setPersistenceRequired();
			CREW.put(v.getUUID(), l.id);
			CityCrimes.lead(v, true);
			l.captives.add(v.getUUID());
			level.addFreshEntity(v);
		}
	}

	/** Nobody is here any more: they put the lights out, and are all back next time (but not the ones that were beaten). */
	private void leave(ServerLevel level, Lair l) {
		for (UUID id : List.copyOf(CREW.keySet())) {
			if (CREW.get(id) == l.id) {
				Entity e = level.getEntity(id);
				if (e != null && !(e instanceof Mob m && Arrests.arrested(m))) {
					e.discard();
				}
				CREW.remove(id);
				CityCrimes.release(id);
			}
		}
		l.crew.clear();
		l.captives.clear();
		l.boss = null;
		l.manned = false;
		l.empty = 0;
	}

	private static void down(ServerLevel level, LivingEntity e, ServerPlayer by) {
		Integer id = CREW.remove(e.getUUID());
		Lair l = id == null ? null : get(level).byId(id);
		if (l == null) {
			return;
		}
		if (by != null) {
			l.heroes.add(by.getUUID());
		}
		boolean counted = l.crew.remove(e.getUUID()); // (the boss's own helpers aren't)
		if (e.getUUID().equals(l.boss)) {
			get(level).beaten(level, l);
		} else if (e instanceof Villager) {
			l.captives.remove(e.getUUID());
			CityCrimes.release(e.getUUID());
		} else if (counted) {
			l.guardsDown = Math.min(l.guards, l.guardsDown + 1);
			get(level).setDirty();
		}
	}

	/** The boss is down. */
	private void beaten(ServerLevel level, Lair l) {
		l.state = Lair.State.BEATEN;
		SoftMarks.done("lair:" + l.id);
		l.beatenAt = level.getGameTime();
		l.boss = null;
		setDirty();
		l.unlock(level);
		for (UUID id : List.copyOf(CREW.keySet())) { // the rest give up
			if (CREW.get(id) != l.id || l.captives.contains(id)) {
				continue;
			}
			if (level.getEntity(id) instanceof Mob m && !Arrests.arrested(m)) {
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 8, 0.3, 0.5, 0.3, 0.01);
				m.discard();
			}
			CREW.remove(id);
		}
		l.crew.clear();
		Component name = Component.translatable("event.projecthero.lair.kind." + l.kind().key());
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(Vec3.atCenterOf(l.one("middle"))) < 40 * 40) {
				p.sendSystemMessage(LairBoss.lastWords(l.kind().boss));
			}
		}
		for (UUID id : l.captives) { // free: they thank you and go home
			if (level.getEntity(id) instanceof Villager v) {
				CityCrimes.release(id);
				v.removeTag(CrimeAI.VICTIM_TAG);
				v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
				level.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 2, v.getZ(), 5, 0.4, 0.3, 0.4, 0);
				sound(level, v.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, 1.4f, 1);
			}
		}
		for (int who : l.prisoners) {
			Citizens.giveBack(level, l.city, who);
		}
		int freed = l.prisoners.size();
		l.prisoners.clear();
		Citizens.feel(level, l.city, 0.12);
		CrimeConfig.Bases c = config();
		for (ServerPlayer p : level.players()) {
			boolean helped = l.heroes.contains(p.getUUID()) && p.distanceToSqr(Vec3.atCenterOf(l.one("middle"))) < 80 * 80;
			if (helped) {
				p.giveExperiencePoints(c.xp);
				ItemStack pay = new ItemStack(Items.EMERALD, c.emeralds);
				if (!p.getInventory().add(pay)) {
					p.drop(pay, false);
				}
				CityLedger.reputation(level, l.city, p.getUUID(), c.reputation);
				p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 6000, 1));
				p.sendSystemMessage(Component.translatable("event.projecthero.lair.beaten.you", name, c.emeralds).withStyle(ChatFormatting.GOLD));
				if (freed > 0) {
					p.sendSystemMessage(Component.translatable("event.projecthero.lair.freed", freed).withStyle(ChatFormatting.GREEN));
				}
			} else if (CityStreets.cityOf(level, p.blockPosition()) == l.city) {
				p.sendSystemMessage(Component.translatable("event.projecthero.lair.beaten", name).withStyle(ChatFormatting.GREEN));
			}
		}
		sound(level, l.one("middle"), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.4f, 1);
		l.heroes.clear();
	}

	// ---------------------------------------------------------------- traps

	private static boolean target(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator();
	}

	private void traps(ServerLevel level, Lair l) {
		long now = level.getGameTime();
		List<BlockPos> plates = l.at("plate");
		LairKind.Look look = l.kind().look;
		for (int i = 0; i < plates.size(); i++) {
			BlockPos at = plates.get(i);
			if (now < l.plateReady[i]) {
				continue;
			}
			for (ServerPlayer p : level.players()) {
				if (target(p) && p.onGround() && p.blockPosition().equals(at)) {
					l.plateReady[i] = now + 160;
					spring(level, look, at, p);
					break;
				}
			}
		}
		// the beams are on for two and a half seconds, then off for one and a half
		long beat = now % 80;
		if (beat >= 50 || now % 5 != 0) {
			return;
		}
		List<BlockPos> beams = l.at("beam");
		int colour = switch (look) {
			case RED -> 0xFF2A1A;
			case GREEN -> 0x5CF07A;
			case MOSS -> 0xF2A93B;
			case PURPLE -> 0xB45CFF;
		};
		DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(colour).toVector3f(), 0.7f);
		for (int i = 0; i + 1 < beams.size(); i += 2) {
			Vec3 a = Vec3.atBottomCenterOf(beams.get(i));
			Vec3 b = Vec3.atBottomCenterOf(beams.get(i + 1));
			for (double h : new double[] {0.35, 1.15}) {
				Vec3 d = b.subtract(a);
				int n = (int) (d.length() * 3);
				for (int k = 0; k <= n; k++) {
					level.sendParticles(dust, a.x + d.x * k / n, a.y + h, a.z + d.z * k / n, 1, 0, 0, 0, 0);
				}
			}
			AABB line = new AABB(a, b).inflate(0.15).expandTowards(0, 1.3, 0);
			for (ServerPlayer p : level.players()) {
				if (target(p) && p.getBoundingBox().intersects(line)) {
					p.hurt(level.damageSources().magic(), 4);
					sound(level, p.blockPosition(), SoundEvents.FIRECHARGE_USE, 0.8f, 1.7f);
					sound(level, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), 1.5f, 0.6f);
				}
			}
			if (beat == 0) {
				sound(level, beams.get(i), SoundEvents.BEACON_ACTIVATE, 0.3f, 1.9f);
			}
		}
	}

	private static void spring(ServerLevel level, LairKind.Look look, BlockPos at, ServerPlayer p) {
		Vec3 c = Vec3.atBottomCenterOf(at);
		sound(level, at, SoundEvents.TRIPWIRE_CLICK_ON, 1, 0.6f);
		switch (look) {
			case RED -> { // flames out of the floor
				level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.3, c.z, 60, 0.5, 0.9, 0.5, 0.06);
				sound(level, at, SoundEvents.BLAZE_SHOOT, 1, 0.8f);
				p.hurt(level.damageSources().inFire(), 6);
				p.igniteForSeconds(3);
			}
			case GREEN -> { // acid from above
				level.sendParticles(ParticleTypes.ITEM_SLIME, c.x, c.y + 2.2, c.z, 60, 0.5, 0.4, 0.5, 0.1);
				sound(level, at, SoundEvents.SLIME_BLOCK_BREAK, 1.2f, 0.7f);
				p.hurt(level.damageSources().magic(), 4);
				p.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
			}
			case MOSS -> { // gas
				level.sendParticles(ParticleTypes.SNEEZE, c.x, c.y + 0.8, c.z, 60, 0.8, 0.7, 0.8, 0.02);
				sound(level, at, SoundEvents.PUFFER_FISH_BLOW_OUT, 1.2f, 0.6f);
				p.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
				p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
				p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
			}
			case PURPLE -> { // darts
				level.sendParticles(ParticleTypes.CRIT, c.x, c.y + 1.2, c.z, 40, 0.6, 0.4, 0.6, 0.3);
				sound(level, at, SoundEvents.ARROW_SHOOT, 1.2f, 1.4f);
				p.hurt(level.damageSources().magic(), 5);
				p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
			}
		}
	}

	// ---------------------------------------------------------------- clues

	/** What can be seen and heard outside at night. */
	private void signs(ServerLevel level, Lair l) {
		BlockPos near = l.site.near();
		if (!level.isNight() || !level.isPositionEntityTicking(near)) {
			return;
		}
		ServerPlayer who = null;
		for (ServerPlayer p : level.players()) {
			if (p.isAlive() && !p.isSpectator() && p.blockPosition().distSqr(near) < 48 * 48 && (who == null || p.distanceToSqr(near.getCenter()) < who.distanceToSqr(near.getCenter()))) {
				who = p;
			}
		}
		if (who == null || l.manned) {
			return;
		}
		Vec3 c = Vec3.atBottomCenterOf(near);
		int colour = switch (l.kind().look) {
			case RED -> 0xFF8A30;
			case GREEN -> 0x7CFF8A;
			case MOSS -> 0xE8C24A;
			case PURPLE -> 0xC77CFF;
		};
		level.sendParticles(new DustParticleOptions(Vec3.fromRGB24(colour).toVector3f(), 1.6f), c.x, c.y + 1.2, c.z, 5, 1.2, 0.8, 1.2, 0);
		if (level.random.nextInt(8) == 0) {
			SoundEvent s = switch (level.random.nextInt(4)) {
				case 0 -> SoundEvents.ANVIL_USE;
				case 1 -> SoundEvents.GRINDSTONE_USE;
				case 2 -> SoundEvents.IRON_DOOR_CLOSE;
				default -> SoundEvents.PILLAGER_AMBIENT;
			};
			sound(level, near, s, 0.7f, 0.5f);
		}
		if (who.blockPosition().distSqr(near) < 12 * 12) {
			clue(level, l, LIGHTS, who);
		}
		strangers(level, l, who);
	}

	/** Somebody nobody knows carries something in. */
	private void strangers(ServerLevel level, Lair l, ServerPlayer who) {
		BlockPos near = l.site.near();
		if (l.stranger != null) {
			if (!(level.getEntity(l.stranger) instanceof Mob m) || !m.isAlive() || Arrests.arrested(m)) {
				CREW.remove(l.stranger);
				l.stranger = null;
				l.strangerWait = 180;
				return;
			}
			if (who.distanceToSqr(m) < 18 * 18 && who.hasLineOfSight(m)) {
				clue(level, l, STRANGERS, who);
			}
			if (m.distanceToSqr(near.getCenter()) < 6 || --l.strangerWait < 0) {
				sound(level, near, SoundEvents.IRON_DOOR_OPEN, 0.8f, 0.7f);
				CREW.remove(l.stranger);
				m.discard();
				l.stranger = null;
				l.strangerWait = 120 + level.random.nextInt(120);
			} else if (m.getNavigation().isDone()) {
				m.getNavigation().moveTo(near.getX() + 0.5, near.getY(), near.getZ() + 0.5, 0.75);
			}
			return;
		}
		if (--l.strangerWait > 0) {
			return;
		}
		BlockPos from = CrimeVillages.spotNear(level, near, 12, 20, level.random);
		if (from == null || Math.abs(from.getY() - near.getY()) > 3) {
			l.strangerWait = 10;
			return;
		}
		SyndicateThug t = SyndicateEntityTypes.THUG.create(level);
		place(level, t, from);
		t.setSkin(SyndicateSkin.CITY_ROBBER);
		t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BARREL));
		t.setDropChance(EquipmentSlot.MAINHAND, 0);
		t.addTag(CREW_TAG);
		t.setPersistenceRequired();
		CREW.put(t.getUUID(), l.id);
		level.addFreshEntity(t);
		CrimeAI.apply(t, CrimeAI.Role.RUNNER);
		l.stranger = t.getUUID();
		l.strangerWait = 90;
	}

	/** A tip about the base of this City that is closest to being found out. False if there is nothing left to find out. */
	public static boolean tip(ServerLevel level, long city, int what, ServerPlayer to) {
		Lair l = open(level, city).stream().filter(o -> !o.known()).max(java.util.Comparator.comparingInt(o -> o.clues.size())).orElse(null);
		return l != null && get(level).clue(level, l, what, to);
	}

	/** The base a map somebody unfolds here is about, or null. */
	static Lair pointer(ServerLevel level, long city) {
		return open(level, city).stream().min(java.util.Comparator.comparing(Lair::known)).orElse(null);
	}

	/** Everything at once: a map. */
	static boolean reveal(ServerLevel level, Lair l, ServerPlayer to) {
		while (l.clues.size() < CLUES - 1) {
			l.clues.add(MAP);
		}
		return get(level).clue(level, l, MAP, to);
	}

	boolean clue(ServerLevel level, Lair l, int what, ServerPlayer by) {
		if (l.known() || what <= STRANGERS && l.clues.contains(what)) {
			return false; // the same light doesn't tell anything new
		}
		l.clues.add(what);
		setDirty();
		Component text = Component.translatable("event.projecthero.lair.clue." + what);
		for (ServerPlayer p : level.players()) {
			if (p != by && CityStreets.cityOf(level, p.blockPosition()) != l.city) {
				continue;
			}
			p.sendSystemMessage(Component.translatable("event.projecthero.lair.clue", l.clues.size(), CLUES, text).withStyle(ChatFormatting.YELLOW));
			if (l.known()) {
				p.sendSystemMessage(Component.translatable("event.projecthero.lair.known", Component.translatable("event.projecthero.lair.kind." + l.kind().key()), address(level, l), l.site.near().getX(), l.site.near().getY(),
						l.site.near().getZ()).withStyle(ChatFormatting.GOLD));
			}
			p.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8f, l.known() ? 1.6f : 1.2f);
		}
		return true;
	}

	public static Component address(ServerLevel level, Lair l) {
		return CityStreets.address(level, l.site.near());
	}

	/** Some more people for the cells: kidnappers got away with somebody. */
	public static boolean jail(ServerLevel level, long city, int citizen) {
		for (Lair l : open(level, city)) {
			if (l.prisoners.size() < 3) {
				l.prisoners.add(citizen);
				Citizens.keep(level, city, citizen, 10 * DAY);
				get(level).setDirty();
				return true;
			}
		}
		return false;
	}

	/** The lights go out now (command, tests). */
	public void end(ServerLevel level, Lair l, boolean close) {
		if (l.state == Lair.State.OPEN) {
			leave(level, l);
			beaten(level, l);
		}
		if (close && l.state == Lair.State.BEATEN) {
			l.state = Lair.State.CLOSING;
			setDirty();
		}
	}

	private static void sound(ServerLevel level, BlockPos at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at, s, SoundSource.HOSTILE, volume, pitch);
	}

	/** For the Crime Board: each base in business with what is known of it. */
	public static ListTag board(ServerLevel level, long city) {
		ListTag out = new ListTag();
		for (Lair l : get(level).all) {
			if (l.city != city || l.state != Lair.State.OPEN && l.state != Lair.State.BEATEN || l.clues.isEmpty() && l.state == Lair.State.OPEN) {
				continue;
			}
			CompoundTag t = new CompoundTag();
			t.putIntArray("Clues", l.clues.stream().mapToInt(i -> i).toArray());
			t.putBoolean("Beaten", l.state == Lair.State.BEATEN);
			t.putBoolean("Known", l.known());
			if (l.known()) {
				t.putString("Kind", l.kind().key());
				CompoundTag a = CityOffice.placeTag(level, l.site.near());
				t.merge(a);
				t.putInt("Prisoners", l.prisoners.size());
			} else if (l.clues.size() == 2) {
				t.putString("District", CityOffice.district(level, l.site.near()));
			}
			out.add(t);
		}
		return out;
	}

	// ---------------------------------------------------------------- saving

	private static Lairs load(CompoundTag t, HolderLookup.Provider reg) {
		Lairs s = new Lairs();
		var blocks = reg.lookupOrThrow(Registries.BLOCK);
		for (Tag x : t.getList("Lairs", Tag.TAG_COMPOUND)) {
			s.all.add(Lair.load((CompoundTag) x, blocks));
		}
		for (Tag x : t.getList("Next", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			s.next.put(c.getLong("City"), c.getLong("At"));
		}
		s.ids = t.getInt("Ids");
		any |= !s.all.isEmpty();
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
		ListTag lairs = new ListTag();
		all.forEach(l -> lairs.add(l.save()));
		t.put("Lairs", lairs);
		ListTag n = new ListTag();
		next.forEach((city, at) -> {
			CompoundTag c = new CompoundTag();
			c.putLong("City", city);
			c.putLong("At", at);
			n.add(c);
		});
		t.put("Next", n);
		t.putInt("Ids", ids);
		return t;
	}

	public static void clearSessionState() {
		any = false;
		CREW.clear();
	}

}
