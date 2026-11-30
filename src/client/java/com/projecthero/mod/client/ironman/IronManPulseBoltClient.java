package com.projecthero.mod.client.ironman;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.network.PulseBoltPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 Mk VII round (user: "Pulse Bolt: give it real VFX ... a glowing violet-white plasma orb with a pulsing core, a trailing
 * ribbon/afterimage, a small light flicker, and an impact burst/ring scaled to its damage, all drawn"). The Mk VII's Pulse Bolts (and
 * its sentry's, and the Pulse Barrage's) are virtual projectiles on the server ({@code EraOneMk7Moves}); every step arrives here as a
 * {@link PulseBoltPayload} and is drawn in {@link IronManAbilityVisuals}'s two passes (soft glow, then the additive core):
 * <ul>
 *   <li><b>orb</b> -- a camera-facing violet halo (flickering like a light source), a lilac shell and a white-hot core that pulses
 *       about 3 times a second; it swells with the bolt's power (how far it has flown);</li>
 *   <li><b>ribbon</b> -- the last positions joined into a tapering violet ribbon with a thinner white thread down its middle, plus
 *       three fading afterimage orbs along it;</li>
 *   <li><b>impact</b> -- a white flash, an expanding violet shock ring and a crossed ring, and eight spokes, all sized by the damage
 *       dealt ({@code power}); a wall / end of range is a small pop.</li>
 * </ul>
 * Positions are interpolated between server steps by the partial tick. Nothing here touches the world; all state is per client and
 * cleared on disconnect.
 */
public final class IronManPulseBoltClient {
	private static final int VIOLET = 0xA070FF;
	private static final int LILAC = 0xD8C4FF;
	private static final int WHITE = 0xFFFFFF;
	private static final int TRAIL = 9;
	private static final int IMPACT_TICKS = 12;
	private static final DustParticleOptions SPARK = new DustParticleOptions(new org.joml.Vector3f(0.75f, 0.6f, 1.0f), 0.7f);

	private static final class Fx {
		Vec3 prev;
		Vec3 cur;
		long stepTick;
		float power;
		final Deque<Vec3> trail = new ArrayDeque<>();
		/** Impact / fizzle: the tick it ended (the orb is gone, the burst plays). */
		long endTick = -1L;
		boolean hit;
	}

	private static final Map<Integer, Fx> BOLTS = new HashMap<>();

	private IronManPulseBoltClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(PulseBoltPayload.TYPE, (payload, context) -> context.client().execute(() -> step(payload)));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> BOLTS.clear());
	}

	private static void step(PulseBoltPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		long now = mc.level.getGameTime();
		Fx f = BOLTS.get(p.id());
		if (f == null) {
			if (BOLTS.size() > 96) {
				return;
			}
			f = new Fx();
			f.prev = p.pos();
			f.cur = p.pos();
			BOLTS.put(p.id(), f);
		}
		f.trail.addFirst(f.cur);
		while (f.trail.size() > TRAIL) {
			f.trail.removeLast();
		}
		f.prev = f.cur;
		f.cur = p.pos();
		f.stepTick = now;
		f.power = p.power();
		if (p.phase() != PulseBoltPayload.FLYING) {
			f.endTick = now;
			f.hit = p.phase() == PulseBoltPayload.IMPACT;
			// a few real sparks thrown out of the burst (the drawn rings carry the look)
			int n = f.hit ? 10 + Math.round(12 * Math.min(1f, f.power)) : 5;
			for (int i = 0; i < n; i++) {
				double vx = (mc.level.random.nextDouble() - 0.5) * 0.5, vy = (mc.level.random.nextDouble() - 0.3) * 0.4,
						vz = (mc.level.random.nextDouble() - 0.5) * 0.5;
				mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, p.pos().x, p.pos().y, p.pos().z, vx, vy, vz);
				if (i % 3 == 0) {
					mc.level.addParticle(SPARK, p.pos().x, p.pos().y, p.pos().z, vx * 0.3, vy * 0.3, vz * 0.3);
				}
			}
		}
	}

	/** Called from {@code IronManAbilityVisuals.render} in both passes ({@code glow} = the soft outer pass, else the additive core). */
	static void draw(VertexConsumer vc, boolean glow, PoseStack.Pose pose, float now, float pt, Vec3 cam) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || BOLTS.isEmpty()) {
			return;
		}
		long tick = mc.level.getGameTime();
		if (glow) {
			// prune once a frame: flights not heard from in 4 ticks, bursts that finished
			Iterator<Map.Entry<Integer, Fx>> it = BOLTS.entrySet().iterator();
			while (it.hasNext()) {
				Fx f = it.next().getValue();
				if (f.endTick >= 0 ? tick - f.endTick > IMPACT_TICKS : tick - f.stepTick > 4) {
					it.remove();
				}
			}
		}
		for (Fx f : BOLTS.values()) {
			if (f.endTick >= 0) {
				burst(vc, glow, pose, f, now - f.endTick, cam);
				ribbon(vc, glow, pose, f, f.cur, Math.max(0f, 1f - (now - f.endTick) / 4f), cam);
				continue;
			}
			float k = Mth.clamp(now - f.stepTick, 0f, 1f);
			Vec3 at = f.prev.lerp(f.cur, k);
			ribbon(vc, glow, pose, f, at, 1f, cam);
			orb(vc, glow, pose, at, f.power, now, cam, 1f, f.hashCode());
		}
	}

	/** The plasma orb: halo (flickering), shell, pulsing core. */
	private static void orb(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 c, float power, float now, Vec3 cam, float alpha, int seed) {
		float size = 0.22f + 0.16f * Mth.clamp(power, 0f, 1.2f);
		float pulse = 0.82f + 0.18f * Mth.sin(now * 0.95f + seed);
		// "a small light flicker": the halo jitters in size and brightness like a live light source
		float flicker = 0.85f + 0.15f * Mth.sin(now * 3.7f + seed * 0.3f) * Mth.sin(now * 1.9f);
		if (glow) {
			disc(vc, pose, c, cam, size * 3.2f * flicker, VIOLET, 0.16f * alpha * flicker);
			disc(vc, pose, c, cam, size * 1.8f, VIOLET, 0.32f * alpha);
			disc(vc, pose, c, cam, size * 1.05f * pulse, LILAC, 0.55f * alpha);
		} else {
			disc(vc, pose, c, cam, size * 0.95f * pulse, LILAC, 0.75f * alpha);
			disc(vc, pose, c, cam, size * 0.55f * pulse, WHITE, 1.0f * alpha);
			// a slowly turning cross of light through the core
			Vec3 view = cam.subtract(c).normalize();
			Vec3 a = view.cross(new Vec3(0, 1, 0));
			a = a.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : a.normalize();
			Vec3 b = view.cross(a).normalize();
			double t = now * 0.15 + seed;
			Vec3 d1 = a.scale(Math.cos(t)).add(b.scale(Math.sin(t))).scale(size * 1.6 * pulse);
			Vec3 d2 = a.scale(-Math.sin(t)).add(b.scale(Math.cos(t))).scale(size * 1.6 * pulse);
			BeamDraw.segment(vc, pose, c.subtract(d1), c.add(d1), cam, 0.02f, 0.02f, LILAC, 0.6f * alpha, 0.6f * alpha);
			BeamDraw.segment(vc, pose, c.subtract(d2), c.add(d2), cam, 0.02f, 0.02f, LILAC, 0.6f * alpha, 0.6f * alpha);
		}
	}

	/** The tapering ribbon behind it (glow: wide violet; core: a thin white thread), with afterimage orbs. */
	private static void ribbon(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Fx f, Vec3 head, float alpha, Vec3 cam) {
		if (alpha <= 0.02f || f.trail.isEmpty()) {
			return;
		}
		List<Vec3> pts = new ArrayList<>(TRAIL + 1);
		pts.add(head);
		pts.addAll(f.trail);
		float size = 0.22f + 0.16f * Mth.clamp(f.power, 0f, 1.2f);
		int n = pts.size();
		for (int i = 0; i + 1 < n; i++) {
			float a0 = 1f - i / (float) n, a1 = 1f - (i + 1) / (float) n;
			if (glow) {
				BeamDraw.segment(vc, pose, pts.get(i), pts.get(i + 1), cam, size * 0.9f * a0, size * 0.9f * a1, VIOLET, 0.45f * a0 * alpha,
						0.45f * a1 * alpha);
			} else {
				BeamDraw.segment(vc, pose, pts.get(i), pts.get(i + 1), cam, size * 0.22f * a0, size * 0.22f * a1, WHITE, 0.8f * a0 * alpha,
						0.8f * a1 * alpha);
			}
		}
		// afterimages: three fading ghosts of the orb along the trail
		if (glow) {
			for (int i = 2; i < n; i += 3) {
				float a = (1f - i / (float) n) * 0.35f * alpha;
				disc(vc, pose, pts.get(i), cam, size * (1.1f - i * 0.05f), LILAC, a);
			}
		}
	}

	/** The impact: a flash, an expanding shock ring and a crossed ring, and spokes -- sized by the damage ({@code power}). */
	private static void burst(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Fx f, float age, Vec3 cam) {
		if (age < 0f || age > IMPACT_TICKS) {
			return;
		}
		float k = age / IMPACT_TICKS;
		float scale = f.hit ? 0.6f + 1.4f * Mth.clamp(f.power, 0f, 1.2f) : 0.45f;
		float fade = 1f - k;
		Vec3 c = f.cur;
		if (age < 4f) {
			float fl = 1f - age / 4f;
			if (glow) {
				disc(vc, pose, c, cam, scale * 1.2f * (0.6f + age * 0.25f), VIOLET, 0.5f * fl);
			} else {
				disc(vc, pose, c, cam, scale * 0.6f * (0.7f + age * 0.2f), WHITE, 0.95f * fl);
			}
		}
		if (!f.hit) {
			return;
		}
		Vec3 view = cam.subtract(c).normalize();
		float r = scale * (0.3f + 1.7f * (1f - (1f - k) * (1f - k)));
		ring(vc, pose, c, view, r, glow ? VIOLET : LILAC, (glow ? 0.6f : 0.9f) * fade, cam, 28, glow ? 0.09f * scale : 0.03f * scale);
		ring(vc, pose, c, new Vec3(0, 1, 0), r * 0.85f, glow ? VIOLET : WHITE, (glow ? 0.45f : 0.7f) * fade, cam, 24, glow ? 0.07f * scale : 0.025f * scale);
		if (age < 7f) {
			Vec3 a = view.cross(new Vec3(0, 1, 0));
			a = a.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : a.normalize();
			Vec3 b = view.cross(a).normalize();
			float sk = age / 7f;
			for (int i = 0; i < 8; i++) {
				double t = i * Math.PI / 4 + 0.3;
				Vec3 d = a.scale(Math.cos(t)).add(b.scale(Math.sin(t)));
				Vec3 p0 = c.add(d.scale(scale * 0.2 + sk * scale * 0.6));
				Vec3 p1 = c.add(d.scale(scale * 0.5 + sk * scale * 1.4));
				BeamDraw.segment(vc, pose, p0, p1, cam, glow ? 0.06f : 0.02f, 0.005f, glow ? VIOLET : WHITE, (1f - sk) * 0.8f, 0f);
			}
		}
	}

	/** A soft camera-facing disc: a fan of crossed ribbons through {@code c}. */
	private static void disc(VertexConsumer vc, PoseStack.Pose pose, Vec3 c, Vec3 cam, float radius, int rgb, float alpha) {
		if (alpha <= 0.01f || radius <= 0.005f) {
			return;
		}
		Vec3 view = cam.subtract(c);
		if (view.lengthSqr() < 1.0e-6) {
			return;
		}
		view = view.normalize();
		Vec3 a = view.cross(new Vec3(0, 1, 0));
		a = a.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : a.normalize();
		Vec3 b = view.cross(a).normalize();
		for (int i = 0; i < 4; i++) {
			double t = i * Math.PI / 4;
			Vec3 d = a.scale(Math.cos(t)).add(b.scale(Math.sin(t))).scale(radius);
			BeamDraw.segment(vc, pose, c.subtract(d), c.add(d), cam, radius * 0.42f, radius * 0.42f, rgb, alpha * 0.35f, alpha * 0.35f);
		}
	}

	private static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 centre, Vec3 normal, float radius, int colour, float alpha, Vec3 cam,
			int n, float width) {
		if (alpha <= 0.01f || radius <= 0.01f) {
			return;
		}
		Vec3 nrm = normal.normalize();
		Vec3 a = nrm.cross(new Vec3(0, 1, 0));
		if (a.lengthSqr() < 1.0e-6) {
			a = nrm.cross(new Vec3(1, 0, 0));
		}
		a = a.normalize();
		Vec3 b = nrm.cross(a).normalize();
		Vec3 prev = null;
		for (int i = 0; i <= n; i++) {
			double t = i * Math.PI * 2 / n;
			Vec3 p = centre.add(a.scale(Math.cos(t) * radius)).add(b.scale(Math.sin(t) * radius));
			if (prev != null) {
				BeamDraw.segment(vc, pose, prev, p, cam, width, width, colour, alpha, alpha);
			}
			prev = p;
		}
	}

	/** Gametests / debugging: bolts this client is drawing. */
	public static int drawing() {
		return BOLTS.size();
	}
}
