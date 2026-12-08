package com.projecthero.mod.client.rogue;

import com.projecthero.mod.client.mutant.MutantAwakeningClient;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueMod;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.player.LocalPlayer;

/** v0.18.2 Rogue on the client: HUD, poses, the double-tap-Space flight request. */
public final class RogueClient {
	private RogueClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(RogueHud::render);
		MutantAwakeningClient.registerPose(Rogue.KEY, RoguePose.AWAKENING);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> RoguePose.clear());
	}

	/** Only once she is Awakened (the server checks again). */
	public static boolean wantsFlightToggle(LocalPlayer p) {
		return p != null && Rogue.awakened(p) && (!p.onGround() || Rogue.isFlying(p));
	}

	public static void toggleFlight() {
		ClientPlayNetworking.send(new RogueMod.FlightPayload());
	}
}
