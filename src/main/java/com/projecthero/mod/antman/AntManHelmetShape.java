package com.projecthero.mod.antman;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.18.11: how the helmet is cut into slices for its fold (the client's {@code AntManHelmet} draws them; shut, the helmet is drawn
 * whole as always). Plain maths, no game classes, so a gametest can check the slices cover the head with no holes or overlaps
 * ({@link #coverageFaults}).
 *
 * <p>Head-space pixels (y down): x and z -4..4, y -8 (crown) .. 0 (chin); the face looks at -z. A seam {@link #SEAM} px up from the
 * chin splits it: below, {@link #JAW_PLATES} jaw slices a side, wedges about the vertical axis (angle 0 = the front centre, +90 = his
 * left), together all the way round; above, {@link #RIBS} slices of the top, wedges about the side-to-side axis through the seam's
 * centre {@code (0, SEAM, 0)} (0 = the front, 90 = the crown, 180 = the back), together exactly 0..180, so every point above the seam
 * is in one. Each slice is built from strips of {@link #STRIP} degrees so every point on a strip edge slides the same way. The
 * underside of the chin is left out (it only showed as loose bits while the jaw slid).
 */
public final class AntManHelmetShape {
	private AntManHelmetShape() {
	}

	public static final float SEAM = -3f;
	public static final int TOP = 0, BOTTOM = 1, FRONT = 2, BACK = 3, RIGHT = 4, LEFT = 5;
	public static final int JAW_LEFT = 0, JAW_RIGHT = 1, RIB = 2;
	public static final int JAW_PLATES = 3, RIBS = 4;
	public static final float JAW_STEP = 60f, RIB_FROM = 0f, RIB_STEP = 45f;
	public static final float STRIP = 2.5f;

	/** A slice's triangles (9 floats each) with the head face each came from. */
	public record Plate(int kind, int index, float[] tris, int[] triFace) {
	}

	private record Poly(List<float[]> v, int face) {
	}

	private static List<Plate> plates;

	public static List<Plate> plates() {
		if (plates != null) {
			return plates;
		}
		List<Plate> out = new ArrayList<>();
		for (int side = 0; side < 2; side++) {
			for (int k = 0; k < JAW_PLATES; k++) {
				float a = side == 0 ? JAW_STEP * k : -JAW_STEP * (k + 1), b = a + JAW_STEP;
				List<Poly> polys = new ArrayList<>();
				for (int f = 0; f < 6; f++) {
					if (f == TOP || f == BOTTOM) {
						continue;
					}
					Poly p = clip(face(f), 0, 1, 0, -SEAM);
					for (float s0 = a; s0 < b - 1e-3f; s0 += STRIP) {
						float s1 = Math.min(b, s0 + STRIP);
						Poly q = clip(p, cos(s0), 0, sin(s0), 0);
						q = clip(q, -cos(s1), 0, -sin(s1), 0);
						if (q.v().size() >= 3) {
							polys.add(q);
						}
					}
				}
				out.add(bake(side == 0 ? JAW_LEFT : JAW_RIGHT, k, polys));
			}
		}
		for (int k = 0; k < RIBS; k++) {
			float a = RIB_FROM + RIB_STEP * k, b = a + RIB_STEP;
			List<Poly> polys = new ArrayList<>();
			for (int f = 0; f < 6; f++) {
				if (f == BOTTOM) {
					continue;
				}
				Poly p = clip(face(f), 0, -1, 0, SEAM);
				// n . (p - C) >= 0 with C = (0, SEAM, 0)
				for (float s0 = a; s0 < b - 1e-3f; s0 += STRIP) {
					float s1 = Math.min(b, s0 + STRIP);
					float ly = -cos(s0), lz = sin(s0);
					Poly q = clip(p, 0, ly, lz, -SEAM * ly);
					float uy = cos(s1), uz = -sin(s1);
					q = clip(q, 0, uy, uz, -SEAM * uy);
					if (q.v().size() >= 3) {
						polys.add(q);
					}
				}
			}
			out.add(bake(RIB, k, polys));
		}
		plates = out;
		return out;
	}

	private static Plate bake(int kind, int index, List<Poly> polys) {
		List<float[]> tris = new ArrayList<>();
		List<Integer> tf = new ArrayList<>();
		for (Poly p : polys) {
			int n = p.v().size();
			for (int i = 1; i + 1 < n; i++) {
				float[] a = p.v().get(0), b = p.v().get(i), c = p.v().get(i + 1);
				tris.add(new float[] { a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2] });
				tf.add(p.face());
			}
		}
		float[] t = new float[tris.size() * 9];
		int[] tfa = new int[tris.size()];
		for (int i = 0; i < tris.size(); i++) {
			System.arraycopy(tris.get(i), 0, t, i * 9, 9);
			tfa[i] = tf.get(i);
		}
		return new Plate(kind, index, t, tfa);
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
		for (float[] p : q) {
			v.add(p);
		}
		return new Poly(v, face);
	}

	/** Keeps the side where {@code n . p + d >= 0}. */
	private static Poly clip(Poly in, float nx, float ny, float nz, float d) {
		List<float[]> v = new ArrayList<>();
		int n = in.v().size();
		for (int i = 0; i < n; i++) {
			float[] a = in.v().get(i), b = in.v().get((i + 1) % n);
			float da = nx * a[0] + ny * a[1] + nz * a[2] + d, db = nx * b[0] + ny * b[1] + nz * b[2] + d;
			boolean ain = da >= -1e-5f, bin = db >= -1e-5f;
			if (ain) {
				v.add(a);
				if (!bin) {
					v.add(lerp(a, b, da / (da - db)));
				}
			} else if (bin) {
				v.add(lerp(a, b, da / (da - db)));
			}
		}
		return new Poly(v, in.face());
	}

	private static float[] lerp(float[] a, float[] b, float t) {
		return new float[] { a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t };
	}

	public static float cos(float deg) {
		return (float) Math.cos(Math.toRadians(deg));
	}

	public static float sin(float deg) {
		return (float) Math.sin(Math.toRadians(deg));
	}

	/**
	 * Samples a fine grid on every head face the slices draw (all but the chin's underside) and counts the points not covered by
	 * exactly one slice triangle: 0 means no holes and no overlaps.
	 */
	public static int coverageFaults() {
		int faults = 0;
		for (int f = 0; f < 6; f++) {
			if (f == BOTTOM) {
				continue;
			}
			for (float s = -3.937f; s < 4f; s += 0.25f) {
				for (float t = -7.913f; t < 0f; t += 0.25f) {
					float[] p = switch (f) {
						case TOP -> new float[] { s, -8, t + 4 };
						case FRONT -> new float[] { s, t, -4 };
						case BACK -> new float[] { s, t, 4 };
						case RIGHT -> new float[] { -4, t, s };
						default -> new float[] { 4, t, s };
					};
					int hits = 0;
					for (Plate pl : plates()) {
						float[] tr = pl.tris();
						for (int i = 0; i < pl.triFace().length; i++) {
							if (pl.triFace()[i] == f && inside(f, p, tr, i * 9)) {
								hits++;
							}
						}
					}
					if (hits != 1) {
						faults++;
					}
				}
			}
		}
		return faults;
	}

	/** {@code p} in the triangle at {@code o}, in the face's own 2D plane. */
	private static boolean inside(int f, float[] p, float[] t, int o) {
		int ia = f == RIGHT || f == LEFT ? 2 : 0, ib = f == TOP ? 2 : 1;
		float px = p[ia], py = p[ib];
		float ax = t[o + ia], ay = t[o + ib], bx = t[o + 3 + ia], by = t[o + 3 + ib], cx = t[o + 6 + ia], cy = t[o + 6 + ib];
		float d1 = (px - bx) * (ay - by) - (ax - bx) * (py - by);
		float d2 = (px - cx) * (by - cy) - (bx - cx) * (py - cy);
		float d3 = (px - ax) * (cy - ay) - (cx - ax) * (py - ay);
		boolean neg = d1 < 0 || d2 < 0 || d3 < 0, pos = d1 > 0 || d2 > 0 || d3 > 0;
		return !(neg && pos);
	}
}
