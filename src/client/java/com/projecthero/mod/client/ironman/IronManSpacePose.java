package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk VIII Space moveset, third person: the MK8S_* move poses (driven by the server pose clock, {@link IronManAbilityPose},
 * which hands them over here). Light and streamlined next to the Centurion: straight-arm palm shots, a braced sniper's grip behind the
 * Solar Lance, a curled-in charge that bursts open for the Supernova.
 */
public final class IronManSpacePose {
	private IronManSpacePose() {
	}

	/** One Mk VIII move pose ({@code t} ticks in, weight {@code w}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK8S_REPULSOR, IronManAbilityFx.MK8S_REPULSOR_LEFT -> {
				boolean left = anim == IronManAbilityFx.MK8S_REPULSOR_LEFT;
				float kick = t < 3 ? (3 - t) / 3f * 0.4f : 0f;
				set(left ? m.leftArm : m.rightArm, w, aimX - kick, aimY + (left ? 0.04f : -0.04f), 0f);
				set(left ? m.rightArm : m.leftArm, w, 0.2f, 0f, left ? 0.15f : -0.15f);
			}
			case IronManAbilityFx.MK8S_LANCE, IronManAbilityFx.MK8S_LANCE_LEFT -> {
				// (held) one arm locked out on the aim, the other hand on its wrist
				boolean left = anim == IronManAbilityFx.MK8S_LANCE_LEFT;
				float tremble = Mth.sin(ageInTicks * 3.1f) * 0.012f;
				set(left ? m.leftArm : m.rightArm, w, aimX + tremble, aimY + (left ? 0.05f : -0.05f), 0f);
				set(left ? m.rightArm : m.leftArm, w, aimX + 0.25f, aimY + (left ? -0.55f : 0.55f), 0f);
				HipBend.pitch(m, w, 0.05f);
			}
			case IronManAbilityFx.MK8S_UNIBEAM -> {
				// (held) chest thrust out, arms spread back, a slight shudder
				float tremble = Mth.sin(ageInTicks * 2.4f) * 0.02f;
				set(m.rightArm, w, 0.45f + tremble, 0f, 0.6f);
				set(m.leftArm, w, 0.45f - tremble, 0f, -0.6f);
				HipBend.pitch(m, w, -0.15f);
				set(m.rightLeg, w, -0.2f, 0f, 0.08f);
				set(m.leftLeg, w, 0.2f, 0f, -0.08f);
			}
			case IronManAbilityFx.MK8S_FLARE -> {
				// crouched in, then flung wide as the light bursts
				float open = Mth.clamp((t - 3f) / 3f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(open, -1.3f, -0.4f), Mth.lerp(open, -0.6f, 0f), Mth.lerp(open, 0f, 1.6f));
				set(m.leftArm, w, Mth.lerp(open, -1.3f, -0.4f), Mth.lerp(open, 0.6f, 0f), Mth.lerp(open, 0f, -1.6f));
				HipBend.pitch(m, w, Mth.lerp(open, 0.3f, -0.15f));
			}
			case IronManAbilityFx.MK8S_DASH -> {
				// streamlined: arms swept back along the body, legs together
				set(m.rightArm, w, 0.6f, 0f, 0.2f);
				set(m.leftArm, w, 0.6f, 0f, -0.2f);
				HipBend.pitch(m, w, 0.4f);
				set(m.rightLeg, w, 0.3f, 0f, 0.02f);
				set(m.leftLeg, w, 0.3f, 0f, -0.02f);
			}
			case IronManAbilityFx.MK8S_DIVE -> {
				// (held) fists driven down, legs together, head tucked
				set(m.rightArm, w, -0.25f, 0f, 0.1f);
				set(m.leftArm, w, -0.25f, 0f, -0.1f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.5f);
				set(m.rightLeg, w, 0.1f, 0f, 0.02f);
				set(m.leftLeg, w, 0.1f, 0f, -0.02f);
			}
			case IronManAbilityFx.MK8S_DIVE_LAND -> {
				// a three-point superhero landing: right fist to the ground, left arm out
				set(m.rightArm, w, -0.35f, 0f, 0.15f);
				set(m.leftArm, w, -0.6f, 0f, -0.9f);
				HipBend.pitch(m, w, 0.55f);
				set(m.rightLeg, w, -1.2f, 0f, 0.15f);
				set(m.leftLeg, w, 0.2f, 0f, -0.15f);
			}
			case IronManAbilityFx.MK8S_WEAPON -> {
				// the forearm launcher snapped up on the aim, a little recoil
				float kick = t < 4 ? (4 - t) / 4f * 0.3f : 0f;
				set(m.rightArm, w, aimX + 0.15f - kick, aimY - 0.1f, 0f);
				set(m.leftArm, w, 0.25f, 0f, -0.2f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.12f);
			}
			case IronManAbilityFx.MK8S_SKY -> {
				// one arm raised straight to the sky
				float up = Mth.clamp(t / 4f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(up, -1.0f, -3.0f), -0.1f, 0.05f);
				set(m.leftArm, w, 0.2f, 0f, -0.2f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.5f);
			}
			case IronManAbilityFx.MK8S_CANNON_CHARGE -> {
				// (held) both palms cupped at the right hip, trembling harder as it charges
				float tremble = Mth.sin(ageInTicks * 3.4f) * 0.03f;
				set(m.rightArm, w, -0.55f + tremble, -0.3f, 0.1f);
				set(m.leftArm, w, -0.75f - tremble, 0.6f, 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.35f);
				HipBend.pitch(m, w, 0.12f);
			}
			case IronManAbilityFx.MK8S_CANNON_FIRE -> {
				// both palms thrust out on the aim
				float out = Mth.clamp(t / 2f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(out, -0.6f, aimX), Mth.lerp(out, -0.3f, aimY - 0.08f), 0f);
				set(m.leftArm, w, Mth.lerp(out, -0.75f, aimX), Mth.lerp(out, 0.6f, aimY + 0.08f), 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(out, -0.35f, 0f));
			}
			case IronManAbilityFx.MK8S_COOLANT -> {
				// (held) the right forearm levelled on the aim, the left hand bracing the elbow
				set(m.rightArm, w, aimX, aimY - 0.05f, 0f);
				set(m.leftArm, w, aimX + 0.5f, aimY + 0.6f, 0f);
			}
			case IronManAbilityFx.MK8S_THROW -> {
				// an underarm toss
				float k = Mth.clamp(t / 5f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(k, 0.7f, -1.4f), -0.15f, 0.1f);
				set(m.leftArm, w, 0.2f, 0f, -0.2f);
			}
			case IronManAbilityFx.MK8S_FLARES -> {
				// shoulders rolled back, arms out low (the pods pop behind)
				set(m.rightArm, w, 0.35f, 0f, 0.7f);
				set(m.leftArm, w, 0.35f, 0f, -0.7f);
				HipBend.pitch(m, w, -0.1f);
			}
			case IronManAbilityFx.MK8S_NOVA_CHARGE -> {
				// (held) curled in, fists pressed to the chest, knees drawn up
				float k = Mth.clamp(t / 10f, 0f, 1f);
				float tremble = Mth.sin(ageInTicks * 3.0f) * 0.03f * k;
				set(m.rightArm, w, -1.2f + tremble, -0.7f, 0f);
				set(m.leftArm, w, -1.2f - tremble, 0.7f, 0f);
				HipBend.pitch(m, w, 0.35f * k);
				set(m.rightLeg, w, -0.6f * k, 0f, 0.05f);
				set(m.leftLeg, w, -0.6f * k, 0f, -0.05f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.3f * k);
			}
			case IronManAbilityFx.MK8S_NOVA_READY -> {
				// (held) charged: spread wide and trembling, head back
				float tremble = Mth.sin(ageInTicks * 3.6f) * 0.05f;
				set(m.rightArm, w, -0.3f + tremble, 0f, 1.3f);
				set(m.leftArm, w, -0.3f - tremble, 0f, -1.3f);
				HipBend.pitch(m, w, -0.2f);
				set(m.rightLeg, w, 0.1f, 0f, 0.25f);
				set(m.leftLeg, w, 0.1f, 0f, -0.25f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.45f);
			}
			case IronManAbilityFx.MK8S_NOVA_BLAST -> {
				// everything thrown open
				float k = Mth.clamp(t / 3f, 0f, 1f);
				set(m.rightArm, w, -0.4f, 0f, Mth.lerp(k, 1.3f, 2.2f));
				set(m.leftArm, w, -0.4f, 0f, Mth.lerp(k, -1.3f, -2.2f));
				HipBend.pitch(m, w, -0.25f);
				set(m.rightLeg, w, 0f, 0f, 0.35f);
				set(m.leftLeg, w, 0f, 0f, -0.35f);
			}
			case IronManAbilityFx.MK8S_ZERO_G -> {
				// both palms pushed up and out
				float up = Mth.clamp(t / 4f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(up, -0.8f, -2.4f), -0.2f, Mth.lerp(up, 0f, 0.5f));
				set(m.leftArm, w, Mth.lerp(up, -0.8f, -2.4f), 0.2f, Mth.lerp(up, 0f, -0.5f));
			}
			case IronManAbilityFx.MK8S_OVERLOAD_CHARGE -> {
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
