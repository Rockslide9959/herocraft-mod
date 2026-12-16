package com.projecthero.mod.client.prison;

import com.projecthero.mod.prison.PrisonBlocks;
import com.projecthero.mod.prison.PrisonEntities;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.renderer.RenderType;

/** v0.18.7: the Supervillain Prison's client side -- player-model renderers for the inmates, guards and villains. */
public final class PrisonClient {
	private PrisonClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(PrisonEntities.INMATE, PrisonMobRenderer::new);
		EntityRendererRegistry.register(PrisonEntities.GUARD, PrisonMobRenderer::new);
		EntityRendererRegistry.register(PrisonEntities.IRONJAW, ctx -> new PrisonBossRenderer<>(ctx, "ironjaw", 0.8f, PrisonBossRenderer::ironjaw));
		EntityRendererRegistry.register(PrisonEntities.LIVEWIRE, ctx -> new PrisonBossRenderer<>(ctx, "livewire", 0.5f, PrisonBossRenderer::livewire));
		EntityRendererRegistry.register(PrisonEntities.MESMERA, ctx -> new PrisonBossRenderer<>(ctx, "mesmera", 0.5f, PrisonBossRenderer::mesmera));
		EntityRendererRegistry.register(PrisonEntities.SUBJECT_ZERO,
				ctx -> new PrisonBossRenderer<>(ctx, "subject_zero", 1.1f, PrisonBossRenderer::subjectZero));
		BlockRenderLayerMap.INSTANCE.putBlock(PrisonBlocks.RUSTED_GRATE, RenderType.cutout());
	}
}
