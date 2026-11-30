package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk VI Suitcase moveset, third person: the MK6_* move poses (driven by the server pose clock, {@link IronManAbilityPose},
 * which hands them over here). An upgraded Mk III, so the body language is the Mk III's made sharper and quicker: palm snaps on the
 * aim, both forearms levelled for the twin lasers, a full-turn spin for the Laser Slice, the chest pushed out for the Unibeam, arms
 * flung wide for the Overcharge, a tucked roll for the dodge, squared shoulders for the rockets.
 */
public final class IronManMk6Pose {
	private IronManMk6Pose() {
	}

	/** One Mk VI move pose ({@code t} ticks in, weight {@code w} -- the eased in / out of {@link IronManAbilityPose}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK6_REPULSOR, IronManAbilityFx.MK6_REPULSOR_LEFT -> {
				// a sharp palm snap on the aim with a short kick, the other hand cocked at the hip
				boolean left = anim == IronManAbilityFx.MK6_REPULSOR_LEFT;
				float kick = t < 3f ? (3f - t) / 3f * 0.4f : 0f;
				set(left ? m.leftArm : m.rightArm, w, aimX - kick, aimY + (left ? 0.05f : -0.05f), 0f);
				set(left ? m.rightArm : m.leftArm, w, 0.2f, 0f, left ? 0.18f : -0.18f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, left ? 0.15f : -0.15f);
			}
			case IronManAbilityFx.MK6_CHARGING -> {
				// both palms forward together on the aim, trembling as they spin up
				float tremble = Mth.sin(ageInTicks * 2.3f) * 0.025f;
				set(m.rightArm, w, aimX + tremble, aimY - 0.16f, 0f);
				set(m.leftArm, w, aimX - tremble, aimY + 0.16f, 0f);
				HipBend.pitch(m, w, 0.06f);
				set(m.rightLeg, w, -0.25f, 0f, 0.06f);
				set(m.leftLeg, w, 0.2f, 0f, -0.06f);
			}
			case IronManAbilityFx.MK6_CHARGED_BLAST -> {
				float kick = t < 6f ? (6f - t) / 6f * 0.6f : 0f;
				set(m.rightArm, w, aimX - kick, aimY - 0.16f, 0f);
				set(m.leftArm, w, aimX - kick, aimY + 0.16f, 0f);
				HipBend.pitch(m, w, -kick * 0.35f);
				set(m.rightLeg, w, -0.3f, 0f, 0.06f);
				set(m.leftLeg, w, 0.25f, 0f, -0.06f);
			}
			case IronManAbilityFx.MK6_WRIST_LASERS -> {
				// both forearms levelled on the aim, a little apart, wrists cocked up (the lasers come off the wrists), a fine buzz
				float buzz = Mth.sin(ageInTicks * 3.1f) * 0.012f;
				set(m.rightArm, w, aimX + 0.08f + buzz, aimY - 0.22f, 0.05f);
				set(m.leftArm, w, aimX + 0.08f - buzz, aimY + 0.22f, -0.05f);
				HipBend.pitch(m, w, 0.04f);
			}
			case IronManAbilityFx.MK6_LASER_SLICE -> {
				// the Iron Man 2 spin: crouched, both arms out wide and level, the body turning a full circle, the lasers trailing
				float k = Mth.clamp(t / 8f, 0f, 1f);
				float spin = (k * k * (3f - 2f * k)) * Mth.TWO_PI;
				m.body.yRot = Mth.lerp(w, m.body.yRot, spin);
				set(m.rightArm, w, -Mth.HALF_PI, spin, 1.35f);
				set(m.leftArm, w, -Mth.HALF_PI, spin, -1.35f);
				HipBend.pitch(m, w, 0.25f);
				set(m.rightLeg, w, -0.55f, 0f, 0.25f);
				set(m.leftLeg, w, 0.15f, 0f, -0.35f);
			}
			case IronManAbilityFx.MK6_UNIBEAM -> {
				// chest pushed out at the aim, arms swept back and down, braced legs
				set(m.rightArm, w, 0.6f, 0f, 0.5f);
				set(m.leftArm, w, 0.6f, 0f, -0.5f);
				HipBend.pitch(m, w, -0.18f);
				set(m.rightLeg, w, -0.3f, 0f, 0.1f);
				set(m.leftLeg, w, 0.3f, 0f, -0.1f);
			}
			case IronManAbilityFx.MK6_OVERCHARGE -> {
				// a crouch hugging the reactor, then everything flung wide as it bursts, head back
				float burst = Mth.clamp((t - 4f) / 3f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(burst, -1.1f, -0.4f), Mth.lerp(burst, -0.7f, 0f), Mth.lerp(burst, 0f, 1.9f));
				set(m.leftArm, w, Mth.lerp(burst, -1.1f, -0.4f), Mth.lerp(burst, 0.7f, 0f), Mth.lerp(burst, 0f, -1.9f));
				HipBend.pitch(m, w, Mth.lerp(burst, 0.35f, -0.25f));
				m.head.xRot = Mth.lerp(w, m.head.xRot, Mth.lerp(burst, 0.3f, -0.45f));
				set(m.rightLeg, w, 0f, 0f, Mth.lerp(burst, 0.05f, 0.3f));
				set(m.leftLeg, w, 0f, 0f, Mth.lerp(burst, -0.05f, -0.3f));
			}
			case IronManAbilityFx.MK6_JET_BOOST -> {
				// palms thrown back like thrusters, the body leaning hard into the burst, legs trailing
				set(m.rightArm, w, 0.55f, 0f, 0.4f);
				set(m.leftArm, w, 0.55f, 0f, -0.4f);
				HipBend.pitch(m, w, 0.45f);
				set(m.rightLeg, w, 0.3f, 0f, 0.05f);
				set(m.leftLeg, w, 0.45f, 0f, -0.05f);
			}
			case IronManAbilityFx.MK6_BARREL_ROLL, IronManAbilityFx.MK6_BARREL_ROLL_LEFT -> {
				// tucked tight: arms in to the chest, knees together, the whole body rolled toward the side it goes
				boolean left = anim == IronManAbilityFx.MK6_BARREL_ROLL_LEFT;
				float k = Mth.clamp(t / 7f, 0f, 1f);
				float roll = (left ? -1f : 1f) * Mth.sin(k * Mth.PI) * 1.2f;
				m.body.zRot = Mth.lerp(w, m.body.zRot, roll);
				m.head.zRot = Mth.lerp(w, m.head.zRot, roll);
				set(m.rightArm, w, -1.3f, -0.6f, roll);
				set(m.leftArm, w, -1.3f, 0.6f, roll);
				set(m.rightLeg, w, -0.5f, 0f, roll);
				set(m.leftLeg, w, -0.5f, 0f, roll);
			}
			case IronManAbilityFx.MK6_MINI_ROCKETS -> {
				// shoulders squared to the targets, both hands low and back out of the pods' way, a recoil shrug
				float shrug = t < 4f ? (4f - t) / 4f * 0.15f : 0f;
				set(m.rightArm, w, 0.3f + shrug, 0f, 0.35f);
				set(m.leftArm, w, 0.3f + shrug, 0f, -0.35f);
				HipBend.pitch(m, w, -0.08f - shrug * 0.5f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.1f);
			}
			case IronManAbilityFx.MK6_TARGETING -> {
				// two fingers to the temple, the head sweeping across the field
				set(m.rightArm, w, -2.45f, -0.6f, 0f);
				set(m.leftArm, w, 0.15f, 0f, -0.12f);
				m.head.yRot = Mth.lerp(w, m.head.yRot, m.head.yRot + Mth.sin(t * 0.45f) * 0.45f);
			}
			case IronManAbilityFx.MK6_TURBO_RAM -> {
				// shoulder first: the left shoulder dropped into the line, the right arm tucked, head down
				set(m.leftArm, w, -0.5f, 0.6f, -0.2f);
				set(m.rightArm, w, 0.4f, 0f, 0.35f);
				HipBend.pitch(m, w, 0.5f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, 0.45f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.2f);
				set(m.rightLeg, w, 0.35f, 0f, 0.05f);
				set(m.leftLeg, w, -0.35f, 0f, -0.05f);
			}
			case IronManAbilityFx.MK6_OVERLOAD_CHARGE -> {
				// the right hand pressed to the reactor, the left arm out and back, head tipped back, trembling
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
