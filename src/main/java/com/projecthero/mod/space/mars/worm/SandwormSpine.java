package com.projecthero.mod.space.mars.worm;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Sandworm's body: it follows the exact path its head took, on both sides. {@code s} is blocks behind the jaw hinge (the
 * entity's position), up to {@link #LENGTH}. Where its armour and its soft gaps are is decided here for the model
 * (scratchpad/mars_v0182/worm.js), the hit-boxes and the hits alike.
 */
public final class SandwormSpine {
	/** Jaw hinge to the end of the tail; the closed jaws reach {@link #JAWS} further forward. */
	public static final double LENGTH = 54.5, JAWS = 5.75;
	public static final int RINGS = 10;
	public static final double TAIL = 50.5, NECK = 1.125;
	/** The radius of the armour and of the flesh under it, where the body is thickest. */
	public static final double ARMOUR = 3.1, FLESH = 2.5;

	/** What a spot on the body is. */
	public enum Zone {
		ARMOUR, SOFT, MOUTH, MISS
	}

	private record Point(Vec3 at, Vec3 up, double far) {
	}

	private final List<Point> points = new ArrayList<>();
	private Vec3 head = Vec3.ZERO, headUp = new Vec3(0, 1, 0);
	private double far, step;

	/** The middle of armour ring {@code i}. */
	public static double ring(int i) {
		return 5.25 + i * 4.75;
	}

	/** How thick the body is here, 1 = thickest. */
	public static double fat(double s) {
		double f = Mth.clamp((s + JAWS) / 60, 0, 1);
		return f < 0.06 ? 0.94 + f : f < 0.4 ? 1 : 1 - Math.pow((f - 0.4) / 0.6, 1.6) * 0.62;
	}

	/** Armour, or a gap between two rings. {@code slack} widens the gaps at both ends. */
	public static Zone zone(double s, double slack) {
		if (s < NECK + 0.875 - slack || s > TAIL - 1 + slack) {
			return Zone.ARMOUR;
		}
		for (int i = 0; i < RINGS; i++) {
			if (Math.abs(s - ring(i)) < 1.625 * Math.sqrt(fat(ring(i))) - slack) {
				return Zone.ARMOUR;
			}
		}
		return Zone.SOFT;
	}

	public static double radius(double s) {
		return (zone(s, 0) == Zone.ARMOUR ? ARMOUR : FLESH) * (s > TAIL ? 0.42 * (1 - 0.5 * (s - TAIL) / (LENGTH - TAIL)) : fat(s));
	}

	/** Starts over: the head here, the body straight behind it along {@code back}. */
	public void reset(Vec3 at, Vec3 back) {
		points.clear();
		Vec3 b = back.normalize(), up = across(b, Math.abs(b.y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0));
		for (int i = 120; i >= 1; i--) {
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

	/** The head moved here (every tick). */
	public void push(Vec3 to) {
		if (points.isEmpty()) {
			reset(to, new Vec3(0, -1, 0));
			return;
		}
		Point last = points.getLast();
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
		while (points.size() > 2 && far - points.get(1).far > LENGTH + 4) {
			points.removeFirst();
		}
	}

	/** {@code behind}: ticks' worth of travel to look back (1 - partial tick, for drawing). */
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

	public Vec3 at(double s, double behind) {
		double a = far - s - behind * step;
		if (a > far) { // ahead of the head
			return head.add(way(0, behind).scale(a - far));
		}
		int i = index(a);
		Point p = points.get(i);
		Vec3 q = i + 1 < points.size() ? points.get(i + 1).at : head;
		double b = i + 1 < points.size() ? points.get(i + 1).far : far, span = b - p.far;
		return span < 1e-5 ? p.at : p.at.lerp(q, (a - p.far) / span);
	}

	/** The way the body points at {@code s}, toward the head. */
	public Vec3 way(double s, double behind) {
		double a = Math.max(s, 0.05);
		Vec3 d = at(a - 0.05 < 0.7 ? 0 : a - 0.7, behind).subtract(at(a + 0.7, behind));
		return d.lengthSqr() < 1e-8 ? new Vec3(0, 1, 0) : d.normalize();
	}

	public Vec3 up(double s, double behind) {
		double a = far - s - behind * step;
		int i = index(a);
		Vec3 u = points.get(i).up, v = i + 1 < points.size() ? points.get(i + 1).up : headUp;
		double span = (i + 1 < points.size() ? points.get(i + 1).far : far) - points.get(i).far;
		return across(way(s, behind), span < 1e-5 ? u : u.lerp(v, Mth.clamp((a - points.get(i).far) / span, 0, 1)));
	}

	/** The last tick's travel. */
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

	// ---------------------------------------------------------------- hits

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

	/** The spot on the body nearest to {@code p}, to about a quarter of a block. */
	public double nearest(Vec3 p) {
		double best = 0, d = Double.MAX_VALUE;
		for (double s = 0; s <= LENGTH; s += 1) {
			double q = at(s).distanceToSqr(p);
			if (q < d) {
				d = q;
				best = s;
			}
		}
		for (double s = Math.max(0, best - 0.75), e = Math.min(LENGTH, best + 0.75); s <= e; s += 0.25) {
			double q = at(s).distanceToSqr(p);
			if (q < d) {
				d = q;
				best = s;
			}
		}
		return best;
	}

	/**
	 * What a shot or a swing along this line meets first. {@code open}: the jaws are. The gaps are a third of a block more generous than they
	 * look; a line that passes close by a gap still counts.
	 */
	public Zone ray(Vec3 from, Vec3 dir, double reach, boolean open) {
		Vec3 d = dir.normalize(), w = way(0, 0), maw = head.add(w.scale(1.8));
		if (open && d.dot(w) < 0.25) {
			double t = maw.subtract(from).dot(d);
			if (t > -2 && t < reach + 3 && from.add(d.scale(Math.max(0, t))).distanceToSqr(maw) < 3.3 * 3.3) {
				return Zone.MOUTH;
			}
		}
		Vec3[] body = new Vec3[(int) LENGTH + 1];
		AABB all = new AABB(head, head);
		for (int i = 0; i < body.length; i++) {
			body[i] = at(i);
			all = all.minmax(new AABB(body[i], body[i]));
		}
		all = all.inflate(6);
		boolean near = false;
		for (double t = 0; t <= reach; t += 0.3) {
			Vec3 p = from.add(d.scale(t));
			if (!all.contains(p)) {
				continue;
			}
			if (!open && p.distanceToSqr(head.add(w.scale(2.4))) < 2.9 * 2.9) {
				return Zone.ARMOUR; // the closed jaws
			}
			int best = -1;
			double q = 25;
			for (int i = 0; i < body.length; i++) {
				double c = body[i].distanceToSqr(p);
				if (c < q) {
					q = c;
					best = i;
				}
			}
			if (best < 0) {
				continue;
			}
			double s = best, e = q;
			for (double k = Math.max(0, best - 0.8); k <= Math.min(LENGTH, best + 0.8); k += 0.2) {
				double c = at(k).distanceToSqr(p);
				if (c < e) {
					e = c;
					s = k;
				}
			}
			if (zone(s, 0.35) == Zone.SOFT) {
				double r = FLESH * fat(s);
				if (e < (r + 0.15) * (r + 0.15)) {
					return Zone.SOFT;
				}
				near |= e < (r + 0.5) * (r + 0.5);
			} else {
				double r = radius(s);
				if (e < r * r) {
					return Zone.ARMOUR;
				}
			}
		}
		return near ? Zone.SOFT : Zone.MISS;
	}
}
