package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.ironman.entity.PetClimb;

/**
 * v0.18.11 (user: "make the armour kinda build arm off of the dog and then pick itself off of the dog and while it picks itself up then
 * the suit pieces come off the dog and build back into the suit seamlessly"): the suit climbing off a dog. Every plate on the dog is one
 * {@link Piece}: it slides off the fur, turns over in the air -- its back is a plate of the suit -- and closes on its own place on the
 * body, which is meanwhile pushing itself up on the arm that was built first. No Minecraft in here, only the sums: the dog's plates come
 * in as matrices, the suit's come out as matrices, both in the frame of the spot the suit ends up standing on (its feet at the origin,
 * x to its right, y up, -z ahead, blocks) -- so {@code scratchpad/v01811/dogclimb} can draw it without a client.
 */
final class DogClimbRig {
	/** The suit is drawn at a player's size. */
	static final float SIZE = 0.9375f;
	private static final float PX = 1f / 16f;

	/** The body's moving blocks. */
	enum Seg {
		TORSO, HEAD, R_UPPER, R_FORE, R_HAND, L_UPPER, L_FORE, L_HAND, R_THIGH, R_SHIN, R_FOOT, L_THIGH, L_SHIN, L_FOOT;

		Seg other() {
			return switch (this) {
				case TORSO, HEAD -> this;
				default -> valueOf((name().charAt(0) == 'R' ? 'L' : 'R') + name().substring(1));
			};
		}
	}

	/** A block of the suit's body: its boxes inside x0..z1 (blocks, the model at rest); {@code nz} the way it faces (-1 ahead, 1 back). */
	record Cell(Seg seg, float x0, float y0, float z0, float x1, float y1, float z1, int nz) {
		private Cell mirrored() {
			return new Cell(seg.other(), -x1, y0, z0, -x0, y1, z1, nz);
		}

		/** The same, cut to what there is of the body (for its size and middle). */
		private float[] solid() {
			boolean leg = seg.ordinal() >= Seg.R_THIGH.ordinal(), mid = seg == Seg.TORSO || seg == Seg.HEAD;
			float in = leg ? -0.15f : 3.75f, out = leg ? 4.35f : 8.25f, side = x0 + x1 < 0f ? -1f : 1f; // the wall of the body
			float lx = mid ? -4.25f : side > 0f ? in : -out, hx = mid ? 4.25f : side > 0f ? out : -in, hz = seg == Seg.HEAD ? 4.5f : 2.25f;
			float ly = leg ? -0.25f : seg == Seg.HEAD ? 23.5f : 11.75f, hy = leg ? 12.25f : seg == Seg.HEAD ? 32.5f : 24.25f;
			return new float[] { Math.max(x0, lx * PX), Math.max(y0, ly * PX), Math.max(z0, -hz * PX), Math.min(x1, hx * PX), Math.min(y1, hy * PX),
					Math.min(z1, hz * PX) };
		}
	}

	/** Plates of an animal (its part's {@code boxes}: one or a few that move as one, the first leads) that become one block of the suit. */
	record Piece(int index, int[] boxes, String part, int limb, Cell cell, Cell mirror, float start, float cx, float cy, float cz, boolean viaHip) {
	}

	static final List<Piece> PIECES = new ArrayList<>();

	/** An animal's plates: those of part {@code name} (as in {@code PetPlates}) on limb {@code limb}, the dog's first and in the dog's order. */
	interface Plates {
		List<WolfArmorPlates.Plate> of(String name, int limb);
	}

	/** What one kind of animal wears: which of its plates each piece is, getting up on either side, and which way they face. */
	static final class Outfit {
		static final Outfit DOG = new Outfit((name, limb) -> WolfArmorPlates.ALL.stream().filter(p -> p.part().equals(name)).toList(), true, false);

		private final List<List<WolfArmorPlates.Plate>> right = new ArrayList<>(), left = new ArrayList<>();
		private final Map<WolfArmorPlates.Plate, Vector3f> out = new IdentityHashMap<>();

		/** When each piece leaves, in the full show's ticks. */
		private final float[] starts = new float[PIECES.size()];
		/** Its head is far above the suit's: the faceplate goes along with the helmet, stays up on it like a visor, and shuts when it is time. */
		private final boolean visor;

		/** {@code tall}: a mount. */
		Outfit(Plates from, boolean tall) {
			this(from, false, tall);
		}

		private Outfit(Plates from, boolean dog, boolean tall) {
			visor = tall;
			for (Piece p : PIECES) {
				starts[p.index()] = dog ? p.start() : p.part().equals("CHEST") ? CHEST_START : tall && p.part().equals("FACE") ? VISOR_START : p.start();
			}
			fill(from, false, right);
			fill(from, true, left);
			Map<String, float[]> around = new HashMap<>(); // the middle of all the plates on a bone: near enough the middle of the bone
			for (int pass = 0; pass < 2; pass++) {
				for (Piece p : PIECES) {
					for (WolfArmorPlates.Plate q : plates(p, false)) {
						look(q, limb(p, false), around, pass, dog);
					}
					for (WolfArmorPlates.Plate q : plates(p, true)) {
						look(q, limb(p, true), around, pass, dog);
					}
				}
			}
		}

		private static void fill(Plates from, boolean mirror, List<List<WolfArmorPlates.Plate>> to) {
			Map<String, Integer> last = new HashMap<>();
			Map<String, Set<Integer>> used = new HashMap<>();
			for (Piece p : PIECES) {
				List<WolfArmorPlates.Plate> all = from.of(part(p, mirror), limb(p, mirror)), some = new ArrayList<>();
				for (int b : p.boxes()) {
					some.add(all.get(b));
					used.computeIfAbsent(part(p, mirror) + limb(p, mirror), k -> new HashSet<>()).add(b);
				}
				last.put(part(p, mirror) + limb(p, mirror), to.size());
				to.add(some);
			}
			for (Piece p : PIECES) { // plates this animal has more of than the dog go with the last of their part
				String key = part(p, mirror) + limb(p, mirror);
				if (last.get(key) == p.index()) {
					List<WolfArmorPlates.Plate> all = from.of(part(p, mirror), limb(p, mirror));
					for (int b = 0; b < all.size(); b++) {
						if (!used.get(key).contains(b)) {
							to.get(p.index()).add(all.get(b));
						}
					}
				}
			}
		}

		private void look(WolfArmorPlates.Plate q, int limb, Map<String, float[]> around, int pass, boolean dog) {
			if (dog) {
				out.put(q, facing(q, middle(q.bone())));
				return;
			}
			String bone = switch (q.bone()) {
				case MANE, BODY -> "BODY"; // one part of every other model
				case LEG -> "LEG" + limb;
				default -> q.bone().name();
			};
			IronManBoxes.Box b = q.box();
			float[] a = around.computeIfAbsent(bone, k -> new float[] { 99f, 99f, 99f, -99f, -99f, -99f });
			if (pass == 0) {
				float[] lo = { b.x0(), b.y0(), b.z0() }, hi = { b.x1(), b.y1(), b.z1() };
				for (int i = 0; i < 3; i++) {
					a[i] = Math.min(a[i], lo[i]);
					a[i + 3] = Math.max(a[i + 3], hi[i]);
				}
			} else {
				out.put(q, facing(q, new float[] { (a[0] + a[3]) * 0.5f, (a[1] + a[4]) * 0.5f, (a[2] + a[5]) * 0.5f }));
			}
		}

		/** The plates of piece {@code p}, the leading one first, when the suit gets up on the animal's left or right. */
		List<WolfArmorPlates.Plate> plates(Piece p, boolean mirror) {
			return (mirror ? left : right).get(p.index());
		}

		float start(Piece p) {
			return starts[p.index()];
		}

		/** Which side of a plate is its outside, in its bone's space. */
		Vector3f outside(WolfArmorPlates.Plate q) {
			return out.get(q);
		}
	}

	/** {@code limb}: legs 0 near front, 1 far front, 2 near hind, 3 far hind; sides 0 near, 1 far (near: where the suit gets up); -1 neither. */
	private static void piece(String part, int limb, int[] boxes, Cell cell, float start) {
		// on its way it passes the shoulder the arm grows out of (the first arm's plates run down it), or the hips
		boolean arm = cell.seg().name().startsWith("R_") && cell.seg().ordinal() <= Seg.R_HAND.ordinal();
		boolean leg = cell.seg().ordinal() >= Seg.R_THIGH.ordinal();
		float cx = arm ? 9f * PX : leg ? (cell.x0() + cell.x1()) * 0.5f : 5f * PX, cy = arm ? 21f * PX : leg ? 12f * PX : 19f * PX;
		PIECES.add(new Piece(PIECES.size(), boxes, part, limb, cell, cell.mirrored(), start, cx, cy, cell.nz() * 4.5f * PX, leg));
	}

	private static Cell cell(Seg s, double x0, double y0, double z0, double x1, double y1, double z1, int nz) {
		return new Cell(s, (float) x0 * PX, (float) y0 * PX, (float) z0 * PX, (float) x1 * PX, (float) y1 * PX, (float) z1 * PX, nz);
	}

	private static Cell front(Seg s, double x0, double x1, double y0, double y1) {
		return cell(s, x0, y0, -9, x1, y1, 0, -1);
	}

	private static Cell back(Seg s, double x0, double x1, double y0, double y1) {
		return cell(s, x0, y0, 0, x1, y1, 9, 1);
	}

	/** Off any animal but the dog the reactor lies on the chest plate, and goes with it. */
	private static final float CHEST_START = 13.8f, VISOR_START = 26.4f, VISOR_SHUTS = 34.6f;

	private static final double ELBOW = 17.5, WRIST = 14, KNEE = 6, ANKLE = 2;
	private static final double LAP = 0.5;

	static {
		int[] a = { 0 }, b = { 1 }, c = { 2 }, d = { 3 }, e = { 4 }, all3 = { 0, 1, 2 };
		// the first arm, out of the dog's near shoulder and side: from the shoulder down to the hand
		piece("SHOULDER_", 0, a, back(Seg.R_UPPER, 3.6, 9, 21, 25), 0f);
		piece("SHOULDER_", 0, b, front(Seg.R_UPPER, 3.6, 9, 21, 25), 1f);
		piece("FLANK_", 0, a, back(Seg.R_UPPER, 3.6, 9, ELBOW - LAP, 21), 3.6f);
		piece("FLANK_", 0, c, front(Seg.R_UPPER, 3.6, 9, ELBOW - LAP, 21), 2.6f);
		piece("FLANK_", 0, b, back(Seg.R_FORE, 3.6, 9, WRIST, ELBOW + LAP), 5.2f);
		piece("FLANK_", 0, d, front(Seg.R_FORE, 3.6, 9, WRIST, ELBOW + LAP), 6.2f);
		piece("EMITTER", 0, all3, back(Seg.R_HAND, 3.6, 9, 11, WRIST), 7.6f);
		piece("GUARD", 0, all3, front(Seg.R_HAND, 3.6, 9, 11, WRIST), 8.4f);
		// chest and back, from that shoulder across and down
		piece("BACK_1", -1, a, back(Seg.TORSO, 0, 9, 21, 25), 13f);
		piece("CHEST", -1, a, front(Seg.TORSO, 0, 9, 21, 25), 13.8f);
		piece("BACK_1", -1, b, back(Seg.TORSO, -9, 0, 21, 25), 14.6f);
		piece("COLLAR", -1, a, front(Seg.TORSO, -9, 0, 21, 25), 15.4f);
		piece("BACK_1", -1, d, back(Seg.TORSO, 0, 9, 18, 21), 16.2f);
		piece("CHEST", -1, b, front(Seg.TORSO, 0, 9, 18, 21), 17f);
		piece("BACK_1", -1, c, back(Seg.TORSO, -9, 0, 18, 21), 17.8f);
		piece("BACK_2", -1, a, front(Seg.TORSO, -9, 0, 18, 21), 18.6f);
		piece("BACK_2", -1, d, back(Seg.TORSO, 0, 9, 15, 18), 19.4f);
		piece("BACK_2", -1, c, front(Seg.TORSO, 0, 9, 15, 18), 20.2f);
		piece("BACK_2", -1, b, back(Seg.TORSO, -9, 0, 15, 18), 21f);
		piece("BACK_3", -1, c, front(Seg.TORSO, -9, 0, 15, 18), 21.8f);
		piece("BACK_3", -1, a, back(Seg.TORSO, 0, 9, 11, 15), 22.6f);
		piece("BACK_3", -1, e, front(Seg.TORSO, 0, 9, 11, 15), 23.4f);
		piece("BACK_3", -1, d, back(Seg.TORSO, -9, 0, 11, 15), 24.2f);
		piece("BACK_3", -1, b, front(Seg.TORSO, -9, 0, 11, 15), 25f);
		// the second arm
		piece("SHOULDER_", 1, a, back(Seg.L_UPPER, -9, -3.6, 21, 25), 18f);
		piece("SHOULDER_", 1, b, front(Seg.L_UPPER, -9, -3.6, 21, 25), 18.7f);
		piece("FLANK_", 1, a, back(Seg.L_UPPER, -9, -3.6, ELBOW - LAP, 21), 19.4f);
		piece("FLANK_", 1, c, front(Seg.L_UPPER, -9, -3.6, ELBOW - LAP, 21), 20.1f);
		piece("FLANK_", 1, b, back(Seg.L_FORE, -9, -3.6, WRIST, ELBOW + LAP), 20.8f);
		piece("FLANK_", 1, d, front(Seg.L_FORE, -9, -3.6, WRIST, ELBOW + LAP), 21.5f);
		piece("EMITTER", 1, all3, back(Seg.L_HAND, -9, -3.6, 11, WRIST), 22.2f);
		piece("GUARD", 1, all3, front(Seg.L_HAND, -9, -3.6, 11, WRIST), 22.9f);
		// the helmet, its faceplate last
		piece("HELMET", -1, new int[] { 3, 4 }, cell(Seg.HEAD, 0, 23, -2.4, 9, 28.4, 1.6, 1), 24f);
		piece("HELMET", -1, new int[] { 5, 6 }, cell(Seg.HEAD, -9, 23, -2.4, 0, 28.4, 1.6, 1), 24.6f);
		piece("HELMET", -1, new int[] { 2 }, cell(Seg.HEAD, -9, 23, 1.6, 9, 28.4, 9, 1), 25.2f);
		piece("HELMET", -1, new int[] { 1 }, cell(Seg.HEAD, -9, 28.4, 1.6, 9, 40, 9, 1), 25.8f);
		piece("HELMET", -1, new int[] { 0 }, cell(Seg.HEAD, -9, 28.4, -2.4, 9, 40, 1.6, 1), 26.4f);
		piece("FACE", -1, new int[] { 0, 1 }, cell(Seg.HEAD, -9, 23, -9, 9, 40, -2.4, -1), 30f);
		// hips, legs, boots, as it gets its feet under it: the near leg first
		piece("GUARD", 2, new int[] { 0, 2 }, front(Seg.R_THIGH, -0.2, 9, KNEE - LAP, 13), 26f);
		piece("GUARD", 2, new int[] { 1 }, back(Seg.R_THIGH, -0.2, 9, KNEE - LAP, 13), 26.7f);
		piece("BOOT", 2, a, front(Seg.R_SHIN, -0.2, 9, 4, KNEE + LAP), 27.4f);
		piece("BOOT", 2, b, back(Seg.R_SHIN, -0.2, 9, 4, KNEE + LAP), 28.1f);
		piece("BOOT", 0, a, cell(Seg.R_SHIN, -0.2, ANKLE - LAP, -9, 9, 4, 9, -1), 28.8f);
		piece("BOOT", 0, b, cell(Seg.R_FOOT, -0.2, -1, -9, 9, ANKLE, 9, -1), 29.5f);
		piece("GUARD", 3, new int[] { 0, 2 }, front(Seg.L_THIGH, -9, 0.2, KNEE - LAP, 13), 30f);
		piece("GUARD", 3, new int[] { 1 }, back(Seg.L_THIGH, -9, 0.2, KNEE - LAP, 13), 30.7f);
		piece("TAIL", -1, new int[] { 0 }, front(Seg.L_SHIN, -9, 0.2, 4, KNEE + LAP), 31.4f);
		piece("TAIL", -1, new int[] { 1, 2 }, back(Seg.L_SHIN, -9, 0.2, 4, KNEE + LAP), 32.1f);
		piece("BOOT", 1, new int[] { 0, 1 }, cell(Seg.L_SHIN, -9, ANKLE - LAP, -9, 0.2, 4, 9, -1), 32.8f);
		piece("BOOT", 3, new int[] { 0, 1 }, cell(Seg.L_FOOT, -9, -1, -9, 0.2, ANKLE, 9, -1), 33.5f);
	}

	/** Where on the dog the arm grows out of it: this far beside its middle. */
	private static final float ROOT = 0.42f;
	/** Ticks of the full show a plate is in the air. */
	private static final float FLIGHT = 7.5f, ARM_FLIGHT = 5.5f;

	// ------------------------------------------------------------------ the body

	/** Where the body is, over the full show's ticks: hips (from the dog's middle: to the side, up, back), lean ahead, near shoulder down, turn. */
	private static final float[][] BODY = {
			{ 0f, 0.06f, 0.86f, 0.30f, 85f, 50f, 0f },
			{ 9f, 0.07f, 0.90f, 0.28f, 85f, 42f, 0f },
			{ 14.5f, 0.17f, 0.72f, 0.22f, 84f, 56f, 0f },
			{ 17f, 0.19f, 0.68f, 0.21f, 82f, 56f, 0f },
			{ 24f, 0.36f, 0.62f, 0.14f, 70f, 34f, -4f },
			{ 30f, 0.58f, 0.42f, 0.06f, 60f, 14f, -6f },
			{ 36f, 0.78f, 0.50f, 0.03f, 32f, 5f, -3f },
			{ 42f, PetClimb.BESIDE, 0.705f, 0f, -2f, 0f, 0f },
			{ 45f, PetClimb.BESIDE, 0.703125f, 0f, 0f, 0f, 0f } };
	/** The head against the body: nodding (up is negative), turned to the free side. */
	private static final float[][] HEAD = { { 0f, -40f, 0f }, { 24f, -50f, 10f }, { 31f, -45f, 12f }, { 37f, -20f, 8f }, { 43f, 0f, 0f } };
	/** The near hand's wrist: reaching out of the side, over, down hard, and there it stays until it has pushed the body up. */
	private static final float[][] NEAR = {
			{ 0f, 0.50f, 0.72f, -0.40f, 0f }, { 5f, 0.74f, 0.98f, -0.40f, 0f }, { 10f, 0.86f, 1.00f, -0.42f, 0f },
			{ 14.5f, 0.76f, 0f, -0.40f, 1f }, { 30.5f, 0.76f, 0f, -0.40f, 1f }, { 35f, 1.10f, 0.42f, -0.34f, 0f }, { 42f, 1.21f, 0.80f, -0.02f, 0f }, { 46f, 1.21f, 0.80f, 0f, 0f } };
	/** The far hand leans on the dog's back, then comes along. */
	private static final float[][] FAR = {
			{ 0f, 0.0f, 0.98f, -0.02f, 0f }, { 29f, 0.02f, 0.98f, -0.06f, 0f }, { 34f, 0.32f, 0.86f, -0.34f, 0f }, { 42f, 0.49f, 0.80f, -0.03f, 0f }, { 46f, 0.49f, 0.80f, 0f, 0f } };
	private static final float[][] NEAR_FOOT = { { 0f, 0.62f, 0.25f, 0.45f }, { 28f, 0.80f, 0.12f, 0.34f }, { 33f, 0.975f, 0f, -0.06f }, { 46f, 0.975f, 0f, 0f } };
	private static final float[][] FAR_FOOT = { { 0f, 0.35f, 0.3f, 0.5f }, { 30f, 0.50f, 0.10f, 0.44f }, { 34f, 0.66f, 0f, 0.36f }, { 37f, 0.68f, 0f, 0.34f }, { 41f, 0.725f, 0f, 0f }, { 46f, 0.725f, 0f, 0f } };

	/** Catmull-Rom through the keys of column {@code c}, flat where two keys are the same. */
	private static float at(float[][] k, int c, float t) {
		int i = 0;
		while (i < k.length - 2 && t >= k[i + 1][0]) {
			i++;
		}
		float t0 = k[i][0], t1 = k[i + 1][0], h = t1 - t0, u = Math.max(0f, Math.min(1f, (t - t0) / h));
		float a = k[i][c], b = k[i + 1][c], m0 = slope(k, i, c) * h, m1 = slope(k, i + 1, c) * h, u2 = u * u, u3 = u2 * u;
		return (2 * u3 - 3 * u2 + 1) * a + (u3 - 2 * u2 + u) * m0 + (3 * u2 - 2 * u3) * b + (u3 - u2) * m1;
	}

	private static float slope(float[][] k, int i, int c) {
		if (i == 0 || i == k.length - 1) {
			return 0f;
		}
		float l = (k[i][c] - k[i - 1][c]) / (k[i][0] - k[i - 1][0]), r = (k[i + 1][c] - k[i][c]) / (k[i + 1][0] - k[i][0]);
		return l * r <= 0f ? 0f : 2f * l * r / (l + r); // monotone: never past a key
	}

	static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

	/** The body's blocks at this moment, model at rest -> spot frame. */
	final Matrix4f[] seg = new Matrix4f[Seg.values().length];
	/** What it climbs off, set before {@link #solve}. */
	Outfit outfit = Outfit.DOG;
	private float t;
	private boolean mirror;
	/** The size of the arm being posed: a small animal's first arm is a small one. */
	private float armSize = 1f, nearSize = 1f;
	/** Somebody sits on it, whose middle is here: plates keep under their legs. */
	private boolean rider;
	private float seat;

	/**
	 * {@code on}: the animal's points. {@code tick}: of the full show. {@code left}: it gets up on its left. {@code dog}: its middle, from the spot, not mirrored.
	 * {@code hand, near, far}: the ground there, from the spot. {@code rest}: the standing pose it ends in -- right arm x, z, left arm x, z,
	 * head x, y in degrees.
	 */
	void solve(PetClimb.Points on, float tick, boolean left, Vector3f dog, float hand, float near, float far, float[] rest) {
		t = tick;
		mirror = left;
		rider = on.out() > 0f;
		seat = dog.x;
		PetClimb.Points dogs = PetClimb.Points.DOG;
		float up = on.back() - dogs.back(), ahead = on.shoulderFwd() - dogs.shoulderFwd(), gone = smooth((t - 30.5f) / 5f); // (gone: the hand lets go)
		float off = smooth((t - 15f) / 20f), dy = (dog.y + up) * (1f - off); // on the animal's own height first, on the ground's at last
		float side = (left ? -dog.x : dog.x) * (1f - off) - PetClimb.BESIDE * off + on.out() * (1f - off), back = (dog.z - ahead) * (1f - off);
		Vector3f hip = new Vector3f(at(BODY, 1, t) + side, at(BODY, 2, t) + dy, at(BODY, 3, t) + back);
		float down = smooth((t - 10f) / 4.5f) * (1f - smooth((t - 30f) / 6f));
		hip.y += Math.max(-0.12f, Math.min(1.1f, hand - dog.y - (on.onBack() ? up : 0f))) * down * (1f - off) * 0.6f;
		Quaternionf body = new Quaternionf().rotateY(rad(at(BODY, 6, t))).rotateZ(-rad(at(BODY, 5, t))).rotateX(-rad(at(BODY, 4, t)));
		float hx = at(HEAD, 1, t), hy = at(HEAD, 2, t), done = smooth((t - 39f) / 6f);
		put(Seg.TORSO, hip, body, 0f, 12f, 0f);
		float big = on.arm(), size = lerp(smooth((t - 16f) / 9f), big, 1f), rooted = on.root() > 0f ? 1f - smooth((t - 14.5f) / 8f) : 0f;
		if (rooted > 0f) { // the arm grows out of its side, as on the dog but as big as this one is; the body comes to that shoulder first
			Vector3f s = point(Seg.TORSO, 6f, 22f, 0f), d = new Vector3f(s).sub(hip).add(at(BODY, 1, t), at(BODY, 2, t), at(BODY, 3, t)); // (on the dog)
			Vector3f to = new Vector3f(handSide(dog) + on.root() + (d.x - ROOT) * big, dog.y + d.y * big, dog.z + (d.z + dogs.shoulderFwd()) * big - on.shoulderFwd());
			hip.add(to.sub(s).mul(rooted));
			put(Seg.TORSO, hip, body, 0f, 12f, 0f);
		}
		Quaternionf head = new Quaternionf(body).rotateY(-rad(lerp(done, hy, mirror ? -rest[5] : rest[5]))).rotateX(-rad(lerp(done, hx, rest[4])));
		put(Seg.HEAD, point(Seg.TORSO, 0f, 24f, 0f), head, 0f, 24f, 0f);

		float plant = at(NEAR, 4, t);
		float nx = at(NEAR, 1, t), nz = at(NEAR, 3, t);
		Vector3f w = new Vector3f(handSide(dog) + lerp(gone, on.handSide() + (nx - dogs.handSide()) * big, nx + on.beside() - dogs.beside()), at(NEAR, 2, t) * lerp(gone, big, 1f),
				dog.z + lerp(gone, (nz + dogs.handFwd()) * big - on.handFwd(), nz));
		w.y += lerp(plant, on.root() > 0f ? dog.y * (1f - off) : dy, hand) + plant * 2f * PX * SIZE * size;
		armSize = nearSize = size;
		arm(true, w, plant, done, rest);
		armSize = 1f;
		w.set(at(FAR, 1, t) + side, at(FAR, 2, t) + dy, at(FAR, 3, t) + back);
		arm(false, w, 0f, done, rest);
		leg(true, at(NEAR_FOOT, 1, t) - PetClimb.BESIDE, at(NEAR_FOOT, 2, t) + near, at(NEAR_FOOT, 3, t), done);
		leg(false, at(FAR_FOOT, 1, t) - PetClimb.BESIDE, at(FAR_FOOT, 2, t) + far, at(FAR_FOOT, 3, t), done);
		if (mirror) {
			mirrored();
		}
	}

	private void mirrored() {
		for (Seg s : Seg.values()) {
			if (s.ordinal() < s.other().ordinal() || s == s.other()) {
				Matrix4f m = flip(seg[s.ordinal()]), o = flip(seg[s.other().ordinal()]);
				seg[s.ordinal()] = o;
				seg[s.other().ordinal()] = m;
			}
		}
	}

	/** The hand is put down once and stays there, whatever the body does. */
	private float handSide(Vector3f dog) {
		return mirror ? -dog.x : dog.x;
	}

	/** Seen in a mirror across x = 0. */
	private static Matrix4f flip(Matrix4f m) {
		return new Matrix4f().scaling(-1f, 1f, 1f).mul(m).scale(-1f, 1f, 1f);
	}

	private void arm(boolean right, Vector3f wrist, float plant, float done, float[] rest) {
		arm(right, wrist, plant, done, rest, seg[Seg.TORSO.ordinal()].normal(new Matrix3f()).transform(new Vector3f(right ? 0.75f : -0.75f, 0.1f, 0.8f)).normalize());
	}

	/** {@code pole}: where its elbow points. */
	private void arm(boolean right, Vector3f wrist, float plant, float done, float[] rest, Vector3f pole) {
		float x = right ? 6f : -6f;
		Vector3f s = point(Seg.TORSO, x, 22f, 0f);
		Matrix3f body = seg[Seg.TORSO.ordinal()].normal(new Matrix3f());
		float g = armSize;
		Vector3f[] j = bend(s, wrist, 4.5f * PX * SIZE * g, 3.5f * PX * SIZE * g, pole);
		Seg u = right ? Seg.R_UPPER : Seg.L_UPPER, f = right ? Seg.R_FORE : Seg.L_FORE, h = right ? Seg.R_HAND : Seg.L_HAND;
		Quaternionf qu = along(s, j[0], pole, true), qf = along(j[0], j[1], pole, true);
		Quaternionf qh = new Quaternionf(qf).slerp(new Quaternionf().rotateY(right ? -0.35f : 0.35f), plant);
		if (done > 0f) { // into the plain standing pose, the entity's own channels
			boolean r = right != mirror;
			float ax = rest[r ? 0 : 2], az = r ? rest[1] : -rest[3];
			Quaternionf q = new Quaternionf(body.getUnnormalizedRotation(new Quaternionf())).rotateZ(right ? rad(az) : -rad(az)).rotateX(rad(-ax));
			Vector3f p = q.transform(new Vector3f(right ? PX : -PX, -4.5f * PX, 0f)).mul(SIZE).add(point(Seg.TORSO, right ? 5f : -5f, 22f, 0f));
			Vector3f p2 = q.transform(new Vector3f(right ? PX : -PX, -8f * PX, 0f)).mul(SIZE).add(point(Seg.TORSO, right ? 5f : -5f, 22f, 0f));
			Vector3f p0 = q.transform(new Vector3f(right ? PX : -PX, 0f, 0f)).mul(SIZE).add(point(Seg.TORSO, right ? 5f : -5f, 22f, 0f));
			s.lerp(p0, done);
			j[0].lerp(p, done);
			j[1].lerp(p2, done);
			qu.slerp(q, done);
			qf.slerp(q, done);
			qh.slerp(q, done);
		}
		put(u, s, qu, x, 22f, 0f, g);
		put(f, j[0], qf, x, 17.5f, 0f, g);
		put(h, j[1], qh, x, 14f, 0f, g);
	}

	private void leg(boolean right, float fx, float fy, float fz, float done) {
		leg(right, fx, fy, fz, done, smooth(1f - fy * 6f) * 0.92f + 0.08f * done, false);
	}

	/** {@code flat}: how flat its foot is on the ground (0: straight on from the shin). {@code knee}: the shin turns with the thigh, however far it bends. */
	private void leg(boolean right, float fx, float fy, float fz, float done, float flat, boolean knee) {
		float x = right ? 2.1f : -2.1f;
		Vector3f s = point(Seg.TORSO, x, 12f, 0f), ankle = new Vector3f(fx, fy + 2f * PX * SIZE, fz);
		Vector3f pole = new Vector3f(right ? 0.25f : -0.1f, 0.15f, -1f).normalize();
		Vector3f[] j = bend(s, ankle, 6f * PX * SIZE, 4f * PX * SIZE, pole);
		Quaternionf qt = along(s, j[0], pole, false), qs = along(j[0], j[1], knee ? qt.transform(new Vector3f(1f, 0f, 0f)).cross(new Vector3f(j[1]).sub(j[0])) : pole, false);
		Quaternionf qf = new Quaternionf(qs).slerp(new Quaternionf(), flat);
		qt.slerp(new Quaternionf(), done);
		qs.slerp(new Quaternionf(), done);
		put(right ? Seg.R_THIGH : Seg.L_THIGH, s, qt, x, 12f, 0f);
		put(right ? Seg.R_SHIN : Seg.L_SHIN, j[0], qs, x, 6f, 0f);
		put(right ? Seg.R_FOOT : Seg.L_FOOT, j[1], qf, x, 2f, 0f);
	}

	/** Two bones from {@code s} towards {@code to}: the joint between them and where the end gets to. */
	private static Vector3f[] bend(Vector3f s, Vector3f to, float a, float b, Vector3f pole) {
		Vector3f d = new Vector3f(to).sub(s);
		float len = Math.max(1.0e-3f, d.length()), r = Math.max(Math.abs(a - b) + 1.0e-3f, Math.min(a + b - 1.0e-3f, len));
		d.div(len);
		float along = (a * a - b * b + r * r) / (2f * r), out = (float) Math.sqrt(Math.max(0f, a * a - along * along));
		Vector3f side = new Vector3f(pole).sub(new Vector3f(d).mul(pole.dot(d)));
		if (side.lengthSquared() < 1.0e-6f) {
			side.set(0f, 0f, 1f);
		}
		side.normalize();
		return new Vector3f[] { new Vector3f(s).add(new Vector3f(d).mul(along)).add(side.mul(out)), new Vector3f(s).add(d.mul(r)) };
	}

	/** A limb that hangs down at rest, turned to run from {@code a} to {@code b}; its joint bends out towards {@code pole}. */
	private static Quaternionf along(Vector3f a, Vector3f b, Vector3f pole, boolean arm) {
		Vector3f d = new Vector3f(b).sub(a).normalize();
		Vector3f x = arm ? new Vector3f(pole).cross(d) : new Vector3f(d).cross(pole);
		x.normalize();
		Vector3f y = new Vector3f(d).negate(), z = new Vector3f(x).cross(y);
		return new Matrix3f(x, y, z).getNormalizedRotation(new Quaternionf());
	}

	/** Block {@code s} with its joint (px, at rest) at {@code p}. */
	private void put(Seg s, Vector3f p, Quaternionf q, float jx, float jy, float jz) {
		put(s, p, q, jx, jy, jz, 1f);
	}

	private void put(Seg s, Vector3f p, Quaternionf q, float jx, float jy, float jz, float size) {
		seg[s.ordinal()] = new Matrix4f().translation(p).rotate(q).scale(SIZE * size).translate(-jx * PX, -jy * PX, -jz * PX);
	}

	private Vector3f point(Seg s, float x, float y, float z) {
		return seg[s.ordinal()].transformPosition(new Vector3f(x * PX, y * PX, z * PX));
	}

	private static float rad(float deg) {
		return deg * ((float) Math.PI / 180f);
	}

	private static float lerp(float k, float a, float b) {
		return a + (b - a) * k;
	}

	// ------------------------------------------------------------------ the plates

	/** 0 = still on the dog, 1 = home. */
	float way(Piece p) {
		return Math.max(0f, Math.min(1f, (t - outfit.start(p)) / (outfit.start(p) < 10f ? ARM_FLIGHT : FLIGHT)));
	}

	Cell cell(Piece p) {
		return mirror ? p.mirror() : p.cell();
	}

	/** The dog's limb / side this piece's plates are on. */
	static int limb(Piece p, boolean left) {
		return p.limb() < 0 ? 0 : left ? p.limb() ^ 1 : p.limb();
	}

	static String part(Piece p, boolean left) {
		return p.part().endsWith("_") ? p.part() + (limb(p, left) == 0 ? "R" : "L") : p.part();
	}

	/** Out: how the dog's plates move, bone space (px / 16) -> spot frame. */
	final Matrix4f dogSide = new Matrix4f();
	/** Out: the suit's block, model at rest -> spot frame. */
	final Matrix4f suitSide = new Matrix4f();

	/** Where piece {@code p} is, its lead plate {@code lead} at {@code bone} on the dog (bone space -> spot frame), {@code out} its outer side there. */
	void fly(Piece p, IronManBoxes.Box lead, Matrix4f bone, Vector3f out) {
		float w = way(p);
		Cell c = cell(p);
		Matrix4f home = seg[c.seg().ordinal()];
		if (outfit.visor && c.seg() == Seg.HEAD && c.nz() < 0) { // up on its hinge at the temples till the rest of the head is there
			home = new Matrix4f(home).translate(0f, 29f * PX, -1.5f * PX).rotateX(rad(75f) * (1f - smooth((t - VISOR_SHUTS) / (PetClimb.FACE - VISOR_SHUTS)))).translate(0f, -29f * PX, 1.5f * PX);
		}
		if (w >= 1f) {
			suitSide.set(home);
			return;
		}
		float k = smooth(w) * 0.6f + w * w * 0.4f; // off slowly, home hard
		// the dog's plate: middle, half sizes, and a frame with z out of it and x along its long side
		Vector3f dc = new Vector3f(lead.x0() + lead.x1(), lead.y0() + lead.y1(), lead.z0() + lead.z1()).mul(0.5f * PX);
		float[] dh = { (lead.x1() - lead.x0()) * 0.5f * PX, (lead.y1() - lead.y0()) * 0.5f * PX, (lead.z1() - lead.z0()) * 0.5f * PX };
		int dn = Math.abs(out.x) > 0.5f ? 0 : Math.abs(out.y) > 0.5f ? 1 : 2;
		Matrix3f df = frame(dn, dn == 0 ? out.x : dn == 1 ? out.y : out.z, dh);
		float[] s = c.solid();
		Vector3f sc = new Vector3f(s[0] + s[3], s[1] + s[4], s[2] + s[5]).mul(0.5f);
		float[] sh = { (s[3] - s[0]) * 0.5f, (s[4] - s[1]) * 0.5f, (s[5] - s[2]) * 0.5f };
		Matrix3f sf = frame(2, c.nz(), sh);
		float[] dsize = sizes(df, dh), ssize = sizes(sf, sh);
		float dogScale = bone.getScale(new Vector3f()).x, suitScale = SIZE * (p.cell().seg().name().startsWith("R_") && p.cell().seg().ordinal() <= Seg.R_HAND.ordinal() ? nearSize : 1f);

		Quaternionf qd = turn(bone, df), qs = turn(home, sf);
		if (qd.dot(qs) < 0f) {
			qs.set(-qs.x, -qs.y, -qs.z, -qs.w);
		}
		Quaternionf half = new Quaternionf(qs).rotateZ((float) Math.PI); // either way round will do: the nearer
		if (Math.abs(qd.dot(half)) > Math.abs(qd.dot(qs)) + 0.05f) {
			qs.set(half);
			sf.rotateZ((float) Math.PI);
		}
		Quaternionf q = new Quaternionf(qd).slerp(qs, smooth(k * 1.15f)).rotateX((float) Math.PI * smooth((k - 0.12f) / 0.76f));

		// the seam between the two: the dog's plate on its outer side, the suit's on the other
		Vector3f from = bone.transformPosition(new Vector3f(dc).sub(df.getColumn(2, new Vector3f()).mul(dsize[2])));
		Vector3f to = home.transformPosition(new Vector3f(sc).sub(sf.getColumn(2, new Vector3f()).mul(ssize[2])));
		Vector3f via = seg[(p.viaHip() || c.seg().ordinal() < 2 ? Seg.TORSO : c.seg().name().startsWith("R") ? Seg.R_UPPER : Seg.L_UPPER).ordinal()]
				.transformPosition(new Vector3f(mirror ? -p.cx() : p.cx(), p.cy(), p.cz()));
		if (c.nz() < 0 && c.seg() == Seg.HEAD) { // the faceplate comes at the helmet from ahead
			via = home.transformPosition(new Vector3f(sc).add(0f, 1.5f * PX, -5f * PX));
		} else {
			via.lerp(new Vector3f(from).lerp(to, 0.5f), 0.45f); // (only part of the way round)
		}
		Vector3f lift = bone.transformDirection(new Vector3f(out)).normalize().mul(0.10f * (float) Math.sin(Math.PI * Math.min(1f, k * 1.6f)));
		if (rider) {
			float side = mirror ? -1f : 1f;
			if (from.y > via.y && c.seg() != Seg.HEAD) { // down through where it lay, and out to the side below them
				via.set(Math.max((from.x - seat) * side, 0.3f) * side + seat, Math.min(via.y, from.y - 0.45f), via.z);
				lift.zero();
			} else if (c.seg() == Seg.HEAD) {
				via.z = Math.min(via.z, from.z);
			}
		}
		float a = (1f - k) * (1f - k), b = 2f * k * (1f - k), e = k * k;
		Vector3f o = new Vector3f(from).mul(a).add(new Vector3f(via).mul(b)).add(new Vector3f(to).mul(e)).add(lift);

		float grown = c.seg() == Seg.HEAD ? k * k * k : k * k * (1.6f - 0.6f * k); // (no second head beside the first)
		float gx = lerp(grown, dsize[0] * dogScale, ssize[0] * suitScale), gy = lerp(grown, dsize[1] * dogScale, ssize[1] * suitScale);
		if (rider) { // small on its way past their legs
			float fold = 1f - 0.6f * smooth(k * 4f) * smooth((1f - k) * 2f);
			gx *= fold;
			gy *= fold;
		}
		float thick = smooth((1f - k) * 1.6f) * dogScale, suitThick = smooth(k * 1.6f) * suitScale;
		Matrix4f slab = new Matrix4f().translation(o).rotate(q);
		dogSide.set(slab).scale(gx / dsize[0], gy / dsize[1], Math.max(0.02f, thick)).translate(0f, 0f, dsize[2]).mul(inverse(df, dc));
		suitSide.set(slab).rotateX((float) Math.PI).scale(gx / ssize[0], gy / ssize[1], Math.max(0.02f, suitThick)).translate(0f, 0f, ssize[2]).mul(inverse(sf, sc));
	}

	private static Matrix4f inverse(Matrix3f f, Vector3f c) {
		return new Matrix4f(new Matrix3f(f).transpose()).translate(-c.x, -c.y, -c.z);
	}

	private static Quaternionf turn(Matrix4f m, Matrix3f f) {
		return m.getNormalizedRotation(new Quaternionf()).mul(f.getNormalizedRotation(new Quaternionf()));
	}

	/** Axes of a box as columns: z out along axis {@code n} ({@code sign}), x along the longer of the other two. */
	private static Matrix3f frame(int n, float sign, float[] h) {
		int u = n == 0 ? 1 : 0, v = n == 2 ? 1 : 2;
		if (h[v] > h[u]) {
			int s = u;
			u = v;
			v = s;
		}
		Vector3f z = axis(n).mul(Math.signum(sign)), x = axis(u), y = new Vector3f(z).cross(x);
		return new Matrix3f(x, y, z);
	}

	private static Vector3f axis(int i) {
		return new Vector3f(i == 0 ? 1f : 0f, i == 1 ? 1f : 0f, i == 2 ? 1f : 0f);
	}

	private static float[] sizes(Matrix3f f, float[] h) {
		float[] r = new float[3];
		for (int i = 0; i < 3; i++) {
			Vector3f c = f.getColumn(i, new Vector3f());
			r[i] = Math.abs(c.x) * h[0] + Math.abs(c.y) * h[1] + Math.abs(c.z) * h[2];
		}
		return r;
	}

	/** px, about the middle of the wolf's own boxes. */
	private static float[] middle(WolfArmorPlates.Bone bone) {
		return switch (bone) {
			case HEAD -> new float[] { 1f, 0f, 0f };
			case MANE -> new float[] { 1f, 0f, 0.5f };
			case BODY -> new float[] { 0f, 2.5f, 0f };
			case LEG -> new float[] { 1f, 4f, 0f };
			case TAIL -> new float[] { 1f, 4f, 0f };
			case EMITTER -> new float[] { 0f, 1f, 0f };
		};
	}

	/** Which side of a plate is its outside: across its thinnest side, away from {@code mid}, the middle of its bone. */
	private static Vector3f facing(WolfArmorPlates.Plate p, float[] mid) {
		IronManBoxes.Box b = p.box();
		float[] c = { (b.x0() + b.x1()) * 0.5f - mid[0], (b.y0() + b.y1()) * 0.5f - mid[1], (b.z0() + b.z1()) * 0.5f - mid[2] };
		float[] h = { b.x1() - b.x0(), b.y1() - b.y0(), b.z1() - b.z0() };
		int n = 0;
		for (int i = 1; i < 3; i++) {
			if (h[i] < h[n]) {
				n = i;
			}
		}
		float s = Math.abs(c[n]) < 0.05f ? n == 2 ? -1f : 1f : Math.signum(c[n]);
		return axis(n).mul(s);
	}

	// ------------------------------------------------------------------ climbing ON

	/*
	 * The other way: a whole suit beside the animal goes down on one knee, lays its near arm over the animal's back and goes over along that arm.
	 * Not the climb off backwards: other blocks become other plates, and every plate slides -- up its own body, down the arm, turns over on the
	 * hand like a card and slides on round the animal, always along a surface, never through the air. Blocks leave from the ends of the body in,
	 * so what is left always hangs together, on the arm; the hand folds down into the emitters under it last.
	 * A frame: solveOn, then hull with every plate's bone, then flyOn for each piece of ON with 0 < wayOn < 1.
	 */

	/** One of the same {@link Piece}s (its plates), but the block of the suit it comes out of here. {@code side}: 1 round the near side, -1 the far one. */
	record On(Piece plates, Cell cell, Cell mirror, float start, float time, int side) {
	}

	/** In the order they go. */
	static final List<On> ON = new ArrayList<>();

	private static void on(Seg s, boolean topFirst, float start, float every, float time, Object... plates) {
		onRows(s, topFirst, -99f, 99f, start, every, time, plates);
	}

	/** The blocks of {@code s} between y0 and y1 px, row by row, become these plates: part, limb, first box, side; ... */
	private static void onRows(Seg s, boolean topFirst, float y0, float y1, float start, float every, float time, Object... plates) {
		List<Cell> cells = new ArrayList<>();
		for (Piece p : PIECES) {
			if (p.cell().seg() == s && p.cell().y0() >= y0 * PX && p.cell().y0() < y1 * PX) {
				cells.add(p.cell());
			}
		}
		if (s == Seg.HEAD) { // crown, far side, behind, face, and the side the arm is on
			cells = new ArrayList<>(List.of(cells.get(4), cells.get(0), cells.get(3), cells.get(2), cells.get(5), cells.get(1)));
		} else if (s == Seg.TORSO && y0 > 0f) { // from the free shoulder to the one that holds on
			cells.sort((a, b) -> a.x0() != b.x0() ? Float.compare(b.x0(), a.x0()) : Float.compare(a.y0(), b.y0()));
		} else {
			cells.sort((a, b) -> a.y0() != b.y0() ? Float.compare(a.y0(), b.y0()) * (topFirst ? -1 : 1) : Float.compare(b.x0(), a.x0()));
		}
		if (cells.size() * 4 != plates.length) {
			throw new IllegalStateException(s + ": " + cells.size() + " blocks");
		}
		for (int i = 0; i < cells.size(); i++) {
			String part = (String) plates[i * 4];
			int limb = (Integer) plates[i * 4 + 1], box = (Integer) plates[i * 4 + 2];
			Piece of = PIECES.stream().filter(p -> p.part().equals(part) && p.limb() == limb && p.boxes()[0] == box).findFirst().orElseThrow();
			if (ON.stream().anyMatch(o -> o.plates() == of)) {
				throw new IllegalStateException(part + " twice");
			}
			ON.add(new On(of, cells.get(i), cells.get(i).mirrored(), start + every * i, time, (Integer) plates[i * 4 + 3]));
		}
	}

	static {
		// chest and back, out of the arm that has nothing to do
		on(Seg.R_HAND, false, 15.6f, 0.6f, 10.5f, "BACK_1", -1, 0, 1, "CHEST", -1, 0, -1);
		on(Seg.R_FORE, false, 16.8f, 0.6f, 10f, "BACK_1", -1, 1, 1, "CHEST", -1, 1, -1);
		on(Seg.R_UPPER, false, 18f, 0.6f, 9.5f, "COLLAR", -1, 0, 1, "BACK_1", -1, 3, -1, "BACK_1", -1, 2, 1, "BACK_2", -1, 0, 1);
		// the rest of the back, out of the legs from the feet up: it hangs on the arm by then
		on(Seg.R_FOOT, false, 20f, 0.6f, 11f, "BACK_3", -1, 2, 1);
		on(Seg.R_SHIN, false, 20.6f, 0.6f, 11f, "BACK_2", -1, 1, 1, "BACK_2", -1, 3, -1, "BACK_2", -1, 2, 1);
		on(Seg.R_THIGH, false, 22.4f, 0.6f, 10f, "BACK_3", -1, 3, 1, "BACK_3", -1, 0, -1);
		on(Seg.L_FOOT, false, 23.2f, 0.6f, 11f, "BACK_3", -1, 4, 1);
		on(Seg.L_SHIN, false, 23.8f, 0.6f, 10.5f, "BACK_3", -1, 1, -1, "SHOULDER_", 1, 0, -1, "SHOULDER_", 0, 0, 1);
		on(Seg.L_THIGH, false, 25.6f, 0.6f, 9.5f, "SHOULDER_", 1, 1, -1, "SHOULDER_", 0, 1, 1);
		// its sides, out of the belly
		onRows(Seg.TORSO, false, 0f, 17.5f, 27f, 0.5f, 9f, "FLANK_", 1, 0, -1, "FLANK_", 0, 0, 1, "FLANK_", 1, 1, -1, "FLANK_", 0, 1, 1,
				"FLANK_", 1, 2, -1, "FLANK_", 0, 2, 1, "FLANK_", 1, 3, -1, "FLANK_", 0, 3, 1);
		// legs and tail, out of the head and the chest
		on(Seg.HEAD, true, 29.5f, 0.6f, 9.5f, "GUARD", 1, 0, -1, "GUARD", 0, 0, 1, "GUARD", 3, 0, -1, "GUARD", 3, 1, -1, "GUARD", 2, 0, 1, "GUARD", 2, 1, 1);
		onRows(Seg.TORSO, false, 17.5f, 99f, 33.2f, 0.5f, 9f, "BOOT", 1, 0, -1, "BOOT", 0, 0, 1, "BOOT", 3, 0, -1, "BOOT", 0, 1, 1,
				"BOOT", 2, 0, 1, "BOOT", 2, 1, 1, "TAIL", -1, 0, 1, "TAIL", -1, 1, 1);
		// the head, out of the arm that held on, and its hand is the last of it
		on(Seg.L_UPPER, true, 37.8f, 0.6f, 7.5f, "HELMET", -1, 0, 1, "HELMET", -1, 5, -1, "HELMET", -1, 3, 1, "HELMET", -1, 2, 1);
		on(Seg.L_FORE, true, 40.4f, 0.7f, 6.5f, "HELMET", -1, 1, 1, "FACE", -1, 0, 1);
		on(Seg.L_HAND, true, 42.8f, 1.6f, 4.8f, "EMITTER", 1, 0, -1, "EMITTER", 0, 0, 1);
	}

	/** As BODY, NEAR_FOOT ... above, but the side is from the spot itself: the suit starts standing there. (R is the arm and leg away from the animal.) */
	private static final float[][] ON_BODY = {
			{ 0f, 0f, 0.703125f, 0f, 0f, 0f, 0f }, { 2f, 0f, 0.703125f, 0f, 0f, 0f, 0f }, { 7f, -0.02f, 0.60f, -0.03f, 14f, -4f, 8f },
			{ 12.5f, -0.05f, 0.455f, -0.05f, 6f, -3f, 12f }, { 15f, -0.06f, 0.47f, -0.05f, 6f, -8f, 12f }, { 22f, -0.06f, 0.47f, -0.05f, 7f, -8f, 12f },
			{ 27f, -0.05f, 0.52f, -0.06f, 9f, -10f, 11f }, { 33f, -0.03f, 0.57f, -0.07f, 9f, -10f, 9f }, { 39f, 0.02f, 0.50f, -0.08f, 6f, -6f, 6f }, { 50f, 0.02f, 0.48f, -0.08f, 6f, -5f, 6f } };
	private static final float[][] ON_HEAD = { { 0f, 0f, 0f }, { 4f, 8f, 38f }, { 12f, 14f, 34f }, { 24f, 14f, 26f }, { 50f, 14f, 26f } };
	/** The wrist of the arm that holds on, across from the animal's middle and up from its back: up, over, down -- and up a little as the plates slide in under it. */
	private static final float[][] ON_HOLD = { { 0f, 0.49f, -0.05f, -0.02f }, { 7f, 0.38f, 0.16f, -0.26f }, { 11f, 0.02f, 0.36f, -0.20f }, { 14.5f, -0.11f, 0.165f, -0.12f },
			{ 17f, -0.11f, 0.165f, -0.12f }, { 24f, -0.11f, 0.215f, -0.12f }, { 41f, -0.11f, 0.215f, -0.12f }, { 46f, -0.11f, 0.18f, -0.12f }, { 50f, -0.11f, 0.18f, -0.12f } };
	private static final float[][] ON_FREE = { { 0f, 0.36f, 0.80f, 0f }, { 6f, 0.44f, 0.70f, -0.12f }, { 13f, 0.38f, 0.56f, -0.20f }, { 50f, 0.38f, 0.60f, -0.20f } };
	private static final float[][] ON_KNEEL = { { 0f, 0.125f, 0f, 0f, 1f }, { 3f, 0.125f, 0f, 0f, 1f }, { 7f, 0.13f, 0.06f, 0.16f, 0.4f }, { 11.5f, 0.13f, 0.01f, 0.27f, 0f }, { 50f, 0.13f, 0.01f, 0.27f, 0f } };
	private static final float[][] ON_STEP = { { 0f, -0.125f, 0f, 0f, 1f }, { 3f, -0.125f, 0f, 0f, 1f }, { 6f, -0.15f, 0.07f, -0.18f, 1f }, { 9.5f, -0.19f, 0f, -0.33f, 1f }, { 50f, -0.19f, 0f, -0.33f, 1f } };
	/** The animal looks round at it: how far its head is turned to the suit, and up, in degrees. */
	private static final float[][] ON_LOOK = { { 0f, 0f, 0f }, { 3f, 0f, 0f }, { 8f, 38f, -14f }, { 13f, 38f, -6f }, { 17f, 36f, -4f }, { 33f, 34f, -4f }, { 40f, 0f, 0f }, { 50f, 0f, 0f } };

	static float lookSide(float tick) {
		return at(ON_LOOK, 1, tick);
	}

	static float lookUp(float tick) {
		return at(ON_LOOK, 2, tick);
	}

	/** The body at {@code tick} of climbing on; the arguments as for {@link #solve}. {@code rest}: the pose it stood in. */
	void solveOn(PetClimb.Points on, float tick, boolean left, Vector3f dog, float near, float far, float[] rest) {
		t = tick;
		mirror = left;
		float side = left ? -dog.x : dog.x, up = on.back() + dog.y - PetClimb.Points.DOG.back(), stood = 1f - smooth((t - 3f) / 6f);
		float fwd = dog.z - on.shoulderFwd() + PetClimb.Points.DOG.shoulderFwd(), down = 1f - stood;
		Vector3f hip = new Vector3f(at(ON_BODY, 1, t) + (side + PetClimb.BESIDE) * smooth((t - 27f) / 10f), at(ON_BODY, 2, t) + Math.max(-0.15f, Math.min(0.24f, up)) * down, at(ON_BODY, 3, t));
		Quaternionf body = new Quaternionf().rotateY(rad(at(ON_BODY, 6, t))).rotateZ(-rad(at(ON_BODY, 5, t))).rotateX(-rad(at(ON_BODY, 4, t)));
		put(Seg.TORSO, hip, body, 0f, 12f, 0f);
		Quaternionf head = new Quaternionf(body).rotateY(rad(lerp(stood, at(ON_HEAD, 2, t), mirror ? rest[5] : -rest[5]))).rotateX(-rad(lerp(stood, at(ON_HEAD, 1, t), rest[4])));
		put(Seg.HEAD, point(Seg.TORSO, 0f, 24f, 0f), head, 0f, 24f, 0f);
		Vector3f w = new Vector3f(at(ON_FREE, 1, t), at(ON_FREE, 2, t), at(ON_FREE, 3, t));
		arm(true, w, 0f, stood, rest);
		w.set(side + at(ON_HOLD, 1, t), dog.y + on.back() + at(ON_HOLD, 2, t), fwd + at(ON_HOLD, 3, t));
		float over = smooth((t - 7f) / 7f);
		arm(false, w, 0f, stood, rest, new Vector3f(-0.6f * (1f - over), 0.2f + 0.8f * over, 0.8f * (1f - over) + 0.1f).normalize());
		leg(true, at(ON_KNEEL, 1, t), at(ON_KNEEL, 2, t) + near, at(ON_KNEEL, 3, t), stood, at(ON_KNEEL, 4, t), true);
		leg(false, at(ON_STEP, 1, t), at(ON_STEP, 2, t) + far, at(ON_STEP, 3, t), stood, at(ON_STEP, 4, t), true);
		if (mirror) {
			mirrored();
		}
	}

	/** 0 = still on the suit, 1 = on the animal. */
	float wayOn(On p) {
		return Math.max(0f, Math.min(1f, (t - p.start()) / p.time()));
	}

	Cell cell(On p) {
		return mirror ? p.mirror() : p.cell();
	}

	// the animal's trunk: front and hind {middle x, half width, top, bottom, middle z}, how far it goes ahead and back
	private final float[][] trunk = new float[2][];
	private float ahead, behind;
	private Matrix4f skull;
	private IronManBoxes.Box skullBox;
	/** Which way round a piece's two faces were taken when it left: -1 not yet. */
	private final int[] roundSuit = new int[50], roundDog = new int[50];

	/** How big the animal is, from where its plates go: {@code bones} by {@link Piece#index()}, bone space -> spot frame. */
	void hull(Outfit outfit, Matrix4f[] bones) {
		Vector3f v = new Vector3f();
		ahead = 99f;
		behind = -99f;
		for (int end = 0; end < 2; end++) {
			float[] lo = { 99f, 99f, 99f }, hi = { -99f, -99f, -99f };
			for (Piece p : PIECES) {
				boolean mine = end == 0 ? p.part().equals("BACK_1") || p.part().equals("SHOULDER_") : p.part().equals("BACK_3") || p.part().equals("FLANK_");
				boolean chest = end == 0 && p.part().equals("CHEST");
				if (!mine && !chest) {
					continue;
				}
				for (WolfArmorPlates.Plate q : outfit.plates(p, mirror)) {
					IronManBoxes.Box b = q.box();
					for (int i = 0; i < 8; i++) {
						bones[p.index()].transformPosition(((i & 1) == 0 ? b.x0() : b.x1()) * PX, ((i & 2) == 0 ? b.y0() : b.y1()) * PX, ((i & 4) == 0 ? b.z0() : b.z1()) * PX, v);
						ahead = Math.min(ahead, v.z);
						behind = Math.max(behind, v.z);
						for (int k = 0; k < 3 && mine; k++) {
							lo[k] = Math.min(lo[k], v.get(k));
							hi[k] = Math.max(hi[k], v.get(k));
						}
					}
				}
			}
			trunk[end] = new float[] { (lo[0] + hi[0]) * 0.5f, (hi[0] - lo[0]) * 0.5f, hi[1], lo[1], (lo[2] + hi[2]) * 0.5f };
		}
		for (Piece p : PIECES) {
			if (p.part().equals("HELMET") && p.boxes()[0] == 0) {
				skull = bones[p.index()];
				skullBox = outfit.plates(p, mirror).get(0).box();
			}
		}
	}

	// the way of one piece: points of a surface and which way that faces there
	private final List<Vector3f> path = new ArrayList<>(), faces = new ArrayList<>();
	private float[] far = new float[0];

	private void step(Vector3f p, Vector3f n) {
		path.add(p);
		faces.add(n.normalize());
	}

	/** A point over the suit's own body, px at rest, and its outside there. */
	private void body(Seg s, float x, float y, float z, float nx, float ny, float nz) {
		float m = mirror ? -1f : 1f;
		Matrix4f at = seg[(mirror ? s.other() : s).ordinal()];
		step(at.transformPosition(new Vector3f(m * x * PX, y * PX, z * PX)), at.transformDirection(new Vector3f(m * nx, ny, nz)));
	}

	/** A point round the trunk at {@code z}: {@code x} -1 (far) .. 1 (near), {@code y} -1 (belly) .. 1 (back). */
	private void round(float x, float y, float z, float nz) {
		float k = Math.max(0f, Math.min(1f, (z - trunk[0][4]) / (trunk[1][4] - trunk[0][4]))), m = mirror ? -1f : 1f;
		float mid = lerp(k, trunk[0][0], trunk[1][0]), half = lerp(k, trunk[0][1], trunk[1][1]), top = lerp(k, trunk[0][2], trunk[1][2]), low = lerp(k, trunk[0][3], trunk[1][3]);
		float air = 0.03f;
		step(new Vector3f(mid + m * x * (half + air), (top + low) * 0.5f + y * ((top - low) * 0.5f + air), z), new Vector3f(Math.abs(x) > 0.5f ? m * x : 0f, Math.abs(y) > 0.5f ? y : 0f, nz));
	}

	/** A point round the head: -1..1 across its helmet, bone space. */
	private void skull(float side, float up, float front) {
		Vector3f h = new Vector3f(skullBox.x1() - skullBox.x0(), skullBox.y1() - skullBox.y0(), skullBox.z1() - skullBox.z0()).mul(0.5f * PX);
		Vector3f c = new Vector3f(skullBox.x0() + skullBox.x1(), skullBox.y0() + skullBox.y1(), skullBox.z0() + skullBox.z1()).mul(0.5f * PX);
		float m = mirror ? 1f : -1f; // (models are x to the left, y down)
		Vector3f n = new Vector3f(m * side, -up, -front);
		step(skull.transformPosition(new Vector3f(n).mul(h.x + 0.03f, h.y + 0.03f, h.z + 0.03f).add(c)), skull.transformDirection(n));
	}

	/** The outside of a plate as it comes to the animal: what goes round a leg comes from the side, round a neck or tail from above. */
	private Vector3f comes(On p, Outfit outfit, WolfArmorPlates.Plate lead, Matrix4f bone) {
		String part = p.plates().part();
		boolean leg = part.equals("GUARD") || part.equals("BOOT");
		if (!leg && !part.equals("COLLAR") && !part.equals("TAIL") && !part.equals("EMITTER") && !(part.equals("HELMET") && p.plates().boxes()[0] == 0)) {
			return outfit.outside(lead);
		}
		Vector3f want = leg ? new Vector3f((mirror ? -1f : 1f) * p.side(), 0f, 0f) : new Vector3f(0f, 1f, 0f), best = null;
		float most = -9f;
		for (int i = 0; i < 6; i++) {
			Vector3f a = axis(i / 2).mul(i % 2 == 0 ? 1f : -1f);
			float d = bone.transformDirection(new Vector3f(a)).normalize().dot(want);
			if (d > most) {
				most = d;
				best = a;
			}
		}
		return best;
	}

	/** The whole way of {@code p}, from the outside of its block to the outside of its plate ({@code to}, facing {@code n}). @return the point where it turns over */
	private int way(On p, Vector3f from, Vector3f fromN, Vector3f to, Vector3f n) {
		path.clear();
		faces.clear();
		step(from, fromN);
		Seg s = p.cell().seg();
		int nz = p.cell().nz();
		float lane = (p.plates().index() % 3 - 1) * 0.9f, y = (p.cell().y0() + p.cell().y1()) * 0.5f / PX;
		boolean hold = s == Seg.L_UPPER || s == Seg.L_FORE || s == Seg.L_HAND;
		switch (s) {
			case R_HAND, R_FORE, R_UPPER -> {
				if (s == Seg.R_HAND) {
					body(Seg.R_FORE, 8.7f, 15.7f, 0f, 1f, 0f, 0f);
				}
				if (s != Seg.R_UPPER) {
					body(Seg.R_UPPER, 8.7f, 20f, 0f, 1f, 0f, 0f);
				}
				body(Seg.TORSO, 6.5f, 25f, 0f, 0.3f, 1f, 0f);
				body(Seg.TORSO, 2.5f, 21.5f, 3f * nz, 0f, 0.2f, nz);
				body(Seg.TORSO, -2.5f, 21.5f, 3f * nz, 0f, 0.2f, nz);
			}
			case R_FOOT, R_SHIN, R_THIGH -> {
				if (s == Seg.R_FOOT) {
					body(Seg.R_SHIN, 4.9f, 3.5f, 0f, 1f, 0f, 0f);
				}
				if (s != Seg.R_THIGH) {
					body(Seg.R_THIGH, 4.9f, 8f, 0f, 1f, 0f, 0f);
				}
				body(Seg.TORSO, 4.9f, 14f, 0f, 1f, 0f, 0f);
				body(Seg.TORSO, 1f, 17.5f, 3f * nz, 0f, 0f, nz);
				body(Seg.TORSO, -3f, 21f, 3f * nz, 0f, 0f, nz);
			}
			case L_FOOT, L_SHIN, L_THIGH -> {
				if (s == Seg.L_FOOT) {
					body(Seg.L_SHIN, -2.1f + lane, 4f, -3f, 0f, 0f, -1f);
				}
				if (s != Seg.L_THIGH) {
					body(Seg.L_THIGH, -2.1f + lane, 8f, -3f, 0f, 0f, -1f);
				}
				body(Seg.TORSO, -2f + lane, 14f, -3f, 0f, 0f, -1f);
				body(Seg.TORSO, -3f, 20.5f, -3f, 0f, 0f, -1f);
			}
			case TORSO -> {
				if (y < 18f) {
					body(Seg.TORSO, -2.8f + lane, 20f, 3f * nz, 0f, 0f, nz);
				}
			}
			case HEAD -> {
				boolean behind = p.cell().z1() > 5f * PX, crown = !behind && p.cell().y0() > 28f * PX;
				if (behind || !crown && nz > 0 && p.cell().x0() >= 0f) { // round the back of the helmet
					body(Seg.HEAD, behind ? 0f : 3f, 26f, 5.3f, 0f, 0f, 1f);
					body(Seg.HEAD, -3.5f, 26f, 5.3f, -0.3f, 0f, 1f);
				} else if (crown) {
					body(Seg.HEAD, -5.2f, 30.5f, 0f, -1f, 0.3f, 0f);
				}
				body(Seg.HEAD, -5.3f, 26f, 1.5f * nz, -1f, 0f, 0f);
			}
			default -> {
				if (nz < 0 && s != Seg.L_HAND) { // from under the arm round to the top of it
					body(s, -8.9f, y, 0f, -1f, 0f, 0f);
				}
			}
		}
		if (!hold) {
			body(Seg.TORSO, -5.5f, 25f, 0f, -0.2f, 1f, 0f);
			body(Seg.L_UPPER, -6f + lane, 20f, 3f, 0f, 0f, 1f);
		}
		if (s != Seg.L_FORE && s != Seg.L_HAND) {
			body(Seg.L_FORE, -6f + lane, 15.8f, 3f, 0f, 0f, 1f);
		}
		if (s != Seg.L_HAND) {
			body(Seg.L_HAND, -6f + lane, 13f, 3f, 0f, 0f, 1f);
		}
		int turn = path.size() - 1;
		String part = p.plates().part();
		if (part.equals("EMITTER")) {
			if (nz > 0) { // it turns over as it sinks into the hand, on to the half that is still there
				body(Seg.L_HAND, -6f, 12f, 1.2f, 0f, 0f, 1f);
			}
			step(to, n);
			return 0;
		}
		float z = path.get(turn).z, side = p.side(), off = z + Math.max(-0.24f, Math.min(0.24f, (to.z - z) * 0.6f));
		round(side * 0.3f, 1f, off, 0f);
		boolean head = part.equals("HELMET") || part.equals("FACE"), leg = part.equals("GUARD") || part.equals("BOOT");
		if (head) {
			round(0f, 1f, ahead + 0.12f, 0f);
			if (p.plates().boxes()[0] != 0) {
				skull(0f, 1f, -0.4f);
			}
			if (part.equals("FACE")) {
				skull(0f, 1f, 0.9f);
			} else if (p.plates().boxes()[0] == 2) {
				skull(side, 0.7f, 0.6f);
				skull(side, -0.9f, 0.9f);
			} else if (p.plates().boxes()[0] >= 3) {
				skull(side, 0.9f, 0f);
			}
		} else if (leg) {
			float lz = Math.max(ahead + 0.1f, Math.min(behind - 0.1f, to.z));
			round(side, 1f, (off + lz) * 0.5f, 0f);
			round(side, 0f, lz, 0f);
			round(side, -0.8f, lz, 0f);
			if (to.y < trunk[0][3] - 0.12f) {
				step(new Vector3f(to.x, trunk[0][3] - 0.06f, to.z), new Vector3f(n));
			}
		} else if (part.equals("TAIL")) {
			round(0f, 1f, behind - 0.05f, 0f);
		} else if (n.y < -0.5f) { // the belly
			float bz = lerp(0.6f, off, to.z);
			round(side, 1f, bz, 0f);
			round(side, 0f, to.z, 0f);
			round(side * 0.95f, -1f, to.z, 0f);
		} else if (n.z < -0.6f) { // the chest
			round(side, 1f, ahead + 0.30f, 0f);
			round(side, -0.2f, ahead + 0.18f, 0f);
			round(side * 0.9f, -0.75f, ahead - 0.03f, -1f); // (low, clear of its chin)
		} else if (n.z > 0.6f) {
			round(side * 0.6f, 1f, behind - 0.06f, 0f);
			round(side * 0.6f, 0.9f, behind + 0.03f, 1f);
		} else if (Math.abs(n.x) > 0.5f) {
			round(side * 0.9f, 1f, lerp(0.7f, off, to.z), 0f);
			round(side, 0.6f, to.z, 0f);
		}
		step(to, n);
		return turn;
	}

	/** Where the way is after {@code d} of it, a little rounded at the corners; {@code n}: its outside there. */
	private Vector3f along(float d, Vector3f n) {
		Vector3f p = new Vector3f();
		n.zero();
		float all = far[path.size() - 1], w = Math.min(0.09f, Math.min(d, all - d));
		for (int i = -3; i <= 3; i++) {
			float at = d + w * i / 3f;
			int k = 0;
			while (k < path.size() - 2 && at > far[k + 1]) {
				k++;
			}
			float u = Math.max(0f, Math.min(1f, (at - far[k]) / Math.max(1.0e-4f, far[k + 1] - far[k])));
			p.add(new Vector3f(path.get(k)).lerp(path.get(k + 1), u));
			n.add(new Vector3f(faces.get(k)).lerp(faces.get(k + 1), smooth(u)));
		}
		if (n.lengthSquared() < 1.0e-6f) {
			n.set(0f, 1f, 0f);
		}
		n.normalize();
		return p.div(7f);
	}

	/** Which way a block of the suit looks out: ahead or back, but the helmet's crown and sides up and aside. */
	private static Matrix3f outward(Cell c, float[] half) {
		if (c.seg() == Seg.HEAD && c.z0() > -5f * PX && c.z1() < 5f * PX) {
			return c.y0() > 27f * PX && c.y1() > 33f * PX ? frame(1, 1f, half) : frame(0, c.x0() + c.x1(), half);
		}
		return frame(2, c.nz(), half);
	}

	/** As {@link #fly}, for climbing on: sets {@link #suitSide} and {@link #dogSide}. After {@link #hull}. */
	void flyOn(On p, Outfit outfit, Matrix4f bone) {
		float w = wayOn(p);
		int id = p.plates().index();
		Cell c = cell(p);
		Matrix4f home = seg[c.seg().ordinal()];
		if (w <= 0f) {
			suitSide.set(home);
			roundSuit[id] = roundDog[id] = 0;
			return;
		}
		WolfArmorPlates.Plate plate = outfit.plates(p.plates(), mirror).get(0);
		Vector3f out = comes(p, outfit, plate, bone);
		Vector3f lo = new Vector3f(99f), hi = new Vector3f(-99f); // round all its plates: one card
		for (WolfArmorPlates.Plate q : outfit.plates(p.plates(), mirror)) {
			lo.min(new Vector3f(q.box().x0(), q.box().y0(), q.box().z0()));
			hi.max(new Vector3f(q.box().x1(), q.box().y1(), q.box().z1()));
		}
		Vector3f dc = new Vector3f(lo).add(hi).mul(0.5f * PX), size = new Vector3f(hi).sub(lo).mul(0.5f * PX);
		float[] dh = { size.x, size.y, size.z };
		int dn = Math.abs(out.x) > 0.5f ? 0 : Math.abs(out.y) > 0.5f ? 1 : 2;
		Matrix3f df = frame(dn, dn == 0 ? out.x : dn == 1 ? out.y : out.z, dh);
		float[] s = c.solid();
		Vector3f sc = new Vector3f(s[0] + s[3], s[1] + s[4], s[2] + s[5]).mul(0.5f);
		float[] sh = { (s[3] - s[0]) * 0.5f, (s[4] - s[1]) * 0.5f, (s[5] - s[2]) * 0.5f };
		Matrix3f sf = outward(c, sh);
		float[] ds = sizes(df, dh), ss = sizes(sf, sh);
		float dogScale = bone.getScale(new Vector3f()).x;

		Vector3f from = home.transformPosition(new Vector3f(sc).add(sf.getColumn(2, new Vector3f()).mul(ss[2])));
		Vector3f fromN = home.transformDirection(sf.getColumn(2, new Vector3f())).normalize();
		Vector3f to = bone.transformPosition(new Vector3f(dc).add(df.getColumn(2, new Vector3f()).mul(ds[2])));
		int turn = way(p, from, fromN, to, bone.transformDirection(new Vector3f(out)).normalize());
		far = new float[path.size()];
		for (int i = 1; i < far.length; i++) {
			far[i] = far[i - 1] + path.get(i).distance(path.get(i - 1));
		}
		float all = far[far.length - 1], u = Math.min(1f, w / 0.9f), d = all * (0.55f * smooth(u) + 0.45f * u);
		Vector3f n = new Vector3f(), o = along(d, n), ahead1 = along(Math.min(all, d + 0.05f), new Vector3f()), back1 = along(Math.max(0f, d - 0.05f), new Vector3f());
		Vector3f x = ahead1.sub(back1);
		x.sub(new Vector3f(n).mul(x.dot(n)));
		if (x.lengthSquared() < 1.0e-8f) {
			x.set(1f, 0f, 0f).sub(new Vector3f(n).mul(n.x));
		}
		x.normalize();
		Quaternionf travel = new Matrix3f(x, new Vector3f(n).cross(x), n).getNormalizedRotation(new Quaternionf()); // z out of the surface, x the way it goes
		boolean under = p.cell().seg() == Seg.L_HAND && p.cell().nz() < 0; // this one lies face down on the plate it becomes: nothing to turn over
		float reach = Math.min(0.34f, all * 0.6f), f = under ? 1f : turn == 0 ? smooth(d / all) : smooth((d - far[turn] + 0.14f) / reach);

		// the card: its suit face up, turning over its front edge, then its dog face up
		Quaternionf card = new Quaternionf(travel).rotateY((float) Math.PI * f).rotateX((float) Math.PI);
		Quaternionf qs = turn(home, sf).rotateX((float) Math.PI), qd = turn(bone, df);
		if (roundSuit[id] == 0) {
			roundSuit[id] = Math.abs(new Quaternionf(qs).rotateZ((float) Math.PI).dot(card)) > Math.abs(qs.dot(card)) + 0.02f ? -1 : 1;
			Vector3f lastN = new Vector3f(), e = along(all, lastN).sub(along(all - 0.06f, new Vector3f()));
			roundDog[id] = qd.transform(new Vector3f(1f, 0f, 0f)).dot(e) > 1.0e-3f ? -1 : 1;
		}
		if (roundSuit[id] < 0) {
			qs.rotateZ((float) Math.PI);
			sf.rotateZ((float) Math.PI);
		}
		if (roundDog[id] < 0) {
			qd.rotateZ((float) Math.PI);
			df.rotateZ((float) Math.PI);
		}
		float off = smooth(d / Math.min(0.24f, all * 0.4f)), home1 = smooth((d - all + Math.min(0.3f, all * 0.45f)) / Math.min(0.3f, all * 0.45f));
		Quaternionf q = under ? new Quaternionf(qs).slerp(qd, smooth(u)) : new Quaternionf(qs).slerp(card, off).slerp(qd, home1);

		float k = smooth(d / all), small = 1f - 0.3f * (float) Math.sin(Math.PI * k) - 0.2f * (float) Math.sin(Math.PI * f);
		float gx = lerp(k, ss[0] * SIZE, ds[0] * dogScale) * small, gy = lerp(k, ss[1] * SIZE, ds[1] * dogScale) * small;
		float card1 = 0.028f, suitDeep = 2f * ss[2] * SIZE, dogDeep = 2f * ds[2] * dogScale;
		float suitThick = lerp(off, suitDeep, Math.min(suitDeep, card1)), dogThick = lerp(smooth((w - 0.72f) / 0.28f), Math.min(dogDeep, card1), dogDeep);
		if (under) {
			o.set(from).sub(new Vector3f(fromN).mul(card1)).lerp(new Vector3f(to).sub(new Vector3f(faces.get(faces.size() - 1)).mul(card1)), smooth(u));
		} else {
			o.add(new Vector3f(n).mul((turn == 0 ? 0f : gx * (float) Math.sin(Math.PI * f)) - card1)); // (up on its edge as it turns over)
		}
		Matrix4f slab = new Matrix4f().translation(o).rotate(q);
		float hideDog = lerp(off, 0.85f, 1f), hideSuit = lerp(home1, 1f, 0.85f);
		// each box hangs from its own outer face, a card's thickness off the middle: whole, it closes over the other one
		dogSide.set(slab).translate(0f, 0f, card1).scale(gx / ds[0] * hideDog, gy / ds[1] * hideDog, dogThick / (2f * ds[2])).translate(0f, 0f, -ds[2]).mul(inverse(df, dc));
		// (but where the plates have steps in them it hides under the lowest)
		float sunk = out.dot(outfit.outside(plate)) < 0.5f ? 0f : Math.max(0f, dogThick - 2f * card1) * home1;
		suitSide.set(slab).rotateX((float) Math.PI).translate(0f, 0f, card1 + sunk).scale(gx / ss[0] * hideSuit, gy / ss[1] * hideSuit, suitThick / (2f * ss[2])).translate(0f, 0f, -ss[2])
				.mul(inverse(sf, sc));
	}
}
