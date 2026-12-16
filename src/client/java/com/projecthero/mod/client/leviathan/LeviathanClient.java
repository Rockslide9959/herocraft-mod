package com.projecthero.mod.client.leviathan;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.syndicate.SyndicateRenderer;
import com.projecthero.mod.leviathan.LeviathanEntityTypes;
import com.projecthero.mod.leviathan.block.LeviathanBlocks;
import com.projecthero.mod.leviathan.entity.BoneLeviathanBoss;
import com.projecthero.mod.leviathan.entity.DrownedCultist;
import com.projecthero.mod.syndicate.entity.SyndicateCriminal;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.7: Leviathan's Graveyard's client side. The drowned cultists are drawn by the Syndicate player-model renderer in
 * their own skins ({@code textures/entity/leviathan/}); the Bone Leviathan through GeckoLib (its eye fires, heart and
 * rune scars glow via the {@code _glowmask} twins; the heart burns red once it wakes); bone spears as big thrown bones.
 * Cut-out layer for the Glow Node. No client state.
 */
public final class LeviathanClient {
	private LeviathanClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(LeviathanEntityTypes.CULTIST, CultistRenderer::new);
		EntityRendererRegistry.register(LeviathanEntityTypes.BONE_LEVIATHAN, LeviathanRenderer::new);
		EntityRendererRegistry.register(LeviathanEntityTypes.BONE_SPEAR, ctx -> new ThrownItemRenderer<>(ctx, 1.6f, false));
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), LeviathanBlocks.GLOW_NODE);
	}

	/** The Syndicate player-model renderer with the cultist's skin. */
	public static final class CultistRenderer extends SyndicateRenderer {
		public CultistRenderer(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public ResourceLocation getTextureLocation(SyndicateCriminal entity) {
			return entity instanceof DrownedCultist c ? c.texture() : super.getTextureLocation(entity);
		}
	}

	/** The Bone Leviathan: the geo model is authored at full size (about 10 blocks from the pool to the crown of its skull). */
	public static final class LeviathanRenderer extends GeoEntityRenderer<BoneLeviathanBoss> {
		public LeviathanRenderer(EntityRendererProvider.Context context) {
			super(context, new LeviathanModel());
			this.shadowRadius = 2.0f;
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		protected float getDeathMaxRotation(BoneLeviathanBoss animatable) {
			return 0.0f; // the death clip sinks it into the pool instead
		}
	}

	static final class LeviathanModel extends GeoModel<BoneLeviathanBoss> {
		private static final ResourceLocation MODEL = ProjectHeroMod.id("geo/bone_leviathan.geo.json");
		private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/bone_leviathan.png");
		private static final ResourceLocation TEXTURE_RAGE = ProjectHeroMod.id("textures/entity/bone_leviathan_heart.png");
		private static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/bone_leviathan.animation.json");

		@Override
		public ResourceLocation getModelResource(BoneLeviathanBoss animatable) {
			return MODEL;
		}

		@Override
		public ResourceLocation getTextureResource(BoneLeviathanBoss animatable) {
			return animatable.heartAwake() ? TEXTURE_RAGE : TEXTURE;
		}

		@Override
		public ResourceLocation getAnimationResource(BoneLeviathanBoss animatable) {
			return ANIMATION;
		}
	}
}
