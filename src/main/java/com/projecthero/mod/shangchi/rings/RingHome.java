package com.projecthero.mod.shangchi.rings;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: one ring's flight home as it is drawn, the user's rule: at a real speed from where it is, round the blocks (the corners come
 * from the server), then in front of the hand, over the finger tips and down the forearm, never through his hand, arm or body. Everybody
 * who wears the rings uses it: the player ({@code RingFlight}) and the Temple Master. Only clients fly them; it is here, without anything of a
 * client in it, so that a gametest can.
 *
 * <p>The rings of one wearer fly together ({@link Flock}), and none is ever inside another (user): they come as a loose string, each a little
 * behind the one before it, and each keeps a small lane of its own beside the way. Both close up only where they line up with the arm.
 *
 * <pre>
 *   RingHome f = new RingHome(sight, i, from, speed, corners, pace).was(turn, radius, half); // when the ring turns for home
 *   flock.step(now, rightArm, leftArm, allThatFly);                    // every frame
 *   if (f.onArm()) { ... f.y(now, slot) ... } else { ... f.pos, f.rot, f.r, f.half ... }
 *   f.landed(now)                                                      // it sits in its place
 * </pre>
 */
public final class RingHome {
	/** Ticks to slide from the finger tips to its place. */
	public static final double SLIDE = 4.2;
	/** Model pixels down the arm: just past the finger tips, where a ring leaves and arrives. */
	public static final float OFF_HAND = 13.6f;
	/** The size a ring flies at (to the inside of its hole), and how tall its band is for that. */
	public static final float FLY = 0.30f, BAND = 0.20f;
	/** How far in front of the hand it lines up with the arm. */
	private static final double LINE_UP = 1.15;
	/** Ticks from one ring of an arm to the next, at the finger tips. */
	private static final double BEAT = 1.0;
	/** How far one ring flies behind the next, on the free way. */
	private static final double GAP = 1.0;
	/** How far beside the way a ring's lane is, once they fly in a string. */
	private static final double LANE = 0.40;
	/** A ring behind another may fly that much faster to close up. */
	private static final double CATCH_UP = 1.15;
	/** As much air there always is between two of them. */
	private static final double AIR = 0.05;
	private static final double TAU = 3.2;

	/** The arm it comes home to, in the world, this frame. */
	public interface Arm {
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

	/** What is in the way. */
	public interface Sight {
		/** How far one can go from {@code a} towards {@code b}: up to the first block, or {@link Double#MAX_VALUE} if there is none before {@code b}. */
		double free(Vec3 a, Vec3 b);

		static Sight of(Level level, Entity who) {
			return (a, b) -> {
				HitResult h = level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
				return h.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : h.getLocation().distanceTo(a);
			};
		}
	}

	/** Where it is drawn (while it flies), how it is turned (its hole along local Y) and how big. */
	public Vec3 pos;
	public final Quaternionf rot = new Quaternionf();
	public float r = FLY, half = FLY * BAND;
	/** Which of the ten it is. */
	public final int ring;

	private final Sight sight;
	private final double pace;
	private Vec3 start;
	private final Vec3 born;
	private List<Vec3> corners;
	/** The throw it still has in it, and where the last way left it: both die away. */
	private Vec3 drift, off = Vec3.ZERO, last;
	private double since = Double.NaN, clock = Double.NaN, s, v, away, left = 99, all, onArmAt = Double.NaN;
	private int route = -1;
	private boolean hurry, wait, right, /** his hands are close together */ tight;
	private final Vec3[] way = new Vec3[260];
	private int n;
	/** What it was when it turned for home: it changes into a flying ring in a few ticks. */
	private final Quaternionf q0 = new Quaternionf();
	private float r0 = FLY, half0 = FLY * BAND;
	// among the others: its lane (-1: none yet), the way out to it, where it is beside the way, and how much room the blocks leave
	private int lane = -1;
	private int /** who it has once been clear of (bits) */ clear;
	private Vec3 across, beside = Vec3.ZERO, pushed = Vec3.ZERO, vel = Vec3.ZERO, tangent = Vec3.ZERO;
	private double room = 1, crowd, spread, age, hung, /** since it hangs or flies among the others */ lived;

	/** {@code speed}: where to and how fast it flies when it turns (blocks a tick); {@code pace}: times every speed (his four-piece set). */
	public RingHome(Sight sight, int ring, Vec3 from, Vec3 speed, List<Vec3> corners, double pace) {
		this.sight = sight;
		this.ring = ring;
		this.pace = pace;
		right = ring < RingsState.PER_ARM;
		start = pos = born = from;
		this.corners = corners;
		v = Math.min(RingPaths.FAST, Math.max(0.3, speed.length() * 0.6));
		throwOn(speed);
	}

	/** How it was turned and how big it was. */
	public RingHome was(Quaternionf turn, float radius, float band) {
		q0.set(turn);
		rot.set(turn);
		r = r0 = radius;
		half = half0 = band;
		return this;
	}

	/** To the other arm than its own (the Temple Master's palm). */
	public RingHome to(boolean right) {
		this.right = right;
		return this;
	}

	/** Its way is still being looked for: it hangs where it is, turning (and makes room for the others there), till {@link #turn}. */
	public RingHome waiting() {
		wait = true;
		return this;
	}

	public boolean waits() {
		return wait;
	}

	/** As far as the blocks let it. */
	private void throwOn(Vec3 speed) {
		double most = 1.3, l = speed.length();
		Vec3 d = l > most ? speed.scale(most / l) : speed;
		double far = d.length() * TAU / Math.E;
		if (far > 0.05) {
			double free = sight.free(start, start.add(d.normalize().scale(far + 0.3)));
			if (free < Double.MAX_VALUE) {
				d = d.scale(Math.max(0, (free - 0.3) / far));
			}
		}
		drift = d;
	}

	/** The server has found other corners for it: on from where it is drawn now. */
	public void turn(Vec3 speed, List<Vec3> corners) {
		if (wait) { // it hung there: now it goes
			wait = false;
			since = clock;
			q0.set(rot);
			this.corners = corners;
			return;
		}
		start = pos;
		this.corners = corners;
		s = 0;
		since = clock;
		off = beside = pushed = Vec3.ZERO;
		last = null;
		route = -1;
		throwOn(speed);
	}

	/** The same way, longer: he moved on round a corner. */
	public void further(List<Vec3> corners) {
		this.corners = corners;
	}

	/** The server already counts it as home. */
	public void hurry() {
		hurry = true;
	}

	/** Blocks still to fly. */
	public double left() {
		return Double.isNaN(onArmAt) ? left : 0;
	}

	public boolean onArm() {
		return !Double.isNaN(onArmAt);
	}

	/** 0 at the finger tips .. 1 in its place. */
	public double slid(double now) {
		return Double.isNaN(onArmAt) ? 0 : Mth.clamp((now - onArmAt) / SLIDE, 0, 1);
	}

	public boolean landed(double now) {
		return slid(now) >= 1;
	}

	/** On the arm: how many model pixels down it. It slides past its place a little and settles there ({@code RingFlight.rest}). */
	public float y(double now, float slot) {
		double k = slid(now);
		return (float) Mth.lerp(1 - Math.pow(1 - k, 1.7), OFF_HAND, slot - 0.9f);
	}

	// ---------------------------------------------------------------- all of one wearer's

	/** The rings of one wearer that are on their way home. */
	public static final class Flock {
		private final List<RingHome> order = new ArrayList<>();
		private double clock = Double.NaN;

		/** All of them on to {@code now}. */
		public void step(double now, Arm right, Arm left, List<RingHome> flying) {
			double dt = Double.isNaN(clock) ? 0 : Mth.clamp(now - clock, 0, 3);
			clock = now;
			if (flying.isEmpty()) {
				return;
			}
			// a slow frame is flown in small steps, so nothing jumps past anything
			int steps = Math.max(1, Mth.ceil(dt / 0.5));
			for (int k = 1; k <= steps; k++) {
				step(now - dt * (steps - k) / steps, dt / steps, right, left, flying);
			}
		}

		private void step(double now, double dt, Arm right, Arm left, List<RingHome> flying) {
			order.clear();
			for (RingHome f : flying) {
				if (!f.landed(now)) {
					f.lay(now, f.right ? right : left, f.right ? left : right);
					f.tight = right.gate().distanceTo(left.gate()) < 0.64;
					order.add(f);
				}
			}
			// who is nearer goes first; from about the same place the one that sits further up the arm
			order.sort(Comparator.comparingDouble((RingHome f) -> f.eta(now) - f.ring % RingsState.PER_ARM * 0.12).thenComparingInt(f -> f.ring));
			for (RingHome f : order) {
				if (f.lane < 0) {
					int free = 0;
					for (boolean taken = true; taken;) {
						taken = false;
						for (RingHome o : order) {
							if (o.lane == free) {
								taken = true;
								free++;
							}
						}
					}
					f.lane = free;
				}
			}
			for (int j = 0; j < order.size(); j++) {
				RingHome f = order.get(j);
				f.fly(now, dt, f.right ? right : left, order, j);
			}
		}
	}

	/** The speed it has {@code left} blocks before the hand, once it has gathered it. */
	private double law() {
		return Math.min(RingPaths.FAST, 0.42 + left * 0.26) * pace;
	}

	/** Ticks till it is at the finger tips, at that speed; less than 0: since then. */
	private double eta(double now) {
		if (onArm()) {
			return onArmAt - now;
		}
		double slow = (RingPaths.FAST - 0.42) / 0.26, l = Math.max(0, left);
		return (Math.log(1 + Math.min(l, slow) * 0.26 / 0.42) / 0.26 + Math.max(0, l - slow) / RingPaths.FAST) / pace;
	}

	/** How many ticks behind {@code o}, who flies before it, it wants to be. */
	private double behind(RingHome o) {
		double same = o.right == right ? 1 : Mth.lerp(room, left > 3 ? 1 : 0.6, tight && left < 3 ? 0.8 : 0.5), law = law();
		return Mth.lerp(Mth.clamp((left - 4) / 9, 0, 1), BEAT, Math.min(BEAT, GAP / law)) * same;
	}

	/** Its way as it is this frame. */
	private void lay(double now, Arm arm, Arm other) {
		if (onArm()) {
			return;
		}
		if (Double.isNaN(clock)) {
			clock = since = now;
			lay(arm, other);
			all = length();
			left = all;
			route = -1;
		}
		age = wait ? 0 : now - since;
		laid = lay(arm, other);
		all = length();
	}

	private int laid;

	private double length() {
		double l = 0;
		for (int i = 1; i < n; i++) {
			l += way[i].distanceTo(way[i - 1]);
		}
		return l;
	}

	private void fly(double now, double dt, Arm arm, List<RingHome> order, int me) {
		clock = now;
		if (onArm()) {
			pos = arm.gate().subtract(arm.axis().scale((1 - Math.pow(1 - slid(now), 1.7)) * (OFF_HAND - 7.5) / 16));
			rot.set(along(arm.axis()));
			r = arm.size();
			half = r * BAND;
			vel = Vec3.ZERO;
			return;
		}
		if (dt > 0 && !wait) {
			double off = age > 1 && laid == route ? Mth.clamp((all - s - left) / dt, 0, 3) : 0; // (he runs away from it)
			away += (off - away) * (1 - Math.exp(-dt / 2));
			double next = RingPaths.speed(v + (me > 0 ? 0.35 * dt : 0), all - s, away, age + (hurry ? 90 : 0), dt, pace * (me > 0 ? CATCH_UP : 1)), most = next;
			double close = 1, law = law();
			for (int i = 0; i < me; i++) {
				RingHome o = order.get(i);
				if (o.wait) {
					continue;
				}
				double his = o.onArm() ? 1 : (o.v - Math.max(0, o.away)) / o.law(), late = eta(now) - his * dt - o.eta(now) - behind(o); // (that one has already moved)
				most = Math.min(most, Math.max(0, Math.max(0, away) + law * (his + late * 0.9)));
				close = Math.min(close, 1 + late / behind(o));
			}
			// another one comes by on another way, or goes on to the other hand from the same place: it lets that one go first
			for (int i = 0; i < order.size(); i++) {
				RingHome o = order.get(i);
				if (o == this || o.wait || o.onArm()) {
					continue;
				}
				Vec3 d = o.pos.subtract(pos);
				double air = apart(this, o), ahead = d.dot(tangent), same = o.tangent.dot(tangent);
				if (air < 0.3 && ahead > 0 && (i < me ? same < 0.6 : same > 0.6 && ahead > 0.15) || air < 0.3 && ahead > 0.15 && same > 0.6 && Math.abs(left - o.left) > 1.5 * d.length() + 0.3) {
					most = Math.min(most, Math.max(0, o.vel.dot(tangent)) + law * Math.max(0.12, (air - 0.06) * 3));
				}
			}
			spread += (Mth.clamp(1 - close, 0, 1) - spread) * (1 - Math.exp(-dt / 2.5));
			v = Math.max(most, Math.min(next, v - (0.4 + 0.3 * v) * dt));
			s += v * dt;
		}
		lived += dt;
		if (wait) {
			hung += dt;
		}
		double before = s;
		s = Math.min(s, all);
		left = all - s;
		Vec3 p = smooth(s, all);
		double near = Mth.clamp(left / 1.4, 0, 1);
		if (route >= 0 && laid != route && last != null) { // the way itself changed: no jump
			Vec3 gap = last.subtract(p).scale(1 / Math.max(0.3, near)).subtract(drift.scale(age * Math.exp(-age / TAU))).subtract(beside).subtract(pushed);
			off = gap.lengthSqr() < 36 ? gap : Vec3.ZERO;
		} else if (dt > 0) {
			off = off.scale(Math.exp(-dt / 2.2));
		}
		route = laid;
		Vec3 mid = p.add(off.scale(near)).add(drift.scale(age * Math.exp(-age / TAU) * near));
		Vec3 was = pos;
		Vec3 to = smooth(Math.min(all, s + 0.4), all).subtract(smooth(Math.max(0, s - 0.1), all));
		to = to.lengthSqr() < 1.0e-8 ? arm.axis().scale(-1) : to.normalize();
		besides(dt, arm, mid, to, near, order, me);
		pos = mid.add(beside.add(pushed).scale(near));
		if (left < 0.02) {
			onArmAt = now - (v > 0.05 ? Mth.clamp((before - all) / v, 0, dt) : 0);
		}
		// tumbling on the way, its hole towards the hand at the end
		float in = (float) Mth.clamp((2.4 - left) / 1.3, 0, 1);
		Quaternionf home = along(arm.axis()).rotateY((float) (left * 2.2));
		if (in < 1) {
			double own = ring * 2.4; // (each its own way of tumbling)
			Quaternionf free = along(to.scale(-1)).rotateY((float) (age * 0.55 + own)).rotateX((float) (0.55 * Math.sin(age * 0.33 + 1 + own)));
			home = free.slerp(home, in * in * (3 - 2 * in));
		}
		float open = wait ? 0 : (float) Mth.clamp(age / 4, 0, 1), size = Mth.lerp(in, FLY, arm.size());
		rot.set(wait ? new Quaternionf(q0).rotateY((float) (hung * 0.35)) : open < 1 ? new Quaternionf(q0).slerp(home, open) : home);
		r = RingPaths.fit(Mth.lerp(open, r0, size));
		half = Mth.lerp(open, half0, size * BAND);
		if (dt > 0) {
			keepOff(dt, arm, near, order, me);
			vel = pos.subtract(was).scale(1 / dt);
		}
		last = pos;
	}

	/** Whatever happened: it never touches one that flies before it. */
	private void keepOff(double dt, Arm arm, double near, List<RingHome> order, int me) {
		Vec3 low = arm.feet().add(0, 0.2, 0), high = arm.feet().add(0, arm.height(), 0);
		double ease = 0.45 * dt * Math.min(1, lived / 2); // (right where they started they draw apart smoothly)
		for (int k = 0; k < 3; k++) {
			boolean fine = true;
			for (int i = 0; i < me; i++) {
				RingHome o = order.get(i);
				double air = apart(this, o);
				if (air >= AIR) {
					clear |= 1 << o.ring;
					continue;
				}
				double far = AIR - air;
				if ((clear & 1 << o.ring) == 0 && (o.clear & 1 << ring) == 0 && Math.min(o.lived, lived) < 6) {
					far = Math.min(far, ease);
					ease -= far;
					if (far < 1.0e-4) {
						continue;
					}
				}
				Vec3 d = pos.subtract(o.pos), by = aside((d.lengthSqr() < 1.0e-4 ? across : d.normalize()).scale(far), low, high);
				if (by == null) { // no room beside it (a doorway): it drops back
					double back = Math.min(Math.max(far, 0.05), s);
					Vec3 step = smooth(s - back, all).subtract(smooth(s, all));
					if (step.lengthSqr() < 1.0e-6 || sight.free(pos, pos.add(step)) < Double.MAX_VALUE) {
						continue;
					}
					s -= back;
					left = all - s;
					v *= 0.8;
					pos = pos.add(step);
					fine = false;
					continue;
				}
				fine = false;
				pos = pos.add(by);
				pushed = pushed.add(by.scale(1 / Math.max(0.35, near)));
			}
			if (fine) {
				break;
			}
		}
	}

	/** That step, or as long a one level or upright if the ground, a block or he is there; null if there is no room at all. */
	private Vec3 aside(Vec3 by, Vec3 low, Vec3 high) {
		double l = by.length(), him = Math.min(0.6, to(pos, low, high));
		Vec3 flat = new Vec3(by.x, 0, by.z), level = flat.length() > l * 0.05 ? flat : new Vec3(across.x, 0, across.z);
		for (int k = 0; k < 4; k++) {
			Vec3 d = k == 0 ? by : k == 1 ? level : k == 2 ? new Vec3(-level.z, 0, level.x) : new Vec3(0, by.y < 0 ? 1 : -1, 0);
			if (d.lengthSqr() < 1.0e-8) {
				continue;
			}
			d = d.normalize();
			Vec3 step = d.scale(l);
			if (sight.free(pos, pos.add(d.scale(l + reach()))) == Double.MAX_VALUE && to(pos.add(step), low, high) >= him) {
				return step;
			}
		}
		return null;
	}

	/** Beside the way: to its own lane, away from whoever is too near, and not into a block or him. */
	private void besides(double dt, Arm arm, Vec3 mid, Vec3 to, double near, List<RingHome> order, int me) {
		if (across == null) { // the lanes turn off evenly to all sides
			Vec3 a = RingPaths.side(to), b = to.cross(a).normalize();
			double w = lane * 2.39996;
			across = a.scale(Math.cos(w)).add(b.scale(Math.sin(w)));
		}
		if (dt <= 0) {
			return;
		}
		tangent = to;
		Vec3 flat = across.subtract(to.scale(across.dot(to)));
		if (flat.lengthSqr() < 1.0e-4) {
			flat = RingPaths.side(to);
		}
		flat = flat.normalize();
		double turn = 0.10 * dt; // slowly round each other
		across = flat.scale(Math.cos(turn)).add(to.cross(flat).scale(Math.sin(turn))).normalize();
		boolean company = false;
		for (RingHome o : order) {
			company |= o != this && !o.onArm() && o.pos.distanceToSqr(pos) < 9;
		}
		crowd += ((company ? 1 : 0) - crowd) * (1 - Math.exp(-dt / (company ? 1.0 : 6)));
		double wide = Mth.lerp(Mth.clamp(spread * 1.6, 0, 1), LANE, Math.max(LANE, 0.47 * Math.sqrt(lane + 0.5)));
		double in = Mth.clamp((left - 1.2) / 2.4, 0, 1);
		Vec3 want = across.scale(wide * crowd * in * in * (3 - 2 * in));
		// away from those before it, now and in a moment
		Vec3 push = Vec3.ZERO;
		for (int i = 0; i < me; i++) {
			RingHome o = order.get(i);
			for (int k = 0; k < 3; k++) {
				Vec3 d = pos.add(vel.scale(k)).subtract(o.pos.add(o.vel.scale(k)));
				d = d.subtract(to.scale(d.dot(to) * 0.6)); // (rather aside than back)
				double most = reach() + o.reach() + 0.08, l = pos.add(vel.scale(k)).distanceTo(o.pos.add(o.vel.scale(k)));
				if (l < most && apart(this, o) < 0.1) {
					Vec3 way = d.lengthSqr() < 1.0e-3 ? across : d.normalize();
					push = push.add(way.scale((most - l) * (k == 0 ? 0.8 : 0.35)));
				}
			}
		}
		if (push.lengthSqr() > 0.5) {
			push = push.normalize().scale(0.7);
		}
		pushed = pushed.add(push.scale(1 - Math.exp(-dt / 0.9))).scale(Math.exp(-dt / 5));
		beside = beside.add(want.subtract(beside).scale(1 - Math.exp(-dt / Math.min(1.3, 0.8 + lived * 0.1))));
		Vec3 sum = beside.add(pushed);
		if (Math.abs(sum.y) > 0.02) { // the ground or a ceiling: only that far up or down, and all the way aside
			double clear = sight.free(mid, mid.add(0, sum.y + Math.signum(sum.y) * 0.36, 0));
			if (clear < Double.MAX_VALUE) {
				double k = Math.min(1, Math.max(0, clear - 0.36) / Math.abs(sum.y));
				beside = beside.multiply(1, k, 1);
				pushed = pushed.multiply(1, k, 1);
				sum = beside.add(pushed);
			}
		}
		double l = sum.length();
		if (l > 0.02) {
			// the blocks beside the way, here and a little further on
			double free = 1;
			Vec3 dir = sum.scale(1 / l);
			for (int k = 0; k < 2; k++) {
				Vec3 c = k == 0 ? mid : smooth(Math.min(all, s + 2 * v), all);
				double clear = sight.free(c, c.add(dir.scale(l + 0.42)));
				if (clear < Double.MAX_VALUE) {
					free = Math.min(free, Math.max(0, clear - 0.42) / l);
				}
			}
			room += (free - room) * (1 - Math.exp(-dt / (free < room ? 0.5 : 4)));
			double most = Math.max(0, Math.min(room, 1));
			double hard = sight.free(mid, mid.add(dir.scale(l * most + 0.36)));
			if (hard < Double.MAX_VALUE) {
				most = Math.min(most, Math.max(0, hard - 0.36) / l);
			}
			// him
			Vec3 low = arm.feet().add(0, 0.2, 0), high = arm.feet().add(0, arm.height(), 0);
			double him = Math.min(0.68, to(mid, low, high));
			if (to(mid.add(sum.scale(most * near)), low, high) < him - 0.01) {
				double no = most, yes = 0;
				for (int k = 0; k < 9; k++) {
					double half = (no + yes) / 2;
					if (to(mid.add(sum.scale(half * near)), low, high) < him - 0.01) {
						no = half;
					} else {
						yes = half;
					}
				}
				most = yes;
			}
			if (most < 1) {
				beside = beside.scale(most);
				pushed = pushed.scale(most);
			}
		} else {
			room += (1 - room) * (1 - Math.exp(-dt / 6));
		}
	}

	// ---------------------------------------------------------------- how near two rings are

	private float reach() {
		return r + 1.14f * RingPaths.thick(r);
	}

	/** How much air there is between two rings, measured along the line between their middles; under 0 they may touch. */
	public static double apart(RingHome a, RingHome b) {
		Vec3 d = a.pos.subtract(b.pos);
		double l = d.length();
		return l < 1.0e-6 ? -a.reach() - b.reach() : l - a.across(d.scale(1 / l)) - b.across(d.scale(1 / l));
	}

	/** How far it reaches from its middle in that direction: it is a flat disc of its outer width. */
	private double across(Vec3 d) {
		Vector3f hole = rot.transform(new Vector3f(0, 1, 0));
		double c = Math.abs(hole.x * d.x + hole.y * d.y + hole.z * d.z);
		return reach() * Math.sqrt(Math.max(0, 1 - c * c)) + half * 0.5 * c;
	}

	private static Quaternionf along(Vec3 axis) {
		return new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) axis.x, (float) axis.y, (float) axis.z).normalize());
	}

	// ---------------------------------------------------------------- the way

	/** Puts the points down it flies by, and says which kind of way it is (a new number = another way). */
	private int lay(Arm arm, Arm other) {
		n = 0;
		way[n++] = start;
		for (Vec3 c : corners) {
			if (n < 254) {
				way[n++] = c;
			}
		}
		Vec3 from = way[n - 1], gate = arm.gate(), axis = arm.axis(), front = gate.add(axis.scale(LINE_UP));
		Vec3 before = from.subtract(gate);
		double ahead = before.dot(axis);
		if (corners.isEmpty() && ahead > 0 && ahead < 2.4 && before.subtract(axis.scale(ahead)).length() < 0.2) { // it is right before the hand already
			way[n++] = gate;
			return 5;
		}
		double h = sight.free(gate, front.add(axis.scale(0.3)));
		if (h < Double.MAX_VALUE) {
			front = gate.add(axis.scale(Math.max(0.12, h - 0.3)));
		}
		int round = 0;
		// from behind or the side it goes round him, never through him or his arm
		Vec3 body = arm.feet().add(0, arm.height() * 0.5, 0), shoulder = gate.subtract(axis.scale(0.9));
		if (near(from, front, arm.feet().add(0, 0.2, 0), arm.feet().add(0, arm.height(), 0)) < 0.62 || near(from, front, shoulder, gate) < 0.55) {
			double across = from.subtract(body).dot(arm.side()), own = arm.right() ? 1 : -1, by = Math.abs(across) < 0.9 ? own : Math.signum(across);
			Vec3 lvl = new Vec3(axis.x, 0, axis.z), side = arm.side().scale(by);
			double y = Mth.clamp(front.y, arm.feet().y + 0.5, arm.feet().y + arm.height() + 0.3);
			Vec3 mid = new Vec3(body.x, y, body.z), beside = mid.add(side.scale(1.3)).add(lvl.scale(0.7)).add(0, by == own ? 0 : 0.6, 0);
			double w = sight.free(mid, beside.add(side.scale(0.3)));
			if (w < Double.MAX_VALUE) {
				beside = mid.add(side.scale(Math.max(0.55, w - 0.3)));
			}
			way[n++] = beside;
			round = by > 0 ? 1 : 2;
		}
		// from the other hand's side: before the rings that come home to that one, not through between them
		Vec3 last = way[n - 1], og = other.gate(), of = og.add(other.axis().scale(LINE_UP)), s = gate.subtract(og);
		if (last.subtract(og).dot(s) < 0 && near(last, front, og, of) < 0.62) {
			Vec3 out = of.add(other.axis().scale(0.75)).add(0, 0.6, 0);
			if (sight.free(of, out.add(other.axis().scale(0.3))) == Double.MAX_VALUE && sight.free(out, front) == Double.MAX_VALUE) {
				way[n++] = out;
				round += 3;
			}
		}
		way[n++] = front;
		way[n++] = gate;
		return corners.size() * 6 + round; // (0..5: 5 is never one of these)
	}

	/** How near the line from {@code a} to {@code b} comes to the line from {@code c} to {@code d}. */
	private static double near(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
		double best = Double.MAX_VALUE;
		for (int i = 0; i <= 6; i++) {
			best = Math.min(best, to(c.lerp(d, i / 6.0), a, b));
		}
		return best;
	}

	/** How near {@code q} is to the line from {@code a} to {@code b}. */
	private static double to(Vec3 q, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		return a.add(ab.scale(Mth.clamp(q.subtract(a).dot(ab) / Math.max(1.0e-9, ab.lengthSqr()), 0, 1))).distanceTo(q);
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
