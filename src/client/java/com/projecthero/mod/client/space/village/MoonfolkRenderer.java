package com.projecthero.mod.client.space.village;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.moonfolk.MoonfolkEntity;
import com.projecthero.mod.space.moonfolk.MoonfolkJob;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.2: the Moonfolk: the slim player model stretched tall, skins from {@code scratchpad/v0182/moon_village_skins.js}. Crystals and
 * embers on their clothes glow; they blink, and close their eyes to sleep.
 */
public class MoonfolkRenderer extends LivingEntityRenderer<MoonfolkEntity, MoonfolkRenderer.Model> {
	private static final float WIDE = 0.92f, TALL = 1.09f;

	public MoonfolkRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx), 0.45f);
		addLayer(new Extras(this));
	}

	private static String name(MoonfolkEntity e) {
		int looks = e.job() == MoonfolkJob.FOLK ? 4 : 2;
		return e.job().id() + (e.female() ? "_f" : "_m") + Math.floorMod(e.look(), looks);
	}

	private static ResourceLocation texture(String name) {
		return ProjectHeroMod.id("textures/entity/moonfolk/" + name + ".png");
	}

	@Override
	public ResourceLocation getTextureLocation(MoonfolkEntity e) {
		return texture(name(e));
	}

	@Override
	protected boolean shouldShowName(MoonfolkEntity e) {
		return super.shouldShowName(e) && (e.shouldShowName() || e.hasCustomName() && e == entityRenderDispatcher.crosshairPickEntity);
	}

	@Override
	protected void scale(MoonfolkEntity e, PoseStack pose, float pt) {
		pose.scale(WIDE, e.child() ? 1f : TALL, WIDE);
	}

	@Override
	protected void setupRotations(MoonfolkEntity e, PoseStack pose, float age, float yaw, float pt, float scale) {
		super.setupRotations(e, pose, age, yaw, pt, scale);
		if (e.action() == MoonfolkEntity.SLEEP && e.deathTime == 0) {
			// on their back on the mat, head at the pillow
			pose.translate(0, 0.28, 1.0 * scale);
			pose.mulPose(Axis.XP.rotationDegrees(-90));
		} else if (e.action() == MoonfolkEntity.SIT) {
			pose.translate(0, -0.6 * scale, 0);
		}
	}

	static final class Model extends PlayerModel<MoonfolkEntity> {
		Model(EntityRendererProvider.Context ctx) {
			super(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		}

		@Override
		public void setupAnim(MoonfolkEntity e, float limb, float amount, float age, float headYaw, float headPitch) {
			riding = false;
			crouching = false;
			super.setupAnim(e, limb, amount * 0.8f, age, headYaw, headPitch);
			head.yScale = hat.yScale = e.child() ? 1.12f : 0.94f;
			head.xScale = head.zScale = hat.xScale = hat.zScale = e.child() ? 1.2f : 1f;
			float t = age + e.getId() * 13;
			switch (e.action()) {
				case MoonfolkEntity.SIT -> {
					// cross-legged, hands in the lap
					rightLeg.xRot = leftLeg.xRot = -1.45f;
					rightLeg.yRot = -0.5f;
					leftLeg.yRot = 0.5f;
					rightLeg.zRot = leftLeg.zRot = 0;
					rightArm.xRot = -0.75f + Mth.sin(t * 0.05f) * 0.03f;
					leftArm.xRot = -0.75f - Mth.sin(t * 0.05f) * 0.03f;
					rightArm.yRot = -0.45f;
					leftArm.yRot = 0.45f;
				}
				case MoonfolkEntity.SLEEP -> {
					head.xRot = 0.1f;
					head.yRot = 0.35f;
					rightLeg.xRot = leftLeg.xRot = 0;
					rightArm.xRot = leftArm.xRot = -0.55f + Mth.sin(t * 0.06f) * 0.03f;
					rightArm.yRot = -0.65f;
					leftArm.yRot = 0.65f;
				}
				case MoonfolkEntity.WORK -> work(e.job(), t);
				case MoonfolkEntity.CHEER -> {
					float w = t * 0.35f;
					rightArm.xRot = leftArm.xRot = -2.9f + Mth.sin(w) * 0.25f;
					rightArm.zRot = 0.35f + Mth.sin(w * 0.5f) * 0.25f;
					leftArm.zRot = -0.35f + Mth.sin(w * 0.5f) * 0.25f;
				}
				default -> {
				}
			}
			hat.copyFrom(head);
			leftPants.copyFrom(leftLeg);
			rightPants.copyFrom(rightLeg);
			leftSleeve.copyFrom(leftArm);
			rightSleeve.copyFrom(rightArm);
			jacket.copyFrom(body);
		}

		private void work(MoonfolkJob job, float t) {
			switch (job) {
				case MINER, SMITH -> {
					// up slowly, down hard
					float c = (t * (job == MoonfolkJob.SMITH ? 0.05f : 0.035f)) % 1f, s = c < 0.7f ? Mth.sin(c / 0.7f * Mth.HALF_PI) : 1 - (c - 0.7f) / 0.3f;
					rightArm.xRot = -0.7f - 1.5f * s;
					rightArm.yRot = -0.2f;
					leftArm.xRot = job == MoonfolkJob.SMITH ? -0.8f : -0.7f - 1.4f * s;
					leftArm.yRot = job == MoonfolkJob.SMITH ? 0.3f : 0.45f;
					head.xRot = Math.max(head.xRot, 0.35f);
				}
				default -> {
					// bent over the plants
					rightArm.xRot = -1.0f + Mth.sin(t * 0.11f) * 0.25f;
					leftArm.xRot = -1.0f + Mth.sin(t * 0.11f + 1.7f) * 0.25f;
					rightArm.yRot = -0.25f + Mth.sin(t * 0.07f) * 0.15f;
					leftArm.yRot = 0.25f + Mth.sin(t * 0.07f) * 0.15f;
					head.xRot = Math.max(head.xRot, 0.45f);
				}
			}
		}
	}

	/** The glow, and the eyelids. */
	private static final class Extras extends RenderLayer<MoonfolkEntity, Model> {
		Extras(RenderLayerParent<MoonfolkEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, MoonfolkEntity e, float limb, float amount, float pt, float age, float headYaw,
				float headPitch) {
			if (e.isInvisible()) {
				return;
			}
			getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(texture(name(e) + "_glow"))), 0xF000F0, OverlayTexture.NO_OVERLAY);
			int looks = e.job() == MoonfolkJob.FOLK ? 4 : 2, tone = (Math.floorMod(e.look(), looks) + (e.female() ? 1 : 0)) % 3;
			if (e.action() == MoonfolkEntity.SLEEP || (e.tickCount + e.getId() * 31) % 97 < 4) {
				getParentModel().head.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture("lids_" + tone))), light,
						LivingEntityRenderer.getOverlayCoords(e, 0));
			}
		}
	}
}
