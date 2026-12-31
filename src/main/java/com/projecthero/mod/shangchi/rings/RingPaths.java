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

	/** Its place among {@code n} fanned out behind his shoulders, from one side over his head to the other. {@code yaw}: the way he faces. */
	public static Vec3 fan(Vec3 feet, float yaw, int idx, int n, double age) {
		double a = Math.toRadians(-105 + 210 * (idx + 0.5) / Math.max(1, n));
		Vec3 f = Vec3.directionFromRotation(0, yaw), s = side(f);
		double bob = Math.sin(age * 0.16 + idx * 1.7) * 0.05;
		return feet.add(s.scale(Math.sin(a) * 1.45)).add(0, 1.35 + Math.cos(a) * 1.05 + bob, 0).add(f.scale(-0.3));
	}

	/** One of the six sentries on its way round him. */
	public static Vec3 sentry(Vec3 feet, int idx, int n, double age) {
		double a = Math.PI * 2 * idx / Math.max(1, n) + age * 0.05;
		return feet.add(Math.cos(a) * 1.5, 1.75 + Math.sin(age * 0.11 + idx * 2.1) * 0.18, Math.sin(a) * 1.5);
	}

	/** One of the ten in the sky, before they race off and after they come together again: a small circle round {@code a}. */
	public static Vec3 sky(Vec3 a, int idx) {
		double t = Math.PI * 2 * idx / RingsState.COUNT;
		return a.add(Math.cos(t) * 2.6, 0, Math.sin(t) * 2.6);
	}

	/** The user's rule: no ring is ever wider than one block, outer edge to outer edge, in any move or on the way between two. */
	public static final float WIDEST = 1f;

	/** A ring's radius (to the inside of its hole) kept within {@link #WIDEST}. Everything that draws one of his rings goes through this. */
	public static float fit(float r) {
		return Math.min(r, 0.43f);
	}

	/** How wide a ring of that radius is, outer edge to outer edge. */
	public static float width(float r) {
		return 2 * (r + 1.14f * thick(r));
	}

	/** How thick its band is. */
	public static float thick(float r) {
		return Math.min(0.075f, r * 0.13f);
	}

	/** The storm of whips: how far round he has turned (degrees) {@code age} ticks into it. */
	public static double spun(double age) {
		return age * 32;
	}

	/** The ground ahead: the way he faces, level. */
	public static Vec3 flat(Player p) {
		return Vec3.directionFromRotation(0f, p.getYRot());
	}

	/** A ring on its way home: its top speed in blocks a tick (40 blocks a second), and how much faster it gets each tick. */
	public static final double FAST = 2.0, FASTER = 0.13;

	/**
	 * How fast a ring on its way home goes {@code dt} ticks later: it gathers speed, and slows down for the hand. {@code left}: blocks still to
	 * go; {@code away}: how fast he moves off from it; {@code age}: ticks since it set out (if he keeps outrunning it, it gets faster);
	 * {@code pace}: times all of that (his four-piece set).
	 */
	public static double speed(double v, double left, double away, double age, double dt, double pace) {
		double most = (FAST + Math.max(0, age - 70) * 0.04) * pace + Math.max(0, away);
		return Math.min(Math.min(most, v + FASTER * pace * dt), (0.42 + left * 0.26) * pace + Math.max(0, away));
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
