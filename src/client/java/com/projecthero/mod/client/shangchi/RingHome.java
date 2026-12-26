package com.projecthero.mod.client.shangchi;

import java.util.List;

import org.joml.Quaternionf;

import com.projecthero.mod.shangchi.rings.RingPaths;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: one ring's flight home as it is drawn, the user's rule: at a real speed from where it is, round the blocks (the corners come
 * from the server), then in front of the hand, over the finger tips and down the forearm, never through his hand, arm or body. Everybody
 * who wears the rings uses it: the player ({@link RingFlight}) and the Temple Master.
 *
 * <pre>
 *   RingHome f = new RingHome(level, who, from, speed, corners);     // when the ring turns for home
 *   if (f.step(now, arm, place)) { ... f.y(now, slot) ... }          // every frame; true: it is on the arm now, y() model pixels down it
 *   f.landed(now)                                                    // it sits in its place
 * </pre>
 */
final class RingHome {
	/** Ticks to slide from the finger tips to its place. */
	static final double SLIDE = 4.2;
	/** How far in front of the hand it lines up with the arm. */
	private static final double LINE_UP = 1.15;

	/** The arm it comes home to, in the world, this frame. */
	interface Arm {
		/** Just past the finger tips. */
		Vec3 gate();

		/** The way the arm points, a unit vector. */
		Vec3 axis();

		/** His feet, his height, and level to his right. */
		Vec3 feet();

		double height();

		Vec3 side();

		boolean right();

		/** How wide a ring is at the gate. */
		float size();
	}

	private final Level level;
	private final Entity who;
	private Vec3 start;
	private List<Vec3> corners;
	/** The throw it still has in it, and where the last way left it: both die away. */
	private Vec3 drift, off = Vec3.ZERO, last;
	private double since, clock = Double.NaN, s, v, away, left = 99, onArmAt = Double.NaN;
	private int route = -1;
	private boolean hurry;
	private final Vec3[] way = new Vec3[260];
	private int n;

	/** {@code speed}: where to and how fast it flies when it turns (blocks a tick). */
	RingHome(Level level, Entity who, Vec3 from, Vec3 speed, List<Vec3> corners) {
		this.level = level;
		this.who = who;
		start = from;
		this.corners = corners;
		v = Math.min(RingPaths.FAST, Math.max(0.3, speed.length() * 0.6));
		throwOn(speed);
	}

	/** As far as the blocks let it. */
	private void throwOn(Vec3 speed) {
		double most = 1.3, l = speed.length();
		Vec3 d = l > most ? speed.scale(most / l) : speed;
		double far = d.length() * TAU / Math.E;
		if (far > 0.05) {
			HitResult h = level.clip(new ClipContext(start, start.add(d.normalize().scale(far + 0.3)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
			if (h.getType() != HitResult.Type.MISS) {
				d = d.scale(Math.max(0, (h.getLocation().distanceTo(start) - 0.3) / far));
			}
		}
		drift = d;
	}

	private static final double TAU = 3.2;

	/** The server has found other corners for it: on from {@code from} where it is drawn now. */
	void turn(Vec3 from, Vec3 speed, List<Vec3> corners) {
		start = from;
		this.corners = corners;
		s = 0;
		since = clock;
		off = Vec3.ZERO;
		last = null;
		route = -1;
		throwOn(speed);
	}

	/** The same way, longer: he moved on round a corner. */
	void further(List<Vec3> corners) {
		this.corners = corners;
	}

	/** The server already counts it as home. */
	void hurry() {
		hurry = true;
	}

	/** Blocks still to fly. */
	double left() {
		return Double.isNaN(onArmAt) ? left : 0;
	}

	boolean onArm() {
		return !Double.isNaN(onArmAt);
	}

	/** 0 at the finger tips .. 1 in its place. */
	double slid(double now) {
		return Double.isNaN(onArmAt) ? 0 : Mth.clamp((now - onArmAt) / SLIDE, 0, 1);
	}

	boolean landed(double now) {
		return slid(now) >= 1;
	}

	/** On the arm: how many model pixels down it. It slides past its place a little and settles there ({@code RingFlight.rest}). */
	float y(double now, float slot) {
		double k = slid(now);
		return (float) Mth.lerp(1 - Math.pow(1 - k, 1.7), RingFlight.OFF_HAND, slot - 0.9f);
	}

	/** On to {@code now}; {@code out} is where it is drawn. True once it is over the finger tips and slides down the arm. */
	boolean step(double now, Arm arm, RingShapes.Place out) {
		if (onArm()) {
			return true;
		}
		if (Double.isNaN(clock)) {
			clock = since = now;
		}
		double dt = Mth.clamp(now - clock, 0, 3);
		clock = now;
		int r = lay(arm);
		double all = 0;
		for (int i = 1; i < n; i++) {
			all += way[i].distanceTo(way[i - 1]);
		}
		double age = now - since;
		if (dt > 0) {
			double off = age > 1 && r == route ? Mth.clamp((all - s - left) / dt, 0, 3) : 0; // (he runs away from it)
			away += (off - away) * (1 - Math.exp(-dt / 2));
			v = RingPaths.speed(v, all - s, away, age + (hurry ? 90 : 0), dt,
					who instanceof net.minecraft.world.entity.LivingEntity e ? com.projecthero.mod.shangchi.item.ShangOutfitItem.ringReturn(e) : 1);
			s += v * dt;
		}
		s = Math.min(s, all);
		left = all - s;
		Vec3 p = smooth(s, all);
		if (route >= 0 && r != route && last != null) { // the way itself changed: no jump
			Vec3 gap = last.subtract(p);
			off = gap.lengthSqr() < 36 ? gap : Vec3.ZERO;
		} else if (dt > 0) {
			off = off.scale(Math.exp(-dt / 2.2));
		}
		route = r;
		double near = Mth.clamp(left / 1.4, 0, 1);
		Vec3 at = p.add(off.scale(near)).add(drift.scale(age * Math.exp(-age / TAU) * near));
		last = p.add(off);
		if (left < 0.02) {
			onArmAt = now;
		}
		out.pos = at;
		// tumbling on the way, its hole towards the hand at the end
		Vec3 axis = arm.axis();
		float in = (float) Mth.clamp((2.4 - left) / 1.3, 0, 1);
		Quaternionf home = RingMesh.along(axis).rotateY((float) (left * 2.2));
		if (in < 1) {
			Vec3 to = smooth(Math.min(all, s + 0.4), all).subtract(smooth(Math.max(0, s - 0.1), all));
			Quaternionf free = RingMesh.along(to.lengthSqr() < 1.0e-8 ? axis : to.normalize().scale(-1)).rotateY((float) (age * 0.55)).rotateX((float) (0.55 * Math.sin(age * 0.33 + 1)));
			home = free.slerp(home, in * in * (3 - 2 * in));
		}
		out.rot.set(home);
		float open = (float) Mth.clamp(age / 4, 0, 1);
		out.r = Mth.lerp(in, RingShapes.FLY, arm.size());
		out.half = out.r * RingShapes.BAND;
		opened = open;
		return onArm();
	}

	/** 0..1: how much of its flying size it has yet (it may have been bigger or smaller where it came from). */
	float opened;

	/** Puts the points down it flies by, and says which kind of way it is (a new number = another way). */
	private int lay(Arm arm) {
		n = 0;
		way[n++] = start;
		for (Vec3 c : corners) {
			if (n < 254) {
				way[n++] = c;
			}
		}
		Vec3 from = way[n - 1], gate = arm.gate(), axis = arm.axis(), front = gate.add(axis.scale(LINE_UP));
		HitResult h = level.clip(new ClipContext(gate, front.add(axis.scale(0.3)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
		if (h.getType() != HitResult.Type.MISS) {
			front = gate.add(axis.scale(Math.max(0.12, h.getLocation().distanceTo(gate) - 0.3)));
		}
		int round = 0;
		// from behind or the side it goes round him, never through him or his arm
		Vec3 body = arm.feet().add(0, arm.height() * 0.5, 0), shoulder = gate.subtract(axis.scale(0.9));
		if (near(from, front, arm.feet().add(0, 0.2, 0), arm.feet().add(0, arm.height(), 0)) < 0.62 || near(from, front, shoulder, gate) < 0.40) {
			double across = from.subtract(body).dot(arm.side()), own = arm.right() ? 1 : -1, by = Math.abs(across) < 0.9 ? own : Math.signum(across);
			Vec3 lvl = new Vec3(axis.x, 0, axis.z), side = arm.side().scale(by);
			double y = Mth.clamp(front.y, arm.feet().y + 0.5, arm.feet().y + arm.height() + 0.3);
			Vec3 mid = new Vec3(body.x, y, body.z), beside = mid.add(side.scale(1.05)).add(lvl.scale(0.25));
			HitResult w = level.clip(new ClipContext(mid, beside.add(side.scale(0.3)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
			if (w.getType() != HitResult.Type.MISS) {
				beside = mid.add(side.scale(Math.max(0.55, w.getLocation().distanceTo(mid) - 0.3)));
			}
			way[n++] = beside;
			round = by > 0 ? 1 : 2;
		}
		way[n++] = front;
		way[n++] = gate;
		return corners.size() * 3 + round;
	}

	/** How near the line from {@code a} to {@code b} comes to the line from {@code c} to {@code d}. */
	private static double near(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
		double best = Double.MAX_VALUE;
		Vec3 ab = b.subtract(a);
		double l = Math.max(1.0e-9, ab.lengthSqr());
		for (int i = 0; i <= 6; i++) {
			Vec3 q = c.lerp(d, i / 6.0);
			best = Math.min(best, a.add(ab.scale(Mth.clamp(q.subtract(a).dot(ab) / l, 0, 1))).distanceTo(q));
		}
		return best;
	}

	/** The way with its corners rounded off, less and less towards its two ends. */
	private Vec3 smooth(double at, double all) {
		double w = Math.min(1.1, Math.min(at, all - at));
		if (w < 0.02) {
			return raw(at);
		}
		Vec3 sum = raw(at).scale(2);
		sum = sum.add(raw(at - w)).add(raw(at + w)).add(raw(at - w * 0.66).scale(1.5)).add(raw(at + w * 0.66).scale(1.5)).add(raw(at - w * 0.33).scale(2)).add(raw(at + w * 0.33).scale(2));
		return sum.scale(1 / 11.0);
	}

	private Vec3 raw(double at) {
		for (int i = 1; i < n; i++) {
			double d = way[i].distanceTo(way[i - 1]);
			if (at <= d || i == n - 1) {
				return d < 1.0e-6 ? way[i] : way[i - 1].lerp(way[i], Mth.clamp(at / d, 0, 1));
			}
			at -= d;
		}
		return way[n - 1];
	}
}
