package com.projecthero.mod.client.shangchi;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.DoubleFunction;

import org.joml.Vector3f;

import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.rings.EnergyRing;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi, the user's ring rule for his own moves: whatever is bigger than one ring may be is an {@link EnergyRing}. Every such move is a
 * few loops here; his ten rings are shared out over them and race round ({@link RingShapes}), and {@link #draw} joins them into bands of light.
 */
final class RingLoops {
	/** Ticks a band takes to open again once the rings have left it. */
	private static final double OPEN = 6;
	private static final Vec3 UP = new Vec3(0, 1, 0);

	/**
	 * @param way    the point at an angle (0..2 pi once round)
	 * @param up     half the band's height, the way it stands
	 * @param n      how many rings race in it
	 * @param turn   1 or -1
	 * @param pace   1 = as fast as every energy ring
	 * @param size   the small rings' radius
	 */
	record Loop(DoubleFunction<Vec3> way, Vec3 middle, double radius, Vec3 up, int n, int turn, double start, double pace, float size) {
		double angle(int k, double t) {
			return RingBand.angle(k, n, t * pace, turn, start);
		}
	}

	/** A band as it was last drawn: it fades from there when its move ends. */
	private record Last(RingShape shape, Loop[] loops, double t, double at) {
	}

	private RingLoops() {
	}

	/** Ticks since they began to race: the first ones are still on their way there. */
	static double time(double age) {
		return Math.max(0, age - 3);
	}

	private static Loop round(Vec3 c, Vec3 axis, double r, double half, int n, int turn, double start, float size) {
		Vec3[] plane = EnergyRing.plane(axis);
		return new Loop(a -> EnergyRing.at(c, plane, r, a), c, r, axis.normalize().scale(half), n, turn, start, 1, size);
	}

	/** A long narrow loop from {@code a} to {@code b}, {@code half} wide to both sides; {@code grow} 0..1 how far it reaches yet. */
	private static Loop oval(Vec3 a, Vec3 b, Vec3 side, double half, Vec3 up, int n, double grow, float size) {
		Vec3 d = b.subtract(a), f = d.normalize();
		double all = d.length(), len = Math.max(0.01, all * grow - 2 * half), arc = Math.PI * half, per = 2 * len + 2 * arc;
		return new Loop(q -> {
			double s = Mth.positiveModulo(q / (Math.PI * 2), 1) * per, x, z;
			if (s < len) {
				x = half + s;
				z = -half;
			} else if (s < len + arc) {
				double e = (s - len) / half;
				x = half + len + Math.sin(e) * half;
				z = -Math.cos(e) * half;
			} else if (s < 2 * len + arc) {
				x = half + len - (s - len - arc);
				z = half;
			} else {
				double e = (s - 2 * len - arc) / half;
				x = half - Math.sin(e) * half;
				z = Math.cos(e) * half;
			}
			return a.add(f.scale(x)).add(side.scale(z));
		}, a.add(d.scale(0.5)), all / 2, up, n, 1, 0, 0.6, size);
	}

	/** {@code n} rings over the loops, by these shares. */
	private static int[] share(int n, int... of) {
		int all = 0, left = n;
		for (int o : of) {
			all += o;
		}
		int[] out = new int[of.length];
		for (int i = 0; i < of.length; i++) {
			out[i] = i == of.length - 1 ? left : Math.min(left, Math.round(n * of[i] / (float) all));
			left -= out[i];
		}
		return out;
	}

	private static double smooth(double k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	/** The loops of this move right now, or null: its rings are where {@link RingShapes} says. */
	static Loop[] of(Player p, RingFlight.Track tr, RingShape sh, double age, float partial) {
		int n = Math.max(1, sh.n());
		switch (sh.kind()) {
			case RingShape.SHIELD -> { // all round him: one lying, two leaning, slowly turning
				Vec3 c = shield(p, partial);
				double r = shieldSize(p) * (0.5 + 0.5 * smooth(age / 6)), turn = age * 0.03;
				int[] m = share(n, 4, 3, 3);
				Loop[] l = new Loop[3];
				l[0] = round(c.add(0, -0.35, 0), UP, r * 0.97, 0.10, m[0], 1, 0, 0.21f);
				for (int i = 1; i < 3; i++) {
					double a = turn + i * Math.PI / 2;
					l[i] = round(c, new Vec3(Math.cos(a), 0.55, Math.sin(a)), r, 0.09, m[i], i == 1 ? -1 : 1, i, 0.21f);
				}
				return l;
			}
			case RingShape.DRILL -> { // a cone before him
				Vec3 look = p.getViewVector(partial), c = p.getEyePosition(partial).add(0, -0.45, 0);
				int[] m = share(n, 3, 3, 2, 2);
				double in = smooth(age / 6);
				Loop[] l = new Loop[4];
				for (int i = 0; i < 4; i++) {
					l[i] = round(c.add(look.scale(1.0 + i * 0.55 * in)), look, DRILL[i] * (0.4 + 0.6 * in), 0.11, m[i], 1, i * 0.8, 0.22f - 0.025f * i);
				}
				return l;
			}
			case RingShape.HAMMER -> {
				Vec3 way = hammerWay(sh, age), hit = way.cross(RingPaths.side(sh.b())).normalize(), c = hammerPivot(p, partial).add(way.scale(hammerLong(age)));
				int[] m = share(n, 6, 4);
				double in = smooth(age / 7);
				return new Loop[] { round(c, hit, 1.05 * in + 0.1, 0.13, m[0], 1, 0, 0.24f), round(c, hit, 0.55 * in + 0.1, 0.09, m[1], -1, 0, 0.19f) };
			}
			case RingShape.STORM -> {
				Vec3 c = tr.moving(sh, partial);
				int[] m = share(n, 2, 2, 3, 3);
				double in = smooth(age / 10);
				Loop[] l = new Loop[4];
				for (int i = 0; i < 4; i++) {
					double sway = i * 0.12;
					l[i] = round(c.add(Math.sin(age * 0.16 + i) * sway, 0.25 + i * 0.95 * in, Math.cos(age * 0.13 + i) * sway), new Vec3(Math.sin(age * 0.2 + i) * 0.14, 1, Math.cos(age * 0.17 + i) * 0.14),
							(0.55 + i * 0.52) * (0.4 + 0.6 * in), 0.11, m[i], 1, i * 0.9, 0.23f);
				}
				return l;
			}
			case RingShape.CAGE -> {
				double r = sh.val() * Mth.lerp(smooth((age - 3) / 5), 1.9, 1.0), turn = age * 0.05;
				int[] m = share(n, 2, 2, 2, 2, 2);
				Loop[] l = new Loop[5];
				for (int i = 0; i < 3; i++) { // standing, all through the poles
					double a = i * Math.PI / 3 + turn;
					l[i] = round(sh.a(), new Vec3(Math.cos(a), 0, Math.sin(a)), r, 0.07, m[i], i % 2 == 0 ? 1 : -1, i * 0.7, 0.2f);
				}
				for (int i = 3; i < 5; i++) { // and lying round it
					double lat = i == 3 ? -0.45 : 0.45;
					l[i] = round(sh.a().add(0, Math.sin(lat) * r, 0), UP, Math.cos(lat) * r + 0.03, 0.09, m[i], i == 3 ? 1 : -1, i, 0.2f);
				}
				return l;
			}
			case RingShape.GIANT -> {
				Vec3 c = tr.moving(sh, partial), axle = RingPaths.side(sh.b());
				double r = (RingConstructs.GIANT_RADIUS - 0.08) * (0.3 + 0.7 * smooth(age / 8));
				int[] m = share(n, 3, 4, 3);
				Loop[] l = new Loop[3];
				for (int i = 0; i < 3; i++) {
					l[i] = round(c.add(axle.scale((i - 1) * 0.4)), axle, r, i == 1 ? 0.18 : 0.14, m[i], -1, i * 0.5, 0.3f);
				}
				return l;
			}
			case RingShape.SAW -> {
				Vec3 c = tr.moving(sh, partial), axis = sawAxis(sh);
				double in = smooth(age / 6);
				int[] m = share(n, 7, 3);
				return new Loop[] { round(c, axis, RingConstructs.SAW_RADIUS * (0.4 + 0.6 * in), 0.09, m[0], 1, 0, 0.23f), round(c, axis, 0.5, 0.06, m[1], -1, 0, 0.18f) };
			}
			case RingShape.LAUNCHER -> {
				int rows = Math.max(1, (n + 1) / 2);
				Loop[] l = new Loop[rows];
				for (int i = 0; i < rows; i++) {
					l[i] = round(sh.a().add(sh.b().scale(i * RingConstructs.LAUNCHER_STEP)), sh.b(), 1.2 - i * 0.05, 0.13, Math.min(2, n - 2 * i), i % 2 == 0 ? 1 : -1, i * 0.7, 0.29f);
				}
				return l;
			}
			case RingShape.BRIDGE -> {
				Vec3 f = sh.b().normalize(), side = RingPaths.side(sh.b());
				double w = RingConstructs.BRIDGE_HALF;
				return new Loop[] { oval(sh.a().subtract(f.scale(w)).add(0, 0.03, 0), sh.a().add(sh.b().scale(n - 1)).add(f.scale(w)).add(0, 0.03, 0), side, w, new Vec3(0, 0.1, 0), n, smooth((age - 2) / 12), 0.3f) };
			}
			case RingShape.LADDER -> {
				Vec3 out = out(tr, sh);
				return new Loop[] { oval(sh.a().add(0, -0.45, 0), sh.a().add(sh.b().scale(n - 1)).add(0, 0.45, 0), RingPaths.side(out), 0.42, out.scale(0.08), n, smooth((age - 2) / 12), 0.22f) };
			}
			case RingShape.DRAGON -> {
				if (age < sh.val()) {
					return null; // still circling up round him
				}
				Loop[] l = new Loop[n];
				for (int i = 0; i < n; i++) { // a collar of light each, all down its neck and body
					double s = 1.4 + i * 1.25;
					Vec3 at = DragonBody.point(sh, age - sh.val(), s, partial), d = DragonBody.point(sh, age - sh.val(), s - 0.2, partial).subtract(at);
					l[i] = round(at, d.lengthSqr() < 1.0e-8 ? sh.b() : d, DragonBody.girth(s) + 0.16, 0.08, 1, i % 2 == 0 ? 1 : -1, i, 0.2f);
				}
				return l;
			}
			default -> {
				return null;
			}
		}
	}

	private static final double[] DRILL = { 0.95, 0.70, 0.45, 0.22 };

	/** Round him, and round what he rides. */
	static Vec3 shield(Player p, float partial) {
		Vec3 c = p.getPosition(partial).add(0, p.getBbHeight() * 0.55, 0);
		return p.getVehicle() == null ? c : c.add(0, -p.getVehicle().getBbHeight() * 0.3, 0);
	}

	private static double shieldSize(Player p) {
		return p.getVehicle() == null ? 1.45 : Mth.clamp(1.3 + p.getVehicle().getBbWidth() * 0.55, 1.6, 2.8);
	}

	private static Vec3 hammerPivot(Player p, float partial) {
		return p.getPosition(partial).add(0, 1.35, 0);
	}

	/** From his hands to the hammer's head: up and back over his shoulder, then down before him. */
	private static Vec3 hammerWay(RingShape sh, double age) {
		double hit = com.projecthero.mod.shangchi.ShangTable.HAMMER_HIT, fall = Mth.clamp((age - hit + 5) / 5, 0, 1);
		double deg = Mth.lerp(fall * fall, Mth.lerp(smooth(age / 9), 60, 128), -19);
		return sh.b().scale(Math.cos(Math.toRadians(deg))).add(0, Math.sin(Math.toRadians(deg)), 0);
	}

	private static double hammerLong(double age) {
		return 1.2 + 2.3 * smooth(age / 8);
	}

	private static Vec3 sawAxis(RingShape sh) {
		return new Vec3(0.12, 1, 0.08).add(sh.b().scale(-0.25)).normalize();
	}

	/** The way out of the wall the ladder hangs on: its rings know. */
	private static Vec3 out(RingFlight.Track tr, RingShape sh) {
		for (RingFlight.View v : tr.views) {
			if (v.state.mode() == Ring.PLACED) {
				return v.state.a();
			}
		}
		return new Vec3(0, 0, 1);
	}

	/** Which of a hanging move's rings ring {@code i} is. */
	static int hung(RingFlight.Track tr, int i) {
		int k = 0;
		for (int j = 0; j < i; j++) {
			if (tr.views[j].state.mode() == Ring.PLACED) {
				k++;
			}
		}
		return k;
	}

	/** Takes ring {@code idx} of this move to its place in its loop; false if the move has none. */
	static boolean place(Player p, RingFlight.Track tr, RingShape sh, int idx, double age, float partial, RingShapes.Place out) {
		Loop[] loops = of(p, tr, sh, age, partial);
		if (loops == null) {
			return false;
		}
		double t = time(age);
		for (Loop l : loops) {
			if (idx < l.n) {
				double a = l.angle(idx, t);
				Vec3 at = l.way.apply(a), d = l.way.apply(a + 0.02 * l.turn).subtract(at);
				out.at(at, d.lengthSqr() < 1.0e-10 ? UP : d.normalize(), l.size).spin(age * 0.9 + idx);
				return true;
			}
			idx -= l.n;
		}
		out.at(loops[0].middle, UP, 0.2f);
		return true;
	}

	// ---------------------------------------------------------------- drawing

	private static final Map<java.util.UUID, Map<Integer, Last>> LAST = new HashMap<>();

	static void clear() {
		LAST.clear();
	}

	static void draw(RingFire.Brush g, Player p, RingFlight.Track tr, float partial) {
		if (tr.seen == null) {
			return;
		}
		double now = ShangClock.now();
		Map<Integer, Last> mine = LAST.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
		for (RingShape sh : tr.seen.shapes()) {
			double age = tr.shapeAge(sh);
			Loop[] loops = of(p, tr, sh, age, partial);
			if (loops == null) {
				continue;
			}
			double t = time(age);
			float shut = EnergyRing.closed(t);
			mine.put(sh.kind(), new Last(sh, loops, t, now));
			bands(g, tr.ink, loops, t, shut, 1);
			extras(g, p, tr, sh, loops, age, shut, partial);
		}
		lights(g, p, tr, partial);
		for (Iterator<Last> it = mine.values().iterator(); it.hasNext();) {
			Last l = it.next();
			double gone = now - l.at;
			if (gone > OPEN || gone < 0) {
				it.remove();
			} else if (gone > 0) {
				float left = (float) (1 - gone / OPEN);
				bands(g, tr.ink, l.loops, l.t + gone, EnergyRing.closed(l.t) * left, left);
			}
		}
	}

	private static void bands(RingFire.Brush g, RingInk ink, Loop[] loops, double t, float shut, float strong) {
		for (Loop l : loops) {
			RingBand.draw(g, ink, l.way, l.middle, l.radius, l.up, l.n, t * l.pace, l.turn, l.start, shut, strong);
		}
	}

	/** What the light does: the shield's sheet, the saw's teeth, the bridge's floor, the ladder's rungs. */
	private static void extras(RingFire.Brush g, Player p, RingFlight.Track tr, RingShape sh, Loop[] loops, double age, float shut, float partial) {
		RingInk ink = tr.ink;
		double t = time(age);
		if (shut < 0.3f) {
			return;
		}
		float on = (shut - 0.3f) / 0.7f;
		switch (sh.kind()) {
			case RingShape.SHIELD -> {
				Minecraft mc = Minecraft.getInstance();
				boolean own = p == mc.player && mc.options.getCameraType().isFirstPerson();
				dome(g, ink, loops[1].middle, loops[1].radius, on * (own ? 0.05f : 0.20f), t);
			}
			case RingShape.DRILL -> { // cutting edges of light, wound round the cone to its tip
				Vec3 look = p.getViewVector(partial), base = loops[0].middle, tip = loops[3].middle.add(look.scale(0.55));
				Vec3[] pl = EnergyRing.plane(look);
				double len = tip.distanceTo(base);
				for (int j = 0; j < 3; j++) {
					Vec3 last = null;
					for (int k = 0; k <= 16; k++) {
						double f = k / 16.0, r = loops[0].radius * (1 - f) * 1.06;
						Vec3 at = EnergyRing.at(base.add(look.scale(len * f)), pl, r, j * Math.PI * 2 / 3 + f * 5.5 + t * 0.9);
						if (last != null) {
							RingFire.line(g, last, at, 0.05f, 0.05f, ink.at(0.8f, 0.8f * on), ink.at(0.8f, 0.8f * on));
							RingFire.soft(g, last, at, 0.16f, 0.16f, ink.at(0.4f, 0.35f * on), ink.at(0.4f, 0.35f * on));
						}
						last = at;
					}
				}
			}
			case RingShape.HAMMER -> {
				Vec3 way = hammerWay(sh, age), c = loops[0].middle, hit = way.cross(RingPaths.side(sh.b())).normalize();
				film(g, ink, c, hit, loops[0].radius, 0.4f * on, t);
				Vec3 a = tr.hand(p, true, partial).lerp(tr.hand(p, false, partial), 0.5), b = c.subtract(way.scale(loops[0].radius));
				RingFire.bond(g, ink, f -> a.lerp(b, f), 14, a.distanceTo(b), 0.10f, 61, on);
			}
			case RingShape.STORM -> { // streaks of wind and light round the funnel
				for (int j = 0; j < 5; j++) {
					Vec3 last = null;
					for (int k = 0; k <= 14; k++) {
						double f = k / 14.0;
						int i = Math.min(2, (int) (f * 3));
						Vec3 c = loops[i].middle.lerp(loops[i + 1].middle, f * 3 - i);
						double r = Mth.lerp(f * 3 - i, loops[i].radius, loops[i + 1].radius) * 1.05, a = j * Math.PI * 2 / 5 + f * 3.2 - t * 0.55;
						Vec3 at = c.add(Math.cos(-a) * r, 0, Math.sin(-a) * r);
						if (last != null) {
							float q = on * (float) Math.sin(Math.PI * f);
							RingFire.soft(g, last, at, 0.13f, 0.13f, ink.at(0.4f, 0.45f * q), ink.at(0.4f, 0.45f * q));
							RingFire.line(g, last, at, 0.02f, 0.02f, ink.at(0.85f, 0.7f * q), ink.at(0.85f, 0.7f * q));
						}
						last = at;
					}
				}
				RingFire.pool(g, ink, loops[0].middle, 2.4f, 0.6f * on);
			}
			case RingShape.SAW -> {
				Vec3 axis = sawAxis(sh), c = loops[0].middle;
				double r = loops[0].radius;
				film(g, ink, c, axis, r, 0.28f * on, t);
				Vec3[] plane = EnergyRing.plane(axis);
				for (int i = 0; i < 10; i++) {
					double a = i * Math.PI / 5 + t * 0.7;
					Vec3 root = EnergyRing.at(c, plane, r, a), tip = EnergyRing.at(c, plane, r * 1.4, a - 0.24), heel = EnergyRing.at(c, plane, r, a - 0.32);
					RingFire.line(g, root, tip, 0.075f, 0.004f, ink.at(0.9f, 0.9f * on), ink.at(0.75f, 0.8f * on));
					RingFire.line(g, heel, tip, 0.03f, 0.004f, ink.at(0.55f, 0.8f * on), ink.at(0.6f, 0.7f * on));
				}
			}
			case RingShape.GIANT -> { // it grips the ground
				Vec3 low = loops[1].middle.add(0, -loops[1].radius, 0);
				RingFire.pool(g, ink, low.add(0, 0.4, 0), 2.2f, 0.7f * on);
			}
			case RingShape.BRIDGE -> {
				Vec3 f = sh.b().normalize(), side = RingPaths.side(sh.b());
				double w = RingConstructs.BRIDGE_HALF - 0.04, len = (sh.b().length() * (Math.max(1, sh.n()) - 1) + 2 * w) * smooth((age - 2) / 12);
				Vec3 a = sh.a().subtract(f.scale(w)).add(0, 0.05, 0);
				int cuts = Mth.clamp((int) (len * 1.6), 4, 30);
				for (int i = 0; i < cuts; i++) {
					for (int j = 0; j < 4; j++) {
						double x0 = len * i / cuts, x1 = len * (i + 1) / cuts, z0 = -w + j * w / 2, z1 = z0 + w / 2;
						int run = j % 2 == 0 ? 1 : -1;
						int c0 = ink.at(0.55f, on * (0.26f + 0.42f * RingFire.noise(i * 0.6 - run * t * 0.45, j * 5))), c1 = ink.at(0.55f, on * (0.26f + 0.42f * RingFire.noise((i + 1) * 0.6 - run * t * 0.45, j * 5)));
						RingBand.quad(g, a.add(f.scale(x0)).add(side.scale(z0)), a.add(f.scale(x1)).add(side.scale(z0)), a.add(f.scale(x1)).add(side.scale(z1)), a.add(f.scale(x0)).add(side.scale(z1)), c0, c1);
					}
				}
			}
			case RingShape.LADDER -> {
				Vec3 side = RingPaths.side(out(tr, sh)).scale(0.42);
				int steps = Math.max(1, (int) Math.round(sh.b().y * (sh.n() - 1) / 0.5));
				for (int i = 0; i <= steps * smooth((age - 2) / 12); i++) {
					Vec3 c = sh.a().add(0, sh.b().y * (sh.n() - 1) * i / steps, 0);
					float k = on * (0.7f + 0.3f * RingFire.noise(i - t * 0.3, 7));
					RingFire.line(g, c.subtract(side), c.add(side), 0.035f, 0.035f, ink.at(0.8f, k), ink.at(0.8f, k));
					RingFire.soft(g, c.subtract(side), c.add(side), 0.12f, 0.12f, ink.at(0.45f, 0.5f * k), ink.at(0.45f, 0.5f * k));
				}
			}
			default -> {
			}
		}
	}

	/** What isn't a loop: the two beams, the cannon's ball, the sentries' shots, the threads to the rings that are lodged. */
	private static void lights(RingFire.Brush g, Player p, RingFlight.Track tr, float partial) {
		RingInk ink = tr.ink;
		for (RingShape sh : tr.seen.shapes()) {
			double age = tr.shapeAge(sh);
			switch (sh.kind()) {
				case RingShape.BEAMS -> beams(g, p, tr, sh, age, partial);
				case RingShape.CANNON -> {
					if (sh.val() > 0) {
						Vec3 c = tr.moving(sh, partial), tail = c.subtract(sh.b().scale(2.6));
						float k = sh.val() - 1;
						RingFire.bond(g, ink, f -> tail.lerp(c, f), 12, 2.6, 0.12f + 0.12f * k, 71, 1);
						RingFire.ball(g, ink, c, 0.26f + 0.26f * k, 1, 45);
						RingFire.pool(g, ink, c, 2, 1);
					} else {
						float k = (float) Mth.clamp((age - 8) / com.projecthero.mod.shangchi.ShangTable.CANNON_FULL, 0, 1);
						if (age > 6) {
							Vec3 look = p.getViewVector(partial), c = RingShapes.barrel(p, partial).add(look.scale(0.75 + 0.235 * (sh.n() + 0.6)));
							RingFire.ball(g, ink, c, 0.10f + 0.20f * k, k, 45);
						}
					}
				}
				case RingShape.SENTRIES -> {
					double shot = age - sh.val();
					if (sh.val() > 0 && shot >= -1 && shot < 5) {
						Vec3 from = RingPaths.sentry(p.getPosition(partial), (int) sh.b().x, sh.n(), age);
						float k = (float) (1 - Math.max(0, shot) / 5);
						RingFire.bond(g, ink, f -> from.lerp(sh.a(), f), 14, from.distanceTo(sh.a()), 0.05f * k + 0.01f, (int) sh.val(), k);
						RingFire.glow(g, sh.a(), 0.5f * k, ink.at(0.8f, 0.7f * k), ink.at(0.4f, 0));
					}
				}
				case RingShape.LODGE -> {
					if (age > sh.val()) {
						for (RingFlight.View v : tr.views) {
							if (!v.onArm && v.state.mode() == Ring.SHAPE && v.state.shape() == RingShape.LODGE) {
								Vec3 a = tr.hand(p, v.state.idx() % 2 == 0, partial), b = v.at.pos;
								float k = (float) Mth.clamp((age - sh.val()) / 6, 0, 1);
								RingFire.line(g, a, b, 0.012f, 0.02f, ink.at(0.7f, 0.55f * k), ink.at(0.9f, 0.8f * k));
							}
						}
					}
				}
				default -> {
				}
			}
		}
	}

	private static void beams(RingFire.Brush g, Player p, RingFlight.Track tr, RingShape sh, double age, float partial) {
		RingInk ink = tr.ink;
		Vec3 eye = p.getEyePosition(partial), look = p.getViewVector(partial);
		float ready = (float) Mth.clamp(age / Math.max(1, sh.val()), 0, 1);
		Vec3[] from = new Vec3[2];
		for (int a = 0; a < 2; a++) {
			from[a] = tr.hand(p, a == 0, partial).add(look.scale(1.25));
			RingFire.ball(g, ink, from[a], 0.05f + 0.09f * ready, ready, 47 + a);
		}
		if (ready < 1 || com.projecthero.mod.client.beamclash.BeamClashClient.hides(p)) {
			return; // (in a clash the clash draws them)
		}
		double out = Math.min(1, (age - sh.val()) / 3);
		Vec3 far = eye.add(look.scale(com.projecthero.mod.shangchi.ShangTable.BEAM_RANGE));
		var hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, far, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		Vec3 end = hit.getLocation();
		for (int a = 0; a < 2; a++) {
			Vec3 s = from[a], e = s.lerp(end.add(from[a].subtract(from[1 - a]).scale(0.12)), out);
			double len = s.distanceTo(e);
			int seg = Mth.clamp((int) (len * 1.5), 8, 40);
			float beat = 0.9f + 0.15f * RingFire.noise(age * 1.3, 9 + a);
			RingFire.soft(g, s, e, 0.34f * beat, 0.42f * beat, ink.at(0.35f, 0.55f), ink.at(0.35f, 0.5f));
			RingFire.line(g, s, e, 0.10f * beat, 0.13f * beat, ink.at(0.95f, 1), ink.at(0.95f, 1));
			RingFire.bond(g, ink, f -> s.lerp(e, f), seg, len, 0.13f, 81 + a, 1);
			RingFire.glow(g, e, 0.8f * beat, ink.at(0.8f, 0.8f), ink.at(0.35f, 0));
		}
		RingFire.pool(g, ink, end.subtract(look.scale(0.3)), 2.4f, 1);
	}

	/** A thin shell of light all round: brighter patches drift over it. */
	private static void dome(RingFire.Brush g, RingInk ink, Vec3 c, double r, float a, double t) {
		int rows = 6, cols = 14;
		for (int i = 0; i < rows; i++) {
			double la = -Math.PI / 2 + Math.PI * i / rows, lb = la + Math.PI / rows;
			for (int j = 0; j < cols; j++) {
				double x0 = Math.PI * 2 * j / cols, x1 = Math.PI * 2 * (j + 1) / cols;
				int ca = ink.at(0.5f, a * (0.35f + 0.9f * RingFire.noise(i * 1.7 + t * 0.12, j % cols + 3))), cb = ink.at(0.5f, a * (0.35f + 0.9f * RingFire.noise((i + 1) * 1.7 + t * 0.12, j % cols + 3)));
				RingBand.quad(g, ball(c, r, la, x0), ball(c, r, la, x1), ball(c, r, lb, x1), ball(c, r, lb, x0), ca, cb);
			}
		}
	}

	private static Vec3 ball(Vec3 c, double r, double lat, double lon) {
		return c.add(Math.cos(lat) * Math.cos(lon) * r, Math.sin(lat) * r, Math.cos(lat) * Math.sin(lon) * r);
	}

	/** A thin sheet of light inside a loop. */
	private static void film(RingFire.Brush g, RingInk ink, Vec3 c, Vec3 axis, double r, float a, double t) {
		Vec3[] pl = EnergyRing.plane(axis);
		Vector3f u = new Vector3f((float) pl[0].x, (float) pl[0].y, (float) pl[0].z), v = new Vector3f((float) pl[1].x, (float) pl[1].y, (float) pl[1].z);
		float beat = 0.85f + 0.15f * RingFire.noise(t * 0.5, 4);
		RingFire.disc(g, c, u, v, (float) r, ink.at(0.45f, a * 0.45f * beat), ink.at(0.6f, a * beat));
	}
}
