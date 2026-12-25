package com.projecthero.mod.client.ironman.sneakc;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.ability.era3.sneakc.EraThreeSneakC;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk11FortressFall;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk14WarpPunch;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk15TwinBeam;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.network.EraThreeSneakFxPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: what the Sentry Age suits' Sneak + C moves look like in the world, from {@link EraThreeSneakFxPayload}: the shield of light, the
 * dark blur and its slashes, the two portals with the fist in the far one, and the hologram with both beams. Suit models first, then every
 * glow, then every bright core (a batched buffer can only take one render type at a time, see {@link BeamDraw}).
 */
public final class EraThreeSneakVisuals {
	private record Fx(EraThreeSneakFxPayload p, ClientLevel level, long born) {
	}

	/** One wearer's hologram: when it stepped out, the last word from the server, and where the beams end (now and a tick ago). */
	private static final class Twin {
		int owner, side;
		ClientLevel level;
		long since, seen, lastFire = -100;
		Vec3 a, b, a0, b0;
	}

	private static final List<Fx> FX = new ArrayList<>();
	private static final List<Twin> TWINS = new ArrayList<>();
	private static final int LIGHT_BLUE = 0x5FD8FF, PALE = 0xE0FAFF, GOLD = 0xFFD27A, VIOLET = 0x9A6CFF, AMBER = 0xFFA040;
	private static final int HOLO_FADE = 6;
	private static final float CORE_NEARER = 0.994f;
	private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/entity/mutation/white.png");
	private static PlayerModel<AbstractClientPlayer> body;

	/** The shield's edge, point down, clockwise from the point: x, y in blocks. */
	private static final float[][] SHIELD = { { 0f, 0f }, { 1.3f, 1.1f }, { 2.2f, 2.6f }, { 2.6f, 4.4f }, { 2.6f, 6.4f }, { 1.4f, 6.7f }, { 0f, 7.1f },
			{ -1.4f, 6.7f }, { -2.6f, 6.4f }, { -2.6f, 4.4f }, { -2.2f, 2.6f }, { -1.3f, 1.1f } };

	private EraThreeSneakVisuals() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(EraThreeSneakFxPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			ClientLevel level = context.client().level;
			if (level == null) {
				return;
			}
			if (payload.kind() == EraThreeSneakC.FX_TWIN) {
				twin(payload, level);
				return;
			}
			if (FX.size() > 96) {
				FX.remove(0);
			}
			FX.add(new Fx(payload, level, level.getGameTime()));
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			FX.clear();
			TWINS.clear();
		});
		WorldRenderEvents.AFTER_ENTITIES.register(EraThreeSneakVisuals::render);
	}

	private static void twin(EraThreeSneakFxPayload f, ClientLevel level) {
		long now = level.getGameTime();
		Twin t = null;
		for (Twin o : TWINS) {
			if (o.owner == f.owner() && o.level == level && now - o.seen <= 4) {
				t = o;
			}
		}
		if (t == null) {
			t = new Twin();
			t.owner = f.owner();
			t.level = level;
			t.since = now;
			TWINS.add(t);
		}
		t.side = f.target();
		t.seen = now;
		if (f.ticks() > 0) {
			boolean on = now - t.lastFire <= 3;
			t.a0 = on ? t.a : f.a();
			t.b0 = on ? t.b : f.b();
			t.a = f.a();
			t.b = f.b();
			t.lastFire = now;
		}
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		long tick = mc.level.getGameTime();
		FX.removeIf(f -> f.level() != mc.level || tick - f.born() > f.p().ticks());
		TWINS.removeIf(t -> t.level != mc.level || tick - t.seen > HOLO_FADE + 2);
		if (FX.isEmpty() && TWINS.isEmpty()) {
			return;
		}
		MultiBufferSource buffers = ctx.consumers();
		Vec3 cam = ctx.camera().getPosition();
		float now = tick + pt;
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		for (Fx f : FX) {
			float age = now - f.born();
			if (f.p().kind() == EraThreeSneakC.FX_BLUR) {
				ghost(mc, pose, buffers, f.p(), age);
			} else if (f.p().kind() == EraThreeSneakC.FX_WARP) {
				farFist(mc, pose, buffers, f.p(), age, pt);
			}
		}
		for (Twin t : TWINS) {
			hologram(mc, pose, buffers, t, now, pt);
		}
		for (int pass = 0; pass < 2; pass++) {
			boolean glow = pass == 0;
			if (!glow) { // the cores a touch nearer the camera than their glow, in the same place on the screen: they never fight over a pixel
				pose.popPose();
				pose.pushPose();
				pose.scale(CORE_NEARER, CORE_NEARER, CORE_NEARER);
				pose.translate(-cam.x, -cam.y, -cam.z);
			}
			VertexConsumer vc = buffers.getBuffer(glow ? RenderType.debugQuads() : RenderType.lightning());
			PoseStack.Pose last = pose.last();
			for (Fx f : FX) {
				float age = now - f.born();
				switch (f.p().kind()) {
					case EraThreeSneakC.FX_SHIELD -> shield(vc, glow, last, f.p(), age, cam);
					case EraThreeSneakC.FX_BLUR -> blur(vc, glow, last, f.p(), age, cam);
					case EraThreeSneakC.FX_SLASH -> slash(vc, glow, last, f.p(), age, cam);
					case EraThreeSneakC.FX_WARP -> portals(vc, glow, last, mc.level, f.p(), age, pt, cam);
					default -> {
					}
				}
			}
			for (Twin t : TWINS) {
				beams(vc, glow, last, t, now, pt, cam);
			}
		}
		pose.popPose();
	}

	// ------------------------------------------------------------------ geometry

	/** A triangle of the {@code POSITION_COLOR} quad buffers, seen from both sides. */
	private static void tri(VertexConsumer vc, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, int rgb, float alphaA, float alphaBc) {
		put(vc, pose, a, rgb, alphaA);
		put(vc, pose, b, rgb, alphaBc);
		put(vc, pose, c, rgb, alphaBc);
		put(vc, pose, c, rgb, alphaBc);
		put(vc, pose, c, rgb, alphaBc);
		put(vc, pose, c, rgb, alphaBc);
		put(vc, pose, b, rgb, alphaBc);
		put(vc, pose, a, rgb, alphaA);
	}

	private static void put(VertexConsumer vc, PoseStack.Pose pose, Vec3 v, int rgb, float alpha) {
		vc.addVertex(pose, (float) v.x, (float) v.y, (float) v.z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (Mth.clamp(alpha, 0f, 1f) * 255));
	}

	private static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 c, Vec3 u, Vec3 v, double r, float width, int rgb, float alpha, Vec3 cam, int n) {
		Vec3 prev = c.add(u.scale(r));
		for (int i = 1; i <= n; i++) {
			double a = i * Math.PI * 2 / n;
			Vec3 next = c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
			BeamDraw.segment(vc, pose, prev, next, cam, width, width, rgb, alpha, alpha);
			prev = next;
		}
	}

	private static Vec3 across(Vec3 dir) {
		Vec3 r = dir.cross(new Vec3(0, 1, 0));
		return r.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : r.normalize();
	}

	// ------------------------------------------------------------------ Mk XI: the shield

	private static void shield(VertexConsumer vc, boolean glow, PoseStack.Pose pose, EraThreeSneakFxPayload f, float age, Vec3 cam) {
		int form = Mk11FortressFall.FORM_TICKS, land = form + Mk11FortressFall.FALL_TICKS;
		Vec3 spot = f.a();
		double height = f.b().x, yaw = f.b().y;
		Vec3 facing = new Vec3(Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(facing.z, 0, -facing.x), up = new Vec3(0, 1, 0);
		Vec3 ground = spot.add(0, 0.06, 0);
		float in = EraThreeSneakPose.smooth(age / form), left = Mth.clamp((f.ticks() - age) / 8f, 0f, 1f);
		// where it will land: a ring closing in, then the shock running out
		if (age < land) {
			ring(vc, pose, ground, right, facing, Mk11FortressFall.RADIUS * (1.25 - 0.25 * in), glow ? 0.09f : 0.04f, glow ? LIGHT_BLUE : PALE, 0.5f * in, cam, 40);
		} else {
			float k = Mth.clamp((age - land) / 8f, 0f, 1f);
			if (k < 1f) {
				ring(vc, pose, ground.add(0, 0.1, 0), right, facing, 0.8 + Mk11FortressFall.RADIUS * EraThreeSneakPose.smooth(k), glow ? 0.35f * (1f - k) : 0.12f * (1f - k),
						glow ? LIGHT_BLUE : PALE, 1f - k, cam, 40);
			}
		}
		float drop = Mth.clamp((age - form) / Mk11FortressFall.FALL_TICKS, 0f, 1f);
		double y = age < land ? Mth.lerp(drop * drop, height, -1.1) : -1.1;
		Vec3 tip = spot.add(0, y, 0);
		float burst = age < land ? 0f : 1f - left, apart = (1f - in) * 3.2f + burst * 1.6f, alpha = in * left;
		if (alpha <= 0.01f) {
			return;
		}
		int n = SHIELD.length;
		for (int face = -1; face <= 1; face += 2) {
			Vec3 mid = tip.add(0, 3.9, 0).add(facing.scale(face * 0.38));
			for (int i = 0; i < n; i++) {
				float[] p = SHIELD[i], q = SHIELD[(i + 1) % n];
				// each piece flies in from its own side, and out again at the end
				Vec3 way = right.scale((p[0] + q[0]) / 2).add(up.scale((p[1] + q[1]) / 2 - 3.9)).normalize().scale(apart);
				Vec3 a = tip.add(right.scale(p[0])).add(0, p[1], 0).add(facing.scale(face * 0.16)).add(way);
				Vec3 b = tip.add(right.scale(q[0])).add(0, q[1], 0).add(facing.scale(face * 0.16)).add(way);
				Vec3 c = mid.add(way);
				if (glow) {
					tri(vc, pose, c, a, b, i % 2 == 0 ? LIGHT_BLUE : 0x3FB4F0, 0.62f * alpha, 0.42f * alpha);
				}
				BeamDraw.segment(vc, pose, a, b, cam, glow ? 0.16f : 0.07f, glow ? 0.16f : 0.07f, glow ? GOLD : 0xFFF4D8, alpha, alpha);
				if (!glow) {
					BeamDraw.segment(vc, pose, c, a, cam, 0.03f, 0.03f, PALE, 0.7f * alpha, 0.35f * alpha);
				}
			}
			// the arc reactor in the middle of it
			ring(vc, pose, mid.add(facing.scale(face * 0.06)), right, up, 0.85, glow ? 0.12f : 0.06f, glow ? GOLD : 0xFFFFFF, alpha * (1f - burst), cam, 20);
			ring(vc, pose, mid.add(facing.scale(face * 0.06)), right, up, 0.45, glow ? 0.1f : 0.05f, glow ? LIGHT_BLUE : 0xFFFFFF, alpha * (1f - burst), cam, 16);
		}
		if (drop > 0f && age < land + 4) {
			float fade = age < land ? 0.8f : 0.8f * (1f - (age - land) / 4f);
			for (float x : new float[] { -2.2f, -0.8f, 0.8f, 2.2f }) { // the air it tears through
				Vec3 a = tip.add(right.scale(x)).add(0, 6.2, 0);
				BeamDraw.segment(vc, pose, a, a.add(0, 7 * drop, 0), cam, glow ? 0.14f : 0.05f, 0.01f, glow ? LIGHT_BLUE : PALE, fade, 0f);
			}
		}
	}

	// ------------------------------------------------------------------ Mk XII: the blur

	private static void blur(VertexConsumer vc, boolean glow, PoseStack.Pose pose, EraThreeSneakFxPayload f, float age, Vec3 cam) {
		float k = Mth.clamp(age / 7f, 0f, 1f);
		if (k >= 1f || f.a().distanceToSqr(f.b()) < 0.04) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			Vec3 up = new Vec3(0, 0.35 + 0.42 * i, 0);
			Vec3 a = f.a().lerp(f.b(), k * 0.8).add(up), b = f.b().add(up);
			BeamDraw.segment(vc, pose, a, b, cam, glow ? 0.05f : 0.01f, glow ? 0.3f : 0.035f, glow ? 0x140E20 : VIOLET, 0f, glow ? 0.75f * (1f - k) : 0.9f * (1f - k));
		}
	}

	private static void slash(VertexConsumer vc, boolean glow, PoseStack.Pose pose, EraThreeSneakFxPayload f, float age, Vec3 cam) {
		float open = Mth.clamp(age / 2f, 0f, 1f), fade = 1f - Mth.clamp((age - 2f) / 5f, 0f, 1f);
		if (fade <= 0f) {
			return;
		}
		double tilt = f.b().x, size = f.b().y;
		Vec3 view = f.a().subtract(cam);
		Vec3 dir = view.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : view.normalize(), r = across(dir), u = r.cross(dir).normalize();
		Vec3 along = r.scale(Math.cos(tilt)).add(u.scale(Math.sin(tilt))), side = r.scale(-Math.sin(tilt)).add(u.scale(Math.cos(tilt)));
		Vec3 c = f.a().subtract(dir.scale(0.4)), prev = null;
		float thick = (float) Mth.clamp(view.length() / 5, 0.25, 1); // right in front of the wearer's own eyes it stays a line
		int n = 12;
		for (int i = 0; i <= n * open; i++) {
			double x = i * 2.0 / n - 1;
			Vec3 at = c.add(along.scale(x * size)).add(side.scale((1 - x * x) * size * 0.35));
			if (prev != null) {
				float wide = (float) (1 - x * x) * (glow ? 0.17f : 0.06f) * fade * thick + 0.01f;
				BeamDraw.segment(vc, pose, prev, at, cam, wide, wide, glow ? 0x5A2FC8 : 0xF0E6FF, fade, fade);
			}
			prev = at;
		}
	}

	/** The dark shape left where the wearer just was. */
	private static void ghost(Minecraft mc, PoseStack pose, MultiBufferSource buffers, EraThreeSneakFxPayload f, float age) {
		float alpha = 0.85f * (1f - age / 9f);
		if (alpha <= 0.02f) {
			return;
		}
		Vec3 way = f.b().subtract(f.a());
		float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90f;
		PlayerModel<?> m = rest(mc);
		m.rightArm.xRot = -1.3f;
		m.rightArm.yRot = -0.8f;
		m.leftArm.xRot = 0.9f;
		m.rightLeg.xRot = -0.8f;
		m.leftLeg.xRot = 0.8f;
		draw(pose, buffers, m, texture(EraThree.WRAITH), f.a(), yaw, 1f, (int) (alpha * 255) << 24 | 0x5A4A78);
	}

	// ------------------------------------------------------------------ Mk XIII: the portals

	private static float opened(float age) {
		return EraThreeSneakPose.smooth(age / 4f) * (1f - EraThreeSneakPose.smooth((age - Mk14WarpPunch.TICKS + 4) / 4f));
	}

	/** The far portal's middle now: it keeps its place behind the enemy until the fist lands, then stays. */
	private static Vec3 far(ClientLevel level, EraThreeSneakFxPayload f, float age, float pt) {
		Entity e = level.getEntity(f.target());
		return (e != null && age < Mk14WarpPunch.HIT_TICK ? e.getPosition(pt).add(0, e.getBbHeight() * 0.5, 0) : f.a()).add(f.b());
	}

	private static void portals(VertexConsumer vc, boolean glow, PoseStack.Pose pose, ClientLevel level, EraThreeSneakFxPayload f, float age, float pt, Vec3 cam) {
		float open = opened(age);
		if (open <= 0.01f) {
			return;
		}
		portal(vc, glow, pose, far(level, f, age, pt), flat(f.b()), 1.05 * open, age, cam);
		if (level.getEntity(f.owner()) instanceof Player p) {
			Vec3 look = p.getViewVector(pt), r = across(look);
			double s = p.getScale();
			Vec3 at = p.getEyePosition(pt).add(look.scale(0.85 * s)).add(r.scale(0.3 * s)).add(0, -0.38 * s, 0);
			boolean own = p == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
			portal(vc, glow, pose, own ? at.add(look.scale(0.5)) : at, look, (own ? 0.34 : 0.5) * open * s, age, cam);
		}
	}

	private static Vec3 flat(Vec3 v) {
		return new Vec3(v.x, 0, v.z).normalize();
	}

	private static void portal(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 c, Vec3 facing, double r, float age, Vec3 cam) {
		Vec3 u = across(facing), v = u.cross(facing).normalize();
		if (glow) { // deep space inside
			int n = 24;
			for (int i = 0; i < n; i++) {
				double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
				tri(vc, pose, c, c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r)), c.add(u.scale(Math.cos(b) * r)).add(v.scale(Math.sin(b) * r)), 0x0A0C24, 0.96f, 0.9f);
			}
		} else {
			for (int i = 0; i < 9; i++) { // stars
				double a = i * 2.4 + age * 0.03, d = r * (0.2 + 0.075 * i);
				Vec3 s = c.add(u.scale(Math.cos(a) * d)).add(v.scale(Math.sin(a) * d));
				for (int face = -1; face <= 1; face += 2) {
					Vec3 q = s.add(facing.scale(face * 0.02));
					BeamDraw.segment(vc, pose, q, q.add(v.scale(0.04)), cam, 0.02f, 0.02f, 0xFFFFFF, 0.9f, 0.9f);
				}
			}
		}
		ring(vc, pose, c, u, v, r, glow ? 0.1f : 0.045f, glow ? AMBER : 0xFFF0D0, 1f, cam, 28);
		for (int arm = 0; arm < 3; arm++) { // sparks whirling off the rim
			double a0 = age * 0.55 + arm * Math.PI * 2 / 3;
			Vec3 prev = null;
			for (int i = 0; i <= 6; i++) {
				double a = a0 - i * 0.16, d = r * (1.04 + i * 0.045);
				Vec3 at = c.add(u.scale(Math.cos(a) * d)).add(v.scale(Math.sin(a) * d));
				if (prev != null) {
					float k = 1f - i / 7f;
					BeamDraw.segment(vc, pose, prev, at, cam, (glow ? 0.08f : 0.03f) * k, (glow ? 0.08f : 0.03f) * k, glow ? AMBER : 0xFFE0A0, k, k);
				}
				prev = at;
			}
		}
	}

	/** The armoured fist out of the far portal, twice life size. */
	private static void farFist(Minecraft mc, PoseStack pose, MultiBufferSource buffers, EraThreeSneakFxPayload f, float age, float pt) {
		float out = EraThreeSneakPose.punch(age);
		if (out <= 0.02f) {
			return;
		}
		Vec3 at = far(mc.level, f, age, pt), dir = flat(f.b()).scale(-1);
		PlayerModel<?> m = rest(mc);
		m.rightArm.setPos(0, 0, 0);
		m.rightSleeve.setPos(0, 0, 0);
		pose.pushPose();
		pose.translate(at.x, at.y, at.z);
		pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) dir.x, 0, (float) dir.z)));
		pose.scale(1.9f, 1.9f * out, 1.9f);
		pose.translate(1 / 16f, 2 / 16f, 0); // the arm from its shoulder end, on its own middle
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(texture(EraThree.STARBOUND)));
		m.rightArm.render(pose, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
		m.rightSleeve.render(pose, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	// ------------------------------------------------------------------ Mk XIV: the hologram

	private static float shown(Twin t, float now) {
		float in = Mth.clamp((now - t.since) / 6f, 0f, 1f), out = 1f - Mth.clamp((now - t.seen - 2f) / HOLO_FADE, 0f, 1f);
		return in * out;
	}

	/** Its feet now, out of the wearer and beside them. */
	private static Vec3 feet(Twin t, Player p, float now, float pt) {
		Vec3 own = p.getPosition(pt);
		return own.lerp(Mk15TwinBeam.holoAt(own, p.getViewYRot(pt), t.side, p.getScale()), EraThreeSneakPose.smooth((now - t.since) / 6f));
	}

	private static void hologram(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Twin t, float now, float pt) {
		float show = shown(t, now);
		if (show <= 0.02f || !(mc.level.getEntity(t.owner) instanceof Player p)) {
			return;
		}
		float flicker = 0.88f + 0.12f * Mth.sin(now * 1.9f) * Mth.sin(now * 0.7f + 1f);
		PlayerModel<?> m = rest(mc);
		float pitch = p.getViewXRot(pt) * Mth.DEG_TO_RAD;
		m.head.xRot = pitch;
		m.hat.xRot = pitch;
		EraThreeSneakPose.twin(m, 1f, now - t.since, now, -t.side, -Mth.HALF_PI + pitch, 0f);
		draw(pose, buffers, m, texture(EraThree.LEGION), feet(t, p, now, pt), p.getViewYRot(pt), p.getScale(), (int) (0.75f * show * flicker * 255) << 24 | 0x9FE8FF);
		// and light over all of it, so it reads as a projection and not as a second suit
		m.setAllVisible(false);
		for (var part : List.of(m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg)) {
			part.visible = true;
		}
		draw(pose, buffers, m, WHITE, feet(t, p, now, pt), p.getViewYRot(pt), p.getScale() * 1.01f, (int) (0.42f * show * flicker * 255) << 24 | Mk15TwinBeam.HOLO_COLOUR);
		m.setAllVisible(true);
	}

	private static void beams(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Twin t, float now, float pt, Vec3 cam) {
		float show = shown(t, now);
		if (show <= 0.02f || !(t.level.getEntity(t.owner) instanceof Player p)) {
			return;
		}
		Vec3 feet = feet(t, p, now, pt), look = p.getViewVector(pt);
		float yaw = p.getViewYRot(pt), scale = p.getScale();
		// the light it stands in: a disc at its feet and scan lines running up it
		ring(vc, pose, feet.add(0, 0.05, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.55 * scale, glow ? 0.05f : 0.02f, Mk15TwinBeam.HOLO_COLOUR, 0.8f * show, cam, 24);
		for (int i = 0; i < 3; i++) {
			float up = ((now * 0.05f + i / 3f) % 1f) * 2f * scale;
			ring(vc, pose, feet.add(0, up, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.42 * scale, glow ? 0.03f : 0.012f, Mk15TwinBeam.HOLO_COLOUR, 0.45f * show, cam, 16);
		}
		if (now - t.lastFire > 6f || t.a == null || BeamClashClient.hides(p)) {
			return; // not firing, or locked in a clash: the clash draws it
		}
		float k = Mth.clamp(now - t.lastFire, 0f, 1f), pulse = (1f + 0.12f * Mth.sin(now * 2.3f)) * (1f - Mth.clamp((now - t.lastFire - 3f) / 3f, 0f, 1f)); // a late packet doesn't cut it
		beam(vc, glow, pose, Mk15TwinBeam.palm(p.getPosition(pt), look, yaw, t.side, scale), t.a0.lerp(t.a, k), Mk15TwinBeam.COLOUR, 0.34f * pulse, now, cam);
		beam(vc, glow, pose, Mk15TwinBeam.palm(feet, look, yaw, -t.side, scale), t.b0.lerp(t.b, k), Mk15TwinBeam.HOLO_COLOUR, 0.34f * pulse, now + 3, cam);
	}

	private static void beam(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 a, Vec3 b, int rgb, float width, float now, Vec3 cam) {
		Vec3 dir = b.subtract(a);
		if (dir.lengthSqr() < 0.01) {
			return;
		}
		BeamDraw.beam(vc, glow, pose, a, b, cam, width, glow ? rgb : 0xFFFFFF, 1f);
		Vec3 d = dir.normalize(), r = across(d), u = r.cross(d).normalize();
		ring(vc, pose, a, r, u, 0.2, glow ? 0.07f : 0.03f, rgb, 0.9f, cam, 14);
		double len = dir.length();
		for (int i = 0; i < 3; i++) { // rings running down it
			double at = ((now * 0.09 + i / 3.0) % 1.0) * len;
			ring(vc, pose, a.add(d.scale(at)), r, u, 0.3, glow ? 0.04f : 0.015f, rgb, 0.6f, cam, 12);
		}
		ring(vc, pose, b.subtract(d.scale(0.1)), r, u, 0.45 + 0.1 * Math.sin(now * 3), glow ? 0.12f : 0.05f, rgb, 0.8f, cam, 16);
	}

	// ------------------------------------------------------------------ the suit's own model

	private static ResourceLocation texture(String suit) {
		return ResourceLocation.fromNamespaceAndPath("projecthero", "textures/armor/" + EraThree.look(suit) + ".png");
	}

	/** The player model, standing straight. */
	private static PlayerModel<?> rest(Minecraft mc) {
		if (body == null) {
			body = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
			body.young = false;
		}
		PlayerModel<?> m = body;
		for (var part : List.of(m.head, m.hat, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.jacket, m.rightSleeve, m.leftSleeve, m.rightPants, m.leftPants)) {
			part.resetPose();
		}
		return m;
	}

	private static void draw(PoseStack pose, MultiBufferSource buffers, PlayerModel<?> m, ResourceLocation skin, Vec3 at, float yaw, float scale, int argb) {
		m.hat.copyFrom(m.head);
		m.jacket.copyFrom(m.body);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightPants.copyFrom(m.rightLeg);
		m.leftPants.copyFrom(m.leftLeg);
		pose.pushPose();
		pose.translate(at.x, at.y, at.z);
		pose.mulPose(Axis.YP.rotationDegrees(180f - yaw));
		pose.scale(-0.9375f * scale, -0.9375f * scale, 0.9375f * scale);
		pose.translate(0, -1.501, 0);
		m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(skin)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, argb);
		pose.popPose();
	}
}
