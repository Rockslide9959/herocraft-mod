package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk VII Silver Centurion moveset, third person: the MK7_* move poses (driven by the server pose clock,
 * {@link IronManAbilityPose}, which hands them over here). Heavy and planted next to the lighter suits: hard palm snaps, the chest
 * thrown forward behind the Tri-Beam, a raised forearm behind the shield.
 */
public final class IronManMk7Pose {
	private IronManMk7Pose() {
	}

	/** One Mk VII move pose ({@code t} ticks in, weight {@code w}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK7_REPULSOR, IronManAbilityFx.MK7_REPULSOR_LEFT -> {
				// a hard palm snap on the aim with a heavy kick, the other fist back at the hip
				boolean left = anim == IronManAbilityFx.MK7_REPULSOR_LEFT;
				float kick = t < 4 ? (4 - t) / 4f * 0.55f : 0f;
				set(left ? m.leftArm : m.rightArm, w, aimX - kick, aimY + (left ? 0.05f : -0.05f), 0f);
				set(left ? m.rightArm : m.leftArm, w, 0.35f, 0f, left ? 0.2f : -0.2f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, left ? 0.15f : -0.15f);
			}
			case IronManAbilityFx.MK7_PULSE -> {
				// the right palm drawn back to the shoulder, then pushed out slowly (the bolt is lobbed, not snapped)
				float push = Mth.clamp((t - 3f) / 4f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(push, -1.0f, aimX), Mth.lerp(push, -0.5f, aimY), 0f);
				set(m.leftArm, w, aimX + 0.5f, aimY + 0.5f, 0f);
				HipBend.pitch(m, w, 0.06f);
			}
			case IronManAbilityFx.MK7_TRI_BEAM -> {
				// (held) chest thrown forward, both arms swept back and braced, a slight tremble
				float tremble = Mth.sin(ageInTicks * 2.6f) * 0.025f;
				set(m.rightArm, w, 0.55f + tremble, 0f, 0.45f);
				set(m.leftArm, w, 0.55f - tremble, 0f, -0.45f);
				HipBend.pitch(m, w, -0.18f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.1f);
				set(m.rightLeg, w, -0.3f, 0f, 0.1f);
				set(m.leftLeg, w, 0.3f, 0f, -0.1f);
			}
			case IronManAbilityFx.MK7_REDIRECT -> {
				// both palms together at the chest, then thrust out on the aim
				float out = Mth.clamp((t - 4f) / 3f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(out, -1.2f, aimX), Mth.lerp(out, -0.6f, aimY - 0.12f), 0f);
				set(m.leftArm, w, Mth.lerp(out, -1.2f, aimX), Mth.lerp(out, 0.6f, aimY + 0.12f), 0f);
				HipBend.pitch(m, w, 0.1f * out);
			}
			case IronManAbilityFx.MK7_PRESSOR -> {
				// both palms shoved forward low, a step in
				float push = t < 3f ? t / 3f : 1f;
				set(m.rightArm, w, Mth.lerp(push, -0.6f, -1.35f), -0.18f, 0f);
				set(m.leftArm, w, Mth.lerp(push, -0.6f, -1.35f), 0.18f, 0f);
				HipBend.pitch(m, w, 0.2f * push);
				set(m.rightLeg, w, -0.4f, 0f, 0.06f);
				set(m.leftLeg, w, 0.3f, 0f, -0.06f);
			}
			case IronManAbilityFx.MK7_BARRAGE -> {
				// both arms sweeping across the aim, palms flaring one after the other
				float sweep = Mth.clamp(t / 12f, 0f, 1f);
				set(m.rightArm, w, aimX, Mth.lerp(sweep, aimY - 0.5f, aimY + 0.1f), 0f);
				set(m.leftArm, w, aimX, Mth.lerp(sweep, aimY + 0.1f, aimY + 0.5f), 0f);
			}
			case IronManAbilityFx.MK7_DASH -> {
				// shoulder first, fists back, legs trailing
				set(m.rightArm, w, 0.8f, 0f, 0.3f);
				set(m.leftArm, w, -0.6f, 0.3f, -0.2f);
				HipBend.pitch(m, w, 0.5f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, 0.25f);
				set(m.rightLeg, w, 0.4f, 0f, 0.05f);
				set(m.leftLeg, w, 0.6f, 0f, -0.05f);
			}
			case IronManAbilityFx.MK7_CHAMELEON -> {
				// hands drawn down the chest plate from the collar
				float k = Mth.clamp(t / 9f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(k, -2.0f, -0.35f), -0.5f, 0f);
				set(m.leftArm, w, Mth.lerp(k, -2.0f, -0.35f), 0.5f, 0f);
			}
			case IronManAbilityFx.MK7_MODULE -> {
				// forearms crossed in front, then snapped apart
				float snap = Mth.clamp((t - 4f) / 2f, 0f, 1f);
				set(m.rightArm, w, -1.4f, Mth.lerp(snap, 0.6f, -0.3f), 0f);
				set(m.leftArm, w, -1.4f, Mth.lerp(snap, -0.6f, 0.3f), 0f);
			}
			case IronManAbilityFx.MK7_SHIELD_BLOCK -> {
				// (held) the left forearm up across the face, the right fist cocked back
				set(m.leftArm, w, -1.6f, 0.55f, 0f);
				set(m.rightArm, w, 0.3f, 0f, 0.25f);
				HipBend.pitch(m, w, 0.08f);
				set(m.rightLeg, w, 0.25f, 0f, 0.08f);
				set(m.leftLeg, w, -0.25f, 0f, -0.08f);
			}
			case IronManAbilityFx.MK7_SHIELD_BASH -> {
				// the left forearm driven forward, the body behind it
				float drive = t < 3f ? t / 3f : 1f;
				set(m.leftArm, w, Mth.lerp(drive, -1.6f, -1.45f), Mth.lerp(drive, 0.55f, 0.1f), 0f);
				set(m.rightArm, w, 0.4f, 0f, 0.2f);
				HipBend.pitch(m, w, 0.22f * drive);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.25f * drive);
			}
			case IronManAbilityFx.MK7_THROW -> {
				// the right arm flung forward and up from the shoulder
				float fling = Mth.clamp(t / 3f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(fling, -0.6f, aimX - 0.4f), aimY - 0.1f, 0f);
				set(m.leftArm, w, 0.3f, 0f, -0.2f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(fling, 0.3f, -0.2f));
			}
			case IronManAbilityFx.MK7_OVERLOAD_CHARGE -> {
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
