package com.projecthero.mod.client.atlantis;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.atlantis.AtlantisEntityTypes;
import com.projecthero.mod.atlantis.block.AtlantisBlocks;
import com.projecthero.mod.atlantis.entity.AtlanteanSoldier;
import com.projecthero.mod.atlantis.entity.CharybdisBoss;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.7: the Sunken City's client side. Atlantean soldiers are drawn with the player model in their own skins
 * ({@code textures/entity/atlantis/}), raising the trident to throw like a drowned and tilting into a swim; Charybdis
 * through GeckoLib (its eyes, crest and tail lights glow via {@code charybdis_glowmask.png}; red-eyed {@code charybdis_enraged}
 * in phase 2). Cut-out layers for the see-through blocks. No client state.
 */
public final class AtlantisClient {
	private AtlantisClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(AtlantisEntityTypes.SOLDIER, SoldierRenderer::new);
		EntityRendererRegistry.register(AtlantisEntityTypes.CHARYBDIS, CharybdisRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), AtlantisBlocks.CONCH_SWITCH, AtlantisBlocks.FLOOD_SLUICE);
	}

	/** The player model with the drowned's trident-throw arm. */
	public static final class SoldierModel extends PlayerModel<AtlanteanSoldier> {
		public SoldierModel(ModelPart root) {
			super(root, false);
		}

		@Override
		public void prepareMobModel(AtlanteanSoldier entity, float limbSwing, float limbSwingAmount, float partialTick) {
			this.rightArmPose = HumanoidModel.ArmPose.EMPTY;
			this.leftArmPose = HumanoidModel.ArmPose.EMPTY;
			if (entity.getMainHandItem().is(Items.TRIDENT)) {
				HumanoidModel.ArmPose pose = entity.isAggressive() ? HumanoidModel.ArmPose.THROW_SPEAR : HumanoidModel.ArmPose.ITEM;
				if (entity.getMainArm() == HumanoidArm.RIGHT) {
					this.rightArmPose = pose;
				} else {
					this.leftArmPose = pose;
				}
			}
			super.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
		}
	}

	public static final class SoldierRenderer extends HumanoidMobRenderer<AtlanteanSoldier, SoldierModel> {
		public SoldierRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new SoldierModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
		}

		@Override
		public ResourceLocation getTextureLocation(AtlanteanSoldier entity) {
			return entity.skin().texture();
		}

		@Override
		protected void scale(AtlanteanSoldier entity, PoseStack pose, float partialTick) {
			float s = entity.captain() ? 1.0625f : 0.9375f; // the player model is drawn at 15/16 like a player
			pose.scale(s, s, s);
		}

		@Override
		protected void setupRotations(AtlanteanSoldier entity, PoseStack pose, float bob, float yBodyRot, float partialTick, float scale) {
			super.setupRotations(entity, pose, bob, yBodyRot, partialTick, scale);
			float swim = entity.getSwimAmount(partialTick);
			if (swim > 0.0f) {
				float tilt = Mth.lerp(swim, 0.0f, -10.0f - entity.getXRot());
				pose.rotateAround(Axis.XP.rotationDegrees(tilt), 0.0f, entity.getBbHeight() / 2.0f / scale, 0.0f);
			}
		}
	}

	/** Charybdis: the geo model is authored at full size (about 6.5 blocks nose to tail). */
	public static final class CharybdisRenderer extends GeoEntityRenderer<CharybdisBoss> {
		public CharybdisRenderer(EntityRendererProvider.Context context) {
			super(context, new CharybdisModel());
			this.shadowRadius = 1.2f;
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		protected float getDeathMaxRotation(CharybdisBoss animatable) {
			return 0.0f; // the death clip rolls it over instead
		}
	}

	static final class CharybdisModel extends GeoModel<CharybdisBoss> {
		private static final ResourceLocation MODEL = ProjectHeroMod.id("geo/charybdis.geo.json");
		private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/charybdis.png");
		private static final ResourceLocation TEXTURE_ENRAGED = ProjectHeroMod.id("textures/entity/charybdis_enraged.png");
		private static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/charybdis.animation.json");

		@Override
		public ResourceLocation getModelResource(CharybdisBoss animatable) {
			return MODEL;
		}

		@Override
		public ResourceLocation getTextureResource(CharybdisBoss animatable) {
			return animatable.enraged() ? TEXTURE_ENRAGED : TEXTURE;
		}

		@Override
		public ResourceLocation getAnimationResource(CharybdisBoss animatable) {
			return ANIMATION;
		}
	}
}
