package com.projecthero.mod.client.stand;

import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.omnitrix.OmnitrixFxRenderType;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskMoves;
import com.projecthero.mod.stand.data.TuskLook;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Tusk round 3 (user: "change the nail shooting vfx, make it look like how it looks in the anime"): the nails' look, after the
 * Steel Ball Run anime's Nail Bullet: flat pale-cyan discs of light popping over one another at the hand, then electric-blue streaks
 * with white cores and star glints twisting round each other; a swirl where they strike. From Act 2 the golden rectangle and its spiral
 * join in, and every Act adds strands and size. All drawn here as flat quads; real things, so everyone sees them.
 */
public final class TuskFx {
	static final int WHITE = 0xFFFFFF;
	static final int PALE = 0xBDF1FF;
	static final int CYAN = 0x39C8FF;
	static final int BLUE = 0x1677FF;
	static final int GOLD = 0xF8C93A;
	static final int HOT = 0xFFF2B8;
	private static final float PHI = 1.618034f;

	/** Tangent of half the world's field of view, this frame (the first-person hand is drawn with its own). */
	static float tanFov = 0.7f;

	private TuskFx() {
	}

	// ================================================================ shapes (positions in whatever space m takes; eye = the camera there)

	private static void v(VertexConsumer vc, Matrix4f m, Vec3 p, int c, float a) {
		vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(c >> 16 & 255, c >> 8 & 255, c & 255, Mth.clamp((int) (a * 255f), 0, 255));
	}

	static Vec3[] plane(Vec3 n) {
		Vec3 u = (Math.abs(n.y) < 0.9 ? n.cross(new Vec3(0, 1, 0)) : n.cross(new Vec3(1, 0, 0))).normalize();
		return new Vec3[] { u, n.cross(u).normalize() };
	}

	/** A disc, {@code inner} alpha in the middle to {@code edge} at the rim. */
	static void disc(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, float r, int colour, float inner, float edge) {
		Vec3[] f = plane(n);
		for (int i = 0; i < 20; i++) {
			float a0 = i * Mth.TWO_PI / 20f, a1 = (i + 1) * Mth.TWO_PI / 20f;
			Vec3 p0 = c.add(f[0].scale(Mth.cos(a0) * r)).add(f[1].scale(Mth.sin(a0) * r));
			Vec3 p1 = c.add(f[0].scale(Mth.cos(a1) * r)).add(f[1].scale(Mth.sin(a1) * r));
			v(vc, m, c, colour, inner);
			v(vc, m, c, colour, inner);
			v(vc, m, p1, colour, edge);
			v(vc, m, p0, colour, edge);
		}
	}

	/** A ribbon through {@code pts}, turned to the eye, its width and alpha given at both ends. */
	static void ribbon(VertexConsumer vc, Matrix4f m, List<Vec3> pts, Vec3 eye, float w0, float w1, int c0, int c1, float a0, float a1) {
		int n = pts.size();
		if (n < 2) {
			return;
		}
		Vec3 lastL = null, lastR = null;
		float lastA = 0f;
		int lastC = c0;
		for (int i = 0; i < n; i++) {
			Vec3 p = pts.get(i);
			Vec3 d = pts.get(Math.min(n - 1, i + 1)).subtract(pts.get(Math.max(0, i - 1)));
			Vec3 s = d.cross(p.subtract(eye));
			s = s.lengthSqr() < 1.0e-9 ? new Vec3(0, 1, 0) : s.normalize();
			float t = i / (float) (n - 1);
			s = s.scale(Mth.lerp(t, w0, w1));
			Vec3 l = p.add(s), r = p.subtract(s);
			float a = Mth.lerp(t, a0, a1);
			int c = t < 0.5f ? c0 : c1;
			if (lastL != null) {
				v(vc, m, lastL, lastC, lastA);
				v(vc, m, lastR, lastC, lastA);
				v(vc, m, r, c, a);
				v(vc, m, l, c, a);
			}
			lastL = l;
			lastR = r;
			lastA = a;
			lastC = c;
		}
	}

	static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, float r, float w, int colour, float a) {
		Vec3[] f = plane(n);
		for (int i = 0; i < 28; i++) {
			float a0 = i * Mth.TWO_PI / 28f, a1 = (i + 1) * Mth.TWO_PI / 28f;
			Vec3 d0 = f[0].scale(Mth.cos(a0)).add(f[1].scale(Mth.sin(a0))), d1 = f[0].scale(Mth.cos(a1)).add(f[1].scale(Mth.sin(a1)));
			v(vc, m, c.add(d0.scale(r)), colour, a);
			v(vc, m, c.add(d1.scale(r)), colour, a);
			v(vc, m, c.add(d1.scale(Math.max(0f, r - w))), colour, 0f);
			v(vc, m, c.add(d0.scale(Math.max(0f, r - w))), colour, 0f);
		}
	}

	/** A four-pointed star of light facing the eye. */
	static void glint(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 eye, float r, float turn, int colour, float a) {
		Vec3 n = eye.subtract(c);
		if (n.lengthSqr() < 1.0e-6 || a <= 0.01f) {
			return;
		}
		Vec3[] f = plane(n.normalize());
		for (int i = 0; i < 4; i++) {
			float g = turn + i * Mth.HALF_PI;
			Vec3 d = f[0].scale(Mth.cos(g)).add(f[1].scale(Mth.sin(g))), s = f[0].scale(-Mth.sin(g)).add(f[1].scale(Mth.cos(g))).scale(r * 0.11);
			Vec3 tip = c.add(d.scale(i % 2 == 0 ? r : r * 0.62));
			v(vc, m, c.add(s), WHITE, a);
			v(vc, m, c.subtract(s), WHITE, a);
			v(vc, m, tip, colour, 0f);
			v(vc, m, tip, colour, 0f);
		}
	}

	/** The golden rectangle, its nested squares and the spiral through them, unrolling by {@code grow} (0-1), in the plane of u and w. */
	static void goldenSpiral(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 u, Vec3 w, Vec3 eye, float size, float grow, float alpha) {
		float line = size * 0.012f;
		// rectangle PHI x 1 centred on the spiral's pole
		double x = 0, y = 0, lw = PHI, lh = 1;
		double px = PHI * 0.7236, py = 0.7236; // the pole of this winding
		List<Vec3> spiral = new java.util.ArrayList<>();
		int steps = 7, shown = Math.max(1, Math.round(grow * steps));
		for (int k = 0; k < steps; k++) {
			double s = Math.min(lw, lh);
			double cx, cy, from;
			if (k < shown) {
				double[][] q = { { x, y }, { x + lw, y }, { x + lw, y + lh }, { x, y + lh }, { x, y } };
				List<Vec3> box = new java.util.ArrayList<>();
				for (double[] p : q) {
					box.add(at(c, u, w, size, p[0] - px, p[1] - py));
				}
				for (int i = 0; i < 4; i++) {
					ribbon(vc, m, box.subList(i, i + 2), eye, line, line, GOLD, GOLD, alpha * 0.7f, alpha * 0.7f);
				}
			}
			// cut the square off: left, bottom, right, top in turn
			switch (k % 4) {
				case 0 -> {
					cx = x + s;
					cy = y + s;
					from = Math.PI;
					x += s;
					lw -= s;
				}
				case 1 -> {
					cx = x;
					cy = y + s;
					from = Math.PI * 1.5;
					y += s;
					lh -= s;
				}
				case 2 -> {
					cx = x + lw - s;
					cy = y;
					from = 0;
					lw -= s;
				}
				default -> {
					cx = x + s;
					cy = y + lh - s;
					from = Math.PI * 0.5;
					lh -= s;
				}
			}
			for (int i = 0; i <= 8 && k < shown; i++) {
				double g = from + i / 8.0 * Math.PI / 2;
				spiral.add(at(c, u, w, size, cx + Math.cos(g) * s - px, cy + Math.sin(g) * s - py));
			}
		}
		ribbon(vc, m, spiral, eye, size * 0.045f, size * 0.02f, GOLD, GOLD, alpha * 0.55f, alpha * 0.8f);
		ribbon(vc, m, spiral, eye, size * 0.018f, size * 0.008f, HOT, WHITE, alpha, alpha);
	}

	private static Vec3 at(Vec3 c, Vec3 u, Vec3 w, float size, double x, double y) {
		return c.add(u.scale(x * size)).add(w.scale(y * size));
	}

	/** Logarithmic arms curling out of {@code c}: the swirl. */
	static void swirl(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, Vec3 eye, int arms, float r, float turn, int colour, float a) {
		Vec3[] f = plane(n.normalize());
		for (int k = 0; k < arms; k++) {
			List<Vec3> pts = new java.util.ArrayList<>();
			for (int i = 0; i <= 14; i++) {
				float x = i / 14f, g = turn + k * Mth.TWO_PI / arms + x * 3.6f;
				double d = r * (Math.exp(x * 1.8) - 1) / (Math.exp(1.8) - 1);
				pts.add(c.add(f[0].scale(Math.cos(g) * d)).add(f[1].scale(Math.sin(g) * d)).add(n.scale((1 - x) * r * 0.35)));
			}
			ribbon(vc, m, pts, eye, r * 0.09f, 0.0f, colour, colour, a, 0f);
			ribbon(vc, m, pts, eye, r * 0.035f, 0.0f, WHITE, PALE, a, 0f);
		}
	}

	/** A nail spinning about {@code axis}: a white sliver inside a disc of its own blur. */
	static void spinningNail(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 axis, Vec3 eye, float r, float time, int act, float a) {
		Vec3[] f = plane(axis);
		disc(vc, m, c, axis, r * 1.5f, act >= 2 ? GOLD : CYAN, a * 0.35f, 0f);
		disc(vc, m, c, axis, r, PALE, a * 0.55f, a * 0.25f);
		ring(vc, m, c, axis, r, r * 0.35f, act >= 2 ? HOT : WHITE, a * 0.9f);
		for (int i = 0; i < 2; i++) {
			float g = time * 1.9f + i * Mth.PI;
			Vec3 d = f[0].scale(Mth.cos(g) * r * 1.05).add(f[1].scale(Mth.sin(g) * r * 1.05));
			Vec3 s = f[0].scale(-Mth.sin(g) * r * 0.32).add(f[1].scale(Mth.cos(g) * r * 0.32));
			v(vc, m, c.add(s), 0xFFE3EC, a);
			v(vc, m, c.subtract(s), 0xFFE3EC, a);
			v(vc, m, c.add(d).subtract(s.scale(0.4)), WHITE, a);
			v(vc, m, c.add(d).add(s.scale(0.4)), WHITE, a);
		}
		glint(vc, m, c, eye, r * 1.9f, time * 0.35f, act >= 2 ? GOLD : CYAN, a * 0.8f);
	}

	/** Effects right in front of the eye (his own hand in first person) are drawn smaller. */
	static float close(Vec3 p, Vec3 eye) {
		return Mth.clamp((float) p.distanceTo(eye) / 3f, 0.22f, 1f);
	}

	/** A nail in flight: its path behind it ({@code path}, head first), blue streaks twisting round a white core. */
	static void trail(VertexConsumer vc, Matrix4f m, List<Vec3> path, Vec3 eye, float time, int act, boolean heavy) {
		float length = (heavy ? 7f : 4.5f) + act * 0.6f, width = (heavy ? 1.7f : 1f) * (0.8f + act * 0.16f);
		// resample the path evenly from the head back
		List<Vec3> pts = new java.util.ArrayList<>();
		float step = 0.11f, carry = 0f;
		pts.add(path.get(0));
		for (int i = 0; i + 1 < path.size() && pts.size() * step < length; i++) {
			Vec3 a = path.get(i), b = path.get(i + 1);
			float len = (float) a.distanceTo(b), d = step - carry;
			while (d <= len && pts.size() * step < length) {
				pts.add(a.lerp(b, d / len));
				d += step;
			}
			carry = len - (d - step);
		}
		if (pts.size() < 3) {
			return;
		}
		ribbon(vc, m, pts, eye, 0.085f * width, 0.0f, CYAN, BLUE, 0.5f, 0f);
		ribbon(vc, m, pts.subList(0, Math.max(3, pts.size() * 2 / 3)), eye, 0.032f * width, 0.0f, WHITE, PALE, 1f, 0f);
		int strands = act == 1 ? 2 : act == 4 ? 4 : 3;
		for (int k = 0; k < strands; k++) {
			List<Vec3> coil = new java.util.ArrayList<>();
			for (int i = 0; i < pts.size(); i++) {
				Vec3 d = pts.get(Math.max(0, i - 1)).subtract(pts.get(Math.min(pts.size() - 1, i + 1)));
				Vec3[] f = plane(d.lengthSqr() < 1.0e-8 ? new Vec3(0, 0, 1) : d.normalize());
				float x = i / (float) (pts.size() - 1), g = i * step * 4.2f + time * 1.4f + k * Mth.TWO_PI / strands;
				double r = width * (0.03 + 0.17 * Math.min(1, x * 3)) * close(pts.get(i), eye);
				coil.add(pts.get(i).add(f[0].scale(Math.cos(g) * r)).add(f[1].scale(Math.sin(g) * r)));
			}
			boolean gold = act >= 2 && k % 2 == 1 || heavy && act >= 2;
			ribbon(vc, m, coil, eye, 0.030f * width, 0.006f, gold ? GOLD : CYAN, gold ? GOLD : BLUE, 0.95f, 0f);
			ribbon(vc, m, coil, eye, 0.011f * width, 0.0f, gold ? HOT : WHITE, gold ? HOT : PALE, 0.9f, 0f);
		}
		for (int i = 1; i <= 2; i++) {
			int at = Math.min(pts.size() - 1, i * 10);
			glint(vc, m, pts.get(at), eye, 0.16f * width * close(pts.get(at), eye), time * 0.6f + i, CYAN, 0.8f - i * 0.25f);
		}
	}

	/** The nail leaving a fingertip: {@code t} 0-1. */
	static void muzzle(VertexConsumer vc, Matrix4f m, Vec3 tip, Vec3 dir, Vec3 eye, float t, int act, boolean heavy, int seed, float near) {
		float s = (heavy ? 1.6f : 1f) * (0.85f + act * 0.1f) * near, fade = 1f - t;
		Vec3 n = eye.subtract(tip);
		n = n.lengthSqr() < 1.0e-6 ? dir : n.normalize();
		Vec3[] f = plane(n);
		// the anime's bubbles: flat discs popping over one another, each a moment after the last
		for (int i = 0; i < 4; i++) {
			float x = Mth.clamp((t - i * 0.09f) / 0.5f, 0f, 1f);
			if (x <= 0f || x >= 1f) {
				continue;
			}
			float g = seed * 2.4f + i * 2.2f;
			double off = s * 0.09 * i;
			Vec3 c = tip.add(f[0].scale(Math.cos(g) * off)).add(f[1].scale(Math.sin(g) * off)).add(dir.scale(0.04 * i * near));
			float r = s * (0.07f + 0.035f * i) * (0.5f + 0.8f * x);
			disc(vc, m, c, n, r, i % 2 == 0 ? PALE : CYAN, (1f - x) * 0.65f, (1f - x) * 0.45f);
			ring(vc, m, c, n, r, r * 0.22f, WHITE, (1f - x) * 0.9f);
		}
		swirl(vc, m, tip.add(dir.scale(0.06 * near)), dir, eye, 3, s * (0.12f + 0.28f * t), -t * 5f + seed, act >= 2 ? GOLD : CYAN, fade * fade);
		glint(vc, m, tip, eye, s * 0.42f * fade, 0.4f + seed, CYAN, fade);
		if (act >= 2) {
			Vec3[] w = plane(dir);
			goldenSpiral(vc, m, tip.add(dir.scale(0.1 * near)), w[0], w[1], eye, s * (near < 1f ? 1.5f : 1f) * (0.16f + 0.05f * act) * (0.7f + 0.5f * t), Math.min(1f, t * 3f), fade * 0.9f);
		}
	}

	// ================================================================ server-sent hits (StandFx hands them over)

	static int life(int kind) {
		switch (kind) {
			case StandFxPayload.RIPPER -> {
				return 20;
			}
			case StandFxPayload.WHIRL -> {
				return 24;
			}
			case StandFxPayload.TEAR -> {
				return 18;
			}
			case StandFxPayload.FIST_HOLE -> {
				return 10;
			}
			case StandFxPayload.GOLDEN_HIT -> {
				return 14;
			}
			default -> {
			}
		}
		return kind == StandFxPayload.NAIL_HIT ? 9 : kind == StandFxPayload.NAIL_SLASH ? 8 : kind == StandFxPayload.GROUND_SLASH ? 18 : 30;
	}

	static void draw(VertexConsumer vc, Matrix4f m, int kind, Vec3 c, Vec3 dir, float size, float t, float spin, Vec3 eye) {
		int act = Mth.clamp((int) size, 1, 4);
		boolean heavy = size - act > 0.25f;
		Vec3 n = dir.lengthSqr() > 1.0e-4 ? dir.normalize() : eye.subtract(c).normalize();
		float fade = 1f - t, out = 1f - fade * fade;
		switch (kind) {
			case StandFxPayload.NAIL_HIT -> {
				float s = (0.55f + 0.12f * act) * (heavy ? 1.7f : 1f);
				swirl(vc, m, c, n, eye, 3 + act / 2, s * (0.35f + 0.8f * out), spin + out * 2.5f, CYAN, fade);
				if (act >= 2) {
					swirl(vc, m, c, n, eye, 2 + act / 2, s * (0.3f + 1.0f * out), spin + 0.6f + out * 3f, GOLD, fade);
				}
				Vec3 face = eye.subtract(c).normalize();
				disc(vc, m, c, face, s * (0.14f + 0.3f * out), PALE, fade * fade * 0.8f, fade * fade * 0.3f);
				ring(vc, m, c, n, s * (0.2f + 0.75f * out), s * 0.12f * fade + 0.01f, WHITE, fade * 0.8f);
				glint(vc, m, c, eye, s * 0.9f * fade, spin, CYAN, fade);
			}
			case StandFxPayload.NAIL_SLASH -> {
				Vec3 r = new Vec3(-n.z, 0, n.x);
				float head = Mth.lerp(Math.min(1f, t * 1.7f), 1.35f, -1.35f), tail = Mth.lerp(Mth.clamp(t * 1.7f - 0.75f, 0f, 1f), 1.35f, -1.35f);
				for (int k = 0; k < 2 + act; k++) {
					List<Vec3> pts = new java.util.ArrayList<>();
					for (int i = 0; i <= 18; i++) {
						float x = i / 18f, g = Mth.lerp(x, head, tail);
						double rad = 1.35 + act * 0.12 + Math.cos(x * 14 + k * 2.1 + t * 9) * 0.12;
						pts.add(c.add(n.scale(Math.cos(g) * rad)).add(r.scale(Math.sin(g) * rad)).add(0, Math.sin(x * 14 + k * 2.1 + t * 9) * 0.14 - 0.1, 0));
					}
					boolean gold = act >= 2 && k % 2 == 1;
					ribbon(vc, m, pts, eye, 0.075f, 0.0f, gold ? GOLD : CYAN, gold ? GOLD : BLUE, fade, 0f);
					ribbon(vc, m, pts, eye, 0.028f, 0.0f, WHITE, PALE, fade, 0f);
				}
			}
			case StandFxPayload.GROUND_SLASH -> groundSlash(vc, m, c, dir, Math.max(0f, t * life(kind) - (heavy ? 0.5f : 0f)), spin, eye);
			case StandFxPayload.RIPPER -> ripper(vc, m, c, dir, Math.max(0f, t * life(kind) - (size - Mth.floor(size) > 0.25f ? 0.5f : 0f)), Mth.floor(size), eye);
			case StandFxPayload.WHIRL -> {
				// rings climbing off the victim, and the spiral opening under it
				float a = Mth.sin(Math.min(1f, t * 1.1f) * Mth.PI), g = t * 9f;
				Vec3 up = new Vec3(0, 1, 0);
				goldenSpiral(vc, m, c.add(0, 0.05, 0), new Vec3(Math.cos(g), 0, Math.sin(g)), new Vec3(-Math.sin(g), 0, Math.cos(g)), eye, size * (0.8f + 0.6f * out), Math.min(1f, t * 3f), a);
				for (int i = 0; i < 3; i++) {
					float y = (t * 2.2f + i / 3f) % 1f;
					ring(vc, m, c.add(0, y * size * 1.9, 0), up, size * (0.45f + 0.35f * y), 0.1f, i == 1 ? HOT : GOLD, a * (1f - y));
				}
			}
			case StandFxPayload.TEAR -> tear(vc, m, c, n, t * life(kind), spin, eye);
			case StandFxPayload.FIST_HOLE -> {
				float a = Mth.clamp(t * 5f, 0f, 1f) * Mth.clamp((1f - t) * 3.5f, 0f, 1f);
				disc(vc, m, c, n, 0.46f * a, 0x0A0612, a * 0.97f, a * 0.97f);
				ring(vc, m, c, n, 0.52f * a, 0.14f, GOLD, a);
				ring(vc, m, c.add(n.scale(0.01)), n, 0.42f * a, 0.05f, 0xFF7FC8, a * 0.8f);
				swirl(vc, m, c, n, eye, 3, 0.85f * a, spin + t * 8f, GOLD, a * 0.8f);
			}
			case StandFxPayload.GOLDEN_HIT -> {
				Vec3 face = eye.subtract(c).normalize();
				if (c.distanceToSqr(eye) > 2.5) {
					disc(vc, m, c, face, size * (0.3f + 0.6f * out), HOT, fade * fade * 0.8f, 0f);
					Vec3[] f = plane(n);
					float g = spin + t * 4f;
					goldenSpiral(vc, m, c, f[0].scale(Math.cos(g)).add(f[1].scale(Math.sin(g))), f[0].scale(-Math.sin(g)).add(f[1].scale(Math.cos(g))), eye, size * (0.5f + 1.1f * out), Math.min(1f, t * 4f), fade);
				}
				swirl(vc, m, c, n, eye, 6, size * (0.5f + 1.7f * out), spin + out * 3.5f, GOLD, fade);
				ring(vc, m, c, n, size * (0.3f + 2.2f * out), size * 0.16f * fade + 0.01f, WHITE, fade);
				ring(vc, m, c.add(n.scale(size * 0.5 * out)), n, size * (0.2f + 1.4f * out), size * 0.1f * fade + 0.01f, GOLD, fade * 0.9f);
				glint(vc, m, c, eye, size * 1.5f * fade, spin, GOLD, fade);
			}
			case StandFxPayload.SPIRAL -> {
				if (c.distanceToSqr(eye) < 1.2) {
					return;
				}
				Vec3[] f = plane(n);
				float g = spin + t * 2.2f;
				Vec3 u = f[0].scale(Math.cos(g)).add(f[1].scale(Math.sin(g))), w = f[0].scale(-Math.sin(g)).add(f[1].scale(Math.cos(g)));
				goldenSpiral(vc, m, c, u, w, eye, (0.7f + 0.2f * act) * (0.6f + 0.6f * out), Math.min(1f, t * 2.2f), Mth.sin(t * Mth.PI));
			}
			default -> {
			}
		}
	}

	/** One block of the Ground Slash, {@code age} ticks after it passed: the blade of light standing up out of the ground, and the cut it leaves. */
	private static void groundSlash(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 step, float age, float spin, Vec3 eye) {
		Vec3 up = new Vec3(0, 1, 0), flat = new Vec3(step.x, 0, step.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
		Vec3 side = new Vec3(-flat.z, 0, flat.x);
		// the cut: a dark line with a glowing lip, cooling
		float cool = Mth.clamp(1f - (age - 6f) / 12f, 0f, 1f);
		for (int k = 0; k < 3; k++) {
			Vec3 w = side.scale(k == 0 ? 0.2 : k == 1 ? 0.075 : 0.03), a = c.add(0, 0.02 + k * 0.006, 0), b = a.add(step);
			int col = k == 0 ? CYAN : k == 1 ? PALE : 0x06121E;
			float al = cool * (k == 0 ? 0.4f : k == 1 ? 0.9f : 1f), edge = k == 0 ? 0f : al;
			v(vc, m, a, col, al);
			v(vc, m, b, col, al);
			v(vc, m, b.add(w), col, edge);
			v(vc, m, a.add(w), col, edge);
			v(vc, m, a, col, al);
			v(vc, m, b, col, al);
			v(vc, m, b.subtract(w), col, edge);
			v(vc, m, a.subtract(w), col, edge);
		}
		// the blade: tallest just behind the front, curling forward
		int n = 5;
		float near = Mth.clamp((float) c.distanceTo(eye) / 4f - 0.2f, 0.12f, 1f); // his own view starts inside it
		List<Vec3> rim = new java.util.ArrayList<>();
		Vec3 lastA = null, lastB = null;
		float lastF = 0f;
		for (int i = 0; i <= n; i++) {
			float x = i / (float) n, a = age - x * 0.5f, h = a <= 0f ? 0f : Mth.clamp(a / 1.6f, 0f, 1f) * Mth.clamp(1f - (a - 2f) / 5f, 0f, 1f);
			h *= 0.4f + 0.6f * near;
			Vec3 base = c.add(step.scale(x)), top = base.add(up.scale(1.75 * h)).add(flat.scale(0.45 * h * h)).add(side.scale(Math.sin(spin + x * 3 + a) * 0.05));
			rim.add(top);
			if (lastA != null) {
				v(vc, m, lastA, WHITE, lastF * 0.85f);
				v(vc, m, base, WHITE, h * 0.85f);
				v(vc, m, top, BLUE, h * 0.3f);
				v(vc, m, lastB, BLUE, lastF * 0.3f);
			}
			if (i % 2 == 0 && h > 0.05f) { // seen end-on (from behind him) the sheet is a line: an edge that always faces the eye
				List<Vec3> edge = new java.util.ArrayList<>();
				for (int k = 0; k <= 6; k++) {
					float y = k / 6f;
					edge.add(base.lerp(top, y).add(flat.scale(Math.sin(y * Math.PI) * -0.18 * h)));
				}
				ribbon(vc, m, edge, eye, 0.17f * h * near, 0f, CYAN, BLUE, 0.35f * h, 0.15f * h);
				ribbon(vc, m, edge, eye, 0.06f * h * near, 0f, WHITE, PALE, 0.75f * h, 0.5f * h);
			}
			lastA = base;
			lastB = top;
			lastF = h;
		}
		ribbon(vc, m, rim, eye, 0.04f * near, 0.04f * near, CYAN, CYAN, 0.8f * lastF, 0.8f * lastF);
		if (age < 5f) {
			glint(vc, m, c.add(step.scale(0.5)).add(0, 0.12, 0), eye, 0.5f * (1f - age / 5f), spin, CYAN, 1f - age / 5f);
		}
	}

	/** One block of the Golden Ripper, {@code age} ticks after it passed: a drill of golden spin standing a man high, and the furrow it leaves. */
	private static void ripper(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 step, float age, int gone, Vec3 eye) {
		Vec3 up = new Vec3(0, 1, 0), along = step.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : step.normalize();
		Vec3 flat = new Vec3(along.x, 0, along.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
		Vec3 side = new Vec3(-flat.z, 0, flat.x);
		float cool = Mth.clamp(1f - (age - 5f) / 15f, 0f, 1f), near = Mth.clamp((float) c.distanceTo(eye) / 4f - 0.2f, 0.15f, 1f);
		for (int k = 0; k < 3; k++) { // the furrow
			Vec3 w = side.scale(k == 0 ? 0.55 : k == 1 ? 0.2 : 0.08), a = c.add(0, 0.02 + k * 0.006, 0), b = a.add(step);
			int col = k == 0 ? GOLD : k == 1 ? HOT : 0x2A1404;
			float al = cool * (k == 0 ? 0.45f : k == 1 ? 0.9f : 1f), edge = k == 0 ? 0f : al;
			for (int s = -1; s <= 1; s += 2) {
				v(vc, m, a, col, al);
				v(vc, m, b, col, al);
				v(vc, m, b.add(w.scale(s)), col, edge);
				v(vc, m, a.add(w.scale(s)), col, edge);
			}
		}
		// the drill: strands winding on from one block to the next, tallest just behind the front
		float h = Mth.clamp(age / 1.2f, 0f, 1f) * Mth.clamp(1f - (age - 2.5f) / 6f, 0f, 1f);
		if (h <= 0.02f) {
			return;
		}
		double r = 1.05 * h * (0.5 + 0.5 * near);
		for (int k = 0; k < 4; k++) {
			List<Vec3> pts = new java.util.ArrayList<>();
			for (int i = 0; i <= 8; i++) {
				double x = i / 8.0, g = (gone + x) * 1.9 - age * 0.9 + k * Math.PI / 2;
				pts.add(c.add(step.scale(x)).add(0, 1.0 * h, 0).add(up.scale(Math.cos(g) * r)).add(side.scale(Math.sin(g) * r * 0.8)));
			}
			ribbon(vc, m, pts, eye, 0.13f * h * near, 0.13f * h * near, GOLD, GOLD, 0.65f * h, 0.65f * h);
			ribbon(vc, m, pts, eye, 0.045f * h * near, 0.045f * h * near, HOT, WHITE, h, h);
		}
		if (gone % 3 == 0 && near > 0.5f) { // the spiral itself, every third block, face on to where it goes
			Vec3 mid = c.add(0, 1.0, 0);
			float g = age * 0.8f;
			goldenSpiral(vc, m, mid, side.scale(Math.cos(g)).add(up.scale(Math.sin(g))), side.scale(-Math.sin(g)).add(up.scale(Math.cos(g))), eye, 1.05f * h, 1f, h * 0.9f);
		}
		if (age < 4f) {
			glint(vc, m, c.add(step.scale(0.5)).add(0, 0.3, 0), eye, 0.8f * (1f - age / 4f) * near, gone, GOLD, 1f - age / 4f);
		}
	}

	/** Space torn open like cloth: a ragged upright slit, black inside, its edges gold and fraying, {@code age} ticks on (18 in all). */
	private static void tear(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, float age, float spin, Vec3 eye) {
		Vec3 up = new Vec3(0, 1, 0), side = new Vec3(-n.z, 0, n.x);
		float open = Mth.clamp(age / 2f, 0f, 1f) * Mth.clamp((18f - age) / 4f, 0f, 1f), tall = Mth.clamp(age / 1.2f, 0f, 1f);
		List<Vec3> l = new java.util.ArrayList<>(), r = new java.util.ArrayList<>();
		for (int i = 0; i <= 12; i++) {
			float y = i / 6f - 1f, w = (1f - y * y) * 0.62f * open;
			double jag = (i % 2 == 0 ? 0.07 : -0.05) * open * (1 - y * y) + Math.sin(i * 2.3 + age * 0.9 + spin) * 0.02;
			Vec3 mid = c.add(up.scale(y * 1.15 * tall)).add(side.scale(Math.sin(i * 1.7 + spin) * 0.05));
			l.add(mid.subtract(side.scale(w + jag)));
			r.add(mid.add(side.scale(w + jag)));
		}
		for (int i = 0; i < 12; i++) {
			v(vc, m, l.get(i), 0x0A0612, 0.97f * open);
			v(vc, m, r.get(i), 0x0A0612, 0.97f * open);
			v(vc, m, r.get(i + 1), 0x0A0612, 0.97f * open);
			v(vc, m, l.get(i + 1), 0x0A0612, 0.97f * open);
		}
		float a = Math.max(open, tall * Mth.clamp(1f - age / 3f, 0f, 1f));
		for (List<Vec3> edge : List.of(l, r)) {
			ribbon(vc, m, edge, eye, 0.1f, 0.1f, GOLD, GOLD, a * 0.6f, a * 0.6f);
			ribbon(vc, m, edge, eye, 0.035f, 0.035f, HOT, WHITE, a, a);
		}
		swirl(vc, m, c, n, eye, 4, 0.5f * open, -age * 0.7f, 0xFF7FC8, open * 0.5f);
		for (int i = 0; i < 5; i++) { // threads pulled off the edges
			Vec3 from = (i % 2 == 0 ? l : r).get(2 + i * 2);
			float x = Mth.clamp(age / 7f, 0f, 1f);
			Vec3 d = side.scale(i % 2 == 0 ? -1 : 1).add(up.scale(Math.sin(i * 2.1 + spin) * 0.6));
			ribbon(vc, m, List.of(from.add(d.scale(x * 0.5)), from.add(d.scale(x * 0.5 + 0.25 * (1 - x)))), eye, 0.03f, 0f, GOLD, HOT, 1f - x, 0f);
		}
	}

	/** The Spin wound up on a creature: a golden coil climbing it, a tenth of the way for each, and the spiral growing under it. */
	private static void wound(VertexConsumer vc, Matrix4f m, net.minecraft.world.entity.LivingEntity e, com.projecthero.mod.stand.data.TuskSpin s, long now, float partial, boolean self, Vec3 eye) {
		int n = s.at(now);
		float spun = s.spinning(now, partial);
		if (n <= 0 && spun < 0f) {
			return;
		}
		float x = Math.max(n / 10f, spun >= 0f ? 1f : 0f), hit = Mth.clamp(1f - (now - s.hitAt() + partial) / 5f, 0f, 1f), a = 0.65f + 0.35f * Math.max(hit, spun >= 0f ? 1f : 0f);
		float turn = (now % 72000L + partial) * (0.16f + 0.3f * x + (spun >= 0f ? 0.9f : 0f));
		Vec3 at = e.getPosition(partial);
		double w = e.getBbWidth() * 0.5 + 0.28, tall = e.getBbHeight() * x;
		goldenSpiral(vc, m, at.add(0, 0.06, 0), new Vec3(Math.cos(turn), 0, Math.sin(turn)), new Vec3(-Math.sin(turn), 0, Math.cos(turn)), eye, (float) w * (0.55f + 0.75f * x), x, a);
		if (self) {
			return;
		}
		for (int k = 0; k < 2; k++) {
			List<Vec3> pts = new java.util.ArrayList<>();
			int steps = 8 + Math.round(40 * x);
			for (int i = 0; i <= steps; i++) {
				double y = i / (double) steps, g = turn + k * Math.PI + y * x * 13;
				double r = w * (1 + 0.12 * hit) * (0.85 + 0.15 * Math.cos(y * Math.PI));
				pts.add(at.add(Math.cos(g) * r, 0.1 + y * tall, Math.sin(g) * r));
			}
			float thick = 0.03f + 0.035f * x + 0.03f * hit;
			ribbon(vc, m, pts, eye, thick, thick * 0.5f, GOLD, GOLD, a * 0.55f, a * 0.55f);
			ribbon(vc, m, pts, eye, thick * 0.4f, thick * 0.2f, HOT, WHITE, a, a);
			glint(vc, m, pts.get(pts.size() - 1), eye, 0.14f + 0.16f * x + 0.15f * hit, turn, GOLD, a);
		}
	}

	// ================================================================ drawn from what each player is doing

	static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		tanFov = 1f / Math.max(0.05f, ctx.projectionMatrix().m11());
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		Matrix4f m = pose.last().pose();
		boolean sees = mc.player != null && com.projecthero.mod.stand.Stands.seesStands(mc.player); // (his Stand's own effects and the Spin on a victim; the nails are real)
		if (sees) {
			long now = mc.level.getGameTime();
			for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof net.minecraft.world.entity.LivingEntity le && le.isAlive() && e.distanceToSqr(cam) < 48 * 48) {
					var s = com.projecthero.mod.stand.TuskAct4.spin(le);
					if (s.count() > 0 || s.spunAt() != 0L) {
						wound(ctx.consumers().getBuffer(OmnitrixFxRenderType.FLAT), m, le, s, now, partial, e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson(), cam);
					}
				}
			}
		}
		for (Player p : mc.level.players()) {
			TuskLook l = Tusk.look(p);
			if (l.act() <= 0 || p.isSpectator() || l.travelAt() == 0L && p.distanceToSqr(cam) > 64 * 64) { // (Wormhole Travel: the hole may be 100 blocks from him)
				continue;
			}
			VertexConsumer vc = ctx.consumers().getBuffer(OmnitrixFxRenderType.FLAT);
			if (l.act() == 4 && sees) {
				Act4Render.fx(vc, m, p, partial, p.level().getGameTime() % 24000L + partial, cam);
			}
			float time = p.level().getGameTime() % 24000L + partial;
			hand(vc, m, p, l, partial, time, cam);
			if (l.gliding()) {
				glide(vc, m, p, l, partial, time, cam);
			}
			evolving(vc, m, p, l, partial, time, cam);
			TuskWormhole.render(vc, m, p, l, partial, time, cam);
		}
		TuskFinaleClient.render(ctx, m, partial, cam); // v0.18.3 Infinite Rotation and the Spin Charge (everyone sees them)
		pose.popPose();
		TuskFinaleClient.text(ctx, partial, cam);
	}

	private static void hand(VertexConsumer vc, Matrix4f m, Player p, TuskLook l, float partial, float time, Vec3 eye) {
		float age = TuskHand.age(p, partial);
		if (age < 0f || l.shot() == TuskLook.SHOT_NONE || l.shot() == TuskLook.SHOT_SLASH || l.shot() == TuskLook.SHOT_SELF) {
			return;
		}
		if (l.shot() == TuskLook.SHOT_STORM) {
			// the nails still in the ring round him
			Vec3 at = p.getPosition(partial);
			for (int i = 0; i < l.shots(); i++) {
				if (age < TuskHand.firesAt(l, i)) {
					Vec3 c = at.add(com.projecthero.mod.stand.TuskAct4.stormSpot(i, l.shots(), age)), was = at.add(com.projecthero.mod.stand.TuskAct4.stormSpot(i, l.shots(), Math.max(0f, age - 2f)));
					float near = close(c, eye) * 1.4f, grow = Mth.clamp((age - i * 0.5f) / 3f, 0f, 1f);
					Vec3 mid = at.add(com.projecthero.mod.stand.TuskAct4.stormSpot(i, l.shots(), Math.max(0f, age - 1f)));
					ribbon(vc, m, List.of(c, mid, was), eye, 0.07f * near, 0f, i % 2 == 0 ? GOLD : CYAN, i % 2 == 0 ? GOLD : BLUE, 0.8f * grow, 0f);
					spinningNail(vc, m, c, new Vec3(0, 1, 0), eye, 0.12f * near * grow, time + i, 4, grow);
				}
			}
			return;
		}
		if (l.shot() == TuskLook.SHOT_GROUND) {
			if (age < TuskMoves.GROUND_CHARGE + 4f && !TuskHand.firstPerson(p)) {
				float k = Mth.clamp(age / 3f, 0f, 1f) * Mth.clamp((TuskMoves.GROUND_CHARGE + 4f - age) / 4f, 0f, 1f);
				for (int i = 0; i < 5; i++) {
					spinningNail(vc, m, TuskHand.tip(p, i, partial), new Vec3(0, 1, 0), eye, 0.06f * k, time + i, l.act(), k);
				}
				swirl(vc, m, TuskHand.tip(p, 0, partial), new Vec3(0, 1, 0), eye, 4, 0.2f + age * 0.06f, -time * 1.3f, CYAN, k);
			}
			return;
		}
		boolean first = TuskHand.firstPerson(p), heavy = l.shot() == TuskLook.SHOT_FOCUS || l.shot() == TuskLook.SHOT_SPIN || l.shot() == TuskLook.SHOT_CHARGE;
		Vec3 dir = p.getViewVector(partial);
		for (int i = 0; i < Math.max(1, l.shots()); i++) {
			Vec3 tip = TuskHand.tip(p, i, partial);
			if (tip == null) {
				continue;
			}
			float a = age - TuskHand.firesAt(l, i);
			boolean charging = l.shot() == TuskLook.SHOT_CHARGE;
			// v0.18.3 Infinite Rotation: held, the charge keeps building (it fills over the whole hold, then throbs)
			float x = charging ? Mth.clamp(age / com.projecthero.mod.stand.TuskFinale.MAX_CHARGE, 0f, 1f) : Mth.clamp(1f + a / 8f, 0f, 1f);
			if (a >= 0f && a < 8f) {
				muzzle(vc, m, tip, dir, eye, a / 8f, l.act(), heavy, i, first ? 0.36f : 1f);
			} else if (a < 0f && !first) {
				spinningNail(vc, m, tip, dir, eye, 0.055f + (heavy ? 0.05f * x + (charging ? 0.06f * x : 0f) : 0f), time, l.act(), 1f);
			}
			if (heavy && a < 0f) {
				// the charge: rings of spin closing on the finger, and the rectangle drawing itself
				int rings = charging ? 5 : 3;
				float pace = charging ? age * 0.11f : x * 1.6f;
				for (int k = 0; k < rings; k++) {
					float y = (pace + k / (float) rings) % 1f;
					float big = charging ? 1f + 1.4f * x : 1f;
					ring(vc, m, tip.add(dir.scale(0.12 * y)), dir, ((first ? 0.16f : 0.3f) * (1f - y) + 0.03f) * big, 0.03f * big, l.act() >= 2 ? GOLD : CYAN, y * 0.9f);
				}
				if (l.act() >= 2) {
					Vec3[] f = plane(dir);
					float size = (first ? 0.16f : 0.3f) + (l.shot() == TuskLook.SHOT_SPIN ? 0.14f : 0f) + (charging ? 0.35f * x : 0f);
					goldenSpiral(vc, m, tip.add(dir.scale(0.15)), f[0], f[1], eye, size, charging ? Math.min(1f, x * 1.3f) : x, 0.95f);
				}
				if (charging) {
					float pulse = 0.75f + 0.25f * Mth.sin(time * 1.3f);
					glint(vc, m, tip, eye, (first ? 0.12f : 0.25f) * (0.5f + x) * pulse, time * 0.4f, GOLD, 0.9f);
					swirl(vc, m, tip, dir, eye, 4, (first ? 0.2f : 0.45f) * (0.4f + x), -time * 1.6f, GOLD, 0.6f + 0.4f * x);
				}
			}
		}
	}

	/** Nail Glide: the nails of his hands and feet spinning flat on the ground, sparks off the back. */
	private static void glide(VertexConsumer vc, Matrix4f m, Player p, TuskLook l, float partial, float time, Vec3 eye) {
		Vec3 at = p.getPosition(partial);
		float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
		Vec3 f = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), r = new Vec3(-f.z, 0, f.x), up = new Vec3(0, 1, 0);
		double[][] spots = Tusk.walks(p) ? new double[][] { { 0.28, 0.16 }, { -0.3, -0.16 } }
				: new double[][] { { 0.98, 0.42 }, { 0.98, -0.42 }, { -0.82, 0.16 }, { -0.82, -0.16 } };
		for (int i = 0; i < spots.length; i++) {
			Vec3 c = at.add(f.scale(spots[i][0])).add(r.scale(spots[i][1])).add(0, 0.035, 0);
			float size = (i < 2 ? 0.19f : 0.15f) + l.act() * 0.012f;
			spinningNail(vc, m, c, up, eye, size, time + i, l.act(), 0.95f);
			swirl(vc, m, c, up, eye, 3, size * 2.1f, -time * 1.1f + i, l.act() >= 2 && i % 2 == 0 ? GOLD : CYAN, 0.75f);
			for (int k = 0; k < 3; k++) {
				float x = (time * 0.21f + k / 3f + i * 0.13f) % 1f, side = Mth.sin(k * 5.3f + i * 2f + Mth.floor(time * 0.21f + k / 3f + i * 0.13f) * 3.7f);
				Vec3 a = c.subtract(f.scale(0.1 + x * 0.9)).add(r.scale(side * 0.35 * x)).add(0, 0.28 * x * (1 - x) * 4 * (0.5 + 0.5 * side * side), 0);
				ribbon(vc, m, List.of(a, a.add(f.scale(0.22))), eye, 0.0f, 0.022f, k == 0 && l.act() >= 2 ? GOLD : PALE, WHITE, 0f, 1f - x);
			}
		}
	}

	/** The evolution scene: the golden spiral opens under him and strands of spin climb round him. */
	private static void evolving(VertexConsumer vc, Matrix4f m, Player p, TuskLook l, float partial, float time, Vec3 eye) {
		float age = Tusk.evolveAge(p, partial);
		if (age < 0f) {
			return;
		}
		if (l.act() == 1) {
			TuskAwakening.fx(vc, m, p, Tusk.awakenAge(p, partial), partial, eye);
			return;
		}
		float x = age / Tusk.evolveTicks(l.act()), a = Mth.clamp(x * 6f, 0f, 1f) * Mth.clamp((1f - x) * 4f, 0f, 1f);
		Vec3 at = p.getPosition(partial);
		float g = age * 0.09f;
		Vec3 u = new Vec3(Mth.cos(g), 0, Mth.sin(g)), w = new Vec3(-Mth.sin(g), 0, Mth.cos(g));
		goldenSpiral(vc, m, at.add(0, 0.04, 0), u, w, eye, 1.2f + 0.15f * l.act(), Math.min(1f, x * 2.2f), a);
		for (int k = 0; k < 2 + l.act(); k++) {
			List<Vec3> pts = new java.util.ArrayList<>();
			for (int i = 0; i <= 22; i++) {
				float y = i / 22f, h = -age * 0.3f + y * 5f + k * Mth.TWO_PI / (2 + l.act());
				double r = 1.15 + 0.25 * Math.sin(y * 4 + age * 0.1);
				pts.add(at.add(Math.cos(h) * r, 0.1 + y * 2.6 * Math.min(1f, x * 3f), Math.sin(h) * r));
			}
			ribbon(vc, m, pts, eye, 0.05f, 0.0f, k % 2 == 0 ? CYAN : GOLD, k % 2 == 0 ? BLUE : GOLD, a * 0.8f, 0f);
			ribbon(vc, m, pts, eye, 0.018f, 0.0f, WHITE, PALE, a, 0f);
		}
	}
}
