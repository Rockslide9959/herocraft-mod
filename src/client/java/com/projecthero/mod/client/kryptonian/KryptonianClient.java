package com.projecthero.mod.client.kryptonian;

import com.projecthero.mod.client.render.FlowingCapeLayer;
import com.projecthero.mod.kryptonian.item.KryptonianItems;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

/**
 * v0.14.8: the Kryptonian's client registration -- the HUD, the heat-vision beams and the falling meteor; v0.14.9 the
 * Superman Suit's cape layer (v0.14.21: on the shared {@link FlowingCapeLayer}).
 */
public final class KryptonianClient {
	private KryptonianClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(KryptonianHud::render);
		KryptonianBeamRenderer.init();
		// v0.18.11: the sprint-flight and held-move blends, for every player in view
		ClientTickEvents.END_CLIENT_TICK.register(client -> KryptonianPose.clientTick(client.level));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(KryptonianPose::clear));
		EntityRendererRegistry.register(KryptonianItems.METEOR, KryptoniteMeteorRenderer::new);
		EntityRendererRegistry.register(KryptonianItems.CHUNK, com.projecthero.mod.client.hulk.HulkBoulderRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) {
				helper.register(new KryptonianSunLayer(pr));
			}
		});
		// v0.14.9: the Superman Suit's cloth cape
		FlowingCapeLayer.register(SupermanCapeLayer::new);
	}
}
