package com.projecthero.mod.ironman.gantry;

import static com.projecthero.mod.ironman.gantry.SuitFilm.mix;
import static com.projecthero.mod.ironman.gantry.SuitFilm.on;
import static com.projecthero.mod.ironman.gantry.SuitFilm.ss;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * v0.18.11 (user: "Use all the new iron man preview suitup animations in game please"): the Stark Gantry's suit-up, a port of the
 * approved preview film. The suit lies in solid pieces on trays in the pit; four arms take them up one after another and set them
 * on him, while the smaller plates close in between; boots first, faceplate last. {@link GantryTimeline.Plan#film} gives the moment
 * of the film (seconds) for a tick; taking a suit off runs the same film backwards.
 *
 * <p>All pure functions of the moment, in {@link SuitFilm}'s frame (pixels; {@link #B} of them to a block of the world).
 */
public final class GantryFilm {
	private GantryFilm() {
	}

	/** Model pixels to a block of the world (the game draws a player at 0.9375). */
	public static final float B = 16f / GantryTimeline.BODY;
	/** The film's first and last moment. */
	public static final float START = -0.75f, END = 16f;
	/** How much later everything after the faceplate comes when a glass dome goes on over it. */
	public static final float DOME_TIME = 1.7f;
	/** The trays stand this far under the floor (pixels). */
	public static final float TRAY = -0.5f * B;
	/** His arms held straight out for the plates (radians). */
	public static final float ARMS_OUT = (float) Math.toRadians(88);

	/** The arms, as {@link GantryTimeline} numbers them. */
	private static final int R = GantryTimeline.ARM_RIGHT, L = GantryTimeline.ARM_LEFT, BACK = GantryTimeline.ARM_BACK, FRONT = GantryTimeline.ARM_FRONT;

	/** A piece and its times. */
	public static final class Part extends SuitFilm.Piece {
		/** Home from {@code t1}; under way from {@code t0}. */
		public final float t0, t1;
		/** There from this moment (pieces that no arm brings). */
		float from;
		/** The arm that brings it (-1 = none), its place on the trays, which side it is held by and how far off it waits. */
		public int arm = -1;
		int slot;
		Vector3f grip;
		float far = 6f, lead = 0.3f;
		/** Where one that no arm brings comes from. */
		Vector3f way = new Vector3f();
		/** Goes along with this one (the other half of the back). */
		Part mate;
		boolean sledge;

		Part(String name, int part, float x0, float x1, float y0, float y1, float z0, float z1, float t0, float t1) {
			super(name, part, x0, x1, y0, y1, z0, z1);
			this.t0 = t0;
			this.t1 = t1;
			this.from = t0 - 0.5f;
		}

		Part by(int arm, int slot, float nx, float ny, float nz) {
			this.arm = arm;
			this.slot = slot;
			this.grip = new Vector3f(nx, ny, nz).normalize();
			return this;
		}

		Part way(float x, float y, float z) {
			way.set(x, y, z);
			return this;
		}

		/** The moment its arm closes on it. */
		public float taken() {
			return t0 - lead;
		}

		/** Waits {@code far} pixels off, and leaves its tray {@code lead} seconds before it is there. */
		private void high(float far, float lead) {
			this.far = far;
			this.lead = lead;
		}
	}

	/** Every piece; the dome only counts in a plan that has one. */
	public static final List<Part> PARTS = new ArrayList<>();
	private static final Part[][] BY_PART = new Part[10][];
	private static final Part[][] JOBS = new Part[GantryTimeline.ARMS][];

	static {
		for (int s = 1; s >= -1; s -= 2) {
			String k = s > 0 ? "R" : "L";
			float d = s > 0 ? 0f : 0.12f; // his left side a moment after the right
			int arm = s > 0 ? R : L, leg = s > 0 ? SuitFilm.R_LEG : SuitFilm.L_LEG, boot = s > 0 ? SuitFilm.R_BOOT : SuitFilm.L_BOOT;
			int sleeve = s > 0 ? SuitFilm.R_ARM : SuitFilm.L_ARM;
			float x0 = s * -0.1f, x1 = s * 3.9f, a0 = s * 4f, a1 = s * 8f, c1 = s * 4f;
			for (int z = -1; z <= 1; z += 2) {
				Part b = add(new Part((z < 0 ? "bootF" : "bootB") + k, boot, x0, x1, 0, 4, Math.min(0, 2 * z), Math.max(0, 2 * z), 1.5f, 2.35f + d));
				b.sledge = true;
				b.way(0, 0, 7 * z);
			}
			add(new Part("shinF" + k, leg, x0, x1, 4, 8, -2, 0, 2.75f + d, 3.35f + d)).by(arm, 0, s * 0.5f, 0, -1);
			add(new Part("shinB" + k, leg, x0, x1, 4, 8, 0, 2, 2.9f + d, 3.5f + d)).way(s * 7, -3, 6);
			add(new Part("thighF" + k, leg, x0, x1, 8, 12, -2, 0, 3.95f + d, 4.45f + d)).by(arm, 1, s * 0.6f, 0, -1);
			add(new Part("thighB" + k, leg, x0, x1, 8, 12, 0, 2, 4.05f + d, 4.6f + d)).way(s * 7, -2, 6);
			add(new Part("hand" + k, sleeve, a0, a1, 12, 14.5f, -2, 2, 5.1f + d, 5.7f + d)).by(arm, 2, 0, -1, 0).far = 7f;
			for (int i = 0; i < 3; i++) {
				Part f = add(new Part("fore" + i + k, sleeve, a0, a1, 14.5f + i * 1.2f, 14.5f + (i + 1) * 1.2f, -2, 2, 5.72f + i * 0.18f + d, 5.98f + i * 0.18f + d));
				f.way(0, -1.2f * (i + 1), 0).from = f.t0 - 0.05f;
			}
			add(new Part("upF" + k, sleeve, a0, a1, 18.1f, 22, -2, 0, 6.35f + d, 6.8f + d)).by(arm, 3, 0, 0, -1);
			add(new Part("upB" + k, sleeve, a0, a1, 18.1f, 22, 0, 2, 6.1f + d, 6.75f + d)).way(0, 3, 7);
			add(new Part("shoulder" + k, sleeve, a0, a1, 22, 24, -2, 2, 9.45f + d, 9.85f + d)).way(-s * 2.5f, 1.6f, 0).from = 9.2f;
			add(new Part("chest" + k, SuitFilm.BODY, 0, c1, 18, 24, -2, 0, 8.5f + d * 1.5f, 9.25f + d * 1.5f)).by(arm, 4, s * 0.45f, 0.1f, -1);
			Part back = add(new Part("back" + k, SuitFilm.BODY, 0, c1, 18, 24, 0, 2, 7.35f, 8.05f));
			if (s > 0) {
				back.by(BACK, 0, 0, 0, 1);
			} else {
				back.mate = find("backR");
			}
			for (int i = 0; i < 3; i++) {
				if (i > 0) {
					add(new Part("abs" + i + k, SuitFilm.BODY, 0, c1, 12 + i * 2, 14 + i * 2, -2, 0, 8.35f + i * 0.16f, 8.7f + i * 0.16f)).way(s * 5, -1, -3.5f);
				}
				add(new Part("low" + i + k, SuitFilm.BODY, 0, c1, 12 + i * 2, 14 + i * 2, 0, 2, 7.7f + i * 0.15f, 8.1f + i * 0.15f)).way(s * 4, -1, 5);
			}
			add(new Part("helm" + k, SuitFilm.HEAD, 0, c1, 24, 30.5f, -4, 1, 11.75f + d, 12.35f + d)).by(arm, 5, s, 0, 0).high(6f, 0.55f);
		}
		add(new Part("helmBack", SuitFilm.HEAD, -4, 4, 24, 32, 1, 4, 11.1f, 11.8f)).by(BACK, 1, 0, 0.3f, 1);
		add(new Part("helmTop", SuitFilm.HEAD, -4, 4, 30.5f, 32, -4, 1, 12.2f, 12.65f)).way(0, 3, 5);
		add(new Part("face", SuitFilm.FACE, -4, 4, 24, 32, -4.6f, -4, 13.05f, 13.55f)).by(BACK, 2, 0, 1, 0).high(7f, 0.75f);
		add(new Part("belt", SuitFilm.BODY, -4, 4, 12, 14, -2, 0, 8.15f, 8.75f)).by(FRONT, 0, 0, -0.15f, -1);
		add(new Part("dome", SuitFilm.DOME, -5, 5, 23.4f, 33, -5, 5, 14.5f, 15.05f)).by(BACK, 3, 0, 1, 0).high(9f, 0.6f);
		for (int i = 0; i < BY_PART.length; i++) {
			int part = i;
			BY_PART[i] = PARTS.stream().filter(p -> p.part == part).toArray(Part[]::new);
		}
		for (int i = 0; i < JOBS.length; i++) {
			int arm = i;
			JOBS[i] = PARTS.stream().filter(p -> p.arm == arm).sorted(Comparator.comparingDouble(p -> p.t0)).toArray(Part[]::new);
		}
	}

	private static Part add(Part p) {
		PARTS.add(p);
		return p;
	}

	public static Part find(String name) {
		for (Part p : PARTS) {
			if (p.name.equals(name)) {
				return p;
			}
		}
		throw new IllegalArgumentException(name);
	}

	/** Is {@code p} part of what {@code plan} puts on? */
	public static boolean in(Part p, GantryTimeline.Plan plan) {
		return plan.has(p.slot()) && (p.part != SuitFilm.DOME || plan.dome());
	}

	// ---------------- the floor, the lift, the trays, the arms' masts ----------------

	/** The closing of the gantry waits for the dome. */
	private static float late(float t, GantryTimeline.Plan plan) {
		return plan.dome() ? t - DOME_TIME : t;
	}

	/** The lift's height, 0..1. {@code held}: a swap, where it stays up between the two suits. */
	public static float lift(float t, GantryTimeline.Plan plan, boolean held) {
		return ss(-0.75f, 0.05f, held ? Math.max(t, SWAP) : t) * (1f - ss(15.3f, 16f, late(t, plan)));
	}

	/** Panel {@code i} of {@link GantryTimeline#RING}, 0 shut .. 1 standing at the edge of the pit. */
	public static float panel(int i, float t, GantryTimeline.Plan plan, boolean held) {
		return SuitFilm.clamp((((held ? Math.max(t, SWAP) : t) + 0.62f - 0.09f * i) / 0.72f)) * (1f - SuitFilm.clamp((late(t, plan) - 14.35f - 0.06f * (7 - i)) / 0.6f));
	}

	/** Every panel is still shut up to here, and is shut again from {@link #shut}. */
	public static final float OPENS = -0.62f;

	public static float shut(GantryTimeline.Plan plan) {
		return 15.38f + (plan.dome() ? DOME_TIME : 0f);
	}

	/** How far up the trays are, 0..1. */
	public static float trays(float t, GantryTimeline.Plan plan) {
		return ss(-0.1f, 0.7f, t) * (1f - ss(13.9f, 14.4f, late(t, plan)));
	}

	/** How far up each arm is out of the pit, 0..1. */
	public static float arm(int arm, float t, GantryTimeline.Plan plan) {
		float up = arm == FRONT ? ss(6.6f, 7.2f, t) : arm == BACK ? plan.has(GantryTimeline.CHEST) ? ss(5.9f, 6.7f, t) : ss(9.7f, 10.4f, t) : ss(1.9f, 2.6f, t);
		boolean any = false;
		for (Part p : JOBS[arm]) {
			any |= in(p, plan);
		}
		return any ? up * (1f - ss(13.95f, 14.6f, late(t, plan))) : 0f;
	}

	/** In a swap the first suit is on its trays and the floor still open from here back; the trays go down and the next suit comes up on them. */
	public static final float SWAP = 0.75f, HAND_OVER = -0.12f;

	/** Places on the trays {out to the side (or to the right), back}, pixels. */
	private static final float[][] SIDE_SLOTS = { { 14, -19 }, { 21, -19 }, { 21, -11 }, { 14, -11 }, { 21, 12 }, { 14, 16 } },
			BACK_SLOTS = { { -7, 17 }, { 7, 20 }, { -4, 22 }, { 9, 19 } }, FRONT_SLOTS = { { 0, -18 } };

	/** Where the middle of {@code p} is on its tray. */
	public static Vector3f tray(Part p, float t, GantryTimeline.Plan plan, float lift) {
		float[] q = (p.arm == BACK ? BACK_SLOTS : p.arm == FRONT ? FRONT_SLOTS : SIDE_SLOTS)[p.slot];
		float up = trays(t, plan);
		if (p.part == SuitFilm.DOME) { // only once the helmet's back has gone from in front of it
			up *= ss(12.4f, 13.1f, t);
			return new Vector3f(q[0], -lift * GantryTimeline.LIFT * B + TRAY + p.h.y + 0.2f - (1f - up) * 18f, q[1]);
		}
		return new Vector3f(p.arm == L ? -q[0] : q[0], -lift * GantryTimeline.LIFT * B + TRAY + p.h.y + 0.2f - (1f - up) * 7f, q[1]);
	}

	/** How far up the two boot sledges have come (0..1): beside his feet, then away again. */
	public static float sledge(float t) {
		return ss(1f, 1.6f, t) * (1f - ss(2.75f, 3.3f, t));
	}

	/** How far in the sledges' rams push the boots (0..1). */
	public static float ram(float t) {
		return ss(1.65f, 2.35f, t) * (1f - ss(2.5f, 2.8f, t));
	}

	/** The ring that runs up round his chest: 0 in the pit .. 1 at chest height. */
	public static float ring(float t) {
		return ss(6.9f, 7.65f, t) * (1f - ss(7.7f, 8.3f, t));
	}

	/** How far out his arms are held, 0..1. */
	public static float armsOut(float t, GantryTimeline.Plan plan) {
		return plan.has(GantryTimeline.CHEST) ? ss(4.35f, 5.05f, t) * (1f - ss(10.6f, 11.4f, t)) : 0f;
	}

	// ---------------- one moment ----------------

	/** Where an arm's jaws are: the point they hold, the way out of the piece there, how far open, and what they hold. */
	public record Tip(Vector3f at, Vector3f out, float open, Part hold) {
	}

	/** Where each arm waits, and which way its jaws hang there. */
	private static final Vector3f[] REST = { new Vector3f(17, 20, -8), new Vector3f(-17, 20, -8), new Vector3f(0, 34, 10), new Vector3f(10, 8, -13) };
	private static final Vector3f[] REST_OUT = { new Vector3f(0.8f, 0.5f, 0).normalize(), new Vector3f(-0.8f, 0.5f, 0).normalize(),
			new Vector3f(0, 0.4f, 1).normalize(), new Vector3f(0, -0.2f, -1).normalize() };

	/** The whole gantry at one moment. */
	public static final class Moment implements SuitFilm.Frame {
		public final GantryTimeline.Plan plan;
		public final float t;
		/** The lift's height, 0..1. */
		public final float lift;
		private final double round;
		private final Tip[] tips = new Tip[GantryTimeline.ARMS];
		private final Matrix3f[] limbs = new Matrix3f[10];

		/** {@code round}: how far round from straight ahead he holds his arms out, or {@link GantryTimeline#SIDEWAYS}. */
		public Moment(GantryTimeline.Plan plan, float t, boolean held, double round) {
			this.plan = plan;
			this.t = t;
			this.round = round;
			this.lift = GantryFilm.lift(t, plan, held);
		}

		/** How far in front of him his arms are held (his own view only), 0..1. */
		float inFront() {
			return round == GantryTimeline.SIDEWAYS ? 0f : armsOut(t, plan);
		}

		private Matrix3f limb(int part, float at) {
			if (at != t) {
				return SuitFilm.limb(part, GantryTimeline.key(at, plan, round));
			}
			if (limbs[part] == null) {
				limbs[part] = SuitFilm.limb(part, GantryTimeline.key(t, plan, round));
			}
			return limbs[part];
		}

		@Override
		public SuitFilm.Piece[] pieces(int part) {
			Part[] l = BY_PART[part];
			return l.length == 0 || !in(l[0], plan) ? null : l;
		}

		@Override
		public void place(SuitFilm.Piece piece, SuitFilm.Place out) {
			Part p = (Part) piece, lead = p.mate != null ? p.mate : p;
			if (t >= p.t1) {
				out.home();
				return;
			}
			if (lead.arm >= 0) {
				Vector3f beside = new Vector3f(p.c).sub(lead.c);
				if (t < lead.taken()) {
					out.loose(p, tray(lead, t, plan, lift).add(beside), limb(p.part, lead.taken()));
				} else {
					Tip q = tip(lead.arm);
					Grip g = grip(lead, t);
					out.moved(new Vector3f(q.at).add(g.back).add(beside).sub(on(p.part, p.c, limb(p.part, t))));
				}
				return;
			}
			if (p.sledge) {
				float z = Math.signum(p.way.z);
				float low = -lift * GantryTimeline.LIFT * B + TRAY + 2.4f - 8f * (1f - trays(t, plan));
				Vector3f at = new Vector3f(p.c).add(0, 0, z * (13.5f - 13.5f * ss(1.65f, p.t1, t)));
				at.y = mix(low, p.c.y, ss(1f, 1.6f, t));
				if (t < 1.6f) { // on its sledge, not on his foot
					out.loose(p, at, new Matrix3f());
				} else {
					out.moved(at.sub(p.c));
				}
				return;
			}
			if (t < p.from) {
				out.gone();
				return;
			}
			float k = 1f - 0.82f * ss(p.from, p.t1 - 0.12f, t) - 0.18f * ss(p.t1 - 0.16f, p.t1, t);
			out.away().m.translation(p.way.x * k / 16f, p.way.y * k / 16f, p.way.z * k / 16f);
		}

		/** The point an arm holds {@code p} by, the way out there, and from that point back to the piece's middle. */
		private record Grip(Vector3f at, Vector3f out, Vector3f back) {
		}

		private Grip grip(Part p, float at) {
			Vector3f d = p.grip;
			if (p.name.startsWith("chest") && inFront() > 0f) { // between his held-out arms: from over them
				d = new Vector3f(d).lerp(new Vector3f(0, 0.75f, -1), inFront()).normalize();
			}
			float e = Math.abs(d.x) * p.h.x + Math.abs(d.y) * p.h.y + Math.abs(d.z) * p.h.z + 0.4f;
			Matrix3f turn = limb(p.part, at);
			Vector3f q = on(p.part, new Vector3f(d).mul(e).add(p.c), turn);
			return new Grip(q, turn.transform(new Vector3f(d)), on(p.part, p.c, turn).sub(q));
		}

		public Tip tip(int arm) {
			if (tips[arm] == null) {
				tips[arm] = find(arm);
			}
			return tips[arm];
		}

		private Tip find(int arm) {
			Part last = null, now = null;
			for (Part p : JOBS[arm]) {
				if (!in(p, plan)) {
					continue;
				}
				if (t <= p.t1 + 0.1f) {
					now = p;
					break;
				}
				last = p;
			}
			Vector3f rest = REST[arm], restOut = REST_OUT[arm];
			Vector3f fromAt = rest, fromOut = restOut;
			float since = -9f, open = 1f;
			if (last != null) {
				Grip g = grip(last, t);
				fromAt = g.at;
				fromOut = g.out;
				since = last.t1 + 0.1f;
				open = ss(since, since + 0.15f, t);
			}
			if (now == null) {
				float u = last == null ? 1f : ss(since, last.t1 + 0.9f, t);
				return new Tip(new Vector3f(fromAt).lerp(rest, u), GantryFilm.dir(fromOut, restOut, u), open, null);
			}
			float taken = now.taken();
			Grip at = grip(now, taken);
			Vector3f pick = tray(now, t, plan, lift).sub(at.back);
			if (t >= taken) {
				Grip g = grip(now, t);
				float half = mix(now.t0, now.t1, 0.5f), u = ss(taken, half, t), w = ss(half - 0.05f, now.t1, t);
				Vector3f off = new Vector3f(g.out).mul(now.far).add(g.at);
				pick.lerp(off, u);
				if (arm == BACK && now.grip.y > 0.9f) { // up behind his head and over it, not through it
					pick.z += (float) Math.sin(u * Math.PI) * 7f;
				}
				if (now.part == SuitFilm.HEAD && arm != BACK) { // wide round its own shoulder: the elbow stays where it is
					pick.z += (float) Math.sin(u * Math.PI) * 9f;
				}
				if (now.grip.x * now.grip.x < 0.9f) { // round the outside of his arms, held out in front of him
					pick.x += (arm == R ? 9f : arm == L ? -9f : 0f) * inFront() * (float) Math.sin(u * Math.PI);
				}
				return new Tip(pick.lerp(g.at, w), GantryFilm.dir(at.out, g.out, u), 0f, now);
			}
			open *= 1f - ss(taken - 0.12f, taken, t);
			if (taken - since > 1.1f) {
				float a = ss(since, since + 0.6f, t), b = ss(taken - 0.55f, taken - 0.04f, t);
				return new Tip(new Vector3f(fromAt).lerp(rest, a).lerp(pick, b), GantryFilm.dir(GantryFilm.dir(fromOut, restOut, a), at.out, b), open, null);
			}
			float a = ss(since, taken - 0.02f, t);
			Vector3f way = new Vector3f(fromAt).lerp(pick, a).add(0, (float) Math.sin(a * Math.PI) * 2f, 0);
			if (arm == BACK && fromOut.y > 0.9f) { // back from over his head before it goes down
				way.y = mix(fromAt.y, pick.y, a * a) + 2f;
				way.z = mix(fromAt.z, pick.z, 1f - (1f - a) * (1f - a));
			}
			return new Tip(way, GantryFilm.dir(fromOut, at.out, a), open, null);
		}
	}

	private static Vector3f dir(Vector3f a, Vector3f b, float k) {
		Vector3f v = new Vector3f(a).lerp(b, k);
		return v.lengthSquared() < 1.0e-6f ? new Vector3f(b) : v.normalize();
	}

	/** The jobs of an arm, in order. */
	static Part[] jobs(int arm) {
		return JOBS[arm];
	}
}
