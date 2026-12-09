package com.projecthero.mod.space;

import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel: every number and formula the transitions, the skies, the air and the HUD share, as pure functions so
 * the gametests can check them without the datapack dimensions (GameTestServer has none).
 *
 * <h2>The space frame</h2>
 * Space ({@code projecthero:space}, Y 0..1024) sits on top of the Earth: below its Y 0 is the overworld's Y 3,000. Leaving
 * Earth at overworld (x, 3000, z) puts you at space ({@link #wrap}(x), {@link #SPACE_ARRIVAL_Y}, {@link #wrap}(z)), so every
 * base on Earth comes up within {@link #WRAP_HALF} blocks of the solar system's centre and the Moon is about a minute away.
 * Coming back down, the overworld X/Z is your entry point plus how far you moved in space, 1:1 ({@link #unwrap}).
 */
public final class SpaceMath {
	/** Overworld Y where the hand-off to space happens. */
	public static final double EARTH_SPACE_Y = 3_000.0; // v0.18.2 (user): "Lower the space height from 6000 to 3000" (v0.17.7: 10k to 6k)
	/** Space Y you arrive at from Earth (a few blocks above the space floor, so you don't bounce straight back). */
	public static final double SPACE_ARRIVAL_Y = 8.0;
	/** Overworld Y you arrive at from space (a few blocks below the hand-off line). */
	public static final double EARTH_ARRIVAL_Y = EARTH_SPACE_Y - 8.0; // v0.17.7: just under the hand-off line (2,992)
	/** Below this space Y you fall back to Earth. */
	public static final double SPACE_FLOOR_Y = 0.0;
	/** Earth coordinates are folded into a window this many blocks either side of the space origin. */
	public static final int WRAP_HALF = 1024;
	/** Planet surface blocks per space block of offset from the planet's centre (arrival and departure spots). */
	public static final double SURFACE_SCALE = 8.0;

	/** The overworld sky starts changing above the build limit. */
	public static final double SKY_START_Y = 320.0;

	/**
	 * The rendered Earth: a cube of this half-size whose top face is the overworld's Y 0 (space Y -3,000). v0.17.7 cubes: it was a
	 * 64,000 sphere, which as a cube would just be a flat floor; at half the climb the top face fills the view below at the hand-off
	 * (edges 45 degrees down) and its sides show from the far planets.
	 */
	public static final double EARTH_HALF = 3_000.0; // v0.18.2: halved with the climb, so it looks the same at the hand-off
	/** The Earth cube's centre in space coordinates. */
	public static final Vec3 EARTH_CENTRE = new Vec3(0, -EARTH_SPACE_Y - EARTH_HALF, 0);
	/** One turn of the Earth cube about the vertical axis, in ticks. */
	public static final long EARTH_SPIN_PERIOD = 50_000L;

	private SpaceMath() {
	}

	// ---------------------------------------------------------------- Earth <-> space

	/** Folds an overworld X or Z into the space window [-WRAP_HALF, WRAP_HALF). */
	public static double wrap(double v) {
		double w = 2.0 * WRAP_HALF;
		double r = (v + WRAP_HALF) % w;
		if (r < 0) {
			r += w;
		}
		return r - WRAP_HALF;
	}

	/**
	 * The overworld X (or Z) for space coordinate {@code space}, given where the player last left Earth ({@code entry}, overworld):
	 * their entry plus how far they moved in space since, exactly 1:1.
	 */
	public static double unwrap(double space, double entry) {
		return entry + (space - wrap(entry));
	}

	/** Whether an overworld player at {@code y} should be handed to space. */
	public static boolean earthToSpace(double y) {
		return y >= EARTH_SPACE_Y;
	}

	/** Whether a space player at {@code y} should fall back to Earth. */
	public static boolean spaceToEarth(double y) {
		return y < SPACE_FLOOR_Y;
	}

	/** The space position for an overworld position at the hand-off. */
	public static Vec3 earthToSpacePos(Vec3 overworld) {
		return new Vec3(wrap(overworld.x), SPACE_ARRIVAL_Y + Math.max(0, overworld.y - EARTH_SPACE_Y), wrap(overworld.z));
	}

	/** The overworld position for a space position below the floor, given the player's last Earth exit point. */
	public static Vec3 spaceToEarthPos(Vec3 space, double entryX, double entryZ) {
		return new Vec3(unwrap(space.x, entryX), EARTH_ARRIVAL_Y, unwrap(space.z, entryZ));
	}

	/**
	 * Altitude above the Earth's surface (the overworld's Y 0) for the HUD and the skies: the overworld Y on Earth, 3,000 + Y in
	 * space. NaN elsewhere.
	 */
	public static double earthAltitude(boolean overworld, boolean space, double y) {
		if (overworld) {
			return y;
		}
		if (space) {
			return EARTH_SPACE_Y + y;
		}
		return Double.NaN;
	}

	/** The camera's position in the space frame, from the overworld (the sky above Y 320 is drawn in this frame). */
	public static Vec3 overworldToSpaceFrame(double x, double y, double z) {
		return new Vec3(wrap(x), y - EARTH_SPACE_Y, wrap(z));
	}

	// ---------------------------------------------------------------- the overworld sky's fades (all 0 at or below Y 320)

	public static double smooth(double edge0, double edge1, double x) {
		double t = (x - edge0) / (edge1 - edge0);
		t = t < 0 ? 0 : t > 1 ? 1 : t;
		return t * t * (3 - 2 * t);
	}

	/** Sky blue to deep navy, Y 320 -> 600 (v0.18.2: the climb is 3,000, every band halved again). */
	public static float navyFade(double y) {
		return (float) smooth(SKY_START_Y, 600, y);
	}

	/** Navy to black, Y 600 -> 1800. */
	public static float blackFade(double y) {
		return (float) smooth(600, 1800, y);
	}

	/** Stars in daylight and the hard white sun, Y 600 -> 1800. */
	public static float starFade(double y) {
		return (float) smooth(600, 1800, y);
	}

	/** The curved Earth below the world edge, Y 480 -> 1350. */
	public static float earthFade(double y) {
		return (float) smooth(480, 1350, y);
	}

	/** The Moon and the planets as discs, Y 1500 -> 2250. */
	public static float planetFade(double y) {
		return (float) smooth(1500, 2250, y);
	}

	/** The fog thins out, Y 320 -> 600. */
	public static float fogThin(double y) {
		return (float) smooth(SKY_START_Y, 600, y);
	}

	/** The air starts thinning here on Earth (v0.18.2: 900 with the 3,000 climb; 1,800 with 6,000, 3,000 with 10,000). */
	public static final double AIR_THIN_START_Y = 900.0;

	/** Vanilla's own sky is fully covered above this altitude (the overworld draws only the space sky). */
	public static boolean fullSpaceSky(double y) {
		return y >= 1950;
	}

	/** Air thinness on Earth: 0 up to Y 900, linear to 1 (none) at Y 3,000. */
	public static float earthAirThinness(double y) {
		if (y <= AIR_THIN_START_Y) {
			return 0f;
		}
		return (float) Math.min(1.0, (y - AIR_THIN_START_Y) / (EARTH_SPACE_Y - AIR_THIN_START_Y));
	}

	// ---------------------------------------------------------------- planets: arrival and departure

	/** The surface X/Z you arrive at for a space offset (dx, dz) from the planet's centre. */
	public static double[] arrivalSpot(double dx, double dz) {
		return new double[] { dx * SURFACE_SCALE, dz * SURFACE_SCALE };
	}

	/**
	 * Where you come out in space leaving a planet from surface (sx, sz): just outside its atmosphere, on the side matching the
	 * spot, so {@link #arrivalSpot} would bring you back near where you left.
	 */
	public static Vec3 departurePos(Vec3 centre, double atmosphere, double sx, double sz) {
		Vec3 dir = departureDir(atmosphere, sx, sz);
		// v0.17.7 cubes: the air is a cube turning about Y, so go far enough along dir to clear it at any spin -- either above its
		// top face or horizontally past the circle its corners sweep (a horizontal distance h is at least h / sqrt 2 on some axis)
		double clear = Math.max(Math.abs(dir.y), Math.hypot(dir.x, dir.z) / Math.sqrt(2));
		return centre.add(dir.scale((atmosphere + 16) / clear));
	}

	/** The outward direction (unit) you leave a planet in, from surface (sx, sz). */
	public static Vec3 departureDir(double atmosphere, double sx, double sz) {
		double ox = sx / SURFACE_SCALE, oz = sz / SURFACE_SCALE;
		double h = Math.sqrt(ox * ox + oz * oz);
		double max = atmosphere * 0.9;
		if (h > max) {
			ox *= max / h;
			oz *= max / h;
			h = max;
		}
		double oy = Math.sqrt(Math.max(0, atmosphere * atmosphere - h * h));
		return new Vec3(ox, oy, oz).normalize();
	}

	/** The velocity on arrival at a planet: the same speed, pointing down, capped so nobody slams in. */
	public static Vec3 arrivalVelocity(Vec3 v) {
		double vy = -Math.abs(v.y);
		Vec3 out = new Vec3(v.x, vy, v.z);
		double len = out.length();
		return len > 2.0 ? out.scale(2.0 / len) : out;
	}

	// ---------------------------------------------------------------- falls in low gravity

	/**
	 * The fall distance that matches a downward speed (blocks/tick) under Earth gravity: a landing in low gravity hurts like the
	 * impact speed, not like the height fallen. (v^2 / 2g with vanilla's 0.08 g, drag ignored.)
	 */
	public static float equivalentFallDistance(double downSpeed) {
		if (downSpeed <= 0) {
			return 0f;
		}
		return (float) (downSpeed * downSpeed / (2.0 * 0.08));
	}

	/** The fall distance kept in a gravity of {@code factor} (0..1): never more than the impact speed's Earth equivalent. */
	public static float cappedFallDistance(float fallDistance, double downSpeed, double factor) {
		if (factor >= 1.0 || fallDistance <= 0) {
			return fallDistance;
		}
		return Math.min(fallDistance, equivalentFallDistance(downSpeed));
	}

	/** Terminal falling speed (blocks/tick) with vanilla's drag at gravity {@code factor} (Earth 3.92). */
	public static double terminalSpeed(double factor) {
		return 0.08 * factor * 0.98 / 0.02;
	}

	// ---------------------------------------------------------------- the nav HUD

	/** Distance from {@code from} to a body's surface (its visible radius), never negative. */
	public static double distanceToSurface(Vec3 from, Vec3 centre, double radius) {
		return Math.max(0, from.distanceTo(centre) - radius);
	}

	/**
	 * The bearing of {@code target} relative to where the player looks, in degrees: 0 = straight ahead, +90 = to the right,
	 * +-180 = behind. {@code yaw} is Minecraft's (0 = +Z, 90 = -X).
	 */
	public static double relativeBearing(Vec3 from, Vec3 target, float yaw) {
		double dx = target.x - from.x, dz = target.z - from.z;
		double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
		double d = targetYaw - yaw;
		d = ((d % 360) + 540) % 360 - 180;
		return d;
	}

	/** The elevation of {@code target} from {@code from}, degrees (+90 straight up). */
	public static double elevation(Vec3 from, Vec3 target) {
		double dx = target.x - from.x, dy = target.y - from.y, dz = target.z - from.z;
		return Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
	}

	/** Seconds to cover {@code blocks} at {@code blocksPerSecond}. */
	public static double travelSeconds(double blocks, double blocksPerSecond) {
		return blocks / blocksPerSecond;
	}
}
