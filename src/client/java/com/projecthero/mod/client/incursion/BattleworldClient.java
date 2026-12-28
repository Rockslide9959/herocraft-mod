package com.projecthero.mod.client.incursion;

import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.incursion.battleworld.BattleworldBlocks;
import com.projecthero.mod.incursion.battleworld.BattleworldItems;
import com.projecthero.mod.incursion.battleworld.CampNet;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Block;

/** v0.18.11: what a player sees of Battleworld outside its scenes: its sky, its armies, the camp's screen. */
final class BattleworldClient {
	private BattleworldClient() {
	}

	static void initialize() {
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(BattleworldFx::remember);
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g, d) -> BattleworldFx.between(g));
		EntityRendererRegistry.register(BattleworldItems.SOLDIER, WarSoldierRenderer::new);
		EntityRendererRegistry.register(BattleworldItems.LOAD, LoadRenderer::new);
		for (Block b : new Block[] { BattleworldBlocks.PIT_BELL, BattleworldBlocks.LOCK, BattleworldBlocks.WAR_TABLE, BattleworldBlocks.CATAPULT }) {
			BlockRenderLayerMap.INSTANCE.putBlock(b, RenderType.cutout());
		}
		ClientPlayNetworking.registerGlobalReceiver(CampNet.Camp.TYPE, (c, ctx) -> ctx.client().execute(() -> {
			Minecraft mc = ctx.client();
			if (mc.screen instanceof CampScreen s) {
				s.now(c);
			} else if (c.open() && !CinematicClient.active()) {
				mc.setScreen(new CampScreen(c));
			}
		}));
		Hex sky = new Hex();
		WorldRenderEvents.AFTER_ENTITIES.register(ctx -> BattleworldFx.battleSky(ctx, sky, BattleworldFx.falling(CinematicClient.mine(), ctx.tickCounter().getGameTimeDeltaPartialTick(false))));
	}
}
