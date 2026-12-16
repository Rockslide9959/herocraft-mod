package com.projecthero.mod.client.hellgate;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.syndicate.SyndicateRenderer;
import com.projecthero.mod.hellgate.HellGateEntityTypes;
import com.projecthero.mod.hellgate.block.HellGateBlocks;
import com.projecthero.mod.hellgate.entity.HellMob;
import com.projecthero.mod.hellgate.entity.MephistoBoss;
import com.projecthero.mod.syndicate.entity.SyndicateCriminal;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.7: the Hell Gate's client side. Demons, brutes and the damned are drawn by the Syndicate player-model renderer in their
 * own skins ({@code textures/entity/hellgate/}); Mephisto through GeckoLib (eyes, runes, the hellfire orb and, in his true form,
 * the cracks in his skin glow via the {@code _glowmask} textures). Cut-out layers for the see-through blocks. No client state.
 */
public final class HellGateClient {
	private HellGateClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(HellGateEntityTypes.DEMON, HellMobRenderer::new);
		EntityRendererRegistry.register(HellGateEntityTypes.DAMNED, HellMobRenderer::new);
		EntityRendererRegistry.register(HellGateEntityTypes.MEPHISTO, MephistoRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), HellGateBlocks.CONTRACT, HellGateBlocks.BRITTLE_BASALT, HellGateBlocks.VAULT_SEAL,
				HellGateBlocks.ANCHOR);
	}

	/** The Syndicate player-model renderer with the hell skin. */
	public static final class HellMobRenderer extends SyndicateRenderer {
		public HellMobRenderer(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public ResourceLocation getTextureLocation(SyndicateCriminal entity) {
			return entity instanceof HellMob h ? h.hellSkin().texture() : super.getTextureLocation(entity);
		}
	}

	/** Mephisto: the geo model is authored at his full 3.4 blocks. */
	public static final class MephistoRenderer extends GeoEntityRenderer<MephistoBoss> {
		public MephistoRenderer(EntityRendererProvider.Context context) {
			super(context, new MephistoModel());
			this.shadowRadius = 0.9f;
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		protected float getDeathMaxRotation(MephistoBoss animatable) {
			return 0.0f; // the death clip sinks him instead
		}
	}

	static final class MephistoModel extends GeoModel<MephistoBoss> {
		private static final ResourceLocation MODEL = ProjectHeroMod.id("geo/mephisto.geo.json");
		private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/mephisto.png");
		private static final ResourceLocation TEXTURE_TRUE = ProjectHeroMod.id("textures/entity/mephisto_true.png");
		private static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/mephisto.animation.json");

		@Override
		public ResourceLocation getModelResource(MephistoBoss animatable) {
			return MODEL;
		}

		@Override
		public ResourceLocation getTextureResource(MephistoBoss animatable) {
			return animatable.phase() >= 2 ? TEXTURE_TRUE : TEXTURE;
		}

		@Override
		public ResourceLocation getAnimationResource(MephistoBoss animatable) {
			return ANIMATION;
		}
	}
}
