package com.projecthero.mod.client.shangchi;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.incursion.hold.HoldPayloads;
import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.RingSky;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): "his rings dont grow to be huge they just spin really fast in huge circles". Shang-Chi's Ten Rings against the other Earth: each stays
 * as small as it always is and races round an enormous path of its own. What one sees is a bright gold head, the line of light it leaves along nearly the
 * whole circle (gold, then teal-white) and soft teal veils thrown off it. First the ten paths lie flat and wide, then they tip up like the petals of a
 * flower round one middle point, and pushing hard they stand upright, close together there: a pillar of lines with great arcs falling away on all sides.
 *
 * <p>Drawn with the sky, right after the ground overhead: hills, houses and clouds lie in front, no render distance cuts it off, and everybody in his
 * world is told of it ({@link HoldPayloads.Sky}), however far away. All of it is one buffer of about two thousand quads and one draw call.
 */
public final class SkyRings {
	private static final int N = 10;
	/** Ticks from the little cluster out to the great paths; how far (in ticks) the end of a trail is behind its head. */
	private static final float OPENS = 30, LAG = 8;
	/** How far before him the middle of it all stands; how far from that middle each path passes. */
	private static final float BEFORE = 30, HOLE = 2.4f;
	private static final float[] WIDE = { 1, .62f, .86f, .54f, .95f, .7f, 1.02f, .58f, .9f, .66f };

	private static final class Up {
		Vec3 at;
		float yaw, losing, wantLosing;
		int colour;
		long since;
		float want, push, grown, tip;
		/** Game time at which they were let go, or -1. */
		double end = -1, last = -1;
		double heard;
		final double[] turn = new double[N];
	}

	private static final Map<UUID, Up> UPS = new HashMap<>();
	private static ClientLevel in;

	private SkyRings() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(HoldPayloads.Sky.TYPE, (m, c) -> c.client().execute(() -> accept(m)));
	}

	static void clear() {
		UPS.clear();
		in = null;
	}

	private static void accept(HoldPayloads.Sky m) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		if (in != level) {
			UPS.clear();
			in = level;
		}
		Up u = UPS.get(m.who());
		if (!m.up()) {
			if (u != null && u.end < 0) {
				u.end = level.getGameTime();
			}
			return;
		}
		if (u == null || u.end >= 0 || u.since != m.since() && Math.abs(u.since - m.since()) > 40) {
			u = new Up();
			u.push = m.push();
			UPS.put(m.who(), u);
		}
		u.since = u.last < 0 ? m.since() : u.since;
		u.at = m.at();
		u.colour = m.colour();
		u.want = m.push();
		u.yaw = m.yaw();
		u.wantLosing = m.losing();
		u.heard = level.getGameTime();
	}

	/** How hard the other Earth pushes back on him, 0 to 1: his arms shake with it. */
	static float push(Player p) {
		Up u = UPS.get(p.getUUID());
		return u == null ? 0 : u.push;
	}

	private static float ease(float k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	// ================================================================ one frame

	/** {@code away}: how high the ground overhead hangs over the eye. {@code day}: 0 deep night, 1 noon. */
	public static void draw(WorldRenderContext ctx, float away, float day, float rain, float partial) {
		ClientLevel level = ctx.world();
		if (UPS.isEmpty() || level == null) {
			return;
		}
		if (level != in) {
			clear();
			return;
		}
		double now = level.getGameTime() + (double) partial;
		Vec3 eye = ctx.camera().getPosition();
		away = Mth.clamp(away, 20, 150);
		var view = RenderSystem.getModelViewStack();
		view.pushMatrix();
		view.set(ctx.positionMatrix());
		RenderSystem.applyModelViewMatrix();
		Matrix4f was = RenderSystem.getProjectionMatrix();
		RenderSystem.setProjectionMatrix(ctx.projectionMatrix(), RenderSystem.getVertexSorting());
		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);
		RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA); // (colours already times their alpha)
		RenderSystem.setShaderColor(1, 1, 1, 1);
		for (Iterator<Map.Entry<UUID, Up>> it = UPS.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			Up u = e.getValue();
			if (u.end >= 0 && now - u.end > RingSky.SHRINK || now - u.heard > 120) {
				it.remove();
				continue;
			}
			one(u, eye, now, away, day, rain);
		}
		RenderSystem.defaultBlendFunc();
		RenderSystem.depthMask(true);
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX); // the world lies in front of all of it
		RenderSystem.disableBlend();
		RenderSystem.enableCull();
		RenderSystem.setProjectionMatrix(was, RenderSystem.getVertexSorting());
		view.popMatrix();
		RenderSystem.applyModelViewMatrix();
	}

	private static void one(Up u, Vec3 eye, double now, float away, float day, float rain) {
		float dt = u.last < 0 ? 0 : (float) Mth.clamp(now - u.last, 0, 5);
		boolean fresh = u.last < 0;
		u.last = now;
		float near = 1 - (float) Math.exp(-dt * .06f);
		u.push += (u.want - u.push) * near;
		u.losing += (u.wantLosing - u.losing) * near;
		float age = (float) (now - u.since) - RingSky.GROW + 1, gone = u.end < 0 ? 0 : (float) (now - u.end);
		// flat, then a flower, then (in half a minute, or sooner when it pushes back hard) the pillar
		float tip = .5f * ease((age - 40) / 90) + .5f * Math.max(ease((age - 170) / 420), ease(u.push * 1.5f) * ease((age - 110) / 60));
		u.tip = fresh ? tip : u.tip + (tip - u.tip) * (1 - (float) Math.exp(-dt * .08f));
		u.grown = u.end < 0 ? ease(age / OPENS) : u.grown;
		tip = u.tip;
		float yaw = u.yaw * Mth.DEG_TO_RAD, fx = -Mth.sin(yaw), fz = Mth.cos(yaw), t = (float) (now % 72000);
		float x = (float) (u.at.x - eye.x) + fx * BEFORE, z = (float) (u.at.z - eye.z) + fz * BEFORE, floor = (float) (u.at.y - eye.y), gap = Math.max(24, away - floor);
		Vec3 cluster = RingSky.cluster(u.at, u.yaw).subtract(eye);
		float dist = Mth.sqrt(x * x + z * z + gap * gap * .25f), reach = Math.max(gap, 60) * 1.4f;
		Pen pen = new Pen();
		pen.seen = (float) Math.exp(-dist / 900) * (1 - rain * .35f);
		pen.fit = Math.min(1, Math.max(64, Minecraft.getInstance().gameRenderer.getDepthFar()) * .9f / (dist + reach));
		pen.add = Mth.lerp(day, .85f, .3f);
		int head = u.colour == RingColour.ORANGE ? 0xFFA83A : RingInk.of(u.colour).at(.62f, 1) & 0xFFFFFF;
		int hot = mix(head, 0xFFF3CC, .3f);
		float full = u.grown * (1 - ease(gone / 6)), hump = Mth.sin(Mth.PI * tip), beat = .5f + .5f * Mth.sin(t * (.2f + .3f * u.push));
		BufferBuilder b = pen.b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

		// by day the sky behind it slowly gets darker, or light on light would hardly be seen (drawn small and close by, so nothing cuts through it)
		if (full * day > .01f) {
			float cx = x * .05f, cy = (floor + gap * .5f) * .05f, cz = z * .05f, l = Math.max(1.0e-4f, Mth.sqrt(cx * cx + cy * cy + cz * cz)), h = Math.max(1.0e-4f, Mth.sqrt(cx * cx + cz * cz));
			float ex = -cz / h, ez = cx / h, ux = -cy / l * ez, uy = (cx * ez - cz * ex) / l, uz = cy / l * ex, wide = reach * .055f;
			float[] out = { 0, .3f, .65f, 1 }, dark = { .8f, .66f, .24f, 0 };
			for (int j = 0; j < 24; j++) {
				float a = Mth.TWO_PI * j / 24, c = Mth.TWO_PI * (j + 1) / 24;
				float a1 = Mth.cos(a) * wide, a2 = Mth.sin(a) * wide * (j < 12 ? 1 : .4f), c1 = Mth.cos(c) * wide, c2 = Mth.sin(c) * wide * (j < 12 ? 1 : .4f); // (hardly below the horizon)
				for (int e = 0; e < 3; e++) {
					float m = out[e], n = out[e + 1], da = dark[e] * full * day, db = dark[e + 1] * full * day;
					pen.quad(cx + (ex * a1 + ux * a2) * m, cy + uy * a2 * m, cz + (ez * a1 + uz * a2) * m, DUSK, da, cx + (ex * a1 + ux * a2) * n, cy + uy * a2 * n, cz + (ez * a1 + uz * a2) * n, DUSK, db,
							cx + (ex * c1 + ux * c2) * n, cy + uy * c2 * n, cz + (ez * c1 + uz * c2) * n, DUSK, db, cx + (ex * c1 + ux * c2) * m, cy + uy * c2 * m, cz + (ez * c1 + uz * c2) * m, DUSK, da);
				}
			}
		}
		// the ground overhead and the mist below are lit by it
		for (int j = 0; j < 24 && full > .01f; j++) {
			float a = Mth.TWO_PI * j / 24, c = Mth.TWO_PI * (j + 1) / 24, r = gap * (.55f + .1f * beat), y = floor + gap - 1.5f;
			pen.quad(x, y, z, TEAL_WHITE, full * (.16f + .26f * tip), x + Mth.cos(a) * r, y, z + Mth.sin(a) * r, TEAL, 0, x + Mth.cos(c) * r, y, z + Mth.sin(c) * r, TEAL, 0, x, y, z, TEAL_WHITE, full * (.16f + .26f * tip));
		}
		float flat = Math.max(.01f, Mth.sqrt(x * x + z * z)), sx = -z / flat, sz = x / flat; // sideways, seen from here
		if (full * tip > .01f) {
			float mist = gap * .45f, y = floor + gap * .02f;
			for (int j = 0; j < 12; j++) {
				float a = Mth.PI * j / 12, c = Mth.PI * (j + 1) / 12, at = full * tip * (.3f + .08f * beat);
				pen.quad(x, y, z, head, at, x + sx * Mth.cos(a) * mist, y + Mth.sin(a) * mist * .3f, z + sz * Mth.cos(a) * mist, TEAL, 0, x + sx * Mth.cos(c) * mist, y + Mth.sin(c) * mist * .3f, z + sz * Mth.cos(c) * mist, TEAL, 0, x, y, z, head, at);
			}
			float core = full * ease(tip * 2 - 1) * (.26f + .1f * beat), w = HOLE * 2.6f;
			for (int side = -1; side <= 1; side += 2) {
				for (int j = 0; j < 4; j++) { // the light inside the pillar, open at both ends
					float y0 = floor + gap * j / 4, y1 = floor + gap * (j + 1) / 4, a0 = core * (j == 0 ? .3f : 1), a1 = core * (j == 3 ? .3f : 1);
					pen.quad(x, y0, z, TEAL_WHITE, a0, x, y1, z, TEAL_WHITE, a1, x + sx * w * side, y1, z + sz * w * side, TEAL, 0, x + sx * w * side, y0, z + sz * w * side, TEAL, 0);
				}
			}
		}

		int segments = dist > 220 ? 30 : 56;
		for (int i = 0; i < N; i++) {
			int way = i % 2 == 0 ? 1 : -1;
			u.turn[i] = (u.turn[i] + dt * way * (.30 + .34 * u.push) * (1.12 - .025 * i)) % (Math.PI * 2);
			// ---- its path: a middle, and two directions in which it goes round
			float shake = .015f + .03f * u.push + .16f * u.losing;
			float beta = yaw + Mth.HALF_PI + Mth.TWO_PI * (i + .5f) / N + .05f * Mth.sin(t * .021f + i) + shake * .5f * Mth.sin(t * .23f + i * 2.3f);
			float pitch = .75f * hump * (.55f + .45f * Mth.sin(i * 2.4f + 1)) + shake * .6f * Mth.sin(t * .19f + i * 1.7f);
			float roll = .12f * Mth.sin(i * 1.9f) * (1 - tip) + Mth.HALF_PI * tip + .38f * hump * Mth.sin(i * 2.9f) + shake * Mth.sin(t * .17f + i * 3.1f);
			float up = gap * .5f * WIDE[i], r = Mth.lerp(ease(tip * 2), Math.max(46, gap * .5f) * (.6f + .4f * WIDE[i]), Mth.lerp(ease(tip * 2 - 1), up * .82f, up));
			float high = floor + Mth.lerp(ease(tip * 2), gap * (.42f + .02f * (i % 5)), Mth.lerp(ease(tip * 2 - 1), gap * .34f, Mth.lerp(.4f, up, gap * .5f)));
			float ox = Mth.cos(beta), oz = Mth.sin(beta), cp = Mth.cos(pitch), sp = Mth.sin(pitch), cr = Mth.cos(roll), sr = Mth.sin(roll);
			float ax = ox * cp, ay = sp, az = oz * cp, bx = -oz * cr - ox * sp * sr, by = cp * sr, bz = ox * cr - oz * sp * sr;
			float square = 1 - .35f * ease(tip * 2 - 1); // straight where they stand close together
			float thin = 1 - .55f * u.losing, flicker = 1 - .5f * u.losing * (.5f + .5f * Mth.sin(t * 1.3f + i * 4));
			float[] v = new float[3], q = new float[3], last = new float[13];
			for (int j = 0; j <= segments; j++) {
				float f = j / (float) segments, a = (float) u.turn[i] - way * f * Mth.TWO_PI * .95f;
				float k = u.end < 0 ? ease((age - f * LAG) / OPENS) : u.grown * (1 - ease((gone - f * 3) / (RingSky.SHRINK - 3)));
				point(v, a, k, r, square, x, high, z, ax, ay, az, bx, by, bz, cluster);
				point(q, a - way * .02f, Math.max(0, k - .004f), r, square, x, high, z, ax, ay, az, bx, by, bz, cluster);
				float tx = v[0] - q[0], ty = v[1] - q[1], tz = v[2] - q[2], far = Mth.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
				float wx = ty * v[2] - tz * v[1], wy = tz * v[0] - tx * v[2], wz = tx * v[1] - ty * v[0], len = Math.max(1.0e-5f, Mth.sqrt(wx * wx + wy * wy + wz * wz));
				wx /= len;
				wy /= len;
				wz /= len;
				float line = Math.max(.13f, far * .0036f) * (1 + .9f * tip) * thin * (1.25f - .7f * f);
				float on = Mth.clamp((age - f * LAG) * .5f, 0, 1) * (1 - f * f) * ease((far - 3) / 9) * flicker * (.84f + .16f * Mth.sin(a * 29 + t * .7f + i * 5));
				if (u.end >= 0) { // it snaps: pieces of it go out one after another
					on *= Mth.clamp((.5f + .5f * Mth.sin(a * 11 + i * 3) + .35f - gone / (RingSky.SHRINK * .8f)) * 5, 0, 1);
				}
				int c = f < .06f ? mix(0xFFF3CC, hot, f / .06f) : f < .34f ? hot : mix(hot, TEAL_WHITE, (f - .34f) / .24f);
				int g = f < .34f ? head : mix(head, TEAL, (f - .34f) / .24f);
				// the veil: outward from the path and upward, like northern lights
				float veil = r * (.42f + .22f * Mth.sin(a * 3 + t * .05f + i) * Mth.sin(a * 5 - t * .037f)) * k, ca = -Mth.cos(a), sa = Mth.sin(a);
				float vx = v[0] + (ax * ca + bx * sa) * veil, vy = v[1] + (ay * ca + by * sa) * veil * .7f + veil * .45f * (1 - tip * .7f), vz = v[2] + (az * ca + bz * sa) * veil;
				float haze = .62f * on * k * (.45f + .55f * Mth.sin(a * 7 + t * .06f + i * 2) * Mth.sin(a * 4 - t * .043f + i)) * thin;
				haze = Math.max(0, haze) * (ca < -.6f ? .4f : 1);
				if (j > 0) {
					pen.wide(last, v, wx, wy, wz, line * 5.5f, g, .46f * on);
					pen.line(last, v, wx, wy, wz, line, c, on);
					if (j % 2 == 0) {
						pen.quad(last[7], last[8], last[9], TEAL, last[6], last[10], last[11], last[12], BLUE, 0, vx, vy, vz, BLUE, 0, v[0], v[1], v[2], TEAL, haze);
					}
				}
				last[0] = v[0];
				last[1] = v[1];
				last[2] = v[2];
				last[3] = wx;
				last[4] = wy;
				last[5] = wz;
				if (j % 2 == 0) {
					last[6] = haze;
					last[7] = v[0];
					last[8] = v[1];
					last[9] = v[2];
					last[10] = vx;
					last[11] = vy;
					last[12] = vz;
				}
				pen.wasLine = line;
				pen.wasOn = on;
				pen.wasC = c;
				pen.wasG = g;
				if (j == 0) { // the ring itself: small and very bright
					float big = Math.max(.7f, far * .012f);
					for (int e = 0; e < 8; e++) {
						float m = Mth.TWO_PI * e / 8, n = Mth.TWO_PI * (e + 1) / 8, inv = 1 / Math.max(1.0e-3f, far), px = (wy * v[2] - wz * v[1]) * inv, py = (wz * v[0] - wx * v[2]) * inv, pz = (wx * v[1] - wy * v[0]) * inv;
						float cm = Mth.cos(m) * big, sm = Mth.sin(m) * big, cn = Mth.cos(n) * big, sn = Mth.sin(n) * big;
						pen.quad(v[0], v[1], v[2], 0xFFF8E0, on, v[0] + wx * cm + px * sm, v[1] + wy * cm + py * sm, v[2] + wz * cm + pz * sm, head, 0,
								v[0] + wx * cn + px * sn, v[1] + wy * cn + py * sn, v[2] + wz * cn + pz * sn, head, 0, v[0], v[1], v[2], 0xFFF8E0, on);
					}
				}
			}
		}
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		MeshData d = b.build();
		if (d != null) {
			BufferUploader.drawWithShader(d);
		}
	}

	private static final int TEAL_WHITE = 0xC4FBF2, TEAL = 0x35BFC4, BLUE = 0x3A6FE0, DUSK = 0x101A33;

	/** Where a ring is at {@code a} round its path (0: at the middle of the flower), {@code k} of the way out from the cluster in which they went up. */
	private static void point(float[] out, float a, float k, float r, float square, float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, Vec3 from) {
		float c = Mth.cos(a), s = Mth.sin(a) * r;
		c = c > 0 && square < .999f ? (float) Math.pow(c, square) : c;
		float in = HOLE + r - c * r;
		out[0] = Mth.lerp(k, (float) from.x, x + ax * in + bx * s);
		out[1] = Mth.lerp(k, (float) from.y, y + ay * in + by * s);
		out[2] = Mth.lerp(k, (float) from.z, z + az * in + bz * s);
	}

	private static int mix(int a, int b, float k) {
		k = Mth.clamp(k, 0, 1);
		return (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255) << 16 | (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255) << 8 | (int) Mth.lerp(k, a & 255, b & 255);
	}

	/** Writes light: a colour and how strong. By day it covers the bright sky (light on light would only turn white), at night it is added to it. */
	private static final class Pen {
		BufferBuilder b;
		float seen, fit, add, wasLine, wasOn;
		int wasC, wasG;

		void v(float x, float y, float z, int c, float a) {
			a = Mth.clamp(a, 0, 1) * seen;
			b.addVertex(x * fit, y * fit, z * fit).setColor((c >> 16 & 255) / 255f * a, (c >> 8 & 255) / 255f * a, (c & 255) / 255f * a, Math.max(.004f, a * (1 - add)));
		}

		void quad(float x0, float y0, float z0, int c0, float a0, float x1, float y1, float z1, int c1, float a1, float x2, float y2, float z2, int c2, float a2, float x3, float y3, float z3, int c3, float a3) {
			v(x0, y0, z0, c0, a0);
			v(x1, y1, z1, c1, a1);
			v(x2, y2, z2, c2, a2);
			v(x3, y3, z3, c3, a3);
		}

		/** From the last point to this one: bright in the middle, nothing at both edges. */
		void wide(float[] p, float[] q, float wx, float wy, float wz, float w, int c, float a) {
			float pw = wasLine * 5.5f, pa = .46f * wasOn;
			for (int s = -1; s <= 1; s += 2) {
				quad(p[0], p[1], p[2], wasG, pa, p[0] + p[3] * pw * s, p[1] + p[4] * pw * s, p[2] + p[5] * pw * s, wasG, 0, q[0] + wx * w * s, q[1] + wy * w * s, q[2] + wz * w * s, c, 0, q[0], q[1], q[2], c, a);
			}
		}

		void line(float[] p, float[] q, float wx, float wy, float wz, float w, int c, float a) {
			float pw = wasLine;
			quad(p[0] - p[3] * pw, p[1] - p[4] * pw, p[2] - p[5] * pw, wasC, wasOn, p[0] + p[3] * pw, p[1] + p[4] * pw, p[2] + p[5] * pw, wasC, wasOn, q[0] + wx * w, q[1] + wy * w, q[2] + wz * w, c, a, q[0] - wx * w, q[1] - wy * w, q[2] - wz * w, c, a);
		}
	}
}
