package com.projecthero.mod.space;

import java.util.List;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel: the bodies of the solar system in the space frame ({@link SpaceMath}), shared by the server (landing,
 * the storm) and the client (the sky spheres, the nav HUD). Everything is a pure function of the shared game time.
 *
 * <pre>
 *   body           centre (space)            visible r  landing r   notes
 *   Moon           orbit r 300 at Y 520         90        130       one lap per 8 overworld days, round the space origin
 *   Mars           (2400, 600, -1600)          110        160
 *   Ringed giant   (5200, 600, 2200)           420         -        storm boundary r 520; walkable ring band r 700..900
 *   Icy moon       (6250, 620, 1650)            70        110
 *   Asteroid belt  annulus r 3400..4000 round the origin, Y 380..820 (real blocks, SpaceChunkGenerator)
 * </pre>
 * From the Earth window (|x|,|z| up to 1024 at Y 8): the Moon is 460-1600 blocks away (about a minute at 15 b/s), Mars about
 * 2800 (3 min; 37 s at Escape Velocity's 75 b/s), the giant's storm about 5200 (6 min; 70 s).
 */
public final class SpaceBodies {
	public enum Kind {
		MOON, MARS, GIANT, ICY_MOON
	}

	/**
	 * One body.
	 *
	 * @param radius     the rendered sphere's radius
	 * @param atmosphere fly inside this and you land ({@code surface} != null); for the giant, the storm boundary
	 * @param colour     the nav HUD marker colour (RGB)
	 */
	public record Body(Kind kind, String id, double radius, double atmosphere, ResourceKey<Level> surface, int colour) {
		public boolean landable() {
			return surface != null;
		}

		public Vec3 centre(long gameTime) {
			return SpaceBodies.centre(kind, gameTime);
		}

		public String langKey() {
			return "projecthero.space.body." + id;
		}
	}

	public static final Body MOON = new Body(Kind.MOON, "moon", 90, 130, SpaceDimensions.MOON, 0xC8C8C8);
	public static final Body MARS = new Body(Kind.MARS, "mars", 110, 160, SpaceDimensions.MARS, 0xE0663A);
	public static final Body GIANT = new Body(Kind.GIANT, "giant", 420, 520, null, 0xE8C890);
	public static final Body ICY_MOON = new Body(Kind.ICY_MOON, "icy_moon", 70, 110, SpaceDimensions.ICY_MOON, 0xBFE6FF);
	public static final List<Body> ALL = List.of(MOON, MARS, GIANT, ICY_MOON);

	public static final double MOON_ORBIT_RADIUS = 300;
	public static final double MOON_ORBIT_Y = 520;
	public static final long MOON_ORBIT_PERIOD = 24000L * 8;
	public static final Vec3 MARS_CENTRE = new Vec3(2400, 600, -1600);
	public static final Vec3 GIANT_CENTRE = new Vec3(5200, 600, 2200);
	public static final Vec3 ICY_MOON_CENTRE = new Vec3(6250, 620, 1650);

	/** The ringed giant's walkable ring band (real blocks): radius and half-thickness round the giant's equator. */
	public static final double RING_INNER = 700, RING_OUTER = 900, RING_HALF_THICKNESS = 4;
	/** The asteroid belt (real blocks): radius round the space origin and the Y band. */
	public static final double BELT_INNER = 3400, BELT_OUTER = 4000, BELT_MIN_Y = 380, BELT_MAX_Y = 820;

	private SpaceBodies() {
	}

	public static Vec3 centre(Kind kind, long gameTime) {
		return switch (kind) {
			case MOON -> {
				double a = (gameTime % MOON_ORBIT_PERIOD) / (double) MOON_ORBIT_PERIOD * Math.PI * 2;
				yield new Vec3(Math.cos(a) * MOON_ORBIT_RADIUS, MOON_ORBIT_Y, Math.sin(a) * MOON_ORBIT_RADIUS);
			}
			case MARS -> MARS_CENTRE;
			case GIANT -> GIANT_CENTRE;
			case ICY_MOON -> ICY_MOON_CENTRE;
		};
	}

	/** The body whose surface dimension is {@code dim}, or null. */
	public static Body forSurface(ResourceKey<Level> dim) {
		for (Body b : ALL) {
			if (b.surface() == dim) {
				return b;
			}
		}
		return null;
	}

	/** The landable body whose atmosphere {@code pos} is inside, or null. */
	public static Body landingAt(Vec3 pos, long gameTime) {
		for (Body b : ALL) {
			if (b.landable() && pos.distanceToSqr(b.centre(gameTime)) < b.atmosphere() * b.atmosphere()) {
				return b;
			}
		}
		return null;
	}

	/** Whether {@code pos} is inside the ringed giant's storm boundary. */
	public static boolean inStorm(Vec3 pos) {
		return pos.distanceToSqr(GIANT_CENTRE) < GIANT.atmosphere() * GIANT.atmosphere();
	}

	/** The body whose surface is nearest {@code pos} (by distance to its visible sphere). */
	public static Body nearest(Vec3 pos, long gameTime) {
		Body best = null;
		double bestD = Double.MAX_VALUE;
		for (Body b : ALL) {
			double d = SpaceMath.distanceToSurface(pos, b.centre(gameTime), b.radius());
			if (d < bestD) {
				bestD = d;
				best = b;
			}
		}
		return best;
	}

	/** Inside the ring band's pull (a little thicker than the blocks). */
	public static boolean inRingZone(double x, double y, double z) {
		double dy = y - GIANT_CENTRE.y;
		if (Math.abs(dy) > RING_HALF_THICKNESS + 10) {
			return false;
		}
		double dx = x - GIANT_CENTRE.x, dz = z - GIANT_CENTRE.z;
		double r = Math.sqrt(dx * dx + dz * dz);
		return r > RING_INNER - 12 && r < RING_OUTER + 12;
	}

	/** Inside the asteroid belt's box (horizontal annulus, Y band). */
	public static boolean inBelt(double x, double y, double z) {
		if (y < BELT_MIN_Y || y > BELT_MAX_Y) {
			return false;
		}
		double r = Math.sqrt(x * x + z * z);
		return r >= BELT_INNER && r <= BELT_OUTER;
	}
}
