package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.ironman.entity.PetAbove;

/**
 * v0.18.11 (user: "the armour flies above the pet and then descend and opens up and closes and folds around the pet", "build it for all pets"): a whole
 * suit coming down on an animal from above. Every panel of the suit is one {@link Tile} with plates of the animal on its back: the suit opens
 * along its underside, its shell slides together (or out) to the animal's size while it comes down, lies round it, and then every panel turns over in its place. Nothing
 * is scaled: panels and plates are strips that run over each other. Which plates go on which panel is worked out from the animal's own plates, so there is no
 * table for each kind. No Minecraft in here, only the sums ({@code scratchpad/v01811/petabove} draws them without a client).
 * Frame: the animal's middle at the origin, y up, -z ahead, +x its right, blocks. Time: {@link PetAbove}'s clock.
 */
final class PetAboveRig {
	/** The suit is drawn at a player's size: blocks for a pixel of it. */
	static final float S = 0.9375f / 16f;
	private static final float PX = 1f / 16f;

	enum Seg {
		TORSO, HEAD, UPPER_R, UPPER_L, FORE_R, FORE_L, THIGH_R, THIGH_L, SHIN_R, SHIN_L;

		/** 1 right, -1 left, 0 neither. */
		int side() {
			return ordinal() < 2 ? 0 : (ordinal() & 1) == 0 ? 1 : -1;
		}
	}

	/** One kind of animal: what it wears and how it is built. */
	interface Animal {
		/** Its plates of a part on a limb (0 right fore, 1 left fore, 2 right hind, 3 left hind; else -1). */
		List<WolfArmorPlates.Plate> plates(String part, int limb);

		/** The model's bone standing at rest, in this class's frame (only its directions matter). */
		Matrix4f rest(WolfArmorPlates.Bone bone, int limb);

		/** The fur under the plates of {@code part}, px in its bone. */
		float[] fur(String part, WolfArmorPlates.Bone bone, int limb);

		/** The model's body part is turned a quarter over (a box on end lying down). */
		boolean turned();

		/** It sits or hangs upright, a head on top of a body: the suit stays upright too. */
		boolean upright();
	}

	/** Its bones as they are right now. */
	interface Pose {
		Matrix4f bone(WolfArmorPlates.Bone bone, int limb);
	}

	/** One wall of a plate, px in its bone. */
	record Piece(WolfArmorPlates.Plate plate, float[] box) {
	}

	/** Plates that move as one: all on one bone, facing {@code out} (in its space). */
	static final class Group {
		final String name;
		final WolfArmorPlates.Bone bone;
		final int limb;
		final Vector3f out;
		final List<Piece> pieces = new ArrayList<>();
		float[] all, main;

		Group(String name, WolfArmorPlates.Bone bone, int limb, Vector3f out) {
			this.name = name;
			this.bone = bone;
			this.limb = limb;
			this.out = out;
		}

		void add(WolfArmorPlates.Plate p, float[] c) {
			pieces.add(new Piece(p, c));
			if (all == null) {
				all = c.clone();
				main = c;
				return;
			}
			grow(all, c);
			main = area(c) > area(main) ? c : main;
		}

		private float area(float[] c) {
			return (c[3] - c[0]) * (c[4] - c[1]) * (Math.abs(out.z) > 0.5f ? 1f : c[5] - c[2]) / (Math.abs(out.z) > 0.5f ? 1f : Math.max(0.01f, extent(c, out)));
		}
	}

	/** A turn of a panel while the suit is open, about axis {@code axis} through a point of the suit at rest (px). */
	private record Open(char axis, float px, float py, float pz, float[][] key, float by) {
	}

	/** {@code r}: the panel on the suit at rest (px), flat on its face. {@code n}, {@code v}: outward, and the line it turns over about. */
	static final class Tile {
		final String name;
		final Seg seg;
		final Vector3f n, v;
		final float[] r;
		final List<Open> open = new ArrayList<>();
		/** The plates on its back; {@code under}: none, it slides in under those of {@code dog}. */
		final Group dog;
		final boolean under, face;
		float hu, hv, start, dur;
		private Vector3f dv;

		Tile(String name, Seg seg, Vector3f n, Vector3f v, float[] r, Group dog, boolean under) {
			this.name = name;
			this.seg = seg;
			this.n = n;
			this.v = v;
			this.r = r;
			this.dog = dog;
			this.under = under;
			this.face = name.equals("FACE");
		}

		/** Which side it goes to round somebody in the saddle. */
		int part() {
			float mid = r[0] + r[3];
			return seg.side() != 0 ? seg.side() : seg == Seg.HEAD || Math.abs(mid) < 0.5f ? 0 : mid > 0f ? 1 : -1;
		}
	}

	// ------------------------------------------------------------------ over time: tick, value
	private static final float[][] TILT = { { 9, 0 }, { 26, 0.53f }, { 41, 1 } }, DOWN = { { 6, 0 }, { 16, 0.16f }, { 38, 0.86f }, { 47, 1 } };
	private static final float[][] TILT_RIDDEN = { { 2, 0 }, { 14, 0.6f }, { 24, 1 } }, DOWN_RIDDEN = { { 14, 0 }, { 24, 0.16f }, { 40, 0.88f }, { 47, 1 } };
	private static final float[][] SPLIT = { { 6, 0 }, { 20, 1 }, { 53, 1 }, { 64, 0 } };
	private static final float[][] DOOR = { { 12, 0 }, { 31, 100 } }, LIMB_IN = { { 18, 0 }, { 34, 96 } }, OUT = { { 13, 0 }, { 30, 1 }, { 45, 1 }, { 54, 0 } };
	private static final float[][] VISOR = { { 9, 0 }, { 25, 235 } }, ROLL = { { 0, 0.4f }, { 14, 0.5f }, { 30, 1 }, { 45, 0.8f }, { 53, 0 } };
	private static final float[][] LEG_PITCH = { { 0, 0 }, { 10, 0 }, { 24, -14 }, { 40, 0 } }, ARM_PITCH = { { 0, 0 }, { 10, 0 }, { 24, 8 }, { 40, 0 } };

	private final Animal on;
	final List<Tile> tiles = new ArrayList<>();
	private final Map<String, Group> groups = new LinkedHashMap<>();
	/** Where the suit's shell comes to lie, for each block of it: a box (px, in the block's own directions) on a bone, and those directions there. */
	private final float[][] land = new float[Seg.values().length][];
	private final WolfArmorPlates.Bone[] landBone = new WolfArmorPlates.Bone[land.length];
	private final int[] landLimb = new int[land.length];
	private final Matrix3f[] landTurn = new Matrix3f[land.length];
	private final boolean ridden;
	/** How far out the sleeves pass the body on their way down (blocks at size 1). */
	private float outArm, outLeg;

	PetAboveRig(Animal on, boolean ridden) {
		this.on = on;
		this.ridden = ridden;
		sort();
		shell();
		panels();
		rest();
		now = new Now[tiles.size()];
	}

	// ------------------------------------------------------------------ the animal's plates: walls, sorted by which side of the suit they go with

	private static void grow(float[] a, float[] c) {
		for (int i = 0; i < 3; i++) {
			a[i] = Math.min(a[i], c[i]);
			a[i + 3] = Math.max(a[i + 3], c[i + 3]);
		}
	}

	/** The suit's own right, up and back on this bone, as columns. */
	private Matrix3f turn(WolfArmorPlates.Bone b, int limb) {
		Vector3f y = new Vector3f(0, -1, 0), z = new Vector3f(0, 0, 1);
		boolean along = b == WolfArmorPlates.Bone.HEAD ? !on.upright() : (b == WolfArmorPlates.Bone.BODY || b == WolfArmorPlates.Bone.MANE) && !on.turned() && !on.upright();
		if (along) { // on all fours: the suit lies on it, its crown ahead
			y.set(0, 0, -1);
			z.set(0, -1, 0);
		} else if (b == WolfArmorPlates.Bone.LEG && on.rest(b, limb).transformDirection(new Vector3f(z)).z < -0.3f) {
			z.negate(); // (a parrot's wing is built back to front)
		}
		return new Matrix3f(new Vector3f(y).cross(z), y, z);
	}

	/** The nearest axis to {@code d}. */
	private static Vector3f axis(Vector3f d) {
		float x = Math.abs(d.x), y = Math.abs(d.y), z = Math.abs(d.z);
		return x >= y && x >= z ? new Vector3f(Math.signum(d.x), 0, 0) : y >= z ? new Vector3f(0, Math.signum(d.y), 0) : new Vector3f(0, 0, Math.signum(d.z));
	}

	/** {@code c} cut into what sticks out of the fur on each side: calls {@code to} with the wall and which way it faces. */
	private static void walls(float[] c, float[] fur, java.util.function.BiConsumer<float[], Vector3f> to) {
		float[] rest = c.clone();
		int far = -1;
		float gap = 0f;
		for (int i = 0; i < 6; i++) { // all of it off to one side: one plate
			int a = i % 3;
			float g = i < 3 ? fur[a] - c[a + 3] : c[a] - fur[a + 3];
			if (g > -0.12f && (far < 0 || g > gap)) {
				far = i;
				gap = g;
			}
		}
		if (far >= 0) {
			to.accept(rest, side(far));
			return;
		}
		for (int a : new int[] { 2, 0, 1 }) {
			for (int s = 0; s < 2; s++) {
				float edge = s == 0 ? fur[a] : fur[a + 3];
				if (s == 0 ? rest[a] < edge - 0.02f : rest[a + 3] > edge + 0.02f) {
					float[] w = rest.clone();
					w[s == 0 ? a + 3 : a] = edge;
					rest[s == 0 ? a : a + 3] = edge;
					to.accept(w, side(a + s * 3));
				}
			}
		}
	}

	private static Vector3f side(int i) {
		float g = i < 3 ? -1f : 1f;
		return new Vector3f(i % 3 == 0 ? g : 0, i % 3 == 1 ? g : 0, i % 3 == 2 ? g : 0);
	}

	private void put(String key, WolfArmorPlates.Plate p, int limb, float[] c, Vector3f out) {
		if (c[3] - c[0] < 0.01f || c[4] - c[1] < 0.01f || c[5] - c[2] < 0.01f) {
			return;
		}
		groups.computeIfAbsent(key, k -> new Group(k, p.bone(), limb, out)).add(p, c);
	}

	/** The same in two halves, right and left of the middle: {@code key} + _R, _L. */
	private void halves(String key, WolfArmorPlates.Plate p, float[] c, Vector3f out, Vector3f right, float mid) {
		int a = axisOf(right);
		for (int s = -1; s < 2; s += 2) {
			float[] h = c.clone();
			if (s < 0) {
				h[a + 3] = Math.min(h[a + 3], mid);
			} else {
				h[a] = Math.max(h[a], mid);
			}
			if (h[a] < h[a + 3]) {
				put(key + (s * right.get(a) > 0f ? "_R" : "_L"), p, -1, h, out);
			}
		}
	}

	private static int axisOf(Vector3f v) {
		return Math.abs(v.x) > 0.5f ? 0 : Math.abs(v.y) > 0.5f ? 1 : 2;
	}

	private void sort() {
		for (String part : new String[] { "BACK_1", "BACK_2", "BACK_3", "FLANK_R", "FLANK_L", "CHEST", "COLLAR", "HELMET" }) {
			List<WolfArmorPlates.Plate> all = on.plates(part, part.equals("FLANK_R") ? 0 : part.equals("FLANK_L") ? 1 : -1);
			for (WolfArmorPlates.Plate p : all) {
				Matrix3f turn = turn(p.bone(), -1);
				Vector3f right = turn.getColumn(0, new Vector3f());
				float[] fur = on.fur(part, p.bone(), -1);
				float mid = (fur[axisOf(right)] + fur[axisOf(right) + 3]) / 2;
				IronManBoxes.Box b = p.box();
				walls(new float[] { b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1() }, fur, (c, out) -> {
					boolean head = p.bone() == WolfArmorPlates.Bone.HEAD && !part.equals("HELMET");
					// the neck of a tall animal is on its head's bone: across it, its throat is the suit's front, its nape the back
					Vector3f d = new Matrix3f(turn).transpose().transform(new Vector3f(out));
					if (head) {
						d.set(d.x, 0f, d.y > 0.5f ? -1f : d.y < -0.5f ? 1f : d.z);
					}
					String base = part.equals("HELMET") ? "HELMET" : part.equals("COLLAR") ? "COLLAR" : part.startsWith("FLANK") ? "BODY" : part;
					if (Math.abs(d.x) > 0.5f) {
						put((base.equals("COLLAR") || base.equals("HELMET") ? base : head ? "NECK" : "BODY") + (d.x > 0f ? ".R" : ".L"), p, -1, c, out);
					} else if (d.z > 0.5f && !base.equals("HELMET") && !ridden || base.equals("HELMET") && (d.z > 0.5f || Math.abs(d.y) > 0.5f)) {
						put(base + (d.z > 0.5f ? ".U" : d.y > 0.5f ? ".F" : ".B"), p, -1, c, out);
					} else if (d.y < -0.5f) {
						put(base + ".B", p, -1, c, out);
					} else {
						halves(base + (d.z > 0.5f ? ".U" : d.y > 0.5f ? ".F" : ".D"), p, c, out, right, mid);
					}
				});
			}
		}
		for (int l = 0; l < 4; l++) {
			String side = (l & 1) == 0 ? "_R" : "_L";
			for (String part : new String[] { "GUARD", "BOOT" }) {
				for (WolfArmorPlates.Plate p : on.plates(part, l)) {
					Matrix3f back = turn(p.bone(), l).transpose();
					IronManBoxes.Box b = p.box();
					int limb = l;
					walls(new float[] { b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1() }, on.fur(part, p.bone(), l), (c, out) -> {
						Vector3f d = back.transform(new Vector3f(out));
						put("LEG" + limb + (Math.abs(d.x) > 0.5f ? d.x > 0f ? ".R" : ".L" : Math.abs(d.y) > 0.5f ? d.y > 0f ? ".T" : ".S" : d.z > 0f ? ".B" : ".F"), p, limb, c, out);
					});
				}
			}
			if (l < 2) {
				for (String part : new String[] { "SHOULDER" + side, "EMITTER" }) {
					for (WolfArmorPlates.Plate p : on.plates(part, l)) {
						IronManBoxes.Box b = p.box();
						Vector3f want = part.equals("EMITTER") ? new Vector3f(0, 1, 0) : new Vector3f(l == 0 ? 1 : -1, 0, 0);
						Vector3f out = axis(new Matrix3f(on.rest(p.bone(), l)).invert().transform(want));
						put(part.equals("EMITTER") ? "EMITTER" + side : "SHOULDER" + side, p, l, new float[] { b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1() }, out);
					}
				}
			}
		}
		for (WolfArmorPlates.Plate p : on.plates("FACE", -1)) {
			IronManBoxes.Box b = p.box();
			put("FACE", p, -1, new float[] { b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1() }, new Vector3f(0, 0, -1));
		}
		for (WolfArmorPlates.Plate p : on.plates("TAIL", -1)) {
			IronManBoxes.Box b = p.box();
			float mid = (b.x0() + b.x1()) / 2;
			put("TAIL_R", p, -1, new float[] { b.x0(), b.y0(), b.z0(), mid, b.y1(), b.z1() }, new Vector3f(-1, 0, 0));
			put("TAIL_L", p, -1, new float[] { mid, b.y0(), b.z0(), b.x1(), b.y1(), b.z1() }, new Vector3f(1, 0, 0));
		}
	}

	// ------------------------------------------------------------------ the shell

	private Group g(String name) {
		return groups.get(name);
	}

	/** The box of everything in the groups starting with one of {@code names}, on {@code bone}, in the suit's directions there. */
	private void lie(Seg s, WolfArmorPlates.Bone bone, int limb, String... names) {
		Matrix3f turn = turn(bone, limb), back = new Matrix3f(turn).transpose();
		float[] a = null;
		for (Group q : groups.values()) {
			for (String n : names) {
				if (q.bone == bone && q.name.startsWith(n)) {
					float[] c = turned(q.all, back);
					if (a == null) {
						a = c;
					} else {
						grow(a, c);
					}
				}
			}
		}
		for (int i = 0; i < 3; i++) {
			a[i] -= 0.25f;
			a[i + 3] += 0.25f;
		}
		land[s.ordinal()] = a;
		landBone[s.ordinal()] = bone;
		landLimb[s.ordinal()] = limb;
		landTurn[s.ordinal()] = turn;
	}

	private static float[] turned(float[] c, Matrix3f by) {
		Vector3f p = by.transform(new Vector3f(c[0], c[1], c[2])), q = by.transform(new Vector3f(c[3], c[4], c[5]));
		return new float[] { Math.min(p.x, q.x), Math.min(p.y, q.y), Math.min(p.z, q.z), Math.max(p.x, q.x), Math.max(p.y, q.y), Math.max(p.z, q.z) };
	}

	private void shell() {
		WolfArmorPlates.Bone body = g("BODY.R").bone;
		lie(Seg.TORSO, body, -1, "BACK_", "BODY.", "CHEST", "COLLAR");
		if (on.plates("BACK_1", -1).get(0).bone() != body) { // (the dog's mane is a bone of its own, in line with its body)
			float[] a = land[0];
			Matrix4f to = on.rest(body, -1).invert(new Matrix4f()).mul(on.rest(WolfArmorPlates.Bone.MANE, -1));
			Matrix3f back = new Matrix3f(landTurn[0]).transpose();
			for (Group q : groups.values()) {
				if (q.bone == WolfArmorPlates.Bone.MANE) {
					Vector3f p = to.transformPosition(new Vector3f(q.all[0], q.all[1], q.all[2]).mul(PX)).mul(16f), r = to.transformPosition(new Vector3f(q.all[3], q.all[4], q.all[5]).mul(PX)).mul(16f);
					grow(a, turned(new float[] { Math.min(p.x, r.x), Math.min(p.y, r.y), Math.min(p.z, r.z), Math.max(p.x, r.x), Math.max(p.y, r.y), Math.max(p.z, r.z) }, back));
				}
			}
		}
		lie(Seg.HEAD, WolfArmorPlates.Bone.HEAD, -1, "HELMET");
		for (int m = 0; m < 2; m++) {
			String side = m == 0 ? "_R" : "_L";
			Group sh = g("SHOULDER" + side);
			lie(Seg.values()[2 + m], sh.bone, sh.bone == WolfArmorPlates.Bone.LEG ? m : -1, "SHOULDER" + side);
			lie(Seg.values()[4 + m], g("LEG" + m + (g("LEG" + m + ".F") != null ? ".F" : g("LEG" + m + ".R") != null ? ".R" : ".L")).bone, m, "LEG" + m);
			lie(Seg.values()[8 + m], WolfArmorPlates.Bone.LEG, 2 + m, "LEG" + (2 + m));
			float[] t = land[0].clone(); // the thighs round its hips, over the rest
			t[m == 0 ? 0 : 3] = 0f;
			float wide = 0.3f;
			t[4] = t[1] + (t[4] - t[1]) * 0.33f;
			t[1] -= 0.3f;
			t[m == 0 ? 3 : 0] += m == 0 ? wide : -wide;
			t[2] -= wide;
			t[5] += wide;
			int i = 6 + m;
			land[i] = t;
			landBone[i] = body;
			landLimb[i] = -1;
			landTurn[i] = landTurn[0];
		}
		float half = Math.max(land[0][3], -land[0][0]);
		outArm = Math.max(1.4f, half + 0.6f - inner(Seg.FORE_R)) * PX;
		outLeg = Math.max(1.4f, half + 0.6f - inner(Seg.SHIN_R)) * PX;
	}

	/** How far from the animal's middle the inside of this block lies (px at size 1). */
	private float inner(Seg s) {
		int i = s.ordinal();
		Matrix4f m = on.rest(landBone[i], landLimb[i]);
		Vector3f c = landTurn[i].transform(new Vector3f(land[i][0], (land[i][1] + land[i][4]) / 2, (land[i][2] + land[i][5]) / 2)).mul(PX);
		return Math.abs(m.transformPosition(c).x) * 16f / size(m);
	}

	private static float size(Matrix4f m) {
		return m.getColumn(0, new Vector3f()).length();
	}

	// ------------------------------------------------------------------ the suit's panels

	/** The suit's boxes at rest (outer layer), px: x0 y0 z0 x1 y1 z1. */
	static float[] hull(Seg s) {
		float g = 0.25f;
		return switch (s) {
			case TORSO -> new float[] { -4 - g, 12 - g, -2 - g, 4 + g, 24 + g, 2 + g };
			case HEAD -> new float[] { -4.5f, 23.5f, -4.5f, 4.5f, 32.5f, 4.5f };
			case UPPER_R -> new float[] { 4 - g, 18.5f, -2 - g, 8 + g, 24 + g, 2 + g };
			case UPPER_L -> new float[] { -8 - g, 18.5f, -2 - g, -4 + g, 24 + g, 2 + g };
			case FORE_R -> new float[] { 4 - g, 12 - g, -2 - g, 8 + g, 18.5f, 2 + g };
			case FORE_L -> new float[] { -8 - g, 12 - g, -2 - g, -4 + g, 18.5f, 2 + g };
			case THIGH_R -> new float[] { 0.05f - g, 6, -2 - g, 4.05f + g, 12 + g, 2 + g };
			case THIGH_L -> new float[] { -4.05f - g, 6, -2 - g, -0.05f + g, 12 + g, 2 + g };
			case SHIN_R -> new float[] { 0.05f - g, -g, -2 - g, 4.05f + g, 6, 2 + g };
			case SHIN_L -> new float[] { -4.05f - g, -g, -2 - g, -0.05f + g, 6, 2 + g };
		};
	}

	/** One face of a block, or the stretch {@code from}..{@code to} (0..1) of it along {@code a}. */
	private static float[] face(Seg s, Vector3f n, int a, float from, float to) {
		float[] h = hull(s), o = h.clone();
		int k = axisOf(n);
		o[k] = o[k + 3] = n.get(k) < 0f ? h[k] : h[k + 3];
		if (a >= 0) {
			o[a] = h[a] + (h[a + 3] - h[a]) * from;
			o[a + 3] = h[a] + (h[a + 3] - h[a]) * to;
		}
		return o;
	}

	private Tile tile(String name, Seg s, Vector3f n, Vector3f v, float[] r, Group dog, boolean under, float start, float dur) {
		Tile t = new Tile(name, s, n, v, r, dog, under);
		t.start = start;
		t.dur = dur;
		int i = s.ordinal();
		// it turns over about its own line, so that line is the same way round on the animal
		Matrix3f shell = new Matrix3f(on.rest(landBone[i], landLimb[i])).mul(landTurn[i]);
		Vector3f line = new Matrix3f(on.rest(dog.bone, dog.limb)).invert().transform(shell.transform(new Vector3f(v)));
		line.setComponent(axisOf(dog.out), 0f);
		if (line.length() < 0.5f) { // the plate faces the way that line ran: it tips over instead
			line = new Matrix3f(on.rest(dog.bone, dog.limb)).invert().transform(shell.transform(new Vector3f(n).negate()));
			line.setComponent(axisOf(dog.out), 0f);
		}
		t.dv = axis(line);
		tiles.add(t);
		return t;
	}

	/** Shares a face out among the groups there are, in this order from the low end of axis {@code a}. */
	private void share(Seg s, Vector3f n, Vector3f v, int a, float from, float to, float start, float step, float dur, java.util.function.Consumer<Tile> also, Group... all) {
		List<Group> some = new ArrayList<>();
		float sum = 0f;
		for (Group q : all) {
			if (q != null) {
				some.add(q);
				sum += weight(q);
			}
		}
		float at = from;
		for (int i = 0; i < some.size(); i++) {
			float next = i == some.size() - 1 ? to : at + (to - from) * weight(some.get(i)) / sum;
			Tile t = tile(some.get(i).name, s, n, v, face(s, n, a, at, next), some.get(i), false, start + step * i, dur);
			also.accept(t);
			at = next;
		}
	}

	private static float weight(Group q) {
		float[] c = q.all;
		float x = c[3] - c[0], y = c[4] - c[1], z = c[5] - c[2];
		float thick = extent(c, q.out);
		return Math.max(1.5f, Math.min(4f, (float) Math.sqrt(x * y * z / Math.max(0.05f, thick))));
	}

	private static Vector3f v(float x, float y, float z) {
		return new Vector3f(x, y, z);
	}

	private void panels() {
		Vector3f up = v(0, 1, 0), back = v(0, 0, 1), front = v(0, 0, -1), across = v(1, 0, 0);
		float b = PetAbove.LANDED + 1f, wrap = 8f;
		// its back: lies on theirs, or (somebody in the saddle) goes down either side of them in halves
		if (ridden) {
			for (int m = 0; m < 2; m++) {
				String q = m == 0 ? "_R" : "_L";
				share(Seg.TORSO, back, up, 1, 0f, 1f, b, 0.6f, wrap, t -> { }, g("BACK_3.U" + q), g("BACK_2.U" + q), g("BACK_1.U" + q), g("COLLAR.U" + q));
				for (Tile t : tiles) {
					if (t.seg == Seg.TORSO && t.name.endsWith(q)) {
						t.r[m == 0 ? 0 : 3] = 0f;
					}
				}
			}
		} else {
			share(Seg.TORSO, back, across, 1, 0f, 1f, b, 1.6f, wrap, t -> { }, g("BACK_3.U"), g("BACK_2.U"), g("BACK_1.U"), g("COLLAR.U"));
		}
		Group rump = first("BACK_3.B", "BACK_3.D_R", "BACK_3.U", "BACK_3.U_R");
		Tile r = tile("RUMP", Seg.TORSO, v(0, -1, 0), across, face(Seg.TORSO, v(0, -1, 0), -1, 0, 1), rump, !rump.name.equals("BACK_3.B"), b + 7, wrap);
		r.open.add(new Open('x', 0, 11.75f, 2.25f, LIMB_IN, -0.5f));
		Group nape = first("COLLAR.U", "BACK_1.U", "COLLAR.U_R", "BACK_1.U_R");
		tile("NECK", Seg.TORSO, up, across, face(Seg.TORSO, up, -1, 0, 1), nape, true, b, wrap).open.add(new Open('x', 0, 24.25f, 2.25f, LIMB_IN, -0.94f));
		for (int m = 0; m < 2; m++) {
			float s = m == 0 ? 1f : -1f;
			String q = m == 0 ? "_R" : "_L", side = m == 0 ? ".R" : ".L", in = m == 0 ? ".L" : ".R";
			Vector3f out = v(s, 0, 0), inside = v(-s, 0, 0);
			// its sides on the flanks; its chest and belly two doors, round and under
			share(Seg.TORSO, out, back, 1, 0f, 1f, b + 6, 0f, wrap, t -> t.hv = 1, g("BODY" + side), g("NECK" + side), g("COLLAR" + side));
			share(Seg.TORSO, front, up, 1, 0f, 1f, b + 10.5f, 0f, wrap, t -> {
				t.open.add(new Open('y', s * 4.25f, 0, -2.25f, DOOR, -s));
				t.hu = -1;
			}, g("BACK_3.D" + q), g("BACK_2.D" + q), g("BACK_1.D" + q), g("CHEST.D" + q), g("CHEST.F" + q), g("COLLAR.D" + q));
			for (Tile t : tiles) {
				if (t.seg == Seg.TORSO && t.n.z < 0f && t.name.endsWith(q)) {
					t.r[m == 0 ? 0 : 3] = 0f;
				}
			}
			// the arms: the shoulder, and a sleeve that shuts round the leg
			Seg upper = Seg.values()[2 + m], fore = Seg.values()[4 + m], thigh = Seg.values()[6 + m], shin = Seg.values()[8 + m];
			Group sh = g("SHOULDER" + q), flank = g("BODY" + side), throat = g("COLLAR.F" + q);
			tile("SHOULDER" + q, upper, out, up, face(upper, out, -1, 0, 1), sh, false, b + 8, wrap);
			tile("EMITTER" + q, upper, up, back, face(upper, up, -1, 0, 1), g("EMITTER" + q), false, b + 11, wrap);
			tile("COLLAR.F" + q, upper, front, up, face(upper, front, -1, 0, 1), throat == null ? sh : throat, throat == null, throat == null ? b + 5 : b + 9, wrap);
			tile("ARM_BACK" + q, upper, back, up, face(upper, back, -1, 0, 1), sh, true, b + 4, wrap);
			tile("ARM_IN" + q, upper, inside, up, face(upper, inside, -1, 0, 1), sh, true, b + 4, wrap).open.add(new Open('y', s * 3.75f, 0, 2.25f, LIMB_IN, s * 0.4f));
			sleeve(fore, m, s, side, in, b + 8);
			sleeve(shin, 2 + m, s, side, in, b + 12);
			// the thighs slide in under the hips; the backs of them shut round the tail
			tile("THIGH_OUT" + q, thigh, out, up, face(thigh, out, -1, 0, 1), flank, true, b + 5, wrap);
			tile("THIGH_FRONT" + q, thigh, front, up, face(thigh, front, -1, 0, 1), flank, true, b + 5, wrap);
			tile("THIGH_IN" + q, thigh, inside, up, face(thigh, inside, -1, 0, 1), flank, true, b + 5, wrap);
			tile("THIGH_TOP" + q, thigh, up, back, face(thigh, up, -1, 0, 1), flank, true, b + 5, wrap);
			tile("TAIL" + q, thigh, back, up, face(thigh, back, -1, 0, 1), g("TAIL" + q), false, b + 13, wrap + 1);
		}
		head(b + 15, wrap);
	}

	/** Walls no panel asked for go along with the nearest plate on their bone. */
	private void rest() {
		List<Group> used = new ArrayList<>();
		for (Tile t : tiles) {
			if (!t.under) {
				used.add(t.dog);
			}
		}
		for (Group q : groups.values()) {
			if (used.contains(q) || q.name.endsWith(".T")) {
				continue;
			}
			Group best = null;
			float least = 1e9f;
			for (Group u : used) {
				float d = middle(u.all).distance(middle(q.all));
				if (u.bone == q.bone && (u.limb == q.limb || q.bone != WolfArmorPlates.Bone.LEG) && !u.name.equals("FACE") && d < least) {
					best = u;
					least = d;
				}
			}
			if (best != null) {
				for (Piece p : List.copyOf(q.pieces)) {
					best.add(p.plate(), p.box());
				}
			}
		}
	}

	private Group first(String... names) {
		for (String n : names) {
			if (g(n) != null) {
				return g(n);
			}
		}
		throw new IllegalStateException(names[0]);
	}

	/** Four walls (and a sole) round a leg: the outside, then front and back, the inside last. */
	private void sleeve(Seg s, int limb, float g, String side, String in, float start) {
		Vector3f up = v(0, 1, 0);
		float[] h = hull(s);
		String leg = "LEG" + limb;
		Group out = g(leg + side), host = first(leg + side, leg + ".F", leg + ".B", leg + in, leg + ".T", leg + ".S");
		String[] ends = { side, ".F", ".B", in, ".S" };
		Vector3f[] n = { v(g, 0, 0), v(0, 0, -1), v(0, 0, 1), v(-g, 0, 0), v(0, -1, 0) };
		float[] late = { 0f, 2f, 2f, 4f, 3f };
		float inner = g > 0f ? h[0] : h[3];
		for (int i = 0; i < 5; i++) {
			Group q = i == 0 && out == null ? null : g(leg + ends[i]);
			Tile t = tile(leg + ends[i], s, n[i], i == 4 ? v(0, 0, 1) : up, face(s, n[i], -1, 0, 1), q == null ? host : q, q == null, start + late[i], 7.5f);
			if (i < 4) {
				t.hv = q == null ? 0 : 1;
			}
			if (i == 3) {
				t.open.add(new Open('y', inner, 0, h[5], LIMB_IN, g));
			}
		}
		if (g(leg + ".T") != null && host != g(leg + ".T")) { // a rim on top goes along with the outside
			for (Piece p : g(leg + ".T").pieces) {
				host.add(p.plate(), p.box());
			}
		}
	}

	private void head(float h, float wrap) {
		Vector3f up = v(0, 1, 0), back = v(0, 0, 1), across = v(1, 0, 0);
		Group top = first("HELMET.U", "HELMET.F", "HELMET.B", "HELMET.R");
		tile("HELMET.U", Seg.HEAD, back, across, face(Seg.HEAD, back, -1, 0, 1), top, g("HELMET.U") == null, h, wrap);
		Group brow = g("HELMET.F"), nape = g("HELMET.B");
		tile("HELMET.F", Seg.HEAD, up, across, face(Seg.HEAD, up, -1, 0, 1), brow == null ? top : brow, brow == null, h + 5, wrap);
		tile("HELMET.B", Seg.HEAD, v(0, -1, 0), across, face(Seg.HEAD, v(0, -1, 0), -1, 0, 1), nape == null ? top : nape, nape == null, nape == null ? h - 2 : h, wrap)
				.open.add(new Open('x', 0, 23.5f, 4.5f, LIMB_IN, 0.94f));
		for (int m = 0; m < 2; m++) {
			String side = m == 0 ? ".R" : ".L", q = m == 0 ? "_R" : "_L";
			float s = m == 0 ? 1f : -1f;
			share(Seg.HEAD, v(s, 0, 0), up, 2, 0f, 1f, h + 5.5f, -3f, wrap, t -> { }, first("HELMET.D" + q, "HELMET" + side), g("HELMET.D" + q) == null ? null : g("HELMET" + side));
		}
		Tile f = tile("FACE", Seg.HEAD, v(0, 0, -1), up, face(Seg.HEAD, v(0, 0, -1), -1, 0, 1), g("FACE"), false, 24f, PetAbove.TICKS - 24f);
		f.open.add(new Open('x', 0, 32.5f, -4.5f, VISOR, 1));
		f.hv = 1;
	}

	// ------------------------------------------------------------------ the sums

	static float at(float[][] k, float t) {
		int i = 0;
		while (i < k.length - 2 && t >= k[i + 1][0]) {
			i++;
		}
		float h = k[i + 1][0] - k[i][0], u = Math.max(0f, Math.min(1f, (t - k[i][0]) / h)), m0 = slope(k, i) * h, m1 = slope(k, i + 1) * h, u2 = u * u, u3 = u2 * u;
		return (2 * u3 - 3 * u2 + 1) * k[i][1] + (u3 - 2 * u2 + u) * m0 + (3 * u2 - 2 * u3) * k[i + 1][1] + (u3 - u2) * m1;
	}

	private static float slope(float[][] k, int i) {
		if (i == 0 || i == k.length - 1) {
			return 0f;
		}
		float l = (k[i][1] - k[i - 1][1]) / (k[i][0] - k[i - 1][0]), r = (k[i + 1][1] - k[i][1]) / (k[i + 1][0] - k[i][0]);
		return l * r <= 0f ? 0f : 2f * l * r / (l + r);
	}

	static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

	private static float rad(float d) {
		return (float) Math.toRadians(d);
	}

	private static float mix(float a, float b, float w) {
		return a + (b - a) * w;
	}

	private static float extent(float[] c, Vector3f a) {
		return Math.abs(a.x) * (c[3] - c[0]) + Math.abs(a.y) * (c[4] - c[1]) + Math.abs(a.z) * (c[5] - c[2]);
	}

	private static Vector3f middle(float[] c) {
		return new Vector3f((c[0] + c[3]) / 2, (c[1] + c[4]) / 2, (c[2] + c[5]) / 2);
	}

	private static Matrix3f flat(Vector3f v, Vector3f n) {
		return new Matrix3f(new Vector3f(v).cross(n), v, n);
	}

	/** A block of the shell now: the middle of its box, how it is turned, and blocks to a pixel along each of its own directions. */
	static final class Block {
		final Vector3f c = new Vector3f(), k = new Vector3f(S);
		final Quaternionf q = new Quaternionf();
		private final float[] h;

		Block(Seg s) {
			h = hull(s);
		}

		Vector3f local(float x, float y, float z) {
			return new Vector3f(x - (h[0] + h[3]) / 2, y - (h[1] + h[4]) / 2, z - (h[2] + h[5]) / 2).mul(k);
		}

		/** Where a point of the suit at rest (px) is. */
		Vector3f point(float x, float y, float z) {
			return q.transform(local(x, y, z)).add(c);
		}

		/** Hangs by the point x, y, z of it. */
		void hang(Vector3f at, float x, float y, float z) {
			c.set(at).sub(q.transform(local(x, y, z)));
		}
	}

	/** One tile now. Its own flat space: blocks, x across, y along, z out of its face, the face at 0. */
	static final class Now {
		/** The suit's side of it is not to be seen any more. */
		boolean gone;
		final Matrix4f suit = new Matrix4f(), dog = new Matrix4f();
		/** Full size of the panel and of the plates, and the size they have slid to. */
		float su, sv, du, dv, cu, cv, eu, ev;
		/** Strips across and along. */
		int nu, nv, mu, mv;
		/** Of how many pieces the panel's picture is cut; more strips than that are the same ones again, from underneath. */
		int pu, pv;
		/** How far it is, 0..1; how flat its raised parts are pressed by now. */
		float way, press, apart;
		/** How thick the plates are by now: they lie pressed flat inside the suit. */
		float thin;
		/** The middles (px, in the suit's rest space / the plates' bone) and directions of the flat space there. */
		final Vector3f smid = new Vector3f(), dmid = new Vector3f();
		final Matrix3f sin = new Matrix3f(), din = new Matrix3f();
		/** Blocks to a pixel of the plates. */
		float scale;
	}

	/** Strip {@code i} of {@code n}, {@code full} wide together when there are {@code of}, slid to {@code now}: where its middle goes. */
	static float strip(int i, int n, int of, float full, float now) {
		float w = full / of, small = Math.min(now, full), mine = of == 1 ? 0f : mix(-small / 2 + w / 2, small / 2 - w / 2, piece(i, n, of) / (of - 1f));
		return n == of ? mine : mix(mine, mix(-now / 2 + w / 2, now / 2 - w / 2, i / (n - 1f)), smooth((now / full - 1f) / 0.5f));
	}

	/** A strip of a panel or a plate: {@code lo}..{@code hi} of it, drawn {@code off} further, {@code deep} layers down; the {@code first} or {@code last} piece of it. */
	record Strip(float lo, float hi, float off, int deep, boolean first, boolean last) {
	}

	private static Strip[] strips(int n, int of, float full, float now) {
		Strip[] r = new Strip[n];
		float w = full / of;
		for (int i = 0; i < n; i++) {
			float lo = -full / 2 + piece(i, n, of) * w;
			r[i] = new Strip(lo, lo + w, strip(i, n, of, full, now) - lo - w / 2, i, piece(i, n, of) == 0, piece(i, n, of) == of - 1);
		}
		return r;
	}

	static Strip[] across(Now o) {
		return strips(o.nu, o.pu, o.su, o.cu);
	}

	static Strip[] along(Now o) {
		return strips(o.nv, o.pv, o.sv, o.cv);
	}

	static Strip[] plateAcross(Now o) {
		return strips(o.mu, o.mu, o.du, o.eu);
	}

	static Strip[] plateAlong(Now o) {
		return strips(o.mv, o.mv, o.dv, o.ev);
	}

	/** Which piece of the picture strip {@code i} is. */
	static int piece(int i, int n, int of) {
		return i * of / n;
	}

	final Block[] seg = new Block[Seg.values().length];
	final Now[] now;
	private float t;
	private Pose pose;

	private Block landed(Seg s) {
		int i = s.ordinal();
		Matrix4f m = pose.bone(landBone[i], landLimb[i]);
		float size = size(m) * PX;
		float[] a = land[i], h = hull(s);
		Block o = new Block(s);
		m.transformPosition(landTurn[i].transform(middle(a)).mul(PX), o.c);
		o.q.setFromUnnormalized(new Matrix3f(m).mul(landTurn[i]));
		o.k.set((a[3] - a[0]) / (h[3] - h[0]), (a[4] - a[1]) / (h[4] - h[1]), (a[5] - a[2]) / (h[5] - h[2])).mul(size);
		return o;
	}

	/** How the suit came: its limbs (degrees, as the model turns them: right arm x z, left arm x z, right leg x, left leg x, head x y), how far off it was and how it was turned. */
	float[] came = new float[8];
	final Vector3f cameFrom = new Vector3f();
	float cameTurned;

	/**
	 * {@code tick}: {@link PetAbove}'s clock. {@code hang}: how high over the animal's feet the suit's boots hang at first (blocks).
	 */
	void solve(Pose at, float tick, float hang) {
		pose = at;
		t = tick;
		Block[] end = new Block[seg.length];
		for (Seg s : Seg.values()) {
			end[s.ordinal()] = landed(s);
			seg[s.ordinal()] = new Block(s);
		}
		float tilt = at(ridden ? TILT_RIDDEN : TILT, t), down = at(ridden ? DOWN_RIDDEN : DOWN, t), fold = smooth((t - 12f) / 31f), fit = smooth((t - 20f) / 26f);
		Block torso = seg[0], last = end[0];
		torso.q.slerp(last.q, tilt);
		torso.k.lerp(last.k, fold);
		float hover = smooth((t + 6f) / 8f) * (1f - smooth((t - 4f) / 10f)), high = hang + (hull(Seg.TORSO)[1] + hull(Seg.TORSO)[4]) / 2 * S;
		torso.c.set(last.c.x * smooth(t / 30f), mix(high, last.c.y, down) + 0.025f * hover * (float) Math.sin(t * 0.35f), last.c.z * smooth((t - 6f) / 34f));
		float old = 1f - smooth((t - PetAbove.START) / 9f);
		Block head = seg[1];
		head.q.rotateY(-rad(came[7] * old)).rotateX(-rad(came[6] * old));
		head.q.slerp(end[1].q, tilt);
		head.k.lerp(end[1].k, fold);
		head.hang(torso.point(0, 24, 0), 0, 24, 0);
		towards(head, end[1], fit);
		for (int m = 0; m < 2; m++) {
			float g = m == 0 ? 1f : -1f, roll = g * 17f * at(ROLL, t), out = g * at(OUT, t);
			limb(2 + m, 4 + m, torso.point(g * 6, 22, 0), g * 6, 22, 18.5f, at(ARM_PITCH, t) * (1f - old) - came[m * 2] * old, roll * (1f - old) + came[m * 2 + 1] * old, end, fold, fit, out * outArm);
			limb(6 + m, 8 + m, torso.point(g * 2.05f, 12, 0), g * 2.05f, 12, 6, at(LEG_PITCH, t) * (1f - old) - came[4 + m] * old, roll * 0.8f * (1f - old), end, fold, fit, out * outLeg);
		}
		if (old > 0f) {
			Quaternionf turn = new Quaternionf().rotateY(rad(cameTurned * old));
			for (Block b : seg) {
				turn.transform(b.c).fma(old, cameFrom);
				b.q.premul(turn);
			}
		}
		for (int i = 0; i < tiles.size(); i++) {
			now[i] = tile(tiles.get(i));
		}
	}

	private static void towards(Block b, Block end, float w) {
		b.c.lerp(end.c, w);
		b.q.slerp(end.q, w);
	}

	/** An arm or a leg: it hangs straight down whatever the body does, then goes to where it lies, passing the body outside. */
	private void limb(int hi, int lo, Vector3f joint, float x, float y, float knee, float pitch, float roll, Block[] end, float fold, float fit, float out) {
		Block a = seg[hi], b = seg[lo];
		float size = size(pose.bone(landBone[0], landLimb[0]));
		a.q.rotateZ(rad(roll)).rotateX(rad(pitch));
		b.q.rotateZ(rad(roll * 1.3f)).rotateX(rad(pitch * 2.2f));
		a.k.lerp(end[hi].k, fold);
		b.k.lerp(end[lo].k, fold);
		a.hang(joint, x, y, 0);
		b.hang(a.point(x, knee, 0), x, knee, 0);
		towards(a, end[hi], fit);
		towards(b, end[lo], fit);
		a.c.x += out * size * 0.6f;
		b.c.x += out * size;
	}

	private Now tile(Tile q) {
		Now o = new Now();
		Vector3f col = new Vector3f();
		// on the suit
		Block b = seg[q.seg.ordinal()];
		o.sin.set(flat(q.v, q.n));
		Vector3f across = o.sin.getColumn(0, new Vector3f()), along = q.v, size = new Vector3f(b.k);
		o.su = extent(q.r, across) * S;
		o.sv = extent(q.r, along) * S;
		float lu = extent(q.r, across) * Math.abs(across.dot(size)), lv = extent(q.r, along) * Math.abs(along.dot(size)); // slid to the shell's size
		o.smid.set(middle(q.r));
		Matrix4f m = new Matrix4f().translation(b.c).rotate(b.q);
		for (Open p : q.open) {
			Vector3f at = b.local(p.px, p.py, p.pz);
			m.translate(at).rotate(rad(at(p.key, t)) * p.by, p.axis == 'y' ? 0 : 1, p.axis == 'y' ? 1 : 0, 0).translate(at.negate());
		}
		Vector3f c0 = m.transformPosition(b.local(o.smid.x, o.smid.y, o.smid.z));
		Quaternionf q0 = new Quaternionf().setFromUnnormalized(new Matrix3f(m).mul(o.sin));
		// on the animal
		Group g = q.dog;
		Matrix4f bone = pose.bone(g.bone, g.limb);
		float scale = size(bone) * PX;
		o.scale = scale;
		Vector3f dn = g.out;
		o.din.set(flat(q.dv, dn));
		o.du = extent(g.all, o.din.getColumn(0, col)) * scale;
		o.dv = extent(g.all, o.din.getColumn(1, col)) * scale;
		float thick = extent(g.all, dn) * scale;
		o.dmid.set(middle(g.all)).fma(extent(g.all, dn) / 2, dn);
		Vector3f c1 = bone.transformPosition(new Vector3f(o.dmid).mul(PX));
		Quaternionf q1 = new Quaternionf().setFromUnnormalized(new Matrix3f(bone).mul(o.din));
		// on its way
		float s = Math.max(0f, Math.min(1f, (t - q.start) / q.dur));
		float w = smooth(s), turn = q.under || q.face ? 0f : (float) Math.PI * smooth((s - 0.1f) / 0.8f);
		o.way = s;
		o.gone = s >= 1f;
		float lay = (q.seg == Seg.HEAD ? 0.65f : 0.45f) * S, half = q.under ? 0f : (Math.min(thick, 1.6f * scale) + lay) / 2;
		float mu = extent(g.main, o.din.getColumn(0, col)) * scale, mv = extent(g.main, o.din.getColumn(1, col)) * scale;
		float gu = Math.min(o.su, mu * 0.94f), gv = Math.min(o.sv, mv * 0.94f); // home inside the biggest of its plates
		float slide = smooth(q.face ? (t - 24f) / 16f : s / 0.6f), out = q.face ? slide : smooth((s - 0.35f) / 0.65f);
		o.cu = mix(lu, gu, slide);
		o.cv = mix(lv, gv, slide);
		float wide = endSize(q, across), far = endSize(q, along);
		o.pu = pieces(o.su, Math.min(gu, wide));
		o.pv = pieces(o.sv, Math.min(gv, far));
		o.nu = wide > o.su * 1.02f ? Math.min(9, (int) Math.ceil(o.pu * wide / o.su)) : o.pu;
		o.nv = far > o.sv * 1.02f ? Math.min(9, (int) Math.ceil(o.pv * far / o.sv)) : o.pv;
		float fu = Math.min(o.du, lu * 0.96f), fv = Math.min(o.dv, lv * 0.96f);
		o.mu = Math.max(1, Math.min(4, (int) Math.ceil(o.du / Math.max(0.01f, fu) - 0.05f)));
		o.mv = Math.max(1, Math.min(4, (int) Math.ceil(o.dv / Math.max(0.01f, fv) - 0.05f)));
		o.eu = mix(Math.max(o.du / o.mu, fu), o.du, out);
		o.ev = mix(Math.max(o.dv / o.mv, fv), o.dv, out);
		Vector3f n0 = q0.transform(new Vector3f(0, 0, 1)), n1 = q1.transform(new Vector3f(0, 0, 1));
		float eu1 = q.under ? gu : o.du, ev1 = q.under ? gv : o.dv, deep = q.under ? thick * 0.6f : half;
		Vector3f h0 = new Vector3f(c0).fma(-half, n0).add(q0.transform(new Vector3f(q.hu * lu / 2, q.hv * lv / 2, 0)));
		Vector3f h1 = new Vector3f(c1).fma(-deep, n1).add(q1.transform(new Vector3f(q.hu * eu1 / 2, q.hv * ev1 / 2, 0)));
		Quaternionf r = new Quaternionf(q0).slerp(q1, w);
		float u = mix(lu, eu1, w), v = mix(lv, ev1, w);
		float lift = q.face ? 0f : (float) Math.sin(turn) * Math.max(Math.max(o.cu, o.eu) * 0.5f, half);
		Vector3f mid = new Vector3f(h0).lerp(h1, w).add(r.transform(new Vector3f(-q.hu * u / 2, -q.hv * v / 2, lift)));
		if (q.face) { // the visor turns over above the brow, waits there, and comes down over the face last of all
			float shut = smooth((t - PetAbove.FACE) / (PetAbove.TICKS - PetAbove.FACE)), over = smooth((t - 25f) / 16f);
			o.gone = shut > 0.52f; // (edge on just then; the animal's face plate has holes: the eyes are its helmet's)
			Quaternionf up = new Quaternionf(q1).rotateX(rad(-200f * (1f - shut)));
			Vector3f brow = new Vector3f(c1).add(q1.transform(new Vector3f(0, ev1 / 2, 0)));
			Vector3f to = brow.add(up.transform(new Vector3f(0, -ev1 / 2, -deep)));
			mid.set(c0).fma(-half, n0).lerp(to, over);
			r.set(q0).slerp(up.rotateY((float) Math.PI), over);
		}
		if (ridden && q.part() != 0) {
			mid.x += q.part() * 0.55f * at(SPLIT, t);
		}
		float home = q.face ? smooth((t - PetAbove.TICKS + 4f) / 4f) : q.under ? smooth((s - 0.5f) / 0.5f) : smooth((s - 0.72f) / 0.28f);
		o.press = 1f - home * 0.96f;
		o.thin = q.under ? 1f : mix(Math.min(1f, 1.1f * scale / thick), 1f, q.face ? slide : smooth((s - 0.2f) / 0.6f));
		o.apart = 1f - smooth((s - 0.8f) / 0.2f);
		o.suit.translation(mid).rotate(r).rotateY(turn).translate(0, 0, half);
		if (!q.under) { // turned over: it goes home inside its biggest plate, just beneath the face
			Vector3f in = middle(g.main).sub(o.dmid).mul(scale);
			float fx = in.dot(o.din.getColumn(0, col)), fy = in.dot(o.din.getColumn(1, col)), fz = in.dot(o.din.getColumn(2, col));
			float under = -fz - extent(g.main, dn) * scale / 2 + 0.12f * scale;
			o.suit.translate(-fx * home, fy * home, (under - 2 * half) * home);
		}
		o.dog.translation(mid).rotate(r).rotateY(turn + (float) Math.PI).translate(0, 0, half);
		return o;
	}

	/** The length of a panel once the shell lies round the animal. */
	private float endSize(Tile q, Vector3f a) {
		int i = q.seg.ordinal();
		float[] h = hull(q.seg), e = land[i];
		int k = axisOf(a);
		return extent(q.r, a) * (e[k + 3] - e[k]) / (h[k + 3] - h[k]) * size(pose.bone(landBone[i], landLimb[i])) * PX;
	}

	/** Into how many a panel {@code full} long is cut to slide down to {@code least}. */
	private static int pieces(float full, float least) {
		return Math.max(2, Math.min(5, (int) Math.ceil(full / Math.max(0.005f, least) - 0.01f)));
	}

	/** Where jet {@code i} (0, 1 the palms, 2, 3 the boots; the right one first) comes out, and which way it blows. */
	void jet(int i, Vector3f at, Vector3f way) {
		boolean boot = i > 1;
		float g = (i & 1) == 0 ? 1f : -1f;
		Block b = seg[(boot ? 8 : 4) + (i & 1)];
		at.set(b.point(g * (boot ? 2.05f : 6f), boot ? -0.2f : 11.8f, 0f));
		if (ridden) {
			at.x += g * 0.55f * at(SPLIT, t);
		}
		b.q.transform(way.set(0f, -1f, 0f));
	}

	/** Everything is where it belongs. */
	static boolean home(Now o) {
		return o.way >= 1f;
	}

}
