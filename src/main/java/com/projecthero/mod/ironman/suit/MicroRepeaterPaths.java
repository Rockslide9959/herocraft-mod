package com.projecthero.mod.ironman.suit;

import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (approved from the film sheet, the Mark 42 test): the ways a called part flies in. Each part picks one from the ways that suit
 * where it lands, by the call's seed, so every viewer sees the same and no two calls look alike; now and then one shoots past him and
 * swings back. Only the way changes: when it leaves and lands is {@link MicroRepeaterSchedule}'s. Rushed and rescued parts come straight.
 */
public final class MicroRepeaterPaths {
	/** OVER = the plain arc; LOW = skimming the ground; BEHIND = round to his back; ABOVE = up, then down on him; ROUND = a wide curve to the far side. */
	public enum Way {
		OVER, LOW, BEHIND, ABOVE, ROUND
	}

	/** The share of the flight an overshooting part takes to get past him. */
	private static final double PAST = 0.66;

	private MicroRepeaterPaths() {
	}

	private static int pick(long seed, int salt, int n) {
		long h = (seed ^ salt * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 29) * 0x94D049BB133111EBL;
		return (int) Long.remainderUnsigned(h ^ h >>> 32, n);
	}

	private static Way[] ways(Part p) {
		return switch (p) {
			case HELMET -> new Way[] { Way.ABOVE, Way.BEHIND, Way.ROUND };
			case FACEPLATE -> new Way[] { Way.OVER };
			case CHEST -> new Way[] { Way.OVER, Way.LOW, Way.ABOVE };
			case BACK -> new Way[] { Way.BEHIND };
			case RIGHT_SHOULDER, LEFT_SHOULDER -> new Way[] { Way.ABOVE, Way.BEHIND, Way.ROUND, Way.OVER };
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> new Way[] { Way.OVER, Way.LOW, Way.ROUND, Way.BEHIND };
			case RIGHT_HIP, LEFT_HIP -> new Way[] { Way.LOW, Way.BEHIND, Way.ROUND };
			case RIGHT_BOOT, LEFT_BOOT -> new Way[] { Way.LOW, Way.LOW, Way.ROUND, Way.BEHIND };
		};
	}

	public static Way way(Part p, long seed) {
		Way[] w = ways(p);
		return w[pick(seed, p.ordinal() + 1, w.length)];
	}

	/** One part a call shoots past him and swings back; in every other call a second does. Never the head, chest or back pieces. */
	public static boolean overshoots(Part p, long seed) {
		Part[] may = { Part.RIGHT_GAUNTLET, Part.LEFT_SHOULDER, Part.RIGHT_HIP, Part.LEFT_GAUNTLET, Part.RIGHT_SHOULDER, Part.LEFT_HIP };
		int a = pick(seed, 77, may.length);
		return p == may[a] || pick(seed, 78, 2) == 0 && p == may[(a + 3) % may.length];
	}

	/**
	 * Where the part is at {@code f} (0..1) of its flight from {@code start} to {@code stop} (its place on the body right now).
	 * {@code feet}, {@code yaw}: the wearer; {@code straight}: the plain arc whatever the seed says.
	 */
	public static Vec3 at(Part p, long seed, boolean straight, Vec3 start, Vec3 stop, Vec3 feet, float yaw, float f) {
		Vec3 dir = stop.subtract(start);
		double dist = dir.length(), flat = Math.hypot(dir.x, dir.z);
		Vec3 on = flat < 1e-3 ? new Vec3(0, 0, 1) : new Vec3(dir.x / flat, 0, dir.z / flat);
		Vec3 side = new Vec3(-on.z, 0, on.x);
		float e = f < 0.5f ? 2 * f * f : 1 - 2 * (1 - f) * (1 - f);
		Way way = straight ? Way.OVER : way(p, seed);
		int hand = pick(seed, 40 + p.ordinal(), 2) == 0 ? 1 : -1;
		if (!straight && overshoots(p, seed)) {
			// past him on one side, round, and back onto its place
			Vec3 past = stop.add(on.scale(1.5)).add(side.scale(hand * 0.95)).add(0, 0.35, 0);
			Vec3 run = on.scale(2.2);
			if (f < PAST) {
				double g = f / PAST;
				return cubic(start, start.lerp(past, 0.35).add(0, 0.15 * dist + 0.4, 0), past.subtract(run), past, g * g * (2 - g));
			}
			double g = (f - PAST) / (1 - PAST);
			return cubic(past, past.add(run.scale((1 - PAST) / PAST)), stop.add(on.scale(0.9)).add(side.scale(hand * 0.5)).add(0, 0.25, 0), stop,
					g + g * g - g * g * g);
		}
		double r = Math.toRadians(yaw);
		Vec3 back = new Vec3(Math.sin(r), 0, -Math.cos(r));
		return switch (way) {
			case LOW -> {
				Vec3 a = start.lerp(stop, 0.3), b = stop.subtract(on.scale(Math.min(1.6, flat * 0.4)));
				yield cubic(start, new Vec3(a.x, feet.y + 0.1, a.z).add(side.scale(hand * 0.08 * dist)), new Vec3(b.x, feet.y + 0.05, b.z), stop, e);
			}
			case BEHIND -> cubic(start, start.lerp(stop, 0.45).add(side.scale(hand * (0.3 * dist + 1.0))).add(0, 0.8, 0),
					stop.add(back.scale(2.8)).add(0, 0.5, 0), stop, e);
			case ABOVE -> cubic(start, start.lerp(stop, 0.3).add(0, 0.35 * dist + 1.8, 0), stop.add(0, 3.2, 0).subtract(on.scale(0.4)), stop, e);
			case ROUND -> cubic(start, start.lerp(stop, 0.5).add(side.scale(hand * (0.4 * dist + 1.4))).add(0, 0.5, 0),
					stop.add(side.scale(hand * 2.2)).add(on.scale(1.6)).add(0, 0.3, 0), stop, e);
			default -> {
				double sway = ((p.ordinal() % 2 == 0) ? 1 : -1) * (0.12 + 0.05 * (p.ordinal() % 3)) * dist;
				Vec3 c = start.lerp(stop, 0.5).add(0, 0.22 * dist + 0.6, 0).add(side.scale(sway));
				yield start.scale((1 - e) * (1 - e)).add(c.scale(2 * (1 - e) * e)).add(stop.scale(e * e));
			}
		};
	}

	private static Vec3 cubic(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
		double u = 1 - t;
		return a.scale(u * u * u).add(b.scale(3 * u * u * t)).add(c.scale(3 * u * t * t)).add(d.scale(t * t * t));
	}
}
