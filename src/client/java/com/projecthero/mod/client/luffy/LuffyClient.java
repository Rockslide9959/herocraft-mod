package com.projecthero.mod.client.luffy;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyGear;
import com.projecthero.mod.luffy.network.LuffyActionPayload;
import com.projecthero.mod.luffy.network.LuffyFxPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.18.7 Luffy's client side: the HUD, H (tap: the next Gear; hold: the Gear wheel; Shift: back to Base -- in Base, Shift+H is the power
 * wheel), the stretched limbs ({@link LuffyLimbs}) and the Gear tint ({@link LuffyTintLayer}). The moves go through the ability slots.
 */
public final class LuffyClient {
	private static final int HOLD_TICKS = 6;
	private static int hTicks = -1;

	private LuffyClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(LuffyHud::render);
		ClientTickEvents.END_CLIENT_TICK.register(LuffyClient::tick);
		ClientPlayNetworking.registerGlobalReceiver(LuffyFxPayload.TYPE, (payload, context) -> context.client().execute(() -> LuffyLimbs.accept(payload)));
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer pr) {
				helper.register(new LuffyTintLayer(pr));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			LuffyLimbs.reset();
			hTicks = -1;
		});
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || hTicks < 0) {
			return;
		}
		if (mc.screen != null || !Luffy.hasPower(p)) {
			hTicks = -1;
		} else if (!ModKeyBindings.POWER_SELECT.isDown()) {
			hTicks = -1;
			send(LuffyActionPayload.Action.NEXT_GEAR, 0);
		} else if (++hTicks >= HOLD_TICKS) {
			hTicks = -1;
			mc.setScreen(new LuffyGearWheelScreen());
		}
	}

	static void send(LuffyActionPayload.Action action, int arg) {
		ClientPlayNetworking.send(new LuffyActionPayload(action, arg));
	}

	/** H is Luffy's; Shift+H too while in a Gear. Shift+H in Base is the power wheel. */
	public static boolean ownsH(LocalPlayer player) {
		return player != null && Luffy.hasPower(player) && (!Screen.hasShiftDown() || Luffy.gear(player) != LuffyGear.BASE);
	}

	public static void pressH() {
		if (Screen.hasShiftDown()) {
			send(LuffyActionPayload.Action.BASE, 0);
		} else {
			hTicks = 0;
		}
	}
}
