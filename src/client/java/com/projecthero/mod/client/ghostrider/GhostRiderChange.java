package com.projecthero.mod.client.ghostrider;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.11 (user: "clothes wrap around the player from the back of each limb and then his face starts to burn and melt away revealing the
 * skeleton and then make his head explode in flames"): the pieces of the change, built as geometry every frame instead of texture swaps.
 *
 * <ul>
 *   <li>{@link #cloth}: the leather on one limb. A seam of fire runs down the back, then the cloth comes round both sides from it: a
 *       sheet with a lining, whose leading edge stands off the body, flutters, is charred and burns, and presses flat as the two sides
 *       meet at the front.</li>
 *   <li>{@link #melt}: the player's own face (both skin layers, cut three to the pixel) cracks, chars, sags and runs, over a skull drawn
 *       a little inside it; {@link #drips} run down it and fall.</li>
 *   <li>{@link #burst}: the flash, the ring, the jets and the embers of the skull igniting.</li>
 * </ul>
 * Everything is a function of the time alone, so every viewer sees the same thing and nothing is left behind if it is cut short.
 */
final class GhostRiderChange {
	private GhostRiderChange() {
	}

	private static final float PX = 1f / 16f;

	// ================================================================ the clothes

	/** One limb of the suit: its part, base and overlay texture offsets, box, and when in the wrap it starts. */
	record Limb(ModelPart part, int u, int v, int ou, int ov, float x0, float y0, float z0, int w, int h, int d, float delay) {
	}

	/** Each limb takes this much of the wrap; they start one after another. */
	private static final float SPAN = 0.74f;
	private static final float SEAM = 0.16f;

	static List<Limb> limbs(PlayerModel<?> m) {
		List<Limb> l = new ArrayList<>(5);
		l.add(new Limb(m.rightLeg, 0, 16, 0, 32, -2f, 0f, -2f, 4, 12, 4, 0f));
		l.add(new Limb(m.leftLeg, 16, 48, 0, 48, -2f, 0f, -2f, 4, 12, 4, 0.06f));
		l.add(new Limb(m.body, 16, 16, 16, 32, -4f, 0f, -2f, 8, 12, 4, 0.11f));
		l.add(new Limb(m.rightArm, 40, 16, 40, 32, -3f, -2f, -2f, 4, 12, 4, 0.19f));
		l.add(new Limb(m.leftArm, 32, 48, 48, 48, -1f, -2f, -2f, 4, 12, 4, 0.26f));
		return l;
	}

	private static float delayOf(int u, int v) {
		return v < 32 ? (u < 16 ? 0f : u < 40 ? 0.11f : 0.19f) : u < 32 ? 0.06f : 0.26f;
	}

	/**
	 * How far round from the middle of the back the cloth has come on row {@code row} (0 the top of the limb), in pixels; the front's middle
	 * is at {@code w + d}. Negative before it leaves the seam.
	 */
	private static float front(int w, int d, float delay, float row, float wrap, float time) {
		float local = Mth.clamp((wrap - delay) / SPAN, 0f, 1f);
		if (local >= 1f) {
			return w + d;
		}
		float q = Mth.clamp((local - SEAM - 0.07f * row / 12f) / (1f - SEAM - 0.07f), 0f, 1f);
		if (q <= 0f) {
			return -1f;
		}
		float e = q < 0.5f ? 2f * q * q * 0.55f + q * 0.45f : 1f - (2f * (1f - q) * (1f - q) * 0.55f + (1f - q) * 0.45f);
		float wave = Mth.sin(row * 0.9f + time * 0.35f + w) * 0.55f + Mth.sin(row * 2.3f - time * 0.22f) * 0.3f
				+ (GhostRiderFlames.hash((int) (row * 2f), w * 31 + u7(delay)) - 0.5f) * 0.5f;
		return Mth.clamp((w + d) * e + wave * 4f * e * (1f - e), 0f, w + d);
	}

	private static int u7(float delay) {
		return Math.round(delay * 100f);
	}

	/** Has the cloth covered base texel ({@code u}, {@code v}) of a body part? (The wearer's own second layer goes with it.) */
	static boolean covered(int u, int v, float wrap, float time) {
		if (wrap >= 1f) {
			return true;
		}
		if (wrap <= 0f) {
			return false;
		}
		int[][] boxes = { { 0, 16, 4 }, { 16, 16, 8 }, { 40, 16, 4 }, { 16, 48, 4 }, { 32, 48, 4 } };
		for (int[] b : boxes) {
			int w = b[2], d = 4;
			if (u < b[0] || u >= b[0] + 2 * (w + d) || v < b[1] || v >= b[1] + d + 12) {
				continue;
			}
			if (v < b[1] + d) {
				float z = v - b[1] + 0.5f; // from the back forward
				return front(w, d, delayOf(b[0], b[1]), 0f, wrap, time) - w / 2f >= z;
			}
			float back = 2f * d + 1.5f * w, per = 2f * (w + d);
			float dist = Math.abs(u - b[0] + 0.5f - back);
			dist = Math.min(dist, per - dist);
			return front(w, d, delayOf(b[0], b[1]), v - b[1] - d + 0.5f, wrap, time) >= dist - 0.3f;
		}
		return false;
	}

	/** A point {@code s} pixels round from the middle of the back (side -1 / +1), at height {@code y}, {@code off} px off a box grown by {@code g}. */
	private static Vector3f round(Limb l, int side, float s, float y, float g, float off, Vector3f to) {
		float hw = l.w / 2f, cx = l.x0 + hw, cz = l.z0 + l.d / 2f, hd = l.d / 2f;
		float x, z, nx, nz;
		if (s <= hw) {
			x = side * s;
			z = hd;
		} else if (s <= hw + l.d) {
			x = side * hw;
			z = hd - (s - hw);
		} else {
			x = side * (l.w + l.d - s);
			z = -hd;
		}
		// the way out, turned smoothly round the corners so the cloth swings round them
		float toBack = Mth.clamp((s - hw) / 1.6f + 0.5f, 0f, 1f), toFront = Mth.clamp((s - hw - l.d) / 1.6f + 0.5f, 0f, 1f);
		double a = Math.PI * 0.5 * (toBack + toFront);
		nx = side * (float) Math.sin(a);
		nz = (float) Math.cos(a);
		float cy = l.y0 + l.h / 2f, hh = l.h / 2f;
		return to.set((cx + x * (hw + g) / hw + nx * off) * PX, (cy + (y - cy) * (hh + g) / hh) * PX, (cz + z * (hd + g) / hd + nz * off) * PX);
	}

	/** How far the sheet stands off the body {@code e} px behind its leading edge. */
	private static float lift(float e, float f, float half, float row, float time) {
		float reach = 3.6f;
		if (e >= reach) {
			return 0f;
		}
		float x = 1f - Math.max(0f, e) / reach;
		float open = GhostRiderFlames.smooth(f / 2.2f) * GhostRiderFlames.smooth((half - f) / 2.4f);
		return (2.5f + 0.55f * Mth.sin(time * 0.75f + row * 0.8f)) * x * x * open;
	}

	/**
	 * The leather on one limb at {@code wrap}. {@code rows}: how many rows from the top to draw (12, or 8 to leave out a hand that is
	 * already his); {@code burning} false for a still frame of the finished edge.
	 */
	static void cloth(PoseStack stack, MultiBufferSource buffers, int light, Limb l, ResourceLocation tex, float wrap, float time, int rows, Vector3f up,
			boolean blue) {
		float local = (wrap - l.delay) / SPAN;
		if (local <= 0f) {
			return;
		}
		stack.pushPose();
		l.part.translateAndRotate(stack);
		PoseStack.Pose pose = stack.last();
		float half = l.w + l.d;
		float[] f = new float[l.h + 1];
		for (int r = 0; r <= l.h; r++) {
			f[r] = front(l.w, l.d, l.delay, r, wrap, time);
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
		for (int layer = 0; layer < 2; layer++) {
			float g = layer == 0 ? 0.04f : 0.29f;
			int tu = layer == 0 ? l.u : l.ou, tv = layer == 0 ? l.v : l.ov;
			for (int side = -1; side <= 1; side += 2) {
				for (int r = 0; r < rows; r++) {
					float fa = f[r], fb = f[r + 1];
					if (fa <= 0f && fb <= 0f) {
						continue;
					}
					for (float s = 0f; s < half; s += 0.5f) {
						float e = s + 0.5f;
						if (s >= fa && s >= fb) {
							break;
						}
						sheet(vc, pose, light, l, side, r, s, Math.min(s, Math.max(0f, fa)), Math.min(e, Math.max(0f, fa)), Math.min(s, Math.max(0f, fb)),
								Math.min(e, Math.max(0f, fb)), fa, fb, half, time, g, tu, tv, layer);
					}
				}
			}
			caps(vc, pose, light, l, tu, tv, g, f[0], rows == l.h ? f[l.h] : -1f);
		}
		if (local < 1f) {
			edge(buffers, pose, l, f, half, rows, time, local, up, blue);
		}
		stack.popPose();
	}

	private static void sheet(VertexConsumer vc, PoseStack.Pose pose, int light, Limb l, int side, int r, float s, float sa0, float sa1, float sb0, float sb1,
			float fa, float fb, float half, float time, float g, int tu, int tv, int layer) {
		float hw = l.w / 2f, mid = s + 0.25f;
		int face = mid < hw ? 0 : mid < hw + l.d ? 1 : 2;
		float nx = face == 1 ? side : 0f, nz = face == 0 ? 1f : face == 2 ? -1f : 0f;
		float ya = l.y0 + r, yb = ya + 1f;
		float[] ss = { sa0, sa1, sb1, sb0 }, yy = { ya, ya, yb, yb }, ff = { fa, fa, fb, fb };
		float thick = 0.4f;
		boolean lifted = false;
		float[] lift = new float[4], shade = new float[4];
		for (int i = 0; i < 4; i++) {
			lift[i] = lift(ff[i] - ss[i], Math.max(0f, ff[i]), half, yy[i], time);
			lifted |= lift[i] > 0.02f;
			// scorched black toward the burning edge until it has closed
			float burn = Mth.clamp((ff[i] - ss[i]) / 2.6f, 0f, 1f);
			shade[i] = Mth.lerp(GhostRiderFlames.smooth((half - ff[i]) / 1.5f), 1f, 0.18f + 0.82f * burn);
		}
		Vector3f p = new Vector3f();
		float tvA = tv + l.d + r + 0.02f, tvB = tvA + 0.96f;
		for (int i = 0; i < 4; i++) {
			float t = lift[i] > 0f ? Math.min(1f, lift[i]) * thick : 0f;
			round(l, side, ss[i], yy[i], g, lift[i] + t, p);
			vertex(vc, pose, light, p, texU(l, side, face, ss[i], s) + tu, i < 2 ? tvA : tvB, nx, 0f, nz, shade[i], shade[i], shade[i]);
		}
		if (lifted && layer == 0) {
			// the lining: the same sheet from inside, dark red-brown, warmed by the fire near the edge
			for (int i = 3; i >= 0; i--) {
				float warm = 1f - Mth.clamp((ff[i] - ss[i]) / 3f, 0f, 1f);
				round(l, side, ss[i], yy[i], g, lift[i] - 0.02f, p);
				vertex(vc, pose, light, p, texU(l, side, face, ss[i], s) + tu, i < 2 ? tvA : tvB, -nx, 0f, -nz, 0.75f + 0.25f * warm, 0.42f + 0.1f * warm, 0.36f);
			}
		}
	}

	/** The texture column (px, within the part's unfolded strip) {@code s} px round the box. */
	private static float texU(Limb l, int side, int face, float s, float cell) {
		s = Mth.clamp(s, cell + 0.01f, cell + 0.49f);
		float hw = l.w / 2f;
		return switch (face) {
			case 0 -> 2 * l.d + l.w + hw - side * s; // the back runs from +x to -x
			case 1 -> side < 0 ? s - hw : 2 * l.d + l.w - (s - hw);
			default -> l.d + hw + side * (l.w + l.d - s);
		};
	}

	/** The limb's ends close from the back forward with the cloth. */
	private static void caps(VertexConsumer vc, PoseStack.Pose pose, int light, Limb l, int tu, int tv, float g, float top, float bottom) {
		for (int end = 0; end < 2; end++) {
			float reach = Mth.clamp((end == 0 ? top : bottom) - l.w / 2f, 0f, l.d);
			if (reach <= 0f) {
				continue;
			}
			float k = reach / l.d, y = (end == 0 ? l.y0 - g : l.y0 + l.h + g) * PX;
			float x0 = (l.x0 - g) * PX, x1 = (l.x0 + l.w + g) * PX, z1 = (l.z0 + l.d + g) * PX, z0 = Mth.lerp(k, z1, (l.z0 - g) * PX);
			float u0 = tu + l.d + (end == 0 ? 0 : l.w) + 0.02f, u1 = u0 + l.w - 0.04f, v0 = tv + 0.02f, v1 = tv + reach - 0.02f;
			float ny = end == 0 ? -1f : 1f;
			vertex(vc, pose, light, new Vector3f(x0, y, z1), u0, v0, 0f, ny, 0f, 1f, 1f, 1f);
			vertex(vc, pose, light, new Vector3f(x1, y, z1), u1, v0, 0f, ny, 0f, 1f, 1f, 1f);
			vertex(vc, pose, light, new Vector3f(x1, y, z0), u1, v1, 0f, ny, 0f, 1f, 1f, 1f);
			vertex(vc, pose, light, new Vector3f(x0, y, z0), u0, v1, 0f, ny, 0f, 1f, 1f, 1f);
		}
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose pose, int light, Vector3f p, float u, float v, float nx, float ny, float nz, float r, float g,
			float b) {
		vc.addVertex(pose, p.x, p.y, p.z).setColor(r, g, b, 1f).setUv(u / 64f, v / 64f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(pose, nx, ny, nz);
	}

	/** Everything that burns on the cloth: the seam, the rim's thickness, the glow either side of it, small flames and embers. */
	private static void edge(MultiBufferSource buffers, PoseStack.Pose pose, Limb l, float[] f, float half, int rows, float time, float local, Vector3f upBody,
			boolean blue) {
		VertexConsumer lights = GhostRiderFlames.lights(buffers);
		float cr = blue ? 0.25f : 1f, cg = blue ? 0.55f : 0.42f, cb = blue ? 1f : 0.08f;
		Vector3f a = new Vector3f(), b = new Vector3f(), c = new Vector3f(), d = new Vector3f();
		// the seam: a line of fire running down the middle of the back before the cloth opens from it
		float run = Mth.clamp(local / SEAM, 0f, 1f), fade = 1f - GhostRiderFlames.smooth((local - SEAM) / 0.2f);
		if (fade > 0f) {
			float yEnd = l.y0 + rows * run;
			for (int r = 0; r < rows && l.y0 + r < yEnd; r++) {
				float y0 = l.y0 + r, y1 = Math.min(yEnd, y0 + 1f), wob = 0.25f * Mth.sin(r * 1.7f);
				float k = fade * (0.75f + 0.25f * Mth.sin(time * 1.3f + r));
				for (int w = 0; w < 2; w++) {
					float hw = w == 0 ? 0.9f : 0.28f, kk = w == 0 ? 0.3f * k : k;
					float cx = l.x0 + l.w / 2f + wob, z = l.z0 + l.d + 0.36f + 0.02f * w;
					GhostRiderFlames.light(lights, pose, a.set((cx - hw) * PX, y0 * PX, z * PX), b.set((cx + hw) * PX, y0 * PX, z * PX),
							c.set((cx + hw) * PX, y1 * PX, z * PX), d.set((cx - hw) * PX, y1 * PX, z * PX), cr, cg + 0.25f * w, cb + 0.15f * w, kk, kk, kk, kk);
				}
			}
		}
		Vector3f up = new Matrix4f().rotate(l.part.xRot == 0f && l.part.yRot == 0f && l.part.zRot == 0f ? new org.joml.Quaternionf()
				: new org.joml.Quaternionf().rotationZYX(l.part.zRot, l.part.yRot, l.part.xRot).invert()).transformDirection(new Vector3f(upBody));
		Vector3f cam = GhostRiderFlames.camera(pose);
		for (int side = -1; side <= 1; side += 2) {
			for (int r = 0; r < rows; r++) {
				float fa = f[r], fb = f[r + 1];
				if (fa <= 0.02f && fb <= 0.02f) {
					continue;
				}
				fa = Math.max(0f, fa);
				fb = Math.max(0f, fb);
				float ya = l.y0 + r, yb = ya + 1f;
				float close = GhostRiderFlames.smooth((half - Math.max(fa, fb)) / 1.2f), flick = 0.8f + 0.2f * Mth.sin(time * 1.1f + r * 1.9f + side);
				float la = lift(0f, fa, half, ya, time), lb = lift(0f, fb, half, yb, time), ta = Math.min(1f, la) * 0.4f + 0.3f, tb = Math.min(1f, lb) * 0.4f + 0.3f;
				// the cut edge itself, burning
				float k = Math.max(0.35f, close) * flick;
				GhostRiderFlames.light(lights, pose, round(l, side, fa, ya, 0.02f, la, a), round(l, side, fa, ya, 0.02f, la + ta, b),
						round(l, side, fb, yb, 0.02f, lb + tb, c), round(l, side, fb, yb, 0.02f, lb, d), cr, cg + 0.38f, cb + 0.3f, k, k, k, k);
				// the glow eating back into the leather
				float back = 1.5f;
				float ga = Math.max(0f, fa - back), gb = Math.max(0f, fb - back);
				GhostRiderFlames.light(lights, pose, round(l, side, fa, ya, 0.33f, la + ta, a), round(l, side, ga, ya, 0.33f, lift(fa - ga, fa, half, ya, time) + 0.3f, b),
						round(l, side, gb, yb, 0.33f, lift(fb - gb, fb, half, yb, time) + 0.3f, c), round(l, side, fb, yb, 0.33f, lb + tb, d), cr, cg, cb, 0.95f * k, 0f, 0f,
						0.95f * k);
				// its light on the body ahead of it
				float ha = Math.min(half, fa + 2.2f), hb = Math.min(half, fb + 2.2f);
				GhostRiderFlames.light(lights, pose, round(l, side, fa, ya, 0.31f, 0f, a), round(l, side, ha, ya, 0.31f, 0f, b), round(l, side, hb, yb, 0.31f, 0f, c),
						round(l, side, fb, yb, 0.31f, 0f, d), cr, cg, cb, 0.5f * k * close, 0f, 0f, 0.5f * k * close);
			}
			// embers thrown off the edge
			for (int i = 0; i < 6; i++) {
				float life = 11f + 6f * GhostRiderFlames.hash(i, l.u + 3), ph = time / life + GhostRiderFlames.hash(i, l.v + side + 9);
				int n = (int) Math.floor(ph);
				float t = ph - n, row = rows * GhostRiderFlames.hash(n * 5 + i, l.u + side);
				float fr = f[Math.min(rows, (int) row)];
				if (fr <= 0.3f || fr >= half - 0.05f) {
					continue;
				}
				Vector3f at = round(l, side, Math.max(0f, fr - t * 0.8f), l.y0 + row, 0.3f, lift(0f, fr, half, row, time) + 0.3f + 2.6f * t, a);
				at.add(new Vector3f(up).mul((1.2f * t + 5.5f * t * t) * PX)).add(0.6f * PX * Mth.sin(time * 0.5f + i), 0f, 0f);
				GhostRiderFlames.spot(lights, pose, at, cam, (0.34f - 0.2f * t) * PX, cr, cg + 0.2f * (1f - t), cb, 1f - t * t);
			}
		}
		// small flames standing on the edge (last: one kind of buffer at a time)
		VertexConsumer flame = GhostRiderFlames.flames(buffers, blue);
		for (int side = -1; side <= 1; side += 2) {
			for (int r = side > 0 ? 1 : 0; r < rows; r += 2) {
				float fm = (f[r] + f[r + 1]) / 2f, close = GhostRiderFlames.smooth((half - fm) / 1.2f);
				if (fm <= 0.1f || close <= 0.15f) {
					continue;
				}
				Vector3f at = round(l, side, fm, l.y0 + r + 0.9f, 0.05f, lift(0f, fm, half, l.y0 + r + 0.5f, time) + 0.2f, new Vector3f());
				float size = (1.4f + 1.4f * GhostRiderFlames.hash(r, l.u + side)) * PX * close * (0.85f + 0.2f * Mth.sin(time * 0.8f + r * 2f));
				Vector3f rise = new Vector3f(up).mul(size * 1.5f);
				GhostRiderFlames.tongue(flame, pose, at, GhostRiderFlames.across(at, rise, cam, size * 0.5f), rise, time, r * 7 + l.u + side);
			}
		}
	}

	// ================================================================ the face

	private static final int SUB = 3, N = 8 * SUB, V = N + 1;
	/** The burn at each point spreads over this much of the melt. */
	private static final float BAND = 0.42f;

	/** Faces: 0 west (-x), 1 front, 2 east (+x), 3 back, 4 top, 5 bottom. */
	private static float[][] order, runs;
	private static float[][] crack;

	/** Pixel ({@code a}, {@code b}) of a head face, 0..8 along the texture, as a point of the head box grown by {@code g}. */
	private static Vector3f head(int face, float a, float b, float g, Vector3f to) {
		float lo = -4f - g, k = (8f + 2f * g) / 8f, top = -8f - g;
		float pa = lo + a * k, pb = top + b * k;
		return switch (face) {
			case 0 -> to.set(lo, pb, -pa);
			case 1 -> to.set(pa, pb, lo);
			case 2 -> to.set(-lo, pb, pa);
			case 3 -> to.set(-pa, pb, -lo);
			case 4 -> to.set(pa, top, -(lo + b * k));
			default -> to.set(pa, g, -(lo + b * k));
		};
	}

	private static final int[][] FACE_UV = { { 0, 8 }, { 8, 8 }, { 16, 8 }, { 24, 8 }, { 8, 0 }, { 16, 0 } };
	private static final float[][] FACE_N = { { -1, 0, 0 }, { 0, 0, -1 }, { 1, 0, 0 }, { 0, 0, 1 }, { 0, -1, 0 }, { 0, 1, 0 } };

	private static float noise(float x, float y, float z, int salt) {
		int x0 = Mth.floor(x), y0 = Mth.floor(y), z0 = Mth.floor(z);
		float fx = GhostRiderFlames.smooth(x - x0), fy = GhostRiderFlames.smooth(y - y0), fz = GhostRiderFlames.smooth(z - z0), out = 0f;
		for (int i = 0; i < 8; i++) {
			int dx = i & 1, dy = i >> 1 & 1, dz = i >> 2;
			out += GhostRiderFlames.hash((x0 + dx) * 73 + (y0 + dy) * 179 + (z0 + dz) * 283, salt) * (dx == 1 ? fx : 1f - fx) * (dy == 1 ? fy : 1f - fy)
					* (dz == 1 ? fz : 1f - fz);
		}
		return out;
	}

	/** Where the burning starts: a cheek, the brow, the other temple, the crown and the back. */
	private static final float[][] SEEDS = { { 2.4f, -2.6f, -4f, 0f }, { -2.4f, -6.6f, -4f, 0.4f }, { -4f, -3f, 0.5f, 1f }, { 1.5f, -8f, 1f, 1.2f },
			{ 4f, -5.5f, 1.5f, 1.4f }, { -0.5f, -3.5f, 4f, 1.6f } };

	private static void buildFace() {
		float[][] o = new float[6][V * V], w = new float[6][V * V], c = new float[6][N * N];
		float min = 99f, max = -99f;
		Vector3f p = new Vector3f();
		for (int f = 0; f < 6; f++) {
			for (int j = 0; j < V; j++) {
				for (int i = 0; i < V; i++) {
					head(f, i / (float) SUB, j / (float) SUB, 0f, p);
					float best = 99f;
					for (float[] s : SEEDS) {
						best = Math.min(best, s[3] + Mth.sqrt((p.x - s[0]) * (p.x - s[0]) + (p.y - s[1]) * (p.y - s[1]) + (p.z - s[2]) * (p.z - s[2])));
					}
					float k = best + (noise(p.x * 0.6f + 20f, p.y * 0.6f + 20f, p.z * 0.6f + 20f, 1) - 0.5f) * 3.2f + (noise(p.x * 1.6f + 40f, p.y * 1.6f + 40f, p.z * 1.6f + 40f, 2) - 0.5f) * 1.2f;
					o[f][j * V + i] = k;
					w[f][j * V + i] = noise(p.x * 0.95f + 60f, p.y * 0.18f + 60f, p.z * 0.95f + 60f, 3);
					min = Math.min(min, k);
					max = Math.max(max, k);
				}
			}
			for (int j = 0; j < N; j++) {
				for (int i = 0; i < N; i++) {
					// thin branching lines where two noises cross their middle
					head(f, (i + 0.5f) / SUB, (j + 0.5f) / SUB, 0f, p);
					float n1 = Math.abs(noise(p.x * 0.75f + 10f, p.y * 0.75f + 10f, p.z * 0.75f + 10f, 4) - 0.5f);
					float n2 = Math.abs(noise(p.x * 0.6f + 80f, p.y * 0.6f + 80f, p.z * 0.6f + 80f, 5) - 0.5f);
					c[f][j * N + i] = Math.max(1f - n1 / 0.045f, 1f - n2 / 0.035f);
				}
			}
		}
		for (float[] a : o) {
			for (int i = 0; i < a.length; i++) {
				a[i] = (a[i] - min) / (max - min);
			}
		}
		runs = w;
		crack = c;
		order = o;
	}

	/** How burnt a point is: below 0 untouched, 0..1 cracking, charring and running, above 1 gone and the bone cooling. */
	private static float burnt(float melt, float order) {
		return (melt * (1f + BAND) - order) / BAND;
	}

	/**
	 * The wearer's head melting: {@code melt} 0 untouched .. 1 bare skull, and on past 1 while the bone cools. {@code back} runs the flesh
	 * back over the bone (turning human again): no fire in the cracks, embers only.
	 */
	static void melt(PoseStack stack, MultiBufferSource buffers, int light, ModelPart head, ResourceLocation skin, float melt, float time, boolean back, boolean blue) {
		if (order == null) {
			buildFace();
		}
		stack.pushPose();
		head.translateAndRotate(stack);
		PoseStack.Pose pose = stack.last();
		float cr = blue ? 0.3f : 1f, cg = blue ? 0.6f : 0.36f, cb = blue ? 1f : 0.05f, hot = back ? 0.45f : 1f;
		Vector3f[] at = new Vector3f[V * V];
		float[] burn = new float[V * V];
		Vector3f q = new Vector3f();
		for (int layer = 0; layer < 2; layer++) {
			VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
			for (int f = 0; f < 6; f++) {
				for (int i = 0; i < V * V; i++) {
					float o = layer == 0 ? order[f][i] : order[f][i] * 0.8f - 0.06f; // the hair and hat go first
					float a = burnt(melt, o);
					burn[i] = a;
					Vector3f p = head(f, (i % V) / (float) SUB, (i / V) / (float) SUB, layer == 0 ? 0f : 0.5f, new Vector3f());
					if (a > 0.2f) {
						// it softens and runs: down, more in some streaks than others, and a little off the bone
						float s = GhostRiderFlames.smooth((a - 0.2f) / 0.85f);
						float run = s * (0.5f + 3.6f * runs[f][i] * runs[f][i]) * (f == 4 ? 0.25f : 1f);
						float bulge = 0.35f * Mth.sin(Mth.clamp(s, 0f, 1f) * Mth.PI) * (0.4f + runs[f][i]);
						p.y += run;
						p.x += FACE_N[f][0] * bulge;
						p.z += FACE_N[f][2] * bulge;
					}
					at[i] = p.mul(PX);
				}
				for (int j = 0; j < N; j++) {
					for (int i = 0; i < N; i++) {
						int a = j * V + i, b = a + 1, d = a + V, c = d + 1;
						float mid = (burn[a] + burn[b] + burn[c] + burn[d]) * 0.25f;
						if (mid > 0.84f + 0.1f * GhostRiderFlames.hash(j * N + i, f + 11 * layer)) {
							continue; // eaten through
						}
						int tu = FACE_UV[f][0] + layer * 32, tv = FACE_UV[f][1];
						float u0 = tu + (i + 0.04f) / SUB, u1 = tu + (i + 0.96f) / SUB, v0 = tv + (j + 0.04f) / SUB, v1 = tv + (j + 0.96f) / SUB;
						skinVertex(vc, pose, light, at[a], u0, v0, f, burn[a]);
						skinVertex(vc, pose, light, at[d], u0, v1, f, burn[d]);
						skinVertex(vc, pose, light, at[c], u1, v1, f, burn[c]);
						skinVertex(vc, pose, light, at[b], u1, v0, f, burn[b]);
					}
				}
			}
		}
		VertexConsumer lights = GhostRiderFlames.lights(buffers);
		for (int f = 0; f < 5; f++) {
			float nx = FACE_N[f][0] * 0.05f * PX, ny = FACE_N[f][1] * 0.05f * PX, nz = FACE_N[f][2] * 0.05f * PX;
			for (int j = 0; j < N; j++) {
				for (int i = 0; i < N; i++) {
					int a = j * V + i;
					float o = (order[f][a] + order[f][a + V + 1]) * 0.5f, k = burnt(melt, o);
					if (k < -0.75f || k > 2.6f) {
						continue;
					}
					float flick = 0.75f + 0.25f * Mth.sin(time * 0.9f + i * 0.7f + j * 1.3f), glow, inset = 0f;
					boolean gone = k > 0.84f + 0.1f * GhostRiderFlames.hash(j * N + i, f);
					if (gone) {
						glow = 0.62f * Mth.clamp(1f - (k - 0.8f) / 1.5f, 0f, 1f); // bone still red hot where the flesh just left it
						inset = -0.52f;
					} else {
						// cracks run ahead of the burn and close up as it chars; then only the lip of each hole glows
						float vein = Math.max(0f, crack[f][j * N + i]) * GhostRiderFlames.smooth((k + 0.75f) / 0.4f) * (1f - 0.8f * GhostRiderFlames.smooth((k - 0.1f) / 0.4f));
						glow = Math.max(vein * 1.2f, GhostRiderFlames.smooth((k - 0.62f) / 0.24f) * 0.95f);
					}
					glow *= flick * hot;
					if (glow < 0.03f) {
						continue;
					}
					float s = SUB;
					Vector3f p0 = lit(f, i / s, j / s, inset, k, gone, runs[f][a], nx, ny, nz), p1 = lit(f, (i + 1) / s, j / s, inset, k, gone, runs[f][a], nx, ny, nz),
							p2 = lit(f, (i + 1) / s, (j + 1) / s, inset, k, gone, runs[f][a], nx, ny, nz), p3 = lit(f, i / s, (j + 1) / s, inset, k, gone, runs[f][a], nx, ny, nz);
					GhostRiderFlames.light(lights, pose, p0, p1, p2, p3, cr, cg + 0.25f * Math.max(0f, glow - 0.6f), cb, glow, glow, glow, glow);
				}
			}
		}
		stack.popPose();
	}

	/** A glowing cell, moved with the flesh it burns in (or lying on the bone). */
	private static Vector3f lit(int f, float a, float b, float inset, float k, boolean gone, float run, float nx, float ny, float nz) {
		Vector3f p = head(f, a, b, inset, new Vector3f());
		if (!gone && k > 0.2f) {
			float s = GhostRiderFlames.smooth((k - 0.2f) / 0.85f);
			p.y += s * (0.5f + 3.6f * run * run) * (f == 4 ? 0.25f : 1f);
			float bulge = 0.35f * Mth.sin(s * Mth.PI) * (0.4f + run) + 0.06f;
			p.x += FACE_N[f][0] * bulge;
			p.z += FACE_N[f][2] * bulge;
		}
		return p.mul(PX).add(nx, ny, nz);
	}

	/** Healthy, then flushed, then brown, then coal black. */
	private static void skinVertex(VertexConsumer vc, PoseStack.Pose pose, int light, Vector3f p, float u, float v, int f, float a) {
		float r = 1f, g = 1f, b = 1f;
		if (a > -0.35f) {
			float t = Mth.clamp((a + 0.35f) / 0.45f, 0f, 1f);
			g = Mth.lerp(t, 1f, 0.58f);
			b = Mth.lerp(t, 1f, 0.46f);
			t = GhostRiderFlames.smooth((a - 0.15f) / 0.6f);
			r = Mth.lerp(t, r, 0.24f);
			g = Mth.lerp(t, g, 0.12f);
			b = Mth.lerp(t, b, 0.09f);
		}
		vertex(vc, pose, light, p, u, v, FACE_N[f][0], FACE_N[f][1], FACE_N[f][2], r, g, b);
	}

	/** A skull (head texture and its raised bone) grown by {@code g}, tinted {@code shade}. */
	static void skullBox(PoseStack stack, MultiBufferSource buffers, int light, ModelPart head, ResourceLocation tex, float g, float shade) {
		stack.pushPose();
		head.translateAndRotate(stack);
		PoseStack.Pose pose = stack.last();
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
		for (int layer = 0; layer < 2; layer++) {
			float grow = layer == 0 ? g : Mth.lerp(Mth.clamp((g + 0.6f) / 0.64f, 0f, 1f), g + 0.28f, 0.54f);
			for (int f = 0; f < 6; f++) {
				float u = FACE_UV[f][0] + 32 * layer, v = FACE_UV[f][1];
				for (int i = 0; i < 4; i++) {
					float a = i == 0 || i == 3 ? 0f : 8f, b = i < 2 ? 0f : 8f;
					vertex(vc, pose, light, head(f, a, b, grow, new Vector3f()).mul(PX), u + Mth.clamp(a, 0.01f, 7.99f), v + Mth.clamp(b, 0.01f, 7.99f), FACE_N[f][0],
							FACE_N[f][1], FACE_N[f][2], shade, shade, shade);
				}
			}
		}
		stack.popPose();
	}

	/** The eyes lighting in the sockets, {@code k} 0..1 (past 1: flaring). {@code g}: how far the skull is grown. */
	static void eyes(PoseStack stack, MultiBufferSource buffers, ModelPart head, ResourceLocation glowTex, float g, float k, boolean blue) {
		if (k <= 0.01f) {
			return;
		}
		stack.pushPose();
		head.translateAndRotate(stack);
		PoseStack.Pose pose = stack.last();
		float c = Math.min(1f, k);
		VertexConsumer vc = buffers.getBuffer(RenderType.eyes(glowTex));
		float grow = g + 0.05f;
		for (int turn = 0; turn < 2; turn++) {
			for (int n = 0; n < 4; n++) {
				int i = turn == 0 ? n : 3 - n;
				float a = i == 0 || i == 3 ? 0f : 8f, b = i < 2 ? 0f : 8f;
				vertex(vc, pose, 0xF000F0, head(1, a, b, grow, new Vector3f()).mul(PX), 8 + Mth.clamp(a, 0.01f, 7.99f), 8 + Mth.clamp(b, 0.01f, 7.99f), 0f, 0f, -1f, c, c, c);
			}
		}
		VertexConsumer halo = GhostRiderFlames.glows(buffers);
		Vector3f cam = GhostRiderFlames.camera(pose);
		for (int s = -1; s <= 1; s += 2) {
			Vector3f at = head(1, 4f + s * 1.6f, 3.5f, g + 0.45f, new Vector3f()).mul(PX);
			if (cam.z < at.z) { // (never through the back of the skull)
				GhostRiderFlames.spot(halo, pose, at, cam, (1.1f + 1.3f * k) * PX, blue ? 0.3f : 1f, blue ? 0.6f : 0.5f, blue ? 1f : 0.1f, 0.55f * k);
			}
		}
		stack.popPose();
	}

	/** Molten skin running down the face, off the jaw, and falling: {@code ticks} since the melt began, of {@code length}. */
	static void drips(PoseStack stack, MultiBufferSource buffers, int light, ModelPart head, ResourceLocation skin, float ticks, float length, boolean blue) {
		if (order == null) {
			buildFace();
		}
		PoseStack hs = new PoseStack();
		head.translateAndRotate(hs);
		Matrix4f toBody = hs.last().pose();
		PoseStack.Pose pose = stack.last();
		for (int pass = 0; pass < 2; pass++) {
			VertexConsumer vc = pass == 0 ? buffers.getBuffer(RenderType.entityCutoutNoCull(skin)) : GhostRiderFlames.lights(buffers);
			for (int i = 0; i < 23; i++) {
				drip(pose, vc, pass == 1, light, toBody, i, ticks, length, blue);
			}
		}
	}

	private static void drip(PoseStack.Pose pose, VertexConsumer vc, boolean glow, int light, Matrix4f toBody, int i, float ticks, float length, boolean blue) {
		{ // (one drip)
			int f = i % 9 < 5 ? 1 : i % 9 == 5 ? 0 : i % 9 == 6 ? 2 : i % 9 == 7 ? 3 : 1;
			int ci = 1 + (int) (GhostRiderFlames.hash(i, 31) * (N - 2)), cj = 4 + (int) (GhostRiderFlames.hash(i, 32) * (N - 7));
			float start = length * (order[f][cj * V + ci] + 0.45f * BAND) / (1f + BAND) + 3f * GhostRiderFlames.hash(i, 33);
			float t = ticks - start;
			if (t < 0f || t > 46f) {
				return;
			}
			float a0 = ci / (float) SUB, b0 = cj / (float) SUB, size = 0.24f + 0.24f * GhostRiderFlames.hash(i, 34);
			float slide = 0.05f * t + 0.022f * t * t; // pixels down the face
			float b = b0 + slide, tail = Math.min(slide, 0.4f + slide * 0.45f);
			Vector3f lo, hi;
			boolean falling = b > 8.8f;
			if (!falling) {
				lo = toBody.transformPosition(head(f, a0, b, 0.35f, new Vector3f()).mul(PX));
				hi = toBody.transformPosition(head(f, a0, b - tail, 0.2f, new Vector3f()).mul(PX));
			} else {
				float reach = 8.8f - b0, hit = (-0.05f + Mth.sqrt(0.0025f + 0.088f * reach)) / 0.044f, fall = t - hit;
				lo = toBody.transformPosition(head(f, a0, 8.8f, 0.35f, new Vector3f()).mul(PX));
				lo.y += (0.7f * fall + 0.62f * fall * fall) * PX;
				if (lo.y > 1.49f) {
					// on the ground: it glows a moment and is gone
					float k = 1f - (lo.y - 1.49f) / 3.2f;
					if (k > 0f && glow) {
						float r = 0.9f * PX, y = 1.485f;
						GhostRiderFlames.light(vc, pose, new Vector3f(lo.x - r, y, lo.z - r), new Vector3f(lo.x + r, y, lo.z - r), new Vector3f(lo.x + r, y, lo.z + r),
								new Vector3f(lo.x - r, y, lo.z + r), blue ? 0.2f : 0.9f, blue ? 0.5f : 0.25f, blue ? 1f : 0.03f, k * 0.7f, k * 0.7f, k * 0.7f, k * 0.7f);
					}
					return;
				}
				hi = new Vector3f(lo).sub(0f, Math.min(1.9f, 0.7f + 0.35f * fall) * PX, 0f);
			}
			float u = FACE_UV[f][0] + (float) Math.floor(a0) + 0.5f, v = FACE_UV[f][1] + (float) Math.floor(b0) + 0.5f;
			if (!glow) {
				box(vc, pose, light, hi, lo, size * PX, u, v, 0.55f, 0.27f, 0.18f);
				return;
			}
			// its glowing underside
			float r = size * PX * 1.08f, h = Math.min((lo.y - hi.y) * 0.4f, 0.5f * PX), k = 0.7f;
			for (int n = 0; n < 4; n++) {
				float x0 = CORNERS[n][0] * r, z0 = CORNERS[n][1] * r, x1 = CORNERS[(n + 1) % 4][0] * r, z1 = CORNERS[(n + 1) % 4][1] * r;
				GhostRiderFlames.light(vc, pose, new Vector3f(lo.x + x0, lo.y - h, lo.z + z0), new Vector3f(lo.x + x1, lo.y - h, lo.z + z1),
						new Vector3f(lo.x + x1, lo.y + 0.004f, lo.z + z1), new Vector3f(lo.x + x0, lo.y + 0.004f, lo.z + z0), blue ? 0.25f : 1f, blue ? 0.55f : 0.36f,
						blue ? 1f : 0.05f, 0f, 0f, k, k);
			}
		}
	}

	private static final float[][] CORNERS = { { -1, -1 }, { 1, -1 }, { 1, 1 }, { -1, 1 } };

	/** An upright box from {@code hi} to {@code lo}, {@code r} half as wide, one texel of {@code vc}'s skin all over. */
	private static void box(VertexConsumer vc, PoseStack.Pose pose, int light, Vector3f hi, Vector3f lo, float r, float u, float v, float cr, float cg, float cb) {
		float[][] c = { { -r, -r }, { r, -r }, { r, r }, { -r, r } };
		float[][] n = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
		for (int s = 0; s < 4; s++) {
			float[] a = c[s], b = c[(s + 1) % 4];
			vertex(vc, pose, light, new Vector3f(hi.x + a[0] * 0.7f, hi.y, hi.z + a[1] * 0.7f), u, v, n[s][0], 0f, n[s][1], cr, cg, cb);
			vertex(vc, pose, light, new Vector3f(hi.x + b[0] * 0.7f, hi.y, hi.z + b[1] * 0.7f), u, v, n[s][0], 0f, n[s][1], cr, cg, cb);
			vertex(vc, pose, light, new Vector3f(lo.x + b[0], lo.y, lo.z + b[1]), u, v, n[s][0], 0f, n[s][1], cr, cg, cb);
			vertex(vc, pose, light, new Vector3f(lo.x + a[0], lo.y, lo.z + a[1]), u, v, n[s][0], 0f, n[s][1], cr, cg, cb);
		}
		for (int i = 0; i < 4; i++) {
			vertex(vc, pose, light, new Vector3f(lo.x + c[i][0], lo.y, lo.z + c[i][1]), u, v, 0f, 1f, 0f, cr, cg, cb);
		}
	}

	/** Small flames catching on the head as it burns: {@code k} how strongly. */
	static void smoulder(PoseStack stack, MultiBufferSource buffers, ModelPart head, float melt, float k, Vector3f up, float time, boolean blue) {
		if (k <= 0.02f) {
			return;
		}
		if (order == null) {
			buildFace();
		}
		PoseStack hs = new PoseStack();
		head.translateAndRotate(hs);
		Matrix4f toBody = hs.last().pose();
		PoseStack.Pose pose = stack.last();
		Vector3f cam = GhostRiderFlames.camera(pose);
		VertexConsumer vc = GhostRiderFlames.flames(buffers, blue);
		for (int i = 0; i < 26; i++) {
			int f = i % 5, ci = 1 + (int) (GhostRiderFlames.hash(i, 51) * (N - 2)), cj = 1 + (int) (GhostRiderFlames.hash(i, 52) * (N - 2));
			float a = burnt(melt, order[f][cj * V + ci]);
			float s = GhostRiderFlames.smooth((a - 0.15f) / 0.4f) * GhostRiderFlames.smooth((2.1f - a) / 0.9f) * k;
			if (s <= 0.05f) {
				continue;
			}
			Vector3f at = toBody.transformPosition(head(f, ci / (float) SUB, cj / (float) SUB, 0.3f, new Vector3f()).mul(PX));
			float len = (2.1f + 2.4f * GhostRiderFlames.hash(i, 53)) * PX * s * (0.8f + 0.25f * Mth.sin(time * 0.7f + i));
			Vector3f rise = new Vector3f(up).mul(len);
			GhostRiderFlames.tongue(vc, pose, at, GhostRiderFlames.across(at, rise, cam, len * 0.36f), rise, time, 60 + i);
		}
	}

	// ================================================================ the burst

	/** The held breath before it: sparks drawn in to the skull, {@code t} 0..1. */
	static void gather(PoseStack stack, MultiBufferSource buffers, Vector3f centre, float t, boolean blue) {
		PoseStack.Pose pose = stack.last();
		Vector3f cam = GhostRiderFlames.camera(pose);
		VertexConsumer lights = GhostRiderFlames.lights(buffers);
		for (int i = 0; i < 30; i++) {
			float d = GhostRiderFlames.hash(i, 61) * 0.45f, k = Mth.clamp((t - d) / 0.55f, 0f, 1f);
			if (k <= 0f || k >= 1f) {
				continue;
			}
			float r = 1.15f * (1f - k * k) + 0.05f;
			Vector3f at = ball(i, 62).mul(r).add(centre);
			GhostRiderFlames.spot(lights, pose, at, cam, 0.011f + 0.009f * k, blue ? 0.3f : 1f, blue ? 0.65f : 0.55f, blue ? 1f : 0.12f, Math.min(1f, k * 3f));
		}
		VertexConsumer glow = GhostRiderFlames.glows(buffers);
		GhostRiderFlames.spot(glow, pose, centre, cam, 0.42f * t + 0.1f, blue ? 0.2f : 1f, blue ? 0.45f : 0.38f, blue ? 1f : 0.06f, 0.5f * t);
	}

	private static Vector3f ball(int i, int salt) {
		float y = 1f - 2f * GhostRiderFlames.hash(i, salt), a = Mth.TWO_PI * GhostRiderFlames.hash(i, salt + 1), r = Mth.sqrt(Math.max(0f, 1f - y * y));
		return new Vector3f(r * Mth.cos(a), y, r * Mth.sin(a));
	}

	/** The skull igniting, {@code t} ticks ago: a flash, jets, a ring of fire sweeping out, and embers. */
	static void burst(PoseStack stack, MultiBufferSource buffers, Vector3f centre, float t, float time, boolean blue) {
		PoseStack.Pose pose = stack.last();
		Vector3f cam = GhostRiderFlames.camera(pose);
		float cr = blue ? 0.3f : 1f, cg = blue ? 0.62f : 0.5f, cb = blue ? 1f : 0.12f;
		if (t < 9f) {
			// one flash, out in under half a second
			VertexConsumer glow = GhostRiderFlames.glows(buffers);
			float k = 1f - t / 9f;
			GhostRiderFlames.spot(glow, pose, centre, cam, 0.7f + 1.9f * (1f - (1f - t / 9f) * (1f - t / 9f)), cr, cg, cb, 1f * k);
			GhostRiderFlames.spot(glow, pose, centre, cam, 0.5f + 0.7f * Math.min(1f, t / 3f), 1f, blue ? 1f : 0.92f, blue ? 1f : 0.7f, Math.max(0f, 1.2f - t / 4f));
		}
		VertexConsumer fire = GhostRiderFlames.flames(buffers, blue);
		if (t < 8f) {
			// jets out of the skull in every direction
			float k = Mth.sin(Mth.PI * Math.min(1f, (t + 1f) / 9f));
			for (int i = 0; i < 16; i++) {
				Vector3f dir = ball(i, 71);
				dir.y = -Math.abs(dir.y) * 0.8f - 0.05f;
				dir.normalize();
				Vector3f at = new Vector3f(dir).mul(0.12f + 0.05f * t).add(centre);
				Vector3f rise = dir.mul((0.7f + 0.7f * GhostRiderFlames.hash(i, 72)) * k);
				GhostRiderFlames.lick(fire, pose, at, GhostRiderFlames.across(at, rise, cam, 0.2f * k), rise, time, 80 + i);
			}
		}
		if (t < 13f) {
			// the ring, at the height of his jaw, laid over so it rolls outward
			float q = t / 13f, r = 0.35f + 2.1f * (1f - (1f - q) * (1f - q)), s = (1f - q) * (0.35f + 0.65f * Math.min(1f, t / 2f));
			int n = 44;
			for (int i = 0; i < n; i++) {
				float a = Mth.TWO_PI * i / n, cos = Mth.cos(a), sin = Mth.sin(a);
				Vector3f at = new Vector3f(centre.x + cos * r, centre.y + 0.16f + 0.16f * (GhostRiderFlames.hash(i, 78) - 0.5f), centre.z + sin * r);
				float len = (0.26f + 0.24f * GhostRiderFlames.hash(i, 73)) * s;
				Vector3f rise = new Vector3f(cos * 0.95f * len, -len * 0.8f, sin * 0.95f * len);
				GhostRiderFlames.lick(fire, pose, at, new Vector3f(-sin, 0f, cos).mul(Math.min(0.17f, Mth.PI * r / n * 1.7f) * Math.min(1f, s * 1.7f + 0.15f)), rise, time, 100 + i);
			}
			VertexConsumer lights = GhostRiderFlames.lights(buffers);
			for (int i = 0; i < 32; i++) {
				float a = Mth.TWO_PI * i / 32f, b = Mth.TWO_PI * (i + 1) / 32f, in = r * 0.72f, y = centre.y + 0.24f, k = 0.55f * (1f - q);
				GhostRiderFlames.light(lights, pose, new Vector3f(centre.x + Mth.cos(a) * r, y, centre.z + Mth.sin(a) * r), new Vector3f(centre.x + Mth.cos(b) * r, y, centre.z + Mth.sin(b) * r),
						new Vector3f(centre.x + Mth.cos(b) * in, y, centre.z + Mth.sin(b) * in), new Vector3f(centre.x + Mth.cos(a) * in, y, centre.z + Mth.sin(a) * in), cr, cg, cb, k, k, 0f, 0f);
			}
		}
		// embers: thrown out hard, slowed by the air, then falling
		VertexConsumer lights = GhostRiderFlames.lights(buffers);
		for (int i = 0; i < 70; i++) {
			float life = 14f + 20f * GhostRiderFlames.hash(i, 74);
			if (t >= life) {
				continue;
			}
			Vector3f dir = ball(i, 75);
			dir.y = dir.y * 0.6f - 0.45f;
			float out = (1.1f + 1.9f * GhostRiderFlames.hash(i, 76)) * (1f - (float) Math.exp(-t * 0.17f));
			Vector3f at = dir.mul(out).add(centre);
			at.y += 0.0042f * t * t;
			at.x += 0.05f * Mth.sin(time * 0.35f + i);
			if (at.y > 1.49f) {
				continue;
			}
			float k = 1f - t / life;
			GhostRiderFlames.spot(lights, pose, at, cam, (0.018f + 0.022f * GhostRiderFlames.hash(i, 77)) * (0.4f + 0.6f * k), cr, cg * (0.5f + 0.7f * k), cb, Math.min(1f, k * 1.8f));
		}
	}
}
