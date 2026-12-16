package com.projecthero.mod.client.ghostgalleon;

import com.projecthero.mod.ghostgalleon.entity.GhostCaptainBoss;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/**
 * v0.18.7 Ghost Galleon: the player model with the ghosts' poses -- legs trail (they drift, never walk) and Captain Vane's moves:
 * blade raised for the Cannon Call, both hands clawing forward for the Curse of Drowning, arms flung up for All Hands and the roar.
 */
public class GhostModel<T extends Mob> extends PlayerModel<T> {
	public GhostModel(ModelPart root) {
		super(root, false);
	}

	@Override
	public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		super.setupAnim(entity, limbSwing * 0.3f, limbSwingAmount * 0.3f, ageInTicks, netHeadYaw, headPitch);
		float sway = Mth.sin(ageInTicks * 0.1f) * 0.12f;
		rightLeg.xRot = 0.25f + sway;
		leftLeg.xRot = 0.25f - sway;
		if (entity instanceof GhostCaptainBoss b) {
			float t = Mth.clamp((ageInTicks - b.actionStartTick) / 6f, 0f, 1f);
			switch (b.action()) {
				case GhostCaptainBoss.CANNON -> {
					rightArm.xRot = Mth.lerp(t, rightArm.xRot, -2.7f);
					rightArm.zRot = -0.1f;
				}
				case GhostCaptainBoss.CURSE -> {
					rightArm.xRot = Mth.lerp(t, rightArm.xRot, -1.5f);
					leftArm.xRot = Mth.lerp(t, leftArm.xRot, -1.5f);
					rightArm.zRot = 0.25f;
					leftArm.zRot = -0.25f;
				}
				case GhostCaptainBoss.SUMMON, GhostCaptainBoss.ROAR -> {
					rightArm.xRot = Mth.lerp(t, rightArm.xRot, -2.9f);
					leftArm.xRot = Mth.lerp(t, leftArm.xRot, -2.9f);
					rightArm.zRot = 0.5f;
					leftArm.zRot = -0.5f;
					head.xRot = b.action() == GhostCaptainBoss.ROAR ? -0.5f : head.xRot;
				}
				default -> {
				}
			}
		}
		leftPants.copyFrom(leftLeg);
		rightPants.copyFrom(rightLeg);
		leftSleeve.copyFrom(leftArm);
		rightSleeve.copyFrom(rightArm);
		jacket.copyFrom(body);
		hat.copyFrom(head);
	}
}
