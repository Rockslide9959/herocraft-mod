package com.projecthero.mod.client.saiyan;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanMoon;
import com.projecthero.mod.saiyan.network.SaiyanActionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

/**
 * The Saiyan's client side: the HUD, H (tap: the next form; hold: the form wheel; Shift: back to Base), N (the Saiyan Look menu), the double-tap-jump
 * flight request and its boost. V and the moves go through the ability slots. The aura and tail are drawn elsewhere ({@code client.saiyan.aura},
 * {@code SaiyanTailRenderer}).
 */
public final class SaiyanClient {
	/** H down this long opens the wheel. */
	private static final int HOLD_TICKS = 6;
	/** Ticks H has been down, -1 when it isn't (or the press is dealt with). */
	private static int hTicks = -1;
	private static boolean sprintWasDown;
	private static int sinceSprint = 1000;

	private SaiyanClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(SaiyanHud::render);
		com.projecthero.mod.client.saiyan.potara.PotaraClient.initialize(); // v0.18.2: Potara fusion sync, skin
		SaiyanDbzSounds.initialize(); // v0.17.4: the user's Dragon Ball clips
		SaiyanVisualsClient.initialize(); // the aura
		ClientTickEvents.END_CLIENT_TICK.register(SaiyanLoopSounds::tick); // the aura and charge loops (SaiyanSounds)
		ClientTickEvents.END_CLIENT_TICK.register(SaiyanClient::tick);
		KiTransmissionScreen.initialize();
		SaiyanPathScreen.initialize(); // v0.18.7: Kakarot's path or the Prince's
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			SaiyanLoopSounds.reset();
			SaiyanLookScreen.reset();
			hTicks = -1;
		});
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) {
			return;
		}
		if (hTicks < 0) {
			return;
		}
		if (mc.screen != null || !Saiyan.hasPower(p)) {
			hTicks = -1;
		} else if (!ModKeyBindings.POWER_SELECT.isDown()) {
			hTicks = -1;
			send(SaiyanActionPayload.Action.NEXT_FORM, 0);
		} else if (++hTicks >= HOLD_TICKS) {
			hTicks = -1;
			if (!Saiyan.form(p).ape()) {
				mc.setScreen(new SaiyanFormWheelScreen());
			}
		}
	}

	static void send(SaiyanActionPayload.Action action, int arg) {
		ClientPlayNetworking.send(new SaiyanActionPayload(action, arg));
	}

	/** H is the Saiyan's, and so is Shift+H while transformed or at the full moon. Shift+H in Base is the power wheel. */
	public static boolean ownsH(LocalPlayer player) {
		return player != null && Saiyan.hasPower(player)
				&& (!Screen.hasShiftDown() || Saiyan.form(player) != SaiyanForm.BASE || SaiyanMoon.tempted(player));
	}

	public static void pressH() {
		if (Screen.hasShiftDown()) {
			send(SaiyanActionPayload.Action.POWER_DOWN, 0);
		} else {
			hTicks = 0;
		}
	}


	/** N opens the Saiyan Look menu (v0.18.3; v0.18.2's N toggled the hair at once). */
	public static boolean ownsN(LocalPlayer player) {
		return player != null && Saiyan.hasPower(player);
	}

	public static void pressN() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen == null) {
			mc.setScreen(new SaiyanLookScreen());
		}
	}

	/** v0.18.3: the Saiyan Look menu's choices as {@link Saiyan#lookBits} (the server saves and syncs them). */
	static void sendLook(int bits) {
		send(SaiyanActionPayload.Action.SET_LOOK, bits);
	}

	/** Double-tap jump in the air as a Saiyan: take off / drop out of flight (the server re-checks). */
	public static boolean wantsFlightToggle(LocalPlayer player) {
		return player != null && !player.onGround() && Saiyan.hasPower(player) && !Saiyan.form(player).ape();
	}

	public static void toggleFlight() {
		send(SaiyanActionPayload.Action.TOGGLE_FLIGHT, 0);
	}
}
