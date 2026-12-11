package com.projecthero.mod.client.rogue;

import com.projecthero.mod.client.mutant.MutantAwakeningClient;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueMod;
import com.projecthero.mod.rogue.RogueNet;
import com.projecthero.mod.rogue.RogueState;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** v0.18.2 Rogue on the client: HUD, poses, the double-tap-Space flight request. v0.18.5: meters, the flash, glimpses, the psyche wheel. */
public final class RogueClient {
	/** The offer the wheel last opened by itself for (so it opens once per Total Drain). */
	private static long offerOpened = -1L;

	private RogueClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(RogueHud::render);
		MutantAwakeningClient.registerPose(Rogue.KEY, RoguePose.AWAKENING);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
			RoguePose.clear();
			RogueFx.clear();
			offerOpened = -1L;
		});
		WorldRenderEvents.AFTER_ENTITIES.register(RogueFx::render);
		ClientPlayNetworking.registerGlobalReceiver(RogueNet.MeterPayload.TYPE, (payload, c) -> RogueFx.meter(payload));
		ClientPlayNetworking.registerGlobalReceiver(RogueNet.FlashPayload.TYPE, (payload, c) -> RogueFx.flash(payload));
		ClientPlayNetworking.registerGlobalReceiver(RogueNet.GlimpsePayload.TYPE, (payload, c) -> RogueFx.glimpse(payload));
		ClientPlayNetworking.registerGlobalReceiver(RogueNet.WheelPayload.TYPE, (payload, c) -> openWheel(c.client()));
		ClientTickEvents.END_CLIENT_TICK.register(RogueClient::tick);
	}

	private static void openWheel(Minecraft mc) {
		if (mc.player != null && Rogue.hasPower(mc.player) && (mc.screen == null || mc.screen instanceof RoguePsycheWheelScreen)) {
			RogueState s = Rogue.peek(mc.player);
			if (s != null && !s.offer.isEmpty()) {
				offerOpened = s.offerUntil;
			}
			mc.setScreen(new RoguePsycheWheelScreen());
		}
	}

	/** A Total Drain's choice opens the wheel once, as soon as nothing else is on screen. */
	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.screen != null || !Rogue.hasPower(mc.player)) {
			return;
		}
		RogueState s = Rogue.peek(mc.player);
		if (s != null && !s.offer.isEmpty() && s.offerUntil != offerOpened) {
			openWheel(mc);
		}
	}

	/** Only once she is Awakened (the server checks again). */
	public static boolean wantsFlightToggle(LocalPlayer p) {
		return p != null && Rogue.awakened(p) && (!p.onGround() || Rogue.isFlying(p));
	}

	public static void toggleFlight() {
		ClientPlayNetworking.send(new RogueMod.FlightPayload());
	}
}
