package com.projecthero.mod.ironman;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.18.11: the shape of the folding helmet ({@link IronManFoldingHelmet} says when). The suit's own helmet boxes cut into slices, the
 * way {@code antman.AntManHelmetShape} does it, but sliding along the head's outline by <b>length</b> (a plate keeps its size and only
 * bends as it passes a corner), telescoping (the front slice reaches the next one and takes it along), and packing flat into a housing
 * on the body instead of vanishing.
 *
 * <p>Pixels, y down, vanilla model space: the head is x and z -4..4, y -8..0 round the neck's pivot (0,0,0), the face looks at -z, +x
 * is the wearer's left. The body shares the pivot. No game classes: a gametest and an offline viewer run it too
 * ({@code scratchpad/v01811/fold}).
 *
 * <p>Side outline {@code s}: 0 = chin, 8 = brow, 16 = back of the crown, 24 = nape. The seam is {@link #SEAM} px up: above it
 * {@link #RIBS} ribs, {@code s} 3..21, each also covering its wedge of the head's sides (rays to the seam's middle). Below it the jaw,
 * seen from above: {@code s} 0 = the front centre, 4 / 12 = the corners, 16 = the back centre, {@link #JAWS} slices a side. The
 * faceplate is the 6 x 6 px of the face.
 */
public final class IronManHelmetFoldMesh {
	private IronManHelmetFoldMesh() {
	}

	/** One triangle corner run: positions in body pixels, texture in texels of the 64 px skin, the outward normal. */
	@FunctionalInterface
	public interface Sink {
		void quad(float[] p, float[] uv, float nx, float ny, float nz, float shade);
	}

	/** The size of the helmet's two boxes past the head. */
	public record Fit(float inner, float outer) {
	}

	public static final Fit SKIN = new Fit(0.05f, 0.5f);

	public static final float SEAM = 3f;
	public static final int RIBS = 4, JAWS = 3, LAYERS = 8;
	static final float[] RIB_CUT = { 3f, 7.5f, 12f, 16.5f, 21f };
	static final float[] JAW_CUT = { 0f, 5.25f, 10.5f, 16f };
	private static final float STRIP = 0.25f;
	/** Unsealed: the inner box this far out (its lining still clears the hair layer at 0.5), the outer detail this far over it. */
	private static final float CLEAR = 0.76f, DETAIL = 0.04f, THICK = 0.19f;
	/** Stacked slices this far apart. */
	private static final float LAYER = 0.25f;

	private static final int FRONT = 0, TOP = 1, BACK = 2, RIGHT = 3, LEFT = 4;
	private static final int RIB = 0, JAW_L = 1, JAW_R = 2, PLATE = 3;

	/** Quads of one slice. Per corner {@code a} (x for ribs and the plate, y for the jaw), {@code s}, {@code rho} (1 on the outline). */
	private static final class Slice {
		final int kind, index, layer;
		final float s0, s1;
		final List<float[]> quads = new ArrayList<>();
		final List<Integer> faces = new ArrayList<>();
		final List<float[]> rims = new ArrayList<>();

		Slice(int kind, int index, int layer, float s0, float s1) {
			this.kind = kind;
			this.index = index;
			this.layer = layer;
			this.s0 = s0;
			this.s1 = s1;
		}

		/** Corners in order round the quad, outward winding. */
		void quad(int face, float a0, float s0, float r0, float a1, float s1, float r1, float a2, float s2, float r2, float a3, float s3, float r3) {
			quads.add(new float[] { a0, s0, r0, a1, s1, r1, a2, s2, r2, a3, s3, r3 });
			faces.add(face);
		}

		void rim(float a0, float s0, float r0, float a1, float s1, float r1) {
			rims.add(new float[] { a0, s0, r0, a1, s1, r1 });
		}
	}

	private static List<Slice> slices;

	private static List<Slice> slices() {
		if (slices != null) {
			return slices;
		}
		List<Slice> out = new ArrayList<>();
		for (int k = 0; k < RIBS; k++) {
			Slice r = new Slice(RIB, k, 3 + (RIBS - 1 - k), RIB_CUT[k], RIB_CUT[k + 1]);
			for (float s = r.s0; s < r.s1 - 1e-4f; s += STRIP) {
				float e = s + STRIP;
				int face = s < 8f ? FRONT : s < 16f ? TOP : BACK;
				if (s < 7f) { // beside the faceplate
					across(r, face, -4f, -3f, s, e);
					across(r, face, 3f, 4f, s, e);
					r.rim(-3f, s, 1f, -3f, e, 1f);
					r.rim(3f, e, 1f, 3f, s, 1f);
				} else {
					across(r, face, -4f, 4f, s, e);
				}
				r.quad(LEFT, 4f, s, 1f, 4f, e, 1f, 4f, e, 0f, 4f, s, 0f);
				r.quad(RIGHT, -4f, e, 1f, -4f, s, 1f, -4f, s, 0f, -4f, e, 0f);
			}
			if (k == 0) {
				r.rim(-4f, r.s0, 1f, -3f, r.s0, 1f);
				r.rim(3f, r.s0, 1f, 4f, r.s0, 1f);
				r.rim(-3f, 7f, 1f, 3f, 7f, 1f);
			} else {
				r.rim(-4f, r.s0, 1f, 4f, r.s0, 1f);
			}
			r.rim(4f, r.s1, 1f, -4f, r.s1, 1f);
			for (int side = -4; side <= 4; side += 8) {
				r.rim(side, r.s0, 0f, side, r.s0, 1f);
				r.rim(side, r.s1, 1f, side, r.s1, 0f);
			}
			out.add(r);
		}
		for (int side = 0; side < 2; side++) {
			boolean left = side == 0;
			for (int k = 0; k < JAWS; k++) {
				Slice j = new Slice(left ? JAW_L : JAW_R, k, JAWS - 1 - k, JAW_CUT[k], JAW_CUT[k + 1]);
				for (float s = j.s0; s < j.s1 - 1e-4f; s += STRIP) {
					float e = s + STRIP, top = s < 3f ? -1f : -SEAM;
					int face = s < 4f ? FRONT : s >= 12f ? BACK : left ? LEFT : RIGHT;
					if (left) {
						j.quad(face, top, s, 1f, top, e, 1f, 0f, e, 1f, 0f, s, 1f);
					} else {
						j.quad(face, top, e, 1f, top, s, 1f, 0f, s, 1f, 0f, e, 1f);
					}
					j.rim(top, s, 1f, top, e, 1f);
					j.rim(0f, e, 1f, 0f, s, 1f);
				}
				float t0 = k == 0 ? -1f : -SEAM;
				j.rim(t0, j.s0, 1f, 0f, j.s0, 1f);
				j.rim(-SEAM, j.s1, 1f, 0f, j.s1, 1f);
				if (k == 0) {
					j.rim(-SEAM, 3f, 1f, -1f, 3f, 1f);
				}
				out.add(j);
			}
		}
		Slice p = new Slice(PLATE, 0, LAYERS - 1, 1f, 7f);
		for (float s = 1f; s < 7f - 1e-4f; s += STRIP) {
			across(p, FRONT, -3f, 3f, s, s + STRIP);
			p.rim(-3f, s, 1f, -3f, s + STRIP, 1f);
			p.rim(3f, s, 1f, 3f, s + STRIP, 1f);
		}
		p.rim(-3f, 1f, 1f, 3f, 1f, 1f);
		p.rim(-3f, 7f, 1f, 3f, 7f, 1f);
		out.add(p);
		slices = out;
		return out;
	}

	/** A strip of the front, the crown or the back, {@code x0..x1}. */
	private static void across(Slice r, int face, float x0, float x1, float s, float e) {
		r.quad(face, x0, e, 1f, x1, e, 1f, x1, s, 1f, x0, s, 1f);
	}

	// ---------------------------------------------------------------- where a point is

	/** The head's outline from the side at {@code s}: y and z. */
	private static void side(float s, float[] o) {
		if (s <= 8f) {
			o[0] = -s;
			o[1] = -4f;
		} else if (s <= 16f) {
			o[0] = -8f;
			o[1] = s - 12f;
		} else {
			o[0] = s - 24f;
			o[1] = 4f;
		}
	}

	/** The head's outline from above at {@code s}: x (toward the slice's own side) and z. */
	private static void above(float s, float[] o) {
		if (s <= 4f) {
			o[0] = s;
			o[1] = -4f;
		} else if (s <= 12f) {
			o[0] = 4f;
			o[1] = s - 8f;
		} else {
			o[0] = 16f - s;
			o[1] = 4f;
		}
	}

	/** The point on the head itself (before anything moves), for its texel. */
	private static void home(int kind, float a, float s, float rho, float[] q, float[] p) {
		if (kind == RIB || kind == PLATE) {
			side(s, q);
			p[0] = a;
			p[1] = -SEAM + (q[0] + SEAM) * rho;
			p[2] = q[1] * rho;
		} else {
			above(s, q);
			p[0] = kind == JAW_L ? q[0] : -q[0];
			p[1] = a;
			p[2] = q[1];
		}
	}

	private static float u(int face, float[] p) {
		return switch (face) {
			case FRONT, TOP -> 12f + p[0];
			case BACK -> 28f - p[0];
			case RIGHT -> 4f - p[2];
			default -> 20f + p[2];
		};
	}

	private static float v(int face, float[] p) {
		return face == TOP ? 4f - p[2] : 16f + p[1];
	}

	// ---------------------------------------------------------------- the housing

	/**
	 * The folded plates stand in a plane leaning back from the body: {@code up} px along it from its foot, {@code out} px away from the
	 * back. Foot at the top of the shoulder blades, tip behind the nape, clear of the head box above it.
	 */
	private static final float FOOT_Y = 4.3f, FOOT_Z = 2.35f, LEAN_Y = -0.956f, LEAN_Z = 0.292f;
	private static final float PITCH = 0.2f;

	private static void pack(float x, float up, float out, float[] p) {
		p[0] = x;
		p[1] = FOOT_Y + LEAN_Y * up + LEAN_Z * out;
		p[2] = FOOT_Z + LEAN_Z * up - LEAN_Y * out;
	}

	private static float tall(Slice sl) {
		return 3.4f + 0.19f * sl.layer;
	}

	/** Where a slice's point lies once folded: every slice a flat plate, the later ones further out and standing a little higher. */
	private static void folded(Slice sl, float a, float s, float rho, float extra, float[] p) {
		float t = (s - sl.s0) / (sl.s1 - sl.s0), x, up, out;
		float tall = tall(sl);
		if (sl.kind == JAW_L || sl.kind == JAW_R) {
			x = 0.12f + 3.05f * (1f - t);
			if (sl.kind == JAW_R) {
				x = -x;
			}
			up = tall * (-a / SEAM);
		} else {
			float half = sl.kind == PLATE ? 2.75f : 3.0f + 0.05f * sl.layer;
			x = a / (sl.kind == PLATE ? 3f : 4f) * half;
			up = tall * (1f - t);
		}
		// the plates converge at the foot and fan out toward the mouth
		out = 0.2f + PITCH * sl.layer * (0.5f + 0.5f * up / tall) + extra - (sl.kind == RIB ? (1f - rho) * 0.4f : 0f);
		pack(x, up, out, p);
	}

	// ---------------------------------------------------------------- one slice, now

	/** How a slice stands at a fold: worked out once a frame. */
	private static final class State {
		float slide, out, tuck, kick, wing;
		/** The head's turn against the body, faded out as the slice goes down (row major). */
		final float[] turn = new float[9];
		float dx, dy, dz, swell;
		float[] headTurn, headAt;
	}

	private static State state(Slice sl, float f, Fit fit, float[] headTurn, float[] headAt) {
		State st = new State();
		st.headTurn = headTurn;
		st.headAt = headAt;
		float un = IronManFoldingHelmet.unseal(f);
		float roll = IronManFoldingHelmet.roll(f);
		st.tuck = IronManFoldingHelmet.tuck(f, sl.layer);
		float lift = 0f;
		if (sl.kind == RIB) {
			float front = 13.5f * roll;
			st.slide = Math.max(0f, front - (sl.s0 - RIB_CUT[0]));
			lift = LAYER * (RIBS - 1 - sl.index) * IronManFoldingHelmet.smooth(roll * 7f);
		} else if (sl.kind == PLATE) {
			float up = IronManFoldingHelmet.faceplate(f);
			st.slide = 8f * up + 6f * roll;
			lift = LAYER * 1.1f * IronManFoldingHelmet.smooth(up * 6f) + LAYER * 3f * IronManFoldingHelmet.smooth(roll * 7f);
			st.kick = 1.5f * (float) Math.sin(Math.PI * Math.min(1f, up * 1.15f)) * (up < 0.87f ? 1f : 0f);
		} else {
			float jaw = IronManFoldingHelmet.jaw(f);
			st.slide = Math.max(0f, JAW_CUT[2] * jaw - sl.s0);
			lift = LAYER * (JAWS - 1 - sl.index) * IronManFoldingHelmet.smooth(jaw * 7f);
		}
		st.out = fit.inner() + (CLEAR - fit.inner()) * un + lift;
		st.wing = IronManFoldingHelmet.smooth(st.tuck / 0.45f);
		// the head's turn fades as the slice goes down onto the body: a slerp of the rotation, by way of its axis and angle
		blend(headTurn, 1f - st.tuck, st.turn);
		st.dx = headAt[0] * (1f - st.tuck);
		st.dy = headAt[1] * (1f - st.tuck);
		st.dz = headAt[2] * (1f - st.tuck);
		// a square box turning inside another needs room at its corners
		float cos = Math.max(-1f, Math.min(1f, (headTurn[0] + headTurn[4] + headTurn[8] - 1f) / 2f));
		st.swell = 1.1f * (float) Math.sqrt(Math.max(0f, 1f - cos * cos)) * 4f * st.tuck * (1f - st.tuck);
		return st;
	}

	/** {@code r} turned only {@code k} of its angle. */
	private static void blend(float[] r, float k, float[] o) {
		float cos = Math.max(-1f, Math.min(1f, (r[0] + r[4] + r[8] - 1f) / 2f));
		float ax = r[7] - r[5], ay = r[2] - r[6], az = r[3] - r[1];
		float len = (float) Math.sqrt(ax * ax + ay * ay + az * az);
		if (len < 1e-5f || k >= 1f) {
			System.arraycopy(k >= 1f ? r : ID, 0, o, 0, 9);
			return;
		}
		ax /= len;
		ay /= len;
		az /= len;
		double ang = Math.acos(cos) * k;
		float c = (float) Math.cos(ang), s = (float) Math.sin(ang), t = 1f - c;
		o[0] = t * ax * ax + c;
		o[1] = t * ax * ay - s * az;
		o[2] = t * ax * az + s * ay;
		o[3] = t * ax * ay + s * az;
		o[4] = t * ay * ay + c;
		o[5] = t * ay * az - s * ax;
		o[6] = t * ax * az - s * ay;
		o[7] = t * ay * az + s * ax;
		o[8] = t * az * az + c;
	}

	public static final float[] ID = { 1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f };

	/** A point of the slice in body pixels; {@code extra} past the slice's inner box. */
	private static void at(Slice sl, State st, float a, float s, float rho, float extra, float[] q, float[] w, float[] p) {
		float x, y, z, out = st.out + extra + st.swell;
		if (sl.kind == RIB || sl.kind == PLATE) {
			side(s + st.slide, q);
			float r = rho + (1f - rho) * 0.85f * st.wing;
			x = a;
			y = -SEAM + (q[0] + SEAM) * r;
			z = q[1] * r;
			if (sl.kind == PLATE) { // it swings up off the face, chin first
				out += st.kick * (7f - s) / 6f;
			}
		} else {
			above(s + st.slide, q);
			x = sl.kind == JAW_L ? q[0] : -q[0];
			y = a;
			z = q[1];
		}
		float k = (4f + out) / 4f;
		x *= k;
		y = (y + 4f) * k - 4f;
		z *= k;
		p[0] = st.turn[0] * x + st.turn[1] * y + st.turn[2] * z + st.dx;
		p[1] = st.turn[3] * x + st.turn[4] * y + st.turn[5] * z + st.dy;
		p[2] = st.turn[6] * x + st.turn[7] * y + st.turn[8] * z + st.dz;
		if (st.tuck > 0f) {
			folded(sl, a, s, rho, extra * (1f - 0.35f * st.tuck), w);
			float t = st.tuck, in = t * t; // down first, then in: never through the nape
			p[0] += (w[0] - p[0]) * t;
			p[1] += (w[1] - p[1]) * t;
			p[2] += (w[2] - p[2]) * in + 0.9f * (float) Math.sin(Math.PI * t);
			if (t < 1f) {
				keepOut(st.headTurn, st.headAt, p);
			}
		}
	}

	/** On its way down past a turned head: a corner that would cut into it is slid out by the nearest side or the back. */
	private static void keepOut(float[] r, float[] o, float[] p) {
		float ax = p[0] - o[0], ay = p[1] - o[1], az = p[2] - o[2];
		float x = r[0] * ax + r[3] * ay + r[6] * az, y = r[1] * ax + r[4] * ay + r[7] * az, z = r[2] * ax + r[5] * ay + r[8] * az;
		float wall = 4f + SKIRT, sides = wall - Math.abs(x), back = wall - z;
		if (sides <= 0f || back <= 0f || y > 0f || y < -8f || z < -wall) {
			return;
		}
		if (sides < back) {
			x = Math.copySign(wall, x);
		} else {
			z = wall;
		}
		p[0] = r[0] * x + r[1] * y + r[2] * z + o[0];
		p[1] = r[3] * x + r[4] * y + r[5] * z + o[1];
		p[2] = r[6] * x + r[7] * y + r[8] * z + o[2];
	}

	/** How far off the bare head a slice always stays, px. */
	private static final float SKIRT = 0.08f;

	// ---------------------------------------------------------------- drawing

	/** The dark inside of the plates and the housing, and a plate's bare edge. */
	public static final float DARK = 0.2f, EDGE = 0.62f;

	/** The folded pack at rest in body space, worked out once per fit. */
	private static final java.util.Map<Fit, List<float[]>> REST = new java.util.concurrent.ConcurrentHashMap<>();

	/**
	 * Draws the helmet at fold {@code f} (over {@link IronManFoldingHelmet#STILL}): {@code headTurn} (row major) and {@code headAt}
	 * take head pixels to body pixels. Everything comes out in body pixels.
	 */
	public static void draw(float f, Fit fit, float[] headTurn, float[] headAt, Sink out) {
		if (f >= 1f) {
			List<float[]> rest = REST.computeIfAbsent(fit, k -> {
				List<float[]> l = new ArrayList<>();
				emit(1f, k, ID, new float[3], (p, uv, nx, ny, nz, sh) -> {
					l.add(new float[] { p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11], uv[0], uv[1], uv[2], uv[3], uv[4],
							uv[5], uv[6], uv[7], nx, ny, nz, sh });
				});
				return l;
			});
			float[] p = new float[12], uv = new float[8];
			for (float[] q : rest) {
				System.arraycopy(q, 0, p, 0, 12);
				System.arraycopy(q, 12, uv, 0, 8);
				out.quad(p, uv, q[20], q[21], q[22], q[23]);
			}
			return;
		}
		emit(f, fit, headTurn, headAt, out);
	}

	private static void emit(float f, Fit fit, float[] headTurn, float[] headAt, Sink out) {
		float detail = fit.outer() - fit.inner() + (DETAIL - (fit.outer() - fit.inner())) * IronManFoldingHelmet.unseal(f);
		float thick = THICK * IronManFoldingHelmet.unseal(f);
		float[] q = new float[2], w = new float[3], c = new float[3], h = new float[3], p = new float[12], uv = new float[8];
		for (Slice sl : slices()) {
			State st = state(sl, f, fit, headTurn, headAt);
			boolean packed = st.tuck >= 1f;
			float hidden = packed ? 1.7f : -1f; // of a packed plate only what stands near the housing's mouth is ever seen
			for (int i = 0; i < sl.quads.size(); i++) {
				float[] v = sl.quads.get(i);
				if (packed && !shows(sl, v, hidden)) {
					continue;
				}
				int face = sl.faces.get(i);
				for (int j = 0; j < 4; j++) {
					home(sl.kind, v[j * 3], v[j * 3 + 1], v[j * 3 + 2], q, h);
					uv[j * 2] = u(face, h);
					uv[j * 2 + 1] = v(face, h);
				}
				for (int pass = 0; pass < 3; pass++) {
					if (pass == 2 && thick <= 0.001f) {
						continue;
					}
					float extra = pass == 0 ? 0f : pass == 1 ? detail : -thick;
					for (int j = 0; j < 4; j++) {
						at(sl, st, v[j * 3], v[j * 3 + 1], v[j * 3 + 2], extra, q, w, c);
						System.arraycopy(c, 0, p, j * 3, 3);
					}
					if (pass == 1) {
						for (int j = 0; j < 8; j += 2) {
							uv[j] += 32f;
						}
					}
					send(p, uv, pass == 2 ? -1f : 1f, pass == 2 ? DARK : 1f, out);
					if (pass == 1) {
						for (int j = 0; j < 8; j += 2) {
							uv[j] -= 32f;
						}
					}
				}
			}
			if (thick > 0.001f) {
				for (float[] v : sl.rims) {
					if (packed && !shows(sl, v, hidden)) {
						continue;
					}
					for (int j = 0; j < 4; j++) {
						int k = j == 0 || j == 3 ? 0 : 3;
						at(sl, st, v[k], v[k + 1], v[k + 2], j < 2 ? 0f : -thick, q, w, c);
						System.arraycopy(c, 0, p, j * 3, 3);
					}
					steel(uv);
					send(p, uv, 1f, EDGE, out);
				}
			}
		}
		housing(f, out);
	}

	private static boolean shows(Slice sl, float[] v, float above) {
		float tall = tall(sl);
		for (int i = 0; i < v.length; i += 3) {
			float up = sl.kind == JAW_L || sl.kind == JAW_R ? tall * (-v[i] / SEAM) : tall * (1f - (v[i + 1] - sl.s0) / (sl.s1 - sl.s0));
			if (up > above) {
				return true;
			}
		}
		return false;
	}

	/** One solid texel of the suit's own back for bare metal. */
	private static void steel(float[] uv) {
		for (int j = 0; j < 4; j++) {
			uv[j * 2] = 33.5f;
			uv[j * 2 + 1] = 21.5f;
		}
	}

	private static void send(float[] p, float[] uv, float sign, float shade, Sink out) {
		// across both diagonals, so a quad that has become a triangle still has a normal
		float ax = p[6] - p[0], ay = p[7] - p[1], az = p[8] - p[2], bx = p[9] - p[3], by = p[10] - p[4], bz = p[11] - p[5];
		float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
		float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (len < 1e-7f) {
			return;
		}
		len *= -sign; // the corners run clockwise seen from outside
		out.quad(p, uv, nx / len, ny / len, nz / len, shade);
	}

	// the housing: a faceted pod between the shoulder blades, open at the top; its sides rise into a low collar beside the neck

	/** Half width and sheet thickness. */
	private static final float HALF = 3.85f, SHEET = 0.32f;
	/** Its back from the foot up (y, z): out of the suit, a chamfer, then upright to the lid's hinge. */
	private static final float[][] BACK_LINE = { { 5.0f, 1.9f }, { 4.7f, 3.5f }, { 3.5f, 4.9f }, { 1.95f, 5.3f } };
	/** The lid's length and the seam under it. */
	private static final float LID = 0.85f, SEAM_GAP = 0.13f;

	private static void housing(float f, Sink out) {
		float shown = IronManFoldingHelmet.housing(f);
		if (shown <= 0f) {
			return;
		}
		float in = (shown - 1f) * 3.3f;
		for (int i = 0; i < 3; i++) {
			float[] a = BACK_LINE[i], b = BACK_LINE[i + 1];
			plate(-HALF, HALF, a[0], a[1] + in, b[0], b[1] + in, i == 0 ? 0.8f : 1f, i == 2, out);
		}
		for (int side = -1; side <= 1; side += 2) {
			wall(side, in, out);
		}
		float[] h = BACK_LINE[3];
		// the dark seam, then the lid: tipped back while the plates come in, upright once they are down
		plate(-HALF + 0.3f, HALF - 0.3f, h[0] + 0.05f, h[1] + in - 0.14f, h[0] - SEAM_GAP - 0.1f, h[1] + in - 0.16f, DARK, false, out);
		double tip = Math.toRadians(70f * shown * (1f - IronManFoldingHelmet.lid(f)) - 6f);
		float y = h[0] - SEAM_GAP, z = h[1] + in + 0.03f;
		plate(-HALF + 0.3f, HALF - 0.3f, y, z, y - LID * (float) Math.cos(tip), z + LID * (float) Math.sin(tip), 1f, true, out);
	}

	/** A sheet across the back from (y0, z0) up to (y1, z1): its outside, its dark inside, its ends and, if {@code edge}, its top edge. */
	private static void plate(float x0, float x1, float y0, float z0, float y1, float z1, float shade, boolean edge, Sink out) {
		float ly = y1 - y0, lz = z1 - z0, len = (float) Math.sqrt(ly * ly + lz * lz);
		float ny = lz / len * SHEET, nz = -ly / len * SHEET; // outward
		float ay = y0 - ny, az = z0 - nz, by = y1 - ny, bz = z1 - nz;
		quad(x1, y1, z1, x0, y1, z1, x0, y0, z0, x1, y0, z0, shade, out);
		quad(x0, by, bz, x1, by, bz, x1, ay, az, x0, ay, az, shade * 0.4f, out);
		if (edge) {
			quad(x0, y1, z1, x1, y1, z1, x1, by, bz, x0, by, bz, shade * EDGE, out);
		}
		quad(x0, y1, z1, x0, by, bz, x0, ay, az, x0, y0, z0, shade * 0.8f, out);
		quad(x1, by, bz, x1, y1, z1, x1, y0, z0, x1, ay, az, shade * 0.8f, out);
	}

	/** One side wall, following the back line, its top edge rising toward the neck. */
	private static void wall(int side, float in, Sink out) {
		float o = side * HALF, i = side * (HALF - SHEET);
		float[] p0 = BACK_LINE[0], p1 = BACK_LINE[1], p2 = BACK_LINE[2], p3 = BACK_LINE[3];
		float[] t1 = { 1.55f, 5.1f }, t0 = { 0.3f, 1.9f };
		flank(side, o, p0, p1, p2, p3, in, 0.9f, out);
		flank(side, o, p0, p3, t1, t0, in, 0.9f, out);
		flank(-side, i, p0, p1, p2, p3, in, 0.36f, out);
		flank(-side, i, p0, p3, t1, t0, in, 0.36f, out);
		float l = Math.min(o, i), r = Math.max(o, i);
		quad(l, t0[0], t0[1] + in, r, t0[0], t0[1] + in, r, t1[0], t1[1] + in, l, t1[0], t1[1] + in, EDGE, out);
		quad(l, t1[0], t1[1] + in, r, t1[0], t1[1] + in, r, p3[0], p3[1] + in, l, p3[0], p3[1] + in, EDGE, out);
	}

	/** Four points (y, z) running foot, back, up, neck, on the plane {@code x}, facing {@code side}. */
	private static void flank(int side, float x, float[] a, float[] b, float[] c, float[] d, float in, float shade, Sink out) {
		if (side > 0) {
			quad(x, a[0], a[1] + in, x, d[0], d[1] + in, x, c[0], c[1] + in, x, b[0], b[1] + in, shade, out);
		} else {
			quad(x, a[0], a[1] + in, x, b[0], b[1] + in, x, c[0], c[1] + in, x, d[0], d[1] + in, shade, out);
		}
	}

	/** A housing face, clockwise seen from outside, in the colours of the suit's own back just under it. */
	private static void quad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float shade,
			Sink out) {
		float[] p = { x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3 }, uv = new float[8];
		for (int j = 0; j < 4; j++) {
			uv[j * 2] = Math.max(32.05f, Math.min(39.95f, 36f - p[j * 3]));
			uv[j * 2 + 1] = 20f + Math.max(0.05f, Math.min(4.95f, p[j * 3 + 1]));
		}
		send(p, uv, 1f, shade, out);
	}

	// ---------------------------------------------------------------- checks

	/**
	 * Samples a grid over the shut head (all but the chin's underside) and counts the points not covered by exactly one slice: 0 means
	 * the slices are the helmet, no holes and no overlaps.
	 */
	public static int coverageFaults() {
		int faults = 0;
		float[] q = new float[2], h = new float[3];
		for (int face = 0; face < 5; face++) {
			for (float s = -3.9371f; s < 4f; s += 0.3137f) {
				for (float t = -7.9173f; t < 0f; t += 0.3119f) {
					float px = s, py = face == TOP ? t + 4f : t;
					int ia = face == RIGHT || face == LEFT ? 2 : 0, ib = face == TOP ? 2 : 1, hits = 0;
					for (Slice sl : slices()) {
						for (int i = 0; i < sl.quads.size(); i++) {
							if (sl.faces.get(i) != face) {
								continue;
							}
							float[] v = sl.quads.get(i);
							boolean neg = false, pos = false;
							float[] xs = new float[4], ys = new float[4];
							for (int j = 0; j < 4; j++) {
								home(sl.kind, v[j * 3], v[j * 3 + 1], v[j * 3 + 2], q, h);
								xs[j] = h[ia];
								ys[j] = h[ib];
							}
							for (int j = 0; j < 4; j++) {
								int n = (j + 1) % 4;
								float d = (xs[n] - xs[j]) * (py - ys[j]) - (ys[n] - ys[j]) * (px - xs[j]);
								neg |= d < -1e-6f;
								pos |= d > 1e-6f;
							}
							if (!(neg && pos)) {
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

	/**
	 * The deepest any corner of a slice or the housing goes into the wearer's bare head (px, 0 = never) at fold {@code f}, the head
	 * turned {@code yaw} degrees against the body.
	 */
	public static float deepestInHead(float f, float yaw) {
		float c = (float) Math.cos(Math.toRadians(yaw)), s = (float) Math.sin(Math.toRadians(yaw));
		float[] turn = { c, 0f, s, 0f, 1f, 0f, -s, 0f, c };
		float[] worst = { 0f };
		emit(f, SKIN, turn, new float[3], (p, uv, nx, ny, nz, sh) -> {
			for (int j = 0; j < 12; j += 3) {
				float x = c * p[j] - s * p[j + 2], y = p[j + 1], z = s * p[j] + c * p[j + 2];
				float d = Math.min(Math.min(4f - Math.abs(x), 4f - Math.abs(z)), Math.min(-y, y + 8f));
				worst[0] = Math.max(worst[0], d);
			}
		});
		return worst[0];
	}
}
