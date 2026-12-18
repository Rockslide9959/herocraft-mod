package com.projecthero.mod.space;

import java.util.List;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel: the bodies of the solar system in the space frame ({@link SpaceMath}), shared by the server (landing,
 * the storm) and the client (the sky cubes, the nav HUD). Everything is a pure function of the shared game time.
 *
 * <p>v0.17.7 (user: "make the planets cubes please"): every body is a cube spinning slowly about the vertical axis. "visible"
 * is the cube's half-size, and the landing zone and the storm are cubes of half-size "landing" turning with it (see
 * {@link #spin} and {@link #local}), so the air always sits the same distance off every face.
 *
 * <pre>
 *   body           centre (space)            visible    landing     notes
 *   Moon           orbit r 300 at Y 520         90        130       one lap per 8 overworld days, round the space origin
 *   Mars           (2400, 600, -1600)          110        160
 *   Ringed giant   (5200, 600, 2200)           420         -        storm cube 480 (its corners clear the ring band); ring r 700..900
 *   Icy moon       (6250, 620, 1650)            70        110
 *   Viltrum        (-6400, 610, 4200)          120        170       v0.18.7; landing needs the Viltrum Star Chart
 *   Asteroid belt  annulus r 3400..4000 round the origin, Y 380..820 (real blocks, SpaceChunkGenerator)
 * </pre>
 * From the Earth window (|x|,|z| up to 1024 at Y 8): the Moon is 460-1600 blocks away (about a minute at 15 b/s), Mars about
 * 2800 (3 min; 37 s at Escape Velocity's 75 b/s), the giant's storm about 5200 (6 min; 70 s).
 */
public final class SpaceBodies {
	public enum Kind {
		MOON, MARS, GIANT, ICY_MOON, VILTRUM
	}

	/**
	 * One body.
	 *
	 * @param radius     the rendered cube's half-size
	 * @param atmosphere the half-size of the cube you land in ({@code surface} != null); for the giant, the storm cube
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
	/** The storm cube is 480, not the old sphere's 520: spinning, its corners sweep r 679 in the ring plane, clear of the band's pull (688). */
	public static final Body GIANT = new Body(Kind.GIANT, "giant", 420, 480, null, 0xE8C890);
	public static final Body ICY_MOON = new Body(Kind.ICY_MOON, "icy_moon", 70, 110, SpaceDimensions.ICY_MOON, 0xBFE6FF);
	/** v0.18.7: Planet Viltrum, far out past the belt. Landing needs the Viltrum Star Chart ({@code ViltrumUnlock}). */
	public static final Body VILTRUM = new Body(Kind.VILTRUM, "viltrum", 120, 170, SpaceDimensions.VILTRUM, 0xC8302A);
	public static final List<Body> ALL = List.of(MOON, MARS, GIANT, ICY_MOON, VILTRUM);
	private static final List<Body> WITHOUT_VILTRUM = List.of(MOON, MARS, GIANT, ICY_MOON);

	/** v0.18.7: the bodies in this install's sky -- {@link #ALL} minus Viltrum while it is held back ({@code ReleaseGate}). */
	public static List<Body> present() {
		return com.projecthero.mod.viltrumite.ViltrumiteMod.held() ? WITHOUT_VILTRUM : ALL;
	}

	public static final double MOON_ORBIT_RADIUS = 300;
	public static final double MOON_ORBIT_Y = 520;
	public static final long MOON_ORBIT_PERIOD = 24000L * 8;
	public static final Vec3 MARS_CENTRE = new Vec3(2400, 600, -1600);
	public static final Vec3 GIANT_CENTRE = new Vec3(5200, 600, 2200);
	public static final Vec3 ICY_MOON_CENTRE = new Vec3(6250, 620, 1650);
	/** v0.18.7: about 7,600 blocks from the Earth window, well outside the belt (r 4000) and far from the giant. */
	public static final Vec3 VILTRUM_CENTRE = new Vec3(-6400, 610, 4200);

	/** The ringed giant's walkable ring band (real blocks): radius and half-thickness round the giant's equator. */
	public static final double RING_INNER = 700, RING_OUTER = 900, RING_HALF_THICKNESS = 4;
	/** The asteroid belt (real blocks): radius round the space origin and the Y band. */
	public static final double BELT_INNER = 3400, BELT_OUTER = 4000, BELT_MIN_Y = 380, BELT_MAX_Y = 820;

	/** One turn of the cubes about the vertical axis, in ticks (the old spheres' rates): the giant turns faster. */
	public static final long SPIN_PERIOD = 50_000L, GIANT_SPIN_PERIOD = 16_000L;

	private SpaceBodies() {
	}

	/** The body's spin about the vertical axis at {@code time} (game time, partial ticks allowed), radians. */
	public static double spin(Kind kind, double time) {
		long period = kind == Kind.GIANT ? GIANT_SPIN_PERIOD : SPIN_PERIOD;
		return (time % period) / period * Math.PI * 2;
	}

	/**
	 * A space offset from a cube's centre in the cube's own frame, for a cube turned {@code angle} about Y. The cube's axes in
	 * space are x = (cos, 0, -sin), y = up, z = (sin, 0, cos); the client sky draws with the same axes.
	 */
	public static Vec3 local(Vec3 offset, double angle) {
		double c = Math.cos(angle), s = Math.sin(angle);
		return new Vec3(offset.x * c - offset.z * s, offset.y, offset.x * s + offset.z * c);
	}

	/** The cube "radius" of a local offset: inside a cube of half-size h when this is below h. */
	public static double cubeNorm(Vec3 l) {
		return Math.max(Math.abs(l.x), Math.max(Math.abs(l.y), Math.abs(l.z)));
	}

	/** Whether {@code pos} is inside the body's cube of half-size {@code half} at {@code time}. */
	public static boolean insideCube(Body b, Vec3 pos, double time, double half) {
		return cubeNorm(local(pos.subtract(b.centre((long) time)), spin(b.kind(), time))) < half;
	}

	/** Distance from {@code pos} to the surface of the body's cube of half-size {@code half}, 0 inside. */
	public static double cubeDistance(Body b, Vec3 pos, double time, double half) {
		Vec3 l = local(pos.subtract(b.centre((long) time)), spin(b.kind(), time));
		double dx = Math.max(0, Math.abs(l.x) - half), dy = Math.max(0, Math.abs(l.y) - half), dz = Math.max(0, Math.abs(l.z) - half);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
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
			case VILTRUM -> VILTRUM_CENTRE;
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

	/** The landable body whose atmosphere cube {@code pos} is inside, or null. */
	public static Body landingAt(Vec3 pos, long gameTime) {
		for (Body b : present()) { // v0.18.7: present(), not ALL (ReleaseGate)
			if (b.landable() && insideCube(b, pos, gameTime, b.atmosphere())) {
				return b;
			}
		}
		return null;
	}

	/** Whether {@code pos} is inside the ringed giant's storm cube. */
	public static boolean inStorm(Vec3 pos, long gameTime) {
		return insideCube(GIANT, pos, gameTime, GIANT.atmosphere());
	}

	/** The body whose surface is nearest {@code pos} (by distance to its visible cube). */
	public static Body nearest(Vec3 pos, long gameTime) {
		Body best = null;
		double bestD = Double.MAX_VALUE;
		for (Body b : present()) { // v0.18.7: present(), not ALL (ReleaseGate)
			double d = cubeDistance(b, pos, gameTime, b.radius());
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
