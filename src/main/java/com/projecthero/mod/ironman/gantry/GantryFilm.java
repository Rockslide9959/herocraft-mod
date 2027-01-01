package com.projecthero.mod.ironman.gantry;

import static com.projecthero.mod.ironman.gantry.SuitFilm.mix;
import static com.projecthero.mod.ironman.gantry.SuitFilm.on;
import static com.projecthero.mod.ironman.gantry.SuitFilm.ss;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.12 (user: "the armour building further onto the player", "i dont like that it flaps onto the player"; picked "Sliding" from the
 * preview films): the Stark Gantry's suit-up. Four arms bring a few solid pieces up from their trays in the pit, and the rest of the
 * armour runs down out of those: rows of plates stacked under a piece slide along the limb one after another, each locking in its
 * place ({@link Part#run}). Nothing turns on a hinge. The order (user): boots, the silver inner frame on his legs, his body and his
 * arms ({@link Part#frame}), the hips and down both legs, the chest and down to the hips, the gauntlets, the shoulders and down the arms, the
 * back, and the helmet last. An arm comes up for its first piece and goes back into the floor when it has set its last ({@link #arm}); the
 * heels of the boots are pushed on by a sledge. The helmet, its faceplate and the dome go on as they always did (user: "keep the
 * current helmet suitup"): two half shells from the sides, then the faceplate over the top ({@link #headTick}).
 * {@link GantryTimeline.Plan#film} gives the moment of the film (seconds) for a tick; taking a suit off runs the same film backwards.
 *
 * <p>All pure functions of the moment, in {@link SuitFilm}'s frame (pixels; {@link #B} of them to a block of the world).
 */
public final class GantryFilm {
	private GantryFilm() {
	}

	/** Model pixels to a block of the world (the game draws a player at 0.9375). */
	public static final float B = 16f / GantryTimeline.BODY;
	/** The film's first and last moment. */
	public static final float START = -0.75f, END = GantryTimeline.FACE_SHUT + 2.1f;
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
		/** Home from {@code t1}; under way from {@code t0} (one that hangs on another: it closes in that time). */
		public final float t0, t1;
		/** The arm that brings it (-1 = none, or it hangs on one that an arm brings), its place on the trays, which side it is held by and how far off it waits. */
		public int arm = -1;
		int slot;
		Vector3f grip;
		float far = 6f;
		/** How far to the side of its middle it is held (a piece that covers both legs). */
		float beside;
		/** The arm closes on it this long before {@link #t0}. */
		private static final float LEAD = 0.3f;
		/** Hangs on this piece, and with it on the one the arm holds. */
		Part on;
		/** How far off it slides, run together with what it hangs on. */
		private final Vector3f slide = new Vector3f();
		/** A plate that is stacked under the one above it and runs down along the limb to its place, this far (pixels; 0 = not one of those). */
		public float run;
		/** One of several that lock together, and not the one that is heard. */
		public boolean quiet;
		/** Everything that hangs on it is home from here; the arm holds it until then. */
		private float shut;
		/** Pushed onto his foot by a sledge instead. */
		public boolean sledge;
		/** A piece of the inner frame: not part of the armour itself, but drawn under it until the plates have closed over it. */
		public boolean frame;
		/** How deep in the bands of a sleeve that is run together it sits (0 = the band the arm holds). */
		private int nest;
		/** A frame piece's own strips {from, to (up), the first plate over it home, the last one}. */
		private float[][] strips;
		/** The helmet's own old paths (its parts are drawn in plates, not in solid pieces). */
		private float[][] up, off;
		private float upFrom, upTo, offFrom, offTo;

		Part(String name, int part, float x0, float x1, float y0, float y1, float z0, float z1, float t0, float t1) {
			super(name, part, x0, x1, y0, y1, z0, z1);
			this.t0 = t0;
			this.t1 = t1;
			this.shut = t1;
		}

		Part by(int arm, int slot, float nx, float ny, float nz) {
			this.arm = arm;
			this.slot = slot;
			this.grip = new Vector3f(nx, ny, nz).normalize();
			return this;
		}

		/** Held this far to the side of its middle. */
		Part beside(float x) {
			beside = x;
			return this;
		}

		/** Hangs on {@code p}. */
		Part on(Part p) {
			on = p;
			p.root().shut = Math.max(p.root().shut, t1);
			return this;
		}

		Part slid(float x, float y, float z) {
			slide.set(x, y, z);
			return this;
		}

		private Part root() {
			return on == null ? this : on.root();
		}

		/** The piece an arm holds it by: itself, if it hangs on nothing, or on a piece this suit hasn't got. */
		public Part lead(GantryTimeline.Plan plan) {
			return on == null || !in(on, plan) ? this : on.lead(plan);
		}

		/** Old paths: the arm has hold of it over these moments of the film, putting on and taking off. */
		private Part paths(float[][] up, float upFrom, float upTo, float[][] off, float offFrom, float offTo) {
			this.up = up;
			this.off = off;
			this.upFrom = upFrom;
			this.upTo = upTo;
			this.offFrom = offFrom;
			this.offTo = offTo;
			return this;
		}

		/** The moment its arm closes on it on the trays. */
		public float taken(boolean putOn) {
			return up == null ? t0 - LEAD : putOn ? upFrom : offFrom;
		}

		/** The moment the arm lets go of it, on him (taking off: closes on it there). */
		public float free(boolean putOn) {
			return up == null ? shut + 0.08f : putOn ? upTo : offTo;
		}

		/** How far out of its place it is on what it hangs on: home on its tray, run together under way, home again on him. */
		private float open(float t) {
			float from = root().t0 - LEAD;
			return ss(from + 0.05f, from + 0.5f, t) * (1f - ss(t0, t1, t));
		}

		/** A plate that runs down: how far it still has to go (pixels). */
		private float left(float t) {
			return run * (1f - ss(t0, t1, t));
		}

		/** The strips of a piece of the frame: {from, to (pixels up), the moment the first plate over it is home, the last one}. */
		public float[][] strips() {
			return strips;
		}

		/** How far a band of a run-together sleeve stands inside the next one, in bands. */
		public float nested(float t) {
			return nest * open(t);
		}

		/** Its place on what it hangs on (blocks, the limb's rest space). */
		private Matrix4f hang(float t, Matrix4f m) {
			if (on != null) {
				on.hang(t, m);
				float k = open(t);
				if (k > 0f) {
					m.translate(slide.x * k / 16f, slide.y * k / 16f, slide.z * k / 16f);
				}
			}
			return m;
		}
	}

	/** The suit is on: the trays go down from here, the panels shut from {@link #SHUTS}. */
	public static final float PACK = GantryTimeline.FACE_SHUT + 0.2f, SHUTS = PACK + 0.4f;
	/** The boots' sledges push from here; the reactor lights up here; the front of the trousers', the sleeves' and the jacket's outer layer is off. */
	public static final float BOOTS = 1.35f, REACTOR = GantryTimeline.FACE_SHUT + 0.3f, PANTS_OFF = 4.75f, SLEEVES_OFF = 7.35f, JACKET_OFF = 4.75f;
	/** The leg plates and the boots are all home. */
	public static final float LEGS_ON = 6.25f, BOOTS_ON = 2.1f;
	/** How long one row of plates takes to run down to its place; the next one sets off as it locks. */
	static final float ROW = 0.27f;

	// ---------------- the helmet, as it always went on ----------------

	/** Where the helmet's part of the film starts; the faceplate is shut at {@link GantryTimeline#FACE_SHUT}, the dome home at {@link #DOME_HOME}. */
	public static final float HEAD_FROM = 10.35f, DOME_FROM = HEAD_FROM + 2.1f, DOME_HOME = DOME_FROM + 1.25f;
	/** Ticks from there. On: the halves are gripped, meet round his head; the faceplate is gripped, swings, is shut. */
	private static final int HELM_GRIP = 18, HELM_FIT = 32, FACE_GRIP = 9, FACE_SWING = 36, FACE_SHUT = 41, DOME_GRIP = 11, DOME_FIT = 25;
	/** Off, from the start: the plate is up, gripped, on its tray; the halves gripped, on theirs; the dome. */
	public static final int OFF_FACE_UP = 5, OFF_FACE_GRIP = 11, OFF_FACE_PAD = 28, OFF_HELM_GRIP = 9, OFF_HELM_PAD = 24, OFF_DOME_GRIP = 5, OFF_DOME_PAD = 19;

	/** Ticks into the helmet going on, or coming off (that part of the film runs at a tick a tick both ways). */
	public static float headTick(float t, boolean up) {
		return (up ? t - HEAD_FROM : GantryTimeline.FACE_SHUT - t) / GantryTimeline.ON_PACE;
	}

	private static float domeTick(float t, boolean up) {
		return (up ? t - DOME_FROM : DOME_HOME - t) / GantryTimeline.ON_PACE;
	}

	private static float off(int tick, float home) {
		return home - tick * GantryTimeline.ON_PACE;
	}

	/** How far the faceplate is down on its hinge at the brow, 0..1. */
	public static float face(float t, boolean up) {
		float a = headTick(t, up);
		return up ? Math.max(1f - GantryTimeline.smooth((a - FACE_GRIP - 5) / 7f), SuitFilm.clamp((a - FACE_SWING) / (FACE_SHUT - FACE_SWING)))
				: Math.max(1f - SuitFilm.clamp(a / OFF_FACE_UP), GantryTimeline.smooth((a - 18) / 7f));
	}

	/** The faceplate over his eyes, 0..1. */
	public static float visor(float t, boolean up) {
		float a = headTick(t, up);
		return up ? SuitFilm.clamp((a - FACE_SWING) / (FACE_SHUT - FACE_SWING)) : 1f - SuitFilm.clamp(a / OFF_FACE_UP);
	}

	/** How far the crown and the back of the two half shells stand open, 0..1. */
	public static float shells(float t, boolean up) {
		float a = headTick(t, up);
		return up ? 1f - GantryTimeline.smooth((a - HELM_FIT + 3) / 5f) : GantryTimeline.smooth((a - OFF_HELM_GRIP) / 4f);
	}

	/** Have the half shells met round his head? */
	public static boolean met(float t, boolean up) {
		float a = headTick(t, up);
		return up ? a >= HELM_FIT : a <= OFF_HELM_GRIP + 1;
	}

	/** How far the helmet's sides are in at his eyes, 0..1. */
	public static float sides(float t, boolean up) {
		float a = headTick(t, up);
		return up ? GantryTimeline.smooth((a - HELM_FIT + 5) / 6f) : 1f - GantryTimeline.smooth((a - OFF_HELM_GRIP - 1) / 5f);
	}

	/** Along the keys {tick, outward, up, back}; the one without a place is the tray. */
	private static Vector3f along(float[][] k, float a, float[] tray) {
		int n = k.length, i = 0;
		while (i < n - 2 && a >= k[i + 1][0]) {
			i++;
		}
		float h = k[i + 1][0] - k[i][0], u = SuitFilm.clamp((a - k[i][0]) / h), u2 = u * u, u3 = u2 * u;
		Vector3f out = new Vector3f();
		for (int x = 0; x < 3; x++) {
			out.setComponent(x, (2 * u3 - 3 * u2 + 1) * key(k, i, x, tray) + (u3 - 2 * u2 + u) * h * slope(k, i, x, tray) + (3 * u2 - 2 * u3) * key(k, i + 1, x, tray)
					+ (u3 - u2) * h * slope(k, i + 1, x, tray));
		}
		return out;
	}

	private static float key(float[][] k, int i, int x, float[] tray) {
		return k[i].length == 1 ? tray[x] : k[i][x + 1];
	}

	private static float slope(float[][] k, int i, int x, float[] tray) {
		if (i == 0 || i == k.length - 1) {
			return 0f;
		}
		float at = key(k, i, x, tray), a = (at - key(k, i - 1, x, tray)) / (k[i][0] - k[i - 1][0]), b = (key(k, i + 1, x, tray) - at) / (k[i + 1][0] - k[i][0]);
		return a * b <= 0f ? 0f : 2f * a * b / (a + b);
	}

	/** Every piece; the dome only counts in a plan that has one. */
	public static final List<Part> PARTS = new ArrayList<>();
	/** The inner frame's pieces (in {@link #PARTS} too). */
	public static final List<Part> FRAME = new ArrayList<>();
	private static final Part[][] BY_PART = new Part[10][];
	private static final Part[][] JOBS = new Part[GantryTimeline.ARMS][];

	static {
		for (int s = 1; s >= -1; s -= 2) {
			String k = s > 0 ? "R" : "L";
			float d = s > 0 ? 0f : 0.12f; // his left side a moment after the right
			int arm = s > 0 ? R : L, leg = s > 0 ? SuitFilm.R_LEG : SuitFilm.L_LEG, boot = s > 0 ? SuitFilm.R_BOOT : SuitFilm.L_BOOT;
			int sleeve = s > 0 ? SuitFilm.R_ARM : SuitFilm.L_ARM;
			float x0 = s * -0.1f, x1 = s * 3.9f, a0 = s * 4f, a1 = s * 8f, c1 = s * 4f;
			// 1 the boots: the fronts by the side arms, the heels pushed on from behind
			add(new Part("bootF" + k, boot, x0, x1, 0, 4, -2, 0, 1.3f + d, 1.92f + d)).by(arm, 2, s * 0.5f, 0, -1);
			add(new Part("bootB" + k, boot, x0, x1, 0, 4, 0, 2, BOOTS, BOOTS + 0.6f + d)).sledge = true;
			// 2 the inner frame: both legs, then his body, a front and a back half closing on each other
			for (int z = -1; z <= 1; z += 2) {
				String half = z < 0 ? "F" : "B";
				int by = z < 0 ? FRONT : BACK;
				float z0 = Math.min(0, 2 * z), z1 = Math.max(0, 2 * z);
				Part bones = frame(new Part("frameLeg" + half + k, leg, x0, x1, 4, 12, z0, z1, 1.85f, 2.45f));
				// 3 the hips, out of which the plates run down both legs to the boots
				Part hips = add(new Part("hips" + half + k, leg, x0, x1, 10, 12, z0, z1, 4.5f, 5.1f));
				if (s > 0) {
					bones.by(by, z < 0 ? 0 : 4, 0, 0, z).beside(-1.9f);
					hips.by(by, 2, 0, 0, z).beside(-1.9f);
					frame(new Part("frameBody" + half, SuitFilm.BODY, -4, 4, 12, 24, z0, z1, 3.2f, 3.8f)).by(by, z < 0 ? 1 : 3, 0, 0, z);
					// (held by the hips of the trousers, or by itself when the suit has none)
					add(new Part("belt" + half, SuitFilm.BODY, -4, 4, 12, 14, z0, z1, 4.5f, 5.1f)).by(by, 2, 0, 0, z).on(hips);
				} else {
					bones.on(find("frameLeg" + half + "R"));
					hips.on(find("hips" + half + "R"));
				}
				down(hips, leg, x0, x1, z0, z1, 10, s > 0 && z < 0, 1, 2, 1, 2);
			}
			// ... and his arms: four bands run together, slid on over the hand, then drawn out up to the shoulder
			Part bones = null;
			for (int i = 0; i < 4; i++) {
				Part band = frame(new Part("frameArm" + i + k, sleeve, a0, a1, 12 + i * 3, 15 + i * 3, -2, 2, (i == 0 ? 3.5f : 3.88f + i * 0.05f) + d, (i == 0 ? 4.12f : 4.27f + i * 0.05f) + d));
				band.nest = i;
				bones = i == 0 ? band.by(arm, 7, 0, -1, 0) : band.on(bones).slid(0, -2.6f, 0);
			}
			bones.root().far = 14f;
			// 4 the chest, one half by each side arm, and down to the hips
			Part chest = add(new Part("chest" + k, SuitFilm.BODY, 0, c1, 18, 24, -2, 0, 5.6f, 6.26f)).by(arm, 4, s * 0.45f, 0.1f, -1);
			down(chest, SuitFilm.BODY, 0, c1, -2, 0, 18, s > 0, 1, 1, 2);
			// 5 the gauntlet, slid on over the hand
			add(new Part("hand" + k, sleeve, a0, a1, 12, 16, -2, 2, 7.15f + d, 7.73f + d)).by(arm, 3, 0, -1, 0).far = 8f;
			// 6 the shoulder, from the outside (the strip on the inside of his arm runs down after it), and down to the gauntlet
			float in = s * 4.3f;
			Part cap = add(new Part("shoulder" + k, sleeve, in, a1, 21, 24, -2, 2, 8.5f + d, 9.12f + d)).by(arm, 6, s, 0, 0);
			down(cap, sleeve, a0, a1, -2, 2, 21, true, 1, 2, 2);
			Part pit = add(new Part("pit" + k, sleeve, a0, in, 21, 24, -2, 2, 9.12f + d, 9.35f + d));
			pit.run = 3f;
			pit.quiet = true;
			add(new Part("helm" + k, SuitFilm.HEAD, 0, c1, 24, 32, -4, 4, HEAD_FROM + 0.9f, HEAD_FROM + 1.6f)).by(arm, 5, s, 0, 0)
					.paths(new float[][] { { HELM_GRIP + 1 }, { 26, 0.74f, -0.05f, 0.3f }, { 30, 0.34f, 0.01f, 0f }, { HELM_FIT, 0f, 0f, 0f } }, HEAD_FROM + 0.05f * HELM_GRIP,
							HEAD_FROM + 0.05f * 38, new float[][] { { OFF_HELM_GRIP + 1, 0f, 0f, 0f }, { 13, 0.34f, 0.01f, 0f }, { 17, 0.74f, -0.05f, 0.3f }, { OFF_HELM_PAD } },
							off(OFF_HELM_PAD, GantryTimeline.FACE_SHUT), off(OFF_HELM_GRIP - 1, GantryTimeline.FACE_SHUT));
		}
		// 7 the back, and down to the hips
		Part back = add(new Part("back", SuitFilm.BODY, -4, 4, 18, 24, 0, 2, 8.7f, 9.36f)).by(BACK, 0, 0, 0, 1);
		down(back, SuitFilm.BODY, -4, 4, 0, 2, 18, true, 1, 1, 2);
		add(new Part("face", SuitFilm.FACE, -4, 4, 24, 32, -4.6f, -4, HEAD_FROM + 0.45f, GantryTimeline.FACE_SHUT)).by(BACK, 1, 0, 1, 0.25f)
				.paths(new float[][] { { FACE_GRIP + 1 }, { 21, -0.64f, -0.7f, 1.02f }, { 28, 0f, 0.42f, -0.02f }, { FACE_SWING, 0f, 0f, 0f } }, HEAD_FROM + 0.05f * FACE_GRIP,
						GantryTimeline.FACE_SHUT + 0.05f, new float[][] { { OFF_FACE_GRIP + 1, 0f, 0f, 0f }, { 15, 0f, 0.42f, -0.02f }, { 21, -0.64f, -0.7f, 1.02f }, { OFF_FACE_PAD } },
						off(OFF_FACE_PAD, GantryTimeline.FACE_SHUT), off(OFF_FACE_GRIP - 1, GantryTimeline.FACE_SHUT));
		add(new Part("dome", SuitFilm.DOME, -5, 5, 23.4f, 33, -5, 5, DOME_FROM + 0.55f, DOME_HOME)).by(BACK, 2, 0, 1, 0)
				.paths(new float[][] { { DOME_GRIP + 1 }, { 18, 0.75f, -1f, 0.95f }, { 23, 0f, 0.5f, 0f }, { DOME_FIT, 0f, 0f, 0f } }, DOME_FROM + 0.05f * DOME_GRIP, DOME_HOME + 0.05f,
						new float[][] { { OFF_DOME_GRIP + 1, 0f, 0f, 0f }, { 9, 0f, 0.5f, 0f }, { 14, 0.75f, -1f, 0.95f }, { OFF_DOME_PAD } },
						off(OFF_DOME_PAD, DOME_HOME), off(OFF_DOME_GRIP - 1, DOME_HOME));
		for (Part p : FRAME) {
			p.strips = strips(p);
		}
		for (int i = 0; i < BY_PART.length; i++) {
			int part = i;
			BY_PART[i] = PARTS.stream().filter(p -> p.part == part && !p.frame).toArray(Part[]::new);
		}
		for (int i = 0; i < JOBS.length; i++) {
			int arm = i;
			JOBS[i] = PARTS.stream().filter(p -> p.arm == arm).sorted(Comparator.comparingDouble(p -> p.t0)).toArray(Part[]::new);
		}
	}

	/** Rows of plates stacked under {@code from}'s lower edge: once that is home they run down along the limb, each staying behind in its place as the rest goes on. {@code z0}, {@code z1}: which half of him. */
	private static void down(Part from, int part, float x0, float x1, float z0, float z1, float at, boolean heard, float... rows) {
		float t = from.t1 + 0.04f;
		for (int i = 0; i < rows.length; i++, t += ROW) {
			Part p = add(new Part(from.name + "Down" + i, part, x0, x1, at - rows[i], at, z0, z1, t, t + ROW));
			p.run = rows[i];
			p.quiet = !heard;
			at -= rows[i];
		}
	}

	private static Part frame(Part p) {
		p.frame = true;
		FRAME.add(p);
		return add(p);
	}

	/** Where the plates over a piece of the frame part it, and when each strip of it is out of sight. */
	private static float[][] strips(Part f) {
		TreeSet<Float> cuts = new TreeSet<>(List.of(f.lo[1], f.hi[1]));
		List<Part> over = PARTS.stream().filter(p -> !p.frame && p.part == f.part && p.hi[1] > f.lo[1] && p.lo[1] < f.hi[1] && p.hi[2] > f.lo[2] && p.lo[2] < f.hi[2]).toList();
		for (Part p : over) {
			cuts.add(Math.max(p.lo[1], f.lo[1]));
			cuts.add(Math.min(p.hi[1], f.hi[1]));
		}
		Float[] y = cuts.toArray(Float[]::new);
		float[][] out = new float[y.length - 1][];
		for (int i = 0; i < out.length; i++) {
			float mid = (y[i] + y[i + 1]) / 2, first = 99f, last = 0f;
			for (Part p : over) {
				if (p.lo[1] < mid && p.hi[1] > mid) {
					first = Math.min(first, p.run > 0f ? p.t0 : p.t1); // (a plate that runs down covers it on its way)
					last = Math.max(last, p.t1);
				}
			}
			out[i] = new float[] { y[i], y[i + 1], first, last };
		}
		return out;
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
		return ss(-0.75f, 0.05f, held ? Math.max(t, SWAP) : t) * (1f - ss(PACK + 1.2f, PACK + 1.9f, late(t, plan)));
	}

	/** Panel {@code i} of {@link GantryTimeline#RING}, 0 shut .. 1 standing at the edge of the pit. */
	public static float panel(int i, float t, GantryTimeline.Plan plan, boolean held) {
		return SuitFilm.clamp((((held ? Math.max(t, SWAP) : t) + 0.62f - 0.09f * i) / 0.72f)) * (1f - SuitFilm.clamp((late(t, plan) - SHUTS - 0.06f * (7 - i)) / 0.6f));
	}

	/** Every panel is still shut up to here, and is shut again from {@link #shut}. */
	public static final float OPENS = -0.62f;

	public static float shut(GantryTimeline.Plan plan) {
		return SHUTS + 1.03f + (plan.dome() ? DOME_TIME : 0f);
	}

	/** How far up the trays are, 0..1. */
	public static float trays(float t, GantryTimeline.Plan plan) {
		return ss(-0.1f, 0.7f, t) * (1f - ss(PACK, PACK + 0.5f, late(t, plan)));
	}

	/** How long an arm takes to come up or go down, and how long it may be without a piece before it goes down in between. */
	static final float RISE = 0.65f, GAP = 2.2f;

	/** How far up each arm is out of the pit, 0..1: up as it reaches for its first piece, down again the moment it has let go of the last. */
	public static float arm(int arm, float t, GantryTimeline.Plan plan) {
		float up = 0f;
		for (float[] s : shifts(arm, plan)) {
			up = Math.max(up, ss(s[0], s[0] + RISE, t) * (1f - ss(s[1], s[1] + RISE, t)));
		}
		return up;
	}

	/** When an arm is wanted: {it starts to come up, it starts to go down} each time. */
	public static List<float[]> shifts(int arm, GantryTimeline.Plan plan) {
		List<float[]> out = new ArrayList<>(2);
		float[] now = null;
		for (Part p : JOBS[arm]) {
			if (!in(p, plan) || p.lead(plan) != p) {
				continue;
			}
			float taken = p.taken(plan.up()), free = p.free(plan.up()) + 0.1f;
			if (now == null || taken - now[1] + 0.1f > GAP) {
				out.add(now = new float[] { taken - RISE - 0.35f, free });
			} else {
				now[1] = free;
			}
		}
		return out;
	}

	/** In a swap the first suit is on its trays and the floor still open from here back; the trays go down and the next suit comes up on them. */
	public static final float SWAP = 0.75f, HAND_OVER = -0.12f;

	/** Places on the trays {out to the side (or to the right), back}, pixels. */
	private static final float[][] SIDE_SLOTS = { null, null, { 14, -11 }, { 21, -11 }, { 20.5f, -22 }, { 16.7f, 9.9f }, { 21, -17 }, { 17, -5.5f } },
			BACK_SLOTS = { { -9.7f, 18.8f }, { -9.9f, 14.3f }, { 9.6f, 17.9f }, { -9.7f, 23.2f }, { 9.6f, 22.3f } }, FRONT_SLOTS = { { 0, -18 }, { -10, -17.7f }, { 0, -22.7f } };

	/** How far up the sledge behind his heels has come (0..1): beside his feet, then away again. */
	public static float sledge(float t) {
		return ss(BOOTS - 0.55f, BOOTS, t) * (1f - ss(BOOTS + 0.75f, BOOTS + 1.3f, t));
	}

	/** How far in the sledge's rams push the boots (0..1). */
	public static float ram(float t) {
		return ss(BOOTS, BOOTS + 0.6f, t) * (1f - ss(BOOTS + 0.7f, BOOTS + 0.95f, t));
	}

	/** How far out his arms are held, 0..1. */
	public static float armsOut(float t, GantryTimeline.Plan plan) {
		return plan.has(GantryTimeline.CHEST) ? ss(2.5f, 3.15f, t) * (1f - ss(10.2f, 10.85f, t)) : 0f;
	}

	/** How far his held-out arms are let down for the shoulder pieces, 0..1 of the way. */
	static float lowered(float t) {
		return 0.31f * ss(7.9f, 8.4f, t);
	}

	/** Held out, his arms would turn into his chest: how far their shoulders move out for it (pixels). */
	public static float shoulders(float t, GantryTimeline.Plan plan, double round) {
		if (round < GantryTimeline.SIDEWAYS) {
			return 0f;
		}
		float a = armsOut(t, plan) * (1f - lowered(t)) * ARMS_OUT;
		return Math.max(0f, (float) (Math.cos(a) + 2 * Math.sin(a)) - 1f);
	}

	// ---------------- one moment ----------------

	/** Where an arm's jaws are: the point they hold, the way out of the piece there, how far open, and what they hold. */
	public record Tip(Vector3f at, Vector3f out, float open, Part hold) {
	}

	/** Where each arm waits, and which way its jaws hang there. */
	private static final Vector3f[] REST = { new Vector3f(17, 20, -8), new Vector3f(-17, 20, -8), new Vector3f(-9, 20, 20), new Vector3f(10, 8, -13) };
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

		/** Where the point {@code q} of {@code part} is on him, the limb turned by {@code turn} at moment {@code at}. */
		private Vector3f body(int part, Vector3f q, Matrix3f turn, float at) {
			Vector3f v = on(part, q, turn);
			return part == SuitFilm.R_ARM ? v.add(shoulders(at, plan, round), 0, 0) : part == SuitFilm.L_ARM ? v.sub(shoulders(at, plan, round), 0, 0) : v;
		}

		@Override
		public SuitFilm.Piece[] pieces(int part) {
			Part[] l = BY_PART[part];
			// (the helmet goes on in plates, the old way)
			return l.length == 0 || l[0].up != null || !in(l[0], plan) ? null : l;
		}

		@Override
		public void place(SuitFilm.Piece piece, SuitFilm.Place out) {
			Part p = (Part) piece, lead = p.lead(plan);
			boolean on = plan.up();
			if (p.up == null ? t >= p.t1 - 1.0e-3f : t >= (on ? p.t1 : p.free(false) - 0.05f) - 1.0e-3f) {
				out.home();
				return;
			}
			if (p.run > 0f) { // still wholly under the plate above it, or on its way out from there
				if (t <= p.t0) {
					out.gone();
				} else {
					float left = p.left(t);
					out.away();
					out.m.translate(0, left / 16f, 0);
					out.top = p.hi[1] - left;
				}
				return;
			}
			if (p.sledge) {
				float z = Math.signum(p.c.z);
				float low = -lift * GantryTimeline.LIFT * B + TRAY + 2.4f - 8f * (1f - trays(t, plan));
				Vector3f at = new Vector3f(p.c).add(0, 0, z * (13.5f - 13.5f * ss(BOOTS, p.t1, t)));
				at.y = mix(low, p.c.y, ss(BOOTS - 0.55f, BOOTS, t));
				if (t < BOOTS) { // on its sledge, not on his foot
					out.loose(p, at, new Matrix3f());
				} else {
					out.moved(at.sub(p.c));
				}
				return;
			}
			if (p.up != null) {
				out.moved(carry(p));
				return;
			}
			if (t < lead.taken(on)) {
				out.loose(lead, tray(lead), limb(p.part, lead.taken(on)));
			} else if (t < lead.t1) {
				out.moved(new Vector3f(tip(lead.arm).at).add(grip(lead, t).back).sub(body(lead.part, lead.c, limb(lead.part, t), t)));
			} else {
				out.away();
			}
			p.hang(t, out.m);
		}

		/** The box round everything that hangs on {@code lead}, the way it lies on its tray, from the middle of {@code lead}: {lowest, highest}. */
		private Vector3f[] bed(Part lead) {
			Matrix3f turn = limb(lead.part, lead.taken(plan.up()));
			Vector3f lo = new Vector3f(99f), hi = new Vector3f(-99f), v = new Vector3f();
			for (Part p : PARTS) {
				if (p.run > 0f || !in(p, plan) || p.lead(plan) != lead) {
					continue;
				}
				for (int i = 0; i < 8; i++) {
					turn.transform(v.set((i & 1) == 0 ? p.lo[0] : p.hi[0], (i & 2) == 0 ? p.lo[1] : p.hi[1], (i & 4) == 0 ? p.lo[2] : p.hi[2]).sub(lead.c));
					lo.min(v);
					hi.max(v);
				}
			}
			return new Vector3f[] { lo, hi };
		}

		/** The top of the tray of {@code lead} and half its size: {x, y, z, half x, half z}. */
		public float[] trayOf(Part lead) {
			Vector3f[] b = bed(lead);
			Vector3f at = tray(lead);
			return new float[] { at.x + (b[0].x + b[1].x) / 2, at.y + b[0].y, at.z + (b[0].z + b[1].z) / 2, (b[1].x - b[0].x) / 2, (b[1].z - b[0].z) / 2 };
		}

		/** Where the middle of {@code lead} is while it lies on its tray. */
		public Vector3f tray(Part lead) {
			float[] q = (lead.arm == BACK ? BACK_SLOTS : lead.arm == FRONT ? FRONT_SLOTS : SIDE_SLOTS)[lead.slot];
			Vector3f[] b = bed(lead);
			float up = trays(t, plan), deep = 7f;
			if (lead.part == SuitFilm.DOME) { // only once the helmet has gone from beside it
				up *= ss(HEAD_FROM + 1.2f, HEAD_FROM + 1.9f, t);
				deep = 18f;
			} else if (plan.dome() && lead.arm == BACK && lead.slot == 2) { // which comes up in the place of the tray of the hips
				up *= 1f - ss(HEAD_FROM + 0.4f, HEAD_FROM + 1.1f, t);
				deep = 18f;
			}
			return new Vector3f((lead.arm == L ? -q[0] : q[0]) - (b[0].x + b[1].x) / 2, -lift * GantryTimeline.LIFT * B + TRAY + 0.2f - b[0].y - (1f - up) * deep,
					q[1] - (b[0].z + b[1].z) / 2);
		}

		/** How far a part of the helmet is off his head (pixels). */
		private Vector3f carry(Part p) {
			boolean on = plan.up();
			float side = p.c.x < -0.1f ? -1f : 1f;
			Vector3f low = tray(p).sub(p.c).div(16f);
			float a = p.part == SuitFilm.DOME ? domeTick(t, on) : headTick(t, on);
			return along(on ? p.up : p.off, a, new float[] { low.x * side, low.y, low.z }).mul(16f * side, 16f, 16f);
		}

		/** The same in blocks, for the plates: {right, up, back}. */
		public Vector3f carry(String part) {
			return carry(GantryFilm.find(part)).div(16f);
		}

		/** The point an arm holds {@code p} by, the way out there, and from that point back to the piece's middle. */
		private record Grip(Vector3f at, Vector3f out, Vector3f back) {
		}

		private Grip grip(Part p, float at) {
			if (p.up != null) {
				Vector3f by = carry(p), hold = new Vector3f(p.part == SuitFilm.FACE ? 0f : p.c.x + p.grip.x * (p.h.x + 0.4f), p.part == SuitFilm.FACE ? 32.6f : p.c.y + p.grip.y * (p.h.y + 0.4f),
						p.part == SuitFilm.FACE ? -3.6f : p.c.z);
				if (p.part == SuitFilm.FACE) { // it pushes the plate down as that swings shut
					float k = 1f - face(t, plan.up());
					hold.add(0f, 1.9f * k, -1.6f * k);
				}
				hold.add(by);
				return new Grip(hold, new Vector3f(p.grip), new Vector3f(p.c).add(by).sub(hold));
			}
			Vector3f d = p.grip;
			if (p.name.startsWith("chest") && inFront() > 0f) { // between his held-out arms: from over them
				d = new Vector3f(d).lerp(new Vector3f(0, 0.75f, -1), inFront()).normalize();
			}
			float e = Math.abs(d.x) * p.h.x + Math.abs(d.y) * p.h.y + Math.abs(d.z) * p.h.z + 0.4f;
			Matrix3f turn = limb(p.part, at);
			Vector3f q = body(p.part, new Vector3f(d).mul(e).add(p.c).add(p.beside, 0f, 0f), turn, at);
			return new Grip(q, turn.transform(new Vector3f(d)), body(p.part, p.c, turn, at).sub(q));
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
				if (!in(p, plan) || p.lead(plan) != p) {
					continue;
				}
				if (t <= p.free(plan.up())) {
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
				since = last.free(plan.up());
				open = ss(since, since + 0.15f, t);
			}
			if (now == null) {
				float u = last == null ? 1f : ss(since, since + 0.7f, t);
				Vector3f way = new Vector3f(fromAt).lerp(rest, u);
				if (last != null && last.name.startsWith("shoulder")) { // off over his held-out arm first
					float k = (float) Math.sin(Math.sqrt(u) * Math.PI);
					way.add(arm == R ? 4f * k : -4f * k, 11f * k, 0);
				}
				return new Tip(way, GantryFilm.dir(fromOut, restOut, u), open, null);
			}
			float taken = now.taken(plan.up());
			Grip at = grip(now, taken);
			Vector3f pick = now.up != null ? new Vector3f(at.at) : tray(now).sub(at.back);
			if (t >= taken) {
				Grip g = grip(now, t);
				if (now.up != null) {
					return new Tip(g.at, g.out, 0f, now);
				}
				float half = mix(now.t0, now.t1, 0.5f), u = ss(taken, half, t), w = ss(half - 0.05f, now.t1, t);
				Vector3f off = new Vector3f(g.out).mul(now.far).add(g.at);
				pick.lerp(off, u);
				if (now.grip.x * now.grip.x < 0.9f) { // round the outside of his arms, held out in front of him
					pick.x += (arm == R ? 9f : arm == L ? -9f : 0f) * inFront() * (float) Math.sin(u * Math.PI);
				} else if (now.part == SuitFilm.R_ARM || now.part == SuitFilm.L_ARM) { // ... held out at his sides: up beside them
					pick.add(0, 0, Math.signum(pick.z) * 6f * (1f - inFront()) * (float) Math.sin(u * Math.PI));
				}
				return new Tip(pick.lerp(g.at, w), GantryFilm.dir(at.out, g.out, u), 0f, now);
			}
			open *= 1f - ss(taken - 0.12f, taken, t);
			if (taken - since > GAP) {
				float a = ss(since, since + 0.6f, t), b = ss(taken - 0.55f, taken - 0.02f, t);
				return new Tip(new Vector3f(fromAt).lerp(rest, a).lerp(pick, b), GantryFilm.dir(GantryFilm.dir(fromOut, restOut, a), at.out, b), open, null);
			}
			float a = ss(since, taken - 0.02f, t);
			Vector3f way = new Vector3f(fromAt).lerp(pick, a).add((arm == R ? 4f : arm == L ? -4f : 0f) * inFront() * (float) Math.sin(a * Math.PI), (float) Math.sin(a * Math.PI) * 2f, 0);
			if (last != null && last.name.startsWith("chest")) { // away in front of his eyes, up from between his held-out arms first
				float k = inFront() * (float) Math.sin(Math.sqrt(a) * Math.PI);
				way.add(0, 4f * k, -9f * k);
			}
			if (last != null && last.name.startsWith("shoulder")) { // over his held-out arm and down behind it
				float k = (float) Math.sin(Math.sqrt(a) * Math.PI);
				way.add(0, 7f * k, 6f * k);
			}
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
