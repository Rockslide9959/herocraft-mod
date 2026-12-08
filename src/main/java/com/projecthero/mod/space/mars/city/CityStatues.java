package com.projecthero.mod.space.mars.city;

import static com.projecthero.mod.space.mars.city.CityHomes.*;
import static com.projecthero.mod.space.mars.city.CityPlan.*;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2: statues of the champions of the games, in four poses and any size: a body of rounded limbs, measured in statue heights. */
final class CityStatues {
	private static final int STONE = 0, BRONZE = 1, BLADE = 2, GLOW = 3, SHIELD = 4;

	private record Limb(double ax, double ay, double az, double bx, double by, double bz, double r0, double r1, int mat) {
		/** How far outside the limb (negative: inside). */
		double out(double x, double y, double z) {
			double dx = bx - ax, dy = by - ay, dz = bz - az, l = dx * dx + dy * dy + dz * dz;
			double k = l == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / l));
			double ex = x - ax - k * dx, ey = y - ay - k * dy, ez = z - az - k * dz;
			return Math.sqrt(ex * ex + ey * ey + ez * ez) - (r0 + (r1 - r0) * k);
		}
	}

	private static final Limb[][] POSES = { pose(0), pose(1), pose(2), pose(3) };

	private CityStatues() {
	}

	private static void limb(List<Limb> l, int mat, double r0, double r1, double... p) {
		for (int i = 0; i + 5 < p.length; i += 3) {
			l.add(new Limb(p[i], p[i + 1], p[i + 2], p[i + 3], p[i + 4], p[i + 5], r0, r1, mat));
		}
	}

	private static Limb[] pose(int i) {
		List<Limb> l = new ArrayList<>();
		double step = i == 1 ? 0.08 : 0;
		for (int s = -1; s <= 1; s += 2) {
			double z = s > 0 ? step : -step / 2;
			limb(l, STONE, 0.052, 0.07, s * 0.1, 0, z, s * 0.075, 0.46, 0);
			limb(l, BRONZE, 0.05, 0.058, s * 0.1, 0.02, z + 0.045, s * 0.095, 0.2, z + 0.01); // greaves
			limb(l, STONE, 0.09, 0.105, s * 0.035, 0.55, 0, s * 0.07, 0.72, 0); // chest
			limb(l, BRONZE, 0.07, 0.06, s * 0.19, 0.77, 0, s * 0.17, 0.8, 0); // pauldrons
			limb(l, GLOW, 0.013, 0.013, s * 0.028, 0.895, 0.06, s * 0.028, 0.895, 0.072); // eyes
		}
		limb(l, BRONZE, 0.14, 0.095, 0, 0.36, 0, 0, 0.5, 0); // the war skirt
		limb(l, STONE, 0.05, 0.062, 0, 0.8, 0, 0, 0.9, 0.01);
		limb(l, BRONZE, 0.03, 0.03, 0, 0.86, -0.08, 0, 1.0, -0.03, 0, 0.98, 0.05); // the crest
		switch (i) {
			case 0 -> { // both hands on a sword set point down
				for (int s = -1; s <= 1; s += 2) {
					limb(l, STONE, 0.045, 0.037, s * 0.2, 0.74, 0, s * 0.16, 0.58, 0.1, 0, 0.52, 0.19);
				}
				limb(l, BLADE, 0.016, 0.036, 0, 0.0, 0.2, 0, 0.45, 0.2);
				limb(l, BRONZE, 0.022, 0.022, -0.1, 0.46, 0.2, 0.1, 0.46, 0.2);
				limb(l, BRONZE, 0.018, 0.032, 0, 0.46, 0.2, 0, 0.59, 0.2);
			}
			case 1 -> { // a spear raised, a shield forward
				limb(l, STONE, 0.045, 0.037, -0.2, 0.76, 0, -0.27, 0.92, 0, -0.25, 1.06, 0.05);
				limb(l, BRONZE, 0.014, 0.014, -0.25, 0.96, -0.35, -0.25, 1.15, 0.42);
				limb(l, BLADE, 0.036, 0.005, -0.25, 1.15, 0.42, -0.25, 1.18, 0.54);
				limb(l, STONE, 0.045, 0.037, 0.2, 0.74, 0, 0.2, 0.62, 0.1, 0.12, 0.6, 0.2);
				limb(l, SHIELD, 0, 0, 0.12, 0.6, 0.23, 0.12, 0.6, 0.24);
			}
			case 2 -> { // four arms: two blades crossed overhead, two fists on the hips
				for (int s = -1; s <= 1; s += 2) {
					limb(l, STONE, 0.045, 0.037, s * 0.2, 0.76, 0, s * 0.32, 0.86, 0, s * 0.3, 1.02, 0.03);
					limb(l, BLADE, 0.032, 0.006, s * 0.3, 1.0, 0.03, s * 0.1, 1.3, 0.03);
					limb(l, STONE, 0.04, 0.034, s * 0.15, 0.64, 0, s * 0.27, 0.56, 0.02, s * 0.13, 0.48, 0.07);
				}
			}
			default -> { // a hammer over the shoulder, a fist to the crowd
				limb(l, STONE, 0.045, 0.037, -0.2, 0.74, 0, -0.24, 0.6, 0.08, -0.2, 0.74, 0.14);
				limb(l, BRONZE, 0.016, 0.016, -0.2, 0.68, 0.2, -0.2, 0.92, -0.2);
				limb(l, BLADE, 0.065, 0.065, -0.28, 0.93, -0.22, -0.12, 0.93, -0.22);
				limb(l, STONE, 0.045, 0.045, 0.2, 0.76, 0, 0.25, 0.94, 0.02, 0.22, 1.1, 0.04);
			}
		}
		return l.toArray(Limb[]::new);
	}

	/** A statue on its plinth at the plan's (u, v), facing plan quarter {@code t}. */
	static void champion(CityLayout l, int u, int v, int h, int t, int pose) {
		CityPlan p = l.p;
		int x = p.wx(u, v), z = p.wz(u, v), r = h / 5 + 1, y = p.top(x, z);
		boolean great = h >= 30;
		for (int dx = -r; dx <= r && !great; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				byte k = p.kind(x + dx, z + dz);
				if (k == CityPlan.ROCK || k == LAVA || k == WATER || p.taken(x + dx, z + dz)) {
					return;
				}
			}
		}
		if (!great) {
			p.level(x - r, z - r, x + r, z + r, y, PLAZA);
		}
		p.take(x - r, z - r, x + r, z + r);
		int reach = h * 2 / 3;
		p.add(x - reach, z - reach, x + reach, z + reach, c -> {
			c.fill(x - r, y - (great ? 40 : 1), z - r, x + r, y + 2, z + r, BRICKS);
			c.fill(x - r + 1, y + 3, z - r + 1, x + r - 1, y + 3, z + r - 1, POLISHED);
			for (int q = 0; q < 4; q++) {
				c.set(q < 2 ? x - r : x + r, y + 3, (q & 1) == 0 ? z - r : z + r, LANTERN);
				c.set(x + (q < 2 ? q == 0 ? -r : r : 0), y + 2, z + (q < 2 ? 0 : q == 2 ? -r : r), GLYPHS);
			}
			draw(p, c, x, y + 4, z, h, p.turn + t, pose, false);
		});
	}

	/** A warrior {@code h} blocks tall with its feet at (x, y, z), facing quarter {@code t}. */
	static void draw(CityPlan p, Canvas c, int x, int y, int z, int h, int t, int pose, boolean bronze) {
		Limb[] limbs = POSES[pose & 3];
		int half = (int) (h * 0.4) + 1, front = (int) (h * 0.58) + 1;
		double min = 0.45 / h;
		for (int wx = Math.max(c.x0, x - front); wx <= Math.min(c.x0 + 15, x + front); wx++) {
			for (int wz = Math.max(c.z0, z - front); wz <= Math.min(c.z0 + 15, z + front); wz++) {
				int lx = turnX(wx - x, wz - z, -t), lz = turnZ(wx - x, wz - z, -t);
				if (Math.abs(lx) > half || lz < -half) {
					continue;
				}
				for (int q = 0; q <= h * 1.32; q++) {
					int mat = material(limbs, lx / (double) h, (q + 0.4) / h, lz / (double) h, min);
					if (mat >= 0) {
						c.set(wx, y + q, wz, block(p, mat, bronze, p.hash(wx, y + q, wz)));
					}
				}
			}
		}
	}

	private static int material(Limb[] limbs, double x, double y, double z, double min) {
		int mat = -1;
		double best = 0;
		for (Limb l : limbs) {
			if (l.mat == SHIELD) {
				double e = Math.hypot(x - l.ax, y - l.ay);
				if (e < 0.17 && Math.abs(z - l.az) < Math.max(0.02, min)) {
					return e < 0.045 ? GLOW : e > 0.135 ? BRONZE : BLADE;
				}
				continue;
			}
			double d = l.out(x, y, z) - (l.r0 + l.r1 < 0.09 ? min * 0.6 : 0); // thin things never vanish between the blocks
			if (d < 0 && l.mat == GLOW) {
				return GLOW;
			}
			if (d < best) {
				best = d;
				mat = l.mat;
			}
		}
		return mat;
	}

	private static BlockState block(CityPlan p, int mat, boolean bronze, double hash) {
		return switch (mat) {
			case BRONZE -> bronze ? st(Blocks.WAXED_EXPOSED_CUT_COPPER) : hash < 0.3 ? st(Blocks.WAXED_WEATHERED_CUT_COPPER) : PATINA;
			case BLADE -> st(Blocks.POLISHED_BLACKSTONE);
			case GLOW -> HEART;
			default -> bronze ? COPPER : hash < 0.25 ? st(Blocks.SMOOTH_RED_SANDSTONE) : POLISHED;
		};
	}
}
