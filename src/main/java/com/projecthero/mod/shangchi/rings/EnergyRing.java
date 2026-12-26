package com.projecthero.mod.shangchi.rings;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi, the user's ring rule: a metal ring is never wider than about one block. Anything bigger is an <b>energy ring</b>: small rings
 * race round a big circle until their trails join into one band of light, and the band does the work. Only a function of the time since it began,
 * so that every client sees the same; the server only needs the circle. Drawn by the client's {@code RingBand}.
 */
public final class EnergyRing {
	/** The one number for how fast the rings race once the band is closed, in laps a second. */
	public static final double LAPS = 4;
	/** Ticks from separate trails to a closed band. */
	public static final double CLOSE = 9;
	/** The widest a metal ring may be: its radius. */
	public static final float METAL = 0.5f;
	private static final double SLOW = 0.12, FAST = LAPS * Math.PI * 2 / 20;

	private EnergyRing() {
	}

	/** How far round they are after {@code t} ticks, in radians: slowly at first, then full speed, the laps a little uneven so that no ring ever seems to stand still. */
	public static double turned(double t) {
		t = Math.max(0, t);
		double k = Math.min(t, CLOSE), more = Math.max(0, t - CLOSE);
		double a = SLOW * t + (FAST - SLOW) * (k * k * k / (3 * CLOSE * CLOSE) + more);
		return a + 0.4 * Math.sin(a * 0.37);
	}

	/** 0 = only the rings, 1 = one closed band. */
	public static float closed(double t) {
		double k = Mth.clamp(t / CLOSE, 0, 1);
		return (float) (k * k * (3 - 2 * k));
	}

	/** The same while it opens again: {@code left} ticks until it is gone. */
	public static float closed(double t, double left) {
		return Math.min(closed(t), closed(left));
	}

	/** Two directions square to {@code axis} and to each other: the circle's plane. */
	public static Vec3[] plane(Vec3 axis) {
		Vec3 a = axis.normalize(), x = (Math.abs(a.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(a).normalize();
		return new Vec3[] { x, a.cross(x) };
	}

	public static Vec3 at(Vec3 middle, Vec3[] plane, double radius, double angle) {
		double c = Math.cos(angle) * radius, s = Math.sin(angle) * radius;
		return middle.add(plane[0].x * c + plane[1].x * s, plane[0].y * c + plane[1].y * s, plane[0].z * c + plane[1].z * s);
	}
}
