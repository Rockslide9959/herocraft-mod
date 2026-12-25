package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk1IronCharge;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk2GoldenSpin;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk3ShockBurst;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk4DepthCharge;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 (user) the Mk I to Mk V Sneak+C attacks, third person. Iron Charge: head down, fists back, stamping. Golden Spin: arms out
 * wide on one skate while {@code SneakCEraOneBodyMixin} turns the whole body. Shock Burst: arms crossed tight, then flung wide. Depth
 * Charge: a two-handed heave off the right hip. Shock Trap: down on one knee, the right hand pressed to the ground.
 */
public final class SneakCEraOnePose {
	private SneakCEraOnePose() {
	}

	static float ease(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		switch (anim) {
			case EraOneSneakC.POSE_IRON_CHARGE -> ironCharge(m, t, w);
			case EraOneSneakC.POSE_GOLDEN_SPIN -> goldenSpin(m, t, w);
			case EraOneSneakC.POSE_SHOCK_BURST -> shockBurst(m, t, w, ageInTicks);
			case EraOneSneakC.POSE_DEPTH_CHARGE -> depthCharge(m, t, w);
			case EraOneSneakC.POSE_SHOCK_TRAP -> shockTrap(m, t, w);
			default -> {
			}
		}
		m.hat.copyFrom(m.head);
	}

	private static void ironCharge(HumanoidModel<?> m, float t, float w) {
		float run = ease((t - Mk1IronCharge.WINDUP_TICKS + 2f) / 3f);
		// winding up he rocks back on his heels, then drops his whole weight into it
		HipBend.pitch(m, w, Mth.lerp(run, -0.18f, 0.85f));
		m.head.xRot = Mth.lerp(w, m.head.xRot, Mth.lerp(run, 0.25f, 0.75f));
		m.head.yRot *= 1f - w;
		float stamp = Mth.sin(t * Mth.PI / 4f);
		set(m.rightArm, w, Mth.lerp(run, -0.5f, 0.75f) + stamp * 0.15f * run, 0f, 0.35f);
		set(m.leftArm, w, Mth.lerp(run, -0.5f, 0.75f) - stamp * 0.15f * run, 0f, -0.35f);
		set(m.rightLeg, w, Mth.lerp(run, t < 4f ? -0.7f * ease(t / 3f) : 0f, stamp * 1.05f), 0f, 0.08f);
		set(m.leftLeg, w, Mth.lerp(run, 0.15f, -stamp * 1.05f), 0f, -0.08f);
	}

	private static void goldenSpin(HumanoidModel<?> m, float t, float w) {
		float open = ease((t - 1f) / 4f);
		HipBend.pitch(m, w, 0.12f);
		m.head.xRot = Mth.lerp(w, m.head.xRot, 0.05f);
		m.head.yRot *= 1f - w;
		set(m.rightArm, w, -0.15f, 0f, Mth.lerp(open, 0.3f, 1.5f));
		set(m.leftArm, w, -0.15f, 0f, -Mth.lerp(open, 0.3f, 1.5f));
		set(m.rightLeg, w, 0.05f, 0f, 0.04f);
		// the free skate held out behind
		set(m.leftLeg, w, 0.55f * open, 0f, -0.35f * open);
	}

	private static void shockBurst(HumanoidModel<?> m, float t, float w, float clock) {
		float out = ease((t - Mk3ShockBurst.GATHER_TICKS + 1f) / 2.5f);
		float shake = Mth.sin(clock * 3.1f) * 0.05f * (1f - out);
		HipBend.pitch(m, w, Mth.lerp(out, 0.42f, -0.22f));
		m.head.xRot = Mth.lerp(w, m.head.xRot, Mth.lerp(out, 0.55f, -0.4f));
		set(m.rightArm, w, Mth.lerp(out, -1.25f, -0.25f) + shake, Mth.lerp(out, -0.75f, 0f), Mth.lerp(out, 0f, 1.75f));
		set(m.leftArm, w, Mth.lerp(out, -1.05f, -0.25f) - shake, Mth.lerp(out, 0.75f, 0f), -Mth.lerp(out, 0f, 1.75f));
		set(m.rightLeg, w, Mth.lerp(out, -0.1f, 0.1f), 0f, Mth.lerp(out, 0.05f, 0.25f));
		set(m.leftLeg, w, Mth.lerp(out, 0.15f, -0.1f), 0f, -Mth.lerp(out, 0.05f, 0.25f));
	}

	private static void depthCharge(HumanoidModel<?> m, float t, float w) {
		float heave = ease((t - Mk4DepthCharge.HEAVE_TICKS + 2f) / 3f);
		HipBend.pitch(m, w, Mth.lerp(heave, 0.3f, 0.35f));
		m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(heave, 0.55f, -0.3f));
		set(m.rightArm, w, Mth.lerp(heave, 0.45f, -1.35f), Mth.lerp(heave, 0.1f, -0.25f), 0.12f);
		set(m.leftArm, w, Mth.lerp(heave, -0.35f, -1.35f), Mth.lerp(heave, 0.7f, 0.25f), Mth.lerp(heave, 0.2f, -0.12f));
		set(m.rightLeg, w, Mth.lerp(heave, 0.15f, 0.5f), 0f, 0.12f);
		set(m.leftLeg, w, Mth.lerp(heave, -0.15f, -0.5f), 0f, -0.12f);
	}

	private static void shockTrap(HumanoidModel<?> m, float t, float w) {
		HipBend.pitch(m, w, 0.75f);
		m.head.xRot = Mth.lerp(w, m.head.xRot, 0.7f);
		m.head.yRot *= 1f - w;
		float press = Mth.sin(Mth.clamp((t - 4f) / 5f, 0f, 1f) * Mth.PI);
		set(m.rightArm, w, -0.55f + press * 0.12f, -0.2f, 0f);
		set(m.leftArm, w, -0.95f, 0.15f, -0.1f);
		set(m.rightLeg, w, 1.15f, 0f, 0.05f);
		set(m.leftLeg, w, -1.0f, 0f, -0.1f);
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	/** The Golden Spin is playing (its skates are out whether or not Skates mode is on). */
	public static boolean spinning(Player player) {
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		return play != null && play.anim() == EraOneSneakC.POSE_GOLDEN_SPIN;
	}

	/** How far the Golden Spin has turned the whole body (degrees, the way a growing yaw turns). */
	public static float turnDegrees(Player player) {
		return spinning(player) ? Mk2GoldenSpin.turn(IronManAbilityPose.age(IronManAbilityPose.current(player))) : 0f;
	}

	/** How far the Shock Trap's kneel lowers the body (blocks). */
	public static float kneel(Player player) {
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		if (play == null || play.anim() != EraOneSneakC.POSE_SHOCK_TRAP) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return 0.38f * Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 2f), 0f, 1f);
	}
}
