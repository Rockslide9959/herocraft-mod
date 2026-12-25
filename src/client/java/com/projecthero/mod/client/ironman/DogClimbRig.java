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
		float hover = on.root() > 0f ? Math.max(0f, dog.y - hand) / dogs.back() * smooth((t - 6f) / 7f) : 0f; // (an allay hangs in the air: its arm grows down to the ground)
		float big = Math.min(1f, on.arm() + hover), size = lerp(smooth((t - 16f) / 9f), big, 1f), rooted = on.root() > 0f ? 1f - smooth((t - 14.5f) / 8f) : 0f;
		if (rooted > 0f) { // the arm grows out of its side, as on the dog but as big as this one is; the body comes to that shoulder first
			Vector3f s = point(Seg.TORSO, 6f, 22f, 0f), d = new Vector3f(s).sub(hip).add(at(BODY, 1, t), at(BODY, 2, t), at(BODY, 3, t)); // (on the dog)
			Vector3f to = new Vector3f(handSide(dog) + on.root() + (d.x - ROOT) * big, dog.y + d.y * on.arm(), dog.z + (d.z + dogs.shoulderFwd()) * big - on.shoulderFwd());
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
		float x = right ? 2.1f : -2.1f;
		Vector3f s = point(Seg.TORSO, x, 12f, 0f), ankle = new Vector3f(fx, fy + 2f * PX * SIZE, fz);
		Vector3f pole = new Vector3f(right ? 0.25f : -0.1f, 0.15f, -1f).normalize();
		Vector3f[] j = bend(s, ankle, 6f * PX * SIZE, 4f * PX * SIZE, pole);
		Quaternionf qt = along(s, j[0], pole, false), qs = along(j[0], j[1], pole, false);
		Quaternionf qf = new Quaternionf(qs).slerp(new Quaternionf(), smooth(1f - fy * 6f) * 0.92f + 0.08f * done);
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
}
