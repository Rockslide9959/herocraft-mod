package com.projecthero.mod.client.ghostrider;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.entity.HellCycleEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.16.5: Ghost Rider's keyframed poses, set on the vanilla humanoid model from {@code HumanoidModelMixin} (his layer
 * copies it). Driven by the synced {@link GhostRiderState}, so every viewer sees the same thing. Negative {@code xRot}
 * swings an arm forward / up.
 * <ul>
 *   <li><b>The change</b>: hunched, fists clenched out to the sides, then the head thrown back in a scream as the skull
 *       ignites. Reverting: doubled over, hands to the head.</li>
 *   <li><b>On the Hell Cycle</b>: both hands forward on the handlebars.</li>
 *   <li><b>Hellfire Rush</b>: leaning into the charge, arms swept back.</li>
 *   <li>Short keyframes for the jump, mark, Fire Walk, Possess Ride and summon; the chain, breath and shotgun moves are {@link GhostRiderMovePose}.</li>
 * </ul>
 */
public final class GhostRiderPose {
	private GhostRiderPose() {
	}

	public static void apply(Player player, HumanoidModel<?> model) {
		GhostRiderState s = player.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
		if (s == null || !s.hasPower || player.level() == null) {
			return;
		}
		body(player, s, model);
		GhostRiderMovePose.grab(player, s, model); // v0.18.11: last, so the hand is on the chain as any chain move begins
	}

	private static void body(Player player, GhostRiderState s, HumanoidModel<?> model) {
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		long now = player.level().getGameTime();
		boolean rightMain = player.getMainArm() == HumanoidArm.RIGHT;
		ModelPart fist = rightMain ? model.rightArm : model.leftArm;
		ModelPart other = rightMain ? model.leftArm : model.rightArm;
		float side = rightMain ? 1f : -1f;

		if (s.transformed) {
			if (player.getVehicle() instanceof HellCycleEntity bike) {
				// hands on the bars
				pose(model.rightArm, 1f, -1.25f, 0.18f, 0f);
				pose(model.leftArm, 1f, -1.25f, -0.18f, 0f);
				pose(model.rightLeg, 1f, -1.2f, 0.25f, 0.15f);
				pose(model.leftLeg, 1f, -1.2f, -0.25f, -0.15f);
				if (bike.drifting() != 0) {
					// the inside boot out on the ground
					pose(bike.drifting() > 0 ? model.rightLeg : model.leftLeg, 1f, -0.75f, 0f, 0.75f * bike.drifting());
				}
			}
			if (com.projecthero.mod.ghostrider.GhostRiderRide.riding(player)) {
				// a possessed ride: both fists down on it
				pose(model.rightArm, 1f, -0.95f, 0.15f, 0f);
				pose(model.leftArm, 1f, -0.95f, -0.15f, 0f);
			}
			if (s.rushing) {
				pose(model.rightArm, 1f, 0.9f, 0f, 0.25f);
				pose(model.leftArm, 1f, 0.9f, 0f, -0.25f);
				model.body.xRot = 0.45f;
				model.head.xRot = Mth.lerp(0.6f, model.head.xRot, -0.3f);
				model.hat.copyFrom(model.head);
			}
		}

		GhostRiderMovePose.carry(player, s, model, fist, other, side, partial);
		GhostRiderMovePose.held(player, s, model, fist, other, side, partial); // v0.18.11: the breath, guard, cyclone and hook (any form)

		if (s.animId == GhostRiderState.ANIM_NONE) {
			return;
		}
		float age = (now - s.animStart) + partial;
		int length = GhostRiderMotion.length(s.animId);
		if (age < 0f || age >= length) {
			return;
		}
		float w = Math.min(1f, age / 3f) * Math.min(1f, (length - age) / 4f);
		if (GhostRiderMovePose.play(s.animId, age, w, model, fist, other, side)) {
			return;
		}
		switch (s.animId) {
			case GhostRiderState.ANIM_TRANSFORM -> act(model, s.halfShift ? RISE : CHANGE, s.halfShift ? age : GhostRiderConfig.changeAge(s.half, age), Math.min(1f, age / 5f));
			case GhostRiderState.ANIM_REVERT -> act(model, REVERT, age, Math.min(1f, age / 4f));
			case GhostRiderState.ANIM_CYCLE_JUMP -> {
				pose(model.rightArm, w, -2.2f, 0.2f, 0.2f);
				pose(model.leftArm, w, -2.2f, -0.2f, -0.2f);
				model.head.xRot = Mth.lerp(w, model.head.xRot, -0.4f);
				model.hat.copyFrom(model.head);
			}
			case GhostRiderState.ANIM_MARK -> {
				// the accusing finger
				pose(fist, w, model.head.xRot - 1.55f, model.head.yRot, 0f);
				model.head.xRot = Mth.lerp(w, model.head.xRot, model.head.xRot + 0.1f);
				model.hat.copyFrom(model.head);
			}
			case GhostRiderState.ANIM_RUSH -> {
				model.body.xRot = Mth.lerp(w, model.body.xRot, 0.45f);
			}
			case GhostRiderState.ANIM_FIRE_WALK -> {
				// arms across his chest and head down as the fire closes over him, thrown open as he comes out
				float t = GhostRiderFlames.smooth((age - 4f) / 2f);
				pose(model.rightArm, w, Mth.lerp(t, -1.35f, -0.3f), Mth.lerp(t, -0.75f, 0f), Mth.lerp(t, 0f, 1.0f));
				pose(model.leftArm, w, Mth.lerp(t, -1.2f, -0.3f), Mth.lerp(t, 0.75f, 0f), Mth.lerp(t, 0f, -1.0f));
				model.head.xRot = Mth.lerp(w, model.head.xRot, Mth.lerp(t, 0.6f, -0.2f));
				model.hat.copyFrom(model.head);
			}
			case GhostRiderState.ANIM_POSSESS -> {
				// an open hand raised, slammed down on it, and held there while the fire takes
				float t = GhostRiderFlames.smooth((age - 3f) / 2f);
				pose(fist, w, Mth.lerp(t, -2.8f, -0.65f), 0f, Mth.lerp(t, 0.1f, -0.05f) * side);
				model.head.xRot = Mth.lerp(w, model.head.xRot, 0.55f * t);
				model.hat.copyFrom(model.head);
			}
			default -> {
			}
		}
	}

	/**
	 * v0.18.11 the acting of the change: { tick, arms forward/back, arms out, torso, head, how hard he shakes, legs apart }. His hands stay
	 * off his face: what happens to it is the point.
	 */
	private static final float[][] CHANGE = {
			{ 0, -0.15f, 0.25f, 0.05f, 0.1f, 0f, 0f },
			{ 10, -0.35f, 0.5f, 0.32f, 0.4f, 0.03f, 0.1f }, // doubled over as the seams catch
			{ 30, -0.75f, 0.42f, 0.28f, 0.42f, 0.035f, 0.12f }, // watching it come round his arms
			{ 44, -0.55f, 0.55f, 0.2f, 0.2f, 0.03f, 0.12f },
			{ 52, -1.95f, -0.75f, 0.18f, 0f, 0.07f, 0.12f }, // hands up either side of a face on fire
			{ 64, -2.05f, -0.65f, 0.28f, 0.08f, 0.09f, 0.14f },
			{ 76, -0.75f, 0.75f, 0.2f, 0.02f, 0.08f, 0.14f }, // they fall away: bone
			{ 86, -0.6f, 0.45f, 0.4f, 0.42f, 0.03f, 0.14f },
			{ 93, -0.75f, 0.12f, 0.52f, 0.62f, 0.01f, 0.12f }, // coiled, still
			{ 96, 0.35f, 1.25f, -0.2f, -0.8f, 0.05f, 0.2f }, // flung open
			{ 114, 0.25f, 1.1f, -0.16f, -0.72f, 0.05f, 0.2f },
			{ 128, -0.12f, 0.38f, 0.06f, 0.14f, 0.01f, 0.12f }, // and he settles, looking out from under the brow
			{ 138, 0f, 0.1f, 0f, 0f, 0f, 0f } };
	private static final float[][] RISE = { { 0, -0.1f, 0.2f, 0f, 0f, 0f, 0f }, { 10, -0.35f, 0.55f, 0.25f, 0.3f, 0.02f, 0.1f }, { 34, -0.7f, 0.5f, 0.2f, 0.25f, 0.03f, 0.12f },
			{ 42, -0.7f, 0.2f, 0.4f, 0.5f, 0.01f, 0.12f }, { 46, 0.3f, 1.1f, -0.15f, -0.6f, 0.04f, 0.18f }, { 54, 0.2f, 0.9f, -0.1f, -0.45f, 0.03f, 0.16f }, { 66, 0f, 0.1f, 0f, 0f, 0f, 0f } };
	private static final float[][] REVERT = { { 0, -0.1f, 0.2f, 0f, -0.1f, 0f, 0f }, { 6, 0.2f, 0.7f, -0.08f, -0.4f, 0.04f, 0.1f }, { 16, -0.7f, 0.35f, 0.42f, 0.5f, 0.05f, 0.14f },
			{ 32, -0.5f, 0.3f, 0.34f, 0.4f, 0.025f, 0.12f }, { 44, 0f, 0.08f, 0f, 0f, 0f, 0f } };

	private static void act(HumanoidModel<?> model, float[][] keys, float age, float w) {
		int i = 0;
		while (i < keys.length - 2 && age >= keys[i + 1][0]) {
			i++;
		}
		float[] a = keys[i], b = keys[i + 1];
		float t = GhostRiderFlames.smooth((age - a[0]) / (b[0] - a[0]));
		float[] k = new float[7];
		for (int n = 1; n < 7; n++) {
			k[n] = Mth.lerp(t, a[n], b[n]);
		}
		w *= 1f - GhostRiderFlames.smooth((age - keys[keys.length - 1][0] + 10f) / 10f);
		float s1 = k[5] * Mth.sin(age * 2.3f), s2 = k[5] * Mth.sin(age * 3.1f + 1f);
		pose(model.rightArm, w, k[1] + s2, 0f, k[2] + s1);
		pose(model.leftArm, w, k[1] - s1, 0f, -k[2] + s2);
		model.head.xRot = Mth.lerp(w, model.head.xRot, k[4] + s1 * 0.8f);
		model.head.yRot = Mth.lerp(w, model.head.yRot, s2 * 1.6f);
		model.head.zRot = Mth.lerp(w, model.head.zRot, s1 * 0.9f);
		if (!model.crouching && !model.riding) {
			com.projecthero.mod.client.HipBend.pitch(model, w, k[3] + s2 * 0.3f);
			model.rightLeg.zRot += w * k[6];
			model.leftLeg.zRot -= w * k[6];
		}
		model.hat.copyFrom(model.head);
	}

	private static void pose(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}
}
