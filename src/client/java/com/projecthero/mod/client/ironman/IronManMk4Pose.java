package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk IV Hydro moveset, third person: the MK4_* move poses (driven by the server pose clock,
 * {@link IronManAbilityPose}, which hands them over here). A heavy deep-sea suit: flat-palm air shoves, a two-handed cannon, a
 * forearm missile launch and a stirring whirlpool palm (round 2), a harpoon shot and hand-over-hand reel, a crushing two-fist slam, a torpedo dive and a locked-out tractor palm.
 */
public final class IronManMk4Pose {
	private IronManMk4Pose() {
	}

	/** One Mk IV move pose ({@code t} ticks in, weight {@code w} -- the eased in / out of {@link IronManAbilityPose}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK4_AIR_BLAST, IronManAbilityFx.MK4_AIR_BLAST_LEFT -> {
				// a flat palm shoved out on the aim (the air leaves it), a short push-recoil through the shoulder
				boolean left = anim == IronManAbilityFx.MK4_AIR_BLAST_LEFT;
				float kick = t < 5 ? (5 - t) / 5f * 0.35f : 0f;
				ModelPart lead = left ? m.leftArm : m.rightArm;
				ModelPart off = left ? m.rightArm : m.leftArm;
				float s = left ? 1f : -1f;
				set(lead, w, aimX - kick, aimY - s * 0.04f, 0f);
				set(off, w, 0.3f, 0f, s * 0.2f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, s * 0.15f);
			}
			case IronManAbilityFx.MK4_CANNON_CHARGE -> {
				// both palms cupped together at the right hip, drawing the air in, crouched, a tremble that grows
				float k = Mth.clamp(t / 4f, 0f, 1f);
				float tremble = Mth.sin(ageInTicks * 2.4f) * 0.025f * Mth.clamp(t / 20f, 0.2f, 1f);
				set(m.rightArm, w * k, -0.55f + tremble, -0.35f, 0.15f);
				set(m.leftArm, w * k, -0.75f - tremble, 0.55f, 0f);
				m.body.yRot = Mth.lerp(w * k, m.body.yRot, 0.35f);
				HipBend.pitch(m, w * k, 0.15f);
				set(m.rightLeg, w * k, 0.3f, 0f, 0.1f);
				set(m.leftLeg, w * k, -0.35f, 0f, -0.1f);
			}
			case IronManAbilityFx.MK4_CANNON_BLAST -> {
				// both palms driven out together on the aim, a heavy recoil back onto the rear foot
				float kick = t < 6 ? (6 - t) / 6f : 0f;
				set(m.rightArm, w, aimX - kick * 0.4f, aimY - 0.12f, 0f);
				set(m.leftArm, w, aimX - kick * 0.4f, aimY + 0.12f, 0f);
				HipBend.pitch(m, w, -0.15f * kick);
				set(m.rightLeg, w, 0.4f, 0f, 0.08f);
				set(m.leftLeg, w, -0.3f, 0f, -0.08f);
			}
			case IronManAbilityFx.MK4_MISSILE -> {
				// round 2: the forearm launcher raised level on the aim, the left hand bracing the elbow, a hard kick back as it fires
				float kick = t < 5 ? (5 - t) / 5f * 0.45f : 0f;
				set(m.rightArm, w, aimX - kick, aimY - 0.08f, 0f);
				set(m.leftArm, w, aimX + 0.55f, aimY + 0.65f, 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.25f + kick * 0.2f);
				HipBend.pitch(m, w, -0.08f * kick);
			}
			case IronManAbilityFx.MK4_WHIRLPOOL -> {
				// round 2: the right palm turned down and swept round in a circle (stirring the water), the left arm following it
				float a = Mth.clamp(t / 14f, 0f, 1f) * Mth.TWO_PI;
				set(m.rightArm, w, aimX + 0.25f + Mth.sin(a) * 0.25f, aimY - 0.1f + Mth.cos(a) * 0.35f, -0.25f);
				set(m.leftArm, w, -0.9f + Mth.cos(a) * 0.2f, 0.5f + Mth.sin(a) * 0.25f, 0.2f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.sin(a) * 0.25f);
			}
			case IronManAbilityFx.MK4_HARPOON -> {
				// the right forearm snapped level on the aim, the left hand under it, a kick
				float kick = t < 4 ? (4 - t) / 4f * 0.3f : 0f;
				set(m.rightArm, w, aimX - kick, aimY - 0.05f, 0f);
				set(m.leftArm, w, aimX + 0.25f, aimY + 0.45f, 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.2f);
			}
			case IronManAbilityFx.MK4_HARPOON_REEL -> {
				// hand over hand: the fists alternate hauling the cable back
				float ph = ageInTicks * 0.6f;
				set(m.rightArm, w, aimX + 0.5f + Mth.sin(ph) * 0.45f, aimY - 0.1f, 0f);
				set(m.leftArm, w, aimX + 0.5f - Mth.sin(ph) * 0.45f, aimY + 0.1f, 0f);
				HipBend.pitch(m, w, -0.12f);
				set(m.rightLeg, w, -0.35f, 0f, 0.08f);
				set(m.leftLeg, w, 0.3f, 0f, -0.08f);
			}
			case IronManAbilityFx.MK4_CRUSH_CHARGE -> {
				// fists drawn up to the chest, elbows out, knees bending, trembling with the pressure
				float k = Mth.clamp(t / 6f, 0f, 1f);
				float tremble = Mth.sin(ageInTicks * 3f) * 0.03f * k;
				set(m.rightArm, w * k, -1.5f + tremble, -0.4f, 0.6f);
				set(m.leftArm, w * k, -1.5f - tremble, 0.4f, -0.6f);
				HipBend.pitch(m, w * k, -0.1f);
				m.head.xRot = Mth.lerp(w * k, m.head.xRot, -0.25f);
				set(m.rightLeg, w * k, -0.25f, 0f, 0.15f);
				set(m.leftLeg, w * k, -0.25f, 0f, -0.15f);
			}
			case IronManAbilityFx.MK4_CRUSH_SLAM, IronManAbilityFx.MK4_DIVE_SLAM -> {
				// both fists hammered into the ground in a deep crouch (one knee down for the dive's landing)
				float settle = Mth.clamp((t - 10f) / 6f, 0f, 1f);
				float k = w * (1f - settle * 0.6f);
				set(m.rightArm, k, -0.45f, 0f, 0.15f);
				set(m.leftArm, k, -0.45f, 0f, -0.15f);
				HipBend.pitch(m, k, 0.75f);
				m.head.xRot = Mth.lerp(k, m.head.xRot, -0.15f);
				boolean knee = anim == IronManAbilityFx.MK4_DIVE_SLAM;
				set(m.rightLeg, k, knee ? -1.25f : -0.9f, 0f, 0.15f);
				set(m.leftLeg, k, knee ? 0.6f : -0.9f, 0f, -0.15f);
			}
			case IronManAbilityFx.MK4_HYDRO_JETS -> {
				// arms swept back and down, palms jetting, leaning into the burst
				set(m.rightArm, w, 0.6f, 0f, 0.35f);
				set(m.leftArm, w, 0.6f, 0f, -0.35f);
				HipBend.pitch(m, w, 0.4f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.3f);
				set(m.rightLeg, w, 0.35f, 0f, 0.04f);
				set(m.leftLeg, w, 0.45f, 0f, -0.04f);
			}
			case IronManAbilityFx.MK4_DEPTH_DIVE -> {
				// a torpedo: both arms locked forward together over the head along the aim, legs together and straight
				set(m.rightArm, w, aimX - 0.1f, aimY - 0.05f, 0.1f);
				set(m.leftArm, w, aimX - 0.1f, aimY + 0.05f, -0.1f);
				set(m.rightLeg, w, 0.05f, 0f, 0.02f);
				set(m.leftLeg, w, 0.05f, 0f, -0.02f);
			}
			case IronManAbilityFx.MK4_INK -> {
				// the left forearm across the face, the right palm venting the ink low and out to the side
				float k = Mth.clamp(t / 3f, 0f, 1f);
				set(m.leftArm, w * k, -1.6f, 0.9f, 0f);
				set(m.rightArm, w * k, -0.4f, 0f, 0.9f);
				HipBend.pitch(m, w * k, 0.25f);
				set(m.rightLeg, w * k, -0.3f, 0f, 0.15f);
				set(m.leftLeg, w * k, 0.25f, 0f, -0.15f);
			}
			case IronManAbilityFx.MK4_TRACTOR -> {
				// held: the right palm locked out on the target, the left hand clamped round the right wrist, a fine hum
				float hum = Mth.sin(ageInTicks * 2.2f) * 0.015f;
				set(m.rightArm, w, aimX + hum, aimY - 0.06f, 0f);
				set(m.leftArm, w, aimX + 0.35f, aimY + 0.5f, 0f);
				set(m.rightLeg, w, -0.25f, 0f, 0.06f);
				set(m.leftLeg, w, 0.25f, 0f, -0.06f);
			}
			case IronManAbilityFx.MK4_SONAR -> {
				// two fingers to the side of the dome, the left palm out flat, the head turning through a sweep
				set(m.rightArm, w, -2.3f, -0.6f, 0.2f);
				set(m.leftArm, w, -1.4f, 0.3f, -0.3f);
				m.head.yRot = Mth.lerp(w, m.head.yRot, m.head.yRot + Mth.sin(t * 0.35f) * 0.35f);
			}
			case IronManAbilityFx.MK4_OVERLOAD_CHARGE -> {
				float tremble = Mth.sin(ageInTicks * 2.7f) * 0.03f * Mth.clamp(t / 16f, 0.2f, 1f);
				set(m.rightArm, w, -1.15f + tremble, -0.75f, 0f);
				set(m.leftArm, w, 0.35f - tremble, 0f, -0.75f);
				HipBend.pitch(m, w, -0.12f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.3f);
			}
			case IronManAbilityFx.MK4_DOME_OFF -> {
				// v0.17.7 (user: the dome falls off forwards): both hands up at the sides of the dome, pushing it forward off the front
				// of the head until it lets go (DOME_RELEASE_TICK), then the arms come down after it. The head is left alone: the
				// falling dome starts from the head's own pose (GlassDomeEntity.fallFrom)
				float push = smooth(t / com.projecthero.mod.ironman.ability.era1.EraOneEject.DOME_RELEASE_TICK);
				float after = smooth((t - com.projecthero.mod.ironman.ability.era1.EraOneEject.DOME_RELEASE_TICK) / 8f);
				float x = -2.75f + 0.95f * push + 0.4f * after;
				set(m.rightArm, w, x, -0.1f, 0.5f - 0.35f * push);
				set(m.leftArm, w, x, 0.1f, -0.5f + 0.35f * push);
			}
			case IronManAbilityFx.MK4_DOME_ON -> {
				// v0.17.7 (user: "it gets put back on when going back inside"): the hands reach forward and down to the dome rising off
				// the ground, follow it up and press it down onto the head (head left alone: the dome flies to the head's own pose)
				float k = t / com.projecthero.mod.ironman.ability.era1.EraOneEject.DOME_ON_TICKS;
				float up = smooth(k / 0.85f);
				float x = -1.1f - 1.65f * up;
				set(m.rightArm, w, x, -0.1f, 0.15f + 0.35f * up);
				set(m.leftArm, w, x, 0.1f, -0.15f - 0.35f * up);
			}
			default -> {
			}
		}
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}
}
