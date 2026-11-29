package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 (user) Mk II Golden Avenger moveset, third person: the MK2_* move poses (driven by the server pose clock,
 * {@link IronManAbilityPose}, which hands them over here) and the crouched skating stride while the Jet Skates are out and the
 * wearer is moving on the ground with no move playing.
 */
public final class IronManMk2Pose {
	private IronManMk2Pose() {
	}

	/**
	 * Skating: hips forward over bent knees, the arms swinging wide and low against the legs' long side-pushes. Only on the
	 * ground, only while moving, only when no ability pose plays (they win). Eased by the walk speed so it settles at a stop.
	 */
	public static void skating(Player player, HumanoidModel<?> m, float ageInTicks) {
		if (!EraOneMk2Moves.SUIT.equals(IronManArmor.wornSuitId(player)) || !EraOneMk2Moves.skatesOn(player) || !player.onGround()
				|| player.isPassenger() || player.isSwimming()) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float speed = player.walkAnimation.speed(partial);
		float w = Mth.clamp(speed * 2.2f, 0f, 1f);
		if (w <= 0.01f) {
			return;
		}
		// one long glide per stride: the phase runs slower than the walk cycle
		float ph = player.walkAnimation.position(partial) * 0.35f;
		float push = Mth.sin(ph);
		HipBend.pitch(m, w, 0.38f);
		m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.3f);
		// legs: bent, each pushing out to its side in turn (no walking scissor)
		set(m.rightLeg, w, -0.35f + Math.max(0f, push) * 0.25f, 0f, 0.08f + Math.max(0f, push) * 0.32f);
		set(m.leftLeg, w, -0.35f + Math.max(0f, -push) * 0.25f, 0f, -0.08f - Math.max(0f, -push) * 0.32f);
		// arms: swung low and across against the pushing leg
		set(m.rightArm, w, 0.25f - push * 0.75f, 0f, 0.25f + Math.max(0f, push) * 0.2f);
		set(m.leftArm, w, 0.25f + push * 0.75f, 0f, -0.25f - Math.max(0f, -push) * 0.2f);
	}

	/** One Mk II move pose ({@code t} ticks in, weight {@code w} -- the eased in / out of {@link IronManAbilityPose}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK2_CHARGING -> {
				// right palm locked out on the aim, the left hand clamped round the wrist, crouched in, a tremble building
				float k = Mth.clamp(t / 4f, 0f, 1f);
				float tremble = Mth.sin(ageInTicks * 2.2f) * 0.025f * Mth.clamp(t / 20f, 0.3f, 1f);
				set(m.rightArm, w, aimX + tremble, aimY - 0.05f, 0f);
				set(m.leftArm, w, aimX + 0.2f - tremble, aimY + 0.6f, 0f);
				HipBend.pitch(m, w, 0.12f * k);
				set(m.rightLeg, w * k, 0.25f, 0f, 0.08f);
				set(m.leftLeg, w * k, -0.3f, 0f, -0.08f);
			}
			case IronManAbilityFx.MK2_CHARGED_BLAST -> {
				// both palms punched out together on the aim, then the blast throws the shoulders back
				float kick = t < 6 ? (6 - t) / 6f : 0f;
				float k = kick * kick;
				set(m.rightArm, w, aimX - 0.8f * k, aimY - 0.1f, 0f);
				set(m.leftArm, w, aimX - 0.8f * k, aimY + 0.1f, 0f);
				HipBend.pitch(m, w, -0.3f * k);
				m.head.xRot = Mth.lerp(w * k, m.head.xRot, m.head.xRot - 0.2f);
				set(m.rightLeg, w * k, -0.35f, 0f, 0.06f);
			}
			case IronManAbilityFx.MK2_SKATE_CHARGE -> {
				// low and tucked, the right shoulder leading, arms swept back like a speed skater
				HipBend.pitch(m, w, 0.55f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.45f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.3f);
				set(m.rightArm, w, 0.9f, 0f, 0.25f);
				set(m.leftArm, w, 0.95f, 0f, -0.25f);
				set(m.rightLeg, w, -0.55f, 0f, 0.12f);
				set(m.leftLeg, w, 0.25f, 0f, -0.12f);
			}
			case IronManAbilityFx.MK2_BOOT_JETS -> {
				if (t < 3f) {
					// the crouch
					HipBend.pitch(m, w, 0.4f);
					set(m.rightArm, w, -0.4f, 0f, 0.3f);
					set(m.leftArm, w, -0.4f, 0f, -0.3f);
					set(m.rightLeg, w, -0.7f, 0f, 0.1f);
					set(m.leftLeg, w, -0.7f, 0f, -0.1f);
				} else {
					// launched: arms flung down and back, body straight, legs together
					float k = Mth.clamp((t - 3f) / 3f, 0f, 1f);
					set(m.rightArm, w, Mth.lerp(k, -0.4f, 0.45f), 0f, Mth.lerp(k, 0.3f, 0.35f));
					set(m.leftArm, w, Mth.lerp(k, -0.4f, 0.45f), 0f, Mth.lerp(k, -0.3f, -0.35f));
					HipBend.pitch(m, w, Mth.lerp(k, 0.4f, -0.08f));
					set(m.rightLeg, w, Mth.lerp(k, -0.7f, 0.05f), 0f, 0.02f);
					set(m.leftLeg, w, Mth.lerp(k, -0.7f, 0.05f), 0f, -0.02f);
				}
			}
			case IronManAbilityFx.MK2_GLIDE -> {
				// arms out wide and a little back, legs together, leaning into the drift
				float sway = Mth.sin(ageInTicks * 0.25f) * 0.05f;
				set(m.rightArm, w, 0.25f, 0f, 1.25f + sway);
				set(m.leftArm, w, 0.25f, 0f, -1.25f + sway);
				HipBend.pitch(m, w, 0.18f);
				set(m.rightLeg, w, 0.15f, 0f, 0.03f);
				set(m.leftLeg, w, 0.15f, 0f, -0.03f);
			}
			case IronManAbilityFx.MK2_SEARCHLIGHT -> {
				// the right hand flicks at the reactor, then the chest thrust out, shoulders back
				float k = Mth.clamp((t - 3f) / 3f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(k, -1.2f, 0.3f), Mth.lerp(k, -0.7f, 0f), Mth.lerp(k, 0f, 0.35f));
				set(m.leftArm, w, 0.3f, 0f, -0.35f * k);
				HipBend.pitch(m, w, -0.15f * k);
				m.head.xRot = Mth.lerp(w * k, m.head.xRot, m.head.xRot - 0.1f);
			}
			case IronManAbilityFx.MK2_IMAGE_REPRODUCER -> {
				if (t < 5f) {
					// both hands at the reactor, gathering the light
					set(m.rightArm, w, -1.2f, -0.7f, 0f);
					set(m.leftArm, w, -1.2f, 0.7f, 0f);
					HipBend.pitch(m, w, 0.1f);
				} else {
					// swept out to the sides, palms open, the holograms stepping out of the light
					float k = Mth.clamp((t - 5f) / 3f, 0f, 1f);
					float e = 1f - (1f - k) * (1f - k);
					set(m.rightArm, w, Mth.lerp(e, -1.2f, -0.2f), Mth.lerp(e, -0.7f, 0f), Mth.lerp(e, 0f, 1.35f));
					set(m.leftArm, w, Mth.lerp(e, -1.2f, -0.2f), Mth.lerp(e, 0.7f, 0f), Mth.lerp(e, 0f, -1.35f));
					HipBend.pitch(m, w, Mth.lerp(e, 0.1f, -0.12f));
				}
			}
			case IronManAbilityFx.MK2_REVERSE_MAGNET -> {
				if (t < 3f) {
					// forearms crossed in front, hunched in
					set(m.rightArm, w, -1.5f, 0.55f, 0f);
					set(m.leftArm, w, -1.5f, -0.55f, 0f);
					HipBend.pitch(m, w, 0.25f);
				} else {
					// flung out wide, palms pushing out, chest open
					float k = Mth.clamp((t - 3f) / 2f, 0f, 1f);
					float e = 1f - (1f - k) * (1f - k);
					set(m.rightArm, w, Mth.lerp(e, -1.5f, -1.3f), Mth.lerp(e, 0.55f, -0.9f), Mth.lerp(e, 0f, 0.3f));
					set(m.leftArm, w, Mth.lerp(e, -1.5f, -1.3f), Mth.lerp(e, -0.55f, 0.9f), Mth.lerp(e, 0f, -0.3f));
					HipBend.pitch(m, w, Mth.lerp(e, 0.25f, -0.15f));
					set(m.rightLeg, w * e, -0.2f, 0f, 0.2f);
					set(m.leftLeg, w * e, -0.2f, 0f, -0.2f);
				}
			}
			case IronManAbilityFx.MK2_POUND_DIVE -> {
				// diving straight down: fists locked overhead (now under), legs together, head tucked
				set(m.rightArm, w, -2.95f, -0.22f, -0.1f);
				set(m.leftArm, w, -2.95f, 0.22f, 0.1f);
				HipBend.pitch(m, w, 0.15f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.5f);
				set(m.rightLeg, w, 0.05f, 0f, 0.02f);
				set(m.leftLeg, w, 0.05f, 0f, -0.02f);
			}
			case IronManAbilityFx.MK2_POUND_SLAM -> {
				// the landing: one knee down, the right fist driven into the ground, the left arm out; a small bounce
				float bounce = t < 6f ? Mth.sin(t / 6f * Mth.PI) * 0.1f : 0f;
				set(m.rightArm, w, -0.35f - bounce, 0.1f, 0.05f);
				set(m.leftArm, w, -0.2f, 0f, -1.1f);
				HipBend.pitch(m, w, 0.55f - bounce);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.1f);
				set(m.rightLeg, w, -1.35f, 0f, 0.15f);
				set(m.leftLeg, w, 0.45f, 0f, -0.1f);
			}
			case IronManAbilityFx.MK2_OVERLOAD_CHARGE -> {
				// the right hand pressed to the reactor, the left arm out and back, head tipped back, trembling
				float tremble = Mth.sin(ageInTicks * 2.7f) * 0.03f * Mth.clamp(t / 16f, 0.2f, 1f);
				set(m.rightArm, w, -1.15f + tremble, -0.75f, 0f);
				set(m.leftArm, w, 0.35f - tremble, 0f, -0.75f);
				HipBend.pitch(m, w, -0.12f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.3f);
			}
			case IronManAbilityFx.MK2_SKATES_TOGGLE -> {
				// a heel click: the right knee up, then the left, a hand dropping to the boot
				float k = t / 10f;
				float right = Mth.sin(Mth.clamp(k * 2f, 0f, 1f) * Mth.PI);
				float left = Mth.sin(Mth.clamp(k * 2f - 1f, 0f, 1f) * Mth.PI);
				set(m.rightLeg, w, -0.9f * right, 0f, 0.05f);
				set(m.leftLeg, w, -0.9f * left, 0f, -0.05f);
				set(m.rightArm, w, -0.5f * right, 0f, 0.15f);
				HipBend.pitch(m, w, 0.25f * Math.max(right, left));
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.4f);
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
