package com.projecthero.mod.shangchi.rings;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: the ring paths both sides work out the same way (the server hits along them, clients draw them). */
public final class RingPaths {
	private RingPaths() {
	}

	/** Where a shot ring is, {@code t} 0..1 of the way out: fast off the arm, slowing at the far end, bowed to one side. */
	public static Vec3 shot(Vec3 a, Vec3 b, float bend, double t) {
		t = Mth.clamp(t, 0, 1);
		double e = 1 - Math.pow(1 - t, 1.6);
		Vec3 d = b.subtract(a);
		Vec3 side = side(d);
		return a.add(d.scale(e)).add(side.scale(bend * Math.sin(Math.PI * e) * d.length() * 0.22));
	}

	/** Level, to the right of {@code d}. */
	public static Vec3 side(Vec3 d) {
		Vec3 s = new Vec3(-d.z, 0, d.x);
		return s.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : s.normalize();
	}

	/** Roughly where his hand is on that side (the server doesn't know the pose). */
	public static Vec3 hand(Player p, boolean right) {
		Vec3 look = p.getLookAngle();
		return p.getEyePosition().add(0, -0.45, 0).add(look.scale(0.7)).add(side(look).scale(right ? 0.32 : -0.32));
	}

	/** The ground ahead: the way he faces, level. */
	public static Vec3 flat(Player p) {
		return Vec3.directionFromRotation(0f, p.getYRot());
	}

	/** A ring on its way home: its top speed in blocks a tick (40 blocks a second), and how much faster it gets each tick. */
	public static final double FAST = 2.0, FASTER = 0.13;

	/**
	 * How fast a ring on its way home goes {@code dt} ticks later: it gathers speed, and slows down for the hand. {@code left}: blocks still to
	 * go; {@code away}: how fast he moves off from it; {@code age}: ticks since it set out (if he keeps outrunning it, it gets faster).
	 */
	public static double speed(double v, double left, double away, double age, double dt) {
		double most = FAST + Math.max(0, age - 70) * 0.04 + Math.max(0, away);
		return Math.min(Math.min(most, v + FASTER * dt), 0.42 + left * 0.26 + Math.max(0, away));
	}

	/** The length of the way from {@code a} round these corners to {@code b}. */
	public static double length(Vec3 a, java.util.List<Vec3> way, Vec3 b) {
		double l = 0;
		for (Vec3 c : way) {
			l += a.distanceTo(c);
			a = c;
		}
		return l + a.distanceTo(b);
	}

	/** The point {@code s} blocks along it, and in {@code leg[0]} which leg that is (0 = to the first corner). */
	public static Vec3 along(Vec3 a, java.util.List<Vec3> way, Vec3 b, double s, int[] leg) {
		for (int i = 0; i <= way.size(); i++) {
			Vec3 to = i < way.size() ? way.get(i) : b;
			double d = a.distanceTo(to);
			if (s <= d || i == way.size()) {
				leg[0] = i;
				return d < 1.0e-6 ? to : a.lerp(to, Mth.clamp(s / d, 0, 1));
			}
			s -= d;
			a = to;
		}
		return b;
	}

	/** Where the rings come home to, near enough: his chest. */
	public static Vec3 chest(net.minecraft.world.entity.Entity p) {
		return p.position().add(0, p.getBbHeight() * 0.6, 0);
	}
}
