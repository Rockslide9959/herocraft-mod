package com.projecthero.mod.client.symbiote.trial;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.symbiote.trial.TrialBodyEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the body a player leaves behind during the mind trial: their own skin, sunk to its knees (real knees, {@link JointedLimbs}),
 * head bowed in both hands, with the goo creeping over more and more of it. The strands round it are {@link TrialScene}'s.
 */
public class TrialBodyRenderer extends LivingEntityRenderer<TrialBodyEntity, PlayerModel<TrialBodyEntity>> {
	/** How the goo spreads: one picture each, {@link #CREEP_TICKS} apart. */
	private static final int STAGES = 6;
	private static final float CREEP_TICKS = 70f;
	private static final ResourceLocation[] CREEP = new ResourceLocation[STAGES];
	static {
		for (int i = 0; i < STAGES; i++) {
			CREEP[i] = ProjectHeroMod.id("textures/entity/symbiote_trial_creep_" + i + ".png");
		}
	}

	private final PlayerModel<TrialBodyEntity> wide, slim;

	public TrialBodyRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		this.wide = this.model;
		this.slim = new Model(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		addLayer(new Creep(this));
	}

	private static PlayerSkin skin(TrialBodyEntity e) {
		return TrialSkins.of(e.ownerId(), e.getUUID());
	}

	/** 0..1 into the kneel. */
	private static float down(float age) {
		float t = Mth.clamp(age / 14f, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	@Override
	public void render(TrialBodyEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		this.model = skin(e).model() == PlayerSkin.Model.SLIM ? this.slim : this.wide;
		JointedLimbs.begin();
		try {
			super.render(e, yaw, partial, pose, buffers, light);
		} finally {
			JointedLimbs.end();
		}
	}

	@Override
	public ResourceLocation getTextureLocation(TrialBodyEntity e) {
		return skin(e).texture();
	}

	@Override
	protected void scale(TrialBodyEntity e, PoseStack pose, float partial) {
		pose.scale(0.9375f, 0.9375f, 0.9375f);
		pose.translate(0, down(e.tickCount + partial) * 5.4f / 16f, 0); // (upside down in here: down is up) onto the knees
	}

	@Override
	protected boolean shouldShowName(TrialBodyEntity e) {
		return false;
	}

	private static final class Creep extends RenderLayer<TrialBodyEntity, PlayerModel<TrialBodyEntity>> {
		Creep(RenderLayerParent<TrialBodyEntity, PlayerModel<TrialBodyEntity>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, TrialBodyEntity e, float swing, float amount, float partial, float age,
				float yaw, float pitch) {
			int stage = Mth.clamp((int) (e.tickCount / CREEP_TICKS), 0, STAGES - 1);
			renderColoredCutoutModel(getParentModel(), CREEP[stage], pose, buffers, light, e, -1);
		}
	}

	private static final class Model extends PlayerModel<TrialBodyEntity> {
		Model(ModelPart root, boolean slim) {
			super(root, slim);
		}

		@Override
		public void setupAnim(TrialBodyEntity e, float swing, float amount, float age, float yaw, float pitch) {
			super.setupAnim(e, 0f, 0f, age, 0f, 0f);
			head.z = hat.z = body.z = 0; // vanilla never puts these back, and the bend below adds to them
			float k = down(age), shiver = Mth.sin(age * 2.7f) * 0.022f, breath = Mth.sin(age * 0.09f) * 0.04f;
			HipBend.pitch(this, k, 0.42f + breath);
			head.xRot = k * (0.62f + breath);
			head.zRot = shiver;
			rightArm.xRot = -k * 2.05f + shiver;
			leftArm.xRot = -k * 2.05f - shiver;
			rightArm.yRot = -k * 0.42f;
			leftArm.yRot = k * 0.42f;
			rightArm.zRot = k * 0.12f;
			leftArm.zRot = -k * 0.12f;
			rightLeg.xRot = leftLeg.xRot = -k * 0.1f;
			rightLeg.zRot = k * 0.09f;
			leftLeg.zRot = -k * 0.09f;
			JointedLimbs.setJoint(JointedLimbs.RIGHT_LEG, new Quaternionf().rotationX(k * 1.62f));
			JointedLimbs.setJoint(JointedLimbs.LEFT_LEG, new Quaternionf().rotationX(k * 1.62f));
			JointedLimbs.setJoint(JointedLimbs.RIGHT_ARM, new Quaternionf().rotationX(-k * 0.95f));
			JointedLimbs.setJoint(JointedLimbs.LEFT_ARM, new Quaternionf().rotationX(-k * 0.95f));
			hat.copyFrom(head);
			leftSleeve.copyFrom(leftArm);
			rightSleeve.copyFrom(rightArm);
			leftPants.copyFrom(leftLeg);
			rightPants.copyFrom(rightLeg);
			jacket.copyFrom(body);
		}
	}
}
