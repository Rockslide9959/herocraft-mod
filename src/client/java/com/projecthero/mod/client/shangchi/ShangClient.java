package com.projecthero.mod.client.shangchi;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.11 Shang-Chi: the client side, called once from {@code ProjectHeroModClient}. */
public final class ShangClient {
	private ShangClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer r) {
				helper.register(new RingLayer(r));
			}
		});
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.shangchi.temple.RingTempleWorldgen.MASTER, TempleMasterRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.shangchi.dojo.Dojo.ARTIST,
				c -> new KungFuFoeRenderer<>(c, com.projecthero.mod.ProjectHeroMod.id("textures/entity/shangchi/martial_artist.png")));
		WorldRenderEvents.START.register(RingWorld::start);
		WorldRenderEvents.AFTER_ENTITIES.register(RingWorld::render);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.shangchi.network.ShangFlashPayload.TYPE,
				(m, c) -> c.client().execute(() -> RingFire.impact(new net.minecraft.world.phys.Vec3(m.x(), m.y(), m.z()), RingInk.of(m.colour()), net.minecraft.util.Mth.clamp(m.power(), 0, 1.6f))));
		HudRenderCallback.EVENT.register(ShangHud::render);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			ShangClock.tick();
			if (mc.level != null && !mc.isPaused()) {
				RingFlight.tick(mc.level);
				if (mc.player != null) {
					com.projecthero.mod.shangchi.temple.TempleMaster.carry(mc.player);
				}
				MasterCourt.tick(mc.level);
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			RingFlight.clear();
			ShangPose.clear();
			ShangMoveClient.clear();
		});
	}
}
