package com.projecthero.mod.ironman.entity;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

/**
 * v0.18.11: where a suit that opens round somebody is cut into a standing shell and plates, and the hinge of every plate. Numbers only (model
 * units, the front is -z), drawn by the client's {@code SentryFrontPlates}.
 *
 * <p>User: "the top of the armour ... shouldnt open up" -- the helmet opens on the side they come through and nowhere else: the front is one
 * faceplate, the back two doors behind the ears. And "small gaps between the flaps so please fix that too" -- a hinge always lies on the edge
 * its plate shares with what it hangs on, on the outermost surface that is drawn.
 */
public final class SentryCuts {
	public static final float PX = 1f / 16f;
	/** The plates are the open side this deep; the rest of each box is the shell that stays standing. */
	private static final float DEPTH = 0.95f * PX, HELMET_DEPTH = 1.2f * PX;
	/** So much of a boot's front stays on the sole, and of the innermost skin of the helmet's front under the roof (the wearer's head just fits below it). */
	private static final float LIP = 0.6f * PX, ROOF = 0.15f * PX;
	/** No limit on that side. */
	public static final float FAR = 9f;

	private SentryCuts() {
	}

	public record Box(float x0, float x1, float y0, float y1, float z0, float z1) {
	}

	/**
	 * A line along {@code axis} (0 x, 1 y, 2 z) through x, y, z. The plate was parted from what it hangs on at {@code cut} on {@code cutAxis};
	 * wide open it has turned {@code most} degrees. {@code wave} (pixels up) sets it apart from its neighbours in the wind; below 0 = no wind.
	 */
	public record Hinge(int axis, float x, float y, float z, int cutAxis, float cut, float most, float wave) {
		public Matrix4f turn(float degrees) {
			Matrix4f m = new Matrix4f().translate(x, y, z);
			float a = (float) Math.toRadians(degrees);
			(axis == 0 ? m.rotateX(a) : axis == 1 ? m.rotateY(a) : m.rotateZ(a)).translate(-x, -y, -z);
			return m;
		}
	}

	/** {@code plate} = its number in {@link SentryPlates}, -1 = the shell; {@code on} = the plate it hangs on, null = the shell. */
	public record Piece(int plate, Box box, Hinge hinge, Piece on) {
	}

	private static Piece shell(float x0, float x1, float y0, float y1, float z0, float z1) {
		return new Piece(-1, new Box(x0, x1, y0, y1, z0, z1), null, null);
	}

	/**
	 * {@code b} = the bone's outermost x0, x1, y0, y1, z0, z1, then the top of its innermost skin (every cut goes through all of its skins, or one
	 * comes off with nothing left behind to hang on); {@code back} = it opens at the back.
	 */
	public static List<Piece> of(String bone, float[] b, boolean back) {
		List<Piece> out = new ArrayList<>();
		int q = back ? 1 : -1; // the side that opens
		float face = back ? b[5] : b[4], cut = face - q * DEPTH;
		if (bone.equals("helmet")) {
			float top = b[6] - ROOF;
			if (back) {
				float ear = 1.5f * PX;
				out.add(shell(-FAR, FAR, -FAR, FAR, -FAR, ear));
				out.add(shell(-FAR, FAR, top, FAR, ear, FAR));
				for (int s = -1; s <= 1; s += 2) {
					out.add(new Piece(SentryPlates.HELMET, half(s, 0f, FAR, -FAR, top, ear, FAR),
							new Hinge(1, s > 0 ? b[1] : b[0], 0f, ear, 2, ear, s * 120f, 28f), null));
				}
			} else {
				float in = b[4] + HELMET_DEPTH;
				out.add(shell(-FAR, FAR, -FAR, FAR, in, FAR));
				out.add(shell(-FAR, FAR, top, FAR, -FAR, in));
				out.add(new Piece(SentryPlates.FACE, new Box(-FAR, FAR, -FAR, top, -FAR, in), new Hinge(0, 0f, top, b[4], 1, top, 100f, -1f), null));
			}
			return out;
		}
		float s0 = back ? -FAR : cut, s1 = back ? cut : FAR, q0 = back ? cut : -FAR, q1 = back ? FAR : cut;
		int side = b[0] + b[1] > 0f ? 1 : -1;
		float outer = side > 0 ? b[1] : b[0];
		if (bone.equals("chest")) {
			out.add(shell(-FAR, FAR, -FAR, FAR, s0, s1));
			for (int s = -1; s <= 1; s += 2) {
				float wall = s > 0 ? b[1] : b[0], fold = 2f * PX;
				Piece leaf = new Piece(SentryPlates.CHEST, half(s, fold, FAR, 18f * PX, FAR, q0, q1), new Hinge(1, wall, 0f, cut, 2, cut, s * q * 112f, 21f), null);
				out.add(leaf);
				out.add(new Piece(SentryPlates.CHEST_INNER, half(s, 0f, fold, 18f * PX, FAR, q0, q1),
						new Hinge(1, s * fold, 0f, face, 0, s * fold, s * q * -128f, 21f), leaf));
				out.add(new Piece(SentryPlates.BELLY_TOP, half(s, 0f, FAR, 16f * PX, 18f * PX, q0, q1), new Hinge(1, wall, 0f, cut, 2, cut, s * q * 104f, 17f), null));
				out.add(new Piece(SentryPlates.BELLY, half(s, 0f, FAR, 14f * PX, 16f * PX, q0, q1), new Hinge(1, wall, 0f, cut, 2, cut, s * q * 94f, 15f), null));
				out.add(new Piece(SentryPlates.BELLY_LOW, half(s, 0f, FAR, -FAR, 14f * PX, q0, q1), new Hinge(1, wall, 0f, cut, 2, cut, s * q * 84f, 13f), null));
			}
			return out;
		}
		if (bone.endsWith("_upper_arm")) {
			float cap = 22f * PX, hand = 12.7f * PX;
			out.add(shell(-FAR, FAR, -FAR, cap, s0, s1));
			out.add(shell(-FAR, FAR, -FAR, hand, q0, q1));
			// the shoulder cap tips over outwards, clear of the head
			out.add(new Piece(SentryPlates.SHOULDER, new Box(-FAR, FAR, cap, FAR, -FAR, FAR), new Hinge(2, outer, cap, 0f, 1, cap, side * -62f, 23f), null));
			out.add(row(SentryPlates.UPPER_ARM, 18.6f, 22f, q0, q1, outer, cut, side * q * 125f, 20f));
			out.add(row(SentryPlates.ELBOW, 15.2f, 18.6f, q0, q1, outer, cut, side * q * 113f, 17f));
			out.add(row(SentryPlates.FOREARM, 12.7f, 15.2f, q0, q1, outer, cut, side * q * 101f, 13f));
			return out;
		}
		if (bone.endsWith("_thigh")) {
			out.add(shell(-FAR, FAR, -FAR, FAR, s0, s1));
			out.add(row(SentryPlates.THIGH, 8f, FAR / PX, q0, q1, outer, cut, side * q * 118f, 10f));
			out.add(row(SentryPlates.SHIN, -FAR / PX, 8f, q0, q1, outer, cut, side * q * 110f, 6f));
			return out;
		}
		if (bone.endsWith("_boot")) {
			float low = b[2] + LIP;
			out.add(shell(-FAR, FAR, -FAR, FAR, s0, s1));
			out.add(shell(-FAR, FAR, -FAR, low, q0, q1));
			out.add(new Piece(SentryPlates.BOOT, new Box(-FAR, FAR, low, FAR, q0, q1), new Hinge(0, 0f, low, face, 1, low, q * 78f, 2f), null));
			return out;
		}
		out.add(shell(-FAR, FAR, -FAR, FAR, -FAR, FAR)); // anything else a suit's model carries stays with the shell
		return out;
	}

	private static Piece row(int plate, float y0, float y1, float q0, float q1, float outer, float cut, float most, float wave) {
		return new Piece(plate, new Box(-FAR, FAR, y0 * PX, y1 * PX, q0, q1), new Hinge(1, outer, 0f, cut, 2, cut, most, wave), null);
	}

	/** {@code from} .. {@code to} out from the middle on side {@code s}. */
	private static Box half(int s, float from, float to, float y0, float y1, float z0, float z1) {
		return new Box(s > 0 ? from : -to, s > 0 ? to : -from, y0, y1, z0, z1);
	}
}
