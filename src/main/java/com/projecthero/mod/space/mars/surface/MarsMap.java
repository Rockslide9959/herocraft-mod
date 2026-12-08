package com.projecthero.mod.space.mars.surface;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.worldgen.PlanetChunkGenerator;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import com.projecthero.mod.space.mars.city.MarsCities;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * v0.18.2 Mars update: where everything on Mars is, from the terrain seed alone.
 *
 * <p>The land between the poles (|Z| below about 880) is one row of {@link #CELL}-block cells along X, the first one centred on X 0. Every
 * cell has four places, in an order of its own, zigzagging north and south: an {@link Layout#olympus Olympus}, a {@link Layout#dunes
 * Crimson Dunes} sea, {@link Layout#crystal Crystal Canyons} and a {@link Layout#city city} under a plateau. The order that keeps furthest
 * from {@link MarsOldGround} wins; an Olympus or a city that would still touch old ground is left out (null).
 *
 * <p>"City" here is a plateau with the Martians' old, walled-up gates in its sides. The cities that people live in are deeper, on a grid
 * of their own (mars/city). One lies under every plateau, and some of its gates lead down; {@link #noShaft} keeps other wells off these places.
 */
public final class MarsMap {
	public static final int CELL = 2800, SLOT = CELL / 4;
	public static final int OLYMPUS_RADIUS = 470, CITY_RADIUS = 330, CITY_TOP = 76, PLATEAU_MIN = 94, DEEP = 8;
	/** The doors: blocks from the city's centre, the floor block's Y, half the width and the height of the doorway. */
	public static final int DOOR_DISTANCE = 352, DOOR_Y = 70, DOOR_HALF = 3, DOOR_HEIGHT = 9;

	/** A round place: centre and radius. */
	public record Spot(int x, int z, double r) {
		public double distance(double px, double pz) {
			return Math.sqrt((px - x) * (px - x) + (pz - z) * (pz - z));
		}
	}

	/** A cell's four places; olympus and city can be null. */
	public record Layout(Spot olympus, Spot dunes, Spot crystal, Spot city) {
	}

	/** A door in the plateau's side: the middle floor block of the doorway, and the way out of it. */
	public record Entrance(int x, int y, int z, Direction facing) {
	}

	/** A sealed hatch on the plains: its middle block, on the ground. */
	public record Shaft(int x, int y, int z) {
	}

	private final long seed;
	private final PlanetTerrain terrain;
	private final MarsOldGround old;
	private final ConcurrentHashMap<Long, Layout> layouts = new ConcurrentHashMap<>();
	private final ConcurrentHashMap<Long, List<Shaft>> shafts = new ConcurrentHashMap<>();

	public MarsMap(long seed, PlanetTerrain terrain, MarsOldGround old) {
		this.seed = seed;
		this.terrain = terrain;
		this.old = old;
	}

	/** The map of a running world's Mars, or null for another dimension. */
	public static MarsMap of(ServerLevel level) {
		return level.dimension() == SpaceDimensions.MARS && level.getChunkSource().getGenerator() instanceof PlanetChunkGenerator g
				? g.terrain(level.getChunkSource().randomState()).mars().map() : null;
	}

	/** The ground at (x, z). */
	public PlanetTerrain.Column column(int x, int z) {
		return terrain.column(x, z);
	}

	public MarsOldGround old() {
		return old;
	}

	double hash(long x, long z, long salt) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L ^ seed;
		h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
		h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	/** The cell block coordinate {@code x} is in. */
	public static long cell(double x) {
		return (long) Math.floor((x + CELL / 2.0) / CELL);
	}

	public Layout layout(long cell) {
		Layout l = layouts.get(cell);
		if (l == null) {
			l = makeLayout(cell);
			layouts.put(cell, l);
		}
		return l;
	}

	private Spot slot(long cell, int k, double r, boolean chunkCentre) {
		int side = ((k & 1) == 0) == (hash(0, 0, 301) < 0.5) ? 1 : -1; // the same zigzag everywhere, so neighbouring cells fit together
		double x = cell * CELL - CELL / 2.0 + (k + 0.5) * SLOT + 70 * (hash(cell, k, 302) - 0.5);
		double z = side * (430 + 50 * (hash(cell, k, 303) - 0.5));
		return chunkCentre ? new Spot((int) Math.floor(x / 16) * 16 + 8, (int) Math.floor(z / 16) * 16 + 8, r) : new Spot((int) x, (int) z, r);
	}

	private Layout makeLayout(long cell) {
		int first = (int) (hash(cell, 1, 304) * 24);
		Layout best = null;
		int bestOld = Integer.MAX_VALUE;
		for (int n = 0; n < 24 && bestOld > 0; n++) {
			int p = (first + n) % 24;
			List<Integer> left = new ArrayList<>(List.of(0, 1, 2, 3));
			int a = left.remove(p / 6), b = left.remove(p % 6 / 2), c = left.remove(p % 2), d = left.remove(0);
			Spot olympus = slot(cell, a, OLYMPUS_RADIUS, true), city = slot(cell, b, CITY_RADIUS, true);
			Spot dunes = slot(cell, c, 400, false), crystal = slot(cell, d, 360, false);
			int o = old.within(olympus.x, olympus.z, 300 + MarsOldGround.BLEND), t = old.within(city.x, city.z, 390 + MarsOldGround.BLEND);
			int sum = o * 4 + t * 4 + old.within(dunes.x, dunes.z, 400) + old.within(crystal.x, crystal.z, 360);
			if (sum < bestOld) {
				bestOld = sum;
				best = new Layout(o > 0 ? null : olympus, dunes, crystal, t > 0 ? null : city);
			}
		}
		return best;
	}

	/** The city spot of a cell, or null. */
	public Spot city(long cell) {
		return layout(cell).city;
	}

	/** The four doors of a cell's city (none if it has no city). */
	public List<Entrance> entrances(long cell) {
		Spot c = city(cell);
		if (c == null) {
			return List.of();
		}
		List<Entrance> out = new ArrayList<>();
		for (Direction d : Direction.Plane.HORIZONTAL) {
			out.add(new Entrance(c.x + d.getStepX() * DOOR_DISTANCE, DOOR_Y, c.z + d.getStepZ() * DOOR_DISTANCE, d));
		}
		return out;
	}

	/** The underground city (mars/city) nearest to (x, z). Maths only. */
	public Spot nearestCity(double x, double z) {
		Spot best = null;
		long i = Math.floorDiv((long) Math.floor(x), (long) MarsCities.CELL), j = Math.floorDiv((long) Math.floor(z), (long) MarsCities.CELL);
		for (long a = i - 1; a <= i + 1; a++) {
			for (long b = j - 1; b <= j + 1; b++) {
				int[] c = MarsCities.centre(terrain, a, b);
				Spot s = new Spot(c[0], c[1], CITY_RADIUS);
				if (best == null || s.distance(x, z) < best.distance(x, z)) {
					best = s;
				}
			}
		}
		return best;
	}

	/** Up to three sealed hatches out on a cell's plains. */
	public List<Shaft> shafts(long cell) {
		List<Shaft> l = shafts.get(cell);
		if (l == null) {
			l = makeShafts(cell);
			shafts.put(cell, l);
		}
		return l;
	}

	private List<Shaft> makeShafts(long cell) {
		List<Shaft> out = new ArrayList<>();
		for (int n = 0; n < 80 && out.size() < 3; n++) {
			int x = (int) ((cell - 0.5 + hash(cell, n, 311)) * CELL), z = (int) ((hash(cell, n, 312) - 0.5) * 1400);
			PlanetTerrain.Column c = terrain.column(x, z);
			if (c.variant != PlanetTerrain.Variant.MARS_PLAINS || c.canyon > 0 || c.mesa > 0 || c.plateau > 0 || c.fresh < 1 || c.polar > 0) {
				continue;
			}
			boolean apart = true;
			for (Shaft s : out) {
				apart &= Math.hypot(s.x - x, s.z - z) > 350;
			}
			if (apart) {
				out.add(new Shaft(x, c.top(), z));
			}
		}
		return List.copyOf(out);
	}

	/**
	 * No well or other way down may open at (x, z), with ~25 blocks to spare: Olympus, the dune sea (the Sandworm's), the Crystal Canyons, the
	 * plateaus' cliffs and the hatches. Maths only.
	 */
	public boolean noShaft(int x, int z) {
		if (reserved(x, z, 25)) {
			return true;
		}
		for (long i = cell(x) - 1; i <= cell(x) + 1; i++) {
			Layout l = layout(i);
			if (l.olympus != null && l.olympus.distance(x, z) < OLYMPUS_RADIUS + 60) {
				return true;
			}
		}
		for (int dx = -25; dx <= 25; dx += 25) {
			for (int dz = -25; dz <= 25; dz += 25) {
				PlanetTerrain.Column c = terrain.column(x + dx, z + dz);
				if (c.duneSea > 0.1 || c.crystal > 0.1) {
					return true;
				}
			}
		}
		return false;
	}

	/** Whether a building of half-size {@code half} at (x, z) would stand on a city's cliffs, its doors or a hatch. */
	public boolean reserved(int x, int z, int half) {
		for (long i = cell(x) - 1; i <= cell(x) + 1; i++) {
			Spot c = city(i);
			if (c != null) {
				double d = c.distance(x, z);
				if (d > 330 - half && d < 490 + half) {
					return true;
				}
			}
			for (Shaft s : shafts(i)) {
				if (Math.hypot(s.x - x, s.z - z) < half * 1.42 + 14) {
					return true;
				}
			}
		}
		return false;
	}
}
