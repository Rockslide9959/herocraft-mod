package com.projecthero.mod.client.kree;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import com.projecthero.mod.kree.KreeEntityTypes;
import com.projecthero.mod.kree.block.KreeBlocks;
import com.projecthero.mod.kree.entity.KreeCommanderBoss;
import com.projecthero.mod.kree.entity.KreeSoldier;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.7: the Kree Warship's client side. The soldiers are drawn on the player model in their own skins
 * ({@code textures/entity/kree/}) with a full-bright glow layer (visors, armour seams); a rifleman aiming raises his rifle.
 * Commander Kal-Vorr through GeckoLib (his visor, hammer head and sigil glow via {@code kree_commander_glowmask.png}), with
 * his Nega-Beam drawn by the shared beam look ({@link EyeBeamFx}) in Kree green-gold -- hidden while {@link BeamClashClient}
 * draws a clash instead. The energy shields draw translucent. No client state.
 */
public final class KreeClient {
	/** The Nega-Beam's look: green-gold haze to a white-hot core, electric sparks. */
	public static final EyeBeamFx.Style NEGA_BEAM = new EyeBeamFx.Style(0x4CC81E, 0x8CFF3A, 0xD6FF8C, 0xFFFFF0, 0.16f, 0.05f,
			new DustParticleOptions(new Vector3f(0.6f, 1f, 0.3f), 0.9f), net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, 3f, 4f);

	private KreeClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(KreeEntityTypes.SOLDIER, SoldierRenderer::new);
		EntityRendererRegistry.register(KreeEntityTypes.COMMANDER, CommanderRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(KreeBlocks.ENERGY_SHIELD, RenderType.translucent());
	}

	/** A Kree soldier on the player model, skin + glow. */
	public static final class SoldierRenderer extends HumanoidMobRenderer<KreeSoldier, PlayerModel<KreeSoldier>> {
		public SoldierRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
			addLayer(new GlowLayer(this));
		}

		@Override
		public void render(KreeSoldier entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
			boolean aim = entity.action() == KreeSoldier.ACTION_AIM;
			model.rightArmPose = aim ? HumanoidModel.ArmPose.BOW_AND_ARROW : HumanoidModel.ArmPose.ITEM;
			model.leftArmPose = entity.role() == KreeSoldier.Role.SHIELD ? HumanoidModel.ArmPose.BLOCK : HumanoidModel.ArmPose.EMPTY;
			super.render(entity, yaw, partialTick, pose, buffers, light);
		}

		@Override
		protected void scale(KreeSoldier entity, PoseStack pose, float partialTick) {
			super.scale(entity, pose, partialTick);
			pose.scale(0.9375f, 0.9375f, 0.9375f);
		}

		@Override
		public ResourceLocation getTextureLocation(KreeSoldier entity) {
			return entity.skin().texture();
		}
	}

	static final class GlowLayer extends RenderLayer<KreeSoldier, PlayerModel<KreeSoldier>> {
		GlowLayer(RenderLayerParent<KreeSoldier, PlayerModel<KreeSoldier>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, KreeSoldier e, float limb, float limbAmount, float partialTick,
				float age, float headYaw, float headPitch) {
			if (e.isInvisible()) {
				return;
			}
			getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(e.skin().glow())), 0xF000F0, OverlayTexture.NO_OVERLAY);
		}
	}

	/** Commander Kal-Vorr: the geo model is authored at his full 2.9 blocks. */
	public static final class CommanderRenderer extends GeoEntityRenderer<KreeCommanderBoss> {
		public CommanderRenderer(EntityRendererProvider.Context context) {
			super(context, new CommanderModel());
			this.shadowRadius = 0.9f;
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		public void render(KreeCommanderBoss e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
			super.render(e, yaw, partialTick, pose, buffers, light);
			if (e.beamLive() && !BeamClashClient.hides(e)) {
				Vec3 end = e.beamEnd();
				Vec3 from = e.beamOrigin(partialTick);
				if (end.distanceToSqr(from) > 0.25) {
					EyeBeamFx.twinAt(from, end, NEGA_BEAM, 3.2f, 1f);
				}
			}
		}

		@Override
		protected float getDeathMaxRotation(KreeCommanderBoss animatable) {
			return 0.0f; // the death clip collapses him instead
		}
	}

	static final class CommanderModel extends GeoModel<KreeCommanderBoss> {
		private static final ResourceLocation MODEL = ProjectHeroMod.id("geo/kree_commander.geo.json");
		private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/kree_commander.png");
		private static final ResourceLocation TEXTURE_SURGE = ProjectHeroMod.id("textures/entity/kree_commander_surge.png");
		private static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/kree_commander.animation.json");

		@Override
		public ResourceLocation getModelResource(KreeCommanderBoss animatable) {
			return MODEL;
		}

		@Override
		public ResourceLocation getTextureResource(KreeCommanderBoss animatable) {
			return animatable.phase() >= 2 ? TEXTURE_SURGE : TEXTURE;
		}

		@Override
		public ResourceLocation getAnimationResource(KreeCommanderBoss animatable) {
			return ANIMATION;
		}
	}
}
