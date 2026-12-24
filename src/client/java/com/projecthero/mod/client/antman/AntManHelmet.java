package com.projecthero.mod.client.antman;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * v0.18.11 helmet v2 (user: "i want the mask to be split in half horizontally just above the mouth and then the bottom half folds away
 * to the sides around the back of the head and then the top folds away up and around to the back of the head").
 *
 * <p>The helmet is the suit skin's head and hat layers, cut into plates: a seam {@link #SEAM} px up from the chin (just above the
 * mouth) splits it; below it four jaw plates a side (wedges about the head's vertical axis, parting at the front centre), above it
 * six ribs (wedges about the side-to-side axis through the head's centre: brow and eyes at the front, crown, back). Opening, the
 * seam parts, the jaw plates swing out and slide round the sides to the back, then the ribs roll up over the crown and down the back.
 * Every plate follows the head's square curve as it slides ({@link #slide}): a point keeps its angle-relative place on the square,
 * so a plate bends round the corners instead of cutting across them. Plates further from home ride a little further out, so they
 * stack over each other at the back of the neck (the collar) instead of clipping. Each plate has an inner face, a rim along its cut
 * edges and the suit's head layer and hat layer outside, all clear of the wearer's own hat layer (4.5 px) so it never pokes through.
 *
 * <p>Head-space pixels (y down): x and z -4..4, y -8 (crown) .. 0 (chin); centre {@code (0, -4, 0)}; the face looks at -z.
 */
final class AntManHelmet {
	private AntManHelmet() {
	}

	/** The seam: 3 px up from the chin, just above the mouth rows of a skin's face. */
	static final float SEAM = -3f;
	/** Inner face, head layer and hat layer: half-sizes past the 4 px head (the wearer's hat layer is 4.5). */
	private static final float INNER = 0.56f, HEAD = 0.8f, HAT = 1.05f;
	/** How much further out each stacked plate rides. */
	private static final float LAYER = 0.12f;
	/** Where the folded stack tucks to: low on the back of the neck. */
	private static final float NECK_Y = 0.6f, NECK_Z = 3.2f;

	private static final int TOP = 0, BOTTOM = 1, FRONT = 2, BACK = 3, RIGHT = 4, LEFT = 5;

	/** A plate's triangles (9 floats each) and rim segments (6 floats each), with the head face each came from. */
	private record Plate(int kind, int index, float[] tris, int[] triFace, float[] rims, int[] rimFace) {
	}

	static final int JAW_LEFT = 0, JAW_RIGHT = 1, RIB = 2;
	static final int JAW_PLATES = 4, RIBS = 6;
	private static final float RIB_FROM = -15f, RIB_STEP = 35f;

	private static List<Plate> plates;

	// ---------------------------------------------------------------- building the plates (once)

	/** A convex polygon on one head face; {@code cut[i]}: the edge from vertex i to i+1 was made by a cut (it gets a rim). */
	private record Poly(List<float[]> v, List<Boolean> cut, int face) {
	}

	private static Poly face(int face) {
		float[][] q = switch (face) {
			case TOP -> new float[][] { { -4, -8, -4 }, { 4, -8, -4 }, { 4, -8, 4 }, { -4, -8, 4 } };
			case BOTTOM -> new float[][] { { -4, 0, -4 }, { 4, 0, -4 }, { 4, 0, 4 }, { -4, 0, 4 } };
			case FRONT -> new float[][] { { -4, -8, -4 }, { 4, -8, -4 }, { 4, 0, -4 }, { -4, 0, -4 } };
			case BACK -> new float[][] { { -4, -8, 4 }, { 4, -8, 4 }, { 4, 0, 4 }, { -4, 0, 4 } };
			case RIGHT -> new float[][] { { -4, -8, -4 }, { -4, -8, 4 }, { -4, 0, 4 }, { -4, 0, -4 } };
			default -> new float[][] { { 4, -8, -4 }, { 4, -8, 4 }, { 4, 0, 4 }, { 4, 0, -4 } };
		};
		List<float[]> v = new ArrayList<>();
		List<Boolean> c = new ArrayList<>();
		for (float[] p : q) {
			v.add(p);
			c.add(false);
		}
		return new Poly(v, c, face);
	}

	/** Keeps the side where {@code n . p + d >= 0}; the new edge along the plane is a cut. */
	private static Poly clip(Poly in, float nx, float ny, float nz, float d) {
		List<float[]> v = new ArrayList<>();
		List<Boolean> c = new ArrayList<>();
		int n = in.v().size();
		for (int i = 0; i < n; i++) {
			float[] a = in.v().get(i), b = in.v().get((i + 1) % n);
			boolean cutAB = in.cut().get(i);
			float da = nx * a[0] + ny * a[1] + nz * a[2] + d, db = nx * b[0] + ny * b[1] + nz * b[2] + d;
			boolean ain = da >= -1e-5f, bin = db >= -1e-5f;
			if (ain) {
				v.add(a);
				c.add(cutAB);
				if (!bin) {
					v.add(lerp(a, b, da / (da - db)));
					c.add(true);
				}
			} else if (bin) {
				v.add(lerp(a, b, da / (da - db)));
				c.add(cutAB);
			}
		}
		return new Poly(v, c, in.face());
	}

	private static float[] lerp(float[] a, float[] b, float t) {
		return new float[] { a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t };
	}

	private static float cos(float deg) {
		return (float) Math.cos(Math.toRadians(deg));
	}

	private static float sin(float deg) {
		return (float) Math.sin(Math.toRadians(deg));
	}

	private static List<Plate> plates() {
		if (plates != null) {
			return plates;
		}
		List<Plate> out = new ArrayList<>();
		// the jaw: below the seam, wedges about the vertical axis (angle 0 = the front centre, +90 = his left)
		for (int side = 0; side < 2; side++) {
			for (int k = 0; k < JAW_PLATES; k++) {
				float a = side == 0 ? 45f * k : -45f * (k + 1), b = a + 45f;
				List<Poly> polys = new ArrayList<>();
				for (int f = 0; f < 6; f++) {
					if (f == TOP) {
						continue;
					}
					Poly p = clip(face(f), 0, 1, 0, -SEAM);
					p = clip(p, cos(a), 0, sin(a), 0);
					p = clip(p, -cos(b), 0, -sin(b), 0);
					if (p.v().size() >= 3) {
						polys.add(p);
					}
				}
				out.add(bake(side == 0 ? JAW_LEFT : JAW_RIGHT, k, polys));
			}
		}
		// the top: above the seam, wedges about the side-to-side axis through the centre (0 = the front, 90 = the crown, 180 = the back)
		for (int k = 0; k < RIBS; k++) {
			float a = RIB_FROM + RIB_STEP * k, b = a + RIB_STEP;
			List<Poly> polys = new ArrayList<>();
			for (int f = 0; f < 6; f++) {
				if (f == BOTTOM) {
					continue;
				}
				Poly p = clip(face(f), 0, -1, 0, SEAM);
				// n . (p - C) >= 0 with C = (0, -4, 0)
				float ly = -cos(a), lz = sin(a);
				p = clip(p, 0, ly, lz, 4 * ly);
				float uy = cos(b), uz = -sin(b);
				p = clip(p, 0, uy, uz, 4 * uy);
				if (p.v().size() >= 3) {
					polys.add(p);
				}
			}
			out.add(bake(RIB, k, polys));
		}
		plates = out;
		return out;
	}

	/** Fans each polygon into triangles split down to about a pixel (so they bend smoothly round the head), and its cut edges into rims. */
	private static Plate bake(int kind, int index, List<Poly> polys) {
		List<float[]> tris = new ArrayList<>();
		List<Integer> tf = new ArrayList<>();
		List<float[]> rims = new ArrayList<>();
		List<Integer> rf = new ArrayList<>();
		for (Poly p : polys) {
			int n = p.v().size();
			for (int i = 1; i + 1 < n; i++) {
				split(p.v().get(0), p.v().get(i), p.v().get(i + 1), p.face(), tris, tf);
			}
			for (int i = 0; i < n; i++) {
				if (!p.cut().get(i)) {
					continue;
				}
				float[] a = p.v().get(i), b = p.v().get((i + 1) % n);
				float len = dist(a, b);
				int steps = Math.max(1, (int) Math.ceil(len / 1.0f));
				for (int s = 0; s < steps; s++) {
					float[] x = lerp(a, b, s / (float) steps), y = lerp(a, b, (s + 1) / (float) steps);
					rims.add(new float[] { x[0], x[1], x[2], y[0], y[1], y[2] });
					rf.add(p.face());
				}
			}
		}
		float[] t = new float[tris.size() * 9];
		int[] tfa = new int[tris.size()];
		for (int i = 0; i < tris.size(); i++) {
			System.arraycopy(tris.get(i), 0, t, i * 9, 9);
			tfa[i] = tf.get(i);
		}
		float[] r = new float[rims.size() * 6];
		int[] rfa = new int[rims.size()];
		for (int i = 0; i < rims.size(); i++) {
			System.arraycopy(rims.get(i), 0, r, i * 6, 6);
			rfa[i] = rf.get(i);
		}
		return new Plate(kind, index, t, tfa, r, rfa);
	}

	private static float dist(float[] a, float[] b) {
		float x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
		return (float) Math.sqrt(x * x + y * y + z * z);
	}

	private static void split(float[] a, float[] b, float[] c, int face, List<float[]> out, List<Integer> faces) {
		float ab = dist(a, b), bc = dist(b, c), ca = dist(c, a);
		if (Math.max(ab, Math.max(bc, ca)) <= 1.25f) {
			out.add(new float[] { a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2] });
			faces.add(face);
			return;
		}
		// halve the longest edge
		if (ab >= bc && ab >= ca) {
			float[] m = lerp(a, b, 0.5f);
			split(a, m, c, face, out, faces);
			split(m, b, c, face, out, faces);
		} else if (bc >= ca) {
			float[] m = lerp(b, c, 0.5f);
			split(a, b, m, face, out, faces);
			split(a, m, c, face, out, faces);
		} else {
			float[] m = lerp(c, a, 0.5f);
			split(a, b, m, face, out, faces);
			split(m, b, c, face, out, faces);
		}
	}

	// ---------------------------------------------------------------- texture

	/** The skin's head-layer UV (pixels) of a point on {@code face}; the hat layer is 32 px to the right. */
	private static float u(int face, float[] p) {
		return switch (face) {
			case FRONT -> 12 + p[0];
			case BACK -> 28 - p[0];
			case RIGHT -> 4 - p[2];
			case LEFT -> 20 + p[2];
			case TOP -> 12 + p[0];
			default -> 20 + p[0];
		};
	}

	private static float v(int face, float[] p) {
		return switch (face) {
			case TOP, BOTTOM -> 4 - p[2];
			default -> 16 + p[1];
		};
	}

	// ---------------------------------------------------------------- animation

	private static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

	/** Opening stages from the fold {@code f} (0 on .. 1 away): the seam, the jaw, the top; each eases, with a slight overlap. */
	static float seam(float f) {
		return smooth(f / 0.2f);
	}

	static float jaw(float f) {
		return smooth((f - 0.12f) / 0.48f);
	}

	static float top(float f) {
		return smooth((f - 0.42f) / 0.48f);
	}

	/** The last stage: the nested stack shrinks into the collar at the back of the neck (Pym tech; nothing is left sticking out). */
	static float tuck(float f) {
		return smooth((f - 0.8f) / 0.2f);
	}

	/** A plate's pose: how far it has slid (degrees), its vertical shift (px) and how far past the 4 px head its inner face sits. */
	private static float[] state(Plate pl, float f) {
		float s = seam(f), j = jaw(f), k = top(f);
		if (pl.kind() == RIB) {
			float from = RIB_FROM + RIB_STEP * pl.index();
			float to = 165f; // every rib ends nested in the same place
			float slide = (to - from) * k;
			float dy = -0.45f * s * (1f - k);
			float out = INNER + 0.45f * (float) Math.sin(Math.PI * k) + LAYER * (4 + (RIBS - 1 - pl.index())) * k;
			return new float[] { slide, dy, out, k > 0.002f || s > 0.002f ? 1f : 0f, tuck(f) };
		}
		float from = 45f * pl.index();
		float to = 135f; // every jaw plate ends nested at the back
		float slide = (to - from) * j * (pl.kind() == JAW_LEFT ? 1f : -1f);
		float dy = 0.45f * s * (1f - 0.5f * k);
		float out = INNER + 0.5f * (float) Math.sin(Math.PI * j) + LAYER * (JAW_PLATES - 1 - pl.index()) * j;
		return new float[] { slide, dy, out, j > 0.002f || s > 0.002f ? 1f : 0f, tuck(f) };
	}

	/** The half-size of the head's square at {@code deg} from a face's centre. */
	private static float square(float deg) {
		return 4f / Math.max(Math.abs(cos(deg)), Math.abs(sin(deg)));
	}

	/** {@code p} slid {@code by} degrees round the head's curve (jaw: about the vertical axis; ribs: about the side-to-side axis). */
	private static float[] slide(int kind, float[] p, float[] st, float out, float[] dst) {
		slide(kind, p, st[0], st[1], out, dst);
		float tk = st[4];
		if (tk > 0f) {
			float sc = 1f - 0.5f * tk, sy = sc * (1f - 0.25f * tk);
			dst[0] = dst[0] * sc;
			dst[1] = NECK_Y + (dst[1] - NECK_Y) * sy;
			dst[2] = NECK_Z + (dst[2] - NECK_Z) * sc;
		}
		return dst;
	}

	private static float[] slide(int kind, float[] p, float by, float dy, float out, float[] dst) {
		float x = p[0], y = p[1], z = p[2];
		if (kind == RIB) {
			float qy = y + 4f, qz = z;
			float r = (float) Math.sqrt(qy * qy + qz * qz);
			float phi = (float) Math.toDegrees(Math.atan2(-qy, -qz));
			float rho = r / square(phi);
			float np = phi + by;
			float rr = rho * square(np);
			y = -sin(np) * rr - 4f;
			z = -cos(np) * rr;
		} else {
			float r = (float) Math.sqrt(x * x + z * z);
			float psi = (float) Math.toDegrees(Math.atan2(x, -z));
			float rho = r / square(psi);
			float np = psi + by;
			float rr = rho * square(np);
			x = sin(np) * rr;
			z = -cos(np) * rr;
		}
		y += dy;
		float k = (4f + out) / 4f;
		dst[0] = x * k;
		dst[1] = (y + 4f) * k - 4f;
		dst[2] = z * k;
		return dst;
	}

	// ---------------------------------------------------------------- drawing

	/** Draws the plated helmet at fold {@code f} in the head's frame (the pose is already the head's), tinted {@code color}. */
	static void draw(PoseStack pose, VertexConsumer vc, int light, int overlay, int color, float f) {
		PoseStack.Pose last = pose.last();
		int dark = shade(color, 0.42f), rim = shade(color, 0.62f);
		float[] a = new float[3], b = new float[3], c = new float[3], d = new float[3], tmp = new float[3];
		for (Plate pl : plates()) {
			float[] st = state(pl, f);
			float inner = st[2], head = st[2] + (HEAD - INNER), hat = st[2] + (HAT - INNER);
			float[] t = pl.tris();
			for (int i = 0; i < pl.triFace().length; i++) {
				int face = pl.triFace()[i];
				float[] p0 = { t[i * 9], t[i * 9 + 1], t[i * 9 + 2] }, p1 = { t[i * 9 + 3], t[i * 9 + 4], t[i * 9 + 5] },
						p2 = { t[i * 9 + 6], t[i * 9 + 7], t[i * 9 + 8] };
				// inside face (dark), the suit's head layer, then its hat layer
				tri(last, vc, pl.kind(), st, inner, p0, p1, p2, face, 0, dark, light, overlay, a, b, c);
				tri(last, vc, pl.kind(), st, head, p0, p1, p2, face, 0, color, light, overlay, a, b, c);
				tri(last, vc, pl.kind(), st, hat, p0, p1, p2, face, 32, color, light, overlay, a, b, c);
			}
			float[] r = pl.rims();
			// rims (the plate's thickness along its cuts) only once it moves: shut, the helmet reads as one piece
			for (int i = 0; st[3] > 0f && i < pl.rimFace().length; i++) {
				int face = pl.rimFace()[i];
				float[] p0 = { r[i * 6], r[i * 6 + 1], r[i * 6 + 2] }, p1 = { r[i * 6 + 3], r[i * 6 + 4], r[i * 6 + 5] };
				slide(pl.kind(), p0, st, inner, a);
				slide(pl.kind(), p1, st, inner, b);
				slide(pl.kind(), p1, st, head, c);
				slide(pl.kind(), p0, st, head, d);
				float[] mid = lerp(p0, p1, 0.5f);
				float uu = u(face, mid) / 64f, vv = v(face, mid) / 64f;
				// the rim faces along the cut: across the plate's thickness
				float ex = b[0] - a[0], ey = b[1] - a[1], ez = b[2] - a[2], ox = d[0] - a[0], oy = d[1] - a[1], oz = d[2] - a[2];
				float nx = ey * oz - ez * oy, ny = ez * ox - ex * oz, nz = ex * oy - ey * ox;
				float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
				if (len < 1e-6f) {
					continue;
				}
				nx /= len;
				ny /= len;
				nz /= len;
				vert(last, vc, a, uu, vv, rim, light, overlay, nx, ny, nz);
				vert(last, vc, b, uu, vv, rim, light, overlay, nx, ny, nz);
				vert(last, vc, c, uu, vv, rim, light, overlay, nx, ny, nz);
				vert(last, vc, d, uu, vv, rim, light, overlay, nx, ny, nz);
			}
		}
	}

	private static void tri(PoseStack.Pose last, VertexConsumer vc, int kind, float[] st, float out, float[] p0, float[] p1, float[] p2, int face,
			int uOff, int color, int light, int overlay, float[] a, float[] b, float[] c) {
		slide(kind, p0, st, out, a);
		slide(kind, p1, st, out, b);
		slide(kind, p2, st, out, c);
		float ex = b[0] - a[0], ey = b[1] - a[1], ez = b[2] - a[2], fx = c[0] - a[0], fy = c[1] - a[1], fz = c[2] - a[2];
		float nx = ey * fz - ez * fy, ny = ez * fx - ex * fz, nz = ex * fy - ey * fx;
		// point it away from the head's centre
		float cx = a[0], cy = a[1] + 4f, cz = a[2];
		if (nx * cx + ny * cy + nz * cz < 0) {
			nx = -nx;
			ny = -ny;
			nz = -nz;
		}
		float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (len < 1e-7f) {
			return;
		}
		nx /= len;
		ny /= len;
		nz /= len;
		vert(last, vc, a, (u(face, p0) + uOff) / 64f, v(face, p0) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, b, (u(face, p1) + uOff) / 64f, v(face, p1) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, c, (u(face, p2) + uOff) / 64f, v(face, p2) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, c, (u(face, p2) + uOff) / 64f, v(face, p2) / 64f, color, light, overlay, nx, ny, nz);
	}

	private static void vert(PoseStack.Pose last, VertexConsumer vc, float[] p, float u, float v, int color, int light, int overlay, float nx, float ny,
			float nz) {
		vc.addVertex(last, p[0] / 16f, p[1] / 16f, p[2] / 16f).setColor(color).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(last, nx, ny,
				nz);
	}

	private static int shade(int argb, float k) {
		int r = (int) (((argb >> 16) & 0xFF) * k), g = (int) (((argb >> 8) & 0xFF) * k), b = (int) ((argb & 0xFF) * k);
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}
}
