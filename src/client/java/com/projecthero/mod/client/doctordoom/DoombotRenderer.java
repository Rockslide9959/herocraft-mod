package com.projecthero.mod.client.doctordoom;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.7: a Doombot -- a regular mob, so a player model in a detailed skin (Doom's skin re-worked into steel plate: gunmetal
 * armour, riveted faceplate, red eyes and a red chest light; no cape). Hovering legs, blaster arm raised while it charges.
 */
public final class DoombotRenderer extends HumanoidMobRenderer<DoombotEntity, DoombotRenderer.Model> {
	static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/doctor_doom/doombot.png");
	static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doombot_glow.png");

	public DoombotRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
		addLayer(new Glow(this));
	}

	@Override
	public ResourceLocation getTextureLocation(DoombotEntity e) {
		return SKIN;
	}

	@Override
	protected void scale(DoombotEntity e, PoseStack pose, float pt) {
		super.scale(e, pose, pt);
		float s = e.elite() ? 1.08f : 0.9375f;
		pose.scale(s, s, s);
	}

	public static final class Model extends PlayerModel<DoombotEntity> {
		public Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(DoombotEntity e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, limbSwing * 0.2f, limbSwingAmount * 0.2f, age, headYaw, headPitch);
			rightLeg.xRot = 0.2f + Mth.sin(age * 0.1f) * 0.05f;
			leftLeg.xRot = 0.1f + Mth.sin(age * 0.1f + 1f) * 0.05f;
			if (e.action() == DoombotEntity.CHARGE) {
				rightArm.xRot = -Mth.HALF_PI + headPitch * Mth.DEG_TO_RAD;
				rightArm.yRot = head.yRot;
				if (e.elite()) {
					leftArm.xRot = rightArm.xRot;
					leftArm.yRot = head.yRot;
				}
			} else {
				rightArm.xRot = -0.2f;
				leftArm.xRot = -0.2f;
				rightArm.zRot = 0.2f;
				leftArm.zRot = -0.2f;
			}
			hat.copyFrom(head);
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
			jacket.copyFrom(body);
		}
	}

	static final class Glow extends RenderLayer<DoombotEntity, Model> {
		Glow(RenderLayerParent<DoombotEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, DoombotEntity e, float limbSwing, float limbSwingAmount, float pt,
				float age, float headYaw, float headPitch) {
			VertexConsumer vc = buffers.getBuffer(RenderType.eyes(GLOW));
			getParentModel().renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		}
	}
}
