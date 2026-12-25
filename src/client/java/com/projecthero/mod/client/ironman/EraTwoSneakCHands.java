package com.projecthero.mod.client.ironman;

import static com.projecthero.mod.client.ironman.EraTwoSneakCPose.ease;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraTwoSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk6FlareBurst;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk7MagneticCrush;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk8AsteroidThrow;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk9LavaGeyser;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** v0.18.11 (user) first person: both empty hands play the Mk VI-IX Sneak+C attacks, on the same beats as {@link EraTwoSneakCPose}. */
public final class EraTwoSneakCHands {
	private static final float[] REST = new float[6];

	private EraTwoSneakCHands() {
	}

	private static IronManAbilityPose.Play play(AbstractClientPlayer p) {
		IronManAbilityPose.Play play = IronManAbilityPose.current(p);
		return play != null && EraTwoSneakC.isPose(play.anim()) ? play : null;
	}

	/** How much one of these moves owns the hands now, 0..1. */
	public static float weight(AbstractClientPlayer p) {
		IronManAbilityPose.Play play = play(p);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	public static void apply(AbstractClientPlayer p, HumanoidArm arm, float partial, PoseStack pose, float w) {
		IronManAbilityPose.Play play = play(p);
		if (play == null) {
			return;
		}
		boolean right = arm == HumanoidArm.RIGHT;
		float side = right ? 1f : -1f;
		float[] v = sample(play.anim(), IronManAbilityPose.age(play), right, p.tickCount + partial);
		pose.translate(side * v[0] * w, v[1] * w, v[2] * w);
		pose.translate(side * 0.45f, -0.45f, -0.7f);
		pose.mulPose(Axis.ZP.rotationDegrees(side * v[5] * w));
		pose.mulPose(Axis.YP.rotationDegrees(side * v[4] * w));
		pose.mulPose(Axis.XP.rotationDegrees(v[3] * w));
		pose.translate(-side * 0.45f, 0.45f, 0.7f);
	}

	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static float[] mix(float[] a, float[] b, float k) {
		float[] o = new float[6];
		for (int i = 0; i < 6; i++) {
			o[i] = Mth.lerp(k, a[i], b[i]);
		}
		return o;
	}

	/** The hand moved (out to its side, up, back), then turned in degrees. */
	private static float[] sample(int anim, float t, boolean right, float clock) {
		switch (anim) {
			case EraTwoSneakC.POSE_FLARES -> {
				float[] crossed = f(-0.38f, 0.12f, 0.05f, 12f, 42f, 0f), flung = f(0.42f, -0.12f, 0.12f, -12f, -42f, 28f);
				float[] v = mix(mix(REST, crossed, ease(t / 3f)), flung, ease((t - Mk6FlareBurst.POP_TICK + 1) / 2.5f));
				return mix(v, REST, ease((t - 11f) / 6f));
			}
			case EraTwoSneakC.POSE_MAGNET -> {
				float up = ease(t / 5f), crush = ease((t - Mk7MagneticCrush.PULL_TICKS + 1) / 2f);
				if (!right) {
					return mix(REST, f(0.1f, -0.25f, 0.1f, 0f, 0f, 0f), up);
				}
				float strain = Mth.sin(clock * 2.9f) * 0.012f * up * (1f - crush);
				float[] open = f(-0.26f, 0.32f + strain, -0.18f + 0.1f * Mth.clamp((t - 6f) / 10f, 0f, 1f), 34f, 12f, 0f);
				float[] fist = f(-0.42f, -0.02f, 0.02f, -8f, 38f, -25f);
				return mix(mix(mix(REST, open, up), fist, crush), REST, ease((t - 24f) / 6f));
			}
			case EraTwoSneakC.POSE_ASTEROID -> {
				float lift = ease(t / Mk8AsteroidThrow.RISE_TICKS), hurl = ease((t - Mk8AsteroidThrow.HURL_TICK + 1.5f) / 2.5f);
				float weight = Mth.sin(clock * 1.7f) * 0.012f * lift * (1f - hurl);
				float[] low = f(-0.1f, -0.3f, -0.1f, -25f, 6f, 0f), high = f(-0.12f, 0.46f + weight, 0.08f, 58f, 6f, 0f);
				float[] thrown = right ? f(-0.3f, 0.05f, -0.5f, -6f, 14f, 0f) : f(0.15f, -0.3f, 0.2f, -20f, 0f, 0f);
				return mix(mix(mix(low, high, lift), thrown, hurl), REST, ease((t - 22f) / 6f));
			}
			case EraTwoSneakC.POSE_GEYSER -> {
				float down = ease(t / 3f), rise = ease((t - Mk9LavaGeyser.ERUPT_TICK + 2) / 3f);
				if (!right) {
					return mix(REST, f(0.15f, -0.15f, 0.1f, 0f, -15f, 0f), down * (1f - rise));
				}
				float tremble = Mth.sin(clock * 3.3f) * 0.012f * down * (1f - rise);
				float[] floor = f(-0.3f, -0.22f + tremble, -0.35f, -48f, 14f, 0f), upper = f(-0.24f, 0.48f, -0.12f, 52f, 10f, 0f);
				return mix(mix(mix(REST, floor, down), upper, rise), REST, ease((t - 22f) / 6f));
			}
			default -> {
				return REST;
			}
		}
	}
}
