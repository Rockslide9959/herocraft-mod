package com.projecthero.mod.ironman.suit;

import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (approved from the film sheet, the Mark 42 test): the side a called part comes on from. Each part picks one from those that suit
 * where it lands, by the call's seed, so no two calls look alike; now and then one shoots past him and swings back. It is the last turn of
 * a real flight ({@code flight.SuitFlight}): taken only where there is room for it. Rushed and rescued parts come straight.
 */
public final class MicroRepeaterPaths {
	/** OVER = straight on; LOW = up from the ground in front; BEHIND = round to his back; ABOVE = up, then down on him; ROUND = wide round one side. */
	public enum Way {
		OVER, LOW, BEHIND, ABOVE, ROUND
	}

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

	/** The point it turns at, from its place on the body, or null to come straight on. {@code on}: the way it is coming (level, unit). */
	public static Vec3 turn(Part p, long seed, Vec3 on, float yaw, double heightOverFeet) {
		int hand = pick(seed, 40 + p.ordinal(), 2) == 0 ? 1 : -1;
		if (overshoots(p, seed)) {
			return on.scale(1.5).add(new Vec3(-on.z, 0, on.x).scale(hand * 0.95)).add(0, 0.35, 0); // past him, and back
		}
		double r = Math.toRadians(yaw);
		Vec3 front = new Vec3(-Math.sin(r), 0, Math.cos(r)), side = new Vec3(front.z, 0, -front.x);
		return switch (way(p, seed)) {
			case LOW -> front.scale(1.5).add(0, 0.35 - heightOverFeet, 0);
			case BEHIND -> front.scale(-1.9).add(0, 0.3, 0);
			case ABOVE -> new Vec3(0, 1.9, 0);
			case ROUND -> side.scale(1.8 * hand).add(0, 0.2, 0);
			default -> null;
		};
	}
}
