package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;


import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * City v2 part 4: what a City's offices write down, by day: crimes stopped and not stopped, births, newcomers, deaths; and
 * what lasts: every player's reputation, the wanted crooks and the projects somebody has paid for. The City Table and the
 * Crime Board ({@link CityOffice}) show nothing that isn't in here, in {@link Citizens} or in the repair records.
 */
public final class CityLedger extends SavedData {
	private static final String FILE = "projecthero_city_ledger";
	private static final SavedData.Factory<CityLedger> FACTORY = new SavedData.Factory<>(CityLedger::new, CityLedger::load, null);
	public static final int DAYS = 7;
	public static final int BEST = 1000;

	public enum Entry {
		STOPPED, SUCCEEDED, BORN, MOVED_IN, DIED
	}

	/** A crook who got away with it once. {@code crime} is the lang key of what they did last. */
	public static final class Wanted {
		public final int name;
		public final int face;
		public String crime;
		public int bounty;
		/** Where they were last seen. */
		public long place;

		Wanted(int name, int face, String crime, int bounty, long place) {
			this.name = name;
			this.face = face;
			this.crime = crime;
			this.bounty = bounty;
			this.place = place;
		}
	}

	public static final class Book {
		private final TreeMap<Long, int[]> days = new TreeMap<>();
		private final Map<UUID, Integer> reputation = new HashMap<>();
		final List<Wanted> wanted = new ArrayList<>();
		/** Police officers paid for by players, on top of the City's own. */
		int officers;
		/** One bit per {@link District} with extra street lights. */
		int lit;
		boolean hospital;
		/** How many the bigger hospital has saved. */
		int saved;
		/** How much the builders had rebuilt when nothing was broken last: from there on counts what they do now. */
		long rebuiltBefore;

		/** How often this happened in the last {@code n} days, today included. */
		public int count(Entry e, long today, int n) {
			int sum = 0;
			for (int[] d : days.subMap(today - n + 1, true, today, true).values()) {
				sum += d[e.ordinal()];
			}
			return sum;
		}

		public int reputation(UUID player) {
			return reputation.getOrDefault(player, 0);
		}

		public List<Wanted> wanted() {
			return wanted;
		}

		public int officers() {
			return officers;
		}

		public boolean lit(District d) {
			return (lit & 1 << d.ordinal()) != 0;
		}

		public boolean hospital() {
			return hospital;
		}
	}

	private final Map<Long, Book> books = new HashMap<>();

	private CityLedger() {
	}

	public static CityLedger get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, FILE);
	}

	public static long today(ServerLevel level) {
		return level.getDayTime() / 24000L;
	}

	public Book book(long city) {
		return books.computeIfAbsent(city, k -> new Book());
	}

	public static void note(ServerLevel level, long city, Entry e) {
		CityLedger l = get(level);
		Book b = l.book(city);
		long today = today(level);
		b.days.headMap(today - DAYS * 2L).clear();
		b.days.tailMap(today, false).clear(); // somebody turned the clock back
		b.days.computeIfAbsent(today, k -> new int[Entry.values().length])[e.ordinal()]++;
		l.setDirty();
	}

	/** Adds to (or takes from) what a City thinks of a player. The new value. */
	public static int reputation(ServerLevel level, long city, UUID player, int by) {
		CityLedger l = get(level);
		int now = Math.clamp(l.book(city).reputation(player) + by, 0, BEST);
		l.book(city).reputation.put(player, now);
		l.setDirty();
		return now;
	}

	// ---------------------------------------------------------------- saving

	static CityLedger load(CompoundTag t, HolderLookup.Provider reg) {
		CityLedger l = new CityLedger();
		for (Tag x : t.getList("Cities", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			Book b = l.book(c.getLong("Id"));
			for (Tag y : c.getList("Days", Tag.TAG_COMPOUND)) {
				CompoundTag d = (CompoundTag) y;
				b.days.put(d.getLong("Day"), java.util.Arrays.copyOf(d.getIntArray("Counts"), Entry.values().length));
			}
			for (Tag y : c.getList("Reputation", Tag.TAG_COMPOUND)) {
				CompoundTag d = (CompoundTag) y;
				b.reputation.put(d.getUUID("Who"), d.getInt("Is"));
			}
			for (Tag y : c.getList("Wanted", Tag.TAG_COMPOUND)) {
				CompoundTag d = (CompoundTag) y;
				b.wanted.add(new Wanted(d.getInt("Name"), d.getInt("Face"), d.getString("Crime"), d.getInt("Bounty"), d.getLong("Place")));
			}
			b.officers = c.getInt("Officers");
			b.lit = c.getInt("Lit");
			b.hospital = c.getBoolean("Hospital");
			b.saved = c.getInt("Saved");
			b.rebuiltBefore = c.getLong("RebuiltBefore");
		}
		return l;
	}

	@Override
	public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
		ListTag all = new ListTag();
		books.forEach((id, b) -> {
			CompoundTag c = new CompoundTag();
			c.putLong("Id", id);
			ListTag days = new ListTag();
			b.days.forEach((day, n) -> {
				CompoundTag d = new CompoundTag();
				d.putLong("Day", day);
				d.putIntArray("Counts", n);
				days.add(d);
			});
			c.put("Days", days);
			ListTag rep = new ListTag();
			b.reputation.forEach((who, n) -> {
				CompoundTag d = new CompoundTag();
				d.putUUID("Who", who);
				d.putInt("Is", n);
				rep.add(d);
			});
			c.put("Reputation", rep);
			ListTag wanted = new ListTag();
			for (Wanted w : b.wanted) {
				CompoundTag d = new CompoundTag();
				d.putInt("Name", w.name);
				d.putInt("Face", w.face);
				d.putString("Crime", w.crime);
				d.putInt("Bounty", w.bounty);
				d.putLong("Place", w.place);
				wanted.add(d);
			}
			c.put("Wanted", wanted);
			c.putInt("Officers", b.officers);
			c.putInt("Lit", b.lit);
			c.putBoolean("Hospital", b.hospital);
			c.putInt("Saved", b.saved);
			c.putLong("RebuiltBefore", b.rebuiltBefore);
			all.add(c);
		});
		t.put("Cities", all);
		return t;
	}
}
