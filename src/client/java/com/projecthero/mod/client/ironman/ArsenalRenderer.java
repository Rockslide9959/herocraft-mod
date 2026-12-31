package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.ability.era1.EraThreeArsenal;
import com.projecthero.mod.ironman.entity.ArsenalEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Sentry Age wheel weapons in the world ({@link ArsenalEntity}), each with its own look. */
public class ArsenalRenderer extends EntityRenderer<ArsenalEntity> {
	private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);

	public ArsenalRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		this.shadowRadius = 0f;
	}

	@Override
	public void render(ArsenalEntity a, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		float age = a.tickCount + pt;
		Vec3 at = a.getPosition(pt), cam = entityRenderDispatcher.camera.getPosition().subtract(at);
		switch (a.kind()) {
			case ArsenalEntity.SMOKE -> smoke(a, pose, buffers, cam, age);
			case ArsenalEntity.DART -> dart(a, pose, buffers, cam, age);
			case ArsenalEntity.DECOY -> decoy(a, pose, buffers, at, cam, age, pt, light);
			case ArsenalEntity.WELL -> well(a, pose, buffers, cam, age);
			case ArsenalEntity.FLARE -> flare(a, pose, buffers, cam, age);
			case ArsenalEntity.METEOR -> meteor(a, pose, buffers, cam, age, pt);
			case ArsenalEntity.BURST -> burst(a, pose, buffers, cam, age);
			case ArsenalEntity.SWARM -> swarm(a, pose, buffers, at, cam, age, pt, light);
			case ArsenalEntity.STRIKE -> strike(a, pose, buffers, cam, age, light);
			case ArsenalEntity.SONIC -> sonic(a, pose, buffers, age);
			case ArsenalEntity.SPRITES -> sprites(a, pose, buffers, cam, age);
			case ArsenalEntity.NOVA -> nova(a, pose, buffers, cam, age);
			case ArsenalEntity.MAGNET -> magnet(a, pose, buffers, at, cam, age, pt);
			case ArsenalEntity.WAVE -> nova(a, pose, buffers, cam, age + com.projecthero.mod.ironman.ability.era1.EraFourExtremis.NOVA_CHARGE_TICKS);
			case ArsenalEntity.PLATES -> plates(a, pose, buffers, at, age, pt, light);
			default -> EraFourWorldRenderer.render(a, pose, buffers, at, cam, age, pt, light);
		}
	}

	// ---- the Mk XVI Extremis

	/** Rings of pressed air running away along its way, wider and fainter as they go. */
	private void sonic(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, float age) {
		Vec3 f = Vec3.directionFromRotation(a.getXRot(), a.getYRot()), up = Math.abs(f.y) > 0.9 ? X : Y, u = f.cross(up).normalize(), v = u.cross(f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		double reach = 12.0 * a.size(), wide = 0.62;
		for (int i = 0; i < 4; i++) {
			double k = (age - i * 2.0) / (a.life() - 6.0);
			if (k <= 0 || k >= 1) {
				continue;
			}
			double d = reach * k, r = 0.25 * a.size() + d * wide;
			float fade = (float) ((1 - k) * (1 - 0.15 * i));
			SentryAgeDraw.ring(g, m, f.scale(d), u, v, r * 0.72, r * 0.94, 28, 0, 0xFFB046, 0f, 0xFFD890, 0.65f * fade);
			SentryAgeDraw.ring(g, m, f.scale(d), u, v, r * 0.94, r, 28, 0, 0xFFF4DC, 0.9f * fade, 0xFFB046, 0f);
		}
	}

	/** A thin golden haze with hundreds of tiny lights swarming in it. */
	private void sprites(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float k = Math.min(Mth.clamp(age / 10f, 0f, 1f), Mth.clamp((a.life() - age) / 15f, 0f, 1f));
		double r = com.projecthero.mod.ironman.ability.era1.EraFourExtremis.SPRITES_RADIUS;
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		Matrix4f m = pose.last().pose();
		for (int i = 0; i < 26; i++) {
			float r0 = SentryAgeDraw.rnd(a.getId(), i * 3), r1 = SentryAgeDraw.rnd(a.getId(), i * 3 + 1), r2 = SentryAgeDraw.rnd(a.getId(), i * 3 + 2);
			double t = r0 * Math.PI * 2 + age * 0.012 * (r2 > 0.5f ? 1 : -1), d = Math.sqrt(r1) * r * 0.8;
			SentryAgeDraw.puff(q, m, new Vec3(Math.cos(t) * d, 0.5 + r2 * 2.2, Math.sin(t) * d), cam, 1.3 + r0 * 0.8, r0 > 0.5f ? 0xC98A2C : 0x8A5A20, 0.3f * k);
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		for (int i = 0; i < 90; i++) {
			float r0 = SentryAgeDraw.rnd(a.getId() + 7, i * 3), r1 = SentryAgeDraw.rnd(a.getId() + 7, i * 3 + 1), r2 = SentryAgeDraw.rnd(a.getId() + 7, i * 3 + 2);
			double t = r0 * Math.PI * 2 + age * (0.05 + 0.08 * r2) * (i % 2 == 0 ? 1 : -1), d = Math.sqrt(r1) * r * 0.95;
			Vec3 c = new Vec3(Math.cos(t) * d, 0.2 + r2 * 2.9 + 0.3 * Math.sin(age * 0.2 + i), Math.sin(t) * d);
			SentryAgeDraw.puff(g, m, c, cam, 0.06 + 0.05 * r0, i % 4 == 0 ? 0xFFF2C8 : 0xFFA833, 0.9f * k);
		}
	}

	/** It gathers on him, then a shell of light runs out in every direction. */
	private void nova(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		int charge = com.projecthero.mod.ironman.ability.era1.EraFourExtremis.NOVA_CHARGE_TICKS;
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		if (age < charge) {
			float k = age / charge;
			SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, 2.4 - 1.2 * k, 0xFFC060, 0.7f * k);
			SentryAgeDraw.ring(g, m, Vec3.ZERO, X, Z, 2.6 * (1 - k), 2.6 * (1 - k) + 0.25, 32, 0, 0xFFF4DC, 0.8f * k, 0xFFB046, 0f);
			return;
		}
		float k = Mth.clamp((age - charge) / 12f, 0f, 1f), fade = 1 - k;
		double r = a.size() * (1 - Math.pow(1 - k, 2.5));
		SentryAgeDraw.ball(g, m, Vec3.ZERO, r, 10, 24, 0xCFEFFF, 0.28f * fade);
		SentryAgeDraw.ball(g, m, Vec3.ZERO, r * 0.86, 8, 20, 0xFFB046, 0.16f * fade);
		SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, 1.0 + r * 0.5, 0xFFF4DC, 0.8f * fade * fade);
		SentryAgeDraw.ring(g, m, new Vec3(0, -0.9, 0), X, Z, r * 0.8, r, 40, 0, 0xFFB046, 0f, 0xFFF4DC, 0.9f * fade);
	}

	private static final int PLATE_COUNT = 18, PLATE_OUT = 10;

	/** His armour, taken apart: red and gold plates that fly out, circle him on three levels and come back at the end. */
	private void plates(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, float age, float pt, int light) {
		Entity o = a.level().getEntity(a.ownerEntityId());
		Vec3 off = o == null ? Vec3.ZERO : o.getPosition(pt).subtract(at);
		float k = Mth.clamp(Math.min(age / PLATE_OUT, (a.life() - age) / PLATE_OUT), 0f, 1f);
		k = k * k * (3 - 2 * k);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(SentryAgeDraw.WHITE));
		for (int i = 0; i < PLATE_COUNT; i++) {
			int row = i % 3;
			double turn = i * Math.PI * 2 / PLATE_COUNT + age * (row == 1 ? -0.34 : 0.28), r = (a.size() * (0.62 + 0.16 * row)) * k + 0.25;
			double y = 0.45 + row * 0.62 + 0.12 * Math.sin(age * 0.2 + i);
			pose.pushPose();
			pose.translate(off.x + Math.cos(turn) * r, off.y + y, off.z + Math.sin(turn) * r);
			pose.mulPose(Axis.YP.rotation((float) -turn));
			pose.mulPose(Axis.ZP.rotationDegrees(row == 1 ? -18 : 14));
			pose.mulPose(Axis.XP.rotationDegrees(age * (row == 1 ? 26 : -22) + i * 40));
			float w = 0.12f + 0.05f * SentryAgeDraw.rnd(77, i), h = 0.17f + 0.08f * SentryAgeDraw.rnd(78, i);
			boolean gold = i % 4 == 0;
			SentryAgeDraw.box(vc, pose.last(), -0.03f, -h, -w, 0.02f, h, w, gold ? 0xD9A33A : 0xA81E1C, light);
			SentryAgeDraw.box(vc, pose.last(), 0.02f, -h * 0.72f, -w * 0.72f, 0.04f, h * 0.72f, w * 0.72f, gold ? 0xF0C865 : 0xC83430, light);
			SentryAgeDraw.box(vc, pose.last(), -0.035f, -h * 0.12f, -w * 1.02f, 0.045f, h * 0.12f, w * 1.02f, gold ? 0x8A2018 : 0xD9A33A, light);
			pose.popPose();
		}
	}

	/** Hoops running along the line between the two, towards him or away. */
	private void magnet(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, Vec3 cam, float age, float pt) {
		Entity e = a.level().getEntity(a.targetEntityId()), o = a.level().getEntity(a.ownerEntityId());
		if (e == null || o == null) {
			return;
		}
		Vec3 from = o.getPosition(pt).add(0, o.getBbHeight() * 0.65, 0).subtract(at), to = e.getPosition(pt).add(0, e.getBbHeight() * 0.5, 0).subtract(at), way = to.subtract(from);
		double len = way.length();
		if (len < 0.5) {
			return;
		}
		Vec3 f = way.scale(1 / len), up = Math.abs(f.y) > 0.9 ? X : Y, u = f.cross(up).normalize(), v = u.cross(f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		for (int i = 0; i < 7; i++) {
			double k = (i / 7.0 + age * 0.09) % 1.0;
			k = a.count() == 1 ? 1 - k : k;
			double r = 0.25 + 0.45 * k;
			float alpha = (float) (0.75 * Math.min(1, Math.min(k, 1 - k) * 6));
			SentryAgeDraw.ring(g, m, from.add(way.scale(k)), u, v, r * 0.8, r, 18, age * 0.2, 0xFFB046, 0f, 0xBFE4FF, alpha);
		}
	}

	// ---- the Wraith

	private void smoke(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float in = Mth.clamp(age / 12f, 0f, 1f), out = Mth.clamp((a.life() - age) / 25f, 0f, 1f);
		double r = EraThreeArsenal.SMOKE_RADIUS * (0.35 + 0.65 * in);
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		Matrix4f m = pose.last().pose();
		for (int i = 0; i < 46; i++) {
			float r0 = SentryAgeDraw.rnd(a.getId(), i * 3), r1 = SentryAgeDraw.rnd(a.getId(), i * 3 + 1), r2 = SentryAgeDraw.rnd(a.getId(), i * 3 + 2);
			double t = r0 * Math.PI * 2 + age * 0.006 * (r2 > 0.5f ? 1 : -1), d = Math.sqrt(r1) * r * 0.85;
			Vec3 c = new Vec3(Math.cos(t) * d, 0.5 + r2 * 2.5 * in * (1 - 0.35 * r1) + 0.15 * Math.sin(age * 0.05 + i), Math.sin(t) * d);
			SentryAgeDraw.puff(q, m, c, cam, 1.5 + r2 * 0.9, i % 7 == 0 ? 0x3A2226 : r0 > 0.5f ? 0x1A1C22 : 0x2B2E36, 0.62f * out * in);
		}
	}

	private void dart(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		Vec3 f = Vec3.directionFromRotation(a.getXRot(), a.getYRot());
		boolean stuck = a.targetEntityId() >= 0;
		PoseStack.Pose last = pose.last();
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		BeamDraw.segment(q, last, f.scale(-0.28), f.scale(0.22), cam, 0.045f, 0.012f, 0x24262C, 1f, 1f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		if (!stuck) {
			BeamDraw.segment(g, last, f.scale(-0.25), f.scale(-1.5), cam, 0.06f, 0.0f, 0xFF3B30, 0.9f, 0f);
		}
		BeamDraw.segment(g, last, f.scale(-0.30), f.scale(-0.16), cam, 0.05f, 0.05f, 0xFF6A5A, 1f, 1f);
		int arcs = stuck ? 4 : 1;
		float beat = stuck ? 1f - (age % EraThreeArsenal.DART_SHOCK_EVERY) / EraThreeArsenal.DART_SHOCK_EVERY : 0.4f;
		for (int i = 0; i < arcs; i++) {
			Vec3 p = Vec3.ZERO;
			int seed = (int) (age / 2) * 31 + i + a.getId();
			for (int s = 0; s < 4; s++) {
				double k = stuck ? 0.24 : 0.09;
				Vec3 n = p.add((SentryAgeDraw.rnd(seed, s * 3) - 0.5) * 2 * k, (SentryAgeDraw.rnd(seed, s * 3 + 1) - 0.4) * 2 * k, (SentryAgeDraw.rnd(seed, s * 3 + 2) - 0.5) * 2 * k);
				BeamDraw.segment(g, last, p, n, cam, 0.018f, 0.012f, 0xBFE4FF, 0.3f + 0.7f * beat, 0.3f + 0.6f * beat);
				p = n;
			}
		}
	}

	/** The flying drone both suits use: a body, four arms, blurred rotors, one light. */
	private static void drone(PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, float scale, int body, int trim, int lamp, int light) {
		pose.pushPose();
		pose.scale(scale, scale, scale);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(SentryAgeDraw.WHITE));
		PoseStack.Pose p = pose.last();
		SentryAgeDraw.box(vc, p, -0.16f, -0.07f, -0.24f, 0.16f, 0.09f, 0.24f, body, light);
		SentryAgeDraw.box(vc, p, -0.10f, 0.09f, -0.14f, 0.10f, 0.13f, 0.14f, trim, light);
		SentryAgeDraw.box(vc, p, -0.05f, -0.13f, 0.10f, 0.05f, -0.06f, 0.30f, 0x2A2D33, light); // the gun (or the projector) under its nose
		SentryAgeDraw.box(vc, p, -0.42f, 0.02f, -0.22f, 0.42f, 0.055f, -0.16f, trim, light);
		SentryAgeDraw.box(vc, p, -0.42f, 0.02f, 0.16f, 0.42f, 0.055f, 0.22f, trim, light);
		SentryAgeDraw.box(vc, p, -0.08f, -0.03f, 0.24f, 0.08f, 0.04f, 0.262f, lamp, LightTexture.FULL_BRIGHT);
		Matrix4f m = p.pose();
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		for (int i = 0; i < 4; i++) {
			Vec3 c = new Vec3(i % 2 == 0 ? -0.42 : 0.42, 0.09, i < 2 ? -0.19 : 0.19);
			SentryAgeDraw.ring(q, m, c, X, Z, 0, 0.2, 10, age * 2.4, 0xC8D0DC, 0.28f, 0xC8D0DC, 0.12f);
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		SentryAgeDraw.puff(g, m, new Vec3(0, 0, 0.28), cam.scale(1 / scale), 0.22, lamp, 0.7f);
		pose.popPose();
	}

	private void decoy(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, Vec3 cam, float age, float pt, int light) {
		Entity image = a.level().getEntity(a.targetEntityId());
		int left = a.life() - (int) age;
		int lamp = left <= 20 && left / 3 % 2 == 0 ? 0xFFFFFF : 0xFF3B30; // it blinks before it goes
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-a.getYRot()));
		Vec3 local = cam.yRot((float) Math.toRadians(a.getYRot()));
		drone(pose, buffers, local, age, 0.8f, 0x1D1F25, 0x343841, lamp, light);
		pose.popPose();
		if (image != null) { // the light it paints the suit with
			Vec3 feet = image.getPosition(pt).subtract(at);
			Matrix4f m = pose.last().pose();
			VertexConsumer g = buffers.getBuffer(RenderType.lightning());
			for (int i = 0; i < 10; i++) {
				double p = i * Math.PI * 2 / 10, k = (i + 1) * Math.PI * 2 / 10;
				Vec3 b = feet.add(Math.cos(p) * 0.7, 0.05, Math.sin(p) * 0.7), c = feet.add(Math.cos(k) * 0.7, 0.05, Math.sin(k) * 0.7);
				Vec3 top = new Vec3(0, -0.1, 0);
				for (int s = 0; s < 2; s++) {
					SentryAgeDraw.put(g, m, top, 0xFF5548, 0.22f);
					SentryAgeDraw.put(g, m, top, 0xFF5548, 0.22f);
					SentryAgeDraw.put(g, m, s == 0 ? b : c, 0xFF5548, 0.03f);
					SentryAgeDraw.put(g, m, s == 0 ? c : b, 0xFF5548, 0.03f);
				}
			}
		}
	}

	// ---- the Starbound

	private void well(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float open = Mth.clamp((age - EraThreeArsenal.WELL_FLIGHT_TICKS) / 10f, 0f, 1f), left = a.life() - age;
		float shut = Mth.clamp(left / 6f, 0f, 1f);
		double core = 0.18 + 0.75 * open * shut;
		Matrix4f m = pose.last().pose();
		Vec3 u = new Vec3(1, 0.18, 0).normalize(), v = u.cross(new Vec3(-0.18, 1, 0.1)).normalize();
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		SentryAgeDraw.ball(q, m, Vec3.ZERO, core, 8, 14, 0x05030C, 1f);
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, core * 2.6, 0x7A5CFF, 0.55f);
		SentryAgeDraw.ring(g, m, Vec3.ZERO, u, v, core * 1.15, core * 1.45, 28, 0, 0xFFFFFF, 0.9f, 0xFFB45A, 0.8f);
		SentryAgeDraw.ring(g, m, Vec3.ZERO, u, v, core * 1.45, core * 3.0, 28, 0, 0xFF9A3C, 0.55f, 0x6A3CFF, 0f);
		// arms of light winding in
		PoseStack.Pose last = pose.last();
		double reach = EraThreeArsenal.WELL_RADIUS * open * shut;
		for (int i = 0; i < 5; i++) {
			Vec3 p = null;
			for (int s = 0; s <= 14; s++) {
				double k = s / 14.0, r = core + (reach - core) * k, t = i * Math.PI * 2 / 5 + k * 3.2 + age * 0.22;
				Vec3 n = u.scale(Math.cos(t) * r).add(v.scale(Math.sin(t) * r));
				if (p != null) {
					float al = (float) (0.55 * (1 - k)) * open;
					BeamDraw.segment(g, last, p, n, cam, 0.10f, 0.08f, SentryAgeDraw.mix(0xFFC27A, 0x7A5CFF, (float) k), al, al * 0.8f);
				}
				p = n;
			}
		}
		if (left < 7f) { // the snap shut
			float k = 1f - left / 7f;
			SentryAgeDraw.ring(g, m, Vec3.ZERO, X, Z, 0, 1 + k * 4, 28, 0, 0xFFFFFF, 0f, 0xC9B8FF, 0.8f * (1 - k));
		}
	}

	private void flare(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float burst = age - EraThreeArsenal.FLARE_CHARGE_TICKS;
		Matrix4f m = pose.last().pose();
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		boolean near = cam.length() < 1.2; // from inside the suit: only the wave, not a white screen
		if (burst < 0f) {
			float k = age / EraThreeArsenal.FLARE_CHARGE_TICKS;
			if (!near) {
				SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, 0.5 + k, 0xFFC64A, 0.8f * k);
			}
			for (int i = 0; i < 12; i++) { // light drawn in
				double t = i * 2.399, y = 1 - 2 * (i + 0.5) / 12, s = Math.sqrt(1 - y * y), r = 2.4 * (1 - k) + 0.3;
				Vec3 d = new Vec3(Math.cos(t) * s, y, Math.sin(t) * s);
				BeamDraw.segment(g, last, d.scale(r), d.scale(r + 0.5), cam, 0.03f, 0.0f, 0xFFE08A, 0.9f * k, 0f);
			}
			return;
		}
		float k = Mth.clamp(burst / 16f, 0f, 1f), fade = (1 - k) * (1 - k);
		double r = EraThreeArsenal.FLARE_RADIUS * (1 - Math.pow(1 - k, 3)) * Math.max(1f, a.size());
		if (!near) {
			SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, 1.2 + r * 0.55, 0xFFF2C0, fade);
		}
		SentryAgeDraw.ball(g, m, Vec3.ZERO, r, 8, 18, 0xFFA030, 0.13f * fade);
		SentryAgeDraw.ring(g, m, new Vec3(0, -0.6, 0), X, Z, r * 0.7, r, 36, 0, 0xFF8A20, 0f, 0xFFE9A0, 0.9f * fade);
		SentryAgeDraw.ring(g, m, new Vec3(0, -0.6, 0), X, Z, r, r + 0.5, 36, 0, 0xFFE9A0, 0.9f * fade, 0xFF8A20, 0f);
		for (int i = 0; i < 22; i++) { // rays
			double t = i * 2.399 + a.getId(), y = 1 - 2 * (i + 0.5) / 22, s = Math.sqrt(1 - y * y), len = r * (0.7 + 0.5 * SentryAgeDraw.rnd(a.getId(), i));
			Vec3 d = new Vec3(Math.cos(t) * s, y, Math.sin(t) * s);
			BeamDraw.segment(g, last, d.scale(Math.max(1.0, len * 0.35)), d.scale(len), cam, 0.16f, 0.02f, i % 3 == 0 ? 0xFFFFFF : 0xFFC24A, 0.75f * fade, 0f);
		}
	}

	private void meteor(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, float pt) {
		float grown = a.size(), s = 0.35f + grown * 1.25f;
		Vec3 f = Vec3.directionFromRotation(a.getXRot(), a.getYRot());
		pose.pushPose();
		pose.mulPose(Axis.of(new org.joml.Vector3f(0.6f, 0.3f, 0.74f)).rotationDegrees(age * 17f));
		for (int i = 0; i < 4; i++) { // a lump of glowing rock, not a cube
			pose.pushPose();
			float k = i == 0 ? 1f : 0.72f;
			pose.mulPose(Axis.XP.rotationDegrees(i * 47f));
			pose.mulPose(Axis.ZP.rotationDegrees(i * 71f));
			pose.scale(s * k, s * k, s * k);
			pose.translate(-0.5f + (i == 0 ? 0f : 0.28f), -0.5f, -0.5f);
			Minecraft.getInstance().getBlockRenderer().renderSingleBlock((i % 2 == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE).defaultBlockState(), pose, buffers,
					i % 2 == 0 ? LightTexture.FULL_BRIGHT : LightTexture.pack(10, 10), OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		pose.popPose();
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		SentryAgeDraw.puff(g, last.pose(), Vec3.ZERO, cam, s * 1.7, 0xFF7A1E, 0.7f);
		Vec3 up = Math.abs(f.y) > 0.9 ? X : Y, u = f.cross(up).normalize(), v = u.cross(f);
		for (int i = 0; i < 9; i++) { // the fire it drags
			double t = i * Math.PI * 2 / 9 + age * 0.3, w = s * 0.42, len = (1.6 + SentryAgeDraw.rnd((int) (age / 2), i) * 1.6) * (0.6 + grown * 1.6);
			Vec3 o = u.scale(Math.cos(t) * w).add(v.scale(Math.sin(t) * w));
			BeamDraw.segment(g, last, o, o.scale(0.3).subtract(f.scale(len)), cam, s * 0.24f, 0.01f, i % 3 == 0 ? 0xFFE08A : 0xFF6A1A, 0.75f, 0f);
		}
	}

	/** The meteor going off: a white heart, a ball of fire, a ring along the ground and glowing rock thrown out. */
	private void burst(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age) {
		float k = Mth.clamp(age / 16f, 0f, 1f), fade = (1 - k) * (1 - k);
		double full = a.size(), r = full * (1 - Math.pow(1 - k, 3));
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		Matrix4f m = last.pose();
		SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, 0.8 + r * 1.1, 0xFF7A1E, 0.85f * fade);
		SentryAgeDraw.puff(g, m, Vec3.ZERO, cam, 0.5 + r * 0.55, 0xFFF0B8, fade);
		SentryAgeDraw.ball(g, m, Vec3.ZERO, r * 0.8, 8, 16, 0xFF5A14, 0.3f * fade);
		SentryAgeDraw.ring(g, m, new Vec3(0, -0.7, 0), X, Z, r * 0.75, r * 1.1, 32, 0, 0xFF5A14, 0f, 0xFFD070, 0.9f * fade);
		SentryAgeDraw.ring(g, m, new Vec3(0, -0.7, 0), X, Z, r * 1.1, r * 1.2, 32, 0, 0xFFD070, 0.9f * fade, 0xFF5A14, 0f);
		for (int i = 0; i < 18; i++) { // rock and fire, up and out, falling back
			double t = i * 2.399 + a.getId(), out = full * (0.7 + 0.8 * SentryAgeDraw.rnd(a.getId(), i)), up = 1.2 + 2.6 * SentryAgeDraw.rnd(a.getId(), i + 40);
			Vec3 now = flung(t, out, up, k), was = flung(t, out, up, Math.max(0f, k - 0.13f));
			BeamDraw.segment(g, last, was, now, cam, 0.02f, 0.13f, i % 3 == 0 ? 0xFFE9A0 : 0xFF7A1E, 0f, 0.95f * (1 - k));
		}
	}

	private static Vec3 flung(double turn, double out, double up, float k) {
		return new Vec3(Math.cos(turn) * out * k, up * 4 * k * (1.1 - k) - 0.3, Math.sin(turn) * out * k);
	}

	// ---- the Legion Command

	private static void bolt(VertexConsumer g, PoseStack.Pose last, Vec3 a, Vec3 b, Vec3 cam, int rgb, float alpha) {
		BeamDraw.segment(g, last, a, b, cam, 0.07f, 0.05f, rgb, 0.6f * alpha, 0.4f * alpha);
		BeamDraw.segment(g, last, a, b, cam, 0.022f, 0.018f, 0xFFFFFF, alpha, alpha);
	}

	private void swarm(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, Vec3 cam, float age, float pt, int light) {
		Entity owner = a.level().getEntity(a.ownerEntityId()), target = a.level().getEntity(a.targetEntityId());
		Vec3 o = owner == null ? Vec3.ZERO : owner.getPosition(pt).subtract(at);
		float in = Mth.clamp(age / 12f, 0f, 1f), out = Mth.clamp((a.life() - age) / 10f, 0f, 1f), k = Math.min(in, out);
		Vec3 aim = target == null ? null : target.getPosition(pt).add(0, target.getBbHeight() * 0.5, 0).subtract(at);
		boolean mine = owner == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		for (int i = 0; i < EraThreeArsenal.SWARM_DRONES; i++) {
			Vec3 spot = ArsenalEntity.swarmSpot(i, age).scale(k).add(0, 1.3 * (1 - k), 0).add(o); // out of the back racks and home again
			Vec3 to = aim != null ? aim.subtract(spot) : ArsenalEntity.swarmSpot(i, age + 2).subtract(ArsenalEntity.swarmSpot(i, age));
			float turn = (float) Math.toDegrees(Mth.atan2(to.x, to.z));
			pose.pushPose();
			pose.translate(spot.x, spot.y, spot.z);
			pose.mulPose(Axis.YP.rotationDegrees(turn));
			Vec3 local = cam.subtract(spot).yRot((float) Math.toRadians(-turn));
			drone(pose, buffers, local, age + i * 3, mine ? 0.42f : 0.55f, 0xA3161F, 0xE0B040, 0xF2FBFF, light);
			pose.popPose();
		}
		float since = age - a.shotAt;
		if (aim != null && a.shotAt >= 0 && since < 3f) {
			Vec3 from = ArsenalEntity.swarmSpot(Math.floorMod(a.count() - 1, EraThreeArsenal.SWARM_DRONES), age).add(o);
			bolt(buffers.getBuffer(RenderType.lightning()), pose.last(), from, aim, cam, 0x9FE0FF, 1f - since / 3f);
		}
	}

	private void strike(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float age, int light) {
		Vec3 f = a.along(), u = new Vec3(-f.z, 0, f.x);
		double half = EraThreeArsenal.STRIKE_LENGTH / 2;
		float run = age - EraThreeArsenal.STRIKE_WARN_TICKS;
		Vec3 at = a.getPosition(1f);
		Vec3 fly = a.flier(age).subtract(at), next = a.flier(age + 1).subtract(at);
		boolean drones = a.count() == 0;
		if (drones && run > -2f) {
			for (int i = 0; i < 2; i++) {
				Vec3 p = fly.add(u.scale(i == 0 ? 1.5 : -1.5));
				pose.pushPose();
				pose.translate(p.x, p.y, p.z);
				float turn = (float) Math.toDegrees(Mth.atan2(f.x, f.z));
				pose.mulPose(Axis.YP.rotationDegrees(turn));
				pose.mulPose(Axis.XP.rotationDegrees(14f));
				drone(pose, buffers, cam.subtract(p).yRot((float) Math.toRadians(-turn)), age, 1.7f, 0xA3161F, 0xE0B040, 0xF2FBFF, light);
				pose.popPose();
			}
		}
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		PoseStack.Pose last = pose.last();
		Matrix4f m = last.pose();
		double lift = 0.12;
		if (run < EraThreeArsenal.STRIKE_RUN_TICKS * 0.7f) { // the line it will rake: two rails and arrows running down it
			float alpha = Mth.clamp(age / 5f, 0f, 1f) * (0.65f + 0.35f * Mth.sin(age * 0.9f));
			for (int s = -1; s <= 1; s += 2) {
				Vec3 e = u.scale(s * EraThreeArsenal.STRIKE_RADIUS * 0.7).add(0, lift, 0);
				BeamDraw.segment(g, last, e.add(f.scale(-half)), e.add(f.scale(half)), cam, 0.06f, 0.06f, 0xFF4A3A, 0.8f * alpha, 0.8f * alpha);
			}
			for (int i = 0; i < 6; i++) {
				double k = -half + ((i / 6.0 + age * 0.03) % 1.0) * half * 2;
				Vec3 tip = f.scale(k + 0.7).add(0, lift, 0);
				BeamDraw.segment(g, last, tip, f.scale(k).add(u.scale(1.1)).add(0, lift, 0), cam, 0.06f, 0.06f, 0xFFB46A, 0.7f * alpha, 0.2f * alpha);
				BeamDraw.segment(g, last, tip, f.scale(k).add(u.scale(-1.1)).add(0, lift, 0), cam, 0.06f, 0.06f, 0xFFB46A, 0.7f * alpha, 0.2f * alpha);
			}
		}
		double over = fly.dot(f);
		if (run >= 0f && Math.abs(over) < half + 1.5) { // rounds going down
			for (int i = 0; i < 4; i++) {
				double k = (age * 0.55 + i * 0.25) % 1.0;
				Vec3 from = fly.add(u.scale(i % 2 == 0 ? 1.0 : -1.0)), to = f.scale(over + 1.0).add(u.scale(i % 2 == 0 ? 0.5 : -0.5));
				Vec3 d = to.subtract(from);
				bolt(g, last, from.add(d.scale(k)), from.add(d.scale(Math.min(1, k + 0.22))), cam, 0xFFC24A, 1f);
			}
		}
		if (run > -2f && next.distanceToSqr(fly) > 1.0e-4) { // its wake
			Vec3 back = fly.subtract(next).normalize();
			for (int s = -1; s <= 1; s += 2) {
				Vec3 e = fly.add(u.scale(s * (drones ? 1.5 : 0.25)));
				BeamDraw.segment(g, last, e, e.add(back.scale(5)), cam, 0.14f, 0.01f, 0xBFE8FF, 0.6f, 0f);
			}
		}
	}

	@Override
	public ResourceLocation getTextureLocation(ArsenalEntity a) {
		return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
	}
}
