package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk6FlareBurst;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk7MagneticCrush;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk8AsteroidThrow;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk9LavaGeyser;
import com.projecthero.mod.network.EraTwoSneakCPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the Mk VI-IX Sneak+C attacks in the world: the fan of flares, the magnet's field lines and filings, the torn-up rock in
 * its gravity hold, the cracking ground and the lava column. Drawn from the server's beats ({@link EraTwoSneakCPayload}); nothing here
 * is an entity or a block.
 */
public final class EraTwoSneakCFx {
	private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);
	private static final int ICE = 0xBFE6FF, STEEL = 0x596273;
	private static final int VIOLET = 0xA05CFF, PALE = 0xEBDCFF;
	private static final int DEEP = 0xD83A08, FIRE = 0xFF7A18, YOLK = 0xFFD050, PINK = 0xFF4A66;

	private static final class Fx {
		final int kind, owner, data, life, seed;
		final long born;
		Vec3 a, b;

		Fx(EraTwoSneakCPayload p, long born, int life) {
			this.kind = p.kind();
			this.owner = p.playerId();
			this.data = p.data();
			this.a = p.a();
			this.b = p.b();
			this.born = born;
			this.life = life;
			this.seed = (int) (born * 31 + owner);
		}
	}

	private static final List<Fx> LIVE = new ArrayList<>();
	private static ClientLevel seenIn;

	private EraTwoSneakCFx() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(EraTwoSneakCPayload.TYPE, (payload, context) -> context.client().execute(() -> add(payload)));
		WorldRenderEvents.AFTER_ENTITIES.register(EraTwoSneakCFx::render);
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			LIVE.clear();
			seenIn = null;
		});
	}

	private static void drop(int owner, int... kinds) {
		LIVE.removeIf(f -> {
			for (int k : kinds) {
				if (f.owner == owner && f.kind == k) {
					return true;
				}
			}
			return false;
		});
	}

	private static void add(EraTwoSneakCPayload p) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		if (seenIn != level) {
			LIVE.clear();
			seenIn = level;
		}
		int life = switch (p.kind()) {
			case EraTwoSneakCPayload.FLARES -> Mk6FlareBurst.DECOY_TICKS + 14;
			case EraTwoSneakCPayload.DECOYED -> 8;
			case EraTwoSneakCPayload.MAGNET -> Mk7MagneticCrush.PULL_TICKS + 4;
			case EraTwoSneakCPayload.CRUSH -> 16;
			case EraTwoSneakCPayload.RIP -> Mk8AsteroidThrow.HURL_TICK + 4;
			case EraTwoSneakCPayload.HURL -> (int) (Mk8AsteroidThrow.RANGE / Mk8AsteroidThrow.SPEED) + 3;
			case EraTwoSneakCPayload.SHATTER -> 30;
			case EraTwoSneakCPayload.CRACK -> Mk9LavaGeyser.ERUPT_TICK + 4;
			case EraTwoSneakCPayload.ERUPT -> 46;
			default -> 0;
		};
		switch (p.kind()) {
			case EraTwoSneakCPayload.STOP -> drop(p.playerId(), EraTwoSneakCPayload.FLARES, EraTwoSneakCPayload.MAGNET, EraTwoSneakCPayload.RIP, EraTwoSneakCPayload.HURL, EraTwoSneakCPayload.CRACK);
			case EraTwoSneakCPayload.CRUSH -> drop(p.playerId(), EraTwoSneakCPayload.MAGNET);
			case EraTwoSneakCPayload.HURL -> drop(p.playerId(), EraTwoSneakCPayload.RIP);
			case EraTwoSneakCPayload.SHATTER -> drop(p.playerId(), EraTwoSneakCPayload.HURL);
			case EraTwoSneakCPayload.ERUPT -> drop(p.playerId(), EraTwoSneakCPayload.CRACK);
			case EraTwoSneakCPayload.CRACK_MOVE -> {
				for (Fx f : LIVE) {
					if (f.owner == p.playerId() && f.kind == EraTwoSneakCPayload.CRACK) {
						f.a = p.a();
					}
				}
			}
			default -> {
			}
		}
		if (life > 0) {
			LIVE.add(new Fx(p, level.getGameTime(), life));
		}
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (LIVE.isEmpty() || mc.level == null || mc.level != seenIn || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		long time = mc.level.getGameTime();
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		LIVE.removeIf(f -> time - f.born > f.life || time < f.born - 5);
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		MultiBufferSource buffers = ctx.consumers();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		for (Fx f : LIVE) { // the solid pieces
			float age = Math.max(0f, time - f.born + pt);
			switch (f.kind) {
				case EraTwoSneakCPayload.RIP, EraTwoSneakCPayload.HURL -> rock(mc, f, age, pt, pose, buffers);
				case EraTwoSneakCPayload.SHATTER -> rubble(mc, f, age, pose, buffers);
				default -> {
				}
			}
		}
		for (int pass = 0; pass < 2; pass++) { // then everything see-through, then everything that glows
			boolean glow = pass == 1;
			VertexConsumer vc = buffers.getBuffer(glow ? RenderType.lightning() : RenderType.debugQuads());
			PoseStack.Pose last = pose.last();
			for (Fx f : LIVE) {
				float age = Math.max(0f, time - f.born + pt);
				switch (f.kind) {
					case EraTwoSneakCPayload.FLARES -> flares(f, age, vc, glow, last, cam);
					case EraTwoSneakCPayload.DECOYED -> decoyed(f, age, vc, glow, last, cam);
					case EraTwoSneakCPayload.MAGNET -> magnet(mc, f, age, pt, vc, glow, last, cam);
					case EraTwoSneakCPayload.CRUSH -> crush(f, age, vc, glow, last, cam);
					case EraTwoSneakCPayload.RIP, EraTwoSneakCPayload.HURL -> gravity(mc, f, age, pt, vc, glow, last, cam);
					case EraTwoSneakCPayload.SHATTER -> shatter(f, age, vc, glow, last, cam);
					case EraTwoSneakCPayload.CRACK -> crack(f, age, vc, glow, last, cam);
					case EraTwoSneakCPayload.ERUPT -> erupt(f, age, vc, glow, last, cam);
					default -> {
					}
				}
			}
		}
		pose.popPose();
	}

	private static float rnd(Fx f, int i) {
		return SentryAgeDraw.rnd(f.seed, i);
	}

	private static float out(Fx f, float age, float over) {
		return Mth.clamp((f.life - age) / over, 0f, 1f);
	}

	/** 1 from {@code full} blocks away, less nearer: a glow at the wearer's own hand must not white out their first-person view. */
	private static float near(Vec3 cam, Vec3 at, double full) {
		return Mth.clamp((float) (cam.distanceTo(at) / full), 0.12f, 1f);
	}

	/** The wearer's right palm (or, {@code up}, held high), wherever they are looking. */
	private static Vec3 palm(Minecraft mc, Fx f, float pt, double up) {
		if (!(mc.level.getEntity(f.owner) instanceof Player p)) {
			return null;
		}
		Vec3 look = Vec3.directionFromRotation(0f, p.getViewYRot(pt)), right = look.cross(Y);
		return p.getPosition(pt).add(0, p.getBbHeight() * 0.72 + up, 0).add(look.scale(0.55)).add(right.scale(0.38));
	}

	// ---- Mk VI: the flares

	private static void flares(Fx f, float age, VertexConsumer vc, boolean glow, PoseStack.Pose last, Vec3 cam) {
		Matrix4f m = last.pose();
		float fade = out(f, age, 14f), yaw = (float) f.b.x;
		for (int i = 0; i < Mk6FlareBurst.FLARES; i++) {
			Vec3 at = floor(Mk6FlareBurst.flare(i, age, f.a, yaw), f.b.y);
			if (glow) {
				float flick = 0.8f + 0.2f * Mth.sin(age * 2.3f + i * 1.9f);
				Vec3 tail = at;
				for (int k = 1; k <= 5; k++) { // the burning streak behind it
					float t = Math.max(0f, age - k * 0.9f);
					Vec3 next = floor(Mk6FlareBurst.flare(i, t, f.a, yaw), f.b.y);
					BeamDraw.segment(vc, last, tail, next, cam, 0.10f * (6 - k) / 5f, 0.10f * (5 - k) / 5f, k < 3 ? 0xFFC468 : 0xFF6A1C, fade * (6 - k) / 5f, fade * (5 - k) / 5f);
					tail = next;
				}
				SentryAgeDraw.puff(vc, m, at, cam, 0.62 * flick, 0xFF7A28, 0.55f * fade);
				SentryAgeDraw.puff(vc, m, at, cam, 0.24 * flick, 0xFFF4D0, fade);
				for (int k = 0; k < 4; k++) { // the glare
					double a = k * Math.PI / 4 + i;
					Vec3 n = cam.subtract(at).normalize(), u = n.cross(Y).normalize(), v = u.cross(n), d = u.scale(Math.cos(a)).add(v.scale(Math.sin(a))).scale(0.42 * flick);
					BeamDraw.segment(vc, last, at.subtract(d), at.add(d), cam, 0.015f, 0.015f, 0xFFE2A0, 0.6f * fade, 0.6f * fade);
				}
			} else {
				for (int k = 0; k < 6; k++) { // smoke hangs where it has been
					float t = age - 3f - k * 3.2f;
					if (t > 0) {
						Vec3 s = floor(Mk6FlareBurst.flare(i, t, f.a, yaw), f.b.y).add(0, 0.05 * (age - t), 0);
						s = s.add(s.subtract(cam).normalize().scale(1.2)); // behind its flare from here, so it never cuts one in half
						SentryAgeDraw.puff(vc, m, s, cam, 0.16 + 0.035 * (age - t), 0x8C8782, 0.26f * fade * (1f - k / 6f));
					}
				}
			}
		}
		if (glow && age < 7f) { // the pop itself, off the back
			SentryAgeDraw.puff(vc, m, f.a, cam, 0.8 + age * 0.35, 0xFFB050, 0.8f * (1f - age / 7f));
			ring(vc, m, f.a.subtract(0, 0.6, 0), 0.6 + age * 0.85, 0.35, 0xFF8A30, 0.6f * (1f - age / 7f));
		}
	}

	private static Vec3 floor(Vec3 v, double y) {
		return v.y < y + 0.12 ? new Vec3(v.x, y + 0.12, v.z) : v;
	}

	private static void decoyed(Fx f, float age, VertexConsumer vc, boolean glow, PoseStack.Pose last, Vec3 cam) {
		if (glow) {
			float k = 1f - age / f.life;
			SentryAgeDraw.puff(vc, last.pose(), f.a, cam, 0.3 + age * 0.08, 0xFFD890, 0.8f * k);
			BeamDraw.segment(vc, last, f.a, f.a.add(f.b.scale(1.5)), cam, 0.05f * k, 0f, 0xFFB860, 0.8f * k, 0f);
		}
	}

	/** A flat glowing ring, {@code r} out and {@code w} wide, fading to its rim. */
	private static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, double r, double w, int rgb, float alpha) {
		SentryAgeDraw.ring(vc, m, c, X, Z, Math.max(0, r - w), r, 40, 0, rgb, 0f, rgb, alpha);
		SentryAgeDraw.ring(vc, m, c, X, Z, r, r + w * 0.4, 40, 0, rgb, alpha, rgb, 0f);
	}

	// ---- Mk VII: the magnet

	private static void magnet(Minecraft mc, Fx f, float age, float pt, VertexConsumer vc, boolean glow, PoseStack.Pose last, Vec3 cam) {
		Vec3 hand = palm(mc, f, pt, 0.35);
		if (hand == null) {
			return;
		}
		Matrix4f m = last.pose();
		float in = Mth.clamp(age / 4f, 0f, 1f), k = Mth.clamp(age / f.data, 0f, 1f);
		Vec3 axis = f.a.subtract(hand);
		double len = Math.max(0.5, axis.length());
		axis = axis.scale(1 / len);
		Vec3 u = axis.cross(Y);
		u = u.lengthSqr() < 1.0e-4 ? X : u.normalize();
		Vec3 v = u.cross(axis);
		if (glow) {
			for (int i = 0; i < 10; i++) { // field lines bowing out from the palm to the clump, running inwards
				double a = i * Math.PI * 2 / 10 + age * 0.05, bow = (1.1 + 0.5 * (i % 3)) * (1.15 - 0.55 * k);
				Vec3 way = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
				Vec3 from = hand;
				for (int s = 1; s <= 12; s++) {
					double t = s / 12.0;
					Vec3 to = hand.add(axis.scale(len * t)).add(way.scale(Math.sin(Math.PI * t) * bow));
					float run = 0.25f + 0.75f * (float) Math.pow(0.5 + 0.5 * Math.sin(t * 9 + age * 0.9 + i), 3);
					float thin = near(cam, from, 3);
					BeamDraw.segment(vc, last, from, to, cam, 0.022f * thin, 0.022f * thin, ICE, in * run, in * run);
					from = to;
				}
			}
			for (int i = 0; i < 3; i++) { // hoops closing on the clump
				float p = (age / 9f + i / 3f) % 1f;
				double r = 3.4 * (1 - p) + 0.4;
				SentryAgeDraw.ring(vc, m, f.a, u.scale(Math.cos(i)).add(axis.scale(Math.sin(i))), v, r, r + 0.10, 36, 0, 0xFFFFFF, in * p * 0.8f, ICE, 0f);
			}
			float own = near(cam, hand, 3);
			SentryAgeDraw.puff(vc, m, hand, cam, (0.30 + 0.05 * Mth.sin(age * 2f)) * own, 0xE8F8FF, 0.85f * in);
			SentryAgeDraw.puff(vc, m, f.a, cam, 0.5 + 0.5 * k, ICE, 0.35f * k);
		} else {
			for (int i = 0; i < 70; i++) { // iron filings streaming in
				float p = (age / 12f + rnd(f, i * 4)) % 1f;
				double a = rnd(f, i * 4 + 1) * Math.PI * 2 + p * 2.4, el = (rnd(f, i * 4 + 2) - 0.35) * 2.2, r = 4.2 * (1 - p) * (1 - p) + 0.35;
				Vec3 c = f.a.add(Math.cos(a) * r, el * r * 0.45, Math.sin(a) * r), in2 = f.a.subtract(c).normalize().scale(0.10 + 0.12 * p);
				BeamDraw.segment(vc, last, c.subtract(in2), c.add(in2), cam, 0.022f, 0.012f, i % 4 == 0 ? 0xAEB8C8 : STEEL, in * 0.95f, in * 0.95f);
			}
		}
	}

	private static void crush(Fx f, float age, VertexConsumer vc, boolean glow, PoseStack.Pose last, Vec3 cam) {
		Matrix4f m = last.pose();
		float k = age / f.life, fade = 1f - k;
		if (glow) {
			float shut = Mth.clamp(age / 2.5f, 0f, 1f);
			if (shut < 1f) { // the hoops slam shut
				for (int i = 0; i < 3; i++) {
					double r = 1.9 * (1 - shut) + 0.2;
					SentryAgeDraw.ring(vc, m, f.a, i == 0 ? X : Y, i == 2 ? X : Z, r, r + 0.22, 36, 0, 0xFFFFFF, 1f, ICE, 0.2f);
				}
			}
			SentryAgeDraw.puff(vc, m, f.a, cam, 1.7 * (1 - k * 0.6), 0xF4FBFF, fade * fade);
			for (int i = 0; i < 3; i++) {
				double r = 0.5 + 3.6 * (1 - Math.pow(1 - k, 2.4));
				SentryAgeDraw.ring(vc, m, f.a, i == 0 ? X : Y, i == 2 ? X : Z, r * 0.9, r, 40, 0, ICE, 0f, 0xFFFFFF, 0.6f * fade);
			}
			for (int i = 0; i < 26; i++) { // sparks
				Vec3 d = dir(f, i);
				double r0 = 0.4 + 3.2 * k * (0.5 + rnd(f, i + 90)), r1 = r0 + 0.5 * fade;
				Vec3 sag = new Vec3(0, -1.6 * k * k, 0);
				BeamDraw.segment(vc, last, f.a.add(d.scale(r0)).add(sag), f.a.add(d.scale(r1)).add(sag), cam, 0.008f, 0.028f, i % 3 == 0 ? 0xFFE6A8 : 0xFFFFFF, fade, fade);
			}
		} else {
			for (int i = 0; i < 40; i++) { // the filings let go and drop
				Vec3 d = dir(f, i + 40);
				Vec3 c = f.a.add(d.scale(0.4 + 2.2 * k)).add(0, -3.2 * k * k, 0);
				BeamDraw.segment(vc, last, c.subtract(d.scale(0.06)), c.add(d.scale(0.06)), cam, 0.022f, 0.022f, STEEL, fade, fade);
			}
		}
	}

	private static Vec3 dir(Fx f, int i) {
		double a = rnd(f, i * 5 + 3) * Math.PI * 2, y = rnd(f, i * 5 + 4) * 2 - 1, h = Math.sqrt(1 - y * y);
		return new Vec3(Math.cos(a) * h, y, Math.sin(a) * h);
	}

	// ---- Mk VIII: the asteroid

	/** Offset (from the middle), size, turn, tilt. */
	private static final float[][] ROCK = { { 0, 0, 0, 1.0f, 8, 5 }, { 0.5f, 0.18f, 0.12f, 0.68f, -20, 14 }, { -0.48f, 0.1f, -0.2f, 0.72f, 28, -10 }, { 0.08f, 0.3f, 0.52f, 0.62f, -35, -12 },
			{ -0.12f, 0.12f, -0.56f, 0.66f, 14, 18 }, { 0.22f, -0.5f, -0.1f, 0.66f, 40, -16 }, { -0.3f, -0.42f, 0.24f, 0.58f, -12, 24 }, { 0.04f, -0.82f, 0.05f, 0.4f, 30, 30 } };

	/** Where the rock is now (null when its wearer is out of sight). */
	private static Vec3 rockAt(Minecraft mc, Fx f, float age, float pt) {
		if (f.kind == EraTwoSneakCPayload.HURL) {
			return f.a.add(f.b.scale(age));
		}
		if (!(mc.level.getEntity(f.owner) instanceof Player p)) {
			return null;
		}
		Vec3 over = Mk8AsteroidThrow.hold(p.getPosition(pt), p.getViewYRot(pt), p.getBbHeight());
		float k = EraTwoSneakCPose.ease(age / Mk8AsteroidThrow.RISE_TICKS);
		return f.a.add(0, -0.45, 0).lerp(over, k).add(0, 0.05 * Math.sin(age * 0.5) * k, 0);
	}

	private static void rock(Minecraft mc, Fx f, float age, float pt, PoseStack pose, MultiBufferSource buffers) {
		Vec3 at = rockAt(mc, f, age, pt);
		if (at == null) {
			return;
		}
		boolean thrown = f.kind == EraTwoSneakCPayload.HURL;
		pose.pushPose();
		pose.translate(at.x, at.y, at.z);
		pose.mulPose(Axis.YP.rotationDegrees(thrown ? age * 9f + 60f : age * 3.4f));
		pose.mulPose(Axis.XP.rotationDegrees(thrown ? age * 24f : Mth.sin(age * 0.3f) * 6f));
		BlockState block = Block.stateById(f.data);
		int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(at.add(0, 0.6, 0)));
		for (float[] r : ROCK) {
			piece(mc, block, r[0], r[1], r[2], r[3], r[4], r[5], pose, buffers, light);
		}
		pose.popPose();
	}

	private static void piece(Minecraft mc, BlockState block, float x, float y, float z, float size, float yaw, float pitch, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.translate(x, y, z);
		pose.mulPose(Axis.YP.rotationDegrees(yaw));
		pose.mulPose(Axis.XP.rotationDegrees(pitch));
		pose.scale(size, size, size);
		pose.translate(-0.5, -0.5, -0.5);
		mc.getBlockRenderer().renderSingleBlock(block, pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	/** The purple-white hold round it. */
	private static void gravity(Minecraft mc, Fx f, float age, float pt, VertexConsumer vc, boolean glow, PoseStack.Pose last, Vec3 cam) {
		Vec3 at = rockAt(mc, f, age, pt);
		if (at == null) {
			return;
		}
		Matrix4f m = last.pose();
		boolean thrown = f.kind == EraTwoSneakCPayload.HURL;
		float in = thrown ? 1f : Mth.clamp(age / 5f, 0f, 1f), own = near(cam, at, 5);
		if (!glow) {
			SentryAgeDraw.puff(vc, m, at, cam, 1.7, VIOLET, 0.20f * in * own);
			return;
		}
		SentryAgeDraw.puff(vc, m, at, cam, 1.55 + 0.08 * Math.sin(age * 0.9), VIOLET, 0.34f * in * own);
		for (int i = 0; i < 3; i++) { // tilted orbits
			double tilt = 0.5 + i * 1.05, spin = age * (0.10 + 0.03 * i);
			Vec3 u = new Vec3(Math.cos(spin), 0, Math.sin(spin)), side = new Vec3(-u.z, 0, u.x);
			Vec3 v = side.scale(Math.cos(tilt)).add(Y.scale(Math.sin(tilt)));
			double r = 1.25 + 0.12 * i;
			SentryAgeDraw.ring(vc, m, at, u, v, r, r + 0.07 * own, 40, 0, PALE, 0.85f * in, VIOLET, 0f);
			double a = age * 0.45 + i * 2.1;
			SentryAgeDraw.puff(vc, m, at.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r)), cam, 0.16 * own, 0xFFFFFF, 0.9f * in);
		}
		if (thrown) { // the wake
			Vec3 way = f.b.normalize();
			double back = Math.min(age * f.b.length(), 5);
			BeamDraw.segment(vc, last, at, at.subtract(way.scale(back)), cam, 1.0f, 0.1f, VIOLET, 0.45f, 0f);
			BeamDraw.segment(vc, last, at, at.subtract(way.scale(back * 0.8)), cam, 0.4f, 0f, PALE, 0.6f, 0f);
			return;
		}
		Vec3 hand = palm(mc, f, pt, 0.25 + 0.55 * EraTwoSneakCPose.ease(age / Mk8AsteroidThrow.RISE_TICKS));
		if (hand != null) { // held by threads of it from the hand
			for (int i = 0; i < 4; i++) {
				Vec3 from = hand;
				for (int s = 1; s <= 7; s++) {
					double t = s / 7.0, wob = Math.sin(Math.PI * t) * 0.22;
					int h = (int) (age / 1.5f) * 17 + i * 40 + s;
					Vec3 to = hand.lerp(at, t).add((rnd(f, h) - 0.5) * 2 * wob, (rnd(f, h + 7) - 0.5) * 2 * wob, (rnd(f, h + 13) - 0.5) * 2 * wob);
					BeamDraw.segment(vc, last, from, to, cam, 0.03f * near(cam, from, 3), 0.02f * near(cam, to, 3), i % 2 == 0 ? PALE : VIOLET, 0.8f * in, 0.8f * in);
					from = to;
				}
			}
			SentryAgeDraw.puff(vc, m, hand, cam, 0.28 * near(cam, hand, 3), PALE, 0.8f * in);
		}
		float left = Mth.clamp(1f - age / 14f, 0f, 1f);
		ring(vc, m, f.a.add(0, 0.05, 0), 1.0 + 0.08 * age, 0.5, VIOLET, 0.7f * left * in); // where it came out
	}

	private static void rubble(Minecraft mc, Fx f, float age, PoseStack pose, MultiBufferSource buffers) {
		BlockState block = Block.stateById(f.data);
		int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(f.a.add(0, 0.5, 0).subtract(f.b.scale(0.5))));
		float shrink = Mth.clamp((f.life - age) / 10f, 0f, 1f);
		for (int i = 0; i < 16; i++) {
			Vec3 v = dir(f, i).scale(0.12 + 0.13 * rnd(f, i + 300)).add(f.b.scale(-0.05)).add(0, 0.17, 0);
			Vec3 c = f.a.add(v.scale(age)).add(0, -0.016 * age * age, 0);
			float size = (0.18f + 0.30f * rnd(f, i + 330)) * shrink;
			pose.pushPose();
			pose.translate(c.x, c.y, c.z);
			pose.mulPose(Axis.YP.rotationDegrees(age * (9 + i)));
			piece(mc, block, 0, 0, 0, size, i * 40, age * (14 + i), pose, buffers, light);
			pose.popPose();
		}
	}

	private static void shatter(Fx f, float age, VertexConsumer vc, boolean glow, PoseStack.Pose last, Vec3 cam) {
		float k = Mth.clamp(age / 13f, 0f, 1f), fade = 1f - k;
		if (fade <= 0f) {
			return;
		}
		Matrix4f m = last.pose();
		double r = 0.6 + Mk8AsteroidThrow.SPLASH_RADIUS * (1 - Math.pow(1 - k, 2.5));
		if (!glow) {
			for (int i = 0; i < 12; i++) {
				SentryAgeDraw.puff(vc, m, f.a.add(dir(f, i + 60).scale(r * 0.7)), cam, 0.5 + k, 0x9A948C, 0.4f * fade);
			}
			return;
		}
		SentryAgeDraw.puff(vc, m, f.a, cam, 1.4 + k * 1.6, VIOLET, 0.75f * fade);
		SentryAgeDraw.puff(vc, m, f.a, cam, 0.9 * fade + 0.2, 0xFFFFFF, fade);
		SentryAgeDraw.ring(vc, m, f.a, X, Z, r * 0.82, r, 44, 0, VIOLET, 0f, PALE, 0.8f * fade);
		SentryAgeDraw.ring(vc, m, f.a, X.add(Y.scale(0.6)).normalize(), Z, r * 0.7, r * 0.8, 44, 0, VIOLET, 0f, PALE, 0.5f * fade);
	}

	// ---- Mk IX: the geyser

	private static void crack(Fx f, float age, VertexConsumer vc, boolean glow, PoseStack.Pose last, Vec3 cam) {
		float heat = Mth.clamp(age / Mk9LavaGeyser.ERUPT_TICK, 0f, 1f);
		cracks(f, vc, glow, last.pose(), EraTwoSneakCPose.ease(age / 9f), heat, 1f);
		if (glow) {
			Matrix4f m = last.pose();
			float beat = 0.6f + 0.4f * Mth.sin(age * (0.5f + heat));
			ring(vc, m, f.a.add(0, 0.05, 0), Mk9LavaGeyser.RADIUS, 0.22, PINK, 0.75f * beat * Mth.clamp(age / 5f, 0f, 1f)); // the suit's own energy marks the edge
			SentryAgeDraw.puff(vc, m, f.a.add(0, 0.15, 0), cam, 0.5 + 1.1 * heat, FIRE, 0.7f * heat);
			if (heat > 0.6f) { // it bulges
				float b = (heat - 0.6f) / 0.4f;
				SentryAgeDraw.ball(vc, m, f.a.subtract(0, 0.75 - 0.45 * b, 0), 0.95, 6, 14, YOLK, 0.45f * b);
			}
		}
	}

	/** Jagged glowing cracks running out from the middle, on charred ground. */
	private static void cracks(Fx f, VertexConsumer vc, boolean glow, Matrix4f m, float grown, float heat, float fade) {
		double y = f.a.y + 0.03;
		if (!glow) {
			SentryAgeDraw.ring(vc, m, new Vec3(f.a.x, y - 0.01, f.a.z), X, Z, 0, Mk9LavaGeyser.RADIUS * grown, 24, 0, 0x180A06, 0.75f * fade, 0x180A06, 0f);
		}
		for (int i = 0; i < 9; i++) {
			double a = i * Math.PI * 2 / 9 + rnd(f, i) * 0.4, len = Mk9LavaGeyser.RADIUS * (0.75 + 0.35 * rnd(f, i + 20)) * grown;
			Vec3 from = new Vec3(f.a.x, y, f.a.z);
			for (int s = 1; s <= 6; s++) {
				a += (rnd(f, i * 11 + s + 40) - 0.5) * 0.95;
				Vec3 to = from.add(Math.cos(a) * len / 6, 0, Math.sin(a) * len / 6);
				double w0 = (0.05 + 0.17 * heat) * (7 - s) / 6.0, w1 = (0.05 + 0.17 * heat) * (6 - s) / 6.0;
				strip(vc, m, from, to, glow ? w0 : w0 + 0.07, glow ? w1 : w1 + 0.06, glow ? SentryAgeDraw.mix(DEEP, YOLK, heat * (7 - s) / 6f) : 0x0C0503, (glow ? 0.95f : 0.85f) * fade);
				from = to;
			}
		}
	}

	/** A flat strip on the ground. */
	private static void strip(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, double wa, double wb, int rgb, float alpha) {
		Vec3 s = b.subtract(a).cross(Y);
		if (s.lengthSqr() < 1.0e-8) {
			return;
		}
		s = s.normalize();
		SentryAgeDraw.quad(vc, m, a.add(s.scale(wa)), a.subtract(s.scale(wa)), b.subtract(s.scale(wb)), b.add(s.scale(wb)), rgb, alpha);
	}

	private static void erupt(Fx f, float age, VertexConsumer vc, boolean glow, PoseStack.Pose last, Vec3 cam) {
		Matrix4f m = last.pose();
		cracks(f, vc, glow, m, 1f, Mth.clamp(1f - age / 34f, 0f, 1f), out(f, age, 16f));
		// up fast, a moment at full height, then it sinks back
		double h = Mk9LavaGeyser.HEIGHT * EraTwoSneakCPose.ease(age / 5f) * (1 - EraTwoSneakCPose.ease((age - 13f) / 12f));
		float body = Mth.clamp((26f - age) / 6f, 0f, 1f);
		if (h > 0.2 && body > 0f) {
			for (int i = 0; i < 30; i++) { // churning up the column
				float p = (rnd(f, i) + age * 0.085f) % 1f;
				double a = i * 2.4 + age * 0.35, r = (0.62 - 0.32 * p) * (0.4 + 0.6 * rnd(f, i + 30));
				Vec3 c = f.a.add(Math.cos(a) * r, p * h, Math.sin(a) * r);
				if (glow) {
					SentryAgeDraw.puff(vc, m, c, cam, 0.62 - 0.22 * p, SentryAgeDraw.mix(YOLK, DEEP, p), 0.7f * body);
				} else {
					SentryAgeDraw.puff(vc, m, c, cam, 0.9 - 0.3 * p, SentryAgeDraw.mix(FIRE, 0x8E1E06, p), 0.75f * body);
				}
			}
			Vec3 top = f.a.add(0, h, 0);
			BeamDraw.segment(vc, last, f.a, top, cam, glow ? 0.34f : 0.85f, glow ? 0.10f : 0.35f, glow ? 0xFFF0B0 : FIRE, 0.9f * body, 0.6f * body);
			for (int i = 0; i < 12; i++) { // the crown spilling over
				double a = i * Math.PI * 2 / 12 + rnd(f, i + 70), r = 0.35 + 0.55 * Math.abs(Math.sin(age * 0.3 + i));
				SentryAgeDraw.puff(vc, m, top.add(Math.cos(a) * r, 0.25 - r * 0.5, Math.sin(a) * r), cam, glow ? 0.34 : 0.5, glow ? YOLK : DEEP, 0.75f * body);
			}
		}
		for (int i = 0; i < 26; i++) { // globs flung out, gone where they land
			double a = rnd(f, i + 100) * Math.PI * 2, out = 0.05 + 0.13 * rnd(f, i + 130), up = 0.42 + 0.30 * rnd(f, i + 160);
			float t = age - 4f * rnd(f, i + 190);
			Vec3 c = glob(f.a, a, out, up, t), was = glob(f.a, a, out, up, t - 1.6f);
			if (t <= 0 || c.y < f.a.y) {
				continue;
			}
			if (glow) {
				BeamDraw.segment(vc, last, c, was, cam, 0.10f, 0.0f, FIRE, 0.9f, 0f);
				SentryAgeDraw.puff(vc, m, c, cam, 0.13, YOLK, 1f);
			} else {
				SentryAgeDraw.puff(vc, m, c, cam, 0.22, DEEP, 0.9f);
			}
		}
		if (glow && age < 12f) { // the suit's pink-red shock runs out along the ground
			float k = age / 12f;
			ring(vc, m, f.a.add(0, 0.08, 0), 0.8 + (Mk9LavaGeyser.RADIUS + 1.2) * (1 - (1 - k) * (1 - k)), 0.5, PINK, 1f - k);
		}
	}

	private static Vec3 glob(Vec3 c, double a, double out, double up, float t) {
		return c.add(Math.cos(a) * out * t, 0.3 + up * t - 0.026 * t * t, Math.sin(a) * out * t);
	}
}
