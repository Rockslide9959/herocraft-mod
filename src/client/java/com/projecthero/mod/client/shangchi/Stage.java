package com.projecthero.mod.client.shangchi;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.shangchi.rings.EnergyRing;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: one frame of a cutscene of the Temple Master's fight ({@link MasterStage}): what a {@link MasterScene} draws with. All places
 * are the scene's own (blocks from its middle, north = away from his pedestal), whichever way the temple stands in the world. Solid things are drawn
 * at once, smoke and light after them.
 */
final class Stage {
	private static final ResourceLocation[] SMOKE = new ResourceLocation[8];

	static {
		for (int i = 0; i < SMOKE.length; i++) {
			SMOKE[i] = ResourceLocation.withDefaultNamespace("textures/particle/big_smoke_" + i + ".png");
		}
	}

	final ClientLevel level;
	final PoseStack pose;
	final MultiBufferSource buffers;
	/** Where the camera is, in the scene. */
	final Vec3 eye;
	final Vector3f left, up;
	/** Seconds since it began. */
	final double t;
	final double partial;
	RingInk ink;
	/** Only the figures, in one colour (an impact frame), or 0. */
	int flat;
	/** How much of the figure that is drawn is gone already, from its feet up. */
	double gone;
	private final Vec3 origin;
	private final float turn;
	private final Camera cam;
	private final List<Runnable> smoke = new ArrayList<>(), light = new ArrayList<>();

	Stage(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Camera cam, Vec3 origin, float turn, double t, double partial, RingInk ink) {
		this.level = level;
		this.pose = pose;
		this.buffers = buffers;
		this.cam = cam;
		this.origin = origin;
		this.turn = turn;
		this.t = t;
		this.partial = partial;
		this.ink = ink;
		eye = local(origin, turn, cam.getPosition());
		Quaternionf back = new Quaternionf().rotateY(-turn);
		left = back.transform(new Vector3f(cam.getLeftVector()));
		up = back.transform(new Vector3f(cam.getUpVector()));
	}

	static Vec3 local(Vec3 origin, float turn, Vec3 world) {
		return world.subtract(origin).yRot(-turn);
	}

	static Vec3 world(Vec3 origin, float turn, Vec3 local) {
		return local.yRot(turn).add(origin);
	}

	Vec3 world(Vec3 local) {
		return world(origin, turn, local);
	}

	/** Which way the scene's north is in the world. */
	float turn() {
		return turn;
	}

	int lit(Vec3 p) {
		return LevelRenderer.getLightColor(level, BlockPos.containing(world(p)));
	}

	/** The pose stack is the scene's from here to {@link #end}. */
	void begin() {
		pose.pushPose();
		pose.mulPose(new Quaternionf().rotateY(turn));
	}

	/** Smoke, then light. */
	void end() {
		smoke.forEach(Runnable::run);
		smoke.clear();
		RingFire.turned = new Vector3f[] { left, up };
		try {
			light.forEach(Runnable::run);
		} finally {
			RingFire.turned = null;
			light.clear();
		}
		pose.popPose();
	}

	/** To {@code p}, with the pose stack pushed. */
	void push(Vec3 p) {
		pose.pushPose();
		pose.translate(p.x - eye.x, p.y - eye.y, p.z - eye.z);
	}

	private RingFire.Brush brush() {
		return new RingFire.Brush(buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.GLOW), pose.last().pose(), cam, eye, ShangClock.now());
	}

	/** Draws with light, after everything solid. */
	void glowing(java.util.function.Consumer<RingFire.Brush> draw) {
		light.add(() -> draw.accept(brush()));
	}

	// ---------------------------------------------------------------- numbers

	static double clamp(double v) {
		return Mth.clamp(v, 0, 1);
	}

	/** 0..1 from {@code a} to {@code b}, eased. */
	static double smooth(double a, double b, double x) {
		double k = clamp((x - a) / (b - a));
		return k * k * (3 - 2 * k);
	}

	static double seg(double t, double a, double b) {
		return clamp((t - a) / (b - a));
	}

	static double lerp(double a, double b, double u) {
		return a + (b - a) * u;
	}

	static double inOut(double t, double a, double b, double c, double d) {
		return smooth(a, b, t) * (1 - smooth(c, d, t));
	}

	static float hash(int a, int b) {
		return RingFire.hash(a, b);
	}

	/** Smooth noise, -1..1. */
	static double noise(double x, int seed) {
		return RingFire.noise(x, seed) * 2 - 1;
	}

	/** The way round after {@code t} seconds, for speeds given as (time, radians a second) pairs; the laps a little uneven, so that no ring ever seems to stand still. */
	static double turned(double t, double... keys) {
		double a = 0;
		if (t > keys[0]) {
			int n = keys.length;
			boolean in = false;
			for (int i = 2; i < n && !in; i += 2) {
				double t0 = keys[i - 2], w0 = keys[i - 1], t1 = keys[i], w1 = keys[i + 1];
				if (t <= t1) {
					double u = t - t0;
					a += w0 * u + (w1 - w0) * u * u / (2 * (t1 - t0));
					in = true;
				} else {
					a += (w0 + w1) / 2 * (t1 - t0);
				}
			}
			if (!in) {
				a += keys[n - 1] * (t - keys[n - 2]);
			}
		}
		return a + 0.4 * Math.sin(a * 0.37);
	}

	static Vec3 v(double x, double y, double z) {
		return new Vec3(x, y, z);
	}

	/** The yaw (of a {@link Mime.Rig}) that looks that way. */
	static double facing(double dx, double dz) {
		return Math.atan2(-dx, -dz);
	}

	static Vec3 circle(Vec3 c, Vec3 axis, double r, double a) {
		return EnergyRing.at(c, EnergyRing.plane(axis), r, a);
	}

	// ---------------------------------------------------------------- the camera

	/** Where it is, its right, up and forward, and how wide it sees (degrees; 0 = the player's own). */
	record Shot(Vec3 eye, Vec3 right, Vec3 up, Vec3 ahead, double fov) {
		/** From {@code eye} to {@code at}. {@code shake}: {@link Stage#shake}. */
		static Shot at(Vec3 eye, Vec3 at, double fov, double roll, Vec3 shake) {
			Vec3 f = at.subtract(eye).normalize(), r = right(f), u = r.cross(f);
			eye = eye.add(r.scale(shake.x * 0.35)).add(u.scale(shake.y * 0.35));
			f = f.add(r.scale(shake.x * 0.1)).add(u.scale(shake.y * 0.1)).normalize();
			r = right(f);
			u = r.cross(f);
			roll += shake.z * 0.08;
			double c = Math.cos(roll), s = Math.sin(roll);
			return new Shot(eye, r.scale(c).add(u.scale(s)), u.scale(c).subtract(r.scale(s)), f, fov);
		}

		/** Somebody's own eyes: yaw 0 = south, turning right; pitch up. */
		static Shot look(Vec3 eye, double yaw, double pitch, double roll, double fov, Vec3 shake) {
			yaw += shake.x * 0.05;
			pitch += shake.y * 0.05;
			roll += shake.z * 0.07;
			Vec3 f0 = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), r0 = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
			Vec3 f = f0.scale(Math.cos(pitch)).add(0, Math.sin(pitch), 0), u0 = r0.cross(f);
			double c = Math.cos(roll), s = Math.sin(roll);
			Vec3 r = r0.scale(c).subtract(u0.scale(s)), u = u0.scale(c).add(r0.scale(s));
			return new Shot(eye.add(r.scale(shake.x * 0.25)).add(u.scale(shake.y * 0.25)), r, u, f, fov);
		}

		private static Vec3 right(Vec3 f) {
			Vec3 r = f.cross(new Vec3(0, 1, 0));
			return r.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : r.normalize();
		}

		/** The same in the world. */
		Shot in(Vec3 origin, float turn) {
			return new Shot(world(origin, turn, eye), right.yRot(turn), up.yRot(turn), ahead.yRot(turn), fov);
		}

		/** His own body hung under his eyes: only arms and legs are seen. */
		Mime.Rig own(Mime p, double y, double z) {
			double k = Math.tan(fov * Math.PI / 360) / Math.tan(35 * Math.PI / 180);
			Vec3 r = right.scale(k), u = up.scale(k);
			return new Mime.Rig(p, eye.add(u.scale(-1.62 + y)).add(ahead.scale(z)), 0, true, frame(r, u, ahead)).unseen(true, true);
		}

		/** The same, lying {@code tilt} away from what he looks at (0 = standing under the camera, half pi = straight ahead). */
		Mime.Rig lying(Mime p, double tilt, double wide, double lean) {
			double k = Math.pow(Math.tan(fov * Math.PI / 360) / Math.tan(35 * Math.PI / 180), wide), c = Math.cos(tilt), s = Math.sin(tilt);
			Matrix4f f = frame(way(1, 0, 0, k, lean), way(0, c, -s, k, lean), way(0, s, c, k, lean));
			Vec3 neck = new Mime.Rig(p, eye, 0, true, f).neck();
			return new Mime.Rig(p, eye.subtract(neck.subtract(eye)).add(way(0, -0.33, 0.16, k, lean)), 0, true, f).unseen(true, false);
		}

		private Vec3 way(double x, double y, double z, double k, double lean) {
			double c = Math.cos(lean), s = Math.sin(lean);
			return right.scale((x * c - y * s) * k).add(up.scale((x * s + y * c) * k)).add(ahead.scale(z));
		}

		private static Matrix4f frame(Vec3 r, Vec3 u, Vec3 f) {
			return new Matrix4f((float) r.x, (float) r.y, (float) r.z, 0, (float) u.x, (float) u.y, (float) u.z, 0, (float) -f.x, (float) -f.y, (float) -f.z, 0, 0, 0, 0, 1);
		}

		Quaternionf rotation() {
			return new Quaternionf().setFromNormalized(new Matrix3f((float) right.x, (float) right.y, (float) right.z, (float) up.x, (float) up.y, (float) up.z, (float) -ahead.x,
					(float) -ahead.y, (float) -ahead.z));
		}
	}

	/** (time, strength, how long) each: dies away fast. */
	static Vec3 shake(double t, double... hits) {
		double a = 0, calm = ShangComfort.calm() ? 0.25 : 1;
		for (int i = 0; i + 2 < hits.length; i += 3) {
			double u = (t - hits[i]) / hits[i + 2];
			if (u >= 0 && u < 1) {
				a += calm * hits[i + 1] * (1 - u) * (1 - u);
			}
		}
		return a == 0 ? Vec3.ZERO : new Vec3(noise(t * 17, 1) * a, noise(t * 19, 2) * a, noise(t * 23, 3) * a * 0.6);
	}

	static Vec3 tremble(double t, double a) {
		a *= ShangComfort.calm() ? 0.25 : 1;
		return new Vec3(noise(t * 13, 7) * a, noise(t * 14, 8) * a, 0);
	}

	// ---------------------------------------------------------------- metal

	/** One small metal ring, its hole along {@code axis}. */
	void ring(Vec3 at, Vec3 axis, double r, double heat, int seed, double spin) {
		if (flat != 0) {
			return;
		}
		RingInk k = ink;
		push(at);
		pose.mulPose(RingMesh.along(axis.lengthSqr() < 1.0e-8 ? new Vec3(0, 1, 0) : axis).rotateY((float) spin));
		float q = com.projecthero.mod.shangchi.rings.RingPaths.fit((float) r);
		RingMesh.draw(pose.last(), buffers, lit(at), k, q, q, Math.min(0.08f, q * 0.13f), Math.min(0.12f, 0.04f + q * 0.05f), 0, (float) heat, seed, (float) ShangClock.now(), 0,
				at.distanceToSqr(eye) > 28 * 28);
		pose.popPose();
	}

	/** One small ring in free flight, with its trail: {@code at} gives its place at a time (seconds). */
	void flyer(DoubleFunction<Vec3> at, double r, int i, double from, double len) {
		Vec3 p = at.apply(t), way = at.apply(t + 0.015).subtract(at.apply(t - 0.015));
		ring(p, way, r, 1, i, t * 9);
		int n = 14;
		Vec3[] tail = new Vec3[n];
		for (int q = 0; q < n; q++) {
			tail[q] = at.apply(Math.max(from, t - q * len / (n - 1)));
		}
		double w = Math.max(0.05, r * 0.55);
		ribbon(tail, u -> w * (1 - u), 0.5, u -> 0.6 * (1 - u), true);
		ribbon(tail, u -> w * 0.3 * (1 - u), 0.9, u -> 0.9 * (1 - u), false);
		glow(p, r * 2 + 0.12, 0.5, 0.45);
	}

	/**
	 * An energy ring round {@code c}: {@code n} small rings race in it, the first at {@code phase} (radians, {@link #turned}) the way {@code dir}.
	 * @param close 0 no trails .. 1 one band; {@code half} half its height; {@code size} of the small rings
	 */
	void band(Vec3 c, Vec3 axis, double radius, int n, double phase, int dir, double close, double half, double size, double strong, int id) {
		Vec3[] plane = EnergyRing.plane(axis);
		RingInk k = ink;
		for (int i = 0; i < n; i++) {
			double a = phase * dir + i * Math.PI * 2 / n;
			ring(EnergyRing.at(c, plane, radius, a), EnergyRing.at(Vec3.ZERO, plane, 1, a + Math.PI / 2), size, 1, id + i, ShangClock.now() * 0.4);
		}
		glowing(g -> RingBand.phase(g, k, a -> EnergyRing.at(c, plane, radius, a), c, radius, axis.normalize().scale(half), n, phase * dir, dir, t * 20, (float) close, (float) strong));
	}

	// ---------------------------------------------------------------- light

	/** Along points; how wide and how strong at 0..1 of the way. */
	void ribbon(Vec3[] p, DoubleUnaryOperator wide, double heat, DoubleUnaryOperator alpha, boolean soft) {
		RingInk k = ink;
		glowing(g -> {
			for (int i = 0; i + 1 < p.length; i++) {
				double u = i / (p.length - 1.0), w = (i + 1) / (p.length - 1.0);
				float wa = (float) wide.applyAsDouble(u), wb = (float) wide.applyAsDouble(w);
				int ca = k.at((float) heat, (float) alpha.applyAsDouble(u)), cb = k.at((float) heat, (float) alpha.applyAsDouble(w));
				if (p[i].distanceToSqr(p[i + 1]) < 1.0e-7) {
					continue;
				}
				if (soft) {
					RingFire.soft(g, p[i], p[i + 1], wa, wb, ca, cb);
				} else {
					RingFire.line(g, p[i], p[i + 1], wa, wb, ca, cb);
				}
			}
		});
	}

	/** A plain streak: wind, speed. */
	void streak(Vec3 a, Vec3 b, double w, int rgb, double alpha) {
		int c = (int) (255 * clamp(alpha)) << 24 | rgb;
		if (alpha > 0.02 && flat == 0) {
			glowing(g -> {
				Vec3 m = a.lerp(b, 0.5);
				RingFire.line(g, a, m, 0, (float) w, c & 0xFFFFFF, c);
				RingFire.line(g, m, b, (float) w, 0, c, c & 0xFFFFFF);
			});
		}
	}

	void glow(Vec3 p, double r, double heat, double alpha) {
		RingInk k = ink;
		if (alpha > 0.01) {
			glowing(g -> RingFire.glow(g, p, (float) r, k.at((float) heat, (float) alpha), k.at((float) (heat * 0.6), 0)));
		}
	}

	/** Lightning: it jumps about 20 times a second. */
	void bolt(Vec3 a, Vec3 b, double w, double jag, double alpha, int seed, int n) {
		int beat = Mth.floor(t * 20);
		Vec3[] plane = EnergyRing.plane(b.subtract(a).lengthSqr() < 1.0e-6 ? new Vec3(0, 1, 0) : b.subtract(a)), p = new Vec3[n + 1];
		for (int i = 0; i <= n; i++) {
			double u = i / (double) n, e = Math.sin(Math.PI * u) * jag, r = hash(i + beat * 31, seed) * 2 - 1, s = hash(i + beat * 31, seed + 77) * 2 - 1;
			p[i] = a.lerp(b, u).add(plane[0].scale(r * e)).add(plane[1].scale(s * e));
		}
		ribbon(p, u -> w * 4, 0.45, u -> alpha * 0.4, true);
		ribbon(p, u -> w, 0.95, u -> alpha, false);
	}

	/** Strands of energy winding along a line. */
	void strands(Vec3[] p, double wide, double alpha, int n, int seed) {
		ribbon(p, u -> wide * 2.4, 0.4, u -> alpha * 0.4 * (1 - 0.5 * u), true);
		for (int s = 0; s < n; s++) {
			Vec3[] q = new Vec3[p.length];
			for (int i = 0; i < p.length; i++) {
				Vec3 d = p[Math.min(p.length - 1, i + 1)].subtract(p[Math.max(0, i - 1)]);
				Vec3[] plane = EnergyRing.plane(d.lengthSqr() < 1.0e-8 ? new Vec3(0, 1, 0) : d);
				double a = i * 0.55 - t * 5 + s * Mth.TWO_PI / n, r = wide * (0.45 + 0.5 * RingFire.noise(i * 0.6 - t * 3 + 500, s * 9 + seed));
				q[i] = p[i].add(plane[0].scale(Math.cos(a) * r)).add(plane[1].scale(Math.sin(a) * r));
			}
			ribbon(q, u -> wide * 0.16, 0.9, u -> alpha * (1 - 0.4 * u), false);
		}
	}

	/** A flat ring of light growing on the ground, or square to {@code up}. */
	void shock(Vec3 c, double r, double w, double alpha, Vec3 up) {
		if (alpha <= 0.01) {
			return;
		}
		RingInk k = ink;
		Vec3[] plane = EnergyRing.plane(up);
		glowing(g -> {
			int n = 56, in = k.at(0.85f, (float) alpha), out = k.at(0.4f, 0);
			for (int i = 0; i < n; i++) {
				double a = i * Mth.TWO_PI / n, b = (i + 1) * Mth.TWO_PI / n;
				for (int s = -1; s <= 1; s += 2) {
					double e = Math.max(0, r + s * w);
					RingBand.quad(g, EnergyRing.at(c, plane, r, a), EnergyRing.at(c, plane, r, b), EnergyRing.at(c, plane, e, b), EnergyRing.at(c, plane, e, a), in, in, out, out);
				}
			}
		});
	}

	void shock(Vec3 c, double r, double w, double alpha) {
		shock(c, r, w, alpha, new Vec3(0, 1, 0));
	}

	/** A wall of light standing on ({@code h} > 0) or hanging from a circle; it ends {@code out} wide. */
	void curtain(Vec3 c, double radius, double out, double h, double alpha, int seed) {
		if (alpha <= 0.01) {
			return;
		}
		RingInk k = ink;
		glowing(g -> {
			int n = 40;
			for (int i = 0; i < n; i++) {
				double a = i * Mth.TWO_PI / n, b = (i + 1) * Mth.TWO_PI / n, w = 0.35 + 0.65 * RingFire.noise(i * 0.5 + t * 1.4, seed + 3), y = h * (0.6 + 0.4 * w);
				int low = k.at(0.55f, (float) (alpha * w)), top = k.at(0.3f, 0);
				RingBand.quad(g, c.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), c.add(Math.cos(b) * radius, 0, Math.sin(b) * radius), c.add(Math.cos(b) * out, y, Math.sin(b) * out),
						c.add(Math.cos(a) * out, y, Math.sin(a) * out), low, low, top, top);
			}
		});
	}

	/** What an energy ring does to the rock it holds: sparks into the stone, light falling away below. */
	void holdRock(Vec3 c, double r, int i, double alpha) {
		for (int q = 0; q < 4; q++) {
			double a = hash(i * 7 + q, Mth.floor(t * 6)) * Mth.TWO_PI;
			bolt(c.add(Math.cos(a) * r, 0, Math.sin(a) * r), c.add(Math.cos(a + 0.5) * r * 0.75, 0.2 + 0.9 * hash(q, i), Math.sin(a + 0.5) * r * 0.75), 0.04, 0.6, alpha, i * 9 + q, 7);
		}
		curtain(c, r * 0.99, r * 0.55, -7, 0.4 * alpha, i);
	}

	// ---------------------------------------------------------------- things that fly ({@code u}: seconds since they began)

	/** Bright bits. */
	void sparks(Vec3 c, double u, int n, double speed, double life, double w, double lift, int seed) {
		if (u < 0 || u > life) {
			return;
		}
		RingInk k = ink;
		java.util.Random r = new java.util.Random(seed * 7919L + 3);
		glowing(g -> {
			for (int i = 0; i < n; i++) {
				Vec3 d = new Vec3(r.nextDouble() - 0.5, r.nextDouble() - 0.5 + lift, r.nextDouble() - 0.5).normalize();
				double sp = speed * (0.3 + 0.7 * r.nextDouble()), lf = life * (0.4 + 0.6 * r.nextDouble());
				if (u < lf) {
					float al = (float) (1 - u / lf);
					RingFire.line(g, spark(c, d, sp, Math.max(0, u - 0.05)), spark(c, d, sp, u), (float) w * 0.4f, (float) w, k.at(0.7f, al), k.at(1, al));
				}
			}
		});
	}

	private static Vec3 spark(Vec3 c, Vec3 d, double sp, double q) {
		double e = (1 - Math.exp(-3 * q)) / 3 * sp;
		return c.add(d.x * e, d.y * e - 2.5 * q * q, d.z * e);
	}

	/** Dust: a crown of it round {@code c}, {@code wide} and {@code high}. */
	void dust(Vec3 c, double u, double wide, double size, double high, int n, double life, double alpha, int rgb, int seed) {
		if (u < 0 || u > life || flat != 0) {
			return;
		}
		java.util.Random r = new java.util.Random(seed * 104729L + 5);
		int light = lit(c.add(0, 1, 0));
		for (int i = 0; i < n; i++) {
			double a = r.nextDouble() * Mth.TWO_PI, k = 0.35 + 0.65 * r.nextDouble(), lf = life * (0.5 + 0.5 * r.nextDouble()), w = u / lf, h = r.nextDouble(), s0 = r.nextDouble();
			if (w < 1) {
				double q = wide * k * (1 - Math.pow(1 - w, 3));
				puff(c.add(Math.cos(a) * q, high * h * (1 - (1 - w) * (1 - w)) + 0.2, Math.sin(a) * q), size * (0.6 + s0) * (0.5 + 1.1 * w), RingInk.mix(rgb, 0xBFBDBA, (float) h * 0.4f),
						alpha * (1 - w) * Math.min(1, u * 14), light, i);
			}
		}
	}

	/** One puff, facing the camera. */
	void puff(Vec3 p, double s, int rgb, double alpha, int light, int seed) {
		double far = p.distanceTo(eye), al = s > 0.22 ? alpha * smooth(Math.min(s * 3, 2.5), Math.min(s * 9, 6.5), far) : alpha; // never a wall right before the lens
		if (al < 0.02 || flat != 0) {
			return;
		}
		int c = (int) (255 * Math.min(1, al)) << 24 | rgb;
		ResourceLocation tex = SMOKE[Math.floorMod(seed, 4)];
		smoke.add(() -> square(buffers.getBuffer(RenderType.entityTranslucent(tex)), p, s, c, light));
	}

	/** A small square of a plain colour (a leaf, a flake, a pixel of him). */
	void fleck(Vec3 p, double s, int rgb, double alpha, int light) {
		if (alpha < 0.05 || flat != 0) {
			return;
		}
		int c = (int) (255 * Math.min(1, alpha)) << 24 | rgb;
		smoke.add(() -> square(buffers.getBuffer(RenderType.entityTranslucent(ResourceLocation.withDefaultNamespace("textures/misc/white.png"))), p, s, c, light));
	}

	private void square(VertexConsumer vc, Vec3 p, double s, int c, int light) {
		PoseStack.Pose at = pose.last();
		float x = (float) (p.x - eye.x), y = (float) (p.y - eye.y), z = (float) (p.z - eye.z), k = (float) s;
		for (int i = 0; i < 4; i++) {
			float a = i == 0 || i == 3 ? k : -k, b = i < 2 ? k : -k;
			vc.addVertex(at, x + left.x * a + up.x * b, y + left.y * a + up.y * b, z + left.z * a + up.z * b).setColor(c).setUv(a > 0 ? 0 : 1, b > 0 ? 0 : 1)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 1, 0);
		}
	}

	/** One loose block, its middle at {@code p}. */
	void block(BlockState s, Vec3 p, double size, double rx, double ry, double rz, int light) {
		if (flat != 0 || size < 0.02) {
			return;
		}
		push(p);
		pose.mulPose(new Quaternionf().rotateXYZ((float) rx, (float) ry, (float) rz));
		pose.scale((float) size, (float) size, (float) size);
		pose.translate(-0.5, -0.5, -0.5);
		Minecraft.getInstance().getBlockRenderer().renderSingleBlock(s, pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	/** How loose blocks fly. */
	record Burst(int n, double size, double speed, double up, double life, double fall, double floor, double from, Vec3 way) {
		static Burst of(int n, double size, double speed, double up, double life) {
			return new Burst(n, size, speed, up, life, 24, -1.0e9, 0.4, Vec3.ZERO);
		}

		Burst floor(double y) {
			return new Burst(n, size, speed, up, life, fall, y, from, way);
		}

		Burst from(double r) {
			return new Burst(n, size, speed, up, life, fall, floor, r, way);
		}

		Burst way(Vec3 w) {
			return new Burst(n, size, speed, up, life, fall, floor, from, w);
		}

		Burst fall(double g) {
			return new Burst(n, size, speed, up, life, g, floor, from, way);
		}
	}

	void chunks(Vec3 c, double u, Burst b, int seed, Block... looks) {
		if (u < 0 || u > b.life || flat != 0) {
			return;
		}
		java.util.Random r = new java.util.Random(seed * 15485863L + 9);
		int light = lit(c.add(0, 1.2, 0));
		for (int i = 0; i < b.n; i++) {
			double a = r.nextDouble() * Mth.TWO_PI, k = 0.3 + 0.7 * r.nextDouble(), up = b.up * (0.4 + 0.6 * r.nextDouble()), sp = b.speed * k, s = b.size * (0.35 + 0.65 * r.nextDouble()),
					sr = r.nextDouble() * 6, w = r.nextDouble() * 10 - 5, lf = b.life * (0.6 + 0.4 * r.nextDouble());
			Block look = looks[r.nextInt(looks.length)];
			if (u > lf) {
				continue;
			}
			double y = c.y + (up + b.way.y) * u - b.fall / 2 * u * u;
			block(look.defaultBlockState(), new Vec3(c.x + (Math.cos(a) * sp + b.way.x) * u + Math.cos(a) * b.from, Math.max(b.floor + s / 2, y), c.z + (Math.sin(a) * sp + b.way.z) * u
					+ Math.sin(a) * b.from), s * (1 - smooth(lf - 0.3, lf, u)), sr + w * u, sr * 2 + w * u, 0, light);
		}
	}

	/** Stones that keep dropping off the underside of a piece of earth. */
	void rubble(Vec3 c, double radius, int n, int seed, double deep) {
		if (flat != 0) {
			return;
		}
		java.util.Random r = new java.util.Random(seed);
		Block[] looks = { net.minecraft.world.level.block.Blocks.DIRT, net.minecraft.world.level.block.Blocks.STONE, net.minecraft.world.level.block.Blocks.COBBLESTONE,
				net.minecraft.world.level.block.Blocks.ANDESITE };
		for (int i = 0; i < n; i++) {
			double ph = r.nextDouble(), a = r.nextDouble() * Mth.TWO_PI, q = Math.sqrt(r.nextDouble()) * radius * 0.8, per = 1.5 + r.nextDouble() * 0.8, u = Mth.frac(t / per + ph) * per,
					s = 0.22 + r.nextDouble() * 0.4, y = 13 * u * u;
			if (y < deep) {
				block(looks[i % 4].defaultBlockState(), c.add(Math.cos(a) * q, -(radius - q) * 0.9 - y, Math.sin(a) * q), s, a + u * 3, q + u * 2, 0, LightTexture.pack(4, 9));
			}
		}
	}

	/** Soft dark spot under somebody. */
	void shadow(Vec3 at, double r) {
		if (flat != 0) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityShadow(ResourceLocation.withDefaultNamespace("textures/misc/shadow.png")));
		PoseStack.Pose m = pose.last();
		float x = (float) (at.x - eye.x), y = (float) (at.y - eye.y) + 0.015f, z = (float) (at.z - eye.z), k = (float) r;
		for (int i = 0; i < 4; i++) {
			float a = i < 2 ? -k : k, b = i == 0 || i == 3 ? -k : k;
			vc.addVertex(m, x + a, y, z + b).setColor(0x70FFFFFF).setUv(a > 0 ? 1 : 0, b > 0 ? 1 : 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(m, 0, 1, 0);
		}
	}

	/** Who acts, and where it plays. {@code t}: seconds. */
	record Cast(com.projecthero.mod.shangchi.temple.TempleMaster master, java.util.List<net.minecraft.world.entity.LivingEntity> fighters, Vec3 middle, float turn, int extra, double t) {
		/** The n-th of them stands so far to the side of the first. */
		static double beside(int n) {
			return (n % 2 == 0 ? 1 : -1) * ((n + 1) / 2) * 2.0;
		}
	}

	/** Somebody in a pose. */
	void figure(net.minecraft.world.entity.LivingEntity e, Mime.Rig r) {
		if (e == null) {
			return;
		}
		Vec3 at = r.at.add(0, r.pose.up(), 0);
		push(at);
		float o = e.yBodyRotO, b = e.yBodyRot, face = 180 - r.yaw * Mth.RAD_TO_DEG;
		int hurt = e.hurtTime;
		if (r.frame != null) { // (the renderer turns him to the south; take that back first)
			pose.mulPose(r.frame);
			face = 180;
		}
		e.yBodyRot = e.yBodyRotO = face;
		e.hurtTime = 0;
		MasterStage.rig = r;
		try {
			@SuppressWarnings("unchecked")
			net.minecraft.client.renderer.entity.EntityRenderer<net.minecraft.world.entity.LivingEntity> to = (net.minecraft.client.renderer.entity.EntityRenderer<net.minecraft.world.entity.LivingEntity>) Minecraft
					.getInstance().getEntityRenderDispatcher().getRenderer(e);
			float edge = (float) (r.at.y - eye.y - 0.35 + gone * 2.7);
			to.render(e, 0, 1, pose, gone <= 0 ? buffers : type -> new Going(buffers.getBuffer(type), edge), lit(at.add(0, 1, 0)));
		} finally {
			MasterStage.rig = null;
			e.yBodyRot = b;
			e.yBodyRotO = o;
			e.hurtTime = hurt;
			pose.popPose();
		}
	}

	/** Nothing below the edge is drawn (the shader leaves out what is nearly clear). */
	private static final class Going implements VertexConsumer {
		private final VertexConsumer to;
		private final float edge;
		private float y;

		Going(VertexConsumer to, float edge) {
			this.to = to;
			this.edge = edge;
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			to.addVertex(x, y, z);
			this.y = y;
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			to.setColor(r, g, b, (int) (a * clamp(0.1 + (y - edge) * 1.3)));
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			to.setUv(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			to.setUv1(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			to.setUv2(u, v);
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			to.setNormal(x, y, z);
			return this;
		}
	}

	/** Ring {@code i} on one arm, {@code y} pixels down it. */
	void armRing(Mime.Rig r, boolean right, double y, int i, double heat) {
		if (flat != 0) {
			return;
		}
		push(r.at);
		pose.mulPose(r.arm(right));
		RingFit.Box b = TempleMasterRenderer.arm(right).at((float) y, RingLayer.BAND);
		pose.translate(b.x(), y, b.z());
		RingMesh.draw(pose.last(), buffers, lit(r.at.add(0, 1, 0)), ink, RingLayer.snug(b.hx()), RingLayer.snug(b.hz()), 0.3f, 0.42f, 1, (float) heat, i, (float) ShangClock.now(), 0, false);
		pose.popPose();
		if (heat >= 0.4) { // light races round it
			double dir = i % 2 == 0 ? -1 : 1, a0 = t * (19 + i * 3 % 5) + 0.4 * Math.sin(t * 7 + i);
			Vec3[] p = new Vec3[10];
			for (int q = 0; q < p.length; q++) {
				double an = dir * (a0 - q * 0.26) + i;
				p[q] = r.along(right, y, Math.cos(an) * 3.15, Math.sin(an) * 3.15);
			}
			ribbon(p, u -> 0.032 * (1 - u * 0.8), 0.85, u -> 0.9 * heat * (1 - u), true);
		}
	}

	/** An energy ring that is light alone: what the rings on an arm throw off. The same as {@link #band} without the small rings in it. */
	void lightBand(Vec3 c, Vec3 axis, double radius, int n, double phase, int dir, double close, double half, double strong) {
		Vec3[] plane = EnergyRing.plane(axis);
		RingInk k = ink;
		glowing(g -> RingBand.phase(g, k, a -> EnergyRing.at(c, plane, radius, a), c, radius, axis.normalize().scale(half), n, phase * dir, dir, t * 20, (float) close, (float) strong));
	}

	/** The rings on his arms; {@code which}: which of them are there now. */
	void armRings(Mime.Rig r, java.util.function.IntPredicate which, double heat, double arc) {
		if (flat != 0) {
			return;
		}
		for (int i = 0; i < 10; i++) {
			if (which.test(i)) {
				armRing(r, i < 5, RingFlight.SLOT[i % 5], i, heat);
			}
		}
		if (arc > 0) {
			for (int a = 0; a < 10; a += 5) {
				if (which.test(a) && which.test(a + 4)) {
					for (int j = 0; j < 3; j++) {
						bolt(r.slot(a), r.slot(a + 4).add(noise(t * 9 + j, a) * 0.12, noise(t * 8, j + a) * 0.12, noise(t * 7, j + 3) * 0.12), 0.014, 0.09, arc, j + a * 3, 6);
					}
				}
			}
		}
	}
}
