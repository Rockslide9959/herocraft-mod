package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;

/**
 * v0.18.11 Hulkbuster V2: the fire, sparks, dust and flashes of one moment of the suit-up, worked out from the clip time alone (the
 * preview's own rules), so they sit exactly on the pieces for every viewer and need no particles in the world.
 */
final class HulkbusterBuildFx {
	private static final float[][] FIRE = { { 1.15f, 0.78f, 0.32f }, { 1.05f, 0.46f, 0.09f }, { 0.8f, 0.22f, 0.04f }, { 0.4f, 0.1f, 0.03f } };
	private static final float[][] BLUE = { { 0.8f, 1.05f, 1.2f }, { 0.35f, 0.8f, 1.15f }, { 0.12f, 0.4f, 0.8f }, { 0.05f, 0.15f, 0.35f } };
	/** The flames under its back and its soles: out of which piece, where (units, at rest; its right), which way. */
	private static final float[] JET = { -2.99f, 19.3f, 5.92f, 0f, -0.9f, 0.42f }, SOLE = { -3.73f, -0.16f, 0.53f, 0f, -1f, 0f };

	/** A square: centre (units), size, colour (already as seen), alpha, lit by itself or by the world. */
	private record Bit(float x, float y, float z, float size, float r, float g, float b, float a, boolean glows) {
	}

	private final HulkbusterClip c;
	private final HulkbusterBuildView.Watch w;
	private final float t;
	private final HulkbusterClip.Frame now;
	/** 1 going on, -1 coming off (the past is then later in the clip). */
	private final int dir;
	private final boolean few;
	private final List<Bit> bits = new ArrayList<>();
	private float flash;

	HulkbusterBuildFx(HulkbusterClip c, HulkbusterBuildView.Watch w, float t, HulkbusterClip.Frame now) {
		this.c = c;
		this.w = w;
		this.t = t;
		this.now = now;
		this.dir = w.build.up() ? 1 : -1;
		this.few = Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
	}

	/** How strongly the whole scene is lit up right now (0 = not). */
	float flash() {
		return flash;
	}

	private static float rnd(int a, int b, int s) {
		return HulkbusterCracks.hash(a, b, s);
	}

	private static float seen(float linear) {
		return (float) Math.pow(Mth.clamp(linear, 0f, 1f), 1.0 / 2.2);
	}

	private void bit(float x, float y, float z, float size, float r, float g, float b, float a, boolean glows) {
		if (a <= 0.01f || size <= 0.01f || y < -0.3f && !w.build.air()) {
			return;
		}
		float k = glows ? 1.25f : 1f;
		bits.add(new Bit(x, y, z, size, seen(r * k), seen(g * k), seen(b * k), Math.min(1f, glows ? a * 1.15f : a), glows));
	}

	private void flame(float x, float y, float z, float vx, float vy, float vz, float age, float s, int id) {
		flame(FIRE, x, y, z, vx, vy, vz, age, s, id);
	}

	private void flame(float[][] colours, float x, float y, float z, float vx, float vy, float vz, float age, float s, int id) {
		float[] col = colours[Math.min(3, (int) (age * 3.2f))];
		int step = (int) (age * 7f);
		float j = s * (0.5f + age);
		bit(x + vx * age * 3f + (rnd(id, 0, step) - 0.5f) * j, y + vy * age * 3f + (rnd(id, 1, step) - 0.5f) * j, z + vz * age * 3f + (rnd(id, 2, step) - 0.5f) * j,
				s * (1f - age * 0.55f), col[0], col[1], col[2], 0.75f * (1f - age), true);
	}

	private void smoke(float x, float y, float z, float age, float s, float r, float g, float b, float a) {
		bit(x, y, z, s * (0.6f + age * 1.6f), r, g, b, a * (float) Math.pow(1f - age, 1.4), false);
	}

	void gather() {
		trails();
		thrusters();
		for (int h = 0; h < c.hits.size(); h++) {
			landing(h, c.hits.get(h));
		}
	}

	private void trails() {
		for (HulkbusterClip.Trail trail : c.trails) {
			int b = trail.piece();
			if (t < trail.from() - 7f || t > trail.to() + 7f) {
				continue;
			}
			for (int j = 0; j < (few ? 5 : 12); j++) {
				float then = t - dir * j * 0.5f;
				if (then < trail.from() || then > trail.to()) {
					continue;
				}
				float[] p = c.joint(w.near(t - dir * j * 0.5f), b), q = c.joint(w.near(t - dir * (j * 0.5f + 0.5f)), b);
				if (p == null || q == null) {
					continue;
				}
				float vx = p[0] - q[0], vy = p[1] - q[1], vz = p[2] - q[2], sp = Mth.sqrt(vx * vx + vy * vy + vz * vz);
				if (sp < 1.1f) {
					continue;
				}
				String name = c.mesh.pieces.get(b).name();
				float par = name.startsWith("foot") ? 1.7f : name.startsWith("armC") || name.startsWith("foreC") ? 1.3f : 0.85f, age = j / 14f;
				int n = Math.min(12, 1 + (int) (sp / (par * 0.9f)));
				for (int k = 0; k < n; k++) {
					float s = (k + rnd(j, k, 3)) / n, x = p[0] - vx * s, y = p[1] - vy * s, z = p[2] - vz * s;
					if (j < 8) {
						flame(x, y, z, -vx * 0.02f, -vy * 0.02f, -vz * 0.02f, (j + (float) k / n) / 9f, par * 1.15f, b * 31 + j * 7 + k);
					}
					if (k % 3 == 0 && j > 3) {
						smoke(x + (rnd(j, 0, b) - 0.5f) * 1.2f, y + (rnd(j, 1, b) - 0.5f) * 1.2f, z + (rnd(j, 2, b) - 0.5f) * 1.2f, age, par * 1.3f, 0.5f, 0.5f, 0.52f, 0.32f);
					}
				}
			}
		}
	}

	private void thrusters() {
		for (int side = -1; side <= 1; side += 2) {
			String q = side < 0 ? "_r" : "_l";
			burner(c.mesh.piece("jet" + q), JET, side, c.jet(t) * 8f / 15f, 1.5f, FIRE);
			burner(c.mesh.piece("sole" + q), SOLE, side, c.sole(t) * 8f / 15f, 1.3f, BLUE);
		}
	}

	private void burner(int piece, float[] how, int side, float length, float size, float[][] colours) {
		Matrix4f m = now.pieces[piece];
		if (m == null || length < 0.3f) {
			return;
		}
		float[] o = HulkbusterClip.apply(m, -side * how[0], how[1], how[2]), e = HulkbusterClip.apply(m, -side * how[0] + how[3], how[1] + how[4], how[2] + how[5]);
		for (int j = 0; j < (few ? 6 : 14); j++) {
			float n = few ? 6f : 14f, age = ((j + t * dir * 1.7f + 900f) % n) / n, d = age * length;
			flame(colours, o[0] + (e[0] - o[0]) * d, o[1] + (e[1] - o[1]) * d, o[2] + (e[2] - o[2]) * d, 0f, 0f, 0f, age, size, side * 16 + j * 11 + piece);
		}
	}

	private void landing(int h, HulkbusterClip.Hit hit) {
		float d = dir * (t - hit.at());
		if (d < 0f || d > 26f) {
			return;
		}
		float k = hit.power() * (dir > 0 ? 1f : 0.4f);
		String kind = hit.kind();
		boolean stamp = kind.equals("stamp"), step = kind.equals("step"), slam = kind.equals("slam"), low = (stamp || step || slam) && !w.build.air();
		if (dir < 0 && (stamp || step)) {
			return;
		}
		HulkbusterClip.Frame then = w.near(hit.at() + 0.25f);
		float[] at = c.joint(then, hit.piece());
		if (at == null) {
			at = c.joint(then, c.mesh.piece("back"));
			if (at == null) {
				return;
			}
		}
		if (d < 5f) {
			flash += 2.4f * k * (float) Math.exp(-d * 0.9f);
		}
		int n = Math.round((14 + 46 * k) * (few ? 0.4f : 1f));
		for (int i = 0; i < n; i++) {
			float life = 5f + 9f * rnd(i, h, 1);
			if (d > life) {
				continue;
			}
			float an = rnd(i, h, 2) * Mth.TWO_PI, v = (1f + 2.2f * rnd(i, h, 3)) * (0.5f + k * 0.6f), up = (low ? 0.5f : -0.1f) + 1.3f * rnd(i, h, 4),
					r = low ? 2.4f : 2f + rnd(i, h, 5), cos = Mth.cos(an), sin = Mth.sin(an);
			float x = at[0] + cos * (r + v * d * 0.8f), y = (low ? 0f : at[1]) + 0.3f + up * d * 0.9f - 0.075f * d * d, z = at[2] + sin * (r + v * d * 0.8f);
			if (!w.build.air()) {
				y = Math.max(0.15f, y);
			}
			float e = d / life;
			float[] col = e < 0.4f ? FIRE[0] : FIRE[1];
			for (int tr = 0; tr < 2; tr++) {
				bit(x - cos * v * 0.35f * tr, y - (up - 0.15f * d) * 0.3f * tr, z - sin * v * 0.35f * tr, 0.42f * (1f - e * 0.5f), col[0], col[1], col[2], 1f - e, true);
			}
		}
		if (!low) {
			if (k >= 0.35f && d < 16f) {
				for (int i = 0; i < 12 * k + 4; i++) {
					float an = rnd(i, h, 15) * Mth.TWO_PI, e = d / 16f;
					smoke(at[0] + Mth.cos(an) * (2.4f + e * 5f), at[1] + (rnd(i, h, 16) - 0.3f) * 3f * e, at[2] + Mth.sin(an) * (2.4f + e * 5f), e, 1.1f, 0.8f, 0.82f, 0.86f, 0.34f);
				}
			}
			return;
		}
		int m = Math.round((step ? 26 : stamp ? 120 : 70) * (few ? 0.4f : 1f) * (dir > 0 ? 1f : 0.4f));
		float reach = stamp ? 40f : step ? 9f : 19f;
		for (int i = 0; i < m; i++) {
			float life = 14f + 12f * rnd(i, h, 6);
			if (d > life) {
				continue;
			}
			float an = (i + rnd(i, h, 7)) / m * Mth.TWO_PI, e = d / life, r = 2f + reach * (1f - (1f - e) * (1f - e) * (1f - e)) * (0.75f + 0.25f * rnd(i, h, 8));
			smoke(at[0] + Mth.cos(an) * r, 0.7f + rnd(i, h, 9) * 2.6f * (0.4f + e) + e, at[2] + Mth.sin(an) * r, e, 1.5f + 1.6f * rnd(i, h, 10), 0.4f, 0.395f, 0.385f, 0.5f);
		}
		if (d <= 20f && dir > 0) {
			for (int i = 0; i < m / 4; i++) {
				float an = rnd(i, h, 11) * Mth.TWO_PI, v = 0.5f + 1.1f * rnd(i, h, 12), y = 0.3f + (0.9f + 1.3f * rnd(i, h, 13)) * d - 0.13f * d * d;
				if (y >= 0f) {
					bit(at[0] + Mth.cos(an) * (2.5f + v * d), y, at[2] + Mth.sin(an) * (2.5f + v * d), 0.5f + 0.7f * rnd(i, h, 14), 0.15f, 0.15f, 0.16f, 1f, false);
				}
			}
		}
		if (stamp && d < 9f) {
			for (int i = 0; i < 90; i++) {
				float an = i / 90f * Mth.TWO_PI, r = 3f + d * 5.5f;
				bit(at[0] + Mth.cos(an) * r, 0.35f, at[2] + Mth.sin(an) * r, 1.1f, 0.5f, 0.95f, 1.3f, 0.65f * (1f - d / 9f), true);
			}
		}
	}

	/** Squares facing the viewer, the far ones first. {@code bright} = the daylight on whatever doesn't glow. */
	void draw(Matrix4f base, VertexConsumer vc, float bright) {
		if (bits.isEmpty()) {
			return;
		}
		var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
		Vector3f left = new Vector3f(camera.getLeftVector()), up = new Vector3f(camera.getUpVector());
		Vector3f[] at = new Vector3f[bits.size()];
		Integer[] order = new Integer[bits.size()];
		for (int i = 0; i < at.length; i++) {
			Bit b = bits.get(i);
			at[i] = base.transformPosition(b.x, b.y, b.z, new Vector3f());
			order[i] = i;
		}
		java.util.Arrays.sort(order, (a, b) -> Float.compare(at[b].lengthSquared(), at[a].lengthSquared()));
		for (int i : order) {
			Bit b = bits.get(i);
			Vector3f p = at[i];
			if (p.lengthSquared() < 0.09f) {
				continue; // never over the lens
			}
			float s = b.size * HulkbusterClip.UNIT * 0.5f, k = b.glows ? 1f : bright;
			for (int j = 0; j < 4; j++) {
				float l = (j == 0 || j == 3 ? s : -s), u = j < 2 ? s : -s;
				vc.addVertex(p.x + left.x * l + up.x * u, p.y + left.y * l + up.y * u, p.z + left.z * l + up.z * u).setColor(b.r * k, b.g * k, b.b * k, b.a);
			}
		}
	}
}
