package com.projecthero.mod.client.alarm;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.alarm.block.AlarmBlocks;
import com.projecthero.mod.alarm.network.SniperLaserPayload;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

/**
 * Client side of the guard roles: the Snipers' laser sight lines the server last sent, plus the still Security Camera
 * prop's renderer. v0.18.7: the alarm HUD eye and "?" / "!" marks are gone with the alarm. Client-only statics (entity
 * ids, never entities), cleared on disconnect and after 2 s of silence.
 */
public final class AlarmClient {
	private static final List<int[]> LASERS = new ArrayList<>();
	private static int staleTicks;

	private AlarmClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(SniperLaserPayload.TYPE, (payload, context) -> receive(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (!LASERS.isEmpty() && ++staleTicks > 40) {
				clear();
			}
		});
		WorldRenderEvents.AFTER_ENTITIES.register(AlarmWorldRender::render);
		BlockEntityRenderers.register(AlarmBlocks.CAMERA_BE, SecurityCameraRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(AlarmBlocks.CAMERA, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(AlarmBlocks.LASER, RenderType.cutout());
	}

	static void receive(SniperLaserPayload p) {
		staleTicks = 0;
		LASERS.clear();
		List<Integer> l = p.lasers();
		for (int i = 0; i + 2 < l.size(); i += 3) {
			LASERS.add(new int[] { l.get(i), l.get(i + 1), l.get(i + 2) });
		}
	}

	static void clear() {
		LASERS.clear();
		staleTicks = 0;
	}

	/** {sniperId, targetId, bright} triples. */
	public static List<int[]> lasers() {
		return LASERS;
	}
}
