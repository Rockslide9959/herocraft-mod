package com.projecthero.mod.ironman.gantry;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.projecthero.mod.ironman.suit.IronManSuitPoses;

/**
 * v0.18.11: what the two suit-up films (the Stark Gantry's {@link GantryFilm} and the suitcase's
 * {@code ironman.suit.AttacheFilm}) are made of: a suit cut into solid {@link Piece pieces}, each a box out of one limb's
 * armour, and where each piece is at a moment ({@link Place}). Common code: the server times its sounds and the real stacks on the
 * same clock the client draws with.
 *
 * <p>Everything is in the wearer's own frame: x to the right, y up from between the feet, z back, in model pixels (16 to a block
 * before the game's 0.9375 player scale).
 */
public final class SuitFilm {
	private SuitFilm() {
	}

	/** Body parts, as the client's plates number them. */
	public static final int HEAD = 0, BODY = 1, R_ARM = 2, L_ARM = 3, R_LEG = 4, L_LEG = 5, R_BOOT = 6, L_BOOT = 7, DOME = 8, FACE = 9;

	/** The middle and half size of a part's own box. */
	private static final float[][] BOX = {
			{ 0, 28, 0, 4, 4, 4 }, { 0, 18, 0, 4, 6, 2 }, { 6, 18, 0, 2, 6, 2 }, { -6, 18, 0, 2, 6, 2 }, { 1.9f, 8, 0, 2, 4, 2 },
			{ -1.9f, 8, 0, 2, 4, 2 }, { 1.9f, 2, 0, 2, 2, 2 }, { -1.9f, 2, 0, 2, 2, 2 }, { 0, 28.2f, 0, 5, 4.8f, 5 }, { 0, 28, -4.3f, 4, 4, 0.3f } };
	/** Where each part turns. */
	private static final float[][] PIVOT = { { 0, 24, 0 }, { 0, 24, 0 }, { 5, 22, 0 }, { -5, 22, 0 }, { 1.9f, 12, 0 }, { -1.9f, 12, 0 }, { 1.9f, 12, 0 },
			{ -1.9f, 12, 0 }, { 0, 24, 0 }, { 0, 24, 0 } };

	/** One solid piece of the suit. */
	public static class Piece {
		public final String name;
		public final int part;
		/** Its own box, and the box the suit's faces are cut with (without a limit where the piece reaches the outside of its part). */
		public final float[] lo = new float[3], hi = new float[3], cutLo = new float[3], cutHi = new float[3];
		/** The middle and half size. */
		public final Vector3f c = new Vector3f(), h = new Vector3f();

		public Piece(String name, int part, float x0, float x1, float y0, float y1, float z0, float z1) {
			this.name = name;
			this.part = part;
			float[] a = { Math.min(x0, x1), y0, z0 }, b = { Math.max(x0, x1), y1, z1 };
			for (int i = 0; i < 3; i++) {
				float m = BOX[part][i], half = BOX[part][i + 3];
				lo[i] = a[i];
				hi[i] = b[i];
				cutLo[i] = (a[i] - m) / half < -0.94f ? Float.NEGATIVE_INFINITY : a[i];
				cutHi[i] = (b[i] - m) / half > 0.94f ? Float.POSITIVE_INFINITY : b[i];
			}
			c.set((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2);
			h.set((hi[0] - lo[0]) / 2, (hi[1] - lo[1]) / 2, (hi[2] - lo[2]) / 2);
		}

		/** Which armour slot it belongs to (0 HEAD, 1 CHEST, 2 LEGS, 3 FEET). */
		public int slot() {
			return switch (part) {
				case HEAD, DOME, FACE -> 0;
				case BODY, R_ARM, L_ARM -> 1;
				case R_LEG, L_LEG -> 2;
				default -> 3;
			};
		}
	}

	/** Where a piece is. */
	public static final class Place {
		/** Not there at all; at home on the body (then nothing else counts). */
		public boolean hidden, home;
		/** Placed in the wearer's frame instead of following its limb. */
		public boolean loose;
		/** Its own movement from its place on the body, in the limb's rest space (blocks). */
		public final Matrix4f m = new Matrix4f();
		/** Then moved this far in the wearer's frame, however the limb is turned (blocks). */
		public final Vector3f off = new Vector3f();
		/** Only what of it is below this height (pixels, its limb's rest space) is out: the rest is still under the plate above it. */
		public float top = Float.POSITIVE_INFINITY;

		public Place home() {
			hidden = false;
			home = true;
			loose = false;
			top = Float.POSITIVE_INFINITY;
			m.identity();
			off.zero();
			return this;
		}

		public Place gone() {
			home();
			home = false;
			hidden = true;
			return this;
		}

		/** Away from home: starts from its own place, following the limb. */
		public Place away() {
			home();
			home = false;
			return this;
		}

		/** Standing with its middle at {@code at} (pixels, the wearer's frame), turned by {@code turn}. */
		public Place loose(Piece p, Vector3f at, Matrix3f turn) {
			away();
			loose = true;
			set(m, p.c, at, turn);
			return this;
		}

		/** Moved {@code by} pixels along the wearer's own axes. */
		public Place moved(Vector3f by) {
			away();
			off.set(by).div(16f);
			return this;
		}
	}

	/** Turns about {@code from}, which ends up at {@code to} (pixels in, blocks out). */
	public static void set(Matrix4f m, Vector3f from, Vector3f to, Matrix3f turn) {
		m.identity().translate(to.x / 16f, to.y / 16f, to.z / 16f).mul(new Matrix4f(turn)).translate(-from.x / 16f, -from.y / 16f, -from.z / 16f);
	}

	/** A film at one moment. */
	public interface Frame {
		/** The pieces cut out of {@code part}, or null when the film leaves that part of the suit alone. */
		Piece[] pieces(int part);

		void place(Piece p, Place out);

		/** Is every piece of the suit home? */
		default boolean home(int part) {
			Piece[] l = pieces(part);
			if (l != null) {
				Place at = new Place();
				for (Piece p : l) {
					place(p, at);
					if (!at.home) {
						return false;
					}
				}
			}
			return true;
		}
	}

	/** The turn the game gives {@code part} in the pose {@code key} ({@link IronManSuitPoses}' layout), in the wearer's frame. */
	public static Matrix3f limb(int part, float[] key) {
		float x = 0f, y = 0f, z = 0f;
		switch (part) {
			case HEAD, DOME, FACE -> {
				x = key[IronManSuitPoses.HX];
				y = key[IronManSuitPoses.HY];
			}
			case R_ARM -> {
				x = key[IronManSuitPoses.RAX];
				y = key[IronManSuitPoses.RAY];
				z = key[IronManSuitPoses.RAZ];
			}
			case L_ARM -> {
				x = key[IronManSuitPoses.LAX];
				y = key[IronManSuitPoses.LAY];
				z = key[IronManSuitPoses.LAZ];
			}
			case R_LEG, R_BOOT -> {
				x = key[IronManSuitPoses.RLX];
				z = key[IronManSuitPoses.RLZ];
			}
			case L_LEG, L_BOOT -> {
				x = key[IronManSuitPoses.LLX];
				z = key[IronManSuitPoses.LLZ];
			}
			default -> {
			}
		}
		// the game's own x and y are turned the other way up
		return new Matrix3f().rotateZ(z).rotateY(-y).rotateX(-x);
	}

	/** Where the point {@code p} of {@code part} is with the limb turned by {@code turn} (pixels; {@code p} is left alone). */
	public static Vector3f on(int part, Vector3f p, Matrix3f turn) {
		float[] v = PIVOT[part];
		return turn.transform(new Vector3f(p).sub(v[0], v[1], v[2])).add(v[0], v[1], v[2]);
	}

	public static float clamp(float x) {
		return x < 0f ? 0f : x > 1f ? 1f : x;
	}

	/** 0 before {@code a}, 1 after {@code b}, easing in between. */
	public static float ss(float a, float b, float x) {
		x = clamp((x - a) / (b - a));
		return x * x * (3f - 2f * x);
	}

	public static float mix(float a, float b, float k) {
		return a + (b - a) * k;
	}
}
