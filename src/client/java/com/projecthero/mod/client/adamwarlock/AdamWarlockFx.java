package com.projecthero.mod.client.adamwarlock;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.adamwarlock.AdamWarlockConfig;
import com.projecthero.mod.adamwarlock.data.AdamWarlockState;
import com.projecthero.mod.adamwarlock.network.AdamWarlockFxPayload;
import com.projecthero.mod.client.eyebeam.EyeBeamRenderType;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.7 (user: "Give his portals actual vfx please ... Give his blast vfx too"): Adam Warlock's drawn effects, every viewer.
 * <ul>
 *   <li><b>Quantum Portals</b> (Shift+X, from the synced portal pair): at each end a standing oval disc of swirling gold, darker at the
 *   heart, three spiral arms turning, a bright rim with a soft halo; it opens with a little overshoot and shrinks shut in its last
 *   0.6 s, sparks drift off the rim, and whenever something goes through ({@link AdamWarlockFxPayload#PORTAL_PASS}) both ends ripple and
 *   flare. Both ends of a pair share one colour (the caster's, {@code AdamWarlock.portalColour}). Drawn double-sided.</li>
 *   <li><b>Quantum Blast</b> (R, {@link AdamWarlockFxPayload#BLAST}): a flash in the hand, a white-hot bolt with a gold glow and a
 *   tapering trail that flies to the target in a few ticks, then a burst of light and a splash ring the size of the blast's splash.</li>
 * </ul>
 * Untextured quads in the eye beams' render types (glow + additive, no depth write), camera-relative. Only positions are kept here (no
 * entities or worlds), and they are dropped when the level changes.
 */
public final class AdamWarlockFx {
	private record Bolt(Vec3 from, Vec3 to, int colour, float born) {
	}

	private record Pulse(Vec3 at, int colour, float born) {
	}

	private static final List<Bolt> BOLTS = new ArrayList<>();
	private static final List<Pulse> PULSES = new ArrayList<>();
	private static final RandomSource RNG = RandomSource.create();
	private static ClientLevel lastLevel;
	private static long sparkTick;

	/** Blocks a tick the bolt flies, the hand flash, the impact and the ripple (ticks). */
	private static final float BOLT_SPEED = 10f, FLASH = 5f, IMPACT = 11f, RIPPLE = 14f;
	private static final float OPEN = 12f, SHUT = 12f;
	private static final int SEGMENTS = 48, RINGS = 9;

	private AdamWarlockFx() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(AdamWarlockFxPayload.TYPE, (payload, context) -> context.client().execute(() -> receive(payload)));
	}

	static void receive(AdamWarlockFxPayload p) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		float now = level.getGameTime();
		if (p.kind() == AdamWarlockFxPayload.BLAST) {
			BOLTS.add(new Bolt(p.from(), p.to(), p.colour(), now));
			for (int i = 0; i < 8; i++) {
				level.addParticle(ParticleTypes.END_ROD, p.from().x, p.from().y, p.from().z, RNG.nextGaussian() * 0.04, RNG.nextGaussian() * 0.04,
						RNG.nextGaussian() * 0.04);
			}
		} else if (p.kind() == AdamWarlockFxPayload.PORTAL_PASS) {
			PULSES.add(new Pulse(p.from(), p.colour(), now));
			PULSES.add(new Pulse(p.to(), p.colour(), now));
		}
		if (BOLTS.size() > 64) {
			BOLTS.remove(0);
		}
		if (PULSES.size() > 64) {
			PULSES.remove(0);
		}
	}

	// ================================================================ drawing

	static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		PoseStack poseStack = context.matrixStack();
		MultiBufferSource consumers = context.consumers();
		if (level != lastLevel) {
			lastLevel = level;
			BOLTS.clear();
			PULSES.clear();
		}
		if (level == null || poseStack == null || consumers == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		float now = level.getGameTime() + partial;
		Camera camera = context.camera();
		Frame f = new Frame(camera);
		boolean sparkThisTick = level.getGameTime() != sparkTick;
		sparkTick = level.getGameTime();

		for (Player player : level.players()) {
			AdamWarlockState s = AdamWarlock.peek(player);
			if (s == null || s.portal == null || s.portal.size() != 7 || s.portalUntil <= now - 1f) {
				continue;
			}
			float opened = s.portalUntil - AdamWarlockConfig.PORTAL_TICKS;
			float scale = portalScale(now - opened, s.portalUntil - now);
			if (scale <= 0.01f) {
				continue;
			}
			int colour = AdamWarlock.portalColour(player.getUUID());
			double yaw = Math.toRadians(s.portal.get(6));
			for (int end = 0; end < 2; end++) {
				Vec3 feet = new Vec3(s.portal.get(end * 3), s.portal.get(end * 3 + 1), s.portal.get(end * 3 + 2));
				portal(f, level, feet, yaw, colour, scale, now, end == 0 ? 1f : -1f, pulseAt(feet, now), sparkThisTick);
			}
		}
		for (Iterator<Bolt> it = BOLTS.iterator(); it.hasNext();) {
			Bolt b = it.next();
			float age = now - b.born;
			float travel = travelTicks(b);
			if (age > travel + IMPACT || age < -40f) {
				it.remove();
				continue;
			}
			bolt(f, level, b, age, travel, sparkThisTick);
		}
		PULSES.removeIf(p -> now - p.born > RIPPLE || now < p.born - 40f);
		// one buffer at a time: opening the next one ends the last
		Matrix4f m = poseStack.last().pose();
		if (!f.glowQ.isEmpty()) {
			f.flush(consumers.getBuffer(EyeBeamRenderType.GLOW), m, f.glowQ);
		}
		if (!f.addQ.isEmpty()) {
			f.flush(consumers.getBuffer(EyeBeamRenderType.ADD), m, f.addQ);
		}
	}

	/** The open / shut animation: 0..1 with an overshoot as it opens, shrinking in its last {@link #SHUT} ticks. */
	static float portalScale(float sinceOpen, float untilShut) {
		float o = Mth.clamp(sinceOpen / OPEN, 0f, 1f);
		float back = 1f + 2.2f * (float) Math.pow(o - 1f, 3) + 1.2f * (float) Math.pow(o - 1f, 2); // ease-out-back
		float c = Mth.clamp(untilShut / SHUT, 0f, 1f);
		return Math.max(0f, back) * (c * c * (3f - 2f * c));
	}

	private static float pulseAt(Vec3 feet, float now) {
		float best = 0f;
		for (Pulse p : PULSES) {
			if (p.at.distanceToSqr(feet) < 0.5) {
				best = Math.max(best, 1f - (now - p.born) / RIPPLE);
			}
		}
		return Mth.clamp(best, 0f, 1f);
	}

	private static float travelTicks(Bolt b) {
		return Math.max(2f, (float) b.from.distanceTo(b.to) / BOLT_SPEED);
	}

	// ---------------------------------------------------------------- the portal

	private static void portal(Frame f, ClientLevel level, Vec3 feet, double yaw, int colour, float scale, float now, float spin, float pulse,
			boolean spark) {
		Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
		Vec3 up = new Vec3(0, 1, 0);
		Vec3 mid = feet.add(0, AdamWarlockConfig.PORTAL_HEIGHT / 2.0, 0);
		double a = AdamWarlockConfig.PORTAL_HALF_WIDTH * 1.12 * scale, b = AdamWarlockConfig.PORTAL_HEIGHT * 0.52 * scale;
		int deep = shade(colour, 0.28f), body = colour, pale = mix(colour, 0xFFFFFF, 0.65f);
		float ripplePos = 1f - pulse; // the ripple runs out from the heart
		// the disc: rings from the heart to the rim
		for (int k = 0; k < RINGS; k++) {
			float f0 = (float) k / RINGS, f1 = (float) (k + 1) / RINGS;
			for (int i = 0; i < SEGMENTS; i++) {
				float t0 = Mth.TWO_PI * i / SEGMENTS, t1 = Mth.TWO_PI * (i + 1) / SEGMENTS;
				int[] c = new int[4];
				float[][] fr = { { f0, t0 }, { f0, t1 }, { f1, t1 }, { f1, t0 } };
				Vec3[] pts = new Vec3[4];
				for (int v = 0; v < 4; v++) {
					float fr0 = fr[v][0], th = fr[v][1];
					pts[v] = mid.add(side.scale(Math.cos(th) * a * fr0)).add(up.scale(Math.sin(th) * b * fr0));
					float swirl = 0.5f + 0.5f * Mth.sin(3f * th + 7.5f * fr0 - now * 0.22f * spin);
					float ripple = pulse * (float) Math.exp(-Math.pow((fr0 - ripplePos) / 0.12f, 2));
					int base = mix(deep, body, fr0 * fr0);
					base = mix(base, pale, Mth.clamp(0.35f * swirl * fr0 + ripple * 0.8f, 0f, 1f));
					float alpha = Mth.clamp(0.55f + 0.35f * fr0 + 0.1f * swirl, 0f, 0.92f) * Math.min(1f, scale * 1.5f);
					c[v] = argb(alpha, base);
				}
				f.glow(pts, c);
				// the spiral arms, additive
				int[] h = new int[4];
				for (int v = 0; v < 4; v++) {
					float fr0 = fr[v][0], th = fr[v][1];
					float swirl = Mth.clamp(Mth.sin(3f * th + 7.5f * fr0 - now * 0.22f * spin) * 1.4f - 0.4f, 0f, 1f);
					float ripple = pulse * (float) Math.exp(-Math.pow((fr0 - ripplePos) / 0.1f, 2));
					h[v] = argb(1f, shade(pale, Mth.clamp(swirl * 0.35f * fr0 + ripple * 0.7f, 0f, 1f)));
				}
				f.add(pts, h);
			}
		}
		// the rim and its halo, additive (the halo fades to black = nothing)
		float flare = 1f + pulse * 0.8f;
		float pulseRim = 0.85f + 0.15f * Mth.sin(now * 0.3f);
		ring(f, mid, side, up, a, b, 0.9f, 1.02f, shade(pale, Mth.clamp(0.95f * pulseRim * flare, 0f, 1f)),
				shade(pale, Mth.clamp(0.95f * pulseRim * flare, 0f, 1f)));
		ring(f, mid, side, up, a, b, 1.02f, 1.28f + 0.12f * pulse, shade(body, Mth.clamp(0.6f * flare, 0f, 1f)), 0);
		ring(f, mid, side, up, a, b, 0.7f, 0.9f, 0, shade(body, 0.5f * flare));
		// sparks drifting off the rim
		if (spark && scale > 0.5f) {
			DustParticleOptions dust = new DustParticleOptions(rgbVec(pale), 0.7f);
			for (int i = 0; i < 2 + Math.round(pulse * 6); i++) {
				float th = RNG.nextFloat() * Mth.TWO_PI;
				Vec3 at = mid.add(side.scale(Math.cos(th) * a)).add(up.scale(Math.sin(th) * b));
				Vec3 tan = side.scale(-Math.sin(th) * a).add(up.scale(Math.cos(th) * b)).normalize().scale(0.04 * spin);
				level.addParticle(i % 2 == 0 ? ParticleTypes.END_ROD : dust, at.x, at.y, at.z, tan.x, tan.y + 0.01, tan.z);
			}
		}
	}

	/** An oval band from {@code f0} to {@code f1} of the rim, inner and outer colours (additive). */
	private static void ring(Frame f, Vec3 mid, Vec3 side, Vec3 up, double a, double b, float f0, float f1, int inner, int outer) {
		for (int i = 0; i < SEGMENTS; i++) {
			float t0 = Mth.TWO_PI * i / SEGMENTS, t1 = Mth.TWO_PI * (i + 1) / SEGMENTS;
			Vec3 p0 = mid.add(side.scale(Math.cos(t0) * a * f0)).add(up.scale(Math.sin(t0) * b * f0));
			Vec3 p1 = mid.add(side.scale(Math.cos(t1) * a * f0)).add(up.scale(Math.sin(t1) * b * f0));
			Vec3 p2 = mid.add(side.scale(Math.cos(t1) * a * f1)).add(up.scale(Math.sin(t1) * b * f1));
			Vec3 p3 = mid.add(side.scale(Math.cos(t0) * a * f1)).add(up.scale(Math.sin(t0) * b * f1));
			f.add(new Vec3[] { p0, p1, p2, p3 }, new int[] { argb(1f, inner), argb(1f, inner), argb(1f, outer), argb(1f, outer) });
		}
	}

	// ---------------------------------------------------------------- the bolt

	private static void bolt(Frame f, ClientLevel level, Bolt b, float age, float travel, boolean spark) {
		Vec3 dir = b.to.subtract(b.from);
		double dist = dir.length();
		if (dist < 1.0e-3) {
			return;
		}
		dir = dir.scale(1.0 / dist);
		int pale = mix(b.colour, 0xFFFFFF, 0.7f);
		// the hand flash
		if (age < FLASH) {
			float k = 1f - age / FLASH;
			f.flare(b.from, 0.8f * (0.6f + 0.4f * k), argb(1f, shade(pale, k)));
			f.flare(b.from, 1.4f * k, argb(1f, shade(b.colour, 0.6f * k)));
		}
		// the bolt: the head flies out, the tail follows it in
		float fly = Mth.clamp(age / travel, 0f, 1f);
		double head = dist * fly;
		double tail = Math.max(0.0, head - 6.0) + (age > travel ? dist * Mth.clamp((age - travel) / 4f, 0f, 1f) : 0.0);
		if (head - tail > 0.05) {
			Vec3 h = b.from.add(dir.scale(head)), t = b.from.add(dir.scale(Math.min(tail, head)));
			f.ribbon(t, h, 0.65f, argb(1f, 0), argb(1f, shade(b.colour, 0.8f))); // the glow, fading toward the tail
			f.ribbon(t, h, 0.22f, argb(1f, 0), argb(1f, pale)); // the white-hot core
			if (age <= travel) {
				f.flare(h, 0.55f, argb(1f, pale));
				f.flare(h, 1.1f, argb(1f, shade(b.colour, 0.6f)));
				if (spark) {
					level.addParticle(new DustParticleOptions(rgbVec(b.colour), 0.9f), h.x, h.y, h.z, 0, 0, 0);
				}
			}
		}
		// the impact: a burst of light and a splash ring on the ground plane
		if (age >= travel) {
			float k = (age - travel) / IMPACT;
			float fade = 1f - k;
			f.flare(b.to, 0.8f + 2.4f * (float) Math.sqrt(k), argb(1f, shade(b.colour, 0.85f * fade)));
			f.flare(b.to, 1.3f * (1f - k * k) * Mth.clamp(1f - k * 3f, 0f, 1f) + 0.01f, argb(1f, shade(0xFFFFFF, Mth.clamp(1f - k * 2.5f, 0f, 1f))));
			double r = 0.3 + AdamWarlockConfig.BLAST_SPLASH_RADIUS * (1.0 - Math.pow(1.0 - k, 2.5));
			Vec3 ground = new Vec3(1, 0, 0), deep = new Vec3(0, 0, 1);
			ring(f, b.to.add(0, -0.9, 0), ground, deep, r, r, 0.82f, 1f, argb(1f, shade(pale, fade)), argb(1f, shade(b.colour, 0.7f * fade)));
			ring(f, b.to.add(0, -0.9, 0), ground, deep, r, r, 1f, 1.25f, argb(1f, shade(b.colour, 0.7f * fade)), 0);
			if (spark && age - travel < 1.01f) {
				for (int i = 0; i < 18; i++) {
					level.addParticle(i % 3 == 0 ? ParticleTypes.END_ROD : new DustParticleOptions(rgbVec(i % 2 == 0 ? b.colour : pale), 1.1f),
							b.to.x, b.to.y, b.to.z, RNG.nextGaussian() * 0.18, RNG.nextGaussian() * 0.18 + 0.05, RNG.nextGaussian() * 0.18);
				}
			}
		}
	}

	// ---------------------------------------------------------------- colour

	static int argb(float a, int rgb) {
		return (Mth.clamp(Math.round(a * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
	}

	static int mix(int a, int b, float t) {
		t = Mth.clamp(t, 0f, 1f);
		int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return (r << 16) | (g << 8) | bl;
	}

	static int shade(int rgb, float k) {
		k = Mth.clamp(k, 0f, 1f);
		return (Math.round(((rgb >> 16) & 255) * k) << 16) | (Math.round(((rgb >> 8) & 255) * k) << 8) | Math.round((rgb & 255) * k);
	}

	private static Vector3f rgbVec(int rgb) {
		return new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
	}

	/** One frame: camera-relative quads collected for the glow and additive layers, flushed one layer at a time. */
	private static final class Frame {
		final Vec3 cam;
		final Vec3 left, upv;
		/** Each quad: camera-relative x,y,z x4 and the four ARGB colours. */
		record Quad(float[] xyz, int[] argb) {
		}

		final List<Quad> glowQ = new ArrayList<>(), addQ = new ArrayList<>();

		Frame(Camera camera) {
			this.cam = camera.getPosition();
			Vector3f l = camera.getLeftVector(), u = camera.getUpVector();
			this.left = new Vec3(l.x, l.y, l.z);
			this.upv = new Vec3(u.x, u.y, u.z);
		}

		void glow(Vec3[] p, int[] c) {
			glowQ.add(pack(p, c));
		}

		void add(Vec3[] p, int[] c) {
			addQ.add(pack(p, c));
		}

		private Quad pack(Vec3[] p, int[] c) {
			float[] q = new float[12];
			for (int v = 0; v < 4; v++) {
				q[v * 3] = (float) (p[v].x - cam.x);
				q[v * 3 + 1] = (float) (p[v].y - cam.y);
				q[v * 3 + 2] = (float) (p[v].z - cam.z);
			}
			return new Quad(q, c.clone());
		}

		void flush(VertexConsumer vc, Matrix4f m, List<Quad> quads) {
			for (Quad q : quads) {
				for (int v = 0; v < 4; v++) {
					vc.addVertex(m, q.xyz[v * 3], q.xyz[v * 3 + 1], q.xyz[v * 3 + 2]).setColor(q.argb[v]);
				}
			}
		}

		/** A soft round flare facing the camera: bright at the heart, nothing at the edge (additive). */
		void flare(Vec3 at, float size, int colour) {
			if (size <= 0.005f) {
				return;
			}
			int edge = colour & 0x00FFFFFF;
			int n = 16;
			for (int i = 0; i < n; i++) {
				double t0 = Math.PI * 2 * i / n, t1 = Math.PI * 2 * (i + 1) / n;
				Vec3 p0 = at.add(left.scale(Math.cos(t0) * size)).add(upv.scale(Math.sin(t0) * size));
				Vec3 p1 = at.add(left.scale(Math.cos(t1) * size)).add(upv.scale(Math.sin(t1) * size));
				add(new Vec3[] { at, at, p1, p0 }, new int[] { colour, colour, edge, edge });
			}
			// four star points
			for (int i = 0; i < 4; i++) {
				double t = Math.PI / 2 * i + Math.PI / 4;
				Vec3 dirA = left.scale(Math.cos(t)).add(upv.scale(Math.sin(t)));
				Vec3 dirB = left.scale(-Math.sin(t)).add(upv.scale(Math.cos(t)));
				Vec3 tip = at.add(dirA.scale(size * 1.9));
				add(new Vec3[] { at.add(dirB.scale(size * 0.12)), at.add(dirB.scale(-size * 0.12)), tip, tip },
						new int[] { colour, colour, 0, 0 });
			}
		}

		/** A camera-facing strip from {@code a} to {@code b}, tapering to nothing at {@code a} (additive). */
		void ribbon(Vec3 a, Vec3 b, float width, int colourA, int colourB) {
			Vec3 d = b.subtract(a);
			Vec3 toCam = cam.subtract(a.add(b).scale(0.5));
			Vec3 side = d.cross(toCam);
			if (side.lengthSqr() < 1.0e-8) {
				return;
			}
			side = side.normalize();
			int n = 8;
			for (int i = 0; i < n; i++) {
				float s0 = (float) i / n, s1 = (float) (i + 1) / n;
				Vec3 p0 = a.add(d.scale(s0)), p1 = a.add(d.scale(s1));
				double w0 = width * Math.sqrt(s0), w1 = width * Math.sqrt(s1);
				int c0 = mixArgb(colourA, colourB, s0), c1 = mixArgb(colourA, colourB, s1);
				// two halves: bright on the line, nothing at the edges
				add(new Vec3[] { p0.add(side.scale(w0)), p1.add(side.scale(w1)), p1, p0 }, new int[] { 0, 0, c1, c0 });
				add(new Vec3[] { p0, p1, p1.add(side.scale(-w1)), p0.add(side.scale(-w0)) }, new int[] { c0, c1, 0, 0 });
			}
		}

		private static int mixArgb(int a, int b, float t) {
			return argb(1f, mix(a & 0xFFFFFF, b & 0xFFFFFF, t));
		}
	}
}
