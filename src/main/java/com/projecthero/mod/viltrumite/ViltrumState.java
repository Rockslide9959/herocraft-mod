package com.projecthero.mod.viltrumite;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.7: everything the Viltrumite invasion keeps with the world ({@code data/projecthero_viltrum_invasion.dat}, on the overworld): the
 * planet clears and who Viltrum has been told about, the scout, and the invasion itself with its outposts. One per world.
 */
public final class ViltrumState extends SavedData {
	public static final String FILE_ID = "projecthero_viltrum_invasion"; // not "projecthero_viltrum": that is the planet unlock (ViltrumUnlock)
	private static final SavedData.Factory<ViltrumState> FACTORY = new SavedData.Factory<>(ViltrumState::new, ViltrumState::load, null);

	public enum Scout {
		/** Nothing yet (or the last scout was beaten and {@link #nextScoutAt} says when the next comes). */
		NONE,
		/** A homeward rocket carried an informed crew: the shadow followed it. Starts on landing. */
		FOLLOWED,
		/** Landed: the scout comes {@link #scoutAt} (60 s after landing). */
		INCOMING,
		/** The cutscene, then the fight until {@link #scoutAt} (3:00). */
		FIGHT
	}

	public enum Stage {
		NONE, ACTIVE, FINALE, WON, OCCUPIED;

		public boolean running() {
			return this == ACTIVE || this == FINALE;
		}
	}

	/** One Viltrumite outpost. */
	public static final class Outpost {
		public UUID id;
		/** The core block. */
		public BlockPos core;
		/** The invasion day it landed on (territory grows from here). */
		public double landedDay;
		public boolean fortified;
		/** A boss outpost: the kind id (Lucan's also holds Vidor), else "". */
		public String boss = "";
		public UUID bossId, partnerId;
		/** Every block it placed (so it removes only its own). */
		public List<Long> placed = new ArrayList<>();
		/** How far through its build plan it is (the plan is rebuilt from the core and the kind). */
		public int built;
		public boolean collapsing;
		public long landedTick;
		public List<UUID> crew = new ArrayList<>();
		public long nextCrewAt;
		/** v0.18.8: radius pushed back by the players (kills inside, pylons broken), and the pylons left at the last count. */
		public int pushback;
		public int pylons = -1;
		/** v0.18.11: who helped against it (they each get a cache when it falls), and how many of its soldiers have dropped Plating. */
		public final Set<UUID> helpers = new LinkedHashSet<>();
		public int crewLooted;

		CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putUUID("Id", id);
			t.put("Core", NbtUtils.writeBlockPos(core));
			t.putDouble("Landed", landedDay);
			t.putBoolean("Fortified", fortified);
			t.putString("Boss", boss);
			if (bossId != null) {
				t.putUUID("BossId", bossId);
			}
			if (partnerId != null) {
				t.putUUID("PartnerId", partnerId);
			}
			t.put("Placed", new LongArrayTag(placed));
			t.putInt("Built", built);
			t.putBoolean("Collapsing", collapsing);
			t.putLong("LandedTick", landedTick);
			ListTag c = new ListTag();
			for (UUID u : crew) {
				c.add(NbtUtils.createUUID(u));
			}
			t.put("Crew", c);
			t.putLong("NextCrew", nextCrewAt);
			t.putInt("Pushback", pushback);
			t.put("Helpers", uuids(helpers));
			t.putInt("CrewLooted", crewLooted);
			return t;
		}

		static Outpost load(CompoundTag t) {
			Outpost o = new Outpost();
			o.id = t.getUUID("Id");
			o.core = NbtUtils.readBlockPos(t, "Core").orElse(BlockPos.ZERO);
			o.landedDay = t.getDouble("Landed");
			o.fortified = t.getBoolean("Fortified");
			o.boss = t.getString("Boss");
			o.bossId = t.hasUUID("BossId") ? t.getUUID("BossId") : null;
			o.partnerId = t.hasUUID("PartnerId") ? t.getUUID("PartnerId") : null;
			for (long l : t.getLongArray("Placed")) {
				o.placed.add(l);
			}
			o.built = t.getInt("Built");
			o.collapsing = t.getBoolean("Collapsing");
			o.landedTick = t.getLong("LandedTick");
			for (Tag u : t.getList("Crew", Tag.TAG_INT_ARRAY)) {
				o.crew.add(NbtUtils.loadUUID(u));
			}
			o.nextCrewAt = t.getLong("NextCrew");
			o.pushback = t.getInt("Pushback");
			uuids(t.getList("Helpers", Tag.TAG_INT_ARRAY), o.helpers);
			o.crewLooted = t.getInt("CrewLooted");
			return o;
		}

		public boolean hasBoss() {
			return !boss.isEmpty();
		}
	}

	// ---------------------------------------------------------------- the trigger
	/** Planets beaten, per player (a bit per {@link ViltrumClears.Planet}). Shared across a squad when it is recorded. */
	public final Map<UUID, Integer> planets = new HashMap<>();
	/** Players Viltrum has been told about (2 planets): silent until they fly home. */
	public final Set<UUID> informed = new LinkedHashSet<>();

	// ---------------------------------------------------------------- the scout
	public Scout scout = Scout.NONE;
	public long scoutAt;
	public final Set<UUID> scoutPlayers = new LinkedHashSet<>();
	public UUID scoutId;
	/** When the next scout comes after one was beaten (game time), or -1. */
	public long nextScoutAt = -1;
	public int scoutsBeaten;

	// ---------------------------------------------------------------- the invasion
	public Stage stage = Stage.NONE;
	/** Invasion days so far; runs slower at low pressure ({@link ViltrumInvasion#dayRate}). */
	public double day;
	/** 0..100. */
	public double pressure;
	public double nextSquadDay = 3;
	public long nextLoneAt;
	/** Bosses whose outposts have landed (bit per kind ordinal), and the ones beaten. */
	public int bossesLanded, bossesBeaten;
	public final List<Outpost> outposts = new ArrayList<>();
	public final Set<UUID> lone = new HashSet<>();

	// ---------------------------------------------------------------- the finale
	public BlockPos finalePos;
	/** 0 warning, 1..3 waves, 4 Thragg, 5 over. */
	public int finaleWave;
	public long finaleAt;
	public UUID thraggId;
	public final Set<UUID> waveMobs = new HashSet<>();
	public long finaleEmptySince = -1;

	// ---------------------------------------------------------------- v0.18.11: rewards ({@link ViltrumRewards})
	/** Spoils waiting for players who were dead or logged out when they were handed out. */
	public final Map<UUID, List<ItemStack>> pending = new HashMap<>();
	/** Everyone who has beaten Thragg (a rematch in the arena gives no second trophy or cuirass). */
	public final Set<UUID> beatThragg = new LinkedHashSet<>();

	public static ViltrumState get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	public static ViltrumState get(ServerLevel level) {
		return get(level.getServer());
	}

	public Outpost outpost(UUID id) {
		for (Outpost o : outposts) {
			if (o.id.equals(id)) {
				return o;
			}
		}
		return null;
	}

	/** Back to nothing (the scout, the invasion and the outpost records; the clears and informed flags stay). */
	public void resetInvasion() {
		stage = Stage.NONE;
		day = 0;
		pressure = 0;
		nextSquadDay = 3;
		nextLoneAt = 0;
		bossesLanded = 0;
		bossesBeaten = 0;
		outposts.clear();
		lone.clear();
		finalePos = null;
		finaleWave = 0;
		thraggId = null;
		waveMobs.clear();
		finaleEmptySince = -1;
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		CompoundTag pl = new CompoundTag();
		planets.forEach((u, b) -> pl.putInt(u.toString(), b));
		tag.put("Planets", pl);
		tag.put("Informed", uuids(informed));
		tag.putString("Scout", scout.name());
		tag.putLong("ScoutAt", scoutAt);
		tag.put("ScoutPlayers", uuids(scoutPlayers));
		if (scoutId != null) {
			tag.putUUID("ScoutId", scoutId);
		}
		tag.putLong("NextScoutAt", nextScoutAt);
		tag.putInt("ScoutsBeaten", scoutsBeaten);
		tag.putString("Stage", stage.name());
		tag.putDouble("Day", day);
		tag.putDouble("Pressure", pressure);
		tag.putDouble("NextSquadDay", nextSquadDay);
		tag.putLong("NextLoneAt", nextLoneAt);
		tag.putInt("BossesLanded", bossesLanded);
		tag.putInt("BossesBeaten", bossesBeaten);
		ListTag os = new ListTag();
		for (Outpost o : outposts) {
			os.add(o.save());
		}
		tag.put("Outposts", os);
		tag.put("Lone", uuids(lone));
		if (finalePos != null) {
			tag.put("FinalePos", NbtUtils.writeBlockPos(finalePos));
		}
		tag.putInt("FinaleWave", finaleWave);
		tag.putLong("FinaleAt", finaleAt);
		if (thraggId != null) {
			tag.putUUID("Thragg", thraggId);
		}
		tag.put("WaveMobs", uuids(waveMobs));
		tag.putLong("FinaleEmpty", finaleEmptySince);
		CompoundTag wait = new CompoundTag();
		pending.forEach((u, items) -> {
			ListTag l = new ListTag();
			for (ItemStack i : items) {
				if (!i.isEmpty()) {
					l.add(i.save(registries));
				}
			}
			wait.put(u.toString(), l);
		});
		tag.put("Pending", wait);
		tag.put("BeatThragg", uuids(beatThragg));
		return tag;
	}

	private static ListTag uuids(Set<UUID> set) {
		ListTag l = new ListTag();
		for (UUID u : set) {
			l.add(NbtUtils.createUUID(u));
		}
		return l;
	}

	private static void uuids(ListTag l, Set<UUID> into) {
		for (Tag t : l) {
			into.add(NbtUtils.loadUUID(t));
		}
	}

	static ViltrumState load(CompoundTag tag, HolderLookup.Provider registries) {
		ViltrumState s = new ViltrumState();
		CompoundTag pl = tag.getCompound("Planets");
		for (String k : pl.getAllKeys()) {
			try {
				s.planets.put(UUID.fromString(k), pl.getInt(k));
			} catch (IllegalArgumentException ignored) {
			}
		}
		uuids(tag.getList("Informed", Tag.TAG_INT_ARRAY), s.informed);
		s.scout = enumOr(Scout.class, tag.getString("Scout"), Scout.NONE);
		s.scoutAt = tag.getLong("ScoutAt");
		uuids(tag.getList("ScoutPlayers", Tag.TAG_INT_ARRAY), s.scoutPlayers);
		s.scoutId = tag.hasUUID("ScoutId") ? tag.getUUID("ScoutId") : null;
		s.nextScoutAt = tag.contains("NextScoutAt") ? tag.getLong("NextScoutAt") : -1;
		s.scoutsBeaten = tag.getInt("ScoutsBeaten");
		s.stage = enumOr(Stage.class, tag.getString("Stage"), Stage.NONE);
		s.day = tag.getDouble("Day");
		s.pressure = tag.getDouble("Pressure");
		s.nextSquadDay = tag.contains("NextSquadDay") ? tag.getDouble("NextSquadDay") : 3;
		s.nextLoneAt = tag.getLong("NextLoneAt");
		s.bossesLanded = tag.getInt("BossesLanded");
		s.bossesBeaten = tag.getInt("BossesBeaten");
		for (Tag t : tag.getList("Outposts", Tag.TAG_COMPOUND)) {
			s.outposts.add(Outpost.load((CompoundTag) t));
		}
		uuids(tag.getList("Lone", Tag.TAG_INT_ARRAY), s.lone);
		s.finalePos = NbtUtils.readBlockPos(tag, "FinalePos").orElse(null);
		s.finaleWave = tag.getInt("FinaleWave");
		s.finaleAt = tag.getLong("FinaleAt");
		s.thraggId = tag.hasUUID("Thragg") ? tag.getUUID("Thragg") : null;
		uuids(tag.getList("WaveMobs", Tag.TAG_INT_ARRAY), s.waveMobs);
		s.finaleEmptySince = tag.contains("FinaleEmpty") ? tag.getLong("FinaleEmpty") : -1;
		CompoundTag wait = tag.getCompound("Pending");
		for (String k : wait.getAllKeys()) {
			try {
				List<ItemStack> items = new ArrayList<>();
				for (Tag t : wait.getList(k, Tag.TAG_COMPOUND)) {
					ItemStack.parse(registries, t).ifPresent(items::add);
				}
				s.pending.put(UUID.fromString(k), items);
			} catch (IllegalArgumentException ignored) {
			}
		}
		uuids(tag.getList("BeatThragg", Tag.TAG_INT_ARRAY), s.beatThragg);
		return s;
	}

	private static <E extends Enum<E>> E enumOr(Class<E> type, String name, E fallback) {
		try {
			return name.isEmpty() ? fallback : Enum.valueOf(type, name);
		} catch (IllegalArgumentException e) {
			return fallback;
		}
	}
}
