package com.projecthero.mod.incursion.battleworld;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/** v0.18.11: how Battleworld stands ({@code data/projecthero_battleworld.dat}). While {@link #closed} the old world is shut and nothing in it moves. */
public final class BattleworldState extends SavedData {
	private static final SavedData.Factory<BattleworldState> FACTORY = new SavedData.Factory<>(BattleworldState::new, BattleworldState::load, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);
	/** Where a land's power source is. */
	public static final int VAULT = 0, CAMP = 1, CARRIED = 2;

	public boolean closed;
	/** The number of this Battleworld; every one lies somewhere else. */
	public int epoch;
	/** The land everybody woke up in. */
	public int faction;
	/** What the clock and the sky of the old world showed when it closed. */
	public long dayTime;
	/** Food in the camp, 0 to 3. */
	public int supplies = 2;
	/** Ticks with somebody online until the next war, and until now. */
	public int nextWar, age;
	public int wars, won, lostInRow, lastKind = -1;
	/** The enemy land whose vault has only half its guards until the next war, or -1. */
	public int weakened = -1;
	public final int[] sources = new int[4];
	/** Which vault's witch has been beaten (until the source is back there). */
	public final boolean[] witches = new boolean[4];
	/** Bits: cages opened since the last war (they fill again), and heroes who will fight for us. */
	public int cages, heroes;
	/** What the camp bought: 0 walls, 1 catapults, 2 better soldiers. */
	public final int[] upgrades = new int[3];
	/** Rare goods sold since the last war, by the market's number. */
	public final Map<Integer, Integer> sold = new HashMap<>();
	/** Who had this day's food, and who cleared the pit since the last war. */
	public final Set<UUID> fed = new HashSet<>(), pit = new HashSet<>();
	public final Map<UUID, Integer> votes = new HashMap<>();
	/** Everybody who came here and has not been home since. */
	public final Set<UUID> away = new HashSet<>();

	public static BattleworldState get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_battleworld");
	}

	/** A new one begins. */
	void begin(int land, long time) {
		closed = true;
		epoch++;
		faction = land;
		dayTime = time;
		supplies = 2;
		nextWar = Battleworld.FIRST_WAR;
		age = wars = won = lostInRow = cages = heroes = 0;
		lastKind = weakened = -1;
		java.util.Arrays.fill(sources, VAULT);
		java.util.Arrays.fill(witches, false);
		java.util.Arrays.fill(upgrades, 0);
		sold.clear();
		fed.clear();
		pit.clear();
		votes.clear();
		setDirty();
	}

	private static BattleworldState load(CompoundTag t, HolderLookup.Provider r) {
		BattleworldState s = new BattleworldState();
		s.closed = t.getBoolean("Closed");
		s.epoch = t.getInt("Epoch");
		s.faction = Math.floorMod(t.getInt("Faction"), 4);
		s.dayTime = t.getLong("DayTime");
		s.supplies = t.getInt("Supplies");
		s.nextWar = t.getInt("NextWar");
		s.age = t.getInt("Age");
		s.wars = t.getInt("Wars");
		s.won = t.getInt("Won");
		s.lostInRow = t.getInt("LostInRow");
		s.lastKind = t.getInt("LastKind");
		s.weakened = t.getInt("Weakened");
		s.cages = t.getInt("Cages");
		s.heroes = t.getInt("Heroes");
		for (int i = 0; i < 4; i++) { // whoever carried one isn't carrying it now: it is back in its vault
			int at = t.getInt("Source" + i);
			s.sources[i] = at == CARRIED ? VAULT : at;
			s.witches[i] = at != CARRIED && t.getBoolean("Witch" + i);
		}
		int[] up = t.getIntArray("Upgrades");
		System.arraycopy(up, 0, s.upgrades, 0, Math.min(3, up.length));
		int[] sold = t.getIntArray("Sold");
		for (int i = 0; i + 1 < sold.length; i += 2) {
			s.sold.put(sold[i], sold[i + 1]);
		}
		read(t, "Fed", s.fed);
		read(t, "Pit", s.pit);
		read(t, "Away", s.away);
		return s;
	}

	private static void read(CompoundTag t, String key, Set<UUID> to) {
		for (Tag x : t.getList(key, Tag.TAG_INT_ARRAY)) {
			to.add(NbtUtils.loadUUID(x));
		}
	}

	private static ListTag write(Set<UUID> from) {
		ListTag l = new ListTag();
		from.forEach(u -> l.add(NbtUtils.createUUID(u)));
		return l;
	}

	@Override
	public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
		t.putBoolean("Closed", closed);
		t.putInt("Epoch", epoch);
		t.putInt("Faction", faction);
		t.putLong("DayTime", dayTime);
		t.putInt("Supplies", supplies);
		t.putInt("NextWar", nextWar);
		t.putInt("Age", age);
		t.putInt("Wars", wars);
		t.putInt("Won", won);
		t.putInt("LostInRow", lostInRow);
		t.putInt("LastKind", lastKind);
		t.putInt("Weakened", weakened);
		t.putInt("Cages", cages);
		t.putInt("Heroes", heroes);
		for (int i = 0; i < 4; i++) {
			t.putInt("Source" + i, sources[i]);
			t.putBoolean("Witch" + i, witches[i]);
		}
		t.putIntArray("Upgrades", upgrades);
		int[] s = new int[sold.size() * 2];
		int n = 0;
		for (Map.Entry<Integer, Integer> e : sold.entrySet()) {
			s[n++] = e.getKey();
			s[n++] = e.getValue();
		}
		t.putIntArray("Sold", s);
		t.put("Fed", write(fed));
		t.put("Pit", write(pit));
		t.put("Away", write(away));
		return t;
	}
}
