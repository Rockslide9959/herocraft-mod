package com.projecthero.mod.client.ghostrider;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;

/**
 * v0.18.11: a chain of real links along any curve. Each link is a ring of four square bars, turned a quarter against the one before it,
 * dark steel at the hand and glowing hotter toward the tip, with small flames standing off it.
 */
final class ChainMesh {
	private static final ResourceLocation STEEL = ResourceLocation.withDefaultNamespace("block/netherite_block");
	private static final float LENGTH = 0.108f, WIDTH = 0.068f, BAR = 0.02f, STEP = 0.076f;
	/** Every so many links one burns. */
	private static final int FLAME_EVERY = 6;
	/** Past this many blocks the links grow with the distance (and get fewer): thinner than a pixel they would only flicker. */
	private static final float FAR = 14f, FAR_MOST = 2.5f;

	private ChainMesh() {
	}

	/** Draws the chain through {@code pts} (relative to the pose's origin). {@code flames} = how much of it burns, 0..1.
	 * {@code eye} (first person only, else null): links close to it are drawn finer, or the ones at his own fist fill the screen. */
	static void draw(PoseStack pose, MultiBufferSource buffers, TextureAtlas atlas, List<Vec3> pts, float time, float flames, boolean blue, Vec3 eye) {
		draw(pose, buffers, atlas, pts, time, flames, blue, eye, -1f, LightTexture.FULL_BRIGHT, null, false);
	}

	/** {@code ember}: 0..1 = it smoulders evenly along its length (worn), below 0 = dark at the hand and hot at the tip.
	 * {@code out} (worn, else null): which way is off his body at each point, for every other link to lie flat on him.
	 * {@code changing}: it is being forged or is burning away, and its end is white hot. */
	static void draw(PoseStack pose, MultiBufferSource buffers, TextureAtlas atlas, List<Vec3> pts, float time, float flames, boolean blue, Vec3 eye,
			float ember, int light, List<Vec3> out, boolean changing) {
		double[] far = new double[pts.size()]; // how far along the chain each point is
		for (int i = 1; i < far.length; i++) {
			far[i] = far[i - 1] + pts.get(i).distanceTo(pts.get(i - 1));
		}
		double total = far[far.length - 1];
		if (total < 0.06) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
		TextureAtlasSprite steel = atlas.getSprite(STEEL);
		TextureAtlasSprite[] fire = { GhostRiderRender.fire(0, blue), GhostRiderRender.fire(1, blue) };
		PoseStack.Pose last = pose.last();
		float grown = 1f;
		org.joml.Vector3f scale = last.pose().getScale(new org.joml.Vector3f());
		if (eye == null && scale.x < 8f) { // (not his picture in the inventory)
			Vec3 p = pts.get(pts.size() / 2);
			grown = Mth.clamp(last.pose().transformPosition(p.toVector3f()).length() / FAR, 1f, FAR_MOST);
		}
		double at = 0;
		for (int i = 0; at <= total; i++) {
			Vec3 c = along(pts, far, at);
			float size = eye == null ? grown : Mth.clamp((float) c.distanceTo(eye) / 1.8f, 0.45f, 1f);
			// both its ends lie on the line, so that it takes a bend with its neighbours instead of standing off it
			double half = (LENGTH - BAR) / 2 * size;
			Vec3 from = along(pts, far, Math.max(0, at - half)), to = along(pts, far, Math.min(total, at + half)), dir = to.subtract(from);
			if (dir.lengthSqr() < 1.0e-8) {
				at += STEP * size;
				continue;
			}
			dir = dir.normalize();
			c = c.lerp(from.lerp(to, 0.5), at < half || at > total - half ? 0 : 0.65);
			int seg = piece(far, at);
			Vec3 up = out != null ? out.get(seg - 1).lerp(out.get(seg), Mth.clamp((at - far[seg - 1]) / Math.max(1.0e-6, far[seg] - far[seg - 1]), 0.0, 1.0))
					: Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
			Vec3 side = dir.cross(up).normalize();
			up = side.cross(dir).normalize();
			boolean flat = (i & 1) == 0;
			float hot = ember < 0f ? (float) (at / total) : ember * (0.62f + 0.38f * Mth.sin(time * 0.11f + i * 0.52f));
			float end = changing ? Mth.clamp(1f - (float) (total - at) / 0.45f, 0f, 1f) : 0f;
			hot = Math.max(hot, end);
			link(vc, last, steel, c, dir, flat ? side : up, flat ? up : side, hot, size, blue, light);
			if (flames > 0f && i % FLAME_EVERY == 1) {
				flame(vc, last, fire[(i / FLAME_EVERY) & 1], c, side, (0.06f + 0.06f * hot) * size * flames * (0.8f + 0.25f * Mth.sin(time * 0.9f + i * 1.7f)));
			}
			at += STEP * size;
			if (changing && at > total) {
				flame(vc, last, fire[0], c, side, 0.17f * size * (0.85f + 0.2f * Mth.sin(time * 1.3f)));
			}
		}
	}

	/** The first {@code share} of a line. */
	static List<Vec3> cut(List<Vec3> pts, double share) {
		if (share >= 1.0 || pts.size() < 2) {
			return pts;
		}
		double[] far = new double[pts.size()];
		for (int i = 1; i < far.length; i++) {
			far[i] = far[i - 1] + pts.get(i).distanceTo(pts.get(i - 1));
		}
		double left = far[far.length - 1] * Math.max(0.0, share);
		int n = piece(far, left);
		List<Vec3> cut = new java.util.ArrayList<>(pts.subList(0, n));
		cut.add(pts.get(n - 1).lerp(pts.get(n), Mth.clamp((left - far[n - 1]) / Math.max(1.0e-6, far[n] - far[n - 1]), 0.0, 1.0)));
		return cut;
	}

	/** The piece of the line ({@code i - 1} to {@code i}) that {@code at} falls in. */
	private static int piece(double[] far, double at) {
		int i = java.util.Arrays.binarySearch(far, at);
		return Mth.clamp(i < 0 ? -i - 1 : i, 1, far.length - 1);
	}

	/** A smooth curve through the points (the links are shorter than the pieces between them), {@code at} blocks along. */
	private static Vec3 along(List<Vec3> pts, double[] far, double at) {
		int i = piece(far, at);
		Vec3 a = pts.get(i - 1), b = pts.get(i);
		double len = far[i] - far[i - 1];
		if (len < 1.0e-5) {
			return b;
		}
		double t = Mth.clamp((at - far[i - 1]) / len, 0.0, 1.0), t2 = t * t, t3 = t2 * t;
		return a.add(b.subtract(a).scale(3 * t2 - 2 * t3)).add(bend(pts, i - 1).scale(len * (t3 - 2 * t2 + t))).add(bend(pts, i).scale(len * (t3 - t2)));
	}

	/** Which way the line runs through its {@code i}th point: halfway between the pieces that meet there. */
	private static Vec3 bend(List<Vec3> pts, int i) {
		Vec3 p = pts.get(i);
		Vec3 in = i > 0 ? p.subtract(pts.get(i - 1)).normalize() : Vec3.ZERO, on = i < pts.size() - 1 ? pts.get(i + 1).subtract(p).normalize() : Vec3.ZERO;
		return in.add(on).normalize();
	}

	private static void link(VertexConsumer vc, PoseStack.Pose last, TextureAtlasSprite sp, Vec3 c, Vec3 along, Vec3 wide, Vec3 thick, float hot, float size, boolean blue, int light) {
		float k = hot * hot;
		int r = (int) Mth.lerp(k, 235, blue ? 110 : 255), g = (int) Mth.lerp(k, 225, blue ? 225 : 150), b = (int) Mth.lerp(k, 225, blue ? 255 : 70);
		double half = LENGTH / 2 * size, h = BAR / 2 * size, l = half - h, w = WIDTH / 2 * size - h;
		bar(vc, last, sp, c.add(wide.scale(w)), along.scale(half), wide.scale(h), thick.scale(h), r, g, b, light);
		bar(vc, last, sp, c.add(wide.scale(-w)), along.scale(half), wide.scale(h), thick.scale(h), r, g, b, light);
		cross(vc, last, sp, c.add(along.scale(l)), wide.scale(w - h), along.scale(h), thick.scale(h), r, g, b, light);
		cross(vc, last, sp, c.add(along.scale(-l)), wide.scale(w - h), along.scale(h), thick.scale(h), r, g, b, light);
	}

	/** A box from its centre and three half-extents. */
	static void bar(VertexConsumer vc, PoseStack.Pose last, TextureAtlasSprite sp, Vec3 c, Vec3 x, Vec3 y, Vec3 z, int r, int g, int b) {
		bar(vc, last, sp, c, x, y, z, r, g, b, LightTexture.FULL_BRIGHT);
	}

	private static void bar(VertexConsumer vc, PoseStack.Pose last, TextureAtlasSprite sp, Vec3 c, Vec3 x, Vec3 y, Vec3 z, int r, int g, int b, int light) {
		face(vc, last, sp, c.add(x), y, z, x, r, g, b, light);
		face(vc, last, sp, c.subtract(x), y, z, x.reverse(), r, g, b, light);
		cross(vc, last, sp, c, x, y, z, r, g, b, light);
	}

	/** A bar without its two ends (they are inside the bars it joins). */
	private static void cross(VertexConsumer vc, PoseStack.Pose last, TextureAtlasSprite sp, Vec3 c, Vec3 x, Vec3 y, Vec3 z, int r, int g, int b, int light) {
		face(vc, last, sp, c.add(y), x, z, y, r, g, b, light);
		face(vc, last, sp, c.subtract(y), x, z, y.reverse(), r, g, b, light);
		face(vc, last, sp, c.add(z), x, y, z, r, g, b, light);
		face(vc, last, sp, c.subtract(z), x, y, z.reverse(), r, g, b, light);
	}

	private static void face(VertexConsumer vc, PoseStack.Pose last, TextureAtlasSprite sp, Vec3 c, Vec3 u, Vec3 v, Vec3 n, int r, int g, int b, int light) {
		Vec3 nn = n.normalize();
		float shade = (float) (0.62 + 0.38 * Math.max(0, nn.y) + 0.16 * Math.abs(nn.x) - 0.12 * Math.max(0, -nn.y)); // (drawn full bright: its own light and dark)
		r = Math.min(255, (int) (r * shade));
		g = Math.min(255, (int) (g * shade));
		b = Math.min(255, (int) (b * shade));
		float u0 = sp.getU(0.2f), u1 = sp.getU(0.6f), v0 = sp.getV(0.2f), v1 = sp.getV(0.6f);
		vertex(vc, last, c.subtract(u).subtract(v), u0, v0, nn, r, g, b, light);
		vertex(vc, last, c.add(u).subtract(v), u1, v0, nn, r, g, b, light);
		vertex(vc, last, c.add(u).add(v), u1, v1, nn, r, g, b, light);
		vertex(vc, last, c.subtract(u).add(v), u0, v1, nn, r, g, b, light);
	}

	private static void flame(VertexConsumer vc, PoseStack.Pose last, TextureAtlasSprite sp, Vec3 c, Vec3 side, float size) {
		Vec3 w = side.scale(size * 0.6), d = new Vec3(-side.z, 0, side.x).scale(size * 0.6), up = new Vec3(0, 1, 0);
		for (Vec3 s : new Vec3[] { w, d }) {
			Vec3 lo = c.add(0, -0.25 * size, 0), hi = c.add(0, size * 1.5, 0);
			vertex(vc, last, lo.subtract(s), sp.getU0(), sp.getV1(), up, 255, 255, 255, LightTexture.FULL_BRIGHT);
			vertex(vc, last, lo.add(s), sp.getU1(), sp.getV1(), up, 255, 255, 255, LightTexture.FULL_BRIGHT);
			vertex(vc, last, hi.add(s), sp.getU1(), sp.getV0(), up, 255, 255, 255, LightTexture.FULL_BRIGHT);
			vertex(vc, last, hi.subtract(s), sp.getU0(), sp.getV0(), up, 255, 255, 255, LightTexture.FULL_BRIGHT);
		}
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose last, Vec3 p, float u, float v, Vec3 n, int r, int g, int b, int light) {
		Matrix4f m = last.pose();
		vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(last, (float) n.x, (float) n.y, (float) n.z);
	}
}
