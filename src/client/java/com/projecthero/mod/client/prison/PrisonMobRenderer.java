package com.projecthero.mod.client.prison;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.prison.mob.PrisonMob;

import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7: the prison's convicts and guards on the player model with a detailed skin per kind
 * ({@code textures/entity/prison/<kind>.png}; convicts have three faces, {@code convict_0..2}). Mesmera's Mirror Images
 * wear her skin. Marksmen hold their crossbow up when they hunt, brawlers lead with both fists.
 */
public class PrisonMobRenderer extends HumanoidMobRenderer<PrisonMob, PrisonMobRenderer.Model> {
	private static final ResourceLocation[] CONVICTS = { skin("convict_0"), skin("convict_1"), skin("convict_2") };
	private static final ResourceLocation[] SKINS = new ResourceLocation[PrisonMob.Kind.values().length];

	static {
		for (PrisonMob.Kind k : PrisonMob.Kind.values()) {
			SKINS[k.ordinal()] = k == PrisonMob.Kind.ILLUSION ? skin("mesmera") : skin(k.id());
		}
	}

	static ResourceLocation skin(String name) {
		return ProjectHeroMod.id("textures/entity/prison/" + name + ".png");
	}

	public PrisonMobRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
	}

	@Override
	public ResourceLocation getTextureLocation(PrisonMob e) {
		return e.kind() == PrisonMob.Kind.CONVICT ? CONVICTS[e.variant()] : SKINS[e.kind().ordinal()];
	}

	static final class Model extends PlayerModel<PrisonMob> {
		Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void prepareMobModel(PrisonMob e, float limbSwing, float limbSwingAmount, float partialTick) {
			rightArmPose = HumanoidModel.ArmPose.EMPTY;
			leftArmPose = HumanoidModel.ArmPose.EMPTY;
			if (e.kind().ranged() && e.isAggressive()) {
				rightArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
			} else if (!e.getMainHandItem().isEmpty()) {
				rightArmPose = HumanoidModel.ArmPose.ITEM;
			}
			if (!e.getOffhandItem().isEmpty()) {
				leftArmPose = e.isBlocking() ? HumanoidModel.ArmPose.BLOCK : HumanoidModel.ArmPose.ITEM;
			}
			super.prepareMobModel(e, limbSwing, limbSwingAmount, partialTick);
		}

		@Override
		public void setupAnim(PrisonMob e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, limbSwing, limbSwingAmount, age, headYaw, headPitch);
			if ((e.kind() == PrisonMob.Kind.BRAWLER || e.kind() == PrisonMob.Kind.ILLUSION) && e.isAggressive() && e.getMainHandItem().isEmpty()) {
				AnimationUtils.animateZombieArms(leftArm, rightArm, true, attackTime, age);
			}
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			hat.copyFrom(head);
			jacket.copyFrom(body);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
		}
	}
}
