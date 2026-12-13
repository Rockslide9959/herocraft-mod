package com.projecthero.mod.client.space.viltrum;

import com.projecthero.mod.space.viltrum.ViltrumNet;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

/** v0.18.7 Planet Viltrum, client side: the Star Chart hologram, the sky and the haze. */
public final class ViltrumClient {
	private ViltrumClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(ViltrumNet.ChartPayload.TYPE, (p, ctx) -> ViltrumChartHud.play(p));
		HudRenderCallback.EVENT.register(ViltrumChartHud::render);
	}
}
