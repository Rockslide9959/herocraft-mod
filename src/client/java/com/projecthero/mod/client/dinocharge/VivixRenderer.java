package com.projecthero.mod.client.dinocharge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.dinocharge.entity.VivixEntity;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2: the Vivix -- the player model in a detailed grey and black skin (the mob rule: regular mobs are player models),
 * arms out like a lurching husk when they hunt. The Brute is a size bigger in its own darker skin.
 */
public class VivixRenderer extends HumanoidMobRenderer<VivixEntity, VivixRenderer.Model> {
	private static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/dinocharge/vivix.png");
	private static final ResourceLocation BRUTE = ProjectHeroMod.id("textures/entity/dinocharge/vivix_brute.png");

	public VivixRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
	}

	@Override
	public ResourceLocation getTextureLocation(VivixEntity entity) {
		return entity.brute() ? BRUTE : SKIN;
	}

	@Override
	protected void scale(VivixEntity entity, PoseStack pose, float partial) {
		if (entity.brute()) {
			pose.scale(1.25f, 1.25f, 1.25f);
		}
	}

	static final class Model extends PlayerModel<VivixEntity> {
		Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void prepareMobModel(VivixEntity e, float limbSwing, float limbSwingAmount, float partialTick) {
			rightArmPose = HumanoidModel.ArmPose.EMPTY;
			leftArmPose = HumanoidModel.ArmPose.EMPTY;
			super.prepareMobModel(e, limbSwing, limbSwingAmount, partialTick);
		}

		@Override
		public void setupAnim(VivixEntity e, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
			super.setupAnim(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
			if (e.isAggressive()) {
				net.minecraft.client.model.AnimationUtils.animateZombieArms(leftArm, rightArm, true, attackTime, ageInTicks);
				leftSleeve.copyFrom(leftArm);
				rightSleeve.copyFrom(rightArm);
			}
		}
	}
}
