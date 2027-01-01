package com.projecthero.mod.client.ironman.hulkbuster1;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import com.projecthero.mod.ironman.hulkbuster1.RepairTime;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the small things of one moment of a part swap ({@link RepairRig}): the pod's burners, the dust it lands in, orange sparks where
 * metal meets metal. Worked out from the clip time alone, like {@link WorkshopFx}.
 */
final class RepairFx {
	private static final float[] HOT = { 1f, 0.86f, 0.5f }, WARM = { 1f, 0.52f, 0.16f }, DUST = { 0.66f, 0.67f, 0.7f }, SMOKE = { 0.2f, 0.2f, 0.22f };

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
			// braking, standing (it only burns then if it has to keep up with the suit), climbing away
			net.minecraft.world.entity.Entity wearer = j.pod().level().getEntity(j.pod().targetId());
			boolean moving = wearer != null && (!wearer.onGround() || Mth.square(wearer.getX() - wearer.xOld) + Mth.square(wearer.getZ() - wearer.zOld) > 1.0e-4);
			float push = t < RepairTime.LAND - 2 ? 1.6f : t > RepairTime.LET_GO + 9 ? 1.8f : moving ? 0.8f : 0f;
			if (push > 0f) {
				burners(t + 200f, push, k);
			}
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
			if (hit.kind().equals("land")) {
				for (int i = 0; i < 26 / k; i++) {
					float an = i * 0.2417f * k, a = d / 14f, far = 20f + 16f * (1f - (1f - a) * (1f - a)) * rnd(i, h, 5);
					onSuit.add(new WorkshopFx.Bit(c[0] + Mth.cos(an) * far * 1.2f, 0.8f + 4f * a * rnd(i, h, 6), c[2] + Mth.sin(an) * far, 2.6f * (1f - a * 0.5f), DUST, 0.6f * (1f - a), false));
				}
				continue;
			}
			switch (hit.kind()) {
				case "bolt" -> sparks(h, d, c, 8 / k, 0.5f, z);
				default -> {
					sparks(h, d, c, 26 / k, 1f, z);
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

	private void sparks(int id, float d, float[] o, int n, float pow, float z) {
		for (int i = 0; i < n; i++) {
			float life = 4f + 8f * rnd(i, id, 1), e = d / life;
			if (e >= 1f) {
				continue;
			}
			float vx = (rnd(i, id, 2) - 0.5f) * 3f * pow, vy = (rnd(i, id, 3) * 2f - 0.4f) * pow, vz = z * (0.3f + rnd(i, id, 4) * 1.6f) * pow;
			onSuit.add(new WorkshopFx.Bit(o[0] + vx * d, o[1] + vy * d - 0.09f * d * d, o[2] + vz * d, 0.55f * (1f - e * 0.5f), e < 0.45f ? HOT : WARM, 1f - e, true));
		}
	}

	private void burners(float t, float push, int skip) {
		for (int x = -1; x <= 1; x += 2) {
			for (int z = 0; z < 2; z++) {
				for (int i = 0; i < 7; i += skip) {
					float age = (i + t * 1.7f) % 7f / 7f;
					int id = i * 11 + x * 3 + z;
					onPod.add(new WorkshopFx.Bit(x * 21.6f + (rnd(id, 1, (int) (t * 2f)) - 0.5f) * 0.8f, -age * 5.5f * push, (z == 0 ? 9f : -5.4f) + (rnd(id, 2, (int) (t * 2f)) - 0.5f) * 0.8f,
							(1f - age * 0.6f) * 2.6f, age < 0.3f ? HOT : WARM, 0.7f * (1f - age), true));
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
