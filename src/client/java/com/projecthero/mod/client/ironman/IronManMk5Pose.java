package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk V Stealth moveset, third person: the MK5_* move poses (driven by the server pose clock, {@link IronManAbilityPose},
 * which hands them over here). Low, compact and quiet next to the other suits: a soft palm push, a crouched chop, a levelled wrist,
 * a hunched dash, two fingers to the temple.
 */
public final class IronManMk5Pose {
	private IronManMk5Pose() {
	}

	/** One Mk V move pose ({@code t} ticks in, weight {@code w} -- the eased in / out of {@link IronManAbilityPose}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK5_AIR_REPULSOR, IronManAbilityFx.MK5_AIR_REPULSOR_LEFT -> {
				// a soft open-palm push on the aim (little recoil), the other hand low at the hip, a slight crouch
				boolean left = anim == IronManAbilityFx.MK5_AIR_REPULSOR_LEFT;
				float push = t < 3f ? t / 3f : 1f;
				ModelPart fire = left ? m.leftArm : m.rightArm;
				ModelPart rest = left ? m.rightArm : m.leftArm;
				set(fire, w, aimX + 0.15f * (1f - push), aimY + (left ? 0.06f : -0.06f), 0f);
				set(rest, w, 0.3f, 0f, left ? 0.12f : -0.12f);
				HipBend.pitch(m, w, 0.08f);
			}
			case IronManAbilityFx.MK5_BLAST, IronManAbilityFx.MK5_BLAST_LEFT -> {
				boolean left = anim == IronManAbilityFx.MK5_BLAST_LEFT;
				float kick = t < 4 ? (4 - t) / 4f * 0.45f : 0f;
				set(left ? m.leftArm : m.rightArm, w, aimX - kick, aimY + (left ? 0.06f : -0.06f), 0f);
				set(left ? m.rightArm : m.leftArm, w, 0.25f, 0f, left ? 0.15f : -0.15f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, left ? 0.12f : -0.12f);
			}
			case IronManAbilityFx.MK5_TAKEDOWN -> {
				// crouched in close: the left hand reaching for the neck, the right raised then chopping down
				float chop = Mth.clamp((t - 3f) / 2f, 0f, 1f);
				set(m.leftArm, w, aimX + 0.2f, aimY + 0.2f, 0f);
				set(m.rightArm, w, Mth.lerp(chop, -2.6f, -1.0f), Mth.lerp(chop, -0.3f, 0.2f), Mth.lerp(chop, 0.2f, -0.2f));
				HipBend.pitch(m, w, 0.3f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(chop, 0.25f, -0.25f));
				set(m.rightLeg, w, -0.45f, 0f, 0.08f);
				set(m.leftLeg, w, 0.3f, 0f, -0.08f);
			}
			case IronManAbilityFx.MK5_DARTS -> {
				// the right forearm levelled on the aim, three small wrist flicks; the left hand bracing the right wrist
				float flick = 0f;
				for (int i = 0; i < 3; i++) {
					float k = t - (2f + i * 2f);
					if (k >= 0f && k < 2f) {
						flick = (1f - k / 2f) * 0.18f;
					}
				}
				set(m.rightArm, w, aimX - flick, aimY - 0.05f, 0f);
				set(m.leftArm, w, aimX + 0.35f, aimY - 0.45f, 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.2f);
			}
			case IronManAbilityFx.MK5_DECOY -> {
				// the right hand swept out to the side, palm open, projecting the hologram ahead
				float sweep = Mth.clamp(t / 6f, 0f, 1f);
				set(m.rightArm, w, aimX + 0.3f, Mth.lerp(sweep, aimY, aimY - 0.9f), 0f);
				set(m.leftArm, w, 0.2f, 0f, -0.15f);
			}
			case IronManAbilityFx.MK5_PHANTOM -> {
				// (held, mostly unseen) low and coiled: a slash every blink
				float beat = (ageInTicks % 7f) / 7f;
				float slash = beat < 0.3f ? 1f - beat / 0.3f : 0f;
				set(m.rightArm, w, Mth.lerp(slash, -0.6f, -1.6f), Mth.lerp(slash, 0.3f, -0.6f), 0.1f);
				set(m.leftArm, w, 0.5f, 0f, -0.35f);
				HipBend.pitch(m, w, 0.35f);
				set(m.rightLeg, w, -0.5f, 0f, 0.1f);
				set(m.leftLeg, w, 0.35f, 0f, -0.1f);
			}
			case IronManAbilityFx.MK5_DASH -> {
				// hunched low, arms swept back, legs trailing
				set(m.rightArm, w, 0.9f, 0f, 0.25f);
				set(m.leftArm, w, 0.9f, 0f, -0.25f);
				HipBend.pitch(m, w, 0.45f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.35f);
				set(m.rightLeg, w, 0.35f, 0f, 0.04f);
				set(m.leftLeg, w, 0.55f, 0f, -0.04f);
			}
			case IronManAbilityFx.MK5_CAMO -> {
				// both hands drawn down the chest from the collar (the light bending over the suit)
				float k = Mth.clamp(t / 8f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(k, -2.2f, -0.4f), -0.55f, 0f);
				set(m.leftArm, w, Mth.lerp(k, -2.2f, -0.4f), 0.55f, 0f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.25f);
			}
			case IronManAbilityFx.MK5_SCAN -> {
				// two fingers to the temple, the head turning slowly across the room
				set(m.rightArm, w, -2.5f, -0.65f, 0f);
				set(m.leftArm, w, 0.1f, 0f, -0.1f);
				m.head.yRot = Mth.lerp(w, m.head.yRot, m.head.yRot + Mth.sin(t * 0.4f) * 0.35f);
			}
			case IronManAbilityFx.MK5_JAMMER -> {
				// the left palm turned up and out at the waist, the right fist at the hip, a fine tremble
				float tremble = Mth.sin(ageInTicks * 2.8f) * 0.03f;
				set(m.leftArm, w, -1.1f + tremble, 0.35f, -0.25f);
				set(m.rightArm, w, 0.2f, 0f, 0.2f);
				HipBend.pitch(m, w, 0.05f);
			}
			case IronManAbilityFx.MK5_SMOKE -> {
				// a pellet flicked down at the feet
				float flick = Mth.clamp((t - 2f) / 2f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(flick, -1.2f, -0.2f), -0.1f, 0.1f);
				set(m.leftArm, w, 0.3f, 0f, -0.2f);
				HipBend.pitch(m, w, 0.25f * flick);
			}
			case IronManAbilityFx.MK5_OVERLOAD_CHARGE -> {
				// the right hand pressed to the chest reactor, the left arm out and back, head tipped back, trembling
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
