package com.projecthero.mod.client.asta;

import com.projecthero.mod.asta.AstaItems;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.7 Asta: every renderer and render layer, registered once from {@link AstaClient#initialize}. */
public final class AstaRenderers {
	private AstaRenderers() {
	}

	static void initialize() {
		EntityRendererRegistry.register(AstaItems.FALLEN_MAGE, ctx -> new TowerMageRenderer<>(ctx, TowerMageRenderer::mageSkin));
		EntityRendererRegistry.register(AstaItems.ARCHIVIST, ctx -> new TowerMageRenderer<>(ctx, e -> TowerMageRenderer.ARCHIVIST));
		EntityRendererRegistry.register(AstaItems.CURSED_GRIMOIRE, CursedGrimoireRenderer::new);
		EntityRendererRegistry.register(AstaItems.GRIMOIRE_DEVIL, GrimoireDevilRenderer::new);
		EntityRendererRegistry.register(AstaItems.SPELL, ctx -> new ThrownItemRenderer<>(ctx, 0.6f, true));
		EntityRendererRegistry.register(AstaItems.SLASH, AstaSlashRenderer::new); // v0.18.7 rework
		BlockRenderLayerMap.INSTANCE.putBlock(AstaItems.GRIMOIRE_ALTAR, RenderType.cutout());
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new AstaLayer(playerRenderer));
			}
		});
	}
}
