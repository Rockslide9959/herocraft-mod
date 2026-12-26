package com.projecthero.mod.client.viltrumitepower;

import com.projecthero.mod.viltrumitepower.ViltrumitePower;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.CameraType;

/** v0.18.11 the Viltrumite power: the client side, called once from {@code ProjectHeroModClient}. */
public final class VpClient {
	/** The view he had before the awakening showed him from outside. */
	private static CameraType before;

	private VpClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(VpHud::render);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.level == null || mc.player == null || mc.isPaused()) {
				return;
			}
			VpPose.tick(mc.level);
			boolean awakening = ViltrumitePower.awakening(mc.player);
			if (awakening && before == null) {
				before = mc.options.getCameraType();
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			} else if (!awakening && before != null) {
				mc.options.setCameraType(before);
				before = null;
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
			VpPose.clear();
			if (before != null) {
				mc.options.setCameraType(before);
				before = null;
			}
		});
	}
}
