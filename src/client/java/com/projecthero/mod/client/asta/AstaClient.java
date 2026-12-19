package com.projecthero.mod.client.asta;

import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.network.AstaActionPayload;
import com.projecthero.mod.client.ModKeyBindings;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

/**
 * v0.18.7 Asta's client side: the HUD, H (tap: the next unlocked form; hold: the form wheel -- H stays the selector only; Shift+H is the
 * usual power wheel), the renderers (tower mobs, the Devil, the Devil Union body, horns / wings / the grimoire at his hip).
 */
public final class AstaClient {
	private static final int HOLD_TICKS = 6;
	private static int hTicks = -1;

	private AstaClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(AstaHud::render);
		AstaSceneFx.initialize(); // v0.18.8 the awakening and Union cutscenes
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(AstaOrbRenderer::render); // v0.18.10 the orb
		ClientTickEvents.END_CLIENT_TICK.register(AstaClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> hTicks = -1);
		AstaRenderers.initialize();
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || hTicks < 0) {
			return;
		}
		if (mc.screen != null || !Asta.hasPower(p)) {
			hTicks = -1;
		} else if (!ModKeyBindings.POWER_SELECT.isDown()) {
			hTicks = -1;
			send(AstaActionPayload.Action.NEXT_FORM, 0);
		} else if (++hTicks >= HOLD_TICKS) {
			hTicks = -1;
			mc.setScreen(new AstaFormWheelScreen());
		}
	}

	static void send(AstaActionPayload.Action action, int arg) {
		ClientPlayNetworking.send(new AstaActionPayload(action, arg));
	}

	/** Plain H is Asta's form selector; Shift+H stays the power wheel. */
	public static boolean ownsH(LocalPlayer player) {
		return player != null && Asta.hasPower(player) && !Screen.hasShiftDown();
	}

	public static void pressH() {
		hTicks = 0;
	}
}
