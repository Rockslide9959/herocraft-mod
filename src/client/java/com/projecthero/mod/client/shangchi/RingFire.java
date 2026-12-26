package com.projecthero.mod.client.shangchi;

import java.util.ArrayDeque;
import java.util.Random;
import java.util.function.DoubleFunction;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.shangchi.rings.RingPaths;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * v0.18.11 Shang-Chi: the rings' energy, like in the film. {@link #bond} is what holds rings together: with a warm {@link RingInk} thick, uneven
 * molten strands with frayed edges, with a cool one branching lightning in a haze. {@link #ball} is the energy ball between his hands,
 * {@link #impact} the flash where something is struck. Everything is untextured translucent quads (never additive: that turns white by day).
 */
final class RingFire {
	private static final Random RND = new Random();

	/** The camera's left and up for a cutscene, whose own ways are turned ({@link Stage}), or null. */
	static Vector3f[] turned;

	private RingFire() {
	}

	/** One frame's drawing: where to, from which eye. */
	record Brush(VertexConsumer vc, Matrix4f m, Camera cam, Vec3 eye, double time) {
		/** After anything solid was drawn: its layer has closed this one ("Not building!"). */
		Brush again(net.minecraft.client.renderer.MultiBufferSource buffers) {
			return new Brush(buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.GLOW), m, cam, eye, time);
		}
	}

	// ---------------------------------------------------------------- noise

	static float hash(int i, int seed) {
		int h = i * 374761393 + seed * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65535f;
	}

	/** Smooth noise, 0..1. */
	static float noise(double x, int seed) {
		int i = Mth.floor(x);
		float f = (float) (x - i);
		return Mth.lerp(f * f * (3 - 2 * f), hash(i, seed), hash(i + 1, seed));
	}

	private static float jag(int i, int seed) {
		return hash(i, seed) * 2 - 1;
	}

	// ---------------------------------------------------------------- lines

	/** Right in front of the eyes everything thins out and fades. */
	private static float near(Vec3 p, Vec3 eye) {
		return (float) Mth.clamp((p.distanceTo(eye) - 0.45) / 2.2, 0, 1);
	}

	private static int fade(int c, float k) {
		return Math.round((c >>> 24) * k) << 24 | c & 0xFFFFFF;
	}

	/** A hard-edged line from {@code a} to {@code b}, flat side to the eye. */
	static void line(Brush g, Vec3 a, Vec3 b, float wa, float wb, int ca, int cb) {
		strip(g, a, b, wa, wb, ca, cb, false);
	}

	/** The same, fading out to both sides: haze and smears. */
	static void soft(Brush g, Vec3 a, Vec3 b, float wa, float wb, int ca, int cb) {
		strip(g, a, b, wa, wb, ca, cb, true);
	}

	private static void strip(Brush g, Vec3 a, Vec3 b, float wa, float wb, int ca, int cb, boolean soft) {
		Vec3 n = b.subtract(a).cross(a.subtract(g.eye));
		if (n.lengthSqr() < 1.0e-10 || (ca >>> 24) + (cb >>> 24) < 4) {
			return;
		}
		n = n.normalize();
		float na = near(a, g.eye), nb = near(b, g.eye);
		wa *= 0.3f + 0.7f * na;
		wb *= 0.3f + 0.7f * nb;
		ca = fade(ca, na);
		cb = fade(cb, nb);
		float ax = (float) (a.x - g.eye.x), ay = (float) (a.y - g.eye.y), az = (float) (a.z - g.eye.z), bx = (float) (b.x - g.eye.x), by = (float) (b.y - g.eye.y), bz = (float) (b.z - g.eye.z);
		float x = (float) n.x, y = (float) n.y, z = (float) n.z;
		VertexConsumer vc = g.vc;
		if (!soft) {
			vc.addVertex(g.m, ax + x * wa, ay + y * wa, az + z * wa).setColor(ca);
			vc.addVertex(g.m, bx + x * wb, by + y * wb, bz + z * wb).setColor(cb);
			vc.addVertex(g.m, bx - x * wb, by - y * wb, bz - z * wb).setColor(cb);
			vc.addVertex(g.m, ax - x * wa, ay - y * wa, az - z * wa).setColor(ca);
			return;
		}
		for (int s = -1; s <= 1; s += 2) {
			vc.addVertex(g.m, ax, ay, az).setColor(ca);
			vc.addVertex(g.m, bx, by, bz).setColor(cb);
			vc.addVertex(g.m, bx + x * wb * s, by + y * wb * s, bz + z * wb * s).setColor(cb & 0xFFFFFF);
			vc.addVertex(g.m, ax + x * wa * s, ay + y * wa * s, az + z * wa * s).setColor(ca & 0xFFFFFF);
		}
	}

	/** A round patch of light spanned by {@code u} and {@code v}, from {@code in} in the middle to {@code out} at its edge. */
	static void disc(Brush g, Vec3 c, Vector3f u, Vector3f v, float r, int in, int out) {
		float k = (float) Mth.clamp((c.distanceTo(g.eye) - 0.4) / 1.3, 0, 1);
		in = fade(in, k);
		out = fade(out, k);
		float x = (float) (c.x - g.eye.x), y = (float) (c.y - g.eye.y), z = (float) (c.z - g.eye.z);
		int n = 16;
		for (int i = 0; i < n; i += 2) {
			g.vc.addVertex(g.m, x, y, z).setColor(in);
			for (int j = 0; j < 3; j++) {
				float a = (i + j) * Mth.TWO_PI / n, p = Mth.cos(a) * r, q = Mth.sin(a) * r;
				g.vc.addVertex(g.m, x + u.x() * p + v.x() * q, y + u.y() * p + v.y() * q, z + u.z() * p + v.z() * q).setColor(out);
			}
		}
	}

	static void glow(Brush g, Vec3 c, float r, int in, int out) {
		disc(g, c, turned != null ? turned[0] : g.cam.getLeftVector(), turned != null ? turned[1] : g.cam.getUpVector(), r, in, out);
	}

	// ---------------------------------------------------------------- what joins the rings

	/**
	 * Energy along a line.
	 * @param line   the way, 0..1
	 * @param seg    how many pieces, {@code len} its length in blocks
	 * @param wide   how far the strands stray from the line
	 * @param strong 0..1
	 */
	static void bond(Brush g, RingInk ink, DoubleFunction<Vec3> line, int seg, double len, float wide, int seed, float strong) {
		if (strong < 0.02f || seg < 1) {
			return;
		}
		Vec3[] at = new Vec3[seg + 1], a = new Vec3[seg + 1], b = new Vec3[seg + 1];
		for (int i = 0; i <= seg; i++) {
			at[i] = line.apply(i / (double) seg);
		}
		for (int i = 0; i <= seg; i++) {
			Vec3 d = at[Math.min(seg, i + 1)].subtract(at[Math.max(0, i - 1)]);
			a[i] = RingPaths.side(d);
			b[i] = a[i].cross(d.lengthSqr() < 1.0e-9 ? new Vec3(0, 1, 0) : d.normalize());
		}
		boolean far = g.cam != null && at[seg / 2].distanceToSqr(g.eye) > 34 * 34;
		if (ink.cool) {
			lightning(g, ink, at, a, b, seg, len, wide, seed, strong, far);
		} else {
			molten(g, ink, at, a, b, seg, len, wide, seed, strong, far);
		}
	}

	private static float ends(int i, int seg) {
		float f = i / (float) seg;
		return Math.min(1, Math.min(f, 1 - f) * 7 + 0.12f);
	}

	private static void molten(Brush g, RingInk ink, Vec3[] at, Vec3[] a, Vec3[] b, int seg, double len, float wide, int seed, float strong, boolean far) {
		double time = g.time;
		for (int i = 0; i < seg; i++) {
			double x = i / (double) seg * len;
			soft(g, at[i], at[i + 1], wide * (1.8f + 1.6f * noise(x * 1.3 - time * 0.12, seed)), wide * (1.8f + 1.6f * noise(x * 1.3 + len / seg * 1.3 - time * 0.12, seed)), ink.at(0.2f, 0.42f * strong),
					ink.at(0.2f, 0.42f * strong));
		}
		int strands = far ? 1 : 4;
		for (int s = 0; s < strands; s++) {
			int k = seed * 31 + s * 7;
			Vec3 last = null;
			float wl = 0;
			int cl = 0;
			for (int i = 0; i <= seg; i++) {
				double x = i / (double) seg * len;
				float e = ends(i, seg);
				double tw = x * 1.9 - time * 0.33 + s * 1.7;
				double ox = (Math.cos(tw) * 0.6 + (noise(x * 2.6 - time * 0.21, k) - 0.5) * 2.2) * wide * e, oy = (Math.sin(tw) * 0.6 + (noise(x * 2.6 - time * 0.21, k + 3) - 0.5) * 2.2) * wide * e;
				Vec3 p = at[i].add(a[i].scale(ox)).add(b[i].scale(oy));
				float fat = noise(x * 3.4 + time * 0.17, k + 5), heat = noise(x * 1.8 - time * 0.3, k + 9);
				float w = wide * (s == 0 ? 0.16f + 0.42f * fat : 0.05f + 0.34f * fat * fat) * (0.5f + 0.5f * e);
				int c = ink.at(s == 0 ? 0.62f + 0.38f * heat : 0.15f + 0.6f * heat, (s == 0 ? 0.95f : 0.85f) * strong);
				if (last != null) {
					line(g, last, p, wl, w, cl, c);
				}
				// frayed: a thread comes loose and curls back
				int beat = Mth.floor(time / 4 + i * 0.37 + s * 0.5);
				if (!far && s > 0 && i > 0 && i < seg && hash(i * 5 + beat, k + 11) > 0.8f) {
					float grow = (float) ((time / 4 + i * 0.37 + s * 0.5) - beat);
					Vec3 back = at[i - 1].subtract(at[i]).normalize(), out = a[i].scale(jag(i + beat, k + 13)).add(b[i].scale(jag(i + beat, k + 17))).add(0, 0.35, 0), q = p;
					float l = wide * (1.6f + 2.4f * hash(i + beat, k + 19)) * (0.35f + 0.65f * grow), w0 = wide * 0.16f * (1 - grow * 0.6f);
					for (int j = 0; j < 3; j++) {
						Vec3 n = q.add(back.scale(l * (0.16 + 0.16 * j))).add(out.scale(l * (0.42 - 0.12 * j)));
						line(g, q, n, w0 * (1 - j / 3f), w0 * (1 - (j + 1) / 3f), ink.at(0.6f - 0.2f * j, strong * (1 - grow) * (1 - j * 0.25f)), ink.at(0.4f - 0.2f * j, strong * (1 - grow) * (0.75f - j * 0.25f)));
						q = n;
					}
				}
				last = p;
				wl = w;
				cl = c;
			}
		}
	}

	private static void lightning(Brush g, RingInk ink, Vec3[] at, Vec3[] a, Vec3[] b, int seg, double len, float wide, int seed, float strong, boolean far) {
		double time = g.time;
		for (int i = 0; i < seg; i++) {
			float w = wide * (3.0f + 1.4f * noise(i * 0.4 - time * 0.2, seed));
			soft(g, at[i], at[i + 1], w, w, ink.at(0.35f, 0.34f * strong), ink.at(0.35f, 0.34f * strong));
		}
		int bolts = far ? 1 : 3;
		for (int s = 0; s < bolts; s++) {
			double beatAt = time / (1.5 + s * 0.7) + s * 0.4;
			int beat = Mth.floor(beatAt), k = seed * 37 + s * 101 + beat * 13;
			float on = strong * (s == 0 ? 0.85f + 0.15f * hash(beat, seed) : hash(beat, seed + s) > 0.3f ? 0.8f * (1 - 0.6f * (float) (beatAt - beat)) : 0);
			if (on < 0.05f) {
				continue;
			}
			float stray = wide * (s == 0 ? 1.3f : 2.6f);
			Vec3 last = null;
			for (int i = 0; i <= seg; i++) {
				float e = ends(i, seg);
				Vec3 p = at[i].add(a[i].scale(jag(i, k) * stray * e)).add(b[i].scale(jag(i, k + 1) * stray * e));
				if (last != null) {
					bolt(g, ink, last, p, wide * (s == 0 ? 0.24f : 0.15f), on);
				}
				if (!far && i > 0 && i < seg && hash(i, k + 2) > (s == 0 ? 0.80f : 0.88f)) {
					Vec3 out = a[i].scale(jag(i, k + 3)).add(b[i].scale(jag(i, k + 4)));
					Vec3 way = at[i + 1].subtract(at[i]).normalize().scale(0.7).add(out.lengthSqr() < 1.0e-4 ? a[i] : out.normalize());
					branch(g, ink, p, way.normalize(), wide * (3.5f + 6 * hash(i, k + 5)), wide * 0.13f, on, k + i);
				}
				last = p;
			}
		}
	}

	/** One straight piece of lightning: a coloured glow round a white-hot thread. */
	private static void bolt(Brush g, RingInk ink, Vec3 a, Vec3 b, float w, float on) {
		soft(g, a, b, w * 2.6f, w * 2.6f, ink.at(0.5f, 0.75f * on), ink.at(0.5f, 0.75f * on));
		line(g, a, b, w * 0.42f, w * 0.42f, ink.at(0.96f, on), ink.at(0.96f, on));
	}

	/** A jagged side branch from {@code p}, thinning out. */
	static void branch(Brush g, RingInk ink, Vec3 p, Vec3 way, float len, float w, float on, int seed) {
		Vec3 s = RingPaths.side(way), u = s.cross(way);
		int n = 4;
		for (int j = 0; j < n; j++) {
			Vec3 q = p.add(way.scale(len / n)).add(s.scale(jag(j, seed + 71) * len * 0.16)).add(u.scale(jag(j, seed + 73) * len * 0.16));
			bolt(g, ink, p, q, w * (1 - j / (float) n), on * (1 - j * 0.2f));
			p = q;
		}
	}

	/** The glow that clings to a ring in the air: energy running round its rim. */
	static void rim(Brush g, RingInk ink, RingShapes.Place at, int seed, float strong) {
		double d = at.pos.distanceToSqr(g.eye);
		if (d > 40 * 40) {
			return;
		}
		int n = Mth.clamp((int) (at.r * 26), 8, 44);
		Quaternionf q = at.rot;
		Vector3f v = new Vector3f();
		float r = at.r * 1.07f + 0.012f;
		DoubleFunction<Vec3> hoop = f -> {
			float w = (float) (f * Mth.TWO_PI);
			q.transform(v.set(Mth.cos(w) * r, 0, Mth.sin(w) * r));
			return at.pos.add(v.x, v.y, v.z);
		};
		if (d > 18 * 18) {
			for (int i = 0; i < n; i++) {
				soft(g, hoop.apply(i / (double) n), hoop.apply((i + 1) / (double) n), 0.06f, 0.06f, ink.at(0.45f, 0.5f * strong), ink.at(0.45f, 0.5f * strong));
			}
			return;
		}
		// an arc of it, wandering round
		double from = noise(g.time * 0.05, seed) * 2 + g.time * 0.03, part = 0.35 + 0.3 * noise(g.time * 0.11, seed + 1);
		for (int i = 0; i < n; i++) {
			float w = 0.035f + 0.05f * noise(i * 0.7 - g.time * 0.25, seed);
			soft(g, hoop.apply(i / (double) n), hoop.apply((i + 1) / (double) n), w, w, ink.at(0.4f, 0.5f * strong), ink.at(0.4f, 0.5f * strong));
		}
		bond(g, ink, f -> hoop.apply(from + f * part), Math.max(4, (int) (n * part)), at.r * Mth.TWO_PI * part, 0.022f + 0.012f * Math.min(2, at.r), seed, strong);
	}

	/** The colour screen's glowing ring (radius 1 in {@code m}): the same energy round its rim, looked at from the front. */
	static void menu(net.minecraft.client.renderer.MultiBufferSource buffers, Matrix4f m, RingInk ink, float time) {
		Vector3f eye = new Matrix4f(m).invert().transformPosition(new Vector3f(m.m30(), m.m31(), 4000));
		Vec3 e = new Vec3(eye.x, eye.y, eye.z);
		Matrix4f at = new Matrix4f(m).translate(eye);
		Brush g = new Brush(buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.GLOW), at, null, e, time);
		for (int s = 0; s < 2; s++) {
			double from = s * 0.5 + time * 0.01;
			bond(g, ink, f -> {
				double w = (from + f * 0.42) * Mth.TWO_PI;
				return new Vec3(Math.cos(w) * 1.17, 0, Math.sin(w) * 1.17);
			}, 20, 3, 0.07f, 5 + s, 1);
		}
	}

	// ---------------------------------------------------------------- the ball

	/** The energy ball: a white-hot heart in a boiling shell, flames or arcs licking off it. {@code r} in blocks, {@code k} how full. */
	static void ball(Brush g, RingInk ink, Vec3 c, float r, float k, int seed) {
		double t = g.time;
		float beat = 1 + 0.05f * Mth.sin((float) t * 0.9f) + 0.05f * noise(t * 0.7, seed);
		r *= beat;
		glow(g, c, r * 3.1f, ink.at(0.25f, 0.40f), ink.at(0.2f, 0));
		// what comes off it: behind the shell
		Vector3f l = g.cam.getLeftVector(), u = g.cam.getUpVector();
		int licks = ink.cool ? 7 : 13;
		for (int i = 0; i < licks; i++) {
			int step = Mth.floor(t / (ink.cool ? 2 : 6) + i * 0.31);
			float in = (float) (t / (ink.cool ? 2 : 6) + i * 0.31 - step), a = Mth.TWO_PI * (i + hash(i + step, seed) * 0.8f) / licks;
			Vec3 way = new Vec3(l.x * Mth.cos(a) + u.x * Mth.sin(a), l.y * Mth.cos(a) + u.y * Mth.sin(a), l.z * Mth.cos(a) + u.z * Mth.sin(a));
			Vec3 p = c.add(way.scale(r * 0.9));
			float len = r * (0.7f + 1.1f * hash(i * 3 + step, seed + 1)) * (0.5f + 0.5f * k);
			if (ink.cool) {
				branch(g, ink, p, way, len * 1.5f, 0.05f * r + 0.012f, 1 - in * 0.7f, seed + i * 17 + step * 5);
				continue;
			}
			float rise = Mth.sin(in * Mth.PI);
			for (int j = 0; j < 4; j++) { // a tongue of flame, bending upwards
				Vec3 q = p.add(way.scale(len * 0.26 * (1 - j * 0.15))).add(0, len * (0.05 + 0.07 * j), 0).add(new Vec3(l).scale(jagged(t, i, seed) * len * 0.09 * j));
				float wa = r * 0.30f * (1 - j / 4f) * rise, wb = r * 0.30f * (1 - (j + 1) / 4f) * rise;
				soft(g, p, q, wa * 1.7f, wb * 1.7f, ink.at(0.25f, 0.8f), ink.at(0.1f, 0.7f * (1 - j / 4f)));
				line(g, p, q, wa * 0.42f, wb * 0.42f, ink.at(0.75f - j * 0.15f, 0.9f), ink.at(0.6f - j * 0.15f, 0.8f * (1 - j / 4f)));
				p = q;
			}
		}
		glow(g, c, r * 1.18f, ink.at(0.55f, 0.95f), ink.at(0.22f, 0.25f));
		glow(g, c, r * 0.72f, ink.at(0.98f, 0.95f), ink.at(0.62f, 0.1f));
		// the shell: bands of light rolling over it
		for (int i = 0; i < 6; i++) {
			Quaternionf q = new Quaternionf().rotateY((float) (t * (0.13 + 0.03 * i) + i * 1.9)).rotateX(i * 1.31f + (float) t * 0.05f);
			Vec3 last = null;
			float wl = 0;
			for (int j = 0; j <= 14; j++) {
				float w = Mth.TWO_PI * (j / 14f * 0.62f + noise(t * 0.06, seed + i)), wob = 1.02f + 0.16f * (noise(j * 0.8 - t * 0.35, seed + i * 5) - 0.4f);
				Vector3f v = q.transform(new Vector3f(Mth.cos(w) * r * wob, 0.18f * r * Mth.sin(j * 1.3f + i), Mth.sin(w) * r * wob));
				Vec3 p = c.add(v.x, v.y, v.z);
				float wn = r * 0.09f * Mth.sin(Mth.PI * j / 14f);
				if (last != null) {
					line(g, last, p, wl, wn, ink.at(0.35f + 0.6f * noise(j * 0.9 - t * 0.4, seed + i), 0.85f), ink.at(0.35f + 0.6f * noise(j * 0.9 + 0.9 - t * 0.4, seed + i), 0.85f));
				}
				last = p;
				wl = wn;
			}
		}
	}

	private static float jagged(double t, int i, int seed) {
		return noise(t * 0.3 + i, seed + i) * 2 - 1;
	}

	/** Light on the ground under something bright: {@code k} its strength. */
	static void pool(Brush g, RingInk ink, Vec3 from, float r, float k) {
		var level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		HitResult hit = level.clip(new ClipContext(from, from.add(0, -3.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		if (hit.getType() == HitResult.Type.BLOCK && !hit.getLocation().equals(from)) {
			float fall = (float) (1 - from.distanceTo(hit.getLocation()) / 3.5);
			disc(g, hit.getLocation().add(0, 0.025, 0), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), r, ink.at(0.45f, 0.5f * k * fall), ink.at(0.3f, 0));
		}
	}

	// ---------------------------------------------------------------- hits

	private static final int MAX_FLASHES = 28;
	private static final double LIFE = 13;

	private record Flash(Vec3 at, Vec3 ground, RingInk ink, float power, double born, int seed) {
	}

	private static final ArrayDeque<Flash> FLASHES = new ArrayDeque<>();

	static void clear() {
		FLASHES.clear();
	}

	/** Something was struck at {@code at}: a white-hot flash, then haze, a burst of sparks and light on the ground. {@code power} 0..1.5. */
	static void impact(Vec3 at, RingInk ink, float power) {
		var level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		HitResult hit = level.clip(new ClipContext(at, at.add(0, -2.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		FLASHES.addLast(new Flash(at, hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().add(0, 0.03, 0) : null, ink, power, ShangClock.now(), RND.nextInt(1 << 20)));
		if (FLASHES.size() > MAX_FLASHES) {
			FLASHES.removeFirst();
		}
		int n = Math.round((ink.cool ? 8 : 15) * (0.5f + power));
		for (int i = 0; i < n; i++) {
			Vec3 v = new Vec3(RND.nextGaussian(), RND.nextGaussian() * 0.8 + 0.35, RND.nextGaussian()).normalize().scale((0.08 + 0.26 * RND.nextDouble()) * (0.7 + power * 0.6));
			RingSparks.add(at, v, 7 + RND.nextInt(11), 0.012f + 0.014f * RND.nextFloat(), false, ink);
		}
	}

	static void flashes(Brush g) {
		FLASHES.removeIf(f -> g.time - f.born > LIFE || g.time < f.born - 1);
		for (Flash f : FLASHES) {
			float t = (float) (g.time - f.born), k = 1 - t / (float) LIFE, z = 0.55f + 0.75f * f.power;
			RingInk ink = f.ink;
			glow(g, f.at, z * (0.7f + 0.75f * (1 - k * k)), ink.at(0.35f, 0.5f * k * k), ink.at(0.2f, 0));
			if (t < 4) {
				float w = 1 - t / 4;
				glow(g, f.at, z * (0.32f + 0.05f * t), ink.at(1, 0.95f * w), ink.at(0.6f, 0.12f * w));
			}
			if (t < 6) { // spikes of light, or arcs, all ways
				int n = ink.cool ? 6 : 8;
				for (int i = 0; i < n; i++) {
					int s = f.seed + i * 13 + (ink.cool ? Mth.floor(t / 1.5) * 7 : 0);
					Vec3 way = new Vec3(jag(1, s), jag(2, s) * 0.8 + 0.15, jag(3, s));
					if (way.lengthSqr() < 0.02) {
						continue;
					}
					way = way.normalize();
					float len = z * (0.6f + 0.9f * hash(4, s)), on = 1 - t / 6;
					if (ink.cool) {
						branch(g, ink, f.at, way, len * 1.3f, 0.035f * z, on, s);
					} else {
						float d = len * (0.25f + t * 0.17f);
						line(g, f.at.add(way.scale(d)), f.at.add(way.scale(d + len * 0.5 * on)), 0.028f * z * on, 0, ink.at(0.85f, on), ink.at(0.4f, on * 0.6f));
					}
				}
			}
			if (f.ground != null) {
				disc(g, f.ground, new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), z * 1.7f, ink.at(0.45f, 0.5f * k * k), ink.at(0.3f, 0));
				if (ink.cool && t < 9) { // it crawls away over the ground
					for (int i = 0; i < 4; i++) {
						int s = f.seed + 200 + i * 29;
						float a = Mth.TWO_PI * (i + hash(1, s)) / 4, d0 = z * 0.1f * t, on = 1 - t / 9;
						Vec3 p = f.ground.add(Mth.cos(a) * d0, 0, Mth.sin(a) * d0);
						for (int j = 0; j < 4; j++) {
							a += jag(j + Mth.floor(t / 2) * 5, s) * 0.9f;
							Vec3 q = p.add(Mth.cos(a) * z * 0.34, 0, Mth.sin(a) * z * 0.34);
							bolt(g, ink, p, q, 0.045f * (1 - j / 5f), on);
							p = q;
						}
					}
				}
			}
		}
	}
}
