package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk III Classic moveset, third person: the MK3_* move poses (driven by the server pose clock,
 * {@link IronManAbilityPose}, which hands them over here). Light and quick next to the Mk I / Mk II: snappy palm shots, a
 * servo straight right, a fist-first dive, a hovering stance, a shoulder-first ram.
 */
public final class IronManMk3Pose {
	private IronManMk3Pose() {
	}

	/** One Mk III move pose ({@code t} ticks in, weight {@code w} -- the eased in / out of {@link IronManAbilityPose}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK3_REPULSOR -> {
				// the right palm snapped out on the aim, wrist cocked back, a sharp recoil
				float kick = t < 4 ? (4 - t) / 4f * 0.4f : 0f;
				set(m.rightArm, w, aimX - kick, aimY - 0.06f, 0f);
				set(m.leftArm, w, 0.25f, 0f, -0.15f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.12f);
			}
			case IronManAbilityFx.MK3_REPULSOR_LEFT -> {
				// v0.17.7 (user): the mirror -- the left palm fires (the hand is picked 50/50 per shot on the server)
				float kick = t < 4 ? (4 - t) / 4f * 0.4f : 0f;
				set(m.leftArm, w, aimX - kick, aimY + 0.06f, 0f);
				set(m.rightArm, w, 0.25f, 0f, 0.15f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, 0.12f);
			}
			case IronManAbilityFx.MK3_BARRAGE -> {
				// both palms out, alternating kicks (right on even beats, left on odd)
				float beat = t % 4f;
				boolean rightBeat = ((int) (t / 4f)) % 2 == 0;
				float kick = beat < 2f ? (2f - beat) / 2f * 0.35f : 0f;
				set(m.rightArm, w, aimX - (rightBeat ? kick : 0f), aimY - 0.15f, 0f);
				set(m.leftArm, w, aimX - (rightBeat ? 0f : kick), aimY + 0.15f, 0f);
				HipBend.pitch(m, w, 0.05f);
			}
			case IronManAbilityFx.MK3_SERVO_PUNCH -> {
				if (t < 3f) {
					// a short servo wind-up: the right fist drawn back at the hip, the body turned
					set(m.rightArm, w, 0.7f, 0.25f, 0.1f);
					set(m.leftArm, w, -0.6f, -0.2f, 0f);
					m.body.yRot = Mth.lerp(w, m.body.yRot, 0.4f);
				} else {
					float k = Mth.clamp((t - 3f) / 1.5f, 0f, 1f);
					set(m.rightArm, w, Mth.lerp(k, 0.7f, aimX), Mth.lerp(k, 0.25f, aimY - 0.08f), 0f);
					set(m.leftArm, w, Mth.lerp(k, -0.6f, 0.4f), 0f, -0.1f);
					m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(k, 0.4f, -0.35f));
					set(m.rightLeg, w * k, -0.3f, 0f, 0.05f);
					set(m.leftLeg, w * k, 0.3f, 0f, -0.05f);
				}
			}
			case IronManAbilityFx.MK3_FLYING_PUNCH -> {
				// the whole suit behind the right fist: arm locked forward on the aim, the left swept back, legs trailing
				set(m.rightArm, w, aimX, aimY - 0.05f, 0f);
				set(m.leftArm, w, 0.9f, 0f, -0.25f);
				HipBend.pitch(m, w, 0.25f);
				set(m.rightLeg, w, 0.35f, 0f, 0.05f);
				set(m.leftLeg, w, 0.5f, 0f, -0.05f);
			}
			case IronManAbilityFx.MK3_DIVE -> {
				// fist-first straight down: the right fist below, the left arm tucked, legs together and straight
				set(m.rightArm, w, -0.2f, 0f, 0.05f);
				set(m.leftArm, w, 0.15f, 0f, -0.35f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.6f);
				set(m.rightLeg, w, 0f, 0f, 0.02f);
				set(m.leftLeg, w, 0f, 0f, -0.02f);
			}
			case IronManAbilityFx.MK3_DIVE_SLAM -> {
				// the three-point landing: crouched over a bent knee, the right fist on the ground, the left arm out behind
				float settle = Mth.clamp((t - 10f) / 6f, 0f, 1f);
				float k = w * (1f - settle * 0.6f);
				set(m.rightArm, k, -0.35f, 0f, 0.1f);
				set(m.leftArm, k, 0.75f, 0f, -0.45f);
				HipBend.pitch(m, k, 0.65f);
				m.head.xRot = Mth.lerp(k, m.head.xRot, -0.1f);
				set(m.rightLeg, k, -1.2f, 0f, 0.1f);
				set(m.leftLeg, k, 0.6f, 0f, -0.15f);
			}
			case IronManAbilityFx.MK3_OIL_SLICK -> {
				// round 3 (held while Z sprays): the right palm aimed down ahead at the oil, a small wobble from the stream's
				// kick; the left arm out for balance, knees a little bent, leaning over it
				float k = Mth.clamp(t / 3f, 0f, 1f);
				float wob = Mth.sin(ageInTicks * 1.7f) * 0.03f;
				set(m.rightArm, w * k, aimX + 0.55f + wob, aimY - 0.1f, 0.05f);
				set(m.leftArm, w * k, -0.25f, 0f, -0.75f);
				HipBend.pitch(m, w * k, 0.18f);
				set(m.rightLeg, w * k, -0.25f, 0f, 0.08f);
				set(m.leftLeg, w * k, 0.15f, 0f, -0.08f);
			}
			case IronManAbilityFx.MK3_UNIBEAM -> {
				// round 3 (held while the Unibeam fires): chest thrust out at the beam, arms swept back and down, fists clenched,
				// a fine shudder from the recoil
				float k = Mth.clamp(t / 3f, 0f, 1f);
				float shake = Mth.sin(ageInTicks * 3.1f) * 0.02f;
				set(m.rightArm, w * k, 0.45f + shake, 0.1f, 0.55f);
				set(m.leftArm, w * k, 0.45f - shake, -0.1f, -0.55f);
				HipBend.pitch(m, w * k, -0.22f);
				set(m.rightLeg, w * k, -0.3f, 0f, 0.1f);
				set(m.leftLeg, w * k, 0.35f, 0f, -0.1f);
			}
			case IronManAbilityFx.MK3_JET_BOOST -> {
				// arms locked down and back, palms jetting, the body leaning hard into the burst
				set(m.rightArm, w, 0.55f, 0f, 0.3f);
				set(m.leftArm, w, 0.55f, 0f, -0.3f);
				HipBend.pitch(m, w, 0.35f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.3f);
				set(m.rightLeg, w, 0.3f, 0f, 0.04f);
				set(m.leftLeg, w, 0.4f, 0f, -0.04f);
			}
			case IronManAbilityFx.MK3_HOVER_STRIKE -> {
				// round 3, the Hover Strike's hover: palms down and out at the hips (the stabilisers), legs together, the head
				// on the target; the dive itself plays MK3_FLYING_PUNCH
				float bob = Mth.sin(ageInTicks * 0.25f) * 0.04f;
				set(m.rightArm, w, 0.1f + bob, 0f, 0.55f);
				set(m.leftArm, w, 0.1f - bob, 0f, -0.55f);
				set(m.rightLeg, w, 0.05f, 0f, 0.03f);
				set(m.leftLeg, w, 0.05f, 0f, -0.03f);
			}
			case IronManAbilityFx.MK3_MAGNETIC_PULL -> {
				// round 3: both palms thrown out on the aim (the field), then hauled back to the chest as everything flies in
				float haul = Mth.clamp((t - 4f) / 6f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(haul, aimX, -0.9f), Mth.lerp(haul, aimY - 0.12f, -0.4f), 0f);
				set(m.leftArm, w, Mth.lerp(haul, aimX, -0.9f), Mth.lerp(haul, aimY + 0.12f, 0.4f), 0f);
				HipBend.pitch(m, w, -0.12f * haul);
				set(m.rightLeg, w * haul, -0.2f, 0f, 0.06f);
				set(m.leftLeg, w * haul, 0.25f, 0f, -0.06f);
			}
			case IronManAbilityFx.MK3_POWER_TAP -> {
				// crouched, both palms down and out, drawing the current in, a fine tremble
				float tremble = Mth.sin(ageInTicks * 2.6f) * 0.03f;
				set(m.rightArm, w, -0.55f + tremble, 0f, 0.65f);
				set(m.leftArm, w, -0.55f - tremble, 0f, -0.65f);
				HipBend.pitch(m, w, 0.3f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.25f);
				set(m.rightLeg, w, -0.5f, 0f, 0.15f);
				set(m.leftLeg, w, 0.2f, 0f, -0.15f);
			}
			case IronManAbilityFx.MK3_TURBO_RAM -> {
				// right shoulder first, head tucked, both arms swept back
				HipBend.pitch(m, w, 0.45f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.55f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.4f);
				set(m.rightArm, w, 0.6f, 0f, 0.2f);
				set(m.leftArm, w, 0.9f, 0f, -0.3f);
				set(m.rightLeg, w, 0.3f, 0f, 0.05f);
				set(m.leftLeg, w, 0.5f, 0f, -0.05f);
			}
			case IronManAbilityFx.MK3_OVERLOAD_CHARGE -> {
				// the right hand pressed to the chest reactor, the left arm out and back, head tipped back, trembling
				float tremble = Mth.sin(ageInTicks * 2.7f) * 0.03f * Mth.clamp(t / 16f, 0.2f, 1f);
				set(m.rightArm, w, -1.15f + tremble, -0.75f, 0f);
				set(m.leftArm, w, 0.35f - tremble, 0f, -0.75f);
				HipBend.pitch(m, w, -0.12f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.3f);
			}
			case IronManAbilityFx.MK3_ATTACHE -> {
				// the case held out low in the right hand, the left hand on its latches
				set(m.rightArm, w, -0.6f, -0.15f, 0f);
				set(m.leftArm, w, -0.75f, 0.45f, 0f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.3f);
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
