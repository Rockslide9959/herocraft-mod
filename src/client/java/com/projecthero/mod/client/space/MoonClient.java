package com.projecthero.mod.client.space;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * v0.18.2 Moon update, client side: the new blocks' render layers, and {@link #sun}: the sun sinks behind the ridge (fades out of the
 * sky) while you stand in the Shadow Craters, where no sunlight reaches the ground.
 */
public final class MoonClient {
	private static float shade, oldShade;

	private MoonClient() {
	}

	static void initialize() {
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), SpaceBlocks.BLUE_MOON_CRYSTAL_CLUSTER, SpaceBlocks.MOON_GLASS_SHARDS);
		BlockRenderLayerMap.INSTANCE.putBlock(SpaceBlocks.MOON_GLASS, RenderType.translucent());
		ClientTickEvents.END_CLIENT_TICK.register(MoonClient::tick);
	}

	private static void tick(Minecraft mc) {
		oldShade = shade;
		if (mc.level == null || mc.player == null || mc.level.dimension() != SpaceDimensions.MOON) {
			shade = oldShade = 0;
			return;
		}
		BlockPos at = BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition());
		boolean in = at.getY() < PlanetTerrain.VEIL_Y
				&& mc.level.getBiome(at).unwrapKey().map(k -> k.location().getPath().equals("moon_shadow")).orElse(false);
		shade = Mth.clamp(shade + (in ? 0.04f : -0.04f), 0f, 1f);
	}

	/** How much of the sun shows in the Moon's sky (1 = all of it, 0 = deep in the Shadow Craters). */
	static float sun(float partialTick) {
		return 1f - Mth.lerp(partialTick, oldShade, shade);
	}
}
