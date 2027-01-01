package com.projecthero.mod.client.ironman.nanite;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.ability.era1.BleedingEdgeArsenal;
import com.projecthero.mod.ironman.ability.era1.ExtremisPlateArsenal;
import com.projecthero.mod.ironman.ability.era1.ModelPrimeArsenal;
import com.projecthero.mod.ironman.ability.era1.EndoSymArsenal;
import com.projecthero.mod.ironman.nanite.NaniteForm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 Era IV: how the wearer holds what has formed on his arms. It hangs on the weapon itself ({@link NaniteForm}, synced), so the arms
 * are up for exactly as long as the weapon is there, and a blow lands on the tick the server deals it.
 */
public final class NanitePose {
	private NanitePose() {
	}

	/** True: this weapon has a stance of its own, and it is on the model now. */
	public static boolean apply(Player player, HumanoidModel<?> m, float ageInTicks) {
		NaniteForm f = NaniteForm.of(player);
		if (f.kind() == NaniteForm.NONE) {
			return false;
		}
		double now = player.level().getGameTime() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float w = f.grown(now), age = (float) (now - f.start());
		if (w <= 0f) {
			return false;
		}
		float x = -Mth.HALF_PI + m.head.xRot, y = m.head.yRot;
		switch (f.kind()) {
			case NaniteForm.GLOVES -> { // guard up; right, left, and an uppercut from below
				float r = blow(age, BleedingEdgeArsenal.GLOVE_FIRST), l = blow(age, BleedingEdgeArsenal.GLOVE_FIRST + BleedingEdgeArsenal.GLOVES_EVERY);
				float up = blow(age, BleedingEdgeArsenal.GLOVE_FIRST + 2 * BleedingEdgeArsenal.GLOVES_EVERY), low = Mth.clamp((age - BleedingEdgeArsenal.GLOVE_FIRST - BleedingEdgeArsenal.GLOVES_EVERY) / 4f, 0f, 1f) * (1 - up);
				set(m.rightArm, w, Mth.lerp(r, -0.7f, x) + low * 0.9f - up * 1.6f, Mth.lerp(r, -0.35f, y), 0.15f * (1 - r));
				set(m.leftArm, w, Mth.lerp(l, -0.7f, x), Mth.lerp(l, 0.35f, y), -0.15f * (1 - l));
				m.body.yRot = Mth.lerp(w, m.body.yRot, 0.45f * (l - r - up * 0.6f));
				stand(m, w);
			}
			case NaniteForm.RACKS -> { // leaned into the launch
				set(m.rightArm, w, 0.15f, 0f, 0.35f);
				set(m.leftArm, w, 0.15f, 0f, -0.35f);
				HipBend.pitch(m, w, 0.12f);
				stand(m, w);
			}
			case NaniteForm.ARM_CANNON -> aimed(m, w, x + Mth.sin(ageInTicks * 2.4f) * 0.012f * Math.min(1f, age / 20f), y, true);
			case NaniteForm.GATLING, NaniteForm.TWIN_CANNONS, NaniteForm.TASERS -> {
				float shake = Mth.sin(ageInTicks * 3.1f) * 0.03f;
				set(m.rightArm, w, x + shake, y - 0.05f, 0f);
				set(m.leftArm, w, x - shake, y + 0.05f, 0f);
				stand(m, w);
			}
			case NaniteForm.RAIL -> aimed(m, w, x, y, true);
			case NaniteForm.BLADE -> {
				if (f.ticks() <= com.projecthero.mod.ironman.ability.era1.EraFourExtremis.BLADE_TICKS) {
					return false; // one slash: the punch's own pose
				}
				float n = (age - 4f) / ExtremisPlateArsenal.RUSH_EVERY + 1f, k = Mth.clamp(n - Mth.floor(n), 0f, 1f); // high to low, low to high
				boolean down = (int) Math.floor(n) % 2 == 0;
				float c = down ? k : 1 - k;
				set(m.rightArm, w, Mth.lerp(c, x - 0.7f, x + 0.6f), Mth.lerp(c, 0.55f, -0.65f), 0f);
				set(m.leftArm, w, 0.4f, 0f, -0.4f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(c, 0.35f, -0.35f));
				HipBend.pitch(m, w, 0.18f);
				stand(m, w);
			}
			case NaniteForm.DISH -> aimed(m, w, x, y, true);
			case NaniteForm.BUSTER_FISTS -> slam(m, w, age, age < 13f ? ModelPrimeArsenal.FISTS_AT : ModelPrimeArsenal.FISTS_AGAIN_AT);
			case NaniteForm.GUN_ARM -> {
				float kick = age < 6 ? 0f : Math.max(0f, 1 - (age - 6) % ModelPrimeArsenal.GUN_EVERY / 3f) * 0.12f;
				aimed(m, w, x - kick, y, true);
			}
			case NaniteForm.BOW -> { // the bow on the right arm, the left hand draws
				float pull = Mth.clamp(age / ModelPrimeArsenal.BOW_FULL_TICKS, 0f, 1f);
				set(m.rightArm, w, x, y - 0.1f, 0f);
				set(m.leftArm, w, x + 0.15f, y + Mth.lerp(pull, 0.45f, 1.15f), 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.25f - 0.2f * pull);
				stand(m, w);
			}
			case NaniteForm.TRI_BEAM -> { // both palms and the chest on the aim
				float shake = Mth.sin(ageInTicks * 2.6f) * 0.02f;
				set(m.rightArm, w, x + shake, y - 0.12f, 0.12f);
				set(m.leftArm, w, x - shake, y + 0.12f, -0.12f);
				HipBend.pitch(m, w, -0.1f);
				stand(m, w);
			}
			case NaniteForm.JAWS -> { // leans back as it swells, thrown forward as it strikes, then pulls with his whole weight
				float shoot = ease((age - EndoSymArsenal.JAWS_OUT) / 3f), pull = ease((age - EndoSymArsenal.JAWS_BITE) / 3f), done = ease((age - EndoSymArsenal.JAWS_RIP) / 6f);
				boolean air = f.ticks() < EndoSymArsenal.JAWS_TICKS;
				float lean = Mth.lerp(shoot, -0.3f * ease(age / 4f), 0.34f), tug = air ? 0f : 0.07f * Mth.sin(age * 1.1f) * pull;
				lean = Mth.lerp(done, Mth.lerp(pull, lean, air ? 0.1f : -0.26f + tug), 0f);
				float back = Mth.lerp(pull, Mth.lerp(shoot, 0.35f, 1.0f), air ? 0.3f : -0.55f) * (1 - done);
				float out = Mth.lerp(pull, Mth.lerp(shoot, 0.75f, 0.45f), 0.5f) * (1 - done);
				set(m.rightArm, w, back, 0f, out);
				set(m.leftArm, w, back, 0f, -out);
				HipBend.pitch(m, w, lean);
				stand(m, w);
			}
			case NaniteForm.ELBOW -> { // drawn back, then all of him behind it
				float hit = Mth.clamp((age - 2f) / 3f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(hit, 0.7f, x), Mth.lerp(hit, 0.3f, y), 0.2f * (1 - hit));
				set(m.leftArm, w, Mth.lerp(hit, -0.8f, 0.5f), 0f, -0.2f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(hit, 0.5f, -0.45f));
				HipBend.pitch(m, w, 0.25f * hit);
				stand(m, w);
			}
			case NaniteForm.BIG_HAMMER -> slam(m, w, age, EndoSymArsenal.HAMMER_HIT_AT);
			default -> {
				return false;
			}
		}
		if (m instanceof net.minecraft.client.model.PlayerModel<?> pm) {
			pm.rightSleeve.copyFrom(pm.rightArm);
			pm.leftSleeve.copyFrom(pm.leftArm);
			pm.jacket.copyFrom(pm.body);
			pm.rightPants.copyFrom(pm.rightLeg);
			pm.leftPants.copyFrom(pm.leftLeg);
		}
		return true;
	}

	/** First person, before the arm's own transform: a blow pushes it forward. */
	public static void firstPerson(PoseStack pose, Player player, float partial) {
		NaniteForm f = NaniteForm.of(player);
		if (f.kind() == NaniteForm.GLOVES) {
			float age = (float) (player.level().getGameTime() - f.start() + partial), out = 0f;
			for (int i = 0; i < 3; i++) {
				out = Math.max(out, blow(age, BleedingEdgeArsenal.GLOVE_FIRST + i * BleedingEdgeArsenal.GLOVES_EVERY));
			}
			pose.translate(0f, (out - 0.4f) * 0.45f, 0f);
		}
	}

	/** 0 = drawn back, 1 = the arm is out: there at {@code tick}, back again five ticks later. */
	private static float blow(float age, float tick) {
		float t = age < tick ? 1 - (tick - age) / 3f : 1 - (age - tick) / 5f;
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3 - 2 * t);
	}

	/** The right arm on the aim; {@code held}: the left hand under it. */
	private static void aimed(HumanoidModel<?> m, float w, float x, float y, boolean held) {
		set(m.rightArm, w, x, y - 0.05f, 0f);
		if (held) {
			set(m.leftArm, w, x + 0.35f, y + 0.65f, 0f);
		}
		m.body.yRot = Mth.lerp(w, m.body.yRot, -0.2f);
		stand(m, w);
	}

	private static float ease(float t) {
		float k = Mth.clamp(t, 0f, 1f);
		return k * k * (3 - 2 * k);
	}

	/** Both arms far over his head, and down on {@code tick}. */
	private static void slam(HumanoidModel<?> m, float w, float age, float tick) {
		float up = Mth.clamp(1 - (tick - 3 - age) / 5f, 0f, 1f), down = Mth.clamp((age - tick + 3) / 3f, 0f, 1f), x = Mth.lerp(down * down, Mth.lerp(up, -0.6f, -2.9f), -0.75f);
		set(m.rightArm, w, x, -0.2f, 0f);
		set(m.leftArm, w, x, 0.2f, 0f);
		HipBend.pitch(m, w, Mth.lerp(down * down, -0.15f * up, 0.45f));
		stand(m, w);
	}

	private static void stand(HumanoidModel<?> m, float w) {
		if (Math.abs(m.rightLeg.xRot) + Math.abs(m.leftLeg.xRot) < 0.3f) { // standing still: feet apart
			set(m.rightLeg, w, 0.3f, 0f, 0.08f);
			set(m.leftLeg, w, -0.3f, 0f, -0.08f);
		}
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}
}
