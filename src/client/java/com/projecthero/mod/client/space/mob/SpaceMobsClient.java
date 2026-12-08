package com.projecthero.mod.client.space.mob;

import com.projecthero.mod.space.mob.SpaceMobs;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** v0.17.7 space phase 3: the space mobs', the bolts' and the Ares Colossus's renderers. */
public final class SpaceMobsClient {
	private SpaceMobsClient() {
	}

	public static void initialize() {
		MoonMobMeshes.initialize();
		EntityRendererRegistry.register(SpaceMobs.LUNAR_SENTINEL, ctx -> new SpaceMobRenderer(ctx, "lunar_sentinel", MoonMobMeshes.layer("lunar_sentinel")));
		EntityRendererRegistry.register(SpaceMobs.MARTIAN_RAIDER, ctx -> new SpaceMobRenderer(ctx, "martian_raider"));
		EntityRendererRegistry.register(SpaceMobs.CRYO_STALKER, ctx -> new SpaceMobRenderer(ctx, "cryo_stalker"));
		EntityRendererRegistry.register(SpaceMobs.SPACE_PIRATE, ctx -> new SpaceMobRenderer(ctx, "space_pirate"));
		EntityRendererRegistry.register(SpaceMobs.LOST_ASTRONAUT, ctx -> new MoonMobRenderer(ctx, "lost_astronaut"));
		EntityRendererRegistry.register(SpaceMobs.DUST_LURKER, ctx -> new MoonMobRenderer(ctx, "dust_lurker"));
		EntityRendererRegistry.register(SpaceMobs.HOLLOW, ctx -> new MoonMobRenderer(ctx, "hollow"));
		EntityRendererRegistry.register(SpaceMobs.SPACE_BOLT, SpaceBoltRenderer::new);
		EntityRendererRegistry.register(SpaceMobs.ARES_COLOSSUS, AresColossusRenderer::new);
	}
}
