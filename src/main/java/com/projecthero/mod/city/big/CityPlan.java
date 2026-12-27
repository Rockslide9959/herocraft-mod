package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;

/**
 * v0.18.11: everything about one big City, known before a single chunk of it exists: its districts and their levels, its
 * streets, and every building's place, size and look. It is laid out once ({@link CityPlanner}) from the seed and an
 * estimate of the land, saved with the world, and from then on every chunk of the City is painted from it on its own
 * ({@link CityPainter}), in any order.
 *
 * <p>Plan coordinates {@code (u, v)} are blocks from the City's centre. The City proper reaches {@link #core} blocks out,
 * the fields around it {@link #half}.
 */
public final class CityPlan {
	/** Width of the green step between two districts. */
	public static final int BAND = 16;
	/** Width of the ring of fields around the City proper. */
	public static final int RING = 44;
	/** How far into the ring the fields lie level before the ground runs out into the wild. */
	public static final int LEVEL_RING = 26;
	/** Saved with every plan, so that a City laid out by an older version is never mixed with newer rules. */
	public static final int LAYOUT = 1;

	/** What the surface of a column is. */
	public static final byte GREEN = 0, BANDS = 1, AVENUE = 2, LINE = 3, KERB = 4, PAVEMENT = 5, CROSSWALK = 6, STREET = 7, ALLEY = 8,
			WALK = 9, COUNTRY = 10, RIVER = 11, QUAY = 12, FIELD = 13;

	public final int cx;
	public final int cz;
	public final long seed;
	public final int size;
	public final int half;
	public final int core;
	/** Districts along each side. */
	public final int n;
	/** The middle of each green step, west to east / north to south ({@code n - 1} of them). */
	final int[] cutU;
	final int[] cutV;
	/** The middle of the avenue through each column / row of districts. */
	final int[] laneU;
	final int[] laneV;
	final District[] type;
	final int[] level;
	final Terrain terrain;
	final List<Road> roads = new ArrayList<>();
	final List<Lot> lots = new ArrayList<>();
	int layout = LAYOUT;

	// worked out from the above, never saved
	volatile java.util.concurrent.CompletableFuture<StreetNet> streets;
	/** Homes, jobs and outings, once somebody has asked ({@link CityPlaces#of}). */
	volatile java.util.concurrent.CompletableFuture<CityPlaces> places;
	/** The last count of the villagers in the loaded part, and when that was. */
	volatile int counted;
	volatile long countedAt = Long.MIN_VALUE;
	private java.util.BitSet wet;
	private byte[] surface;
	private short[] lotAt;
	private short[] roadAt;
	private int[][] lotsByChunk;
	private int chunksAcross;
	private int minLevel;
	private int maxLevel;

	CityPlan(int cx, int cz, long seed, int size, int[] cutU, int[] cutV, int[] laneU, int[] laneV, Terrain terrain) {
		this.cx = cx;
		this.cz = cz;
		this.seed = seed;
		this.size = size;
		this.half = size / 2;
		this.core = half - RING;
		this.n = laneU.length;
		this.cutU = cutU;
		this.cutV = cutV;
		this.laneU = laneU;
		this.laneV = laneV;
		this.type = new District[n * n];
		this.level = new int[n * n];
		this.terrain = terrain;
	}

	// ---------------------------------------------------------------- questions

	/** The City's id: its centre chunk. */
	public long id() {
		return ChunkPos.asLong(cx >> 4, cz >> 4);
	}

	public List<Road> roads() {
		return roads;
	}

	public List<Lot> lots() {
		return lots;
	}

	public Terrain terrain() {
		return terrain;
	}

	/** The crossing of a district's two avenues, in plan coordinates. */
	public int[] crossing(int district) {
		return new int[] {laneU[district % n], laneV[district / n]};
	}

	public int minLevel() {
		return minLevel;
	}

	public int maxLevel() {
		return maxLevel;
	}

	/** True if a chunk holds any part of the City, its fields included. */
	public boolean covers(int chunkX, int chunkZ, int marginChunks) {
		int m = marginChunks;
		return chunkX + m >= (cx - half) >> 4 && chunkX - m <= (cx + half - 1) >> 4 && chunkZ + m >= (cz - half) >> 4 && chunkZ - m <= (cz + half - 1) >> 4;
	}

	private static int column(int p, int[] cuts) {
		int i = 0;
		while (i < cuts.length && p >= cuts[i]) {
			i++;
		}
		return i;
	}

	/** The district a position belongs to (the nearest one out in the fields). */
	public District districtAt(int u, int v) {
		return type[column(v, cutV) * n + column(u, cutU)];
	}

	public int districtIndex(int u, int v) {
		return column(v, cutV) * n + column(u, cutU);
	}

	public int levelOf(int district) {
		return level[district];
	}

	/** First and last block of district column / row {@code i} between the green steps. */
	int from(int[] cuts, int i) {
		return i == 0 ? -core : cuts[i - 1] + BAND / 2;
	}

	int to(int[] cuts, int i) {
		return i == n - 1 ? core - 1 : cuts[i] - BAND / 2 - 1;
	}

	/** How far a position is over the step at its nearest cut: the lower column and a share from 0 to 1. */
	private static double across(int p, int[] cuts, int i) {
		double d = (p + 0.5 - (cuts[i] - BAND / 2)) / BAND;
		return Math.max(0, Math.min(1, d));
	}

	/** The City's own ground height at a position: flat inside a district, sloping over the green steps. */
	public double groundAt(int u, int v) {
		int i = 0;
		double fu = 0;
		for (int k = 0; k < cutU.length; k++) {
			if (u >= cutU[k] - BAND / 2) {
				i = k;
				fu = across(u, cutU, k);
			}
		}
		int j = 0;
		double fv = 0;
		for (int k = 0; k < cutV.length; k++) {
			if (v >= cutV[k] - BAND / 2) {
				j = k;
				fv = across(v, cutV, k);
			}
		}
		int i2 = Math.min(n - 1, i + 1);
		int j2 = Math.min(n - 1, j + 1);
		double a = level[j * n + i] * (1 - fu) + level[j * n + i2] * fu;
		double b = level[j2 * n + i] * (1 - fu) + level[j2 * n + i2] * fu;
		return a * (1 - fv) + b * fv;
	}

	/** 0 in the City and its level fields, rising to 1 at the outer edge, where the land is as nature made it. */
	public double wildness(int u, int v) {
		int out = Math.max(Math.max(u, -u - 1), Math.max(v, -v - 1)) - (core + LEVEL_RING);
		if (out <= 0) {
			return 0;
		}
		double t = Math.min(1, out / (double) (RING - LEVEL_RING - 1));
		return t * t * (3 - 2 * t);
	}

	private int cell(int u, int v) {
		int a = u + half;
		int b = v + half;
		return a < 0 || b < 0 || a >= size || b >= size ? -1 : b * size + a;
	}

	/** One of the surface kinds above. */
	public byte surfaceAt(int u, int v) {
		int c = cell(u, v);
		return c < 0 ? GREEN : surface[c];
	}

	/** The lot covering a position, or null. */
	public Lot lotAt(int u, int v) {
		int c = cell(u, v);
		return c < 0 || lotAt[c] < 0 ? null : lots.get(lotAt[c]);
	}

	public int lotIndexAt(int u, int v) {
		int c = cell(u, v);
		return c < 0 ? -1 : lotAt[c];
	}

	/** The lots that reach into a chunk, in the order they are drawn. */
	int[] lotsNear(int chunkX, int chunkZ) {
		int a = chunkX - ((cx - half) >> 4);
		int b = chunkZ - ((cz - half) >> 4);
		return a < 0 || b < 0 || a >= chunksAcross || b >= chunksAcross ? new int[0] : lotsByChunk[b * chunksAcross + a];
	}

	private void sortLots() {
		int x0 = (cx - half) >> 4;
		int z0 = (cz - half) >> 4;
		chunksAcross = Math.max(((cx + half - 1) >> 4) - x0, ((cz + half - 1) >> 4) - z0) + 1;
		List<List<Integer>> by = new ArrayList<>();
		for (int i = 0; i < chunksAcross * chunksAcross; i++) {
			by.add(new ArrayList<>());
		}
		for (int i = 0; i < lots.size(); i++) {
			Lot l = lots.get(i);
			for (int b = (l.v() + cz >> 4) - z0; b <= (l.maxV() + cz >> 4) - z0; b++) {
				for (int a = (l.u() + cx >> 4) - x0; a <= (l.maxU() + cx >> 4) - x0; a++) {
					if (a >= 0 && b >= 0 && a < chunksAcross && b < chunksAcross) {
						by.get(b * chunksAcross + a).add(i);
					}
				}
			}
		}
		lotsByChunk = new int[by.size()][];
		for (int i = 0; i < lotsByChunk.length; i++) {
			lotsByChunk[i] = by.get(i).stream().mapToInt(Integer::intValue).toArray();
		}
	}

	/** The street covering a position (the bigger one on a crossing), or null. */
	public Road roadAt(int u, int v) {
		int c = cell(u, v);
		return c < 0 || roadAt[c] < 0 ? null : roads.get(roadAt[c]);
	}

	/** How many villagers a City of the usual size starts out with (set from the config). */
	static volatile int people = 250;
	private int[] quota;

	/** How many of the City's villagers start out in this building. */
	synchronized int villagers(int lot) {
		if (quota == null) {
			double[] share = new double[lots.size()];
			double all = 0;
			int crew = 0;
			double target = people * (size / 600.0) * (size / 600.0);
			for (int i = 0; i < share.length; i++) {
				share[i] = benches(lots.get(i)) > 0 ? 0 : share(lots.get(i));
				all += share[i];
				crew += benches(lots.get(i));
			}
			boolean crewed = target >= crew * 2; // every Repair Bench has its builder, the others are shared out over the City
			if (crewed) {
				target -= crew;
			}
			quota = new int[share.length];
			double run = 0;
			for (int i = 0; i < share.length; i++) { // running total, so that rounding never loses anyone
				int before = (int) Math.floor(run + 0.5);
				run += share[i] / Math.max(1, all) * target;
				quota[i] = (int) Math.floor(run + 0.5) - before + (crewed ? benches(lots.get(i)) : 0);
			}
		}
		return lot < 0 || lot >= quota.length ? 0 : quota[lot];
	}

	/** How many Repair Benches a building has: its people start out as Repair Workers. */
	static int benches(Lot l) {
		return switch (l.type()) {
			case "depot_west", "depot_east" -> 5;
			case "old/maintenance_depot" -> 2;
			default -> 0;
		};
	}

	private static double share(Lot l) {
		String t = l.type();
		if (t.startsWith("park") || t.startsWith("old/statue")) {
			return 0;
		}
		return switch (t) {
			case "plaza", "playground", "garden", "yard", "crops", "orchard", "pasture", "container_yard", "gas_station", "metro_station" -> 0;
			case "midrise", "skyscraper" -> 5;
			case "city_hall", "grand_hotel" -> 3;
			case "house", "farmhouse", "villa", "university", "police_hq", "lab_tower" -> 2;
			case "shop" -> 1.5;
			default -> 1;
		};
	}

	/** True where the plan keeps open water: a river, a lake's arm. Ponds inside the City are filled in. */
	public boolean water(int u, int v) {
		if (wet == null) {
			wet = waterMap();
		}
		int c = cell(u, v);
		return c >= 0 && wet.get(c);
	}

	/** Inside the City only the deep part of a river stays (its banks are built up); outside, all of it. */
	private java.util.BitSet waterMap() {
		java.util.BitSet w = new java.util.BitSet(size * size);
		for (int v = -half; v < half; v++) {
			for (int u = -half; u < half; u++) {
				int out = Math.max(Math.max(u, -u - 1), Math.max(v, -v - 1)) - core;
				double limit = Terrain.SEA - 1 - 3.5 * Math.max(0, Math.min(1, 1 - out / 24.0));
				if (terrain.at(u, v) < limit) {
					w.set(cell(u, v));
				}
			}
		}
		java.util.BitSet seen = new java.util.BitSet(size * size);
		int[] stack = new int[size * size];
		for (int s = w.nextSetBit(0); s >= 0; s = w.nextSetBit(s + 1)) {
			if (seen.get(s)) {
				continue;
			}
			java.util.BitSet pond = new java.util.BitSet();
			int top = 0;
			int count = 0;
			boolean edge = false;
			stack[top++] = s;
			seen.set(s);
			while (top > 0) {
				int c = stack[--top];
				pond.set(c);
				count++;
				int a = c % size;
				int b = c / size;
				edge |= a == 0 || b == 0 || a == size - 1 || b == size - 1;
				for (int o : new int[] {a > 0 ? c - 1 : -1, a < size - 1 ? c + 1 : -1, b > 0 ? c - size : -1, b < size - 1 ? c + size : -1}) {
					if (o >= 0 && w.get(o) && !seen.get(o)) {
						seen.set(o);
						stack[top++] = o;
					}
				}
			}
			if (count < (edge ? 60 : 2500)) {
				w.andNot(pond);
			}
		}
		return w;
	}

	// ---------------------------------------------------------------- the surface map

	/** Fills in the surface map from the streets and lots. Called once, when the plan is made or loaded. */
	void finish() {
		surface = new byte[size * size];
		lotAt = new short[size * size];
		roadAt = new short[size * size];
		java.util.Arrays.fill(lotAt, (short) -1);
		java.util.Arrays.fill(roadAt, (short) -1);
		minLevel = Integer.MAX_VALUE;
		maxLevel = Integer.MIN_VALUE;
		for (int l : level) {
			minLevel = Math.min(minLevel, l);
			maxLevel = Math.max(maxLevel, l);
		}
		for (int v = -half; v < half; v++) {
			for (int u = -half; u < half; u++) {
				int c = cell(u, v);
				if (water(u, v)) {
					surface[c] = RIVER;
				} else if (Math.max(Math.max(u, -u - 1), Math.max(v, -v - 1)) >= core) {
					surface[c] = FIELD;
				} else if (inBand(u, cutU) || inBand(v, cutV)) {
					surface[c] = BANDS;
				}
			}
		}
		// a stone edge along the water inside the City
		for (int v = -core; v < core; v++) {
			for (int u = -core; u < core; u++) {
				int c = cell(u, v);
				if (surface[c] != RIVER && (water(u - 1, v) || water(u + 1, v) || water(u, v - 1) || water(u, v + 1)
						|| water(u - 2, v) || water(u + 2, v) || water(u, v - 2) || water(u, v + 2))) {
					surface[c] = QUAY;
				}
			}
		}
		// small streets first, so that the bigger one wins on a crossing
		Road.Kind[] order = {Road.Kind.WALK, Road.Kind.ALLEY, Road.Kind.STREET, Road.Kind.COUNTRY, Road.Kind.AVENUE};
		for (Road.Kind k : order) {
			for (int r = 0; r < roads.size(); r++) {
				if (roads.get(r).kind() == k) {
					paintRoad(r, roads.get(r));
				}
			}
		}
		for (int r = 0; r < roads.size(); r++) {
			crossings(roads.get(r));
		}
		sortLots();
		for (int i = 0; i < lots.size(); i++) {
			Lot l = lots.get(i);
			for (int v = l.v(); v <= l.maxV(); v++) {
				for (int u = l.u(); u <= l.maxU(); u++) {
					int c = cell(u, v);
					if (c >= 0) {
						lotAt[c] = (short) i;
					}
				}
			}
		}
	}

	static boolean inBand(int p, int[] cuts) {
		for (int c : cuts) {
			if (p >= c - BAND / 2 && p < c + BAND / 2) {
				return true;
			}
		}
		return false;
	}

	private void paintRoad(int index, Road r) {
		for (int v = r.minV(); v <= r.maxV(); v++) {
			for (int u = r.minU(); u <= r.maxU(); u++) {
				int c = cell(u, v);
				if (c < 0) {
					continue;
				}
				int across = Math.abs((r.alongX() ? v : u) - r.c());
				byte old = surface[c];
				byte s = switch (r.kind()) {
					case AVENUE -> across > 4 ? PAVEMENT : across == 4 ? KERB : across == 0 && Math.floorMod((r.alongX() ? u : v), 6) < 3 ? LINE : AVENUE;
					case STREET -> across > 2 ? PAVEMENT : STREET;
					case ALLEY -> ALLEY;
					case WALK -> WALK;
					case COUNTRY -> COUNTRY;
				};
				// on a crossing the carriageway goes on, and the pavement only fills the corners
				if (s == PAVEMENT && (old == STREET || old == AVENUE || old == LINE || old == KERB)
						|| s == KERB && (old == STREET || old == AVENUE || old == LINE)
						|| s == LINE && old == AVENUE) {
					if (s == PAVEMENT && old == KERB) {
						s = KERB;
					} else {
						s = old == LINE ? AVENUE : old;
					}
				}
				if (s == AVENUE && old == LINE) {
					s = AVENUE;
				}
				surface[c] = s;
				roadAt[c] = (short) index;
			}
		}
	}

	/** Zebra crossings where a street's carriageway meets another one's. */
	private void crossings(Road r) {
		if (r.kind() != Road.Kind.AVENUE && r.kind() != Road.Kind.STREET) {
			return;
		}
		int road = r.kind().half - r.kind().pavement;
		for (Road o : roads) {
			if (o.alongX() == r.alongX() || o.kind() != Road.Kind.AVENUE && o.kind() != Road.Kind.STREET || r.c() < o.a0() || r.c() > o.a1()) {
				continue;
			}
			for (int side = -1; side <= 1; side += 2) {
				int from = o.c() + side * (o.kind().half - o.kind().pavement + 1);
				for (int k = 0; k < o.kind().pavement; k++) {
					int a = from + side * k;
					if (a < r.a0() || a > r.a1()) {
						continue;
					}
					for (int w = -road; w <= road; w++) {
						int c = r.alongX() ? cell(a, r.c() + w) : cell(r.c() + w, a);
						if (c >= 0 && (surface[c] == AVENUE || surface[c] == LINE || surface[c] == STREET || surface[c] == KERB)) {
							surface[c] = Math.floorMod(w, 2) == 0 ? CROSSWALK : r.kind() == Road.Kind.AVENUE ? AVENUE : STREET;
						}
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- saving

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("Layout", layout);
		t.putInt("X", cx);
		t.putInt("Z", cz);
		t.putLong("Seed", seed);
		t.putInt("Size", size);
		t.putIntArray("CutU", cutU);
		t.putIntArray("CutV", cutV);
		t.putIntArray("LaneU", laneU);
		t.putIntArray("LaneV", laneV);
		int[] types = new int[type.length];
		for (int i = 0; i < types.length; i++) {
			types[i] = type[i].ordinal();
		}
		t.putIntArray("Types", types);
		t.putIntArray("Levels", level);
		t.putInt("TerrainHalf", terrain.half);
		int[] h = new int[terrain.tenths.length];
		for (int i = 0; i < h.length; i++) {
			h[i] = terrain.tenths[i];
		}
		t.putIntArray("Terrain", h);
		int[] r = new int[roads.size() * 5];
		int k = 0;
		for (Road road : roads) {
			r[k++] = road.kind().ordinal();
			r[k++] = road.alongX() ? 1 : 0;
			r[k++] = road.c();
			r[k++] = road.a0();
			r[k++] = road.a1();
		}
		t.putIntArray("Roads", r);
		ListTag list = new ListTag();
		for (Lot l : lots) {
			CompoundTag c = new CompoundTag();
			c.putString("Type", l.type());
			c.putIntArray("At", new int[] {l.u(), l.v(), l.w(), l.d(), l.facing(), l.floors(), l.level(), l.open()});
			c.putLong("Seed", l.seed());
			list.add(c);
		}
		t.put("Lots", list);
		return t;
	}

	public static CityPlan load(CompoundTag t) {
		int[] th = t.getIntArray("Terrain");
		short[] tenths = new short[th.length];
		for (int i = 0; i < th.length; i++) {
			tenths[i] = (short) th[i];
		}
		CityPlan p = new CityPlan(t.getInt("X"), t.getInt("Z"), t.getLong("Seed"), t.getInt("Size"), t.getIntArray("CutU"), t.getIntArray("CutV"),
				t.getIntArray("LaneU"), t.getIntArray("LaneV"), new Terrain(t.getInt("TerrainHalf"), tenths));
		p.layout = t.getInt("Layout");
		int[] types = t.getIntArray("Types");
		int[] levels = t.getIntArray("Levels");
		for (int i = 0; i < p.type.length; i++) {
			p.type[i] = District.byId(types[i]);
			p.level[i] = levels[i];
		}
		int[] r = t.getIntArray("Roads");
		for (int i = 0; i + 4 < r.length; i += 5) {
			p.roads.add(new Road(Road.Kind.values()[r[i]], r[i + 1] != 0, r[i + 2], r[i + 3], r[i + 4]));
		}
		ListTag list = t.getList("Lots", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag c = list.getCompound(i);
			int[] a = c.getIntArray("At");
			p.lots.add(new Lot(c.getString("Type"), a[0], a[1], a[2], a[3], a[4], a[5], a[6], c.getLong("Seed"), a[7]));
		}
		p.finish();
		return p;
	}
}
