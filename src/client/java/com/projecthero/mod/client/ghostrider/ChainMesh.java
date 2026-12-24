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
		draw(pose, buffers, atlas, pts, time, flames, blue, eye, -1f, LightTexture.FULL_BRIGHT, null);
	}

	/** {@code ember}: 0..1 = it smoulders evenly along its length (worn), below 0 = dark at the hand and hot at the tip.
	 * {@code out} (worn, else null): which way is off his body at each point, for every other link to lie flat on him. */
	static void draw(PoseStack pose, MultiBufferSource buffers, TextureAtlas atlas, List<Vec3> pts, float time, float flames, boolean blue, Vec3 eye,
			float ember, int light, List<Vec3> out) {
		double total = 0;
		for (int i = 1; i < pts.size(); i++) {
			total += pts.get(i).distanceTo(pts.get(i - 1));
		}
		if (total < 0.06) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
		TextureAtlasSprite steel = atlas.getSprite(STEEL);
		TextureAtlasSprite[] fire = { GhostRiderRender.fire(0, blue), GhostRiderRender.fire(1, blue) };
		PoseStack.Pose last = pose.last();
		float far = 1f;
		org.joml.Vector3f scale = last.pose().getScale(new org.joml.Vector3f());
		if (eye == null && scale.x < 8f) { // (not his picture in the inventory)
			Vec3 p = pts.get(pts.size() / 2);
			far = Mth.clamp(last.pose().transformPosition(p.toVector3f()).length() / FAR, 1f, FAR_MOST);
		}
		int seg = 1;
		double done = 0;
		double segLen = pts.get(1).distanceTo(pts.get(0));
		double at = 0;
		for (int i = 0; at <= total; i++) {
			while (seg < pts.size() - 1 && done + segLen < at) {
				done += segLen;
				seg++;
				segLen = pts.get(seg).distanceTo(pts.get(seg - 1));
			}
			Vec3 a = pts.get(seg - 1), b = pts.get(seg);
			if (segLen < 1.0e-5) {
				at += STEP;
				continue;
			}
			double t = Mth.clamp((at - done) / segLen, 0.0, 1.0);
			Vec3 seg0 = b.subtract(a), m0 = bend(pts, seg - 1).scale(segLen), m1 = bend(pts, seg).scale(segLen);
			// (a smooth curve through the points: the links are shorter than the pieces between them)
			double t2 = t * t, t3 = t2 * t;
			Vec3 c = a.add(seg0.scale(3 * t2 - 2 * t3)).add(m0.scale(t3 - 2 * t2 + t)).add(m1.scale(t3 - t2));
			Vec3 dir = seg0.scale(6 * t - 6 * t2).add(m0.scale(3 * t2 - 4 * t + 1)).add(m1.scale(3 * t2 - 2 * t));
			dir = dir.lengthSqr() < 1.0e-10 ? seg0.normalize() : dir.normalize();
			float size = eye == null ? far : Mth.clamp((float) c.distanceTo(eye) / 1.8f, 0.45f, 1f);
			Vec3 up = out != null ? out.get(seg - 1).lerp(out.get(seg), t) : Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
			Vec3 side = dir.cross(up).normalize();
			up = side.cross(dir).normalize();
			boolean flat = (i & 1) == 0;
			float hot = ember < 0f ? (float) (at / total) : ember * (0.62f + 0.38f * Mth.sin(time * 0.11f + i * 0.52f));
			link(vc, last, steel, c, dir, flat ? side : up, flat ? up : side, hot, size, blue, light);
			if (flames > 0f && i % FLAME_EVERY == 1) {
				flame(vc, last, fire[(i / FLAME_EVERY) & 1], c, side, (0.06f + 0.06f * hot) * size * flames * (0.8f + 0.25f * Mth.sin(time * 0.9f + i * 1.7f)));
			}
			at += STEP * size;
		}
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
