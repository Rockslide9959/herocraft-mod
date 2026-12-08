package com.projecthero.mod.space.mars.trials.place;

import com.projecthero.mod.space.SpaceBlocks;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2 Trials of Ares: the arena's great shape as a pure function of position (slot-local), one {@link Col} per column so a chunk
 * costs next to nothing. The hand-placed parts (statues, the ruler's box, the prison) come on top from {@link TrialsDetail}.
 */
public final class ArenaShape {
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	/** Tier k: its first radius, its lowest seat row's top block. Each is 22 deep and climbs 1 per 2. */
	public static final int[] TIER_R = {84, 109, 134};
	public static final int[] TIER_Y = {77, 98, 120};
	public static final int TIER_DEPTH = 22;

	private static final class P {
		static final BlockState ROCK = SpaceBlocks.MARTIAN_ROCK.defaultBlockState();
		static final BlockState POLISHED = SpaceBlocks.POLISHED_MARTIAN_ROCK.defaultBlockState();
		static final BlockState BRICKS = SpaceBlocks.MARTIAN_ROCK_BRICKS.defaultBlockState();
		static final BlockState SAND = SpaceBlocks.MARTIAN_SAND.defaultBlockState();
		static final BlockState PALE = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		static final BlockState PALE_SAND = Blocks.SANDSTONE.defaultBlockState();
		static final BlockState LIGHT = Blocks.LIGHT.defaultBlockState();
		static final BlockState SMOOTH = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
		static final BlockState CUT = Blocks.CUT_RED_SANDSTONE.defaultBlockState();
		static final BlockState CHISELED = Blocks.CHISELED_RED_SANDSTONE.defaultBlockState();
		static final BlockState DARK = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		static final BlockState DARK_SMOOTH = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
		static final BlockState BLACK = Blocks.BLACKSTONE.defaultBlockState();
		static final BlockState GILDED = Blocks.GILDED_BLACKSTONE.defaultBlockState();
		static final BlockState GOLD = Blocks.GOLD_BLOCK.defaultBlockState();
		static final BlockState GLOW = Blocks.SHROOMLIGHT.defaultBlockState();
		static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
		static final BlockState TERRACOTTA = Blocks.TERRACOTTA.defaultBlockState();
		static final BlockState RED_TERRACOTTA = Blocks.RED_TERRACOTTA.defaultBlockState();
		static final BlockState ORANGE_TERRACOTTA = Blocks.ORANGE_TERRACOTTA.defaultBlockState();
		static final BlockState BROWN_TERRACOTTA = Blocks.BROWN_TERRACOTTA.defaultBlockState();
		static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
		static final BlockState RED_WOOL = Blocks.RED_WOOL.defaultBlockState();
		static final BlockState BLACK_WOOL = Blocks.BLACK_WOOL.defaultBlockState();
		static final BlockState GLASS = Blocks.RED_STAINED_GLASS.defaultBlockState();
		static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.NORTH, true).setValue(IronBarsBlock.SOUTH, true)
				.setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true);
		static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	}

	/** One column: everything that does not depend on the height. */
	public static final class Col {
		final int x, z;
		final double r, a;
		final int gate;
		/** Across and out from the nearest gate's middle line. */
		final double gu, gv;
		final int ground, ceiling;
		final double n;

		Col(int x, int z) {
			this.x = x;
			this.z = z;
			this.r = Math.sqrt(x * x + z * z);
			double ang = Math.atan2(-x, z);
			this.a = ang < 0 ? ang + Math.PI * 2 : ang;
			this.gate = (int) Math.round(a / (Math.PI / 4)) % 8;
			double g = TrialsPlan.gateAngle(gate);
			this.gu = x * Math.cos(g) + z * Math.sin(g);
			this.gv = -x * Math.sin(g) + z * Math.cos(g);
			this.n = noise(x, z);
			this.ground = groundTop(r, a);
			this.ceiling = r < TrialsPlan.OUTER_R ? (int) Math.round(dome(r) + n * 3 * Mth.clamp((150 - r) / 60, 0.15, 1)) : 0;
		}

		public double r() {
			return r;
		}
	}

	private ArenaShape() {
	}

	public static Col col(int x, int z) {
		return new Col(x, z);
	}

	static double noise(int x, int z) {
		return 0.45 * Math.sin(x * 0.09 + 1.7 * Math.sin(z * 0.05)) + 0.35 * Math.sin(z * 0.13 + 1.3 * Math.sin(x * 0.07 + 2)) + 0.2 * Math.sin((x + z) * 0.31);
	}

	static int hash(int x, int y, int z) {
		int h = x * 73428767 ^ y * 912931 ^ z * 42317861;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7fffffff;
	}

	public static double dome(double r) {
		return 152 + 44 * Math.sqrt(Math.max(0, 1 - r / 166 * (r / 166)));
	}

	/** Y of the highest solid block of the bowl (gates and hand-built parts aside). */
	public static int groundTop(double r, double a) {
		if (r < TrialsPlan.FLOOR_R) {
			return TrialsPlan.FLOOR - 1;
		}
		if (r < TIER_R[0]) {
			return TrialsPlan.WALL_TOP;
		}
		for (int t = 0; t < 3; t++) {
			if (r < TIER_R[t] + TIER_DEPTH) {
				return TIER_Y[t] + (int) ((r - TIER_R[t]) / 2);
			}
			if (t < 2 && r < TIER_R[t + 1]) {
				return TIER_Y[t + 1]; // the arcade's wall
			}
		}
		return 131;
	}

	/** Is this a spot for a spectator? ({@code row}: 0..10 in tier {@code t}.) Keeps the aisles, statues, boxes and gates clear. */
	public static boolean seat(int tier, int row, double angle) {
		double r = TIER_R[tier] + row * 2 + 1;
		double step = Math.PI / 8;
		double off = Math.abs(angle / step - Math.round(angle / step)) * step * r;
		int k = Math.floorMod((int) Math.round(angle / step), 16);
		if (k % 2 == 1) {
			return off > (tier < 2 ? 15 : 13); // a statue stands here
		}
		if (k == 8) {
			return off > (tier < 2 ? 21 : 2.6);
		}
		if (k == 0 && tier == 0) {
			return off > 11;
		}
		return off > 2.6;
	}

	/** The block at {@code y} in this column. Never null. */
	public static BlockState at(Col c, int y) {
		double r = c.r;
		if (r > TrialsPlan.ROCK_R || y < 0 || y > TrialsPlan.DOME + 12) {
			return AIR;
		}
		if (y < 2) {
			return P.BEDROCK;
		}
		if (r < TrialsPlan.FLOOR_R) {
			if (y < TrialsPlan.FLOOR) {
				return under(c, y);
			}
		} else if (r < 104 && inGate(c, y)) {
			return gate(c, y);
		} else if (y <= c.ground) {
			return bowl(c, y);
		}
		if (r >= TrialsPlan.OUTER_R) {
			return rock(c, y);
		}
		// the colonnade over the last tier
		if (r >= 156 && y > 131) {
			if (y > 152) {
				return y <= 154 ? P.DARK : rock(c, y);
			}
			double s = c.a * 158;
			double w = Math.abs(Mth.positiveModulo(s, 11.0316) - 5.5);
			if (r < 159 && w < 1.6) {
				return y == 132 || y == 152 ? P.GILDED : P.POLISHED;
			}
			if (r < 159 && y > 148 && w < 2.8) {
				return P.POLISHED;
			}
			return r >= 163 ? (y % 6 == 3 && w > 4.8 ? P.GLOW : P.BRICKS) : AIR;
		}
		return over(c, y);
	}

	// ---------------------------------------------------------------- below the floor

	private static BlockState under(Col c, int y) {
		double r = c.r;
		double lx = c.x, lz = c.z - TrialsPlan.LIFT_Z;
		double lift = lx * lx + lz * lz;
		if (y >= TrialsPlan.PRISON && lift <= TrialsPlan.LIFT_R * TrialsPlan.LIFT_R) {
			return AIR;
		}
		if (y >= TrialsPlan.PRISON && lift <= 46) {
			return y == TrialsPlan.FLOOR - 1 ? P.GILDED : y % 8 == 0 ? P.DARK_SMOOTH : P.BRICKS;
		}
		if (y == TrialsPlan.FLOOR - 1) {
			return floor(c);
		}
		double pit = TrialsPlan.PIT_R + c.n * 2.5 + (hash(c.x >> 1, y >> 2, c.z >> 1) % 100) / 70.0;
		if (y >= TrialsPlan.PIT_FLOOR && y < 60 && r < pit) {
			return AIR;
		}
		if (y == TrialsPlan.PIT_FLOOR - 1 && r < pit) {
			// dark rock, split by glowing cracks; old bones
			double vein = Math.sin(c.x * 0.21 + 1.9 * Math.sin(c.z * 0.13)) + Math.sin(c.z * 0.19 + 1.6 * Math.sin(c.x * 0.11 + 1));
			int h = hash(c.x, 1, c.z) % 100;
			return Math.abs(vein) < 0.07 ? P.GLOW : Math.abs(vein) < 0.2 ? P.BLACK : h == 0 ? P.BONE : c.n > 0.3 ? P.DARK_SMOOTH : Blocks.SMOOTH_BASALT.defaultBlockState();
		}
		if (y < 50 && r >= pit && r < pit + 3) {
			return hash(c.x, y, c.z) % 90 == 0 ? P.MAGMA : hash(c.x >> 2, y >> 2, c.z >> 2) % 3 == 0 ? P.BLACK : Blocks.BASALT.defaultBlockState();
		}
		return rock(c, y);
	}

	/** The fighting floor: sand swept over a huge inlaid sun, rings and eight spokes. */
	private static BlockState floor(Col c) {
		double r = c.r;
		int h = hash(c.x, 7, c.z) % 100;
		double spoke = Math.abs(c.a / (Math.PI / 4) - Math.round(c.a / (Math.PI / 4))) * (Math.PI / 4) * r;
		if (r < 4.5) {
			return r < 2 ? P.GOLD : P.GILDED;
		}
		if (Math.abs(r - 14) < 0.8 || Math.abs(r - 46) < 0.9 || Math.abs(r - 76.5) < 1.1) {
			return h < 15 ? P.BLACK : P.DARK_SMOOTH;
		}
		// the sun's rays
		double ray = Math.abs(Mth.positiveModulo(c.a, Math.PI / 8) - Math.PI / 16) / (Math.PI / 16);
		if (r > 14 && r < 14 + 30 * (1 - ray)) {
			return h < 12 ? P.SAND : h < 22 ? P.CUT : P.RED_TERRACOTTA;
		}
		if (r > 46 && spoke < 1.3) {
			return h < 15 ? P.SAND : P.RED_TERRACOTTA;
		}
		if (r < 14) {
			return h < 20 ? P.PALE_SAND : P.PALE;
		}
		double drift = c.n + (h - 50) / 160.0;
		// pale sand, blown red towards the wall, with old stains
		drift += Math.max(0, r - 60) / 45;
		return drift > 0.62 ? P.SAND : drift > 0.5 ? P.SMOOTH : drift < -0.72 ? P.TERRACOTTA : h < 35 ? P.PALE_SAND : P.PALE;
	}

	static BlockState rock(Col c, int y) {
		int band = Math.floorMod(y + (int) Math.round(c.n * 3), 23);
		int h = hash(c.x, y, c.z) % 100;
		if (band < 2) {
			return P.BROWN_TERRACOTTA;
		}
		if (band == 7 || band == 8) {
			return h < 70 ? P.RED_TERRACOTTA : P.ROCK;
		}
		if (band == 15) {
			return P.ORANGE_TERRACOTTA;
		}
		return h < 4 ? P.TERRACOTTA : P.ROCK;
	}

	// ---------------------------------------------------------------- the bowl

	private static boolean inGate(Col c, int y) {
		int hw = TrialsPlan.gateHalfWidth(c.gate), h = TrialsPlan.gateHeight(c.gate);
		double u = Math.abs(c.gu);
		if (u > hw + 2 || y < TrialsPlan.FLOOR || y > TrialsPlan.FLOOR + h + 2) {
			return false;
		}
		return c.gv > 78 && c.gv < 103;
	}

	private static BlockState gate(Col c, int y) {
		int hw = TrialsPlan.gateHalfWidth(c.gate), h = TrialsPlan.gateHeight(c.gate);
		double u = Math.abs(c.gu);
		double up = y - TrialsPlan.FLOOR;
		// a pointed arch
		double top = h - Math.pow(u / hw, 3) * hw * 0.8;
		if (u <= hw && up < top) {
			if (c.gv >= 82 && c.gv < 83.45) {
				return P.BARS;
			}
			return c.gv > 101 ? Blocks.BLACK_CONCRETE.defaultBlockState() : AIR;
		}
		if (c.gv < 85) {
			return up > top + 1.2 && u < 1.2 ? P.GOLD : y % 5 == 0 ? P.GILDED : P.DARK;
		}
		return P.BLACK;
	}

	/** True where the closed gate's bars stand (the hazards raise and lower them). */
	public static boolean gateBar(Col c, int y) {
		return c.r >= TrialsPlan.FLOOR_R && c.r < 104 && inGate(c, y) && gate(c, y) == P.BARS;
	}

	public static BlockState bars() {
		return P.BARS;
	}

	private static BlockState bowl(Col c, int y) {
		double r = c.r;
		int depth = c.ground - y;
		if (r < TIER_R[0]) {
			return wall(c, y);
		}
		for (int t = 0; t < 3; t++) {
			double in = r - TIER_R[t];
			if (in < TIER_DEPTH) {
				if (depth > 3) {
					return rock(c, y);
				}
				double s = Math.abs(c.a / (Math.PI / 8) - Math.round(c.a / (Math.PI / 8))) * (Math.PI / 8) * r;
				if (s < 2.2) {
					return P.CUT;
				}
				boolean edge = in % 2 < 1;
				int h = hash(c.x, y, c.z) % 100;
				return depth == 0 ? (edge ? P.POLISHED : h < 12 ? P.ROCK : P.BRICKS) : P.BRICKS;
			}
			if (t < 2 && r < TIER_R[t + 1]) {
				return arcade(c, y, t);
			}
		}
		return depth == 0 ? ((c.x + c.z & 3) == 0 ? P.DARK_SMOOTH : P.POLISHED) : rock(c, y);
	}

	private static BlockState wall(Col c, int y) {
		int up = y - TrialsPlan.FLOOR;
		if (up < 0) {
			return rock(c, y);
		}
		double s = Mth.positiveModulo(c.a * 81, 10.603);
		double w = Math.abs(s - 5.3);
		if (y >= TrialsPlan.WALL_TOP - 1) {
			return y == TrialsPlan.WALL_TOP ? P.CUT : w > 4.4 ? P.GOLD : P.GILDED;
		}
		if (c.r < 81.2 && w > 4.0) {
			return up < 2 ? P.DARK_SMOOTH : P.DARK;
		}
		if (up == 0 || up == 10) {
			return P.DARK_SMOOTH;
		}
		if (up > 3 && up < 8 && w < 1.5 && c.r < 81.4) {
			return P.CHISELED;
		}
		return hash(c.x, y, c.z) % 9 == 0 ? P.ROCK : P.BRICKS;
	}

	/** The tall wall behind a tier: arches with a light in each, red banners between them. */
	private static BlockState arcade(Col c, int y, int t) {
		int base = TIER_Y[t] + TIER_DEPTH / 2;
		double in = c.r - TIER_R[t] - TIER_DEPTH;
		int up = y - base;
		if (up < 0) {
			return rock(c, y);
		}
		double len = Math.PI * 2 * 107 / 64;
		double s = Mth.positiveModulo(c.a * 107, len);
		double w = Math.abs(s - len / 2);
		int idx = (int) (c.a * 107 / len);
		if (y == c.ground) {
			return P.CUT;
		}
		if (y == c.ground - 1) {
			return w > 4.2 ? P.GOLD : P.DARK_SMOOTH;
		}
		if (idx % 2 == 0) {
			double top = 7 - w * w * 0.35;
			if (w < 3 && up < top) {
				return in < 1.9 ? AIR : up == 3 && w < 1 ? P.GLOW : P.BLACK;
			}
			return w < 4 && up < top + 1.5 ? P.DARK : P.BRICKS;
		}
		if (in < 1 && w < 2.1 && up < 8) {
			return up == 0 || up == 7 ? P.GOLD : w > 1.4 ? P.BLACK_WOOL : up == 4 && w < 0.7 ? P.GOLD : P.RED_WOOL;
		}
		return P.BRICKS;
	}

	// ---------------------------------------------------------------- the air and the dome

	private static BlockState over(Col c, int y) {
		double r = c.r;
		// unseen light over the sand and the stands, as if the crystal's glow really reached them
		if (Math.floorMod(c.x, 11) == 5 && Math.floorMod(c.z, 11) == 5 && r < 156 && y == (r < TrialsPlan.FLOOR_R ? TrialsPlan.FLOOR + 9 : c.ground + 5)) {
			return P.LIGHT;
		}
		if (y < 100) {
			return AIR;
		}
		// eight banners as long as a street, hanging from the dome over the gates
		double bu = Math.abs(c.gu);
		if (c.gv >= 104 && c.gv < 105 && bu < 7 && y <= c.ceiling && y > 127 + bu) {
			double my = y - 152;
			// the sign of Mars: a spear out of a shield
			boolean spear = bu < 0.9 && my < 5 && my > -5 || my >= 5 && my < 13 && bu < (13 - my) * 0.5 || Math.abs(Math.hypot(bu, my + 9) - 4) < 0.75;
			return spear || y <= 129 + bu ? P.GOLD : bu > 5.4 ? P.BLACK_WOOL : P.RED_WOOL;
		}
		// the great crystal hanging from the middle of the dome, and its eight children
		if (r < 34) {
			double best = crystal(c.x, c.z, 0, 0, y, 148, 9.5);
			for (int i = 0; i < 8 && best > 1; i++) {
				double a = i * Math.PI / 4 + 0.3;
				best = Math.min(best, crystal(c.x, c.z, Math.sin(a) * 17, Math.cos(a) * 17, y, 166 + (i % 3) * 4, 5.0));
			}
			if (best < 1) {
				return best < 0.62 ? P.GLOW : P.GLASS;
			}
		}
		// hanging braziers on black chains
		if (r > 48 && r < 62) {
			int i = (int) Math.round(c.a / (Math.PI / 4)) % 8;
			double a = i * Math.PI / 4;
			double dx = c.x + Math.sin(a) * 55, dz = c.z - Math.cos(a) * 55;
			double d = Math.sqrt(dx * dx + dz * dz);
			int by = 124;
			if (y >= by && y < by + 4 && d < 2.5 + (y - by) * 0.9) {
				return y == by + 3 ? (d < 4 ? (d < 2.5 ? Blocks.LAVA_CAULDRON.defaultBlockState() : P.MAGMA) : P.GOLD) : y == by + 2 && d < 3 ? P.GLOW : P.DARK;
			}
			if (y >= by + 4 && d < 1.2 && y <= c.ceiling) {
				return (y + (Math.abs(dx) > Math.abs(dz) ? 2 : 0)) % 4 < 3 && d < 1.1 ? P.BLACK : AIR;
			}
		}
		if (y <= c.ceiling) {
			// stalactites
			int cx = Math.floorDiv(c.x, 13), cz = Math.floorDiv(c.z, 13);
			int h = hash(cx, 3, cz);
			if (h % 3 == 0 && r > 36) {
				double sx = cx * 13 + 3 + h / 3 % 7, sz = cz * 13 + 3 + h / 21 % 7;
				double d = Math.hypot(c.x + 0.5 - sx, c.z + 0.5 - sz);
				int len = 7 + h / 147 % 12;
				if (c.ceiling - y < len - d * len / 3.4) {
					return rock(c, y);
				}
			}
			return AIR;
		}
		return rock(c, y);
	}

	/** Below 1 inside a hanging six-sided spike. */
	private static double crystal(double x, double z, double cx, double cz, int y, int tip, double width) {
		double dx = x - cx, dz = z - cz;
		double six = Math.max(Math.abs(dx), Math.max(Math.abs(dx * 0.5 + dz * 0.866), Math.abs(dx * 0.5 - dz * 0.866)));
		double w = y < tip ? 0 : Math.min(width, 0.6 + (y - tip) * width / 22.0);
		return w <= 0 ? 9 : six / w;
	}
}
