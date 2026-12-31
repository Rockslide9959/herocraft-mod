package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.entity.ArsenalEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: what the Mk XVII to XX's weapons leave in the world ({@code EraFourWorld}). {@code cam}: the camera, seen from the entity. */
final class EraFourWorldRenderer {
	private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);

	private EraFourWorldRenderer() {
	}

	static void render(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, Vec3 cam, float age, float pt, int light) {
		switch (a.kind()) {
			case ArsenalEntity.BOLT -> bolt(a, pose, buffers, cam, age);
			case ArsenalEntity.CRESCENT -> crescent(a, pose, buffers, cam, age);
			case ArsenalEntity.SAW -> saw(a, pose, buffers, cam, age);
			case ArsenalEntity.ARC -> arc(a, pose, buffers, at, cam, age, pt);
			case ArsenalEntity.RAIL -> rail(a, pose, buffers, cam, age);
			case ArsenalEntity.POP -> pop(a, pose, buffers, cam, age);
			case ArsenalEntity.LEG -> leg(a, pose, buffers, cam, age);
			case ArsenalEntity.COLUMN -> column(a, pose, buffers, cam, age);
			case ArsenalEntity.HANDS -> hands(a, pose, buffers, at, cam, age, pt);
			case ArsenalEntity.STAR_LANCE -> starLance(a, pose, buffers, cam, age);
			case ArsenalEntity.CRUSH -> crush(a, pose, buffers, cam, age);
			case ArsenalEntity.SHOCK_RING -> shockRing(a, pose, buffers, cam, age);
			case ArsenalEntity.FALLING -> falling(a, pose, buffers, cam, age);
			case ArsenalEntity.PULSE -> pulse(a, pose, buffers, cam, age);
			case ArsenalEntity.ARROW -> arrow(a, pose, buffers, cam, age);
			case ArsenalEntity.BLOB -> blob(a, pose, buffers, age, light);
			case ArsenalEntity.LIVING_BLADE -> livingBlade(a, pose, buffers, cam, age, light);
			case ArsenalEntity.SPIKE -> spike(a, pose, buffers, cam, age, light);
			case ArsenalEntity.SMOTHER -> smother(a, pose, buffers, age, light);
			case ArsenalEntity.TENDRIL -> tendril(a, pose, buffers, at, cam, age, pt);
			case ArsenalEntity.RAIN -> rain(a, pose, buffers, cam, age, light);
			case ArsenalEntity.WAVES -> waves(a, pose, buffers, cam, age);
			case ArsenalEntity.AURA -> aura(a, pose, buffers, cam, age);
			default -> {
			}
		}
	}

	// ---- the wearers whose lights have another colour just now: owner's entity id, colour and the game tick it was last seen

	private static final java.util.Map<Integer, long[]> LIGHTS = new java.util.HashMap<>();

	/** The colour of {@code wearer}'s suit lights, or {@code plain}. */
	static int lights(Entity wearer, int plain) {
		long[] l = LIGHTS.get(wearer.getId());
		if (l == null) {
			return plain;
		}
		if (Math.abs(wearer.level().getGameTime() - l[1]) > 2) {
			LIGHTS.remove(wearer.getId());
			return plain;
		}
		return 0xFF000000 | (int) l[0];
	}

	private static void aura(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		LIGHTS.put(a.targetEntityId(), new long[] { a.count(), a.level().getGameTime() });
		var mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.player != null && mc.player.getId() == a.targetEntityId() && mc.options.getCameraType().isFirstPerson()) {
			return;
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		float fade = Mth.clamp(Math.min(age / 6f, (a.life() - age) / 10f), 0f, 1f);
		for (int i = 0; i < 9; i++) { // sparks that rise off the suit
			double t = (age * 0.035 + i * 0.111) % 1.0, turn = i * 2.4 + age * 0.04;
			Vec3 at = new Vec3(Math.cos(turn) * (0.55 + 0.15 * t), 0.2 + t * 2.0, Math.sin(turn) * (0.55 + 0.15 * t));
			BeamDraw.segment(g, last, at, at.add(0, 0.3, 0), cam, 0.03f, 0f, a.count(), (float) (1 - t) * fade, 0f);
		}
		SentryAgeDraw.ring(g, last.pose(), new Vec3(0, 0.05, 0), X, Z, 0.4, 1.1 + 0.1 * Math.sin(age * 0.4), 24, 0, a.count(), 0.4f * fade, a.count(), 0f);
	}

	// ---- the Godkiller's

	private static final net.minecraft.resources.ResourceLocation WHITE = com.projecthero.mod.ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final int FULL = net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
	private static final int[][] FACES = { { 0, 1, 3, 2 }, { 4, 5, 7, 6 }, { 0, 1, 5, 4 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 3, 7, 5 } };
	private static final float[] SHADE = { 0.72f, 0.72f, 0.5f, 1f, 0.84f, 0.84f };

	/** Glass that shines: it keeps its colour in front of a bright sky, and every side has its own shade. */
	private static VertexConsumer glass(MultiBufferSource buffers) {
		return buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
	}

	/** A box of that glass, in blocks: the middle and the half sizes along its three axes ({@code v} is up). */
	private static void hard(VertexConsumer g, PoseStack.Pose last, Vec3 c, Vec3 u, Vec3 v, Vec3 w, int rgb, float alpha) {
		Vec3[] p = new Vec3[8];
		for (int i = 0; i < 8; i++) {
			p[i] = c.add(u.scale((i & 1) * 2 - 1)).add(v.scale((i >> 1 & 1) * 2 - 1)).add(w.scale((i >> 2 & 1) * 2 - 1));
		}
		for (int i = 0; i < 6; i++) {
			float s = SHADE[i];
			int colour = (int) (alpha * 255) << 24 | (int) ((rgb >> 16 & 255) * s) << 16 | (int) ((rgb >> 8 & 255) * s) << 8 | (int) ((rgb & 255) * s);
			for (int k : FACES[i]) {
				g.addVertex(last, (float) p[k].x, (float) p[k].y, (float) p[k].z).setColor(colour).setUv(0.5f, 0.5f)
						.setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(last, 0, 1, 0);
			}
		}
	}

	private static void leg(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float fall = a.size(), t = Mth.clamp(age / fall, 0f, 1f), out = Mth.clamp((age - fall) / com.projecthero.mod.ironman.entity.EraFourWorld.LEG_STANDS, 0f, 1f);
		float alpha = 0.62f * Math.min(1f, t * 2f) * (1 - out * out);
		Vec3 f = a.along(), s = f.cross(Y), base = new Vec3(0, 20 * (1 - t * t), 0);
		VertexConsumer h = glass(buffers);
		PoseStack.Pose last = pose.last();
		int rgb = a.count(), dark = 0xB07A20;
		hard(h, last, base.add(f.scale(0.9)).add(0, 0.6, 0), s.scale(1.3), Y.scale(0.6), f.scale(2.4), rgb, alpha); // the foot
		hard(h, last, base.add(f.scale(2.9)).add(0, 0.35, 0), s.scale(1.15), Y.scale(0.35), f.scale(0.6), dark, alpha);
		hard(h, last, base.add(0, 3.7, 0), s.scale(1.1), Y.scale(2.5), f.scale(1.15), rgb, alpha); // the shin
		hard(h, last, base.add(f.scale(0.35)).add(0, 6.8, 0), s.scale(1.3), Y.scale(0.75), f.scale(1.45), dark, alpha); // the knee
		hard(h, last, base.add(f.scale(0.1)).add(0, 11.0, 0), s.scale(1.5), Y.scale(3.4), f.scale(1.5), rgb, alpha * 0.8f); // the thigh, off into the sky
		for (int i = 0; i < 3; i++) {
			hard(h, last, base.add(f.scale(1.2)).add(0, 2.4 + i * 1.4, 0), s.scale(0.5), Y.scale(0.2), f.scale(0.1), 0xFFFFFF, alpha);
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		if (t >= 1f) {
			double r = 6.0 * Math.min(1.0, (age - fall) / 5.0);
			SentryAgeDraw.ring(g, last.pose(), new Vec3(0, 0.08, 0), X, Z, r * 0.8, r, 40, 0, rgb, 0f, 0xFFFFFF, 1 - out);
		} else {
			SentryAgeDraw.ring(g, last.pose(), new Vec3(0, 0.08, 0), X, Z, 5.7, 6.0, 40, 0, rgb, 0.7f, rgb, 0.7f);
		}
	}

	private static void column(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float wait = a.life() - com.projecthero.mod.ironman.entity.EraFourWorld.COLUMN_BURNS, r = a.size();
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		Vec3 up = new Vec3(0, 60, 0), foot = new Vec3(0, 0.08, 0);
		if (age < wait) { // the mark: a closing ring, a cross and a thin guide line
			float k = age / wait, blink = 0.6f + 0.4f * Mth.sin(age * (0.5f + k));
			SentryAgeDraw.ring(g, last.pose(), foot, X, Z, r - 0.2, r, 44, 0, a.count(), 0.9f * blink, a.count(), 0.9f * blink);
			double in = r * (1 - k);
			SentryAgeDraw.ring(g, last.pose(), foot, X, Z, in, in + 0.25, 36, 0, 0xFFFFFF, 0.8f, 0xFFFFFF, 0.8f);
			for (int i = 0; i < 4; i++) {
				double t = age * 0.05 + i * Math.PI / 2;
				Vec3 d = new Vec3(Math.cos(t), 0, Math.sin(t));
				SentryAgeDraw.quad(g, last.pose(), foot.add(d.scale(r * 0.55)).add(d.z * 0.12, 0, -d.x * 0.12), foot.add(d.scale(r * 0.55)).add(-d.z * 0.12, 0, d.x * 0.12), foot.add(d.scale(r * 1.15)), foot.add(d.scale(r * 1.15)), a.count(), 0.9f);
			}
			BeamDraw.segment(g, last, foot, up, cam, 0.03f + 0.05f * k, 0.03f + 0.05f * k, a.count(), 0.7f * blink, 0.1f);
			return;
		}
		float t = (age - wait) / com.projecthero.mod.ironman.entity.EraFourWorld.COLUMN_BURNS, w = Math.min(1f, t * 8f) * (1 - Mth.clamp((t - 0.5f) * 2, 0, 1)), fade = 1 - t * t;
		double rr = r * 0.75 * w;
		for (int i = 0; i < 3; i++) {
			double q = rr * (1 - i * 0.3);
			for (int j = 0; j < 20; j++) {
				double b = j * Math.PI / 10, c = (j + 1) * Math.PI / 10;
				Vec3 m = new Vec3(Math.cos(b) * q, 0, Math.sin(b) * q), n = new Vec3(Math.cos(c) * q, 0, Math.sin(c) * q);
				SentryAgeDraw.quad(g, last.pose(), m, n, n.add(up), m.add(up), i == 2 ? 0xFFFFFF : a.count(), fade * (i == 2 ? 0.9f : 0.35f));
			}
		}
		double out = r * (0.6 + 0.9 * Math.sqrt(t));
		SentryAgeDraw.ring(g, last.pose(), foot, X, Z, out * 0.7, out, 44, 0, a.count(), 0f, 0xFFFFFF, fade);
		SentryAgeDraw.puff(g, last.pose(), new Vec3(0, 0.8, 0), cam, r * 1.5 * w, 0xFFFFFF, 0.8f * fade);
	}

	/** Each of them does what the wearer's hand on its side does: open beside him, a fist for a blow. */
	private static void hands(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, Vec3 cam, float age, float pt) {
		if (!(a.level().getEntity(a.targetEntityId()) instanceof net.minecraft.world.entity.LivingEntity o)) {
			return;
		}
		var mc = net.minecraft.client.Minecraft.getInstance();
		boolean own = mc.player == o && mc.options.getCameraType().isFirstPerson();
		float alpha = (own ? 0.5f : 0.72f) * Mth.clamp(Math.min(age / 6f, (a.life() - age) / 8f), 0f, 1f), swing = o.getAttackAnim(pt);
		Vec3 f = o.getViewVector(pt), s = across(f), up = s.cross(f), eye = o.getEyePosition(pt).subtract(at);
		VertexConsumer g = glass(buffers);
		PoseStack.Pose last = pose.last();
		boolean left = o.tickCount / 12 % 2 == 0;
		int rgb = a.count(), dark = 0xB07A20;
		for (int i = -1; i <= 1; i += 2) {
			double hit = swing > 0 && (i > 0) != left ? Math.sin(Math.sqrt(swing) * Math.PI) : 0, fist = Math.min(1, hit * 2.5), curl = 0.12 + 0.05 * Math.sin(age * 0.12 + i);
			Vec3 c = eye.add(f.scale(1.9 + 3.4 * hit)).add(s.scale(i * (1.75 - 1.1 * hit))).add(up.scale(-0.75 + 0.55 * hit + 0.06 * Math.sin(age * 0.15 + i)));
			hard(g, last, c, s.scale(0.46), up.scale(0.17), f.scale(0.46), rgb, alpha); // the palm
			hard(g, last, c.add(up.scale(0.19)).add(f.scale(-0.05)), s.scale(0.3), up.scale(0.05), f.scale(0.26), 0xFFF6D0, alpha); // the plate on its back
			hard(g, last, c.add(f.scale(-0.62)), s.scale(0.36), up.scale(0.24), f.scale(0.13), dark, alpha); // the wrist
			hard(g, last, c.add(f.scale(-0.92)), s.scale(0.5), up.scale(0.34), f.scale(0.17), rgb, alpha * 0.85f);
			for (int j = 0; j < 4; j++) { // the fingers bend twice, down and under
				double b1 = curl + 1.45 * fist, b2 = curl * 3 + 2.9 * fist, side = (j - 1.5) * 0.245, longer = j == 0 || j == 3 ? 0.85 : 1;
				Vec3 d1 = f.scale(Math.cos(b1)).subtract(up.scale(Math.sin(b1))).add(s.scale((j - 1.5) * 0.09 * (1 - fist))).normalize();
				Vec3 d2 = f.scale(Math.cos(b2)).subtract(up.scale(Math.sin(b2))).add(s.scale((j - 1.5) * 0.09 * (1 - fist))).normalize();
				Vec3 root = c.add(s.scale(side)).add(f.scale(0.48)).add(up.scale(0.04)), knuckle = root.add(d1.scale(0.42 * longer));
				hard(g, last, root.add(d1.scale(0.21 * longer)), s.scale(0.1), s.cross(d1).scale(0.11), d1.scale(0.2 * longer), rgb, alpha);
				hard(g, last, knuckle, s.scale(0.085), s.cross(d1).scale(0.09), d1.scale(0.05), dark, alpha);
				hard(g, last, knuckle.add(d2.scale(0.19 * longer)), s.scale(0.09), s.cross(d2).scale(0.1), d2.scale(0.16 * longer), rgb, alpha);
			}
			Vec3 in = s.scale(-i), d = f.scale(0.75).add(in.scale(0.6 - 0.9 * fist)).subtract(up.scale(0.25 + 0.4 * fist)).normalize(), n = d.cross(up).normalize();
			hard(g, last, c.add(in.scale(0.52)).add(d.scale(0.24)), n.scale(0.11), n.cross(d).scale(0.12), d.scale(0.3), rgb, alpha); // the thumb
		}
	}

	private static void starLance(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = way(a), u = across(f), v = u.cross(f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		double s = a.size();
		for (int i = 0; i < 4; i++) { // a long four-edged point and a thin shaft
			double p = i * Math.PI / 2 + age * 0.3, q = p + Math.PI / 2;
			Vec3 m = u.scale(Math.cos(p)).add(v.scale(Math.sin(p))).scale(0.34), n = u.scale(Math.cos(q)).add(v.scale(Math.sin(q))).scale(0.34);
			SentryAgeDraw.quad(g, last.pose(), f.scale(s * 0.6), m, n, f.scale(s * 0.6), a.count(), 0.9f);
			SentryAgeDraw.quad(g, last.pose(), m, n, f.scale(-0.5), f.scale(-0.5), 0xFFFFFF, 0.8f);
		}
		BeamDraw.segment(g, last, f.scale(-s), f.scale(s * 0.5), cam, 0.07f, 0.1f, 0xFFFFFF, 1f, 1f);
		BeamDraw.segment(g, last, f.scale(-s - Math.min(8, age * 2)), f.scale(s * 0.3), cam, 0f, 0.45f, a.count(), 0f, 0.6f);
		for (int i = 0; i < 6; i++) { // stars that fall behind it
			double t = (age * 0.3 + i * 0.37) % 2.0;
			Vec3 c = f.scale(-1 - t * 2.4).add(u.scale(0.5 * Math.sin(i * 2.1) * t)).add(v.scale(0.5 * Math.cos(i * 2.1) * t));
			SentryAgeDraw.puff(g, last.pose(), c, cam, 0.16, 0xFFFFFF, (float) (1 - t / 2));
		}
	}

	private static void crush(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float fade = Mth.clamp(Math.min(age / 5f, (a.life() - age) / 4f), 0f, 1f), beat = (age % 10f) / 10f;
		PoseStack.Pose last = pose.last();
		Vec3 c = new Vec3(0, 5.2 - 0.9 * Math.pow(1 - beat, 3), 0);
		SentryAgeDraw.ball(buffers.getBuffer(RenderType.debugQuads()), last.pose(), c, 0.85 * fade, 10, 18, 0x0A0612, 1f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		for (int i = 0; i < 2; i++) {
			double t = 0.5 + i * 1.2 + age * 0.05;
			Vec3 w = new Vec3(Math.cos(t), 0.45, Math.sin(t)).normalize();
			SentryAgeDraw.ring(g, last.pose(), c, across(w), across(w).cross(w), 1.0, 1.45, 30, age * 0.2, 0xFFFFFF, 0.8f * fade, a.count(), 0f);
		}
		for (int i = 0; i < 3; i++) { // plates of force that press down
			double t = (beat + i / 3.0) % 1.0;
			SentryAgeDraw.ring(g, last.pose(), new Vec3(0, 4.4 * (1 - t) + 0.08, 0), X, Z, a.size() * 0.75, a.size(), 40, 0, a.count(), 0f, a.count(), (float) t * 0.9f * fade);
		}
		for (int i = 0; i < 14; i++) {
			double t = i * 2.4, r = a.size() * Math.sqrt((i + 0.5) / 14);
			Vec3 top = new Vec3(Math.cos(t) * r, 4.2, Math.sin(t) * r);
			double d = ((age * 0.12 + i * 0.29) % 1.0) * 4;
			BeamDraw.segment(g, last, top.add(0, -d, 0), top.add(0, -d - 0.7, 0), cam, 0f, 0.04f, a.count(), 0f, 0.8f * fade);
		}
	}

	private static void shockRing(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float k = Mth.clamp(age / a.life(), 0f, 1f), fade = 1 - k * k;
		double r = a.size() * k;
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		SentryAgeDraw.ring(g, last.pose(), new Vec3(0, 0.08, 0), X, Z, Math.max(0, r - 2.2), r, 48, 0, a.count(), 0f, a.count(), 0.7f * fade);
		int n = 48;
		for (int i = 0; i < n; i++) { // a wall of light, higher and lower
			double p = i * Math.PI * 2 / n, q = (i + 1) * Math.PI * 2 / n;
			Vec3 m = new Vec3(Math.cos(p) * r, 0.05, Math.sin(p) * r), o = new Vec3(Math.cos(q) * r, 0.05, Math.sin(q) * r);
			double h = (0.7 + 0.5 * SentryAgeDraw.rnd(a.getId() + (int) age, i)) * fade;
			SentryAgeDraw.quad(g, last.pose(), m, o, o.add(0, h, 0), m.add(0, h, 0), a.count(), 0.55f * fade);
			BeamDraw.segment(g, last, m, o, cam, 0.07f, 0.07f, 0xFFFFFF, fade, fade);
		}
	}

	private static void falling(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = way(a);
		VertexConsumer vc = solid(buffers);
		for (int i = 0; i < 3; i++) {
			pose.pushPose();
			pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(age * 14 + i * 60));
			pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(age * 11 + i * 40));
			float r = a.size() * (1f - i * 0.12f);
			SentryAgeDraw.box(vc, pose.last(), -r, -r * 0.8f, -r * 0.9f, r, r * 0.8f, r * 0.9f, i == 1 ? 0xE0621E : 0x3A2A24, i == 1 ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : 0xA000A0);
			pose.popPose();
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		SentryAgeDraw.puff(g, pose.last().pose(), Vec3.ZERO, cam, 1.7, a.count(), 0.6f);
		for (int i = 0; i < 4; i++) {
			Vec3 o = new Vec3(SentryAgeDraw.rnd(a.getId(), i) - 0.5, 0, SentryAgeDraw.rnd(a.getId(), i + 9) - 0.5);
			BeamDraw.segment(g, pose.last(), f.scale(-0.3).add(o), f.scale(-Math.min(age * 1.6, 5 + i)).add(o), cam, 0.55f, 0f, i % 2 == 0 ? a.count() : 0xFFD070, 0.6f, 0f);
		}
	}

	// ---- light

	private static void pulse(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = way(a), u = across(f), v = u.cross(f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		float k = Mth.clamp(age / a.life(), 0f, 1f);
		double r = a.size() * (1 + 3.2 * k);
		SentryAgeDraw.puff(g, last.pose(), Vec3.ZERO, cam, r * 2, a.count(), 0.6f);
		SentryAgeDraw.ball(g, last.pose(), Vec3.ZERO, r * 0.6, 6, 12, 0xFFFFFF, 0.9f);
		for (int i = 0; i < 3; i++) { // rings behind it, wider and wider
			SentryAgeDraw.ring(g, last.pose(), f.scale(-0.35 * (i + 1) - r * 0.4 * i), u, v, r * (0.9 + 0.35 * i), r * (1.1 + 0.35 * i), 18, 0, a.count(), 0.8f - i * 0.2f, 0xFFFFFF, 0.4f);
		}
	}

	private static void arrow(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = way(a), u = across(f), v = u.cross(f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		double s = a.size();
		BeamDraw.segment(g, last, f.scale(-s), f.scale(s * 0.6), cam, 0.05f, 0.05f, 0xFFFFFF, 1f, 1f);
		BeamDraw.segment(g, last, f.scale(-s - Math.min(5, age * 2)), f.scale(s * 0.6), cam, 0f, 0.14f, a.count(), 0f, 0.8f);
		for (int i = 0; i < 4; i++) { // head and feathers
			Vec3 w = i < 2 ? u.scale(i * 2 - 1) : v.scale(i * 2 - 5);
			SentryAgeDraw.quad(g, last.pose(), f.scale(s * 0.95), f.scale(s * 0.55).add(w.scale(0.16)), f.scale(s * 0.62), f.scale(s * 0.62), a.count(), 0.95f);
			SentryAgeDraw.quad(g, last.pose(), f.scale(-s), f.scale(-s * 1.15).add(w.scale(0.14)), f.scale(-s * 0.85).add(w.scale(0.14)), f.scale(-s * 0.7), a.count(), 0.8f);
		}
	}

	// ---- liquid metal

	private static int shade(int rgb, float k) {
		return SentryAgeDraw.mix(0x3A424C, rgb, k);
	}

	/** A wobbling lump: boxes turned against each other. */
	private static void lump(PoseStack pose, VertexConsumer vc, float r, float age, int seed, int rgb, int light) {
		for (int i = 0; i < 3; i++) {
			pose.pushPose();
			pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(seed * 37 + i * 60 + age * 4));
			pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(i * 45 + age * 5));
			float a = r * (1f + 0.18f * Mth.sin(age * 0.8f + i * 2 + seed)), b = r * (1f + 0.18f * Mth.cos(age * 0.7f + i + seed));
			SentryAgeDraw.box(vc, pose.last(), -a, -b, -a * 0.8f, a, b, a * 0.8f, shade(rgb, 1f - i * 0.2f), light);
			pose.popPose();
		}
	}

	private static VertexConsumer solid(MultiBufferSource buffers) {
		return buffers.getBuffer(RenderType.entityCutoutNoCull(SentryAgeDraw.WHITE));
	}

	private static void blob(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, float age, int light) {
		VertexConsumer vc = solid(buffers);
		float left = a.life() - age, grow = left < 6 ? 1f + (6 - Math.max(0, left)) * 0.12f : 1f;
		lump(pose, vc, a.size() * grow, age, a.getId(), a.count(), light);
		if (left < 5) { // the spikes push out
			for (int i = 0; i < 7; i++) {
				pose.pushPose();
				pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(i * 137f));
				pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(i * 61f));
				SentryAgeDraw.box(vc, pose.last(), -0.03f, 0f, -0.03f, 0.03f, (5 - Math.max(0, left)) * 0.14f, 0.03f, a.count(), light);
				pose.popPose();
			}
		}
	}

	private static void turn(ArsenalEntity a, PoseStack pose) { // +z is the way it flies
		pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-a.getYRot()));
		pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(a.getXRot()));
	}

	private static void livingBlade(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, int light) {
		VertexConsumer vc = solid(buffers);
		float k = Mth.clamp(Math.min(age / 5f, (a.life() - age) / 5f), 0f, 1f);
		pose.pushPose();
		turn(a, pose);
		pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(age * 22));
		for (int i = 0; i < 7; i++) { // it bends like a fish
			float z = (-0.75f + i * 0.24f) * k, w = (i == 6 ? 0.06f : 0.2f - Math.abs(i - 2) * 0.03f) * k, bend = 0.06f * Mth.sin(age * 0.9f + i * 0.9f) * (6 - i) / 3f;
			SentryAgeDraw.box(vc, pose.last(), bend - 0.03f, -w, z, bend + 0.03f, w, z + 0.25f * k, shade(a.count(), i % 2 == 0 ? 1f : 0.75f), light);
			SentryAgeDraw.box(vc, pose.last(), bend - 0.012f, -w - 0.03f, z, bend + 0.012f, w + 0.03f, z + 0.25f * k, 0xFFFFFF, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
		}
		pose.popPose();
		Vec3 f = way(a);
		BeamDraw.segment(buffers.getBuffer(RenderType.lightning()), pose.last(), f.scale(-0.5), f.scale(-1.7), cam, 0.12f * k, 0f, a.count(), 0.5f, 0f);
	}

	private static void spike(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, int light) {
		VertexConsumer vc = solid(buffers);
		pose.pushPose();
		turn(a, pose);
		pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(age * 30));
		for (int i = 0; i < 6; i++) {
			float w = 0.13f - i * 0.022f, z = -a.size() + i * a.size() / 3f;
			SentryAgeDraw.box(vc, pose.last(), -w, -w, z, w, w, z + a.size() / 3f, shade(a.count(), i % 2 == 0 ? 1f : 0.75f), light);
		}
		pose.popPose();
		Vec3 f = way(a);
		BeamDraw.segment(buffers.getBuffer(RenderType.lightning()), pose.last(), f.scale(-0.6), f.scale(-0.6 - Math.min(4, age * 2)), cam, 0.09f, 0f, 0xFFFFFF, 0.6f, 0f);
	}

	private static void smother(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, float age, int light) {
		Entity e = a.level().getEntity(a.targetEntityId());
		if (e == null) {
			return;
		}
		VertexConsumer vc = solid(buffers);
		float in = Mth.clamp(Math.min(age / 10f, (a.life() - age) / 8f), 0f, 1f), w = e.getBbWidth() * 0.5f + 0.12f, h = e.getBbHeight();
		int bands = Math.max(5, Math.round(h * 5));
		for (int i = 0; i < bands * in; i++) { // band on band from the feet up, squeezing
			pose.pushPose();
			float y = h * i / bands, sq = 1f + 0.07f * Mth.sin(age * 0.5f - i * 0.8f), off = 0.05f * Mth.sin(age * 0.35f + i * 1.7f);
			pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(i * 23 + age * (i % 2 == 0 ? 3 : -3)));
			boolean gap = i % 4 == 3;
			SentryAgeDraw.box(vc, pose.last(), -w * sq + off, y, -w * sq, w * sq + off, y + h / bands * (gap ? 0.5f : 1.05f), w * sq, shade(a.count(), 0.65f + 0.35f * SentryAgeDraw.rnd(a.getId(), i)), light);
			pose.popPose();
		}
	}

	private static void tendril(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, Vec3 cam, float age, float pt) {
		Entity from = a.level().getEntity(a.ownerEntityId()), to = a.level().getEntity(a.targetEntityId());
		if (from == null || to == null) {
			return;
		}
		Vec3 f = from.getViewVector(pt), side = across(f);
		Vec3 s = from.getEyePosition(pt).add(f.scale(0.8)).add(side.scale(a.targetEntityId() % 2 == 0 ? 0.4 : -0.4)).add(0, -0.4, 0).subtract(at);
		Vec3 e = to.getPosition(pt).add(0, to.getBbHeight() * 0.55, 0).subtract(at), d = e.subtract(s);
		double k = Mth.clamp(Math.min(age / 3f, (a.life() - age) / 3f), 0f, 1f);
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		Vec3 was = s;
		Vec3 lift = Math.abs(d.normalize().y) > 0.9 ? X : Y;
		for (int i = 1; i <= 16; i++) {
			double t = i / 16.0, w = Math.sin(t * Math.PI);
			Vec3 now = s.add(d.scale(t * k)).add(lift.scale(w * 0.5 * Math.sin(t * 6 - age * 0.5))).add(side.scale(w * 0.4 * Math.cos(t * 7 - age * 0.4 + a.targetEntityId())));
			float wide = (float) (0.13 - 0.06 * t + 0.02 * Math.sin(t * 20 - age));
			BeamDraw.segment(q, pose.last(), was, now, cam, wide, wide, shade(a.count(), i % 3 == 0 ? 0.7f : 1f), 1f, 1f);
			was = now;
		}
		double r = to.getBbWidth() * 0.6 + 0.1;
		for (int i = 0; i < 3; i++) { // wound round its middle
			SentryAgeDraw.ring(q, pose.last().pose(), e.add(0, (i - 1) * 0.22, 0), X, Z, r, r + 0.12, 14, age * 0.1, shade(a.count(), 0.7f), (float) k, a.count(), (float) k);
		}
	}

	private static void rain(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, int light) {
		VertexConsumer vc = solid(buffers);
		VertexConsumer g = null;
		float fade = Mth.clamp(Math.min(age / 6f, (a.life() - age) / 6f), 0f, 1f);
		for (int i = 0; i < 46; i++) {
			float start = 8 + i * (a.life() - 22) / 46f, t = age - start;
			if (t < 0 || t > 16) {
				continue;
			}
			double turn = SentryAgeDraw.rnd(a.getId(), i) * Math.PI * 2, out = Math.sqrt(SentryAgeDraw.rnd(a.getId(), i + 99)) * a.size();
			float y = Math.max(0f, 11f - t * 2.2f), sink = t > 11 ? (t - 11) * 0.16f : 0f;
			pose.pushPose();
			pose.translate(Math.cos(turn) * out, y - sink, Math.sin(turn) * out);
			pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((SentryAgeDraw.rnd(a.getId(), i + 7) - 0.5f) * 24));
			for (int j = 0; j < 4; j++) {
				float w = 0.03f + j * 0.022f;
				SentryAgeDraw.box(vc, pose.last(), -w, j * 0.26f, -w, w, j * 0.26f + 0.27f, w, shade(a.count(), j % 2 == 0 ? 1f : 0.75f), light);
			}
			pose.popPose();
		}
		g = buffers.getBuffer(RenderType.lightning());
		SentryAgeDraw.ring(g, pose.last().pose(), new Vec3(0, 0.06, 0), X, Z, a.size() - 0.25, a.size(), 40, 0, a.count(), 0.15f * fade, 0xFFFFFF, 0.8f * fade);
	}

	private static void waves(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = way(a), u = across(f), v = u.cross(f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		for (int i = 0; i < 5; i++) { // jagged rings, one behind the other
			float t = (age - i * 1.6f) / 9f;
			if (t < 0 || t > 1) {
				continue;
			}
			Vec3 c = f.scale(t * a.size());
			double r = 0.3 + t * a.size() * 0.5;
			float fade = (1 - t) * 0.9f;
			for (int j = 0; j < 28; j++) {
				double p = j * Math.PI / 14, q = (j + 1) * Math.PI / 14, rp = r * (j % 2 == 0 ? 1.0 : 0.86), rq = r * (j % 2 == 0 ? 0.86 : 1.0);
				BeamDraw.segment(g, pose.last(), c.add(u.scale(Math.cos(p) * rp)).add(v.scale(Math.sin(p) * rp)), c.add(u.scale(Math.cos(q) * rq)).add(v.scale(Math.sin(q) * rq)), cam, 0.05f + 0.05f * t, 0.05f + 0.05f * t, a.count(), fade, fade);
			}
		}
	}

	private static Vec3 way(ArsenalEntity a) {
		return Vec3.directionFromRotation(a.getXRot(), a.getYRot());
	}

	private static Vec3 across(Vec3 f) {
		return f.cross(Math.abs(f.y) > 0.9 ? X : Y).normalize();
	}

	private static void bolt(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = way(a), u = across(f), v = u.cross(f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		Matrix4f m = last.pose();
		double r = a.size();
		SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, r * 2.6, a.count(), 0.6f);
		SentryAgeDraw.ball(g, m, Vec3.ZERO, r, 7, 14, a.count(), 0.75f);
		SentryAgeDraw.ball(g, m, Vec3.ZERO, r * 0.6, 6, 12, 0xFFFFFF, 0.95f);
		BeamDraw.segment(g, last, Vec3.ZERO, f.scale(-Math.min(age * 1.5, 2.0 + r * 5)), cam, (float) r * 1.1f, 0f, a.count(), 0.75f, 0f);
		for (int i = 0; i < 2; i++) { // hoops turning round it
			double t = age * 0.5 + i * Math.PI / 2;
			Vec3 w = u.scale(Math.cos(t)).add(v.scale(Math.sin(t)));
			SentryAgeDraw.ring(g, m, Vec3.ZERO, f, w, r * 1.35, r * 1.5, 18, 0, a.count(), 0.8f, 0xFFFFFF, 0.5f);
		}
	}

	private static void crescent(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = way(a), u = across(f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		float fade = Mth.clamp((a.life() - age) / 5f, 0f, 1f);
		double w = a.size() * Math.min(1.0, 0.4 + age * 0.2);
		int parts = 16;
		for (int i = 0; i < parts; i++) { // a bow, thick in the middle
			double p = -1 + 2.0 * i / parts, q = -1 + 2.0 * (i + 1) / parts;
			Vec3 a0 = edge(f, u, p, w, 0), a1 = edge(f, u, q, w, 0), b0 = edge(f, u, p, w, 1), b1 = edge(f, u, q, w, 1);
			SentryAgeDraw.quad(g, m, a0, a1, b1, b0, a.count(), 0.75f * fade);
			for (int s = -1; s <= 1; s += 2) { // and a little height, or it would vanish seen from the side
				Vec3 h = Y.scale(s * 0.09 * (1 - p * p));
				SentryAgeDraw.quad(g, m, a0, a1, a1.add(f.scale(-0.12)).add(h), a0.add(f.scale(-0.12)).add(h), 0xFFFFFF, 0.9f * fade);
			}
		}
	}

	private static Vec3 edge(Vec3 f, Vec3 u, double p, double w, int back) {
		return u.scale(p * w).add(f.scale(0.5 - p * p * w * 0.75 - back * 0.55 * (1 - p * p)));
	}

	private static void saw(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		double r = a.size(), turn = age * 1.3;
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		Matrix4f m = pose.last().pose();
		for (int s = -1; s <= 1; s += 2) {
			Vec3 c = Y.scale(s * 0.03);
			SentryAgeDraw.ring(q, m, c, X, Z, r * 0.2, r * 0.8, 16, turn, 0x4A4A52, 1f, 0x9AA0AC, 1f);
			SentryAgeDraw.ring(q, m, c, X, Z, 0, r * 0.2, 10, turn, 0x9F1B13, 1f, 0x9F1B13, 1f);
		}
		for (int i = 0; i < 10; i++) { // teeth
			double t = turn + i * Math.PI / 5, n = t + 0.42;
			Vec3 root = new Vec3(Math.cos(t), 0, Math.sin(t)).scale(r * 0.8), next = new Vec3(Math.cos(n), 0, Math.sin(n)).scale(r * 0.8), tip = new Vec3(Math.cos(n), 0, Math.sin(n)).scale(r * 1.12);
			SentryAgeDraw.quad(q, m, root.add(0, 0.03, 0), next.add(0, 0.03, 0), tip, tip, 0xD8DCE4, 1f);
			SentryAgeDraw.quad(q, m, root.add(0, -0.03, 0), next.add(0, -0.03, 0), tip, tip, 0x8A909C, 1f);
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		SentryAgeDraw.ring(g, m, Vec3.ZERO, X, Z, r * 1.05, r * 1.35, 20, 0, a.count(), 0.7f, a.count(), 0f);
	}

	/** A jagged line from {@code a} to {@code b}; it jumps every other tick. */
	static void lightning(VertexConsumer g, PoseStack.Pose last, Vec3 a, Vec3 b, Vec3 cam, int seed, float wide, int rgb, float alpha) {
		double len = a.distanceTo(b);
		int n = Math.max(3, (int) (len * 1.6));
		Vec3 p = a;
		for (int i = 1; i <= n; i++) {
			double off = i == n ? 0 : Math.min(0.32, len * 0.07);
			Vec3 q = a.add(b.subtract(a).scale(i / (double) n)).add((SentryAgeDraw.rnd(seed, i * 3) - 0.5) * 2 * off, (SentryAgeDraw.rnd(seed, i * 3 + 1) - 0.5) * 2 * off, (SentryAgeDraw.rnd(seed, i * 3 + 2) - 0.5) * 2 * off);
			BeamDraw.segment(g, last, p, q, cam, wide * 3f, wide * 3f, rgb, alpha * 0.45f, alpha * 0.45f);
			BeamDraw.segment(g, last, p, q, cam, wide, wide, 0xFFFFFF, alpha, alpha);
			p = q;
		}
	}

	private static void arc(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, Vec3 cam, float age, float pt) {
		Entity from = a.level().getEntity(a.count()), to = a.level().getEntity(a.targetEntityId());
		if (from == null || to == null) {
			return;
		}
		Vec3 s = from.getPosition(pt).add(0, from.getBbHeight() * 0.6, 0), e = to.getPosition(pt).add(0, to.getBbHeight() * 0.55, 0);
		boolean gold = a.size() > 1.5f, wire = a.size() > 0.5f && !gold;
		int rgb = gold ? 0xFFD860 : 0x89CFFF;
		if (wire || gold && a.count() == a.ownerEntityId()) { // out of his right hand, not his chest
			Vec3 f = from.getViewVector(pt);
			s = from.getEyePosition(pt).add(f.scale(0.9)).add(across(f).scale(0.35)).add(0, -0.35, 0);
		}
		Vec3 p = s.subtract(at), q = e.subtract(at);
		float fade = Mth.clamp((a.life() - age) / 6f, 0f, 1f);
		PoseStack.Pose last = pose.last();
		if (wire) {
			VertexConsumer d = buffers.getBuffer(RenderType.debugQuads());
			for (int w = -1; w <= 1; w += 2) {
				Vec3 o = across(q.subtract(p).normalize()).scale(0.07 * w), was = p.add(o);
				for (int i = 1; i <= 8; i++) { // two wires that hang a little
					double k = i / 8.0;
					Vec3 now = p.add(q.subtract(p).scale(k)).add(o).add(0, -0.5 * Math.sin(k * Math.PI), 0);
					BeamDraw.segment(d, last, was, now, cam, 0.018f, 0.018f, 0x30343C, 1f, 1f);
					was = now;
				}
			}
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		for (int i = 0; i < 2; i++) {
			lightning(g, last, p, q, cam, a.getId() * 7 + i + (int) (age / 2) * 13, gold ? 0.045f : 0.022f, rgb, fade * (i == 0 ? 1f : 0.6f));
		}
		SentryAgeDraw.puff(g, last.pose(), q, cam, gold ? 1.1 : 0.7, rgb, 0.5f * fade);
	}

	private static void rail(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = way(a), u = across(f), v = u.cross(f), end = f.scale(a.size());
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		float k = Mth.clamp(age / a.life(), 0f, 1f), fade = 1 - k * k;
		boolean thin = a.life() <= 3; // a round of the gatling
		float w = thin ? 0.03f : 0.14f * (1 - 0.7f * k);
		BeamDraw.segment(g, last, Vec3.ZERO, end, cam, w * 2.6f, w * 2.6f, a.count(), 0.6f * fade, 0.6f * fade);
		BeamDraw.segment(g, last, Vec3.ZERO, end, cam, w, w, 0xFFFFFF, fade, fade);
		if (!thin) {
			for (double d = 1; d < Math.min(a.size(), 26); d += 2.5) { // rings of pushed air along it
				double r = 0.25 + k * 0.9;
				SentryAgeDraw.ring(g, last.pose(), f.scale(d), u, v, r * 0.85, r, 16, 0, a.count(), 0.1f * fade, 0xFFFFFF, 0.6f * fade);
			}
		}
	}

	private static void pop(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float k = Mth.clamp(age / a.life(), 0f, 1f), fade = (1 - k) * (1 - k);
		double r = a.size() * (1 - Math.pow(1 - k, 3));
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		Matrix4f m = last.pose();
		SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, 0.4 + r * 0.8, 0xFFFFFF, 0.9f * fade);
		SentryAgeDraw.ball(g, m, Vec3.ZERO, r, 8, 16, a.count(), 0.35f * fade);
		SentryAgeDraw.ring(g, m, Vec3.ZERO, X, Z, r * 0.85, r * 1.1, 28, 0, a.count(), 0f, 0xFFFFFF, 0.9f * fade);
		for (int i = 0; i < 12; i++) {
			double t = i * 2.399 + a.getId(), y = 1 - 2 * (i + 0.5) / 12, s = Math.sqrt(1 - y * y);
			Vec3 d = new Vec3(Math.cos(t) * s, y, Math.sin(t) * s);
			BeamDraw.segment(g, last, d.scale(r * 0.5), d.scale(r * 1.25), cam, 0.05f, 0f, a.count(), 0.9f * fade, 0f);
		}
	}
}
