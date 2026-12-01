package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk IX Inferno moveset, third person: the MK9I_* move poses (driven by the server pose clock, {@link IronManAbilityPose},
 * which hands them over here). Heavy, braced and hot: palm thrusts that kick back, a flamethrower brace, a spinning palms-up tornado
 * stance that bursts open for the Hellfire Nova, a ground-blasting launch and an overhead slam.
 */
public final class IronManInfernoPose {
	private IronManInfernoPose() {
	}

	/** One Mk IX move pose ({@code t} ticks in, weight {@code w}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK9I_BLAST, IronManAbilityFx.MK9I_BLAST_LEFT -> {
				// a palm thrust on the aim with a hard recoil, the other hand pulled back to the hip
				boolean left = anim == IronManAbilityFx.MK9I_BLAST_LEFT;
				float kick = t < 4 ? (4 - t) / 4f * 0.5f : 0f;
				set(left ? m.leftArm : m.rightArm, w, aimX - kick, aimY + (left ? 0.05f : -0.05f), 0f);
				set(left ? m.rightArm : m.leftArm, w, 0.55f, 0f, left ? 0.25f : -0.25f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, (left ? 0.15f : -0.15f) + kick * (left ? -0.2f : 0.2f));
				HipBend.pitch(m, w, -kick * 0.2f);
			}
			case IronManAbilityFx.MK9I_STREAM -> {
				// (held) the right forearm levelled like a flamethrower, the left hand bracing the elbow, a steady shudder
				float tremble = Mth.sin(ageInTicks * 3.3f) * 0.02f;
				set(m.rightArm, w, aimX + tremble, aimY - 0.05f, 0f);
				set(m.leftArm, w, aimX + 0.45f - tremble, aimY + 0.6f, 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.1f);
				HipBend.pitch(m, w, 0.06f);
				set(m.rightLeg, w, 0.25f, 0f, 0.05f);
				set(m.leftLeg, w, -0.25f, 0f, -0.05f);
			}
			case IronManAbilityFx.MK9I_NOVA_CHARGE -> {
				// (held while the tornado spins) arms spread low, palms up, the body slowly turning, the heat shaking it
				float k = Mth.clamp(t / 8f, 0f, 1f);
				float tremble = Mth.sin(ageInTicks * 3.4f) * 0.04f * k;
				set(m.rightArm, w, -0.35f + tremble, 0f, Mth.lerp(k, 0.3f, 1.1f));
				set(m.leftArm, w, -0.35f - tremble, 0f, Mth.lerp(k, -0.3f, -1.1f));
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.sin(ageInTicks * 0.25f) * 0.25f * k);
				HipBend.pitch(m, w, -0.1f * k);
				set(m.rightLeg, w, 0f, 0f, 0.2f * k);
				set(m.leftLeg, w, 0f, 0f, -0.2f * k);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.3f * k);
			}
			case IronManAbilityFx.MK9I_NOVA_BURST -> {
				// everything thrown open, head back
				float k = Mth.clamp(t / 3f, 0f, 1f);
				set(m.rightArm, w, -0.5f, 0f, Mth.lerp(k, 1.1f, 2.3f));
				set(m.leftArm, w, -0.5f, 0f, Mth.lerp(k, -1.1f, -2.3f));
				HipBend.pitch(m, w, -0.25f);
				set(m.rightLeg, w, 0f, 0f, 0.35f);
				set(m.leftLeg, w, 0f, 0f, -0.35f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.45f);
			}
			case IronManAbilityFx.MK9I_DASH -> {
				// streamlined: arms swept back along the body, palms burning, legs together
				set(m.rightArm, w, 0.65f, 0f, 0.25f);
				set(m.leftArm, w, 0.65f, 0f, -0.25f);
				HipBend.pitch(m, w, 0.45f);
				set(m.rightLeg, w, 0.3f, 0f, 0.02f);
				set(m.leftLeg, w, 0.3f, 0f, -0.02f);
			}
			case IronManAbilityFx.MK9I_LEAP -> {
				// launch: arms straight down at the sides, palms blasting the ground, knees tucking after the kick
				float k = Mth.clamp(t / 4f, 0f, 1f);
				set(m.rightArm, w, 0.1f, 0f, 0.35f);
				set(m.leftArm, w, 0.1f, 0f, -0.35f);
				set(m.rightLeg, w, Mth.lerp(k, 0f, -0.5f), 0f, 0.05f);
				set(m.leftLeg, w, Mth.lerp(k, 0f, -0.3f), 0f, -0.05f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.35f);
			}
			case IronManAbilityFx.MK9I_SLAM_DIVE -> {
				// (held while falling) both fists locked overhead and driven down at the ground, legs trailing
				set(m.rightArm, w, -2.9f, -0.2f, -0.1f);
				set(m.leftArm, w, -2.9f, 0.2f, 0.1f);
				HipBend.pitch(m, w, 0.35f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.55f);
				set(m.rightLeg, w, 0.15f, 0f, 0.03f);
				set(m.leftLeg, w, 0.15f, 0f, -0.03f);
			}
			case IronManAbilityFx.MK9I_STEAM -> {
				// both palms pushed forward on the aim, then held there venting, the body leaning into it
				float out = Mth.clamp(t / 3f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(out, -1.4f, aimX), Mth.lerp(out, 0.5f, aimY - 0.2f), 0f);
				set(m.leftArm, w, Mth.lerp(out, -1.4f, aimX), Mth.lerp(out, -0.5f, aimY + 0.2f), 0f);
				HipBend.pitch(m, w, 0.15f * out);
				set(m.rightLeg, w, -0.2f * out, 0f, 0.05f);
				set(m.leftLeg, w, 0.25f * out, 0f, -0.05f);
			}
			case IronManAbilityFx.MK9I_OVERLOAD_CHARGE -> {
				// the right hand pressed to the chest reactor, the left arm out and back, trembling
				float tremble = Mth.sin(ageInTicks * 2.7f) * 0.03f * Mth.clamp(t / 16f, 0.2f, 1f);
				set(m.rightArm, w, -1.15f + tremble, -0.75f, 0f);
				set(m.leftArm, w, 0.35f - tremble, 0f, -0.75f);
				HipBend.pitch(m, w, -0.12f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.3f);
			}
			default -> {
			}
		}
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}
}
