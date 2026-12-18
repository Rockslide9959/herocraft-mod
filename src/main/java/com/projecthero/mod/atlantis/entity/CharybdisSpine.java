package com.projecthero.mod.atlantis.entity;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 rework: Charybdis's body. Like the Sandworm's ({@code SandwormSpine}) it follows the exact path its head took, on both sides,
 * so a 72-block serpent never cuts a corner its head didn't. {@code s} is blocks behind the middle of the head (the entity's box
 * centre). The model ({@code scratchpad/v0187/gen_charybdis_v2_v0187.js}), the hit-boxes ({@link CharybdisPart}) and the tail slam all
 * read it from here.
 */
public final class CharybdisSpine {
	/** Middle of the head to the back of the skull; one body segment; how many; the tail fan behind the last. */
	public static final double HEAD_BACK = 5.625, SEGMENT = 4.375, FAN = 5.0;
	public static final int SEGMENTS = 14;
	/** Middle of the head to the tip of the tail fan. */
	public static final double LENGTH = HEAD_BACK + SEGMENT * SEGMENTS + FAN;
	/** Half the body's width at each segment's front, in blocks (the model's numbers, 0.625 blocks a model pixel). */
	static final double[] HALF = { 4.06, 4.38, 4.5, 4.38, 4.25, 4.0, 3.75, 3.38, 3.0, 2.63, 2.19, 1.75, 1.38, 1.0 };

	private record Point(Vec3 at, Vec3 up, double far) {
	}

	private final List<Point> points = new ArrayList<>();
	private Vec3 head = Vec3.ZERO, headUp = new Vec3(0, 1, 0);
	private double far, step;

	/** Where body segment {@code i} begins. */
	public static double segment(int i) {
		return HEAD_BACK + i * SEGMENT;
	}

	/** How thick the body is here: its radius in blocks. */
	public static double radius(double s) {
		if (s <= HEAD_BACK) {
			return 4.4;
		}
		double k = (s - HEAD_BACK) / SEGMENT;
		int i = Mth.floor(k);
		if (i >= SEGMENTS - 1) {
			return Math.max(0.6, HALF[SEGMENTS - 1] * (1 - 0.5 * Math.min(1, (s - segment(SEGMENTS - 1)) / (SEGMENT + FAN))));
		}
		return Mth.lerp(k - i, HALF[i], HALF[i + 1]);
	}

	/** Starts over: the head here, the body straight behind it along {@code back}. */
	public void reset(Vec3 at, Vec3 back) {
		points.clear();
		Vec3 b = back.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : back.normalize();
		Vec3 up = across(b, Math.abs(b.y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0));
		int n = (int) Math.ceil((LENGTH + 4) / 0.5);
		for (int i = n; i >= 1; i--) {
			points.add(new Point(at.add(b.scale(i * 0.5)), up, -i * 0.5));
		}
		head = at;
		headUp = up;
		far = 0;
		step = 0;
	}

	public boolean empty() {
		return points.isEmpty();
	}

	/** {@code v} made square to {@code axis}. */
	private static Vec3 across(Vec3 axis, Vec3 v) {
		Vec3 r = v.subtract(axis.scale(v.dot(axis)));
		return r.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : r.normalize();
	}

	/** The head moved here (every tick, both sides). */
	public void push(Vec3 to) {
		if (points.isEmpty()) {
			reset(to, new Vec3(0, -1, 0));
			return;
		}
		Point last = points.get(points.size() - 1);
		double d = to.distanceTo(last.at);
		step = Math.max(0, last.far + d - far);
		far = last.far + d;
		head = to;
		if (d < 0.3) {
			return;
		}
		// the body doesn't twist as it turns, and slowly rolls its back upward again
		Vec3 way = to.subtract(last.at).scale(1 / d), up = across(way, last.up);
		if (Math.abs(way.y) < 0.8) {
			up = across(way, up.lerp(across(way, new Vec3(0, 1, 0)), 0.08 * Math.min(1, d)));
		}
		headUp = up;
		points.add(new Point(to, up, far));
		while (points.size() > 2 && far - points.get(1).far > LENGTH + 6) {
			points.remove(0);
		}
	}

	private int index(double at) {
		int lo = 0, hi = points.size() - 1;
		while (lo < hi) {
			int m = (lo + hi + 1) >>> 1;
			if (points.get(m).far <= at) {
				lo = m;
			} else {
				hi = m - 1;
			}
		}
		return lo;
	}

	public Vec3 at(double s) {
		return at(s, 0);
	}

	/** {@code behind}: ticks' worth of travel to look back (1 - partial tick, for drawing). */
	public Vec3 at(double s, double behind) {
		if (points.isEmpty()) {
			return head;
		}
		double a = far - s - behind * step;
		if (a > far) { // ahead of the head
			return head.add(way(0, behind).scale(a - far));
		}
		int i = index(a);
		Point p = points.get(i);
		Vec3 q = i + 1 < points.size() ? points.get(i + 1).at : head;
		double b = i + 1 < points.size() ? points.get(i + 1).far : far, span = b - p.far;
		return span < 1e-5 ? p.at : p.at.lerp(q, Mth.clamp((a - p.far) / span, 0, 1));
	}

	/** The way the body points at {@code s}, toward the head. */
	public Vec3 way(double s, double behind) {
		double a = Math.max(s, 0.05);
		Vec3 d = at(a - 0.05 < 1.0 ? 0 : a - 1.0, behind).subtract(at(a + 1.0, behind));
		return d.lengthSqr() < 1e-8 ? new Vec3(0, 1, 0) : d.normalize();
	}

	public Vec3 up(double s, double behind) {
		if (points.isEmpty()) {
			return headUp;
		}
		double a = far - s - behind * step;
		int i = index(a);
		Vec3 u = points.get(i).up, v = i + 1 < points.size() ? points.get(i + 1).up : headUp;
		double span = (i + 1 < points.size() ? points.get(i + 1).far : far) - points.get(i).far;
		return across(way(s, behind), span < 1e-5 ? u : u.lerp(v, Mth.clamp((a - points.get(i).far) / span, 0, 1)));
	}

	public double step() {
		return step;
	}

	/** Oldest first, for somebody who only now sees it. */
	public List<Vec3> path() {
		List<Vec3> out = new ArrayList<>();
		points.forEach(p -> out.add(p.at));
		return out;
	}

	public void load(List<Vec3> path) {
		if (path.size() > 1) {
			points.clear();
			Vec3 a = path.get(0), w = path.get(1).subtract(a).normalize();
			points.add(new Point(a, across(w, Math.abs(w.y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0)), 0));
			far = 0;
			path.subList(1, path.size()).forEach(this::push);
			step = 0;
		}
	}

	/** A box round the body between two spots. */
	public AABB box(double s0, double s1) {
		AABB b = null;
		for (int i = 0; i <= 4; i++) {
			double s = Mth.lerp(i / 4.0, s0, s1), r = radius(s);
			Vec3 p = at(s), w = way(s, 0);
			AABB c = new AABB(p, p).inflate(r * Math.sqrt(1 - w.x * w.x) + 0.1, r * Math.sqrt(1 - w.y * w.y) + 0.1, r * Math.sqrt(1 - w.z * w.z) + 0.1);
			b = b == null ? c : b.minmax(c);
		}
		return b;
	}

	/** The whole body's bounds (culling, the boss bar's reach). */
	public AABB bounds() {
		AABB b = new AABB(head, head);
		for (double s = 0; s <= LENGTH; s += 3) {
			Vec3 p = at(s);
			b = b.minmax(new AABB(p, p));
		}
		return b.inflate(5);
	}

	/** The spot on the body nearest to {@code p} (to a block), and how far it is from the body's surface. */
	public double nearest(Vec3 p) {
		double best = 0, d = Double.MAX_VALUE;
		for (double s = 0; s <= LENGTH; s += 1) {
			double q = at(s).distanceToSqr(p);
			if (q < d) {
				d = q;
				best = s;
			}
		}
		return best;
	}
}
