package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.network.IronManOilPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 round 3 (user: "give the oil a model/vfx that looks like oil on the ground") -- the Mk III's sprayed oil puddles, drawn
 * from {@link IronManOilPayload}: each is a flat decal lying just on the ground (never a block), a dark glossy black-brown pool
 * with a ragged, slowly breathing edge (darker and thicker in the middle, a thinner translucent rim), and a rainbow oil-film
 * sheen -- thin hue-shifting bands drifting over it. Burning puddles get an orange flickering glow over the pool and their own
 * client flames / embers / smoke on top of the server's fire. The last second fades out.
 */
public final class IronManOilRenderer {
	private IronManOilRenderer() {
	}

	/** A puddle as last heard of: the payload's numbers and the client tick it arrived on. */
	private record Seen(IronManOilPayload.Puddle p, long at) {
	}

	private static final List<Seen> PUDDLES = new ArrayList<>();
	private static long lastPacket = -1L;
	/** Nothing heard for this long (the server sends every 5 ticks while there is oil): the list is dropped. */
	private static final int STALE_TICKS = 40;
	private static final int SEGMENTS = 30;
	/** The decal sits this far above the ground (no z-fighting), the sheen a hair above it. */
	private static final double LIFT = 0.018;
	private static final double SHEEN_LIFT = 0.024;

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(IronManOilPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			ClientLevel level = context.client().level;
			long now = level == null ? 0L : level.getGameTime();
			PUDDLES.clear();
			for (IronManOilPayload.Puddle p : payload.puddles()) {
				PUDDLES.add(new Seen(p, now));
			}
			lastPacket = now;
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> PUDDLES.clear());
		ClientTickEvents.END_CLIENT_TICK.register(IronManOilRenderer::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(IronManOilRenderer::render);
	}

	/** Client tick: burning puddles throw flames, embers and smoke; a stale list (left the area / world) is dropped. */
	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null) {
			PUDDLES.clear();
			return;
		}
		long now = level.getGameTime();
		if (!PUDDLES.isEmpty() && (now - lastPacket > STALE_TICKS || now < lastPacket)) {
			PUDDLES.clear();
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		var rand = level.getRandom();
		for (Seen s : PUDDLES) {
			IronManOilPayload.Puddle p = s.p();
			if (!p.burning() || left(s, now) <= 0) {
				continue;
			}
			int n = 2 + (int) (p.radius() * 1.5f);
			for (int i = 0; i < n; i++) {
				double a = rand.nextDouble() * Math.PI * 2;
				double d = Math.sqrt(rand.nextDouble()) * p.radius() * 0.9;
				double x = p.centre().x + Math.cos(a) * d;
				double z = p.centre().z + Math.sin(a) * d;
				level.addParticle(ParticleTypes.FLAME, x, p.centre().y + 0.05, z, 0, 0.02 + rand.nextDouble() * 0.03, 0);
				if (rand.nextInt(6) == 0) {
					level.addParticle(ParticleTypes.SMALL_FLAME, x, p.centre().y + 0.3 + rand.nextDouble() * 0.4, z, 0, 0.04, 0);
				}
			}
			if (rand.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.LARGE_SMOKE, p.centre().x + (rand.nextDouble() - 0.5) * p.radius(), p.centre().y + 0.6,
						p.centre().z + (rand.nextDouble() - 0.5) * p.radius(), 0, 0.05, 0);
			}
			if (rand.nextInt(10) == 0) {
				level.addParticle(ParticleTypes.LAVA, p.centre().x + (rand.nextDouble() - 0.5) * p.radius(), p.centre().y + 0.1,
						p.centre().z + (rand.nextDouble() - 0.5) * p.radius(), 0, 0, 0);
			}
		}
	}

	private static int left(Seen s, long now) {
		return (int) (s.p().ticksLeft() - (now - s.at()));
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (PUDDLES.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		MultiBufferSource buffers = ctx.consumers();
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		long tick = mc.level.getGameTime();
		float now = tick + pt;
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		Matrix4f m = pose.last().pose();
		// pass 1: the pools and their sheen (translucent); pass 2: the fire glow (additive) -- one buffer per pass
		VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
		for (Seen s : PUDDLES) {
			int left = left(s, tick);
			if (left <= 0 || s.p().centre().distanceToSqr(cam) > 128 * 128) {
				continue;
			}
			float fade = Mth.clamp((left - pt) / 20f, 0f, 1f);
			pool(vc, m, s.p(), now, fade, light(mc.level, s.p().centre()));
		}
		VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
		for (Seen s : PUDDLES) {
			int left = left(s, tick);
			if (left <= 0 || !s.p().burning() || s.p().centre().distanceToSqr(cam) > 128 * 128) {
				continue;
			}
			fire(glow, m, s.p(), now, Mth.clamp((left - pt) / 20f, 0f, 1f));
		}
		pose.popPose();
	}

	/** 0..1 how lit the spot is (so the sheen does not glow at night). */
	private static float light(ClientLevel level, Vec3 at) {
		BlockPos bp = BlockPos.containing(at.x, at.y + 0.1, at.z);
		return 0.25f + 0.75f * (level.getMaxLocalRawBrightness(bp) / 15f);
	}

	/** The ragged edge: the radius at angle {@code a} (a few slow sine bumps, seeded by the puddle id, breathing a little). */
	private static double edge(IronManOilPayload.Puddle p, double a, float now) {
		int id = p.id();
		double wob = 0.07 * Math.sin(a * 3 + id * 1.7) + 0.05 * Math.sin(a * 5 + id * 0.9 + now * 0.02) + 0.04 * Math.sin(a * 9 + id * 2.3);
		return p.radius() * (0.9 + wob);
	}

	private static void pool(VertexConsumer vc, Matrix4f m, IronManOilPayload.Puddle p, float now, float fade, float light) {
		double cx = p.centre().x;
		double cy = p.centre().y + LIFT + (p.id() % 7) * 0.0006; // overlapping puddles never fight
		double cz = p.centre().z;
		// the pool: near black in the middle, a translucent dark-brown rim; burning oil scorches darker / redder
		int coreA = (int) (235 * fade);
		int rimA = (int) (150 * fade);
		int cr = p.burning() ? 26 : 9, cg = p.burning() ? 10 : 8, cb = p.burning() ? 4 : 7;
		int rr = p.burning() ? 60 : 30, rg = p.burning() ? 22 : 22, rb = p.burning() ? 8 : 14;
		for (int i = 0; i < SEGMENTS; i++) {
			double a0 = i * Math.PI * 2 / SEGMENTS;
			double a1 = (i + 1) * Math.PI * 2 / SEGMENTS;
			double r0 = edge(p, a0, now);
			double r1 = edge(p, a1, now);
			// inner disc (to 70% of the edge) in the core colour, then the rim band fading out
			quad(vc, m, cx, cy, cz, 0, 0, a0, a1, 0.0, 0.0, r0 * 0.7, r1 * 0.7, cr, cg, cb, coreA, cr, cg, cb, coreA);
			quad(vc, m, cx, cy, cz, 0, 0, a0, a1, r0 * 0.7, r1 * 0.7, r0, r1, cr, cg, cb, coreA, rr, rg, rb, rimA);
		}
		// the oil film: three thin rainbow bands drifting outward and round, hue shifting with time and place
		double sy = p.centre().y + SHEEN_LIFT + (p.id() % 7) * 0.0006;
		for (int k = 0; k < 3; k++) {
			double f = (0.22 + 0.24 * k + 0.06 * Math.sin(now * 0.035 + k * 1.9 + p.id())) % 0.95;
			double w = 0.06 + 0.02 * k;
			for (int i = 0; i < SEGMENTS; i++) {
				double a0 = i * Math.PI * 2 / SEGMENTS;
				double a1 = (i + 1) * Math.PI * 2 / SEGMENTS;
				float hue0 = (float) ((now * 0.004 + k * 0.27 + p.id() * 0.13 + a0 / (Math.PI * 2) * 0.6) % 1.0);
				float hue1 = (float) ((now * 0.004 + k * 0.27 + p.id() * 0.13 + a1 / (Math.PI * 2) * 0.6) % 1.0);
				int c0 = Mth.hsvToRgb(hue0, 0.65f, 0.75f * light);
				int c1 = Mth.hsvToRgb(hue1, 0.65f, 0.75f * light);
				// the band is patchy: brighter in places (like a real slick), never fully round
				float patch0 = (float) Math.max(0.0, Math.sin(a0 * 2 + k * 2.1 + now * 0.01 + p.id()));
				float patch1 = (float) Math.max(0.0, Math.sin(a1 * 2 + k * 2.1 + now * 0.01 + p.id()));
				int al0 = (int) (70 * fade * patch0 * (p.burning() ? 0.4f : 1f));
				int al1 = (int) (70 * fade * patch1 * (p.burning() ? 0.4f : 1f));
				double ri0 = edge(p, a0, now) * (f - w), ro0 = edge(p, a0, now) * (f + w);
				double ri1 = edge(p, a1, now) * (f - w), ro1 = edge(p, a1, now) * (f + w);
				ring(vc, m, cx, sy, cz, a0, a1, ri0, ri1, ro0, ro1, c0, al0, c1, al1);
			}
		}
		// a soft white glint that slides across the surface
		double ga = now * 0.01 + p.id();
		double gx = cx + Math.cos(ga) * p.radius() * 0.35;
		double gz = cz + Math.sin(ga * 1.3) * p.radius() * 0.35;
		int ga8 = (int) (40 * fade * light * (p.burning() ? 0.3f : 1f));
		double gr = 0.35;
		for (int i = 0; i < 12; i++) {
			double a0 = i * Math.PI * 2 / 12;
			double a1 = (i + 1) * Math.PI * 2 / 12;
			quad(vc, m, gx, sy + 0.001, gz, 0, 0, a0, a1, 0.0, 0.0, gr, gr, 255, 255, 255, ga8, 255, 255, 255, 0);
		}
	}

	/** Burning: an orange glow over the pool that flickers, brighter in the middle. */
	private static void fire(VertexConsumer vc, Matrix4f m, IronManOilPayload.Puddle p, float now, float fade) {
		double cx = p.centre().x;
		double cy = p.centre().y + SHEEN_LIFT + 0.004;
		double cz = p.centre().z;
		float flicker = 0.75f + 0.25f * Mth.sin(now * 0.9f + p.id()) * Mth.sin(now * 0.37f + p.id() * 2f);
		int a = (int) (110 * fade * flicker);
		for (int i = 0; i < SEGMENTS; i++) {
			double a0 = i * Math.PI * 2 / SEGMENTS;
			double a1 = (i + 1) * Math.PI * 2 / SEGMENTS;
			double r0 = edge(p, a0, now);
			double r1 = edge(p, a1, now);
			quad(vc, m, cx, cy, cz, 0, 0, a0, a1, 0.0, 0.0, r0, r1, 255, 150, 40, a, 255, 60, 10, 0);
		}
	}

	/** One segment between radii {@code rA..rB} at angles {@code a0..a1}, colour per radius end (inner, outer). Both windings. */
	private static void quad(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, double ox, double oz, double a0, double a1,
			double rA0, double rA1, double rB0, double rB1, int ir, int ig, int ib, int ia, int or, int og, int ob, int oa) {
		float x0 = (float) (cx + ox + Math.cos(a0) * rA0), z0 = (float) (cz + oz + Math.sin(a0) * rA0);
		float x1 = (float) (cx + ox + Math.cos(a1) * rA1), z1 = (float) (cz + oz + Math.sin(a1) * rA1);
		float x2 = (float) (cx + ox + Math.cos(a1) * rB1), z2 = (float) (cz + oz + Math.sin(a1) * rB1);
		float x3 = (float) (cx + ox + Math.cos(a0) * rB0), z3 = (float) (cz + oz + Math.sin(a0) * rB0);
		float y = (float) cy;
		vc.addVertex(m, x0, y, z0).setColor(ir, ig, ib, ia);
		vc.addVertex(m, x1, y, z1).setColor(ir, ig, ib, ia);
		vc.addVertex(m, x2, y, z2).setColor(or, og, ob, oa);
		vc.addVertex(m, x3, y, z3).setColor(or, og, ob, oa);
		vc.addVertex(m, x3, y, z3).setColor(or, og, ob, oa);
		vc.addVertex(m, x2, y, z2).setColor(or, og, ob, oa);
		vc.addVertex(m, x1, y, z1).setColor(ir, ig, ib, ia);
		vc.addVertex(m, x0, y, z0).setColor(ir, ig, ib, ia);
	}

	/** A sheen band segment: inner and outer edge fully transparent, the middle line coloured (a soft line, both windings). */
	private static void ring(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, double a0, double a1, double ri0, double ri1,
			double ro0, double ro1, int c0, int al0, int c1, int al1) {
		double rm0 = (ri0 + ro0) * 0.5, rm1 = (ri1 + ro1) * 0.5;
		int r0 = (c0 >> 16) & 0xFF, g0 = (c0 >> 8) & 0xFF, b0 = c0 & 0xFF;
		int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
		half(vc, m, cx, cy, cz, a0, a1, ri0, ri1, rm0, rm1, r0, g0, b0, 0, al0, r1, g1, b1, 0, al1);
		half(vc, m, cx, cy, cz, a0, a1, rm0, rm1, ro0, ro1, r0, g0, b0, al0, 0, r1, g1, b1, al1, 0);
	}

	private static void half(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, double a0, double a1, double rA0, double rA1,
			double rB0, double rB1, int r0, int g0, int b0, int aA0, int aB0, int r1, int g1, int b1, int aA1, int aB1) {
		float y = (float) cy;
		float x0 = (float) (cx + Math.cos(a0) * rA0), z0 = (float) (cz + Math.sin(a0) * rA0);
		float x1 = (float) (cx + Math.cos(a1) * rA1), z1 = (float) (cz + Math.sin(a1) * rA1);
		float x2 = (float) (cx + Math.cos(a1) * rB1), z2 = (float) (cz + Math.sin(a1) * rB1);
		float x3 = (float) (cx + Math.cos(a0) * rB0), z3 = (float) (cz + Math.sin(a0) * rB0);
		vc.addVertex(m, x0, y, z0).setColor(r0, g0, b0, aA0);
		vc.addVertex(m, x1, y, z1).setColor(r1, g1, b1, aA1);
		vc.addVertex(m, x2, y, z2).setColor(r1, g1, b1, aB1);
		vc.addVertex(m, x3, y, z3).setColor(r0, g0, b0, aB0);
		vc.addVertex(m, x3, y, z3).setColor(r0, g0, b0, aB0);
		vc.addVertex(m, x2, y, z2).setColor(r1, g1, b1, aB1);
		vc.addVertex(m, x1, y, z1).setColor(r1, g1, b1, aA1);
		vc.addVertex(m, x0, y, z0).setColor(r0, g0, b0, aA0);
	}
}
