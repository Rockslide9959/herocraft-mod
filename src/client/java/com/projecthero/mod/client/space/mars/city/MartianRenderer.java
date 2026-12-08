package com.projecthero.mod.client.space.mars.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.mars.city.CityFolk.Job;
import com.projecthero.mod.space.mars.city.MartianEntity;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.2: the Martians: player models (wide for men, slim for women) with skins from {@code scratchpad/v0182/mars_city_skins.js}; their eyes and jewels glow. */
public class MartianRenderer extends LivingEntityRenderer<MartianEntity, MartianRenderer.Model> {
	private final Model wide, slim;

	public MartianRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx, false), 0.45f);
		wide = model;
		slim = new Model(ctx, true);
		addLayer(new Glow(this));
		addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()) {
			@Override
			public void render(PoseStack pose, MultiBufferSource buffers, int light, MartianEntity e, float limb, float amount, float pt, float age, float headYaw, float headPitch) {
				if (e.action() != MartianEntity.SLEEP && e.action() != MartianEntity.CHEER) {
					super.render(pose, buffers, light, e, limb, amount, pt, age, headYaw, headPitch);
				}
			}
		});
	}

	private static String name(MartianEntity e) {
		Job job = e.job();
		if (e.ruler()) {
			return "ruler_m0";
		}
		String kind = job == Job.FOLK && e.age() == 2 ? "old" : job.id();
		int looks = kind.equals("folk") ? 6 : job == Job.FIGHTER ? 3 : 2;
		return kind + (e.female() ? "_f" : "_m") + e.look() % looks;
	}

	private static ResourceLocation texture(String name) {
		return ProjectHeroMod.id("textures/entity/martian/" + name + ".png");
	}

	@Override
	public ResourceLocation getTextureLocation(MartianEntity e) {
		return texture(name(e));
	}

	@Override
	public void render(MartianEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		model = e.female() ? slim : wide;
		super.render(e, yaw, pt, pose, buffers, light);
	}

	@Override
	protected boolean shouldShowName(MartianEntity e) {
		return super.shouldShowName(e) && (e.shouldShowName() || e.hasCustomName() && e == entityRenderDispatcher.crosshairPickEntity);
	}

	@Override
	protected void setupRotations(MartianEntity e, PoseStack pose, float age, float yaw, float pt, float scale) {
		super.setupRotations(e, pose, age, yaw, pt, scale);
		if (e.action() == MartianEntity.SLEEP && e.deathTime == 0) {
			pose.translate(0, 0.16, 1.0 * scale);
			pose.mulPose(Axis.XP.rotationDegrees(-90));
		} else if (e.action() == MartianEntity.SIT) {
			pose.translate(0, -0.62 * scale, 0);
		}
	}

	static final class Model extends PlayerModel<MartianEntity> {
		Model(EntityRendererProvider.Context ctx, boolean slim) {
			super(ctx.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
		}

		@Override
		public void setupAnim(MartianEntity e, float limb, float amount, float age, float headYaw, float headPitch) {
			riding = crouching = false;
			rightArmPose = e.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
			super.setupAnim(e, limb, amount * 0.85f, age, headYaw, headPitch);
			float big = e.age() == 1 ? 1.22f : 1f;
			head.xScale = head.yScale = head.zScale = big;
			float t = age + e.getId() * 13;
			switch (e.action()) {
				case MartianEntity.SIT -> {
					rightLeg.xRot = leftLeg.xRot = -1.45f;
					rightLeg.yRot = 0.16f;
					leftLeg.yRot = -0.16f;
					rightArm.xRot = -0.6f + Mth.sin(t * 0.05f) * 0.03f;
					leftArm.xRot = -0.6f - Mth.sin(t * 0.05f) * 0.03f;
				}
				case MartianEntity.SLEEP -> {
					head.xRot = 0.1f;
					head.yRot = 0.35f;
					rightLeg.xRot = leftLeg.xRot = 0;
					rightArm.xRot = leftArm.xRot = -0.5f + Mth.sin(t * 0.06f) * 0.03f;
					rightArm.yRot = -0.6f;
					leftArm.yRot = 0.6f;
				}
				case MartianEntity.WORK -> work(e.job(), t);
				case MartianEntity.CHEER -> {
					float w = t * 0.35f;
					rightArm.xRot = -2.8f + Mth.sin(w) * 0.35f;
					leftArm.xRot = e.look() % 2 == 0 ? rightArm.xRot : -0.3f;
					rightArm.zRot = 0.2f;
					leftArm.zRot = -0.2f;
				}
				case MartianEntity.SPAR -> {
					// guard, then a cut; partners stand half a beat apart
					float c = (t * 0.028f + (e.getId() & 1) * 0.5f) % 1f, s = c < 0.25f ? Mth.sin(c / 0.25f * Mth.PI) : 0;
					rightArm.xRot = -1.1f - 1.2f * s;
					rightArm.yRot = -0.3f + 0.5f * s;
					leftArm.xRot = -1.0f + 0.2f * Mth.sin(t * 0.09f);
					leftArm.yRot = 0.5f;
					rightLeg.xRot = 0.3f;
					leftLeg.xRot = -0.35f - 0.2f * s;
					body.yRot = 0.15f - 0.3f * s;
				}
				default -> {
					if (e.job().soldier() && amount < 0.1f && e.getMainHandItem().is(net.minecraft.world.item.Items.TRIDENT) && !e.isAggressive()) {
						rightArm.xRot = -0.5f; // at attention, the spear upright
						rightArm.zRot = 0.12f;
					}
				}
			}
			if (e.age() == 2) {
				head.xRot += 0.12f;
			}
			hat.copyFrom(head);
			leftPants.copyFrom(leftLeg);
			rightPants.copyFrom(rightLeg);
			leftSleeve.copyFrom(leftArm);
			rightSleeve.copyFrom(rightArm);
			jacket.copyFrom(body);
		}

		private void work(Job job, float t) {
			if (job == Job.SMITH || job == Job.FARMER) {
				float c = t * (job == Job.SMITH ? 0.05f : 0.032f) % 1f, s = c < 0.7f ? Mth.sin(c / 0.7f * Mth.HALF_PI) : 1 - (c - 0.7f) / 0.3f;
				rightArm.xRot = -0.7f - 1.5f * s;
				rightArm.yRot = -0.2f;
				leftArm.xRot = job == Job.SMITH ? -0.8f : -0.7f - 1.4f * s;
				leftArm.yRot = job == Job.SMITH ? 0.3f : 0.45f;
				head.xRot = Math.max(head.xRot, 0.35f);
			} else {
				rightArm.xRot = -1.0f + Mth.sin(t * 0.11f) * 0.25f;
				leftArm.xRot = -1.0f + Mth.sin(t * 0.11f + 1.7f) * 0.25f;
				rightArm.yRot = -0.25f + Mth.sin(t * 0.07f) * 0.15f;
				leftArm.yRot = 0.25f + Mth.sin(t * 0.07f) * 0.15f;
				head.xRot = Math.max(head.xRot, 0.35f);
			}
		}
	}

	private static final class Glow extends RenderLayer<MartianEntity, Model> {
		Glow(RenderLayerParent<MartianEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, MartianEntity e, float limb, float amount, float pt, float age, float headYaw, float headPitch) {
			if (!e.isInvisible() && e.action() != MartianEntity.SLEEP) {
				getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(texture(name(e) + "_glow"))), 0xF000F0, OverlayTexture.NO_OVERLAY);
			}
		}
	}
}
