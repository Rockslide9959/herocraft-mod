package com.projecthero.mod.space.viltrum;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7 a ruined imperial city on Viltrum, built in code from the city's seed (the same blocks whichever chunk asks; see
 * docs/VILTRUM_PLANET_REFERENCE.md).
 *
 * <pre>
 *   plaza    r 22, polished blackstone with red-sandstone rings, red banners round it, a broken giant statue on a pedestal
 *   roads    four, 5 wide, out to the wall
 *   spires   6-10 dark-stone towers 30-85 tall, hollow with a door to the plaza, windows, a red stripe and banners; most broken off
 *            (jagged tops, rubble, a fallen piece); the intact ones have a pointed cap and a gold tip. The tallest keeps a chest
 *   ruins    4-8 roofless houses with broken walls
 *   wall     a ring at r 72-74, 6-10 high, with gaps; openings at the roads
 * </pre>
 */
public final class ViltrumCityBuilder {
	public static final String LOOT = "projecthero:chests/space/viltrum_ruins";
	public static final int PLAZA_R = 22, WALL_IN = 72, WALL_OUT = 74;

	private static final BlockState AIR = Blocks.AIR.defaultBlockState(), PBB = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
			CRACKED = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), BB = Blocks.BLACKSTONE.defaultBlockState(),
			PB = Blocks.POLISHED_BLACKSTONE.defaultBlockState(), GB = Blocks.GILDED_BLACKSTONE.defaultBlockState(),
			TILES = Blocks.DEEPSLATE_TILES.defaultBlockState(), PD = Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
			CUT = Blocks.CUT_RED_SANDSTONE.defaultBlockState(), RED = Blocks.RED_TERRACOTTA.defaultBlockState(),
			RNB = Blocks.RED_NETHER_BRICKS.defaultBlockState(), GOLD = Blocks.GOLD_BLOCK.defaultBlockState(), SAND = Blocks.RED_SAND.defaultBlockState(),
			SLAB = Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState();

	/** A spire: centre, half-width, full height, the height it's broken at (0 = whole), its door side. */
	public record Spire(int x, int z, int half, int height, int broken, Direction door) {
		public int x0() {
			return x - half;
		}

		public int x1() {
			return x + half;
		}

		public int z0() {
			return z - half;
		}

		public int z1() {
			return z + half;
		}
	}

	/** A roofless house: corners, wall height. */
	public record Ruin(int x0, int z0, int x1, int z1, int height) {
	}

	/** Everything placed in one city (pure). */
	public record Layout(ViltrumTerrain.City city, List<Spire> spires, List<Ruin> ruins, int statueTurn, int statueBreak) {
	}

	private ViltrumCityBuilder() {
	}

	private static double h(long seed, long a, long b, long salt) {
		return ViltrumPlan.hash(seed, a, b, salt);
	}

	/** True when (x, z) is on one of the four roads (or the plaza), measured from the city centre. */
	static boolean road(int dx, int dz, double r) {
		return r >= PLAZA_R - 1 && r <= WALL_OUT + 1 && (Math.abs(dx) <= 2 || Math.abs(dz) <= 2);
	}

	public static Layout layout(ViltrumTerrain.City c) {
		long s = c.seed();
		List<Spire> spires = new ArrayList<>();
		List<int[]> taken = new ArrayList<>(); // x0, z0, x1, z1 (with room round them)
		taken.add(new int[] { c.x() - PLAZA_R - 2, c.z() - PLAZA_R - 2, c.x() + PLAZA_R + 2, c.z() + PLAZA_R + 2 });
		int want = 6 + (int) (h(s, 1, 0, 11) * 5);
		for (int i = 0; i < 60 && spires.size() < want; i++) {
			double a = h(s, i, 1, 12) * Math.PI * 2, r = 30 + h(s, i, 2, 13) * 36;
			int half = 2 + (int) (h(s, i, 3, 14) * 3);
			int x = c.x() + (int) Math.round(Math.cos(a) * r), z = c.z() + (int) Math.round(Math.sin(a) * r);
			if (Math.abs(x - c.x()) <= half + 4 || Math.abs(z - c.z()) <= half + 4) {
				continue; // keep the roads clear
			}
			int[] box = { x - half - 4, z - half - 4, x + half + 4, z + half + 4 };
			if (overlaps(taken, box) || Math.hypot(x - c.x(), z - c.z()) + half > WALL_IN - 3) {
				continue;
			}
			taken.add(box);
			int height = 30 + (int) (Math.pow(h(s, i, 4, 15), 0.8) * 55);
			int broken = h(s, i, 5, 16) < 0.62 ? (int) (height * (0.35 + 0.5 * h(s, i, 6, 17))) : 0;
			int dx = c.x() - x, dz = c.z() - z;
			Direction door = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
			spires.add(new Spire(x, z, half, height, broken, door));
		}
		List<Ruin> ruins = new ArrayList<>();
		int wantRuins = 4 + (int) (h(s, 2, 0, 21) * 5);
		for (int i = 0; i < 60 && ruins.size() < wantRuins; i++) {
			double a = h(s, i, 1, 22) * Math.PI * 2, r = 28 + h(s, i, 2, 23) * 36;
			int w = 6 + (int) (h(s, i, 3, 24) * 5), d = 6 + (int) (h(s, i, 4, 25) * 5);
			int x = c.x() + (int) Math.round(Math.cos(a) * r) - w / 2, z = c.z() + (int) Math.round(Math.sin(a) * r) - d / 2;
			int[] box = { x - 2, z - 2, x + w + 2, z + d + 2 };
			if (overlaps(taken, box) || Math.abs(x + w / 2 - c.x()) <= w / 2 + 4 || Math.abs(z + d / 2 - c.z()) <= d / 2 + 4
					|| Math.hypot(x + w / 2.0 - c.x(), z + d / 2.0 - c.z()) + Math.max(w, d) > WALL_IN - 2) {
				continue;
			}
			taken.add(box);
			ruins.add(new Ruin(x, z, x + w, z + d, 4 + (int) (h(s, i, 5, 26) * 4)));
		}
		return new Layout(c, spires, ruins, (int) (h(s, 3, 0, 31) * 4), (int) (h(s, 4, 0, 32) * 3));
	}

	private static boolean overlaps(List<int[]> taken, int[] b) {
		for (int[] t : taken) {
			if (b[0] <= t[2] && b[2] >= t[0] && b[1] <= t[3] && b[3] >= t[1]) {
				return true;
			}
		}
		return false;
	}

	/** Draws the city into {@code d}'s clip. */
	public static void build(ViltrumDraw d, ViltrumTerrain.City c) {
		int reach = WALL_OUT + 12;
		if (!d.touches(c.x() - reach, c.z() - reach, c.x() + reach, c.z() + reach)) {
			return;
		}
		Layout l = layout(c);
		ground(d, c);
		for (Ruin r : l.ruins()) {
			ruin(d, c, r);
		}
		Spire tallest = null;
		for (Spire sp : l.spires()) {
			spire(d, c, sp);
			if (tallest == null || sp.height() > tallest.height()) {
				tallest = sp;
			}
		}
		if (tallest != null && tallest.half() >= 2) {
			d.entity(tallest.x(), c.y() + 2, tallest.z(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, tallest.door()), LOOT,
					c.seed() ^ 0x10C7L);
		}
		statue(d, c, l.statueTurn(), l.statueBreak());
	}

	/** The plaza, the roads, the wall and the plaza's banners, column by column. */
	private static void ground(ViltrumDraw d, ViltrumTerrain.City c) {
		int y = c.y(), x0 = Math.max(d.x0, c.x() - WALL_OUT - 1), x1 = Math.min(d.x1, c.x() + WALL_OUT + 1);
		int z0 = Math.max(d.z0, c.z() - WALL_OUT - 1), z1 = Math.min(d.z1, c.z() + WALL_OUT + 1);
		long s = c.seed();
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				int dx = x - c.x(), dz = z - c.z();
				double r = Math.sqrt((double) dx * dx + (double) dz * dz);
				if (r < PLAZA_R) {
					boolean ring = r >= 10 && r < 11 || r >= 18 && r < 19;
					d.set(x, y, z, ring ? CUT : h(s, x, z, 41) < 0.1 ? CRACKED : PB);
				} else if (road(dx, dz, r) && r < WALL_IN) {
					d.set(x, y, z, h(s, x, z, 42) < 0.15 ? SAND : h(s, x, z, 43) < 0.2 ? CRACKED : PBB);
				}
				if (r >= WALL_IN && r < WALL_OUT && !(Math.abs(dx) <= 3 || Math.abs(dz) <= 3)) {
					double a = Math.atan2(dz, dx);
					int seg = (int) Math.floor((a + Math.PI) / (Math.PI / 9)); // 18 segments of 20 degrees
					if (h(s, seg, 0, 44) < 0.35) {
						continue; // fallen
					}
					int top = 6 + (int) (h(s, seg, 1, 45) * 5) - (int) (h(s, x, z, 46) * 3);
					for (int k = 1; k <= top; k++) {
						d.set(x, y + k, z, k == top && h(s, x, z, 47) < 0.4 ? SLAB : k % 5 == 0 ? RNB : h(s, x * 3L, z + k, 48) < 0.12 ? CRACKED : PBB);
					}
				}
			}
		}
		// red banners round the plaza, off the roads
		for (int i = 0; i < 8; i++) {
			double a = Math.PI / 8 + i * Math.PI / 4;
			int bx = c.x() + (int) Math.round(Math.cos(a) * (PLAZA_R - 2)), bz = c.z() + (int) Math.round(Math.sin(a) * (PLAZA_R - 2));
			int rot = Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(c.x() - bx, bz - c.z())) / 22.5)), 16); // facing the statue
			d.set(bx, y + 1, bz, PBB);
			d.entity(bx, y + 2, bz, Blocks.RED_BANNER.defaultBlockState().setValue(BannerBlock.ROTATION, rot), null, 0);
		}
	}

	private static void spire(ViltrumDraw d, ViltrumTerrain.City c, Spire sp) {
		int y0 = c.y() + 1;
		long s = c.seed() ^ (sp.x() * 341873128712L + sp.z() * 132897987541L);
		int full = sp.height(), cut = sp.broken() > 0 ? sp.broken() : full;
		int pad = sp.half() + 6;
		if (!d.touches(sp.x() - pad - 12, sp.z() - pad - 12, sp.x() + pad + 12, sp.z() + pad + 12)) {
			return;
		}
		for (int x = sp.x0(); x <= sp.x1(); x++) {
			for (int z = sp.z0(); z <= sp.z1(); z++) {
				int ox = x - sp.x(), oz = z - sp.z();
				int ring = Math.max(Math.abs(ox), Math.abs(oz));
				int top = sp.broken() > 0 ? cut + (int) (h(s, x, z, 51) * 5) - 2 : full;
				for (int k = 0; k <= top; k++) {
					int half = k < full * 0.6 ? sp.half() : k < full * 0.85 ? Math.max(1, sp.half() - 1) : Math.max(1, sp.half() - 2);
					if (ring > half) {
						continue;
					}
					BlockState b;
					boolean shell = ring == half, corner = Math.abs(ox) == half && Math.abs(oz) == half;
					if (k == 0) {
						b = PB; // the floor
					} else if (!shell) {
						b = AIR;
					} else if (corner) {
						b = TILES;
					} else {
						boolean mid = (Math.abs(ox) == half ? oz : ox) == 0;
						Direction face = Math.abs(ox) == half ? (ox > 0 ? Direction.EAST : Direction.WEST) : (oz > 0 ? Direction.SOUTH : Direction.NORTH);
						if (mid && face == sp.door() && k <= 3) {
							b = AIR; // the door
						} else if (mid && Math.floorMod(k, 7) >= 3 && Math.floorMod(k, 7) <= 4 && k > 5) {
							b = AIR; // windows
						} else if (mid && face == sp.door().getOpposite() && k < full * 0.7) {
							b = RNB; // the red stripe
						} else {
							b = h(s, x * 7L + k, z, 52) < 0.1 ? CRACKED : PBB;
						}
					}
					d.set(x, y0 + k, z, b);
				}
			}
		}
		// banners hung on the stripe's face, every ten blocks
		Direction out = sp.door().getOpposite();
		for (int k = 8; k < Math.min(cut - 2, full * 0.7); k += 10) {
			for (int side : new int[] { -1, 1 }) {
				int half = k < full * 0.6 ? sp.half() : Math.max(1, sp.half() - 1);
				if (half < 2) {
					continue;
				}
				int bx = sp.x() + out.getStepX() * (half + 1) + (out.getAxis() == Direction.Axis.Z ? side : 0);
				int bz = sp.z() + out.getStepZ() * (half + 1) + (out.getAxis() == Direction.Axis.X ? side : 0);
				d.entity(bx, y0 + k, bz, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, out), null, 0);
			}
		}
		if (sp.broken() == 0) {
			// the cap: a stepped point and a gold tip
			int half = Math.max(1, sp.half() - 2);
			for (int k = 1; k <= half + 1; k++) {
				int hh = half + 1 - k;
				d.box(sp.x() - hh, y0 + full + k, sp.z() - hh, sp.x() + hh, y0 + full + k, sp.z() + hh, k == 1 ? RNB : PBB);
			}
			d.set(sp.x(), y0 + full + half + 2, sp.z(), GOLD);
		} else {
			// rubble round the foot and the fallen top lying on the ground
			int n = 8 + (int) (h(s, 1, 1, 53) * 10);
			for (int i = 0; i < n; i++) {
				int rx = sp.x() + (int) Math.round((h(s, i, 2, 54) * 2 - 1) * (sp.half() + 5));
				int rz = sp.z() + (int) Math.round((h(s, i, 3, 55) * 2 - 1) * (sp.half() + 5));
				if (Math.max(Math.abs(rx - sp.x()), Math.abs(rz - sp.z())) <= sp.half()) {
					continue;
				}
				d.set(rx, y0, rz, h(s, i, 4, 56) < 0.5 ? BB : h(s, i, 5, 57) < 0.5 ? CRACKED : SLAB);
			}
			double a = h(s, 2, 2, 58) * Math.PI * 2;
			int len = 5 + (int) (h(s, 3, 3, 59) * 7), fx = (int) Math.round(Math.cos(a)), fz = (int) Math.round(Math.sin(a));
			if (fx != 0 || fz != 0) {
				for (int k = 0; k < len; k++) {
					int px = sp.x() + fx * (sp.half() + 3 + k), pz = sp.z() + fz * (sp.half() + 3 + k);
					d.box(px - (fz != 0 ? 1 : 0), y0, pz - (fx != 0 ? 1 : 0), px + (fz != 0 ? 1 : 0), y0 + (k % 3 == 0 ? 1 : 0), pz + (fx != 0 ? 1 : 0),
							k == len - 1 ? RNB : PBB);
				}
			}
		}
	}

	private static void ruin(ViltrumDraw d, ViltrumTerrain.City c, Ruin r) {
		if (!d.touches(r.x0(), r.z0(), r.x1(), r.z1())) {
			return;
		}
		long s = c.seed() ^ (r.x0() * 73428767L + r.z0() * 912931L);
		int y0 = c.y() + 1, midX = (r.x0() + r.x1()) / 2, midZ = (r.z0() + r.z1()) / 2;
		for (int x = r.x0(); x <= r.x1(); x++) {
			for (int z = r.z0(); z <= r.z1(); z++) {
				boolean edge = x == r.x0() || x == r.x1() || z == r.z0() || z == r.z1();
				if (!edge) {
					d.set(x, y0 - 1, z, h(s, x, z, 61) < 0.25 ? SAND : CUT);
					continue;
				}
				if (x == midX && (z == r.z0() || z == r.z1()) || z == midZ && x == r.x0()) {
					continue; // doorways
				}
				// broken in runs: a smooth wobble decides how much of the wall is left
				double run = Math.sin((x + z) * 0.7 + h(s, 0, 0, 62) * 6) * 0.5 + 0.5;
				int top = (int) Math.round(r.height() * (0.25 + 0.75 * run)) - (int) (h(s, x, z, 63) * 2);
				for (int k = 0; k < top; k++) {
					d.set(x, y0 + k, z, k == 0 ? PBB : h(s, x + k, z, 64) < 0.5 ? Blocks.RED_SANDSTONE.defaultBlockState() : PBB);
				}
			}
		}
	}

	/**
	 * The broken statue of a Viltrumite on a pedestal in the plaza: legs, a red cape, one arm raised, the emblem on the chest. {@code turn}
	 * faces it one of four ways; {@code broken}: 0 whole, 1 the raised arm lies on the plaza, 2 the head does.
	 */
	private static void statue(ViltrumDraw d, ViltrumTerrain.City c, int turn, int broken) {
		int cx = c.x(), cz = c.z(), y = c.y();
		if (!d.touches(cx - 12, cz - 12, cx + 12, cz + 12)) {
			return;
		}
		Rot rot = new Rot(d, cx, cz, turn);
		rot.box(-3, y + 1, -3, 3, y + 3, 3, PBB);
		for (int i = -3; i <= 3; i++) {
			rot.set(i, y + 3, -3, GB);
			rot.set(i, y + 3, 3, GB);
			rot.set(-3, y + 3, i, GB);
			rot.set(3, y + 3, i, GB);
		}
		int b = y + 4;
		rot.box(-2, b, 0, -1, b + 6, 1, PD); // legs
		rot.box(1, b, 0, 2, b + 6, 1, PD);
		rot.box(-3, b + 7, -1, 3, b + 13, 1, PD); // torso
		rot.box(-1, b + 10, -1, 1, b + 11, -1, RED); // the emblem
		rot.box(-3, b + 2, 2, 3, b + 13, 2, RED); // the cape
		rot.box(-5, b + 7, -1, -4, b + 12, 0, PD); // the left arm, hanging
		if (broken == 1) {
			rot.box(4, b + 11, -1, 5, b + 13, 0, PD); // a stump; the arm lies on the plaza
			rot.box(6, y + 1, -7, 7, y + 2, -2, PD);
		} else {
			rot.box(4, b + 11, -1, 5, b + 19, 0, PD); // the right arm, raised, a fist
			rot.box(3, b + 19, -2, 6, b + 21, 1, PD);
		}
		if (broken == 2) {
			rot.box(-1, b + 14, -1, 1, b + 14, 1, PD); // the neck; the head lies on the plaza
			rot.box(-8, y + 1, -9, -6, y + 3, -7, PD);
			rot.set(-7, y + 2, -10, Blocks.BLACK_TERRACOTTA.defaultBlockState());
		} else {
			rot.box(-1, b + 14, -1, 1, b + 16, 1, PD); // the head
			rot.box(-1, b + 17, 0, 1, b + 17, 1, Blocks.BLACK_TERRACOTTA.defaultBlockState()); // hair
		}
	}

	/** Local statue coordinates turned a quarter {@code turn} times round (cx, cz). Front is local -z. */
	private record Rot(ViltrumDraw d, int cx, int cz, int turn) {
		int wx(int u, int v) {
			return cx + switch (turn) {
				case 1 -> -v;
				case 2 -> -u;
				case 3 -> v;
				default -> u;
			};
		}

		int wz(int u, int v) {
			return cz + switch (turn) {
				case 1 -> u;
				case 2 -> -v;
				case 3 -> -u;
				default -> v;
			};
		}

		void set(int u, int y, int v, BlockState s) {
			d.set(wx(u, v), y, wz(u, v), s);
		}

		void box(int u0, int y0, int v0, int u1, int y1, int v1, BlockState s) {
			d.box(wx(u0, v0), y0, wz(u0, v0), wx(u1, v1), y1, wz(u1, v1), s);
		}
	}
}
