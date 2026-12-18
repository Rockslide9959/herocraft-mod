package com.projecthero.mod.client.hellgate;

import com.projecthero.mod.client.syndicate.SyndicateRenderer;
import com.projecthero.mod.hellgate.HellGateEntityTypes;
import com.projecthero.mod.hellgate.block.HellGateBlocks;
import com.projecthero.mod.hellgate.entity.HellMob;
import com.projecthero.mod.syndicate.entity.SyndicateCriminal;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7: the Hell Gate's client side. Demons, brutes and the damned are drawn by the Syndicate player-model renderer in their
 * own skins ({@code textures/entity/hellgate/}); Mephisto too, scaled up as a boss, with a cloak and high collar
 * ({@link MephistoRenderer}). Cut-out layers for the see-through blocks. No client state.
 */
public final class HellGateClient {
	private HellGateClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(HellGateEntityTypes.DEMON, HellMobRenderer::new);
		EntityRendererRegistry.register(HellGateEntityTypes.DAMNED, HellMobRenderer::new);
		MephistoRenderer.registerLayers();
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
}
