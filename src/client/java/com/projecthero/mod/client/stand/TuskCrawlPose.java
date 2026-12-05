package com.projecthero.mod.client.stand;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;

/**
 * v0.18.2 (user: "create a custom crawl based on how johnny crawls in all star battle r and in the new sbr anime"): the crippled
 * Tusk user's crawl, replacing vanilla's swim-stroke crawl. Johnny drags himself on his forearms: chest propped off the ground, head
 * up and looking ahead, the arms reaching out in turn, planting and hauling the body forward in a wide sweep, the legs dead weight
 * trailing flat behind with only a limp sway. Standing still he rests on both forearms.
 * <p>
 * Posed inside the vanilla prone frame (the renderer lays the model face down): model -z is the ground, +z up, -y ahead.
 * Applied at the tail of {@code HumanoidModel.setupAnim} ({@code TuskCrawlAnimMixin}) and blended in with {@code swimAmount}.
 */
public final class TuskCrawlPose {
	/** How far the chest is propped off the ground (texels at the neck; the hips stay down). */
	private static final float PROP = 4.0f;
	private static final float BODY_TILT = -(float) Math.asin(PROP / 12.0);
	/** An arm reaching ahead and planted: forward and down to the ground from the raised shoulder. */
	private static final float ARM_PLANTED = -2.70f;
	private static final float ARM_REST_SPREAD = 0.35f;
	private static final float SWEEP = 1.1f;
	private static final float LIFT = 0.38f;
	/** Pulls per block-ish of limb swing: slow, heavy hauls. */
	private static final float CADENCE = 0.55f;

	private TuskCrawlPose() {
	}

	public static void apply(HumanoidModel<?> m, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		float w = Mth.clamp(m.swimAmount, 0f, 1f);
		if (w <= 0f) {
			return;
		}
		float amt = Mth.clamp(limbSwingAmount * 3.0f, 0f, 1f);
		float p = limbSwing * CADENCE;
		float breathe = Mth.sin(ageInTicks * 0.08f) * 0.25f;

		// the torso: propped up on the forearms at the shoulders, hips on the ground, rolling towards the hauling arm
		float lunge = Mth.sin(p * 2f) * 0.5f * amt; // the chest heaves up a little on each haul
		set(m.body, 0f, 0f, PROP + lunge + breathe, BODY_TILT, Mth.sin(p) * 0.16f * amt, 0f, w);

		// the head up off the chest, looking ahead (and a little where the player looks)
		float look = Mth.clamp(headPitch, -40f, 50f) * Mth.DEG_TO_RAD * 0.5f;
		float yaw = Mth.clamp(netHeadYaw, -60f, 60f) * Mth.DEG_TO_RAD;
		set(m.head, 0f, 0f, PROP + 0.5f + lunge + breathe, -1.70f + look, 0f, -yaw * 0.8f, w);
		m.hat.copyFrom(m.head);

		// the arms: right and left half a stroke apart. Each reaches ahead (hand lifted), plants, then sweeps out and back,
		// dragging the body forward. At rest both forearms are planted ahead in a narrow V.
		arm(m, true, p, amt, lunge + breathe, w);
		arm(m, false, p + Mth.PI, amt, lunge + breathe, w);

		// the legs: dead weight, flat behind, feet splayed, swinging limply with the hauls
		float drag = Mth.sin(p) * 0.07f * amt;
		set(m.rightLeg, -1.9f, 12f, 0f, -0.06f, drag, 0.09f, w);
		set(m.leftLeg, 1.9f, 12f, 0f, -0.06f, drag, -0.09f, w);
	}

	private static void arm(HumanoidModel<?> m, boolean right, float p, float amt, float bob, float w) {
		float sweep = (1f - Mth.cos(p)) * 0.5f * SWEEP; // 0 (reaching ahead) .. SWEEP (hauled out and back) .. 0
		float lift = Math.max(0f, -Mth.sin(p)) * LIFT; // the hand comes up off the ground on the way forward
		float side = right ? -1f : 1f; // outward for the right arm is a negative turn about the vertical, for the left positive
		float xRot = Mth.lerp(amt, ARM_PLANTED, ARM_PLANTED - lift);
		float zRot = Mth.lerp(amt, side * ARM_REST_SPREAD, side * sweep);
		set(right ? m.rightArm : m.leftArm, right ? -5f : 5f, 2f, PROP - 0.7f + bob, xRot, 0f, zRot, w);
	}

	/** Blends {@code part} towards the crawl pose by {@code w} (the transition in and out of the crawl). */
	private static void set(net.minecraft.client.model.geom.ModelPart part, float x, float y, float z, float xRot, float yRot, float zRot,
			float w) {
		part.x = Mth.lerp(w, part.x, x);
		part.y = Mth.lerp(w, part.y, y);
		part.z = Mth.lerp(w, part.z, z);
		part.xRot = Mth.lerp(w, part.xRot, xRot);
		part.yRot = Mth.lerp(w, part.yRot, yRot);
		part.zRot = Mth.lerp(w, part.zRot, zRot);
	}
}
