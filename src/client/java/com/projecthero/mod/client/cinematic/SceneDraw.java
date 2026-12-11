package com.projecthero.mod.client.cinematic;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: simple shapes for cutscene effects, in world coordinates (the camera is taken off here). All are position + colour quads,
 * drawn into {@code SaiyanAuraRenderType.GLOW} (added light) or {@code TINT} (see-through colour). {@code rgb} is 0xRRGGBB, alpha 0..1.
 */
public final class SceneDraw {
	private final VertexConsumer vc;
	private final Matrix4f m;
	private final Vec3 cam;

	public SceneDraw(VertexConsumer vc, Matrix4f m, Vec3 cam) {
		this.vc = vc;
		this.m = m;
		this.cam = cam;
	}

	public void v(double x, double y, double z, int rgb, float a) {
		vc.addVertex(m, (float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF,
				(int) (Mth.clamp(a, 0f, 1f) * 255));
	}

	public void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float alpha) {
		v(a.x, a.y, a.z, rgb, alpha);
		v(b.x, b.y, b.z, rgb, alpha);
		v(c.x, c.y, c.z, rgb, alpha);
		v(d.x, d.y, d.z, rgb, alpha);
	}

	/** A sphere (y squashed by {@code flat}); {@code wobble} > 0 ripples its surface with {@code time}. */
	public void sphere(Vec3 c, double r, double flat, int rgb, float alpha, int seg, float wobble, float time) {
		int rings = Math.max(3, seg / 2);
		for (int i = 0; i < rings; i++) {
			double t0 = Math.PI * i / rings, t1 = Math.PI * (i + 1) / rings;
			for (int j = 0; j < seg; j++) {
				double p0 = 2 * Math.PI * j / seg, p1 = 2 * Math.PI * (j + 1) / seg;
				Vec3 a = pt(c, r, flat, t0, p0, wobble, time), b = pt(c, r, flat, t0, p1, wobble, time);
				Vec3 d = pt(c, r, flat, t1, p0, wobble, time), e = pt(c, r, flat, t1, p1, wobble, time);
				quad(a, b, e, d, rgb, alpha);
			}
		}
	}

	private static Vec3 pt(Vec3 c, double r, double flat, double theta, double phi, float wobble, float time) {
		double rr = r * (1.0 + wobble * (0.6 * Math.sin(time * 0.31 + theta * 5 + phi * 3) + 0.4 * Math.sin(time * 0.53 - phi * 7 + theta * 2)));
		return new Vec3(c.x + rr * Math.sin(theta) * Math.cos(phi), c.y + rr * Math.cos(theta) * flat, c.z + rr * Math.sin(theta) * Math.sin(phi));
	}

	/** An open cylinder round the vertical line through {@code c}, from {@code y0} to {@code y1}. */
	public void cylinder(Vec3 c, double r, double y0, double y1, int rgb, float a0, float a1, int seg) {
		for (int j = 0; j < seg; j++) {
			double p0 = 2 * Math.PI * j / seg, p1 = 2 * Math.PI * (j + 1) / seg;
			double x0 = c.x + r * Math.cos(p0), z0 = c.z + r * Math.sin(p0), x1 = c.x + r * Math.cos(p1), z1 = c.z + r * Math.sin(p1);
			v(x0, y0, z0, rgb, a0);
			v(x1, y0, z1, rgb, a0);
			v(x1, y1, z1, rgb, a1);
			v(x0, y1, z0, rgb, a1);
		}
	}

	/** A flat ring on the plane y = {@code c.y}, from {@code r0} to {@code r1}. */
	public void ring(Vec3 c, double r0, double r1, int rgb, float alpha, int seg) {
		for (int j = 0; j < seg; j++) {
			double p0 = 2 * Math.PI * j / seg, p1 = 2 * Math.PI * (j + 1) / seg;
			v(c.x + r0 * Math.cos(p0), c.y, c.z + r0 * Math.sin(p0), rgb, alpha);
			v(c.x + r1 * Math.cos(p0), c.y, c.z + r1 * Math.sin(p0), rgb, alpha * 0.3f);
			v(c.x + r1 * Math.cos(p1), c.y, c.z + r1 * Math.sin(p1), rgb, alpha * 0.3f);
			v(c.x + r0 * Math.cos(p1), c.y, c.z + r0 * Math.sin(p1), rgb, alpha);
		}
	}

	/** A band of light from {@code a} to {@code b}, turned to face the camera. */
	public void beam(Vec3 a, Vec3 b, double wa, double wb, int rgb, float aa, float ab) {
		Vec3 dir = b.subtract(a);
		if (dir.lengthSqr() < 1.0e-8) {
			return;
		}
		Vec3 side = dir.cross(cam.subtract(a)).normalize();
		if (!Double.isFinite(side.x)) {
			return;
		}
		v(a.x - side.x * wa, a.y - side.y * wa, a.z - side.z * wa, rgb, aa);
		v(a.x + side.x * wa, a.y + side.y * wa, a.z + side.z * wa, rgb, aa);
		v(b.x + side.x * wb, b.y + side.y * wb, b.z + side.z * wb, rgb, ab);
		v(b.x - side.x * wb, b.y - side.y * wb, b.z - side.z * wb, rgb, ab);
	}

	/** A square facing the camera, turned by {@code spin} radians (a spark, a mark, a shard). */
	public void billboard(Vec3 c, double size, int rgb, float alpha, double spin) {
		Vec3 f = cam.subtract(c).normalize();
		Vec3 up = Math.abs(f.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
		Vec3 r = f.cross(up).normalize(), u = r.cross(f).normalize();
		double cs = Math.cos(spin) * size, sn = Math.sin(spin) * size;
		Vec3 a = r.scale(cs).add(u.scale(sn)), b = r.scale(-sn).add(u.scale(cs));
		quad(c.subtract(a).subtract(b), c.add(a).subtract(b), c.add(a).add(b), c.subtract(a).add(b), rgb, alpha);
	}

	/** A small cube (a pebble, a rock). */
	public void cube(Vec3 c, double h, int rgb, float alpha) {
		double x0 = c.x - h, x1 = c.x + h, y0 = c.y - h, y1 = c.y + h, z0 = c.z - h, z1 = c.z + h;
		int dark = shade(rgb, 0.7f);
		quad(new Vec3(x0, y1, z0), new Vec3(x1, y1, z0), new Vec3(x1, y1, z1), new Vec3(x0, y1, z1), rgb, alpha);
		quad(new Vec3(x0, y0, z0), new Vec3(x0, y0, z1), new Vec3(x1, y0, z1), new Vec3(x1, y0, z0), dark, alpha);
		quad(new Vec3(x0, y0, z0), new Vec3(x1, y0, z0), new Vec3(x1, y1, z0), new Vec3(x0, y1, z0), dark, alpha);
		quad(new Vec3(x0, y0, z1), new Vec3(x0, y1, z1), new Vec3(x1, y1, z1), new Vec3(x1, y0, z1), dark, alpha);
		quad(new Vec3(x0, y0, z0), new Vec3(x0, y1, z0), new Vec3(x0, y1, z1), new Vec3(x0, y0, z1), shade(rgb, 0.85f), alpha);
		quad(new Vec3(x1, y0, z0), new Vec3(x1, y0, z1), new Vec3(x1, y1, z1), new Vec3(x1, y1, z0), shade(rgb, 0.85f), alpha);
	}

	/** A jagged bolt of lightning from {@code a} to {@code b}. */
	public void bolt(Vec3 a, Vec3 b, long seed, double width, int rgb, float alpha) {
		Vec3 prev = a;
		int n = 6;
		for (int i = 1; i <= n; i++) {
			double k = i / (double) n;
			Vec3 p = a.add(b.subtract(a).scale(k));
			if (i < n) {
				double j = 0.35 * b.subtract(a).length() / n;
				p = p.add((hash(seed + i * 11) - 0.5) * 2 * j, (hash(seed + i * 23) - 0.5) * 2 * j, (hash(seed + i * 37) - 0.5) * 2 * j);
			}
			beam(prev, p, width, width, rgb, alpha, alpha);
			prev = p;
		}
	}

	public static int shade(int rgb, float k) {
		return ((int) (((rgb >> 16) & 0xFF) * k) << 16) | ((int) (((rgb >> 8) & 0xFF) * k) << 8) | (int) ((rgb & 0xFF) * k);
	}

	public static int mix(int a, int b, float t) {
		t = Mth.clamp(t, 0f, 1f);
		int r = (int) Mth.lerp(t, (a >> 16) & 0xFF, (b >> 16) & 0xFF), g = (int) Mth.lerp(t, (a >> 8) & 0xFF, (b >> 8) & 0xFF),
				bl = (int) Mth.lerp(t, a & 0xFF, b & 0xFF);
		return (r << 16) | (g << 8) | bl;
	}

	/** 0..1 from a seed. */
	public static double hash(long s) {
		s = (s ^ (s >>> 33)) * 0xff51afd7ed558ccdL;
		s = (s ^ (s >>> 33)) * 0xc4ceb9fe1a85ec53L;
		s ^= s >>> 33;
		return (s >>> 11) * 0x1.0p-53;
	}
}
