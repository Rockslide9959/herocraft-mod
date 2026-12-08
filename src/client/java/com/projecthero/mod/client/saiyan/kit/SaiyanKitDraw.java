package com.projecthero.mod.client.saiyan.kit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The move kit's shapes. v0.18.2: every edge is soft. Light is drawn as gradients -- {@link #glow} (a disc that faces the viewer),
 * {@link #shell} (a bubble you only see at its rim), {@link #streak} (a tapered ribbon), {@link #flow} (a beam) and rings with a
 * crest -- blended for the colour ({@link #B}, so it holds against a bright sky) and added for the light ({@link #G}); neither
 * writes depth. {@link #S} is for solid things (the dragon, a bolt's core). The buffer is fetched fresh for every shape: fetching
 * another type ends the batch before.
 */
final class SaiyanKitDraw {
	static MultiBufferSource buffers;

	private SaiyanKitDraw() {
	}

	static VertexConsumer G() {
		return buffers.getBuffer(SpiritBombRenderType.GLOW);
	}

	static VertexConsumer B() {
		return buffers.getBuffer(SpiritBombRenderType.TINT);
	}

	static VertexConsumer S() {
		return buffers.getBuffer(RenderType.debugQuads());
	}

	static Vector3f f(Vec3 v) {
		return new Vector3f((float) v.x, (float) v.y, (float) v.z);
	}

	static float r(int rgb) {
		return ((rgb >> 16) & 255) / 255f;
	}

	static float g(int rgb) {
		return ((rgb >> 8) & 255) / 255f;
	}

	static float b(int rgb) {
		return (rgb & 255) / 255f;
	}

	private static void vert(VertexConsumer vc, Matrix4f m, Vector3f p, float r, float g, float b, float a) {
		vc.addVertex(m, p.x, p.y, p.z).setColor(r, g, b, Mth.clamp(a, 0f, 1f));
	}

	/** Colour {@code rgb}, {@code white} of the way to white. */
	private static float hot(float c, float white) {
		return c + (1f - c) * white;
	}

	/** A disc facing the viewer, shaded between {@code stops}: {radius share, how white, alpha}, from the centre out. */
	static void disc(PoseStack pose, Vec3 cam, VertexConsumer vc, Vec3 at, float rad, int rgb, float alpha, float[][] stops) {
		Vec3 view = cam.subtract(at);
		if (rad <= 0.001f || alpha <= 0.004f || view.lengthSqr() < 1.0e-6) {
			return;
		}
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		Matrix4f m = pose.last().pose();
		Vector3f n = f(view).normalize(), u = perp(n), v = new Vector3f(n).cross(u);
		int seg = 28;
		float r = r(rgb), g = g(rgb), b = b(rgb);
		for (int i = 0; i < seg; i++) {
			Vector3f d0 = around(u, v, Mth.TWO_PI * i / seg), d1 = around(u, v, Mth.TWO_PI * (i + 1) / seg);
			for (int k = 0; k + 1 < stops.length; k++) {
				float[] s = stops[k], e = stops[k + 1];
				float sr = hot(r, s[1]), sg = hot(g, s[1]), sb = hot(b, s[1]), er = hot(r, e[1]), eg = hot(g, e[1]), eb = hot(b, e[1]);
				vert(vc, m, new Vector3f(d0).mul(s[0] * rad), sr, sg, sb, s[2] * alpha);
				vert(vc, m, new Vector3f(d1).mul(s[0] * rad), sr, sg, sb, s[2] * alpha);
				vert(vc, m, new Vector3f(d1).mul(e[0] * rad), er, eg, eb, e[2] * alpha);
				vert(vc, m, new Vector3f(d0).mul(e[0] * rad), er, eg, eb, e[2] * alpha);
			}
		}
		pose.popPose();
	}

	private static Vector3f around(Vector3f u, Vector3f v, float a) {
		return new Vector3f(u).mul(Mth.cos(a)).add(new Vector3f(v).mul(Mth.sin(a)));
	}

	private static final float[][] BALL = { { 0, 1, 1 }, { 0.36f, 1, 1 }, { 0.5f, 0.55f, 0.95f }, { 0.68f, 0, 0.8f }, { 0.86f, 0, 0.42f }, { 1, 0, 0 } };
	private static final float[][] HALO = { { 0, 0, 0.5f }, { 0.3f, 0, 0.3f }, { 0.6f, 0, 0.1f }, { 1, 0, 0 } };
	private static final float[][] GLOW = { { 0, 1, 0.95f }, { 0.12f, 0.85f, 0.75f }, { 0.3f, 0.3f, 0.4f }, { 0.6f, 0, 0.13f }, { 1, 0, 0 } };

	/** A ball of Ki: a white heart, a coloured body, a soft halo. */
	static void orb(PoseStack pose, Vec3 cam, Vec3 at, float rad, int rgb, float alpha) {
		disc(pose, cam, G(), at, rad * 2.4f, rgb, 0.7f * alpha, HALO);
		disc(pose, cam, B(), at, rad * 1.15f, rgb, alpha, BALL);
	}

	/** The Destructo Disc: a thin saw of Ki lying square to {@code normal}, a white-hot middle and torn teeth whirling round the rim. */
	static void saw(PoseStack pose, Vec3 cam, Vec3 at, Vec3 normal, float rad, int rgb, float spin, float alpha) {
		if (rad <= 0.01f || alpha <= 0.004f) {
			return;
		}
		disc(pose, cam, G(), at, rad * 1.5f, rgb, 0.45f * alpha, HALO);
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		Matrix4f m = pose.last().pose();
		Vector3f n = f(normal).normalize(), u = perp(n), v = new Vector3f(n).cross(u);
		float[][] stops = { { 0, 1, 0.95f }, { 0.45f, 0.8f, 0.9f }, { 0.72f, 0.25f, 0.85f }, { 0.86f, 0.9f, 0.95f } };
		float r = r(rgb), g = g(rgb), b = b(rgb), thick = rad * 0.05f;
		int teeth = 14;
		VertexConsumer vc = B();
		for (int i = 0; i < teeth * 2; i++) {
			Vector3f d0 = around(u, v, spin + Mth.PI * i / teeth), d1 = around(u, v, spin + Mth.PI * (i + 1) / teeth);
			for (int k = 0; k + 1 < stops.length; k++) {
				float[] s = stops[k], e = stops[k + 1];
				vert(vc, m, new Vector3f(d0).mul(s[0] * rad), hot(r, s[1]), hot(g, s[1]), hot(b, s[1]), s[2] * alpha);
				vert(vc, m, new Vector3f(d1).mul(s[0] * rad), hot(r, s[1]), hot(g, s[1]), hot(b, s[1]), s[2] * alpha);
				vert(vc, m, new Vector3f(d1).mul(e[0] * rad), hot(r, e[1]), hot(g, e[1]), hot(b, e[1]), e[2] * alpha);
				vert(vc, m, new Vector3f(d0).mul(e[0] * rad), hot(r, e[1]), hot(g, e[1]), hot(b, e[1]), e[2] * alpha);
			}
			// the rim has a height, so it still shows edge-on
			for (int k = -1; k <= 1; k += 2) {
				Vector3f up = new Vector3f(n).mul(thick * k);
				vert(vc, m, new Vector3f(d0).mul(0.86f * rad), 1f, 1f, 1f, alpha);
				vert(vc, m, new Vector3f(d1).mul(0.86f * rad), 1f, 1f, 1f, alpha);
				vert(vc, m, new Vector3f(d1).mul(0.84f * rad).add(up), r, g, b, 0.5f * alpha);
				vert(vc, m, new Vector3f(d0).mul(0.84f * rad).add(up), r, g, b, 0.5f * alpha);
			}
			if (i % 2 == 0) { // a tooth, swept back
				Vector3f tip = around(u, v, spin + Mth.PI * (i - 0.7f) / teeth).mul(rad * 1.12f);
				vert(vc, m, new Vector3f(d0).mul(0.86f * rad), hot(r, 0.9f), hot(g, 0.9f), hot(b, 0.9f), alpha);
				vert(vc, m, new Vector3f(d1).mul(0.86f * rad), hot(r, 0.9f), hot(g, 0.9f), hot(b, 0.9f), alpha);
				vert(vc, m, tip, r, g, b, 0.35f * alpha);
				vert(vc, m, tip, r, g, b, 0.35f * alpha);
			}
		}
		pose.popPose();
	}

	/** A flash of light with no edge, pulled a little toward the viewer so a body can't cut it in half. */
	static void glow(PoseStack pose, Vec3 cam, Vec3 at, float rad, int rgb, float alpha) {
		Vec3 view = cam.subtract(at);
		double near = view.length();
		Vec3 q = near < 0.5 ? at : at.add(view.scale(Math.min(rad * 0.35, near * 0.3) / near));
		disc(pose, cam, B(), q, rad, rgb, 0.8f * alpha, GLOW);
		disc(pose, cam, G(), q, rad * 1.3f, rgb, 0.6f * alpha, HALO);
	}

	/** A light so big the ground would slice it: drawn close to the viewer at the size it has in the distance. Not through a wall. */
	static void glare(PoseStack pose, Vec3 cam, Vec3 at, float rad, int rgb, float alpha) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		Vec3 view = cam.subtract(at);
		double near = view.length();
		if (near > 2.0 && mc.player != null && mc.level.clip(new net.minecraft.world.level.ClipContext(cam, at, net.minecraft.world.level.ClipContext.Block.VISUAL,
				net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
			float k = (float) Math.max(0.12, 0.9 / near);
			glow(pose, cam, cam.subtract(view.scale(k)), rad * k, rgb, alpha);
		} else {
			glow(pose, cam, at, rad, rgb, alpha);
		}
	}

	/** A bubble of pressure: clear where you look through it, lit at the rim. Only the part above {@code floor} (an offset from its centre). */
	static void shell(PoseStack pose, Vec3 cam, VertexConsumer vc, Vec3 at, float rad, float floor, int rgb, float white, float alpha, float power) {
		if (rad <= 0.01f || alpha <= 0.004f) {
			return;
		}
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		Matrix4f m = pose.last().pose();
		Vector3f eye = f(cam.subtract(at));
		int seg = 48, rings = 20;
		float low = (float) Math.asin(Mth.clamp(floor / rad, -1f, 0.95f));
		float r = hot(r(rgb), white), g = hot(g(rgb), white), b = hot(b(rgb), white);
		for (int i = 0; i < rings; i++) {
			float t0 = Mth.lerp(i / (float) rings, low, Mth.HALF_PI), t1 = Mth.lerp((i + 1) / (float) rings, low, Mth.HALF_PI);
			for (int j = 0; j < seg; j++) {
				float p0 = Mth.TWO_PI * j / seg, p1 = Mth.TWO_PI * (j + 1) / seg;
				for (Vector3f q : new Vector3f[] { sp(t0, p0, rad), sp(t0, p1, rad), sp(t1, p1, rad), sp(t1, p0, rad) }) {
					Vector3f d = new Vector3f(eye).sub(q);
					float facing = Math.abs(d.dot(q)) / Math.max(1.0e-4f, d.length() * rad);
					vert(vc, m, q, r, g, b, alpha * (0.04f + (float) Math.pow(1f - Math.min(1f, facing), power)));
				}
			}
		}
		pose.popPose();
	}

	/** A ribbon of light facing the viewer, thin at {@code tail}, widest near {@code head}, its sides fading out. */
	static void streak(PoseStack pose, Vec3 cam, Vec3 tail, Vec3 head, float w, int rgb, float white, float alpha) {
		Vec3 axis = head.subtract(tail);
		Vec3 side = axis.cross(cam.subtract(head));
		if (alpha <= 0.004f || side.lengthSqr() < 1.0e-8) {
			return;
		}
		Vector3f s = f(side.normalize().scale(w));
		VertexConsumer vc = B();
		pose.pushPose();
		pose.translate(tail.x - cam.x, tail.y - cam.y, tail.z - cam.z);
		Matrix4f m = pose.last().pose();
		Vector3f d = f(axis);
		Vector3f t0 = new Vector3f(), mid = new Vector3f(d).mul(0.78f);
		float r = hot(r(rgb), white), g = hot(g(rgb), white), b = hot(b(rgb), white);
		for (int k = -1; k <= 1; k += 2) {
			Vector3f edge = new Vector3f(s).mul(k).add(mid);
			vert(vc, m, t0, r, g, b, 0f);
			vert(vc, m, mid, r, g, b, alpha);
			vert(vc, m, edge, r, g, b, 0f);
			vert(vc, m, t0, r, g, b, 0f);
			vert(vc, m, mid, r, g, b, alpha);
			vert(vc, m, d, r, g, b, alpha * 0.4f);
			vert(vc, m, d, r, g, b, alpha * 0.4f);
			vert(vc, m, edge, r, g, b, 0f);
		}
		pose.popPose();
	}

	/**
	 * A round beam with soft sides, waves of thicker energy running down it and a domed front. {@code soft}: how quickly it fades
	 * toward its edge.
	 */
	static void flow(PoseStack pose, Vec3 cam, VertexConsumer vc, Vec3 from, Vec3 dirn, float len, float rad, float wave, float t, int rgb, float white, float alpha, float soft) {
		if (len < 0.05f || rad < 0.005f || alpha <= 0.004f) {
			return;
		}
		pose.pushPose();
		pose.translate(from.x - cam.x, from.y - cam.y, from.z - cam.z);
		Matrix4f m = pose.last().pose();
		Vector3f dir = f(dirn).normalize(), u = perp(dir), v = new Vector3f(dir).cross(u).normalize(), eye = f(cam.subtract(from));
		int sides = 18, cap = 5;
		int steps = Mth.clamp((int) (len / 0.6f), 4, 110);
		float r = hot(r(rgb), white), g = hot(g(rgb), white), b = hot(b(rgb), white);
		float nose = Math.min(len * 0.5f, rad * 1.3f);
		Vector3f[] last = null;
		float[] la = null;
		for (int i = 0; i <= steps + cap; i++) {
			float s, k = 1f;
			if (i <= steps) {
				s = (len - nose) * i / steps;
			} else {
				float c = (i - steps) / (float) cap;
				s = len - nose + nose * Mth.sin(c * Mth.HALF_PI);
				k = Mth.cos(c * Mth.HALF_PI);
			}
			float q = rad * k * (1f + wave * Mth.sin(s * 1.5f - t * 2.4f) + wave * 0.6f * Mth.sin(s * 3.7f - t * 3.9f));
			q *= 0.55f + 0.45f * Mth.clamp(s / (rad * 2.5f), 0f, 1f); // narrow at the hands
			Vector3f mid = new Vector3f(dir).mul(s);
			Vector3f d = new Vector3f(eye).sub(mid);
			d.sub(new Vector3f(dir).mul(d.dot(dir)));
			float dl = d.length();
			Vector3f[] ring = new Vector3f[sides + 1];
			float[] ra = new float[sides + 1];
			for (int j = 0; j <= sides; j++) {
				Vector3f o = around(u, v, Mth.TWO_PI * j / sides);
				// seen from inside or straight down the barrel there is no edge to fade
				float face = dl < q * 1.05f ? 0.5f : Math.abs(o.dot(d)) / dl;
				ra[j] = alpha * (float) Math.pow(Math.min(1f, face), soft);
				ring[j] = o.mul(q).add(mid);
			}
			if (last != null) {
				for (int j = 0; j < sides; j++) {
					vert(vc, m, last[j], r, g, b, la[j]);
					vert(vc, m, last[j + 1], r, g, b, la[j + 1]);
					vert(vc, m, ring[j + 1], r, g, b, ra[j + 1]);
					vert(vc, m, ring[j], r, g, b, ra[j]);
				}
			}
			last = ring;
			la = ra;
		}
		pose.popPose();
	}

	private static Vector3f sp(float lat, float lon, float rad) {
		return new Vector3f(Mth.cos(lat) * Mth.cos(lon) * rad, Mth.sin(lat) * rad, Mth.cos(lat) * Mth.sin(lon) * rad);
	}

	static void ring(PoseStack pose, Vec3 cam, VertexConsumer vc, Vec3 at, float rad, float width, float r, float g, float b, float a) {
		ringFacing(pose, cam, vc, at, new Vec3(0, 1, 0), rad, width, r, g, b, a);
	}

	/** A flat wave round {@code at}, its plane facing {@code normal}: a long soft slope inside, a bright crest, a short fall outside. */
	static void ringFacing(PoseStack pose, Vec3 cam, VertexConsumer vc, Vec3 at, Vec3 normal, float rad, float width, float r, float g, float b, float a) {
		if (rad <= 0.01f || a <= 0.001f) {
			return;
		}
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		Matrix4f m = pose.last().pose();
		Vector3f n = new Vector3f((float) normal.x, (float) normal.y, (float) normal.z).normalize();
		Vector3f u = new Vector3f(n).cross(Math.abs(n.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
		Vector3f v = new Vector3f(n).cross(u).normalize();
		int seg = 64;
		float in = Math.max(0f, rad - width * 2.2f), crest = Math.max(0f, rad - width * 0.3f), out = rad + width * 0.15f;
		for (int i = 0; i < seg; i++) {
			float t0 = Mth.TWO_PI * i / seg, t1 = Mth.TWO_PI * (i + 1) / seg;
			Vector3f o0 = new Vector3f(u).mul(Mth.cos(t0)).add(new Vector3f(v).mul(Mth.sin(t0)));
			Vector3f o1 = new Vector3f(u).mul(Mth.cos(t1)).add(new Vector3f(v).mul(Mth.sin(t1)));
			vert(vc, m, new Vector3f(o0).mul(in), r, g, b, 0f);
			vert(vc, m, new Vector3f(o1).mul(in), r, g, b, 0f);
			vert(vc, m, new Vector3f(o1).mul(crest), r, g, b, a);
			vert(vc, m, new Vector3f(o0).mul(crest), r, g, b, a);
			vert(vc, m, new Vector3f(o0).mul(crest), r, g, b, a);
			vert(vc, m, new Vector3f(o1).mul(crest), r, g, b, a);
			vert(vc, m, new Vector3f(o1).mul(out), r, g, b, 0f);
			vert(vc, m, new Vector3f(o0).mul(out), r, g, b, 0f);
		}
		pose.popPose();
	}

	/** A tube from {@code a0} to {@code a1}. */
	static void line(PoseStack pose, Vec3 cam, VertexConsumer vc, Vec3 a0, Vec3 a1, float rad, int sides, float r, float g, float b, float a) {
		Vec3 d = a1.subtract(a0);
		float len = (float) d.length();
		if (len < 0.01f || a <= 0.001f) {
			return;
		}
		pose.pushPose();
		pose.translate(a0.x - cam.x, a0.y - cam.y, a0.z - cam.z);
		Vector3f dir = new Vector3f((float) d.x, (float) d.y, (float) d.z).normalize();
		Vector3f aa = perp(dir);
		Vector3f bb = new Vector3f(dir).cross(aa).normalize();
		tube(vc, pose.last().pose(), dir, aa, bb, len, rad, sides, r, g, b, a);
		pose.popPose();
	}

	static Vector3f perp(Vector3f dir) {
		return new Vector3f(dir).cross(Math.abs(dir.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
	}

	static void tube(VertexConsumer vc, Matrix4f m, Vector3f dir, Vector3f a, Vector3f b, float len, float r, int sides, float cr, float cg, float cb,
			float ca) {
		for (int i = 0; i < sides; i++) {
			float t0 = i * Mth.TWO_PI / sides, t1 = (i + 1) * Mth.TWO_PI / sides;
			Vector3f p0 = new Vector3f(a).mul(Mth.cos(t0) * r).add(new Vector3f(b).mul(Mth.sin(t0) * r));
			Vector3f p1 = new Vector3f(a).mul(Mth.cos(t1) * r).add(new Vector3f(b).mul(Mth.sin(t1) * r));
			Vector3f e = new Vector3f(dir).mul(len);
			quad(vc, m, p0, p1, new Vector3f(p1).add(e), new Vector3f(p0).add(e), cr, cg, cb, ca);
		}
	}

	static void helix(VertexConsumer vc, Matrix4f m, Vector3f dir, Vector3f a, Vector3f b, float len, float r, float phase, float w, float cr, float cg,
			float cb, float ca) {
		int steps = Math.max(4, (int) (len * 5));
		for (int i = 0; i < steps; i++) {
			float s0 = i / (float) steps * len, s1 = (i + 1) / (float) steps * len;
			float t0 = phase + s0 * 1.3f, t1 = phase + s1 * 1.3f;
			Vector3f p0 = new Vector3f(a).mul(Mth.cos(t0) * r).add(new Vector3f(b).mul(Mth.sin(t0) * r)).add(new Vector3f(dir).mul(s0));
			Vector3f p1 = new Vector3f(a).mul(Mth.cos(t1) * r).add(new Vector3f(b).mul(Mth.sin(t1) * r)).add(new Vector3f(dir).mul(s1));
			Vector3f o0 = new Vector3f(a).mul(Mth.cos(t0)).add(new Vector3f(b).mul(Mth.sin(t0))).mul(w);
			Vector3f o1 = new Vector3f(a).mul(Mth.cos(t1)).add(new Vector3f(b).mul(Mth.sin(t1))).mul(w);
			quad(vc, m, new Vector3f(p0).sub(o0), new Vector3f(p1).sub(o1), new Vector3f(p1).add(o1), new Vector3f(p0).add(o0), cr, cg, cb, ca);
		}
	}

	static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b, float a) {
		Vector3f[] c = new Vector3f[8];
		for (int i = 0; i < 8; i++) {
			c[i] = new Vector3f((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1);
		}
		int[][] faces = { { 0, 4, 6, 2 }, { 1, 3, 7, 5 }, { 0, 1, 5, 4 }, { 2, 6, 7, 3 }, { 0, 2, 3, 1 }, { 4, 5, 7, 6 } };
		for (int[] f : faces) {
			quad(vc, m, c[f[0]], c[f[1]], c[f[2]], c[f[3]], r, g, b, a);
		}
	}

	/** One winding: every type used here is double-sided. */
	static void quad(VertexConsumer vc, Matrix4f m, Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float r, float g, float b, float a) {
		vc.addVertex(m, p0.x, p0.y, p0.z).setColor(r, g, b, a);
		vc.addVertex(m, p1.x, p1.y, p1.z).setColor(r, g, b, a);
		vc.addVertex(m, p2.x, p2.y, p2.z).setColor(r, g, b, a);
		vc.addVertex(m, p3.x, p3.y, p3.z).setColor(r, g, b, a);
	}
}
