package com.projecthero.mod.client.space.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.mob.CryoStalkerEntity;
import com.projecthero.mod.space.mob.SpaceHostile;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.17.7 space phase 3: draws a space mob on the player model in its own skin ({@code textures/entity/space/<name>.png}, painted by
 * {@code scratchpad/space_v0177_phase3_assets.js}) with a full-bright glow layer ({@code <name>_glow.png}: visors, eyes, lamps,
 * crystals, jetpack nozzles). A ranged mob that is aiming raises its arm; a camouflaged Cryo Stalker is drawn translucent like an
 * invisible mob (its glow switched off).
 */
public class SpaceMobRenderer extends HumanoidMobRenderer<SpaceHostile, PlayerModel<SpaceHostile>> {
	private final ResourceLocation skin;
	private final ResourceLocation glow;

	public SpaceMobRenderer(EntityRendererProvider.Context ctx, String name) {
		this(ctx, name, ModelLayers.PLAYER);
	}

	/** On a player model with extra parts ({@link MoonMobMeshes}). */
	public SpaceMobRenderer(EntityRendererProvider.Context ctx, String name, ModelLayerLocation layer) {
		super(ctx, new PlayerModel<>(ctx.bakeLayer(layer), false), 0.5f);
		this.skin = ProjectHeroMod.id("textures/entity/space/" + name + ".png");
		this.glow = ProjectHeroMod.id("textures/entity/space/" + name + "_glow.png");
		addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
				new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager()));
		addLayer(new GlowLayer<>(this, glow));
	}

	@Override
	public void render(SpaceHostile entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		HumanoidModel.ArmPose arm = entity.action() == SpaceHostile.ACTION_AIM ? HumanoidModel.ArmPose.BOW_AND_ARROW : HumanoidModel.ArmPose.EMPTY;
		model.rightArmPose = arm;
		model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
		super.render(entity, yaw, partialTick, pose, buffers, light);
	}

	@Override
	protected boolean isBodyVisible(SpaceHostile entity) {
		if (entity instanceof CryoStalkerEntity s && s.camouflaged()) {
			return false; // drawn translucent, as vanilla draws an invisible mob to a spectator
		}
		return super.isBodyVisible(entity);
	}

	@Override
	protected void scale(SpaceHostile entity, PoseStack pose, float partialTick) {
		super.scale(entity, pose, partialTick);
		pose.scale(0.9375f, 0.9375f, 0.9375f); // the player renderer's own shoulder scale
		if (entity instanceof CryoStalkerEntity) {
			pose.scale(1.04f, 1.04f, 1.04f);
		}
	}

	@Override
	public ResourceLocation getTextureLocation(SpaceHostile entity) {
		return skin;
	}

	/** The skin's emissive parts, full-bright. */
	static final class GlowLayer<M extends PlayerModel<SpaceHostile>> extends RenderLayer<SpaceHostile, M> {
		private final ResourceLocation glow;

		GlowLayer(RenderLayerParent<SpaceHostile, M> parent, ResourceLocation glow) {
			super(parent);
			this.glow = glow;
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, SpaceHostile e, float limb, float limbAmount, float partialTick,
				float age, float headYaw, float headPitch) {
			if (e.isInvisible() || (e instanceof CryoStalkerEntity s && s.camouflaged())) {
				return;
			}
			getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(glow)), 0xF000F0, OverlayTexture.NO_OVERLAY);
		}
	}
}
