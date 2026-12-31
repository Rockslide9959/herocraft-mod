package com.projecthero.mod.ironman.suit;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.SuitFilm;
import com.projecthero.mod.ironman.gantry.SuitFilm.Piece;
import com.projecthero.mod.ironman.gantry.SuitFilm.Place;

/**
 * v0.18.11 (user: "Use all the new iron man preview suitup animations in game please"): the suitcase suits' film, after the race
 * track scene in Iron Man 2 ({@link SuitFilm}: solid pieces of the worn suit, in its own colours). Pure numbers in film seconds: the
 * server ({@code EraOneAttache}) times the real pieces and the sounds on it, the client draws the plates, the case and the pose.
 *
 * <h2>Up ({@link #UP_TOTAL} ticks)</h2>
 * the case drops flat in front of him; he stamps on its edge and it flips upright; it opens round his feet and the boots shut; he
 * bends and pushes his hands into the gauntlets; he stands up with the chest between them and it goes on; its wings flip over the
 * shoulders onto his back; the belly closes downward; the reactor lights; plates run down the arms and, half a second behind them, down the legs; the helmet
 * closes from behind the neck, plate by plate, and the faceplate drops.
 *
 * <h2>Down ({@link #DOWN_TOTAL} ticks)</h2>
 * the faceplate lifts and the helmet folds back into the collar; then the same film backwards and faster until the case stands shut in front of him; then he picks it up.
 */
public final class AttacheFilm {
	private AttacheFilm() {
	}

	/** Film seconds: the case leaves the hand, the last thing lights up, and (down) the case has shut. */
	public static final float START = -0.7f, END = 10.49f, CLOSED = 1.42f;
	public static final int UP_TOTAL = 130;
	/** Down: the film runs back to {@link #CLOSED} in this many ticks; the rest is picking the case up. */
	public static final int DOWN_FILM = 64, DOWN_TOTAL = DOWN_FILM + 20;

	/** The helmet starts to close from behind the neck, the faceplate is shut; the case starts to open. */
	public static final float HEAD_FROM = 8.95f, FACE_SHUT = HEAD_FROM + 13f * (END - START) / UP_TOTAL, OPENS = 1.5f;
	/** His hands are in the gauntlets; the chest is on. */
	private static final float HANDS = 3.1f, CHEST_ON = 4.9f;
	/**
	 * The plates start down the arms, and down the legs half a second after them (user: "have legs start like half a second after the
	 * arms"); how long after the one before each plate starts, and how long it takes.
	 */
	public static final float ARMS_FROM = 6.45f, LEGS_FROM = ARMS_FROM + 0.5f * 20f * (END - START) / UP_TOTAL, ARM_STEP = 0.26f, ARM_TAKES = 0.32f, LEG_STEP = 0.31f, LEG_TAKES = 0.4f;

	// ---------------- the clock

	/** The film second {@code age} ticks into the suit-up ({@code up}) or the suit-down. */
	public static float film(boolean up, float age) {
		return up ? START + (END - START) * SuitFilm.clamp(age / UP_TOTAL) : END - (END - CLOSED) * SuitFilm.clamp(age / DOWN_FILM);
	}

	/** The first tick at which the film has reached (up) or gone back to (down) the second {@code s}. */
	public static int tick(boolean up, float s) {
		return (int) Math.ceil((up ? (s - START) / (END - START) * UP_TOTAL : (END - s) / (END - CLOSED) * DOWN_FILM) - 1.0e-3f);
	}

	/** Down: how far (0..1) he is with picking the case up. */
	public static float pick(boolean up, float age) {
		return up ? 0f : SuitFilm.clamp((age - DOWN_FILM) / (DOWN_TOTAL - DOWN_FILM));
	}

	// ---------------- the helmet, the way it went on before the film (user: "i prefer the old way ... so use that instead please")

	/** Ticks since the helmet starts to close ({@code up}), or since the suit-down begins (its plates go first there). */
	private static float headTick(boolean up, float age) {
		return up ? age - (HEAD_FROM - START) / (END - START) * UP_TOTAL : age;
	}

	/** The faceplate, 0 = up out of the way, 1 = shut. */
	public static float face(boolean up, float age) {
		return up ? SuitFilm.clamp((headTick(true, age) - 9f) / 4f) : 1f - SuitFilm.clamp((age - FACE_LIFTS) / 3.5f);
	}

	/** Down: ticks in, the faceplate lifts and the helmet starts to fold back. */
	public static final int FACE_LIFTS = 1, HELMET_OPENS = 4;

	/** How far (0 not there .. 1 flush) a plate of the helmet has swung shut. {@code late}: how far round from the back of the neck; {@code row}: 0 = the upper one. */
	public static float helmet(boolean up, float age, int row, float late) {
		float a = headTick(up, age);
		return up ? (a - 1.6f * late - (1 - row) * 0.6f) / 5f : 1f - (a - HELMET_OPENS - 1.2f * (2f - late) - row * 0.6f) / 5f;
	}

	/** How far (0..1) its sides are in at his eyes. */
	public static float sides(boolean up, float age) {
		float a = headTick(up, age);
		return up ? GantryTimeline.smooth((a - 2f) / 7f) : 1f - GantryTimeline.smooth((a - HELMET_OPENS) / 7f);
	}

	// ---------------- the pieces

	private static final int CORE = 1, HAND = 2, WING = 3, HINGE = 4, SLIDE = 5;

	/** One piece of the film: from {@code t0} to {@code t1} it goes from {@code from} (or swings about {@code pivot}) to its place. */
	public static final class Part extends Piece {
		final int how, side;
		final float t0, t1, shown;
		final boolean pops;
		/** SLIDE: where it starts, from its place. HINGE: the point it turns about, and {@link #turn} the angle it starts at (degrees). */
		final Vector3f a = new Vector3f(), turn = new Vector3f();

		Part(String name, int part, int side, int how, float t0, float t1, float shown, boolean pops, float x0, float x1, float y0, float y1, float z0, float z1) {
			super(name, part, x0, x1, y0, y1, z0, z1);
			this.side = side;
			this.how = how;
			this.t0 = t0;
			this.t1 = t1;
			this.shown = shown;
			this.pops = pops;
		}

		Part from(float x, float y, float z) {
			a.set(x, y, z);
			return this;
		}

		Part about(float x, float y, float z, float rx, float ry, float rz) {
			a.set(x, y, z);
			turn.set(rx, ry, rz);
			return this;
		}

		/** When it is home for good. */
		public float home() {
			return pops ? t1 + 0.13f : t1;
		}
	}

	private static final Piece[][] PIECES = new Piece[SuitFilm.FACE + 1][];

	static {
		java.util.List<Part> l = new java.util.ArrayList<>();
		for (int s = 1; s >= -1; s -= 2) {
			boolean r = s > 0;
			String k = r ? "R" : "L";
			float d = r ? 0f : 0.08f;
			int boot = r ? SuitFilm.R_BOOT : SuitFilm.L_BOOT, leg = r ? SuitFilm.R_LEG : SuitFilm.L_LEG, arm = r ? SuitFilm.R_ARM : SuitFilm.L_ARM;
			l.add(new Part("bootF" + k, boot, s, SLIDE, 1.75f + d, 2.3f + d, OPENS, false, s * -0.1f, s * 3.9f, 0, 4, -2, 0).from(s, -1, -6));
			l.add(new Part("bootB" + k, boot, s, SLIDE, 1.75f + d, 2.3f + d, OPENS, false, s * -0.1f, s * 3.9f, 0, 4, 0, 2).from(5 * s, -1, 3));
			for (int i = 0; i < 4; i++) {
				float t = LEGS_FROM + i * LEG_STEP + d;
				l.add(new Part("leg" + i + k, leg, s, SLIDE, t, t + LEG_TAKES, t, true, s * -0.1f, s * 3.9f, 10 - 2 * i, 12 - 2 * i, -2, 2).from(0, i == 0 ? 0.2f : 2.2f, 0));
			}
			l.add(new Part("hand" + k, arm, s, HAND, OPENS, HANDS, OPENS, false, 4 * s, 8 * s, 12, 14.5f, -2, 2));
			float band = 7.1f / 6f;
			for (int i = 0; i < 6; i++) {
				float t = ARMS_FROM + i * ARM_STEP + d;
				l.add(new Part("arm" + i + k, arm, s, SLIDE, t, t + ARM_TAKES, t, true, 4 * s, 8 * s, 21.6f - (i + 1) * band, 21.6f - i * band, -2, 2).from(0, band, 0));
			}
			l.add(new Part("shoulder" + k, arm, s, HINGE, 5.35f + d, 5.75f + d, 5.35f + d, false, 4 * s, 8 * s, 21.6f, 24, -2, 2).about(3.5f * s, 24, 0, 0, 0, -120 * s));
			l.add(new Part("chest" + k, SuitFilm.BODY, s, CORE, OPENS, CHEST_ON, OPENS, false, 0, 4 * s, 18, 24, -2, 0));
			l.add(new Part("back" + k, SuitFilm.BODY, s, WING, 4.95f + d, 5.6f + d, OPENS, false, 0, 4 * s, 18, 24, 0, 2));
			for (int i = 0; i < 3; i++) {
				float t = 5.45f + i * 0.22f;
				l.add(new Part("abs" + i + k, SuitFilm.BODY, s, SLIDE, t, t + 0.3f, t, true, 0, 4 * s, 16 - 2 * i, 18 - 2 * i, -2, 0).from(0, 2, -0.2f));
				l.add(new Part("low" + i + k, SuitFilm.BODY, s, SLIDE, t + 0.2f, t + 0.5f, t + 0.2f, true, 0, 4 * s, 16 - 2 * i, 18 - 2 * i, 0, 2).from(0, 2, 0.2f));
			}
		}
		for (int part = 0; part < PIECES.length; part++) {
			int p = part;
			Piece[] of = l.stream().filter(x -> x.part == p).toArray(Piece[]::new);
			PIECES[part] = of.length == 0 ? null : of;
		}
	}

	/** The film's pieces of {@code part}, or null (the helmet closes in plates, {@link #helmet}). */
	public static Piece[] parts(int part) {
		return PIECES[part];
	}

	// ---------------- the body

	private static float ss(float a, float b, float x) {
		return SuitFilm.ss(a, b, x);
	}

	private static float bump(float a, float b, float c, float d, float x) {
		return ss(a, b, x) * (1f - ss(c, d, x));
	}

	/** How far he is bent over at the hips (radians, forward positive). */
	public static float bend(float s, float pick) {
		return (float) Math.toRadians(70f * bump(2.45f, 3.02f, 3.2f, 4f, s) + 50f * bump(0f, 0.38f, 0.5f, 1f, pick));
	}

	/** How far (0..1) his arms are out for the plates to run down them. */
	public static float armsOut(float s) {
		return bump(4.3f, 5f, HEAD_FROM - 0.55f, HEAD_FROM - 0.05f, s);
	}

	/** An arm's turn in the wearer's frame, his bend left out. {@code own}: in his own first person he holds them up in front of him instead. */
	private static Matrix3f arm(int side, float s, float pick, boolean own) {
		float out = armsOut(s), fwd = 70f * bump(2.5f, 3.02f, 4.3f, 4.95f, s), wide = 6f * ss(START, 0.3f, s) * (1f - ss(4.3f, 4.9f, s));
		if (own) {
			fwd += 78f * out;
		} else {
			wide += 86f * out;
		}
		if (side > 0) {
			fwd += 40f * bump(START, -0.42f, -0.35f, 0.1f, s); // the case is let go forward
		}
		// picking it up: straight down from the shoulder
		fwd += 50f * bump(0f, 0.38f, 0.5f, 1f, pick);
		return new Matrix3f().rotateZ((float) Math.toRadians(side * wide)).rotateX((float) Math.toRadians(fwd));
	}

	/** The body's pose ({@link IronManSuitPoses} layout) to go with a bend at the hips of {@link #bend}. */
	public static float[] key(float s, float pick, boolean own) {
		float[] k = new float[IronManSuitPoses.SIZE];
		float bend = bend(s, pick);
		for (int side = 1; side >= -1; side -= 2) {
			Vector3f e = new Matrix3f().rotateX(-bend).mul(arm(side, s, pick, own)).getEulerAnglesZYX(new Vector3f());
			k[side > 0 ? IronManSuitPoses.RAX : IronManSuitPoses.LAX] = -e.x;
			k[side > 0 ? IronManSuitPoses.RAY : IronManSuitPoses.LAY] = -e.y;
			k[side > 0 ? IronManSuitPoses.RAZ : IronManSuitPoses.LAZ] = e.z;
		}
		k[IronManSuitPoses.RLX] = (float) Math.toRadians(-42f * bump(0.35f, 0.7f, 1.05f, 1.45f, s)); // the stamp
		k[IronManSuitPoses.HX] = (float) Math.toRadians(22f * bump(-0.6f, 0.2f, 1.5f, 2f, s) - 8.6f * bump(HEAD_FROM + 0.25f, HEAD_FROM + 0.78f, HEAD_FROM + 0.78f, FACE_SHUT, s) + 9.2f * bump(HEAD_FROM + 0.78f, FACE_SHUT, FACE_SHUT, FACE_SHUT + 0.36f, s)
				+ 14f * bump(0f, 0.3f, 0.6f, 1f, pick)) + 0.55f * bend;
		return k;
	}

	/** Where the point (pixels, on the straight body) of an arm is. */
	private static Vector3f onArm(int side, Vector3f p, float s, boolean own) {
		Vector3f v = arm(side, s, 0f, own).transform(new Vector3f(p).sub(5f * side, 22f, 0f)).add(5f * side, 22f, 0f);
		return v.sub(0f, 12f, 0f).rotateX(-bend(s, 0f)).add(0f, 12f, 0f);
	}

	// ---------------- the chest of the suit, in the case and between the gauntlets

	private static final Vector3f MIDDLE = new Vector3f(0f, 21f, -1f);

	/** The middle between his two hands. */
	private static Vector3f hands(float s, boolean own) {
		return onArm(1, new Vector3f(6f, 13.2f, 0f), s, own).add(onArm(-1, new Vector3f(-6f, 13.2f, 0f), s, own)).mul(0.5f);
	}

	/** Where the chest (its middle) is, and how it is turned. */
	public static Vector3f core(float s, boolean own, Matrix3f turn) {
		Vector3f g = hands(HANDS, own), floor = new Vector3f(0f, 3.1f, g.z - 0.3f);
		if (s < HANDS) {
			float in = 1f - ss(OPENS, 2.1f, s);
			turn.rotationX((float) Math.toRadians(86f));
			return floor.add(0f, -1.2f * in, 1.5f * in);
		}
		float u = ss(3.15f, 4.05f, s);
		Vector3f off = floor.sub(g).lerp(new Vector3f(0f, -1.2f, 1.2f), u);
		turn.rotationX((float) Math.toRadians(86f * (1f - u)));
		return hands(Math.min(s, 4.2f), own).add(off).lerp(MIDDLE, ss(4.2f, 4.6f, s) * 0.75f).lerp(MIDDLE, ss(4.2f, 4.85f, s));
	}

	/** The middle of a gauntlet (pixels, the wearer's frame). */
	public static Vector3f gauntlet(int side, float s, boolean own) {
		if (s >= HANDS) {
			return onArm(side, new Vector3f(6f * side, 13.25f, 0f), s, own);
		}
		float u = ss(1.55f, 2.2f, s);
		Vector3f at = onArm(side, new Vector3f(6f * side, 13.25f, 0f), HANDS, own);
		return at.set(at.x * SuitFilm.mix(0.5f, 1f, u), SuitFilm.mix(2f, at.y, u), at.z);
	}

	/** The film at one moment. */
	public static final class Moment implements SuitFilm.Frame {
		public final float s, pick, age;
		public final boolean up;
		public final boolean own;
		/** The chest's middle and turn. */
		public final Vector3f core;
		public final Matrix3f turn = new Matrix3f();

		public Moment(boolean up, float age, boolean own) {
			this.up = up;
			this.age = age;
			this.s = film(up, age);
			this.pick = pick(up, age);
			this.own = own;
			this.core = core(s, own, turn);
		}

		@Override
		public Piece[] pieces(int part) {
			return PIECES[part];
		}

		@Override
		public void place(Piece piece, Place out) {
			Part p = (Part) piece;
			if (s < p.shown) {
				out.gone();
				return;
			}
			if (s >= p.home()) {
				out.home();
				return;
			}
			switch (p.how) {
				case CORE -> out.loose(p, turn.transform(new Vector3f(p.c).sub(MIDDLE)).add(core), turn);
				case HAND -> out.loose(p, gauntlet(p.side, s, own), new Matrix3f().rotateX(-bend(HANDS, 0f)).mul(arm(p.side, HANDS, 0f, own)));
				case WING -> wing(p, out);
				case HINGE -> {
					float k = (float) Math.toRadians(1f - ss(p.t0, p.t1, s));
					SuitFilm.set(out.away().m, p.a, p.a, new Matrix3f().rotateZ(p.turn.z * k).rotateY(p.turn.y * k).rotateX(p.turn.x * k));
				}
				default -> {
					float k = 1f - ss(p.t0, p.t1, s);
					Matrix4f m = out.away().m.translate(p.a.x * k / 16f, p.a.y * k / 16f, p.a.z * k / 16f);
					if (p.pops) {
						// it stands a little proud, and settles
						float w = 0.28f * (1f - ss(p.t0 + 0.1f, p.t1 + 0.12f, s));
						m.translate(p.c.x / 16f, p.c.y / 16f, p.c.z / 16f).scale(1f + w / p.h.x, 1f, 1f + w / p.h.z).translate(-p.c.x / 16f, -p.c.y / 16f, -p.c.z / 16f);
					}
				}
			}
		}

		/** The wings on the chest's sides, that flip over his shoulders and become the back. */
		private void wing(Part p, Place out) {
			float open = ss(1.55f, 2.2f, s), u = ss(p.t0, p.t1, s);
			Vector3f at = turn.transform(new Vector3f(p.side * SuitFilm.mix(2.2f, 6.4f, open), -1.5f, 0.9f + 1.2f * open)).add(core);
			Matrix3f held = new Matrix3f(turn).rotateY((float) Math.toRadians(p.side * 28f * open));
			if (u <= 0f) {
				out.loose(p, at, held);
				return;
			}
			float th = (float) Math.toRadians(-178f * (1f - u)), v = ss(0f, 0.22f, u), arc = (float) Math.sin(u * Math.PI);
			Vector3f over = new Vector3f(p.c).sub(0f, 23.2f, 0f).rotateX(th).add(p.side * 3.6f * arc, 23.2f + 4.2f * arc, 0f);
			at.add(0f, 3f * (float) Math.sin(v * Math.PI), -v).lerp(over, v);
			Quaternionf q = new Quaternionf().setFromNormalized(held).slerp(new Quaternionf().rotationX(th), v);
			out.loose(p, at, q.get(new Matrix3f()));
		}
	}

	// ---------------- the lights, the skin, the inner frame

	/** Are the lights of the piece {@code bit} (0 HEAD .. 3 FEET) still off? */
	public static boolean dark(int bit, float s) {
		return s < (bit == 0 ? FACE_SHUT + 0.15f : bit == 1 ? 6.65f : bit == 2 ? LEGS_FROM + 3f * LEG_STEP + LEG_TAKES : 2.4f);
	}

	/** Until when the skin's outer layer shows: the hat, the jacket, the sleeves, the trousers. */
	public static final float HAT_OFF = HEAD_FROM + 0.45f, JACKET_OFF = 4.75f, SLEEVES_OFF = 5.1f, PANTS_OFF = 5.6f;

	/** How far (0..1) band {@code row} (0 = top) of the silver inner frame on {@code part} is there. */
	public static float frameOut(int part, int row, float s) {
		boolean arm = part == SuitFilm.R_ARM || part == SuitFilm.L_ARM, body = part == SuitFilm.BODY;
		float from = body ? 4.75f : arm ? 5.1f : 5.6f, step = (body ? 1.05f : arm ? 1f : 0.9f) / (arm ? 4 : 3);
		return ss(from + step * row, from + step * (row + 1.2f), s);
	}

	private static final float[] FRONT = { 4.9f, 5.8f, 6.2f }, BACK = { 5.65f, 6f, 6.4f }, ARM = { 5.8f, ARMS_FROM + 2f * ARM_STEP + ARM_TAKES, ARMS_FROM + 5f * ARM_STEP + ARM_TAKES, 3.1f },
			LEG = { LEGS_FROM + LEG_STEP + LEG_TAKES, LEGS_FROM + 3f * LEG_STEP + LEG_TAKES, 2.4f };

	/** How far (0..1) the plates have closed over that band. */
	public static float covered(int part, int row, boolean back, float s) {
		boolean arm = part == SuitFilm.R_ARM || part == SuitFilm.L_ARM, body = part == SuitFilm.BODY;
		float home = (body ? back ? BACK : FRONT : arm ? ARM : LEG)[row];
		float k = SuitFilm.clamp((s - home + 0.3f) / 0.3f);
		// in front it runs down flat behind the chest plate that is there already; its back still shows
		return body && !back && (s < BACK[row] || s < FRONT[row]) ? 0.99f : k;
	}

	/**
	 * Is {@code player}'s faceplate off right now because the attache is putting the suit on or taking it off? The display, the
	 * highlight and J.A.R.V.I.S.' greeting wait for it to seal, and go dark the moment it lifts. Either side (read off the synced
	 * pose clock).
	 */
	public static boolean visorOff(net.minecraft.world.entity.player.Player player) {
		IronManSuitFx fx = IronManSuitFx.of(player);
		if (!fx.portable() || player.level() == null) {
			return false;
		}
		PortableForm form = PortableForms.byPoseKind(fx.poseKind());
		boolean up = form == PortableForms.MK3_ATTACHE_UNFOLD;
		if (!up && form != PortableForms.MK3_ATTACHE_FOLD) {
			return false;
		}
		float age = fx.poseAge(player.level().getGameTime(), 0f);
		return age >= 0f && (up ? age < tick(true, FACE_SHUT) + 2 : age >= FACE_LIFTS);
	}

	// ---------------- the forms' tables (the framework's own; a fold's frames run total - age)

	private static int frame(boolean up, float s) {
		return up ? tick(true, s) : DOWN_TOTAL - tick(false, s);
	}

	static PortableForm.Beats upBeats() {
		return new PortableForm.Beats(1, tick(true, 0f), tick(true, 2.15f), tick(true, FACE_SHUT), tick(true, 4.7f), UP_TOTAL);
	}

	static PortableForm.Beats downBeats() {
		return new PortableForm.Beats(2, DOWN_TOTAL - DOWN_FILM, frame(false, 2.15f), frame(false, FACE_SHUT), frame(false, 4.7f), DOWN_TOTAL);
	}

	static int[][] stages(boolean up) {
		int[][] w = PortableForm.noStages();
		// each just ahead of its first piece, so the real one is worn by then on every screen
		window(w, up, 1.3f, 2.45f, GantryTimeline.R_BOOT, GantryTimeline.L_BOOT);
		window(w, up, 1.3f, 6.5f, GantryTimeline.TORSO_TOP, GantryTimeline.TORSO_BOTTOM, GantryTimeline.JACKET);
		window(w, up, 1.3f, ARMS_FROM + 5f * ARM_STEP + ARM_TAKES, GantryTimeline.R_ARM, GantryTimeline.L_ARM, GantryTimeline.R_SLEEVE, GantryTimeline.L_SLEEVE, GantryTimeline.R_GAUNTLET,
				GantryTimeline.L_GAUNTLET);
		window(w, up, LEGS_FROM - 0.3f, LEGS_FROM + 3f * LEG_STEP + LEG_TAKES + 0.15f, GantryTimeline.THIGH_TOP, GantryTimeline.THIGH_BOTTOM);
		window(w, up, HEAD_FROM - 0.25f, HEAD_FROM + 0.8f, GantryTimeline.HELMET);
		window(w, up, HEAD_FROM + 0.75f, FACE_SHUT, GantryTimeline.FACEPLATE);
		return w;
	}

	private static void window(int[][] table, boolean up, float from, float to, int... stages) {
		for (int st : stages) {
			PortableForm.stages(table, st, Math.max(0, frame(up, up ? from : Math.max(from, CLOSED))), frame(up, to));
		}
	}

	/** The pose table (the client works its own out from {@link #key}, to the frame). */
	static float[][] poses(boolean up) {
		int total = up ? UP_TOTAL : DOWN_TOTAL;
		float[][] out = new float[total / 2 + 1][];
		for (int i = 0; i < out.length; i++) {
			float age = up ? i * 2 : total - i * 2;
			float[] k = key(film(up, age), pick(up, age), false);
			out[i] = new float[k.length + 1];
			out[i][0] = i * 2;
			System.arraycopy(k, 0, out[i], 1, k.length);
		}
		return out;
	}
}
