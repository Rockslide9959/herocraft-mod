package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.gear.StarkGear;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.15.1: client side of the Stark Gear slot -- the screen, its live status, and the Sneak + N request. */
public final class StarkGearClient {
	/** v0.17.7: the screen's server-side status (bound platforms, suits ready to call); -1 = not received yet. */
	public static int platforms = -1, callable = -1;

	private StarkGearClient() {
	}

	public static void initialize() {
		MenuScreens.register(StarkGear.MENU, com.projecthero.mod.client.gui.StarkGearScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(StarkGear.StatusPayload.TYPE, (payload, context) -> {
			platforms = payload.platforms();
			callable = payload.callable();
		});
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			platforms = -1;
			callable = -1;
		});
		MicroRepeaterClient.initialize(); // v0.17.7 (user): the Subdermal Micro-Repeaters call (step-off, flight, build-on)
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new CenturionBladeLayer(playerRenderer)); // v0.16.7 (user): the Mk VII's forearm blades
				helper.register(new MicroRepeaterClient.Layer(playerRenderer)); // v0.17.7 (user): Micro-Repeaters parts building on
			}
		});
	}

	/** Sneak + N belongs to the Stark Gear screen for a Tony Stark player (or anyone still wearing gear). */
	public static boolean ownsSneakN(Minecraft client) {
		return client.player != null && client.screen == null
				&& (TonyStark.hasPower(client.player) || !StarkGear.gear(client.player).isEmpty());
	}

	public static void requestOpen() {
		ClientPlayNetworking.send(new StarkGear.OpenPayload());
	}
}
