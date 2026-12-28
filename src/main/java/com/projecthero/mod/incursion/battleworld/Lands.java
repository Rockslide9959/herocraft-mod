package com.projecthero.mod.incursion.battleworld;

import com.projecthero.mod.incursion.latveria.LatveriaPlan;

import net.minecraft.core.BlockPos;

/**
 * v0.18.11 The Incursion, part 4: where everything lies in Battleworld. About 2000 blocks across: Doom's castle in the middle on its rock,
 * a glowing chasm round it, and four lands from four worlds with burning cracks between them. Pure arithmetic, the same on every thread and
 * after every restart. Each new Battleworld lies {@link #SPACING} blocks further east, so nobody ever wakes up in an old one's ruins.
 * Coordinates here are from the middle of the castle rock.
 */
public final class Lands {
	public static final int CITY = 0, FROST = 1, COLONY = 2, DEAD = 3;
	/** What {@link #land} says besides those. */
	public static final int CRACK = 4, CASTLE = 5, HILL = 6, NOWHERE = 7;
	public static final int SPACING = 4096, RADIUS = 1000;
	public static final String[] NAMES = { "city", "frost", "colony", "dead" };
	/** Which way each land lies: x, z. */
	private static final int[][] WAY = { { 1, -1 }, { -1, 1 }, { -1, -1 }, { 1, 1 } };
	/** The castle's coordinates of the middle, the chasm round it, and the ring road. */
	private static final int CX = 120, CZ = 130;
	private static final double CHASM_IN = 82, CHASM_OUT = 106;
	public static final int ROAD = 450;
	/** The giant door's middle (feet), and where the players wake. */
	public static final int DOOR_Z = 128, LEDGE_Z = 182, LEDGE_Y = 124;

	private Lands() {
	}

	// ================================================================ which Battleworld

	/** The number of the Battleworld round {@code x}; may be negative (nothing there). */
	public static int epoch(double x) {
		return Math.floorDiv((int) Math.floor(x) + SPACING / 2, SPACING);
	}

	public static int originX(int epoch) {
		return epoch * SPACING;
	}

	// ================================================================ the places

	/** A levelled place: {@code r} blocks round it are flat. */
	public record Site(int land, String kind, int x, int z, int r) {
		public int y() {
			return base(land);
		}

		public double away(double px, double pz) {
			return Math.hypot(px - x, pz - z);
		}
	}

	public static final Site[] CAMPS = sites("camp", 560, 0, 44), FIELDS = sites("field", 300, 0, 58), VAULTS = sites("vault", 830, 0, 30), PITS = sites("pit", 620, 170, 26);
	/** Three cages in every land. */
	public static final Site[] CAGES = cages();
	private static final Site[] ALL = all();

	private static Site[] sites(String kind, double out, double side, int r) {
		Site[] s = new Site[4];
		for (int l = 0; l < 4; l++) {
			double q = Math.sqrt(0.5);
			int x = (int) Math.round(WAY[l][0] * out * q - WAY[l][1] * side * q), z = (int) Math.round(WAY[l][1] * out * q + WAY[l][0] * side * q);
			s[l] = new Site(l, kind, x, z, r);
		}
		return s;
	}

	private static Site[] cages() {
		Site[] s = new Site[12];
		double[][] at = { { 520, -230 }, { 740, 160 }, { 730, -190 } };
		for (int l = 0; l < 4; l++) {
			for (int i = 0; i < 3; i++) {
				Site a = sites("cage", at[i][0], at[i][1], 9)[l];
				s[l * 3 + i] = a;
			}
		}
		return s;
	}

	private static Site[] all() {
		java.util.List<Site> l = new java.util.ArrayList<>();
		for (Site[] a : new Site[][] { CAMPS, FIELDS, VAULTS, PITS, CAGES }) {
			l.addAll(java.util.List.of(a));
		}
		return l.toArray(new Site[0]);
	}

	/** The levelled place at or round (x, z), {@code edge} blocks beyond its rim count too; or null. */
	public static Site site(double x, double z, double edge) {
		for (Site s : ALL) {
			if (Math.abs(x - s.x) <= s.r + edge && Math.abs(z - s.z) <= s.r + edge && s.away(x, z) <= s.r + edge) {
				return s;
			}
		}
		return null;
	}

	static int base(int land) {
		return switch (land) {
			case CITY -> 80;
			case FROST -> 88;
			case COLONY -> 84;
			default -> 79;
		};
	}

	// ================================================================ the ground

	/** One column: whose it is, and its highest block. */
	public record Column(int land, int top, int bottom, boolean road, boolean rim) {
	}

	private static double wobble(double x, double z) {
		return (noise(x * .05, z * .05) - .5) * 26 + (noise(x * .16, z * .16) - .5) * 8;
	}

	private static double smooth(double a, double b, double v) {
		double t = Math.max(0, Math.min(1, (v - a) / (b - a)));
		return t * t * (3 - 2 * t);
	}

	/** The castle, its rock and its bridge stand here as in Latveria. */
	static boolean castle(int x, int z) {
		int u = (int) LatveriaPlan.u(x + CX), v = (int) LatveriaPlan.v(z + CZ);
		return z < 112 && Math.abs(x) < 110 && z > -110 && LatveriaPlan.first().in(u, v) && LatveriaPlan.first().guarded(u, v) && (Math.hypot(x, z) < CHASM_IN || Math.abs(x) < 9);
	}

	/** Whose land it is, without cracks and castle. */
	static int quarter(double x, double z) {
		return x > 0 ? (z < 0 ? CITY : DEAD) : (z < 0 ? COLONY : FROST);
	}

	private static double wild(int land, double x, double z) {
		double n = noise(x * .03 + 40, z * .03 + 40), f = noise(x * .12, z * .12), wide = noise(x * .008 + 9, z * .008 + 5);
		return switch (land) {
			case CITY -> 80 + (int) (n * 2);
			case FROST -> 76 + n * 20 + f * 5 + wide * 18;
			case COLONY -> 80 + n * 7 + wide * 8;
			default -> 72 + n * 13 + f * 5 + wide * 6;
		};
	}

	public static Column column(int x, int z) {
		double w = wobble(x, z), r = Math.hypot(x, z), edge = RADIUS + (noise(x * .02, z * .02) - .5) * 60 + w * .4;
		if (r > edge) {
			return new Column(NOWHERE, 0, 0, false, false);
		}
		int bottom = (int) (6 + 60 * Math.pow(r / RADIUS, 6) + noise(x * .06 + 3, z * .06) * 12);
		if (castle(x, z)) {
			return new Column(CASTLE, LatveriaPlan.first().height((int) LatveriaPlan.u(x + CX), (int) LatveriaPlan.v(z + CZ)), bottom, false, false);
		}
		int land = quarter(x + w, z + w);
		double hill = Math.hypot(x / 1.25, z - DOOR_Z), ledge = Math.hypot(x, z - LEDGE_Z);
		boolean pad = Math.abs(x) < 26 && z > 105 && z < 146;
		double crack = Math.min(Math.abs(x + w), Math.abs(z + w));
		boolean ring = Math.abs(r - ROAD) < 3.5, chasm = r < CHASM_OUT + w * .15 && !pad;
		Site s = site(x, z, 22);
		double h = wild(land, x, z);
		// up to the hill before the bridge, and the piece of home on its ledge
		double up = Math.max(1 - smooth(22, 62, hill), 1 - smooth(9, 46, ledge));
		h = h + (121 + (LEDGE_Y - 122) * (1 - smooth(9, 34, ledge)) - h) * up; // the ledge is a little higher than the yard: they see the castle when they wake
		if (pad) {
			h = 121;
		} else if (ledge < 9) {
			h = LEDGE_Y - 1;
		}
		if (s != null) {
			h = s.y() + (h - s.y()) * smooth(s.r, s.r + 22, s.away(x, z));
		}
		if (ring) {
			h = 82 + (h - 82) * .35;
		}
		boolean bridge = ring && r > 300;
		if (chasm || crack < 5.5 && up < .3 && !bridge) {
			return new Column(CRACK, 34 + (int) (noise(x * .2, z * .2) * 5), bottom, false, false);
		}
		int kind = up > .02 && (pad || ledge < 26 || hill < 40) ? HILL : land;
		return new Column(kind, (int) Math.round(h), bottom, ring || onStreet(x, z, land, s), crack < 9 || r < CHASM_OUT + 5);
	}

	private static boolean onStreet(int x, int z, int land, Site s) {
		return land == CITY && s == null && (Math.floorMod(x, 40) < 7 || Math.floorMod(z, 40) < 7);
	}

	/** The highest block of the ground itself (what is built on it doesn't count). */
	public static int top(int x, int z) {
		return column(x, z).top;
	}

	/** Nothing of ours stands within {@code r} of here, and it is all one land. */
	static boolean open(int x, int z, int land, int r) {
		double out = Math.hypot(x, z);
		if (out < 190 + r || out > RADIUS - 45 - r || Math.abs(out - ROAD) < r + 6 || site(x, z, r + 4) != null) {
			return false;
		}
		for (int a = -r; a <= r; a += r) {
			for (int b = -r; b <= r; b += r) {
				if (column(x + a, z + b).land != land) {
					return false;
				}
			}
		}
		return true;
	}

	/** Which land's soldiers rule here: 0 to 3, or -1. */
	public static int ruler(double x, double z) {
		int l = column((int) Math.floor(x), (int) Math.floor(z)).land;
		return l < 4 ? l : -1;
	}

	/** Nobody builds or digs here: camps, vaults, battlefields, pits, the hill and the castle. */
	public static boolean guarded(int x, int z) {
		return Math.hypot(x, z) < CHASM_OUT + 4 || Math.abs(x) < 26 && z > 100 && z < 150 || Math.hypot(x, z - LEDGE_Z) < 9 || site(x, z, 1) != null;
	}

	/** Feet on a levelled place, {@code dx, dz} from its middle. */
	public static BlockPos feet(int epoch, Site s, double dx, double dz) {
		return new BlockPos(originX(epoch) + s.x + (int) Math.round(dx), s.y() + 1, s.z + (int) Math.round(dz));
	}

	static double hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1440662683;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
	}

	static double noise(double x, double z) {
		int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
		double a = x - xi, b = z - zi;
		a = a * a * (3 - 2 * a);
		b = b * b * (3 - 2 * b);
		double p = hash(xi, 7, zi) + (hash(xi + 1, 7, zi) - hash(xi, 7, zi)) * a, q = hash(xi, 7, zi + 1) + (hash(xi + 1, 7, zi + 1) - hash(xi, 7, zi + 1)) * a;
		return p + (q - p) * b;
	}
}
