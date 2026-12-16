package com.projecthero.mod.client.ghostgalleon;

import com.projecthero.mod.ghostgalleon.GalleonBlocks;
import com.projecthero.mod.ghostgalleon.GalleonEntityTypes;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.RenderType;

/** v0.18.7 Ghost Galleon client: the ghosts on the player model ({@link GhostRenderer}) and the portcullis on the cutout layer. No state. */
public final class GhostGalleonClient {
	private GhostGalleonClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(GalleonEntityTypes.GHOST_PIRATE, GhostRenderer::new);
		EntityRendererRegistry.register(GalleonEntityTypes.GHOST_CAPTAIN, GhostRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(GalleonBlocks.BARNACLED_GATE, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(GalleonBlocks.LOOSE_CANNON, RenderType.cutout());
	}
}
