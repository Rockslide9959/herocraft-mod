package com.projecthero.mod.client.cyborg;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.data.CyborgState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.16.5: Cyborg's keyframed poses, set on the vanilla humanoid model from {@code HumanoidModelMixin} (his plates layer
 * copies it). Driven by the synced {@link CyborgState}. Negative {@code xRot} swings an arm forward / up.
 * <ul>
 *   <li><b>The conversion</b>: arms flung out, head back, shuddering as the plates spread.</li>
 *   <li><b>Sonic Cannon</b>: the cannon arm held along the look while it charges, then a recoil.</li>
 *   <li><b>Jet Flight</b>: hands right by his sides, legs together.</li>
 *   <li><b>Defense Matrix</b>: the main palm pushed forward.</li>
 *   <li>Short keyframes for the burst, punch, grapple, dash, override, scan, Boom Tube, waypoint and repair.</li>
 * </ul>
 */
public final class CyborgPose {
	private CyborgPose() {
	}

	public static void apply(Player player, HumanoidModel<?> model) {
		CyborgState s = player.getAttachedOrElse(ModAttachments.CYBORG_STATE, null);
		if (s == null || !s.hasPower || player.level() == null) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		long now = player.level().getGameTime();
		boolean rightMain = player.getMainArm() == HumanoidArm.RIGHT;
		ModelPart cannon = rightMain ? model.rightArm : model.leftArm;
		ModelPart other = rightMain ? model.leftArm : model.rightArm;
		float side = rightMain ? 1f : -1f;

		{ // always Cyborg (v0.16.5 rework)
			if (s.hovering && !com.projecthero.mod.client.blackpanther.BlackPantherPose.inFirstPersonHand) {
				flightPose(player, model, partial, now);
			}
			if (s.chargeStart != 0L) {
				cannon.xRot = model.head.xRot - (float) Math.PI / 2f;
				cannon.yRot = model.head.yRot;
				cannon.zRot = 0f;
				// the other hand steadies the cannon arm
				pose(other, 1f, -1.2f, 0.55f * side, 0f);
			}
			if (s.shieldUntil > now && s.shieldHp > 0f) {
				cannon.xRot = model.head.xRot - (float) Math.PI / 2f + 0.1f;
				cannon.yRot = model.head.yRot;
			}
			// v0.17.7 revamp: the Arm Laser held on what it cuts; the Welding Torch / Medical Arm held out at their work
			boolean aimTool = s.kit.toolOut && (s.kit.tool == com.projecthero.mod.cyborg.CyborgTools.TORCH
					|| s.kit.tool == com.projecthero.mod.cyborg.CyborgTools.MEDICAL) && !player.swinging;
			if (s.kit.laserUntil > now || aimTool) {
				cannon.xRot = model.head.xRot - (float) Math.PI / 2f + (aimTool ? 0.35f : 0f);
				cannon.yRot = model.head.yRot;
				cannon.zRot = 0f;
			}
			// v0.17.7 revamp: Full Arsenal -- both arm cannons levelled
			if (s.kit.arsenalUntil > now) {
				float sway = 0.03f * Mth.sin((now + partial) * 0.4f);
				model.rightArm.xRot = model.head.xRot - (float) Math.PI / 2f + sway;
				model.rightArm.yRot = model.head.yRot - 0.08f;
				model.rightArm.zRot = 0f;
				model.leftArm.xRot = model.head.xRot - (float) Math.PI / 2f - sway;
				model.leftArm.yRot = model.head.yRot + 0.08f;
				model.leftArm.zRot = 0f;
			}
			// v0.17.7 revamp: the crude Mother Box building him -- arms held out a little, head back as the eye lights
			if (s.animId == CyborgState.ANIM_REBUILD) {
				float t = Mth.clamp((now - s.formChangeAt + partial) / CyborgConfig.CRUDE_BUILD_TICKS, 0f, 1f);
				float shake = 0.05f * Mth.sin((now + partial) * 1.7f);
				pose(model.rightArm, 1f, -0.15f + shake, 0f, 0.35f);
				pose(model.leftArm, 1f, -0.15f - shake, 0f, -0.35f);
				model.head.xRot = Mth.lerp(Math.max(0f, (t - 0.75f) * 4f), model.head.xRot, -0.45f);
				model.hat.copyFrom(model.head);
			}
		}

		if (s.animId == CyborgState.ANIM_NONE) {
			return;
		}
		float age = (now - s.animStart) + partial;
		int length = length(s.animId);
		if (age < 0f || age >= length) {
			return;
		}
		float w = Math.min(1f, age / 3f) * Math.min(1f, (length - age) / 4f);
		switch (s.animId) {
			case CyborgState.ANIM_CONVERT -> {
				float shake = 0.08f * Mth.sin(age * 2.1f);
				pose(model.rightArm, w, -0.2f + shake, 0f, 1.1f);
				pose(model.leftArm, w, -0.2f - shake, 0f, -1.1f);
				model.head.xRot = Mth.lerp(w, model.head.xRot, -0.5f + shake);
				model.hat.copyFrom(model.head);
			}
			case CyborgState.ANIM_PLATES_ON -> {
				pose(model.rightArm, w, 0.0f, 0f, 0.5f);
				pose(model.leftArm, w, 0.0f, 0f, -0.5f);
			}
			case CyborgState.ANIM_PLATES_OFF -> {
				pose(model.rightArm, w, -0.6f, 0f, -0.3f);
				pose(model.leftArm, w, -0.6f, 0f, 0.3f);
			}
			case CyborgState.ANIM_CANNON -> {
				// after the shot: the recoil (the charging hold is above)
				float t = Mth.clamp((age - CyborgConfig.CANNON_CHARGE_TICKS) / 6f, 0f, 1f);
				if (t > 0f && s.chargeStart == 0L) {
					cannon.xRot = model.head.xRot - (float) Math.PI / 2f - 0.35f * (1f - t);
					cannon.yRot = model.head.yRot;
				}
			}
			case CyborgState.ANIM_BURST -> {
				pose(model.rightArm, w, model.head.xRot - 1.5f, -0.2f, 0f);
				pose(model.leftArm, w, model.head.xRot - 1.5f, 0.2f, 0f);
			}
			case CyborgState.ANIM_PUNCH -> {
				float t = Mth.clamp(age / 4f, 0f, 1f);
				pose(cannon, w, Mth.lerp(t, -0.6f, model.head.xRot - 1.6f), 0f, 0f);
				pose(other, w, 0.4f, 0f, 0.2f * side);
				model.body.yRot = Mth.lerp(w, model.body.yRot, -0.35f * side * (1f - t));
			}
			case CyborgState.ANIM_GRAPPLE -> {
				pose(cannon, w, model.head.xRot - 1.5f, model.head.yRot, 0f);
			}
			case CyborgState.ANIM_DASH -> {
				// v0.16.5 Jet Dash: arms swept back, leaning into it
				pose(model.rightArm, w, 0.9f, 0f, 0.15f);
				pose(model.leftArm, w, 0.9f, 0f, -0.15f);
				model.body.xRot = Mth.lerp(w, model.body.xRot, 0.4f);
			}
			case CyborgState.ANIM_LINK -> {
				// v0.16.5 Circuit Link: the hand held out at what he is working
				pose(cannon, w, model.head.xRot - 1.45f, model.head.yRot, 0f);
				model.head.xRot = Mth.lerp(w, model.head.xRot, model.head.xRot + 0.05f);
			}
			case CyborgState.ANIM_SAW -> {
				// v0.16.5 Arm Saw: the saw arm swung up and across as the blade spins up
				float t = Mth.clamp(age / 6f, 0f, 1f);
				pose(cannon, w, Mth.lerp(t, -0.4f, -1.5f), Mth.lerp(t, 0f, 0.5f * side), 0f);
				pose(other, w, 0.2f, 0f, 0.3f * side);
			}
			case CyborgState.ANIM_MISSILES -> {
				// v0.16.5 Missile Barrage: braced, the launcher shoulder squared to the targets
				pose(cannon, w, -0.35f, 0f, 0.35f * side);
				pose(other, w, -0.2f, 0f, -0.25f * side);
				model.body.yRot = Mth.lerp(w, model.body.yRot, 0.2f * side);
			}
			case CyborgState.ANIM_SCAN -> {
				// two fingers to the red eye
				pose(cannon, w, -2.4f, -0.5f * side, -0.1f * side);
			}
			case CyborgState.ANIM_BOOM_TUBE -> {
				pose(cannon, w, -2.9f, 0f, 0.15f * side);
				pose(other, w, -0.3f, 0f, 0.5f * side);
			}
			case CyborgState.ANIM_WAYPOINT -> {
				pose(cannon, w, -0.9f, 0f, -0.2f * side);
			}
			case CyborgState.ANIM_REPAIR -> {
				pose(model.rightArm, w, -1.3f, 0f, -0.6f);
				pose(model.leftArm, w, -1.3f, 0f, 0.6f);
				model.head.xRot = Mth.lerp(w, model.head.xRot, 0.5f);
				model.hat.copyFrom(model.head);
			}
			case CyborgState.ANIM_SLAM -> {
				// v0.17.7 Piston Slam: both fists up over the head, then driven down into the ground
				float down = Mth.clamp((age - 2f) / 2f, 0f, 1f);
				float x = Mth.lerp(down, -2.9f, -0.35f);
				pose(model.rightArm, w, x, 0f, 0.1f);
				pose(model.leftArm, w, x, 0f, -0.1f);
				model.body.xRot = Mth.lerp(w, model.body.xRot, 0.45f * down);
				model.head.xRot = Mth.lerp(w * down, model.head.xRot, 0.35f);
				model.hat.copyFrom(model.head);
			}
			case CyborgState.ANIM_TOOL -> {
				// v0.17.7 tools: the forearm raised and turned to watch it re-form
				pose(cannon, w, -1.35f, -0.45f * side, 0.1f * side);
			}
			case CyborgState.ANIM_ARSENAL -> {
				// v0.17.7 Full Arsenal: braced as every weapon unfolds (the levelled arms above take over)
				model.body.xRot = Mth.lerp(w, model.body.xRot, 0.12f);
			}
			case CyborgState.ANIM_NOVA -> {
				// v0.17.7 the nova: arms flung out wide, head back
				pose(model.rightArm, w, -0.3f, 0f, 1.45f);
				pose(model.leftArm, w, -0.3f, 0f, -1.45f);
				model.head.xRot = Mth.lerp(w, model.head.xRot, -0.5f);
				model.hat.copyFrom(model.head);
			}
			default -> {
			}
		}
	}

	/**
	 * v0.17.7 (user: "his arms stick to his side while flying, fix that"): the Jet Flight pose. Hanging still, the arms hang a little
	 * out with the palms down (the hand jets hold him up); flying along they sweep out and back, palms behind him, wider and further back
	 * the faster he goes (sprint, then the Flight Boost); banking tucks the inner arm in and throws the outer one wide. Legs together,
	 * trailing. The body lean is the shared FlightPoseHelper's. Not on the first-person hand.
	 */
	private static void flightPose(Player player, HumanoidModel<?> model, float partial, long now) {
		float cruise = com.projecthero.mod.client.FlightPoseHelper.cruise(player, partial);
		float sprint = com.projecthero.mod.client.FlightPoseHelper.sprint(player, partial);
		float boost = com.projecthero.mod.cyborg.Cyborg.boosting(player) ? 1f : 0f;
		float bank = Mth.clamp(com.projecthero.mod.client.FlightPoseHelper.bank(player, partial) / 30f, -1f, 1f);
		float speed = Mth.clamp(cruise * 0.5f + sprint * 0.35f + boost * 0.15f, 0f, 1f);
		float sway = 0.04f * Mth.sin((now + partial) * 0.35f);
		// out from the body (zRot) and back along it (xRot); the inner arm of a bank tucks in, the outer one flares
		float out = Mth.lerp(speed, 0.32f, 0.62f);
		float back = Mth.lerp(speed, 0.12f, 0.55f);
		model.rightArm.xRot = back + sway;
		model.rightArm.yRot = Mth.lerp(speed, 0f, -0.25f);
		model.rightArm.zRot = out * (1f + 0.45f * bank);
		model.leftArm.xRot = back - sway;
		model.leftArm.yRot = Mth.lerp(speed, 0f, 0.25f);
		model.leftArm.zRot = -out * (1f - 0.45f * bank);
		// legs together and trailing, a slight kick at speed
		float legs = Mth.lerp(speed, 0.05f, 0.18f);
		pose(model.rightLeg, 1f, legs + sway * 0.5f, 0f, 0.03f);
		pose(model.leftLeg, 1f, legs - sway * 0.5f, 0f, -0.03f);
	}

	private static int length(int animId) {
		return switch (animId) {
			case CyborgState.ANIM_CONVERT -> CyborgConfig.CONVERT_TICKS;
			case CyborgState.ANIM_PLATES_ON -> CyborgConfig.PLATES_ON_TICKS;
			case CyborgState.ANIM_PLATES_OFF -> CyborgConfig.PLATES_OFF_TICKS;
			case CyborgState.ANIM_CANNON -> CyborgConfig.CANNON_CHARGE_TICKS + 8;
			case CyborgState.ANIM_BURST -> 12;
			case CyborgState.ANIM_PUNCH -> 10;
			case CyborgState.ANIM_GRAPPLE -> 14;
			case CyborgState.ANIM_DASH -> CyborgConfig.DASH_MAX_TICKS + 4;
			case CyborgState.ANIM_LINK -> 12;
			case CyborgState.ANIM_SAW -> 14;
			case CyborgState.ANIM_MISSILES -> 24;
			case CyborgState.ANIM_SCAN -> 20;
			case CyborgState.ANIM_BOOM_TUBE -> 20;
			case CyborgState.ANIM_WAYPOINT -> 14;
			case CyborgState.ANIM_REPAIR -> 80;
			case CyborgState.ANIM_SLAM -> 14;
			case CyborgState.ANIM_TOOL -> CyborgConfig.TOOL_FORM_TICKS + 8;
			case CyborgState.ANIM_ARSENAL -> 16;
			case CyborgState.ANIM_NOVA -> 20;
			default -> 0;
		};
	}

	private static void pose(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}
}
