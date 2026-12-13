package com.projecthero.mod.space.rocket;

import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceMath;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 the rocket: every number and curve of a flight, as pure functions the server, the client and the gametests share. The client
 * works out the rocket's place from the phase and its tick, so it never stutters at 130 blocks a tick.
 */
public final class RocketMath {
	/** Where a rocket can go. The ordinal is saved and sent. */
	public enum Place {
		EARTH("earth", 0x6FB4FF), MOON("moon", 0xD8D8D8), MARS("mars", 0xE0663A), ICY_MOON("icy_moon", 0xBFE6FF),
		/** v0.18.7: locked ("Unknown coordinates") until the Viltrum Star Chart unlocks it ({@code ViltrumUnlock}). */
		VILTRUM("viltrum", 0xC8302A);

		public final String id;
		public final int colour;

		Place(String id, int colour) {
			this.id = id;
			this.colour = colour;
		}

		public ResourceKey<Level> dimension() {
			return switch (this) {
				case EARTH -> Level.OVERWORLD;
				case MOON -> SpaceDimensions.MOON;
				case MARS -> SpaceDimensions.MARS;
				case ICY_MOON -> SpaceDimensions.ICY_MOON;
				case VILTRUM -> SpaceDimensions.VILTRUM;
			};
		}

		public String langKey() {
			return "projecthero.rocket.place." + id;
		}

		public static Place byId(int i) {
			return values()[Math.floorMod(i, values().length)];
		}

		/** The place a dimension is, or null (the Nether, deep space...). */
		public static Place of(ResourceKey<Level> dim) {
			for (Place p : values()) {
				if (p.dimension() == dim) {
					return p;
				}
			}
			return null;
		}
	}

	public enum Phase {
		PARKED, COUNTDOWN, ASCENT, CRUISE, DESCENT;

		public static Phase byId(int i) {
			return values()[Math.floorMod(i, values().length)];
		}
	}

	public static final int TANK = 100, FUEL_ITEM = 10, HELIUM3 = 25;
	public static final int COUNTDOWN = 200, IGNITION = 140, CRUISE = 150, DESCENT = 170;
	/** A pilot may skip once this far into the climb (clear of the pad), and lands from this late in the descent. */
	public static final int SKIP_FROM = 60, SKIP_TO = DESCENT - 75;
	/**
	 * Fuel for one leg, [from][to] by {@link Place}. A full tank is a trip to the icy moon and back. v0.18.7: Viltrum costs what the icy moon
	 * does from Earth (a full tank there and home), 45 from the Moon, 40 from Mars, 50 from the icy moon.
	 */
	private static final int[][] LEG = { { 5, 20, 35, 50, 50 }, { 20, 0, 25, 40, 45 }, { 35, 25, 0, 25, 40 }, { 50, 40, 25, 0, 50 },
			{ 50, 45, 40, 50, 0 } };

	private RocketMath() {
	}

	public static int leg(Place from, Place to) {
		return LEG[from.ordinal()][to.ordinal()];
	}

	/** What must be in the tank to leave: the leg, and the way home to Earth after it. Nobody is ever stranded by fuel. */
	public static int needed(Place from, Place to) {
		return leg(from, to) + (to == Place.EARTH ? 0 : leg(to, Place.EARTH));
	}

	/** Blocks between two places in the space frame (what the screen shows). */
	public static double distance(Place a, Place b, long time) {
		return a == b ? 0 : centre(a, time).distanceTo(centre(b, time));
	}

	public static Vec3 centre(Place p, long time) {
		return switch (p) {
			case EARTH -> new Vec3(0, -SpaceMath.EARTH_SPACE_Y, 0);
			case MOON -> SpaceBodies.MOON.centre(time);
			case MARS -> SpaceBodies.MARS.centre(time);
			case ICY_MOON -> SpaceBodies.ICY_MOON.centre(time);
			case VILTRUM -> SpaceBodies.VILTRUM.centre(time);
		};
	}

	public static int ascentTicks(Place from) {
		return from == Place.EARTH ? 160 : 120;
	}

	/** Blocks above the pad, {@code t} ticks after liftoff: a slow start, then away. */
	public static double ascent(Place from, double t) {
		double u = Math.max(0, Math.min(1, t / ascentTicks(from)));
		return (from == Place.EARTH ? 2950 : 1300) * Math.pow(u, 3.5);
	}

	/** Blocks above the landing spot, {@code t} ticks into the descent: fast, then the burn sets it down gently. */
	public static double descent(Place to, double t) {
		double u = Math.max(0, Math.min(1, t / DESCENT));
		return (to == Place.EARTH ? 2600 : 420) * Math.pow(1 - u, to == Place.EARTH ? 3.2 : 2.4);
	}

	/** 0..1 along the cruise: already moving, and still moving when it reaches the air. */
	public static double cruise(double t) {
		double u = Math.max(0, Math.min(1, t / CRUISE));
		return u * (0.55 + 0.45 * u);
	}

	/** The sun's direction in space (the sky's own path, {@code SpaceSky.sunDir}). */
	public static Vec3 sun(float timeOfDay) {
		double a = timeOfDay * Math.PI * 2;
		return new Vec3(-Math.sin(a), Math.cos(a), 0.05).normalize();
	}

	/**
	 * The two ends of the cruise in the space dimension: from well short of the body to the edge of its air, coming in over its sunlit side
	 * (at the icy moon, with the giant behind it). Y must stay within 2047: a synced block position holds no more.
	 */
	public static Vec3[] cruiseLine(Place from, Place to, long time, Vec3 sun) {
		if (to == Place.EARTH) {
			Vec3 m = centre(Place.MOON, time).multiply(-1, 0, -1).normalize().scale(1100); // the Moon stays out of the way
			return new Vec3[] { new Vec3(m.x, 800, m.z), new Vec3(0, 60, 0) };
		}
		SpaceBodies.Body b = SpaceBodies.forSurface(to.dimension());
		Vec3 c = centre(to, time), back = centre(from, time).subtract(c).multiply(1, 0, 1).normalize();
		Vec3 dir = to == Place.ICY_MOON ? c.subtract(SpaceBodies.GIANT.centre(time)).normalize().scale(1.4).add(sun.scale(0.7)) : sun.add(back.scale(0.6));
		Vec3 flat = new Vec3(dir.x, 0, dir.z + 0.2).normalize();
		dir = new Vec3(flat.x, Math.max(-0.5, Math.min(0.6, dir.y * 0.6)), flat.z).normalize(); // never so steep that the view flips
		return new Vec3[] { c.add(dir.scale(b.atmosphere() * 2 + 430)), c.add(dir.scale(b.atmosphere() + 30)) };
	}

	/** Thrust 0..1 for the flame, the smoke, the sound and the burn underneath. */
	public static float thrust(Phase phase, Place to, double t) {
		return switch (phase) {
			case PARKED -> 0;
			case COUNTDOWN -> t < IGNITION ? 0 : (float) Math.min(0.8, 0.25 + (t - IGNITION) / 90.0);
			case ASCENT -> 1;
			case CRUISE -> 0.35f;
			case DESCENT -> t > DESCENT - 3 ? 0.2f : t > DESCENT - 85 ? 0.85f : 0;
		};
	}
}
