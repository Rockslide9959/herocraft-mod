package com.projecthero.mod.client.antman;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.antman.AntManHelmetShape;
import com.projecthero.mod.antman.AntManHelmetShape.Plate;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * v0.18.11 helmet v2 (user: "i want the mask to be split in half horizontally just above the mouth and then the bottom half folds away
 * to the sides around the back of the head and then the top folds away up and around to the back of the head"; then "dont make a new
 * helmet model ... just use it normally as how it is currently").
 *
 * <p>Shut, the helmet is drawn exactly as before (the suit skin's head and hat boxes, {@code AntManRender#drawHead}). While it moves,
 * that same helmet is cut into slices -- a seam {@link #SEAM} px up from the chin (just above the mouth); below it three jaw slices a
 * side, parting at the front centre; above it four slices of the top -- with the same size and texture. Opening, the seam parts, the
 * jaw slices slide round the sides to the back, then the top rolls up over the crown and down the back, and the slices shrink into
 * the neck in the last ticks (nothing is left on the head or neck). A slice follows the head's square curve as it slides
 * ({@link #slide}), lifted half a pixel while it moves so it passes over the wearer's hair layer, which is drawn under each slice's
 * home only once that slice has left it ({@link #revealed}).
 *
 * <p>Head-space pixels (y down): x and z -4..4, y -8 (crown) .. 0 (chin); centre {@code (0, -4, 0)}; the face looks at -z.
 */
final class AntManHelmet {
	private AntManHelmet() {
	}

	/** The seam: 3 px up from the chin, just above the mouth rows of a skin's face. */
	static final float SEAM = AntManHelmetShape.SEAM;
	/** The helmet's head and hat boxes past the 4 px head (the suit model's 0.05 inflation; the hat layer 0.5 more). */
	private static final float HEAD = 0.05f, HAT = 0.55f, WEARER_HAT = 0.5f;
	/** A moving slice rides this much further out (clear of the wearer's hat layer), and stacked slices a hair apart. */
	private static final float LIFT = 0.52f, LAYER = 0.03f;
	/** Where the slices shrink to: inside the neck. */
	private static final float NECK_Y = 0f, NECK_Z = 1.5f;

	private static final int TOP = AntManHelmetShape.TOP, BOTTOM = AntManHelmetShape.BOTTOM, FRONT = AntManHelmetShape.FRONT,
			BACK = AntManHelmetShape.BACK, RIGHT = AntManHelmetShape.RIGHT, LEFT = AntManHelmetShape.LEFT;
	static final int JAW_LEFT = AntManHelmetShape.JAW_LEFT, RIB = AntManHelmetShape.RIB;
	static final int JAW_PLATES = AntManHelmetShape.JAW_PLATES, RIBS = AntManHelmetShape.RIBS;
	private static final float JAW_STEP = AntManHelmetShape.JAW_STEP, RIB_FROM = AntManHelmetShape.RIB_FROM, RIB_STEP = AntManHelmetShape.RIB_STEP;

	private static List<Plate> plates() {
		return AntManHelmetShape.plates();
	}

	private static float cos(float deg) {
		return AntManHelmetShape.cos(deg);
	}

	private static float sin(float deg) {
		return AntManHelmetShape.sin(deg);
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

	/** A slice's pose: {slide (degrees), vertical shift (px), lift past its home radius (px), tuck (0..1), how far it left home (0..1)}. */
	private static float[] state(Plate pl, float f) {
		float s = seam(f), j = jaw(f), k = top(f), tk = tuck(f);
		if (pl.kind() == RIB) {
			float from = RIB_FROM + RIB_STEP * pl.index();
			float slide = (150f - from) * k; // nested: the front slice ends lowest down the back (150..195)
			float lift = LIFT * smooth(k * 5f) + LAYER * (RIBS - pl.index()) * k + 0.1f * s * (1f - k);
			return new float[] { slide, -0.4f * s * (1f - k), lift, tk, Math.abs(slide) / RIB_STEP };
		}
		float from = JAW_STEP * pl.index();
		float slide = (120f - from) * j * (pl.kind() == JAW_LEFT ? 1f : -1f);
		float lift = LIFT * smooth(j * 5f) + LAYER * (JAW_PLATES - pl.index()) * j + 0.1f * s * (1f - j);
		return new float[] { slide, 0.4f * s * (1f - 0.5f * k), lift, tk, Math.abs(slide) / JAW_STEP };
	}

	/** The wearer's hair layer under the slice's home shows. */
	private static boolean revealed(float[] st) {
		// as soon as the slice has lifted clear of the hair layer and begun to slide (so the hair never pokes through it)
		return (st[2] >= 0.46f && st[4] > 0.01f) || st[3] >= 0.35f;
	}

	/** From the seam's centre to the head's outline (side view) at {@code deg}. */
	private static float side(float deg) {
		float c = Math.abs(cos(deg)), sn = sin(deg);
		float toZ = c < 1e-6f ? Float.MAX_VALUE : 4f / c;
		float toY = Math.abs(sn) < 1e-6f ? Float.MAX_VALUE : (sn > 0 ? (8f + SEAM) : -SEAM) / Math.abs(sn);
		return Math.min(toZ, toY);
	}

	/** The half-size of the head's square at {@code deg} from a face's centre. */
	private static float square(float deg) {
		return 4f / Math.max(Math.abs(cos(deg)), Math.abs(sin(deg)));
	}

	/** {@code p} slid {@code by} degrees round the head's curve (jaw: about the vertical axis; ribs: about the side-to-side axis). */
	private static float[] slide(int kind, float[] p, float[] st, float out, float[] dst) {
		slide(kind, p, st[0], st[1], out, dst);
		float tk = st[3];
		if (tk > 0f) {
			float sc = 1f - tk;
			dst[0] = dst[0] * sc;
			dst[1] = NECK_Y + (dst[1] - NECK_Y) * sc;
			dst[2] = NECK_Z + (dst[2] - NECK_Z) * sc;
		}
		return dst;
	}

	private static float[] slide(int kind, float[] p, float by, float dy, float out, float[] dst) {
		float x = p[0], y = p[1], z = p[2];
		if (kind == RIB) {
			// about the seam's centre, along the head's outline seen from the side (4 to the front and back, 5 up, 3 down)
			float qy = y - SEAM, qz = z;
			float r = (float) Math.sqrt(qy * qy + qz * qz);
			float phi = (float) Math.toDegrees(Math.atan2(-qy, -qz));
			float rho = r / side(phi);
			float np = phi + by;
			float rr = rho * side(np);
			y = -sin(np) * rr + SEAM;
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

	/**
	 * Draws the helmet's slices at fold {@code f} (0 &lt; f &lt; 1) in the head's frame, tinted {@code color}; with {@code wearer} (the
	 * wearer's own skin), their hat layer under each slice that has left its place.
	 */
	static void draw(PoseStack pose, VertexConsumer vc, java.util.function.Supplier<VertexConsumer> wearerBuffer, int light, int overlay, int color, float f) {
		// two passes: an immediate buffer source ends one buffer when another is fetched, so the suit's slices go first, then his hat
		pass(pose, vc, false, light, overlay, color, f);
		VertexConsumer wearer = wearerBuffer == null ? null : wearerBuffer.get();
		if (wearer != null) {
			pass(pose, wearer, true, light, overlay, color, f);
		}
	}

	private static void pass(PoseStack pose, VertexConsumer out, boolean hair, int light, int overlay, int color, float f) {
		VertexConsumer vc = hair ? null : out, wearer = hair ? out : null;
		PoseStack.Pose last = pose.last();
		float[] a = new float[3], b = new float[3], c = new float[3];
		float[] home = { 0f, 0f, 0f, 0f, 0f };
		for (Plate pl : plates()) {
			float[] st = state(pl, f);
			float[] t = pl.tris();
			boolean bare = wearer != null && revealed(st);
			if (hair && !bare) {
				continue;
			}
			for (int i = 0; i < pl.triFace().length; i++) {
				int face = pl.triFace()[i];
				float[] p0 = { t[i * 9], t[i * 9 + 1], t[i * 9 + 2] }, p1 = { t[i * 9 + 3], t[i * 9 + 4], t[i * 9 + 5] },
						p2 = { t[i * 9 + 6], t[i * 9 + 7], t[i * 9 + 8] };
				if (!hair) {
					tri(last, vc, pl.kind(), st, HEAD + st[2], p0, p1, p2, face, 0, color, light, overlay, a, b, c);
					tri(last, vc, pl.kind(), st, HAT + st[2], p0, p1, p2, face, 32, color, light, overlay, a, b, c);
				} else if (face != BOTTOM) {
					tri(last, wearer, pl.kind(), home, WEARER_HAT, p0, p1, p2, face, 32, 0xFFFFFFFF, light, overlay, a, b, c);
				}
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
		// both windings (the entity render types cull back faces, and a slice is seen from either side as it slides round), both lit
		// with the outward normal like vanilla's no-cull layers: an inward normal on the second copy lit it dark, and the two copies
		// z-fought into dark dashes on the hat's top
		vert(last, vc, a, (u(face, p0) + uOff) / 64f, v(face, p0) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, b, (u(face, p1) + uOff) / 64f, v(face, p1) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, c, (u(face, p2) + uOff) / 64f, v(face, p2) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, c, (u(face, p2) + uOff) / 64f, v(face, p2) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, a, (u(face, p0) + uOff) / 64f, v(face, p0) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, c, (u(face, p2) + uOff) / 64f, v(face, p2) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, b, (u(face, p1) + uOff) / 64f, v(face, p1) / 64f, color, light, overlay, nx, ny, nz);
		vert(last, vc, b, (u(face, p1) + uOff) / 64f, v(face, p1) / 64f, color, light, overlay, nx, ny, nz);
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
