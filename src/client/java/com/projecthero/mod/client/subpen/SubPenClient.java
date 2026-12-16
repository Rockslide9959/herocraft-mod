package com.projecthero.mod.client.subpen;

import com.projecthero.mod.client.syndicate.SyndicateRenderer;
import com.projecthero.mod.subpen.SubPenEntityTypes;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/**
 * v0.18.7: the Sunken Submarine Pen's client side -- the mercenaries and Commander Varga are drawn by the Syndicate
 * player-model renderer in their own skins; the drowned sailors by {@link DrownedSailorRenderer}. No client state.
 */
public final class SubPenClient {
	private SubPenClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(SubPenEntityTypes.SALVAGE_MERC, SyndicateRenderer::new);
		EntityRendererRegistry.register(SubPenEntityTypes.SALVAGE_GUNNER, SyndicateRenderer::new);
		EntityRendererRegistry.register(SubPenEntityTypes.SUB_COMMANDER, SyndicateRenderer::new);
		EntityRendererRegistry.register(SubPenEntityTypes.DROWNED_SAILOR, DrownedSailorRenderer::new);
	}
}
