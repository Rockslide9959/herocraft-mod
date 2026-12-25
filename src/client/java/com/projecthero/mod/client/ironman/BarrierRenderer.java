package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.client.shield.ForceBubbleRenderer;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.entity.BarrierEntity;
import com.projecthero.mod.shield.ForceBubble;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Mk XI Sentinel's wheel barriers in the Aegis Dome's light: honeycomb panels for the wall, a spinning disc, a barred cage,
 * a bubble on a friend with a thin line back to its owner. Damage shows as on the dome (blue to amber to red, panels going out) with a
 * thin bar of what is left; a broken one flies apart in panels.
 */
public class BarrierRenderer extends EntityRenderer<BarrierEntity> {
	private static final float FADE_TICKS = 6f;
	private static final double HEX = 0.5;

	public BarrierRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		this.shadowRadius = 0f;
	}

	private static int tint(float health) {
		int blue = IronManArmoury.SHIELD_STYLE.rgb();
		return health > 0.66f ? blue : health > 0.33f ? SentryAgeDraw.mix(0xFFB040, blue, (health - 0.33f) * 3f) : SentryAgeDraw.mix(0xFF4030, 0xFFB040, health * 3f);
	}

	@Override
	public void render(BarrierEntity b, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		float age = b.tickCount + partialTick;
		float in = Mth.clamp(age / FADE_TICKS, 0f, 1f), out = Mth.clamp((b.life() - age) / FADE_TICKS, 0f, 1f);
		Vec3 at = b.getPosition(partialTick), cam = entityRenderDispatcher.camera.getPosition().subtract(at);
		switch (b.kind()) {
			case BarrierEntity.WALL -> wall(b, pose, buffers, cam, age, in, out);
			case BarrierEntity.DISC -> disc(b, pose, buffers, cam, age, partialTick);
			case BarrierEntity.CAGE -> cage(b, pose, buffers, cam, age, in, out);
			case BarrierEntity.LINK -> link(b, pose, buffers, at, cam, age, Math.min(in, out), partialTick);
			default -> shards(b, pose, buffers, age);
		}
	}

	private static Vec3[] hex(Vec3 c, Vec3 u, Vec3 v, double r) {
		Vec3[] p = new Vec3[6];
		for (int i = 0; i < 6; i++) {
			double a = Math.PI / 6 + i * Math.PI / 3;
			p[i] = c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
		}
		return p;
	}

	private static void fill(VertexConsumer vc, Matrix4f m, Vec3[] p, int rgb, float alpha) {
		SentryAgeDraw.quad(vc, m, p[0], p[1], p[2], p[3], rgb, alpha);
		SentryAgeDraw.quad(vc, m, p[3], p[4], p[5], p[0], rgb, alpha);
	}

	/** What is left of it: a thin bar, {@code half} wide each way from {@code c} along {@code u}. */
	private static void bar(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 u, double half, float health, int rgb, float alpha) {
		Vec3 up = new Vec3(0, 0.045, 0);
		Vec3 l = c.subtract(u.scale(half)), r = c.add(u.scale(half)), k = l.add(u.scale(half * 2 * health));
		SentryAgeDraw.quad(vc, m, l.subtract(up), r.subtract(up), r.add(up), l.add(up), 0x0A1A26, alpha * 0.6f);
		SentryAgeDraw.quad(vc, m, l.subtract(up), k.subtract(up), k.add(up), l.add(up), SentryAgeDraw.mix(rgb, 0xFFFFFF, 0.35f), alpha);
	}

	// ---- the wall

	private void wall(BarrierEntity b, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, float in, float out) {
		Vec3 f = Vec3.directionFromRotation(0f, b.getYRot()), u = new Vec3(-f.z, 0, f.x), up = new Vec3(0, 1, 0);
		float health = b.health(), alpha = out;
		int rgb = tint(health);
		double w = b.width() * 0.5, top = b.height() * (1 - (1 - in) * (1 - in)); // it rises out of the ground
		Matrix4f m = pose.last().pose();
		double dx = HEX * Math.sqrt(3), dy = HEX * 1.5;
		int cols = (int) Math.ceil(w * 2 / dx) + 1, rows = (int) Math.ceil(b.height() / dy) + 1;
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		SentryAgeDraw.quad(q, m, u.scale(-w), u.scale(w), u.scale(w).add(0, top, 0), u.scale(-w).add(0, top, 0), rgb, 0.13f * alpha);
		int n = 0;
		for (int j = 0; j < rows; j++) {
			for (int i = 0; i < cols; i++, n++) {
				Vec3 c = cell(i, j, cols, dx, dy, u, up);
				if (!inside(c, u, w, top) || dead(b, n, health, age)) {
					continue;
				}
				float wave = 0.5f + 0.5f * Mth.sin(age * 0.16f - (float) (c.y * 1.3) + SentryAgeDraw.rnd(b.getId(), n) * 2.5f);
				fill(q, m, hex(c, u, up, HEX * 0.9), rgb, (0.10f + 0.13f * wave) * alpha);
			}
		}
		bar(q, m, new Vec3(0, top + 0.18, 0), u, w * 0.6, health, rgb, alpha);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		n = 0;
		for (int j = 0; j < rows; j++) {
			for (int i = 0; i < cols; i++, n++) {
				Vec3 c = cell(i, j, cols, dx, dy, u, up);
				if (!inside(c, u, w, top) || dead(b, n, health, age)) {
					continue;
				}
				Vec3[] p = hex(c, u, up, HEX * 0.96);
				for (int e = 0; e < 3; e++) {
					BeamDraw.segment(g, last, p[e], p[e + 1], cam, 0.014f, 0.014f, rgb, 0.55f * alpha, 0.55f * alpha);
				}
			}
		}
		Vec3 bl = u.scale(-w), br = u.scale(w), tl = bl.add(0, top, 0), tr = br.add(0, top, 0);
		Vec3[][] frame = { { bl, br }, { br, tr }, { tr, tl }, { tl, bl } };
		for (Vec3[] e : frame) {
			BeamDraw.segment(g, last, e[0], e[1], cam, 0.09f, 0.09f, rgb, 0.35f * alpha, 0.35f * alpha);
			BeamDraw.segment(g, last, e[0], e[1], cam, 0.03f, 0.03f, 0xFFFFFF, 0.8f * alpha, 0.8f * alpha);
		}
	}

	private static Vec3 cell(int i, int j, int cols, double dx, double dy, Vec3 u, Vec3 up) {
		return u.scale((i - (cols - 1) / 2.0 + (j % 2 == 0 ? 0 : 0.5)) * dx).add(up.scale(0.35 + j * dy));
	}

	private static boolean inside(Vec3 c, Vec3 u, double w, double top) {
		return Math.abs(c.dot(u)) <= w - HEX * 0.45 && c.y <= top - HEX * 0.4;
	}

	/** Panels go out as it wears down (the last ones flicker). */
	private static boolean dead(BarrierEntity b, int n, float health, float age) {
		float r = SentryAgeDraw.rnd(b.getId() + 7, n);
		return r > health + 0.25f || health < 0.33f && r > health && Mth.sin(age * 0.9f + n) > 0.3f;
	}

	// ---- the disc

	private void disc(BarrierEntity b, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, float pt) {
		Vec3 v = new Vec3(b.getX() - b.xo, b.getY() - b.yo, b.getZ() - b.zo);
		Vec3 f = v.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0f, b.getYRot()) : v.normalize();
		Vec3 side = f.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 n = side.cross(f).add(side.scale(0.35)).normalize(); // it flies flat, tipped a little
		Vec3 a = n.cross(f).normalize(), c = a.cross(n);
		int rgb = IronManArmoury.SHIELD_STYLE.rgb();
		double r = b.width();
		Matrix4f m = pose.last().pose();
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		SentryAgeDraw.ring(q, m, Vec3.ZERO, a, c, 0, r, 18, age * 0.9, rgb, 0.55f, rgb, 0.35f);
		SentryAgeDraw.ring(q, m, n.scale(0.03), a, c, r * 0.86, r, 18, 0, 0xE8FAFF, 0.95f, 0xE8FAFF, 0.95f);
		SentryAgeDraw.ring(q, m, n.scale(0.03), a, c, r * 0.30, r * 0.38, 12, 0, 0xE8FAFF, 0.9f, 0xE8FAFF, 0.9f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		for (int i = 0; i < 3; i++) { // spokes, so the spin reads
			double t = age * 0.9 + i * Math.PI * 2 / 3;
			Vec3 d = a.scale(Math.cos(t)).add(c.scale(Math.sin(t)));
			BeamDraw.segment(g, last, d.scale(r * 0.38), d.scale(r * 0.88), cam, 0.03f, 0.03f, 0xFFFFFF, 0.9f, 0.9f);
		}
		SentryAgeDraw.ring(g, m, Vec3.ZERO, a, c, r, r * 1.35, 18, 0, rgb, 0.5f, rgb, 0f);
		Vec3 tail = f.scale(-Math.min(3.2, v.length() * 2.2));
		BeamDraw.segment(g, last, a.scale(r * 0.8), a.scale(r * 0.5).add(tail), cam, 0.10f, 0.01f, rgb, 0.5f, 0f);
		BeamDraw.segment(g, last, a.scale(-r * 0.8), a.scale(-r * 0.5).add(tail), cam, 0.10f, 0.01f, rgb, 0.5f, 0f);
		BeamDraw.segment(g, last, Vec3.ZERO, tail.scale(0.8), cam, 0.22f, 0.02f, rgb, 0.3f, 0f);
	}

	// ---- the cage

	private void cage(BarrierEntity b, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, float in, float out) {
		float health = b.health(), alpha = out;
		int rgb = tint(health);
		double r = b.width() * (1 + (1 - in) * 1.2), h = b.height(); // it closes in on its prisoner
		Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
		int bars = 10;
		Matrix4f m = pose.last().pose();
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		for (int i = 0; i < bars; i++) {
			double a0 = age * 0.012 + i * Math.PI * 2 / bars, a1 = a0 + Math.PI * 2 / bars;
			Vec3 p = new Vec3(Math.cos(a0) * r, 0, Math.sin(a0) * r), k = new Vec3(Math.cos(a1) * r, 0, Math.sin(a1) * r);
			if (!dead(b, i, health, age)) {
				SentryAgeDraw.quad(q, m, p, k, k.add(0, h, 0), p.add(0, h, 0), rgb, 0.12f * alpha);
			}
		}
		Vec3 right = cam.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? x : right.normalize();
		bar(q, m, new Vec3(0, h + 0.75, 0), right, 0.7, health, rgb, alpha);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		for (int i = 0; i < bars; i++) {
			double a = age * 0.012 + i * Math.PI * 2 / bars;
			Vec3 p = new Vec3(Math.cos(a) * r, 0, Math.sin(a) * r), t = p.add(0, h, 0), peak = new Vec3(0, h + 0.5, 0);
			BeamDraw.segment(g, last, p, t, cam, 0.09f, 0.09f, rgb, 0.4f * alpha, 0.4f * alpha);
			BeamDraw.segment(g, last, p, t, cam, 0.028f, 0.028f, 0xFFFFFF, 0.85f * alpha, 0.85f * alpha);
			BeamDraw.segment(g, last, t, peak, cam, 0.05f, 0.05f, rgb, 0.7f * alpha, 0.9f * alpha);
		}
		for (int j = 0; j < 3; j++) {
			double y = h * (0.02 + j * 0.49);
			SentryAgeDraw.ring(g, m, new Vec3(0, y, 0), x, z, r - 0.06, r + 0.06, 24, 0, 0xFFFFFF, 0.75f * alpha, rgb, 0.4f * alpha);
		}
		double scan = h * (0.5 + 0.5 * Math.sin(age * 0.2));
		SentryAgeDraw.ring(g, m, new Vec3(0, scan, 0), x, z, r * 0.8, r, 24, 0, rgb, 0f, rgb, 0.45f * alpha);
	}

	// ---- the link

	private void link(BarrierEntity b, PoseStack pose, MultiBufferSource buffers, Vec3 at, Vec3 cam, float age, float alpha, float pt) {
		Entity owner = b.level().getEntity(b.ownerEntityId()), target = b.level().getEntity(b.targetEntityId());
		Vec3 c = at;
		if (target != null) {
			c = target.getPosition(pt).add(0, target.getBbHeight() * 0.5, 0); // glued to whoever wears it
		}
		Vec3 world = at.add(cam);
		ForceBubble.Style base = IronManArmoury.SHIELD_STYLE;
		ForceBubble.Style style = new ForceBubble.Style(base.rgb(), base.hotRgb(), base.accentRgb(), base.dust(), base.dustBig(), b.width());
		boolean mine = target == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		pose.pushPose();
		pose.translate(cam.x, cam.y, cam.z);
		ForceBubbleRenderer.draw(pose, buffers, world, c, style, age, alpha, mine || world.distanceTo(c) < b.width(), b.health());
		pose.popPose();
		Vec3 o = c.subtract(at);
		int rgb = tint(b.health());
		if (!mine) {
			Vec3 right = world.subtract(c).cross(new Vec3(0, 1, 0));
			right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
			bar(buffers.getBuffer(RenderType.debugQuads()), pose.last().pose(), o.add(0, b.width() + 0.3, 0), right, 0.6, b.health(), rgb, alpha);
		}
		if (owner != null && owner != target) {
			Vec3 from = owner.getPosition(pt).add(0, owner.getBbHeight() * 0.62, 0).subtract(at);
			VertexConsumer g = buffers.getBuffer(RenderType.lightning());
			PoseStack.Pose last = pose.last();
			Vec3 d = o.subtract(from);
			BeamDraw.segment(g, last, from, o, cam, 0.018f, 0.018f, rgb, 0.45f * alpha, 0.45f * alpha);
			for (int i = 0; i < 4; i++) { // beads of light running out to them
				double k = (age * 0.03 + i * 0.25) % 1.0;
				Vec3 p = from.add(d.scale(k)), e = from.add(d.scale(Math.min(1.0, k + 0.05)));
				BeamDraw.segment(g, last, p, e, cam, 0.05f, 0.05f, 0xE8FAFF, 0.8f * alpha, 0f);
			}
		}
	}

	// ---- the pieces

	private void shards(BarrierEntity b, PoseStack pose, MultiBufferSource buffers, float age) {
		float k = age / BarrierEntity.SHARD_TICKS;
		if (k >= 1f) {
			return;
		}
		int seed = b.getId(), n = 60;
		Matrix4f m = pose.last().pose();
		Vec3 f = Vec3.directionFromRotation(0f, b.getYRot()), u = new Vec3(-f.z, 0, f.x);
		double fly = 1 - (1 - k) * (1 - k);
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		Vec3[][] all = new Vec3[n][];
		for (int i = 0; i < n; i++) {
			float r0 = SentryAgeDraw.rnd(seed, i * 5), r1 = SentryAgeDraw.rnd(seed, i * 5 + 1), r2 = SentryAgeDraw.rnd(seed, i * 5 + 2), r3 = SentryAgeDraw.rnd(seed, i * 5 + 3);
			Vec3 from, go;
			if (b.flat()) {
				from = u.scale((r0 - 0.5) * b.width()).add(0, r1 * b.height(), 0);
				go = f.scale((r2 - 0.5) * 3.2).add(u.scale((r0 - 0.5) * 1.6)).add(0, 0.3 + r3, 0);
			} else {
				double a = r0 * Math.PI * 2, y = b.height() > 0 ? 0 : r1 * 2 - 1, s = Math.sqrt(Math.max(0, 1 - y * y));
				go = new Vec3(Math.cos(a) * s, y, Math.sin(a) * s);
				from = go.scale(b.width()).add(0, b.height() * r1, 0);
				go = go.scale(1.2 + r2 * 1.4);
			}
			Vec3 c = from.add(go.scale(fly)).add(0, -1.6 * k * k, 0);
			double t = r3 * 6.28 + age * (0.15 + r2 * 0.3), t2 = r1 * 6.28 + age * 0.2;
			Vec3 n0 = new Vec3(Math.cos(t) * Math.cos(t2), Math.sin(t2), Math.sin(t) * Math.cos(t2));
			Vec3 a0 = n0.cross(Math.abs(n0.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
			all[i] = hex(c, a0, n0.cross(a0), (0.16 + r2 * 0.22) * Math.max(1, b.width() * (b.flat() ? 0.14 : 0.25)) * (1 - k * 0.5));
			fill(q, m, all[i], i % 4 == 0 ? 0xE8FAFF : tint(0.2f + 0.8f * r0), 0.6f * (1 - k));
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		for (Vec3[] p : all) {
			fill(g, m, p, 0x5FD8FF, 0.35f * (1 - k) * (1 - k));
		}
	}

	@Override
	public ResourceLocation getTextureLocation(BarrierEntity b) {
		return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
	}
}
