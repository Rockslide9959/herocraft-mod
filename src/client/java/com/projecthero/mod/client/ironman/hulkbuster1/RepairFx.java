package com.projecthero.mod.client.ironman.hulkbuster1;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the small things of one moment of a repair ({@link RepairRig}): the pod's burners, orange sparks where metal meets metal, the
 * blue-white weld and its bead cooling behind the tip. Worked out from the clip time alone, like {@link WorkshopFx}.
 */
final class RepairFx {
	private static final float[] HOT = { 1f, 0.86f, 0.5f }, WARM = { 1f, 0.52f, 0.16f }, ARC = { 0.8f, 0.94f, 1f }, COLD = { 0.36f, 0.62f, 1f }, SMOKE = { 0.2f, 0.2f, 0.22f };

	private final List<WorkshopFx.Bit> onSuit = new ArrayList<>(), onPod = new ArrayList<>();
	private final Matrix4f suit;
	@Nullable
	private final Matrix4f pod;

	RepairFx(RepairRig.Job j, float t, @Nullable Matrix4f pod, Matrix4f suit) {
		this.suit = suit;
		this.pod = pod;
		boolean few = Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
		int k = few ? 3 : 1;
		if (pod != null) {
			burners(t + 200f, j.t() < 4f || j.t() > com.projecthero.mod.ironman.hulkbuster1.RepairTime.letGo(j.pod().part()) - 1f ? 1.7f : 0.8f, k);
		}
		if (j.t() < 0f) {
			return;
		}
		List<WorkshopClip.Hit> hits = j.track().hits;
		for (int h = 0; h < hits.size(); h++) {
			WorkshopClip.Hit hit = hits.get(h);
			float d = t - hit.at();
			float[] c = hit.pos();
			if (d < 0f || d > 14f) {
				continue;
			}
			float z = c[2] < 0f ? -1f : 1f;
			switch (hit.kind()) {
				case "weld" -> {
					if (d < 13f) {
						float a = 1f - d / 13f;
						onSuit.add(new WorkshopFx.Bit(c[0], c[1], c[2] - 0.05f, 0.62f, d < 3f ? HOT : WARM, a * a, true));
					}
					if (d < 0.5f) {
						onSuit.add(new WorkshopFx.Bit(c[0], c[1], c[2] - 0.4f, 2.6f, ARC, 0.95f, true));
						onSuit.add(new WorkshopFx.Bit(c[0], c[1], c[2] - 0.5f, 5f, COLD, 0.25f, true));
					}
					sparks(h, d, c, few ? 1 : 3, 0.55f, z, true);
				}
				case "bolt" -> sparks(h, d, c, 8 / k, 0.5f, z, false);
				case "dock" -> sparks(h, d, c, 8 / k, 0.6f, z, false);
				default -> {
					sparks(h, d, c, 26 / k, 1f, z, false);
					for (int i = 0; i < (hit.kind().equals("pull") ? 8 : 4) / k; i++) {
						float a = d / 14f;
						onSuit.add(new WorkshopFx.Bit(c[0] + (rnd(i, h, 20) - 0.5f) * 5f, c[1] + (rnd(i, h, 21) - 0.3f) * 4f + a * 4f, c[2] + z * (0.6f + a * 2f), 1.4f + 2f * a, SMOKE, 0.35f * (1f - a), false));
					}
				}
			}
		}
	}

	private static float rnd(int a, int b, int s) {
		int h = a * 374761393 + b * 668265263 + s * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xffff) / 65535f;
	}

	private void sparks(int id, float d, float[] o, int n, float pow, float z, boolean cold) {
		for (int i = 0; i < n; i++) {
			float life = 4f + 8f * rnd(i, id, 1), e = d / life;
			if (e >= 1f) {
				continue;
			}
			float vx = (rnd(i, id, 2) - 0.5f) * 3f * pow, vy = (rnd(i, id, 3) * 2f - 0.4f) * pow, vz = z * (0.3f + rnd(i, id, 4) * 1.6f) * pow;
			onSuit.add(new WorkshopFx.Bit(o[0] + vx * d, o[1] + vy * d - 0.09f * d * d, o[2] + vz * d, 0.55f * (1f - e * 0.5f), cold ? e < 0.5f ? ARC : COLD : e < 0.45f ? HOT : WARM, 1f - e, true));
		}
	}

	private void burners(float t, float push, int skip) {
		for (int x = -1; x <= 1; x += 2) {
			for (int z = 0; z < 2; z++) {
				for (int i = 0; i < 7; i += skip) {
					float age = (i + t * 1.7f) % 7f / 7f;
					int id = i * 11 + x * 3 + z;
					onPod.add(new WorkshopFx.Bit(x * 8.9f + (rnd(id, 1, (int) (t * 2f)) - 0.5f) * 0.8f, -3.8f - age * 5.5f * push, (z == 0 ? -4.6f : 3.3f) + (rnd(id, 2, (int) (t * 2f)) - 0.5f) * 0.8f,
							(1f - age * 0.6f) * 2.1f, age < 0.3f ? HOT : WARM, 0.7f * (1f - age), true));
				}
			}
		}
	}

	/** {@code inside}: seen by the pilot, who gets no sparks or smoke right on the lens. */
	void draw(MultiBufferSource buffers, float bright, boolean inside) {
		var vc = buffers.getBuffer(RenderType.debugQuads());
		if (pod != null) {
			WorkshopFx.draw(onPod, pod, vc, bright);
		}
		WorkshopFx.draw(onSuit, suit, vc, Mth.clamp(bright, 0.2f, 1f), inside ? 1.15f : 0.4f);
	}
}
