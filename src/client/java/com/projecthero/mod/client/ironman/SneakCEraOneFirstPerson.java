package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk1IronCharge;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk3ShockBurst;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk4DepthCharge;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * v0.18.11 (user) the Mk I to Mk V Sneak+C attacks, first person: both empty hands play each move
 * ({@code mixin.ItemInHandRendererSneakCEraOneMixin}, the same way each suit's other moves do), on the server's pose clock.
 */
public final class SneakCEraOneFirstPerson {
	private static final float[] REST = f(0, 0, 0, 0, 0, 0);

	private SneakCEraOneFirstPerson() {
	}

	/** {dx, dy, dz, pitch, yaw, roll}, mirrored for the left hand. */
	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static IronManAbilityPose.Play play(AbstractClientPlayer player) {
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		return play != null && EraOneSneakC.isPose(play.anim()) ? play : null;
	}

	/** How much one of these moves owns the hands right now (0 = none plays). */
	public static float weight(AbstractClientPlayer player) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	public static void apply(AbstractClientPlayer player, HumanoidArm arm, float partial, PoseStack pose) {
		IronManAbilityPose.Play play = play(player);
		float w = weight(player);
		if (play == null || w <= 0.001f) {
			return;
		}
		boolean lead = arm == HumanoidArm.RIGHT;
		float side = lead ? 1f : -1f;
		float[] v = sample(play.anim(), IronManAbilityPose.age(play), lead, player.tickCount + partial);
		pose.translate(side * v[0] * w, v[1] * w, v[2] * w);
		float px = side * 0.45f;
		pose.translate(px, -0.45f, -0.7f);
		pose.mulPose(Axis.ZP.rotationDegrees(side * v[5] * w));
		pose.mulPose(Axis.YP.rotationDegrees(side * v[4] * w));
		pose.mulPose(Axis.XP.rotationDegrees(v[3] * w));
		pose.translate(-px, 0.45f, 0.7f);
	}

	private static float[] mix(float[] a, float[] b, float k) {
		float[] o = new float[6];
		for (int i = 0; i < 6; i++) {
			o[i] = Mth.lerp(k, a[i], b[i]);
		}
		return o;
	}

	private static float[] sample(int anim, float t, boolean lead, float clock) {
		switch (anim) {
			case EraOneSneakC.POSE_IRON_CHARGE -> {
				// the fists come up in front like a ram, jolting with each stamp
				float run = SneakCEraOnePose.ease((t - Mk1IronCharge.WINDUP_TICKS + 2f) / 3f);
				float jolt = Math.abs(Mth.sin(t * Mth.PI / 4f)) * 0.09f * run;
				return mix(f(0.05f, -0.25f, 0.2f, -20f, 0f, 0f), f(-0.16f, 0.1f - jolt, -0.2f, 18f, 32f, lead ? 8f : 2f), run);
			}
			case EraOneSneakC.POSE_GOLDEN_SPIN -> {
				// flung out to the sides, swaying as he turns
				float sway = Mth.sin(t * 0.9f + (lead ? 0f : Mth.PI)) * 0.05f;
				return f(0.2f, 0.2f + sway, -0.3f, 5f, -28f, -28f);
			}
			case EraOneSneakC.POSE_SHOCK_BURST -> {
				float out = SneakCEraOnePose.ease((t - Mk3ShockBurst.GATHER_TICKS + 1f) / 2.5f);
				float shake = Mth.sin(clock * 3.1f) * 0.012f * (1f - out);
				return mix(f(-0.32f + shake, 0.08f + (lead ? 0.05f : 0f), 0f, 12f, 48f, 10f), f(0.22f, 0.32f, -0.28f, 35f, -20f, -18f), out);
			}
			case EraOneSneakC.POSE_DEPTH_CHARGE -> {
				float heave = SneakCEraOnePose.ease((t - Mk4DepthCharge.HEAVE_TICKS + 2f) / 3f);
				// both hands low on the right, then swung up and out together
				float[] low = lead ? f(0.02f, -0.35f, 0.15f, -25f, 5f, 0f) : f(-0.5f, -0.3f, 0.05f, -15f, 40f, 0f);
				float[] out = f(-0.14f, 0.12f, -0.45f, 20f, 12f, 0f);
				return mix(mix(low, out, heave), REST, SneakCEraOnePose.ease((t - 9f) / 5f));
			}
			case EraOneSneakC.POSE_SHOCK_TRAP -> {
				if (!lead) {
					return f(0.05f, -0.4f, 0.1f, -10f, 0f, 0f);
				}
				float press = Mth.sin(Mth.clamp((t - 4f) / 5f, 0f, 1f) * Mth.PI);
				return f(-0.2f, -0.12f - press * 0.1f, -0.4f, -42f, 10f, 0f);
			}
			default -> {
				return REST;
			}
		}
	}
}
