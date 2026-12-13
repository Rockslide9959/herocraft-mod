package com.projecthero.mod.space.viltrum;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7 Thragg's Imperial Arena: a colosseum 124 blocks across, drawn column by column from the centre (pure: the same blocks for the
 * generator, the reset after every duel and the tests).
 *
 * <pre>
 *   r  0-30   the raised fighting floor (top Y 83): polished blackstone, red rings and spokes, shroomlights at r 20, a gilded rim,
 *             four campfire braziers; the Challenge Dais in the middle (three steps, the dais block on top at Y 86)
 *   r 30-34   a red-sand pit round the floor
 *   r 34-35   the podium wall
 *   r 35-54   the stands: one block up per block out, Y 86..104, a red row every fifth
 *   r 54-60   the outer wall to Y 108, red bands, sixteen arches on its face, crenellations
 *   r 60-62   sixteen buttresses to Y 112 with shroomlight caps
 *   gates     east, south and west: 9 wide, 11 high, through the wall and the stands to the pit (the south gate meets the road)
 *   throne    the north side: a balcony at Y 98 over the stands, a gold throne, red carpet, a canopy, red banners
 * </pre>
 */
public final class ViltrumArenaBuilder {
	public static final int AX = ViltrumPlan.ARENA_X, AZ = ViltrumPlan.ARENA_Z, G = ViltrumPlan.GROUND_Y, F = ViltrumPlan.FLOOR_Y;
	public static final int FLOOR_R = 30, PIT_R = 34, STANDS_R = 35, WALL_R = 54, OUTER_R = 60, R = ViltrumPlan.ARENA_RADIUS;
	public static final int WALL_TOP = G + 28, BALCONY = G + 18, TOP = G + 36, BOTTOM = G - 3;
	/** The throne's line (z), the half-width of the throne sector (radians) and the gates (angles from north, clockwise). */
	public static final int THRONE_Z = AZ - 48;
	public static final double THRONE_HALF = 0.24;
	public static final double[] GATES = { Math.PI / 2, Math.PI, -Math.PI / 2 };
	public static final double GATE_HALF = 4.5;

	private static final BlockState AIR = Blocks.AIR.defaultBlockState(), PBB = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
			CRACKED = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), BB = Blocks.BLACKSTONE.defaultBlockState(),
			PB = Blocks.POLISHED_BLACKSTONE.defaultBlockState(), GB = Blocks.GILDED_BLACKSTONE.defaultBlockState(),
			CHISELED = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(), RNB = Blocks.RED_NETHER_BRICKS.defaultBlockState(),
			LIGHT = Blocks.SHROOMLIGHT.defaultBlockState(), GOLD = Blocks.GOLD_BLOCK.defaultBlockState(), SAND = Blocks.RED_SAND.defaultBlockState(),
			RSST = Blocks.RED_SANDSTONE.defaultBlockState(), CARPET = Blocks.RED_CARPET.defaultBlockState(),
			CAMPFIRE = Blocks.CAMPFIRE.defaultBlockState(),
			SEAT = Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);

	private ViltrumArenaBuilder() {
	}

	private static BlockState banner(Direction facing) {
		return Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, facing);
	}

	/** Draws every arena column inside {@code d}'s clip. */
	public static void build(ViltrumDraw d) {
		if (!d.touches(AX - R, AZ - R, AX + R, AZ + R)) {
			return;
		}
		for (int x = Math.max(d.x0, AX - R); x <= Math.min(d.x1, AX + R); x++) {
			for (int z = Math.max(d.z0, AZ - R); z <= Math.min(d.z1, AZ + R); z++) {
				column(d, x, z);
			}
		}
	}

	/** The angle of (dx, dz) from north (-Z), clockwise (east = +pi/2), -pi..pi. */
	static double angleN(double dx, double dz) {
		return Math.atan2(dx, -dz);
	}

	static double wrap(double a) {
		while (a > Math.PI) {
			a -= Math.PI * 2;
		}
		while (a < -Math.PI) {
			a += Math.PI * 2;
		}
		return a;
	}

	/** Arc distance (blocks, along the circle at r) from angle {@code a} to the nearest of {@code count} evenly spaced angles from {@code first}. */
	static double arc(double r, double a, double first, int count) {
		double step = Math.PI * 2 / count;
		double k = Math.round((a - first) / step);
		return r * wrap(a - (first + k * step));
	}

	/** Arc distance to the nearest gate, or a big number. */
	static double gateArc(double r, double a) {
		double best = 1e9;
		for (double g : GATES) {
			double s = Math.abs(r * wrap(a - g));
			best = Math.min(best, s);
		}
		return best;
	}

	private static double hash(int x, int y, int z) {
		return ViltrumPlan.hash(0xA2E4AL, x * 31L + y, z, 7);
	}

	private static void column(ViltrumDraw d, int x, int z) {
		int dx = x - AX, dz = z - AZ;
		double r = Math.sqrt((double) dx * dx + (double) dz * dz);
		if (r > R + 0.5) {
			return;
		}
		double a = angleN(dx, dz);
		double gs = gateArc(r, a);
		boolean gate = r >= PIT_R - 0.5 && gs <= GATE_HALF;
		boolean throne = Math.abs(a) < THRONE_HALF && r >= STANDS_R && r < WALL_R;
		for (int y = BOTTOM; y <= TOP; y++) {
			BlockState s = at(dx, dz, r, a, y, x, z, gate, gs, throne);
			if (s == CAMPFIRE || s.getBlock() instanceof WallBannerBlock) {
				d.entity(x, y, z, s, null, 0);
			} else {
				d.set(x, y, z, s);
			}
		}
	}

	private static BlockState at(int dx, int dz, double r, double a, int y, int x, int z, boolean gate, double gs, boolean throne) {
		if (y < G) {
			return RSST;
		}
		// the gates: a paved way through the wall and the stands, open to the pit
		if (gate) {
			double top = G + 11 - Math.max(0, gs - 2) * Math.max(0, gs - 2) * 0.8;
			if (y == G) {
				return PBB;
			}
			if (y <= top) {
				return AIR;
			}
			if (y == G + 12 && gs < 0.6 && Math.floorMod((int) r, 6) == 0 && r < WALL_R) {
				return LIGHT;
			}
		}
		if (r < FLOOR_R) {
			return floor(dx, dz, r, a, y);
		}
		if (r < PIT_R) {
			return y == G ? SAND : AIR;
		}
		if (r < STANDS_R) {
			return y <= G + 5 ? PBB : AIR;
		}
		if (r < WALL_R) {
			return throne ? throne(dx, dz, r, a, y) : stands(r, y, x, z);
		}
		if (r < OUTER_R) {
			return wall(r, a, y, x, z);
		}
		// buttresses between the arches (not in the gates)
		if (!gate && Math.abs(arc(r, a, 0, 16)) < 1.6) {
			return y <= G + 31 ? PBB : y == G + 32 ? LIGHT : AIR;
		}
		return y == G ? SAND : AIR;
	}

	private static BlockState floor(int dx, int dz, double r, double a, int y) {
		if (y < F) {
			return PBB;
		}
		if (y == F) {
			if (r >= FLOOR_R - 1.5) {
				return GB;
			}
			if (r >= 24 && r < 25 || r >= 12.5 && r < 13.5) {
				return RNB;
			}
			if (r >= 19.5 && r < 20.5 && Math.abs(arc(r, a, Math.PI / 8, 8)) < 0.6) {
				return LIGHT;
			}
			if (r >= 13.5 && r < 24 && Math.abs(arc(r, a, 0, 8)) < 0.7) {
				return PBB; // eight spokes
			}
			return PB;
		}
		// the Challenge Dais: three steps, the dais block on top
		int ax = Math.abs(dx), az = Math.abs(dz);
		if (y == F + 1 && ax <= 3 && az <= 3) {
			return PBB;
		}
		if (y == F + 2 && ax <= 2 && az <= 2) {
			return GB;
		}
		if (y == F + 3 && ax <= 1 && az <= 1) {
			return dx == 0 && dz == 0 ? ViltrumBlocks.CHALLENGE_DAIS.defaultBlockState() : PB;
		}
		// four braziers on the diagonals
		if (y == F + 1 && ax == 19 && az == 19) {
			return CAMPFIRE;
		}
		return AIR;
	}

	/** The top of the stands at radius r: one up per block out. */
	public static int standTop(double r) {
		return G + 6 + (int) Math.floor(r - STANDS_R);
	}

	private static BlockState stands(double r, int y, int x, int z) {
		int top = standTop(r);
		if (y > top) {
			return AIR;
		}
		if (y < top) {
			return BB;
		}
		int row = (int) Math.floor(r - STANDS_R);
		return row % 5 == 4 ? RNB : hash(x, y, z) < 0.08 ? CRACKED : PBB;
	}

	private static BlockState wall(double r, double a, int y, int x, int z) {
		if (y > WALL_TOP) {
			if (y == WALL_TOP + 1 && r >= OUTER_R - 3 && Math.floorMod((int) Math.floor(a * r / 2), 2) == 0) {
				return PBB; // crenellations
			}
			return AIR;
		}
		if (r >= OUTER_R - 3) {
			double s = arc(r, a, Math.PI / 16, 16); // sixteen arches, between the buttresses
			if (Math.abs(s) < 2.6 && y >= G + 1 && y <= G + 9 - s * s * 0.35) {
				return AIR;
			}
		}
		if (y == G + 10 || y == G + 20) {
			return RNB;
		}
		return hash(x, y, z) < 0.06 ? CRACKED : PBB;
	}

	/** The north side: the stands under a balcony with the throne. */
	private static BlockState throne(int dx, int dz, double r, double a, int y) {
		int x = AX + dx, z = AZ + dz;
		double s = r * a; // arc from the throne's middle line
		double edge = r * THRONE_HALF;
		if (r >= 51) {
			return y <= BALCONY + 12 ? (y % 4 == 0 ? CHISELED : PBB) : AIR; // the back wall
		}
		// the banners on the balcony's front and the back wall
		if (dz == -35 && y == BALCONY - 1 && (dx == 0 || dx == -4 || dx == 4)) {
			return banner(Direction.SOUTH);
		}
		if (dz == -50 && y == BALCONY + 6 && (dx == -3 || dx == 3)) {
			return banner(Direction.SOUTH);
		}
		int top = Math.min(standTop(r), BALCONY - 1);
		if (r >= 36 && (y == BALCONY || y == BALCONY - 1)) {
			return PBB; // the balcony floor, two thick (the banners hang off its front)
		}
		if (r < 36 || y < BALCONY) {
			if (r >= 36 && r < 37.5 && Math.abs(s) > edge - 1.5 && y > top) {
				return CHISELED; // the pillars under the balcony's front corners
			}
			return y > top ? AIR : y < top ? BB : PBB;
		}
		// above the balcony floor
		if (r >= 36 && r < 37 && y == BALCONY + 1) {
			return Math.floorMod((int) Math.floor(s), 2) == 0 ? GB : AIR; // the rail
		}
		if (r >= 37 && r < 39 && Math.abs(s) > edge - 1.5 && y <= BALCONY + 8) {
			return PBB; // the canopy's front pillars
		}
		if (r >= 38 && (y == BALCONY + 9 || y == BALCONY + 8 && r < 39)) {
			return RNB; // the canopy
		}
		// the throne
		if (z == THRONE_Z) {
			if (dx == 0 && y == BALCONY + 1) {
				return SEAT;
			}
			if (Math.abs(dx) == 1 && y == BALCONY + 1) {
				return GOLD;
			}
		}
		if (z == THRONE_Z - 1 && Math.abs(dx) <= 1) {
			if (dx == 0 && y <= BALCONY + 5) {
				return GOLD;
			}
			if (y <= BALCONY + 4) {
				return GB;
			}
			if (dx == 0 && y == BALCONY + 6) {
				return GB;
			}
		}
		if (y == BALCONY + 1 && Math.abs(dx) <= 1 && z > THRONE_Z && z <= AZ - 38) {
			return CARPET;
		}
		return AIR;
	}

	/** Puts the arena back as it was generated (after a duel). Returns how many blocks changed. */
	public static int rebuild(ServerLevel level) {
		int[] changed = { 0 };
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		ViltrumDraw.Sink put = (x, y, z, s) -> {
			m.set(x, y, z);
			if (level.getBlockState(m) != s) {
				level.setBlock(m, s, Block.UPDATE_CLIENTS);
				changed[0]++;
			}
		};
		build(new ViltrumDraw(AX - R, AZ - R, AX + R, AZ + R, level.getMinBuildHeight(), level.getMaxBuildHeight() - 1, put, (x, y, z, s, t, seed) -> {
		}));
		return changed[0];
	}
}
