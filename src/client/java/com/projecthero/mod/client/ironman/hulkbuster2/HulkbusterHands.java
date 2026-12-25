package com.projecthero.mod.client.ironman.hulkbuster2;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.ironman.IronManAbilityPose;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraThreeHulkbuster;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** v0.18.11 Hulkbuster V2, first person: both gauntlets work its moves (the same clock and beats as {@link HulkbusterPose}) and roll with its walk. */
public final class HulkbusterHands {
	private static final float[] REST = new float[6];

	private HulkbusterHands() {
	}

	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static IronManAbilityPose.Play play(AbstractClientPlayer p) {
		IronManAbilityPose.Play play = IronManAbilityPose.current(p);
		return play != null && IronManAbilityFx.isHulkbusterTwoPose(play.anim()) ? play : null;
	}

	/** How much a move (or, a little, the walk) owns the hands now. */
	public static float weight(AbstractClientPlayer p, float partial) {
		if (!EraThree.HULKBUSTER.equals(IronManArmor.wornSuitId(p))) {
			return 0f;
		}
		IronManAbilityPose.Play play = play(p);
		if (HulkbusterSwapView.handAway(p, true, partial) > 0f || HulkbusterSwapView.handAway(p, false, partial) > 0f) {
			return 1f; // an arm is being changed
		}
		if (play != null) {
			float t = IronManAbilityPose.age(play);
			return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
		}
		return 0f;
	}

	/** Moves the hand {@code arm} for the move playing now. */
	public static void apply(AbstractClientPlayer p, HumanoidArm arm, float partial, PoseStack pose, float w) {
		boolean right = arm == HumanoidArm.RIGHT;
		pose.translate(0f, -1.3f * HulkbusterSwapView.handAway(p, right, partial), 0f);
		IronManAbilityPose.Play play = play(p);
		if (play == null) {
			return;
		}
		float side = right ? 1f : -1f;
		float[] v = sample(play.anim(), IronManAbilityPose.age(play), right, p.tickCount + partial);
		pose.translate(side * v[0] * w, v[1] * w, v[2] * w);
		pose.translate(side * 0.45f, -0.45f, -0.7f);
		pose.mulPose(Axis.ZP.rotationDegrees(side * v[5] * w));
		pose.mulPose(Axis.YP.rotationDegrees(side * v[4] * w));
		pose.mulPose(Axis.XP.rotationDegrees(v[3] * w));
		pose.translate(-side * 0.45f, 0.45f, 0.7f);
	}

	private static float[] mix(float[] a, float[] b, float k) {
		float[] o = new float[6];
		for (int i = 0; i < 6; i++) {
			o[i] = Mth.lerp(k, a[i], b[i]);
		}
		return o;
	}

	/** The hand's offset {@code t} ticks into {@code anim}: moved (out to its side, up, back), then turned in degrees. */
	private static float[] sample(int anim, float t, boolean right, float clock) {
		switch (anim) {
			case IronManAbilityFx.HB2_PILE -> {
				return right ? mix(f(0.05f, 0.45f, 0.25f, 55f, 0f, 0f), f(-0.3f, 0.0f, -0.55f, -18f, 14f, 0f), HulkbusterPose.hammer(t))
						: f(-0.15f, 0.05f, -0.35f, 5f, 12f, 0f);
			}
			case IronManAbilityFx.HB2_BALL -> {
				int a = EraThreeHulkbuster.BALL_FIRST, b = EraThreeHulkbuster.BALL_SECOND, c = EraThreeHulkbuster.BALL_RELEASE;
				float k = t < a ? t / a : t < b ? (t - a) / (b - a) : Mth.clamp((t - b) / (c - b), 0f, 1f);
				float over = t < a ? HulkbusterPose.smooth(k) : t < b ? 1f - 2f * HulkbusterPose.smooth(k) : -1f + HulkbusterPose.smooth(k);
				float up = t < b ? Mth.sin(Mth.PI * k) : t < c ? HulkbusterPose.smooth(k) : 1f - HulkbusterPose.smooth((t - c) / 3f);
				return f(-0.2f + (right ? 0.3f : -0.3f) * over, 0.42f * up - 0.02f, -0.35f + 0.3f * up, 45f * up - 8f, 10f, 0f);
			}
			case IronManAbilityFx.HB2_TRAIN -> {
				float beat = Mth.sin(t * 0.85f * 2f) * 0.02f;
				return right ? f(-0.38f, 0.08f + beat, -0.25f, 10f, 48f, -12f) : f(-0.3f, -0.08f + beat, -0.12f, 6f, 42f, -8f);
			}
			case IronManAbilityFx.HB2_FAULT_LEAP -> {
				return mix(REST, f(-0.1f, 0.5f, 0.2f, 62f, 6f, 0f), HulkbusterPose.smooth(t / 6f));
			}
			case IronManAbilityFx.HB2_FAULT_STOMP -> {
				return mix(f(-0.12f, -0.22f, -0.45f, -38f, 6f, 0f), REST, HulkbusterPose.smooth((t - 7f) / 9f));
			}
			case IronManAbilityFx.HB2_BROADSIDE -> {
				float k = HulkbusterPose.smooth(t / EraThreeHulkbuster.SIDE_BRACE);
				float beat = t < EraThreeHulkbuster.SIDE_BRACE ? -1f : (t - EraThreeHulkbuster.SIDE_BRACE) % 10f - (right ? 7f : 2f);
				float kick = beat < 0f || beat > 4f ? 0f : 1f - beat / 4f;
				float shake = Mth.sin(clock * 2.9f + (right ? 0f : 1.5f)) * 0.008f * k;
				return mix(REST, f(0.02f, 0.14f + shake + kick * 0.05f, -0.22f + kick * 0.25f, 16f + kick * 18f, -4f, 0f), k);
			}
			case IronManAbilityFx.HB2_JACK -> {
				float c = (t % EraThreeHulkbuster.JACK_EVERY) / EraThreeHulkbuster.JACK_EVERY;
				float back = c < 0.35f ? HulkbusterPose.smooth(c / 0.35f) : 1f - HulkbusterPose.smooth((c - 0.35f) / 0.65f);
				return right ? f(-0.25f, 0.1f, -0.5f + 0.4f * back, 4f, 8f, 0f) : f(-0.3f, -0.05f, -0.15f + 0.12f * back, 0f, 30f, 0f);
			}
			case IronManAbilityFx.HB2_CAGE -> {
				float k = HulkbusterPose.smooth((t - 2f) / 4f);
				return right ? REST : mix(f(0.05f, -0.4f, 0.2f, -35f, 0f, 0f), f(-0.2f, 0.12f, -0.4f, 14f, 8f, 0f), k);
			}
			case IronManAbilityFx.HB2_DROP -> {
				float up = HulkbusterPose.smooth(t / 5f), down = HulkbusterPose.smooth((t - 19f) / 4f);
				return right ? mix(mix(REST, f(-0.1f, 0.4f, 0.1f, 55f, 4f, 0f), up), f(-0.15f, 0f, -0.4f, -20f, 6f, 0f), down) : REST;
			}
			default -> {
				return REST;
			}
		}
	}
}
