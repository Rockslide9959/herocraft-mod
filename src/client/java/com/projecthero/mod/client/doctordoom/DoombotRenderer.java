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
	public static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/doctor_doom/doombot.png");
	static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doombot_glow.png");
	/** v0.18.8: the glow in white, tinted by role (Blaster red, Bruiser orange, Sentinel green). */
	static final ResourceLocation GLOW_WHITE = ProjectHeroMod.id("textures/entity/doctor_doom/doombot_glow_white.png");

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
		float s = switch (e.role()) {
			case DoombotEntity.BRUISER -> 1.15f;
			case DoombotEntity.SENTINEL -> 1.0f;
			default -> 0.9375f;
		};
		pose.scale(s, s, s);
	}

	public static class Model extends PlayerModel<DoombotEntity> {
		public Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(DoombotEntity e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, limbSwing * 0.2f, limbSwingAmount * 0.2f, age, headYaw, headPitch);
			rightLeg.xRot = 0.2f + Mth.sin(age * 0.1f) * 0.05f;
			leftLeg.xRot = 0.1f + Mth.sin(age * 0.1f + 1f) * 0.05f;
			if (e.role() == DoombotEntity.BRUISER) {
				// a brawler: fists up, and lowered shoulder in the dash
				boolean dash = e.action() == DoombotEntity.DASH;
				boolean windup = e.action() == DoombotEntity.CHARGE;
				rightArm.xRot = dash ? -1.7f : windup ? -0.6f : -0.9f;
				leftArm.xRot = dash ? -1.7f : windup ? -0.6f : -0.9f;
				rightArm.zRot = dash ? 0.1f : 0.35f;
				leftArm.zRot = dash ? -0.1f : -0.35f;
				body.xRot = dash ? 0.45f : windup ? 0.2f : 0f;
				head.xRot += dash ? -0.3f : 0f;
			} else if (e.role() == DoombotEntity.SENTINEL && e.action() != DoombotEntity.CHARGE) {
				// a shield-bearer: both palms out, projecting its link
				body.xRot = 0f;
				rightArm.xRot = -1.3f;
				leftArm.xRot = -1.3f;
				rightArm.zRot = 0.3f;
				leftArm.zRot = -0.3f;
			} else if (e.action() == DoombotEntity.CHARGE) {
				body.xRot = 0f;
				rightArm.xRot = -Mth.HALF_PI + headPitch * Mth.DEG_TO_RAD;
				rightArm.yRot = head.yRot;
				if (e.elite()) {
					leftArm.xRot = rightArm.xRot;
					leftArm.yRot = head.yRot;
				}
			} else {
				body.xRot = 0f;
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

	public static final class Glow extends RenderLayer<DoombotEntity, Model> {
		public Glow(RenderLayerParent<DoombotEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, DoombotEntity e, float limbSwing, float limbSwingAmount, float pt,
				float age, float headYaw, float headPitch) {
			byte role = e.role();
			if (role == DoombotEntity.BLASTER) {
				VertexConsumer vc = buffers.getBuffer(RenderType.eyes(GLOW));
				getParentModel().renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
				return;
			}
			int tint = role == DoombotEntity.BRUISER ? 0xFFFF8A1E : 0xFF40FF70;
			VertexConsumer vc = buffers.getBuffer(RenderType.eyes(GLOW_WHITE));
			getParentModel().renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, tint);
		}
	}
}
