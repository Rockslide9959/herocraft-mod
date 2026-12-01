package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.gear.StarkGear;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.15.1: client side of the Stark Gear slot -- the screen, the glasses on the face, and the Sneak + N request. */
public final class StarkGearClient {
	private StarkGearClient() {
	}

	public static void initialize() {
		MenuScreens.register(StarkGear.MENU, com.projecthero.mod.client.gui.StarkGearScreen::new);
		MicroRepeaterClient.initialize(); // v0.17.7 (user): the Subdermal Micro-Repeaters call (step-off, flight, build-on)
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new StarkGlassesLayer(playerRenderer));
				helper.register(new ColantotteBraceletsLayer(playerRenderer)); // v0.15.4
				helper.register(new CenturionBladeLayer(playerRenderer)); // v0.16.7 (user): the Mk VII's forearm blades
				helper.register(new MicroRepeaterClient.Layer(playerRenderer)); // v0.17.7 (user): Micro-Repeaters parts building on
			}
		});
	}

	/** Sneak + N belongs to the Stark Gear screen for a Tony Stark player (or anyone still wearing the glasses). */
	public static boolean ownsSneakN(Minecraft client) {
		return client.player != null && client.screen == null
				&& (TonyStark.hasPower(client.player) || !StarkGear.glasses(client.player).isEmpty());
	}

	public static void requestOpen() {
		ClientPlayNetworking.send(new StarkGear.OpenPayload());
	}
}
