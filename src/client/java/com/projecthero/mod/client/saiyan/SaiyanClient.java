package com.projecthero.mod.client.saiyan;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.saiyan.Saiyan;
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
 * The Saiyan's client side: the HUD, H (tap: the next form; hold: the form wheel; Shift: back to Base) and the double-tap-jump
 * flight request. V and the moves go through the ability slots. The aura and tail are drawn elsewhere ({@code client.saiyan.aura},
 * {@code SaiyanTailRenderer}).
 */
public final class SaiyanClient {
	/** H down this long opens the wheel. */
	private static final int HOLD_TICKS = 6;
	/** Ticks H has been down, -1 when it isn't (or the press is dealt with). */
	private static int hTicks = -1;
	/** Shift+V took off with Shift still down: it must not sink him until it has been let go. */
	private static boolean sneakSpent;
	private static boolean wasFlying;

	private SaiyanClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(SaiyanHud::render);
		SaiyanDbzSounds.initialize(); // v0.17.4: the user's Dragon Ball clips
		SaiyanVisualsClient.initialize(); // the aura
		ClientTickEvents.END_CLIENT_TICK.register(SaiyanLoopSounds::tick); // the aura and charge loops (SaiyanSounds)
		ClientTickEvents.END_CLIENT_TICK.register(SaiyanClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			SaiyanLoopSounds.reset();
			hTicks = -1;
			sneakSpent = wasFlying = false;
		});
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) {
			return;
		}
		boolean flying = Saiyan.isFlying(p);
		if (flying && !wasFlying) {
			sneakSpent = true;
		}
		wasFlying = flying;
		sneakSpent &= flying && mc.options.keyShift.isDown();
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

	/** The Sneak held for Shift+V's take-off doesn't mean "down". */
	public static boolean ignoresSneak(LocalPlayer player) {
		return sneakSpent && Saiyan.isFlying(player);
	}

	/** Double-tap jump in the air as a Saiyan: take off / drop out of flight (the server re-checks). */
	public static boolean wantsFlightToggle(LocalPlayer player) {
		return player != null && !player.onGround() && Saiyan.hasPower(player) && !Saiyan.form(player).ape();
	}

	public static void toggleFlight() {
		send(SaiyanActionPayload.Action.TOGGLE_FLIGHT, 0);
	}
}
