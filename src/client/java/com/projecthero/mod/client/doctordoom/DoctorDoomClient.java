package com.projecthero.mod.client.doctordoom;

import com.projecthero.mod.doctordoom.DoomClockPayload;
import com.projecthero.mod.doctordoom.DoomSkyPayload;
import com.projecthero.mod.doctordoom.entity.DoomEntityTypes;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

/** v0.18.7: Doctor Doom's client side -- renderers (Doom with his cloth cape, Doombots, cores, rifts, shots) and the cracked sky. */
public final class DoctorDoomClient {
	private DoctorDoomClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(DoomEntityTypes.DOCTOR_DOOM, DoctorDoomRenderer::new);
		EntityRendererRegistry.register(DoomEntityTypes.DOOMBOT, DoombotRenderer::new);
		EntityRendererRegistry.register(DoomEntityTypes.CORE, DoomMiscRenderers.Core::new);
		EntityRendererRegistry.register(DoomEntityTypes.RIFT, DoomMiscRenderers.Rift::new);
		EntityRendererRegistry.register(DoomEntityTypes.PROJECTILE, DoomMiscRenderers.Projectile::new);
		ClientPlayNetworking.registerGlobalReceiver(DoomSkyPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> DoomSkyClient.accept(payload)));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			DoomSkyClient.reset();
			DoomClockHud.reset();
		});
		// v0.18.8: the Doomsday Clock HUD and the cutscenes' titles / sky / flashes
		ClientPlayNetworking.registerGlobalReceiver(DoomClockPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> DoomClockHud.accept(payload)));
		HudRenderCallback.EVENT.register(DoomClockHud::render);
		DoomSceneFx.register();
		WorldRenderEvents.AFTER_ENTITIES.register(DoomSkyClient::render);
	}
}
