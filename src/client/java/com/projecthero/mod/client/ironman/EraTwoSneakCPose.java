package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraTwoSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk6FlareBurst;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk7MagneticCrush;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk8AsteroidThrow;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk9LavaGeyser;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** v0.18.11 (user) third person: the body of the Mk VI-IX Sneak+C attacks, on the server pose clock ({@link IronManAbilityPose}). */
final class EraTwoSneakCPose {
	private EraTwoSneakCPose() {
	}

	static float ease(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot, aimY = m.head.yRot;
		switch (anim) {
			case EraTwoSneakC.POSE_FLARES -> {
				// curled up with the forearms crossed, then the back is thrown at the sky and the arms flung out behind
				float in = ease(t / 3.5f), out = ease((t - Mk6FlareBurst.POP_TICK + 1) / 2.5f);
				float kick = t > Mk6FlareBurst.POP_TICK ? Mth.clamp(1f - (t - Mk6FlareBurst.POP_TICK) / 5f, 0f, 1f) : 0f;
				float shake = Mth.sin(ageInTicks * 3.1f) * 0.05f * kick;
				set(m.rightArm, w * in, Mth.lerp(out, -1.35f, 1.05f) + shake, Mth.lerp(out, -0.75f, 0f), Mth.lerp(out, 0f, 0.75f));
				set(m.leftArm, w * in, Mth.lerp(out, -1.35f, 1.05f) - shake, Mth.lerp(out, 0.75f, 0f), Mth.lerp(out, 0f, -0.75f));
				HipBend.pitch(m, w * in, Mth.lerp(out, 0.45f, 0.72f) + kick * 0.1f);
				set(m.rightLeg, w * in, 0.35f, 0f, 0.12f);
				set(m.leftLeg, w * in, -0.45f, 0f, -0.12f);
				m.head.xRot = Mth.lerp(w * in, m.head.xRot, Mth.lerp(out, 0.5f, 0.05f));
			}
			case EraTwoSneakC.POSE_MAGNET -> {
				// the right hand rises open over the crowd and strains, then the fist is ripped down and in
				float up = ease(t / 5f), crush = ease((t - Mk7MagneticCrush.PULL_TICKS + 1) / 2.5f);
				float strain = Mth.sin(ageInTicks * 2.9f) * 0.035f * up * (1f - crush);
				float back = Mth.clamp((t - 6f) / 10f, 0f, 1f) * (1f - crush) * 0.18f;
				set(m.rightArm, w, Mth.lerp(crush, Mth.lerp(up, -0.4f, aimX - 0.55f - back), -0.75f) + strain, Mth.lerp(crush, aimY + 0.05f, -0.55f), Mth.lerp(crush, 0.1f, 0f));
				set(m.leftArm, w, Mth.lerp(crush, 0.35f, 0.7f), 0f, Mth.lerp(crush, -0.45f, -0.25f));
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(crush, 0.28f * up, -0.38f));
				HipBend.pitch(m, w, Mth.lerp(crush, -0.12f * up, 0.3f));
				set(m.rightLeg, w, Mth.lerp(crush, 0.3f, 0.45f), 0f, 0.08f);
				set(m.leftLeg, w, Mth.lerp(crush, -0.25f, -0.5f), 0f, -0.08f);
			}
			case EraTwoSneakC.POSE_ASTEROID -> {
				// both hands drag the weight up from the floor to overhead, a wind-back, then it is hurled with the whole body
				float lift = ease(t / Mk8AsteroidThrow.RISE_TICKS), wind = ease((t - Mk8AsteroidThrow.RISE_TICKS) / 4f);
				float hurl = ease((t - Mk8AsteroidThrow.HURL_TICK + 1.5f) / 3f);
				float weight = Mth.sin(ageInTicks * 1.7f) * 0.03f * lift * (1f - hurl);
				float arm = Mth.lerp(hurl, Mth.lerp(lift, -0.25f, -2.85f) - 0.3f * wind, aimX + 0.25f) + weight;
				set(m.rightArm, w, arm, Mth.lerp(hurl, 0f, aimY - 0.15f), Mth.lerp(hurl, Mth.lerp(lift, 0.35f, 0.12f), 0f));
				set(m.leftArm, w, Mth.lerp(hurl, Mth.lerp(lift, -0.25f, -2.2f), 0.6f), 0f, Mth.lerp(lift, -0.35f, -0.5f));
				HipBend.pitch(m, w, Mth.lerp(hurl, Mth.lerp(lift, 0.5f, -0.12f) - 0.16f * wind, 0.42f));
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(hurl, 0.25f * wind, -0.35f));
				set(m.rightLeg, w, Mth.lerp(hurl, 0.35f * wind, 0.55f), 0f, 0.1f);
				set(m.leftLeg, w, Mth.lerp(hurl, -0.3f * wind, -0.55f), 0f, -0.1f);
				m.head.xRot = Mth.lerp(w * lift * (1f - hurl), m.head.xRot, -0.35f);
			}
			case EraTwoSneakC.POSE_GEYSER -> {
				// a fist into the floor and held there, then an uppercut that pulls the eruption out of the ground
				float down = ease(t / 3f), rise = ease((t - Mk9LavaGeyser.ERUPT_TICK + 2) / 4f);
				float tremble = Mth.sin(ageInTicks * 3.3f) * 0.03f * down * (1f - rise);
				set(m.rightArm, w * down, Mth.lerp(rise, -0.75f + tremble, -2.75f), Mth.lerp(rise, -0.1f, 0f), 0.08f);
				set(m.leftArm, w * down, Mth.lerp(rise, 0.75f, 0.45f), 0f, Mth.lerp(rise, -0.55f, -0.35f));
				HipBend.pitch(m, w * down, Mth.lerp(rise, 0.85f, -0.18f));
				m.body.yRot = Mth.lerp(w * down, m.body.yRot, Mth.lerp(rise, -0.2f, 0.3f));
				set(m.rightLeg, w * down, Mth.lerp(rise, 0.5f, 0.2f), 0f, 0.1f);
				set(m.leftLeg, w * down, Mth.lerp(rise, -0.95f, -0.2f), 0f, -0.1f);
				m.head.xRot = Mth.lerp(w * down, m.head.xRot, Mth.lerp(rise, 0.1f, -0.3f));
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
