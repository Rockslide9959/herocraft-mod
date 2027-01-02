package com.projecthero.mod.client.ironman.hulkbuster1;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;

/**
 * v0.18.11 Hulkbuster I: the pod's thruster fire, the sparks and the dust of one moment, worked out from the clip time alone (the
 * preview's own rules), so they sit on the pieces for every viewer and need no particles in the world. Kept small.
 */
final class WorkshopFx {
	private static final float[][] FIRE = { { 1f, 0.92f, 0.66f }, { 1f, 0.72f, 0.36f }, { 0.92f, 0.5f, 0.22f }, { 0.66f, 0.35f, 0.2f } };

	/** A square: centre and size (pixels), colour, alpha, lit by itself or by the world. */
	record Bit(float x, float y, float z, float size, float[] rgb, float a, boolean glows) {
	}

	private final WorkshopView.Watch w;
	private final float t;
	private final boolean few = Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
	private final List<Bit> bits = new ArrayList<>();

	WorkshopFx(WorkshopView.Watch w, float t, List<WorkshopClip.Placed> all) {
		this.w = w;
		this.t = t;
		for (WorkshopClip.Placed p : all) {
			if (p.shape().name().equals("pod_pod")) {
				thrusters(p.matrix());
			}
		}
		if (w.up()) {
			List<WorkshopClip.Hit> hits = w.track().hits;
			for (int h = 0; h < hits.size(); h++) {
				landing(h, hits.get(h));
			}
			rubble();
		}
	}

	private static float rnd(int a, int b, int s) {
		int h = a * 374761393 + b * 668265263 + s * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xffff) / 65535f;
	}

	private void bit(float x, float y, float z, float size, float[] rgb, float a, boolean glows) {
		if (a > 0.01f && (y > -0.5f || w.air())) {
			bits.add(new Bit(x, y, z, size, rgb, Math.min(1f, a), glows));
		}
	}

	private static float key(float t, float... k) {
		if (t <= k[0]) {
			return k[1];
		}
		for (int i = 2; i < k.length; i += 2) {
			if (t < k[i]) {
				return Mth.lerp((t - k[i - 2]) / (k[i] - k[i - 2]), k[i - 1], k[i + 1]);
			}
		}
		return k[k.length - 1];
	}

	/** Four of them: hard braking on the way in, a glow while it hovers, a lift-off at the end. */
	private void thrusters(float[] m) {
		float idle = w.air() ? 0.45f : 0f, jet = Math.max(idle, key(t, 4f, 0.7f, 12f, 0.8f, 14f, 2f, 19f, 1.7f, 20.4f, 0.3f, 21.2f, 0f, 146f, 0f, 149f, 1f, 159f, 1.8f));
		if (jet <= 0.02f) {
			return;
		}
		int n = few ? 5 : 11;
		for (int x = -1; x <= 1; x += 2) {
			for (int z = 0; z <= 1; z++) {
				float[] e = WorkshopClip.apply(m, x * 21.6f, 0f, z == 0 ? -5.4f : 9f);
				for (int j = 0; j < n; j++) {
					float age = ((j + t * 1.9f) % n) / n, y = e[1] - age * 17f * jet;
					boolean floor = !w.air() && y < 0.6f; // spread out over the ground
					int id = j * 13 + x + z * 5, step = (int) (age * 7f);
					float o = (floor ? 9f : 2.4f) * (0.5f + age);
					bit(e[0] + (rnd(id, 0, step) - 0.5f) * o, floor ? 0.8f : y, e[2] + (rnd(id, 2, step) - 0.5f) * o,
							3.2f * Math.min(1.5f, 0.6f + jet * 0.5f) * (1f - age * 0.5f), FIRE[Math.min(3, (int) (age * 3.2f))], 0.8f * (1f - age), true);
				}
			}
		}
		if (!w.air() && m[7] < 48f) {
			for (int i = 0; i < (few ? 12 : 32); i++) {
				float age = (i * 0.37f + t * 0.09f) % 1f, an = rnd(i, 3, 1) * Mth.TWO_PI, d = 16f + age * 32f;
				bit(Mth.cos(an) * d, 1.5f + 2.6f * age, m[11] + Mth.sin(an) * d, 3.4f * (0.6f + age * 1.6f), new float[] { 0.68f, 0.67f, 0.66f },
						0.3f * Math.min(1f, jet) * (1f - Math.max(0f, m[7]) / 48f) * (1f - age), false);
			}
		}
	}

	private void landing(int h, WorkshopClip.Hit hit) {
		float d = t - hit.at();
		if (d < 0f || d > 22f) {
			return;
		}
		float k = hit.power();
		float[] c = hit.pos();
		boolean slam = hit.kind().equals("slam"), step = hit.kind().equals("step"), low = (slam || step) && !w.air();
		int n = step ? 0 : Math.round((6 + 24 * k) * (few ? 0.4f : 1f));
		for (int i = 0; i < n; i++) {
			float life = 4f + 6f * rnd(i, h, 1);
			if (d > life) {
				continue;
			}
			float an = rnd(i, h, 2) * Mth.TWO_PI, v = (1.1f + 2.8f * rnd(i, h, 3)) * (0.5f + k * 0.6f), up = 0.2f + 1.7f * rnd(i, h, 4), e = d / life, r = low ? 25f : 2.2f;
			bit(c[0] + Mth.cos(an) * (r + v * d), Math.max(w.air() ? -99f : 0.3f, c[1] + up * d - 0.14f * d * d), c[2] + (low ? Mth.sin(an) * (r + v * d) : -0.8f - 0.5f * v * d),
					0.68f * (1f - e * 0.5f), e < 0.4f ? FIRE[0] : FIRE[1], 1f - e, true);
		}
		if (low) {
			int m = Math.round((step ? 34 * k : 80) * (few ? 0.4f : 1f));
			float r0 = step ? 6f : 27f, reach = step ? 13f * k + 4f : 34f;
			for (int i = 0; i < m; i++) {
				float life = 11f + 11f * rnd(i, h, 6);
				if (d > life) {
					continue;
				}
				float an = (i + rnd(i, h, 7)) / m * Mth.TWO_PI, e = d / life, q = r0 + reach * (1f - (1f - e) * (1f - e) * (1f - e)) * (0.75f + 0.25f * rnd(i, h, 8));
				bit(c[0] + Mth.cos(an) * q, 1.1f + rnd(i, h, 9) * 3.4f * (0.4f + e) + 2f * e, c[2] + Mth.sin(an) * q, (2.4f + 2.8f * rnd(i, h, 10)) * (0.6f + e * 1.6f),
						new float[] { 0.66f, 0.65f, 0.64f }, 0.5f * (float) Math.pow(1f - e, 1.4), false);
			}
		}
	}

	/** Under a roof the pod comes through it: crumbs and dust fall where it broke in. */
	private void rubble() {
		float d = t - 10f;
		if (w.ceiling < 0f || !w.track().pod() || d < 0f || d > 26f) {
			return;
		}
		float top = w.ceiling * 16f;
		for (int i = 0; i < (few ? 18 : 60); i++) {
			float late = rnd(i, 7, 1) * 8f, a = d - late, x = (rnd(i, 7, 2) - 0.5f) * 54f, z = 28f + (rnd(i, 7, 3) - 0.5f) * 40f, y = top - 0.16f * a * a * 1.6f - a * rnd(i, 7, 4);
			if (a < 0f || y < 0.5f) {
				continue;
			}
			boolean dust = i % 3 == 0;
			bit(x, y, z, dust ? 4f + a * 0.3f : 0.9f + 1.4f * rnd(i, 7, 5), dust ? new float[] { 0.6f, 0.59f, 0.57f } : new float[] { 0.36f, 0.35f, 0.34f },
					dust ? 0.4f * (1f - a / 26f) : 1f, false);
		}
	}

	/** Squares facing the viewer, the far ones first. {@code bright} = the daylight on whatever doesn't glow. */
	void draw(Matrix4f base, VertexConsumer vc, float bright) {
		draw(bits, base, vc, bright);
	}

	static void draw(List<Bit> bits, Matrix4f base, VertexConsumer vc, float bright) {
		draw(bits, base, vc, bright, 0.4f);
	}

	/** {@code near}: how close (blocks) to the camera one may still be. */
	static void draw(List<Bit> bits, Matrix4f base, VertexConsumer vc, float bright, float near) {
		if (bits.isEmpty()) {
			return;
		}
		var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
		Vector3f left = new Vector3f(camera.getLeftVector()), up = new Vector3f(camera.getUpVector());
		Vector3f[] at = new Vector3f[bits.size()];
		Integer[] order = new Integer[at.length];
		for (int i = 0; i < at.length; i++) {
			Bit b = bits.get(i);
			at[i] = base.transformPosition(b.x, b.y, b.z, new Vector3f());
			order[i] = i;
		}
		java.util.Arrays.sort(order, (a, b) -> Float.compare(at[b].lengthSquared(), at[a].lengthSquared()));
		for (int i : order) {
			Bit b = bits.get(i);
			Vector3f p = at[i];
			if (p.lengthSquared() < near * near) {
				continue; // never over the lens
			}
			float s = b.size / 16f * 0.5f, k = b.glows ? 1f : bright;
			for (int j = 0; j < 4; j++) {
				float l = j == 0 || j == 3 ? s : -s, u = j < 2 ? s : -s;
				vc.addVertex(p.x + left.x * l + up.x * u, p.y + left.y * l + up.y * u, p.z + left.z * l + up.z * u).setColor(b.rgb[0] * k, b.rgb[1] * k, b.rgb[2] * k, b.a);
			}
		}
	}
}
