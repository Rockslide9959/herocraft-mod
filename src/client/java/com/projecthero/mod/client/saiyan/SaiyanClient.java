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
 * The Saiyan's client side: the HUD, H (tap: the next form; hold: the form wheel; Shift: back to Base), N (the hair), the double-tap-jump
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
	private static long boostStart = -1L;

	private SaiyanClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(SaiyanHud::render);
		SaiyanDbzSounds.initialize(); // v0.17.4: the user's Dragon Ball clips
		SaiyanVisualsClient.initialize(); // the aura
		ClientTickEvents.END_CLIENT_TICK.register(SaiyanLoopSounds::tick); // the aura and charge loops (SaiyanSounds)
		ClientTickEvents.END_CLIENT_TICK.register(SaiyanClient::tick);
		KiTransmissionScreen.initialize();
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			SaiyanLoopSounds.reset();
			hTicks = -1;
			boostStart = -1L;
		});
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) {
			return;
		}
		tickBoost(mc, p);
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

	/** Two presses of the sprint key itself while sprint-flying (works with toggle-sprint too): the boost. The server re-checks. */
	private static void tickBoost(Minecraft mc, LocalPlayer p) {
		sinceSprint++;
		boolean down = mc.screen == null && com.projecthero.mod.client.speedforce.SpeedForceSprintKey.physicallyDown(mc);
		if (down && !sprintWasDown) {
			if (sinceSprint <= SaiyanConfig.BOOST_TAP_TICKS && Saiyan.isFlying(p) && p.isSprinting() && !Saiyan.boosting(p)) {
				send(SaiyanActionPayload.Action.BOOST, 0);
				sinceSprint = 1000;
			} else {
				sinceSprint = 0;
			}
		}
		sprintWasDown = down;
		boostStart = !Saiyan.boosting(p) ? -1L : boostStart < 0L ? p.level().getGameTime() : boostStart;
	}

	/** The view widens as the boost kicks in, then stays a little wide. */
	public static float fovFactor() {
		Minecraft mc = Minecraft.getInstance();
		return boostStart < 0L || mc.level == null ? 1f : mc.level.getGameTime() - boostStart < 5 ? 1.15f : 1.07f;
	}

	/** N shows or hides the hair. */
	public static boolean ownsN(LocalPlayer player) {
		return player != null && Saiyan.hasPower(player);
	}

	public static void pressN() {
		send(SaiyanActionPayload.Action.TOGGLE_HAIR, 0);
	}

	/** Double-tap jump in the air as a Saiyan: take off / drop out of flight (the server re-checks). */
	public static boolean wantsFlightToggle(LocalPlayer player) {
		return player != null && !player.onGround() && Saiyan.hasPower(player) && !Saiyan.form(player).ape();
	}

	public static void toggleFlight() {
		send(SaiyanActionPayload.Action.TOGGLE_FLIGHT, 0);
	}
}
