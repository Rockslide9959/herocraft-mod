package com.projecthero.mod.client.maxsteel;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.maxsteel.MaxSteel;
import com.projecthero.mod.maxsteel.MaxSteelConfig;
import com.projecthero.mod.network.MaxSteelModePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

/**
 * v0.17.7 Max Steel revamp, local player: <b>hold V</b> ({@link MaxSteelConfig#MODE_WHEEL_TICKS}) opens the
 * {@link MaxSteelModeWheelScreen}; a shorter tap is sent as usual and is the current mode's utility on the server. Same handshake as
 * the Symbiote Form wheel: the generic ability loop already sent V's press; once the wheel opens, V's release is never sent (the server
 * is told {@link MaxSteelModePayload#WHEEL_OPENED} and drops the pending press), and V is ignored until it is physically let go.
 * Works suited or not -- unsuited, picking a mode suits up straight into it.
 */
public final class MaxSteelKitClient {
	private static int vHeldTicks;
	private static boolean wheelOpenedThisHold;
	private static boolean awaitVRelease;

	private MaxSteelKitClient() {
	}

	/** May V open the Turbo Mode wheel for this player? Max Steel owns the keys (no mutation selected, no Secondary over it). */
	static boolean kitOwnsV(LocalPlayer p) {
		if (p == null || !p.isAlive() || !MaxSteel.hasPower(p) || com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(p)
				|| com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return false;
		}
		com.projecthero.mod.hero.data.ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** The V that opened the wheel is still physically down: the ability loop must neither release nor re-press it. */
	public static boolean swallowV() {
		return awaitVRelease;
	}

	/** The wheel opened during this V hold -- the "screen opened" cleanup must not send V's release (it would read as a tap). */
	public static boolean wheelOpenedThisHold() {
		return wheelOpenedThisHold;
	}

	public static void tickWheelHold(Minecraft client) {
		boolean vDown = ModKeyBindings.ABILITY_SLOTS[AbilitySlot.SLOT_5.ordinal()].isDown();
		if (awaitVRelease && !vDown && client.screen == null) {
			awaitVRelease = false;
		}
		boolean eligible = client.screen == null && !awaitVRelease && vDown && !Screen.hasShiftDown()
				&& client.player != null && kitOwnsV(client.player);
		if (!eligible) {
			vHeldTicks = 0;
			if (client.screen == null && !vDown) {
				wheelOpenedThisHold = false;
			}
			return;
		}
		vHeldTicks++;
		if (!wheelOpenedThisHold && vHeldTicks >= MaxSteelConfig.MODE_WHEEL_TICKS) {
			wheelOpenedThisHold = true;
			awaitVRelease = true;
			ClientPlayNetworking.send(new MaxSteelModePayload(MaxSteelModePayload.WHEEL_OPENED));
			client.setScreen(new MaxSteelModeWheelScreen());
		}
	}
}
