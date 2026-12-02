package com.projecthero.mod.client.cyborg;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.cyborg.Cyborg;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.network.CyborgToolPayload;
import com.projecthero.mod.hero.AbilitySlot;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

/**
 * v0.17.7 Cyborg revamp, local player: <b>Shift + hold V</b> ({@link CyborgConfig#TOOL_WHEEL_TICKS}) opens the
 * {@link CyborgToolWheelScreen}; a shorter Shift+tap is sent as usual (the server steps to the next tool on its release). The Max Steel
 * wheel's handshake: the ability loop already sent V's press; once the wheel opens, V's release is never sent (the server is told
 * {@link CyborgToolPayload#WHEEL_OPENED} and drops the pending Shift+tap), and V is ignored until it is physically let go.
 */
public final class CyborgKitClient {
	private static int vHeldTicks;
	private static boolean wheelOpenedThisHold;
	private static boolean awaitVRelease;

	private CyborgKitClient() {
	}

	/** May V open the Tool Wheel for this player? Cyborg owns the keys (no mutation selected, no Secondary over it). */
	static boolean kitOwnsV(LocalPlayer p) {
		if (p == null || !p.isAlive() || !Cyborg.hasPower(p) || Cyborg.hologram(p) || Cyborg.changing(p)
				|| com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(p) || com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return false;
		}
		com.projecthero.mod.hero.data.ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** The V that opened the wheel is still physically down: the ability loop must neither release nor re-press it. */
	public static boolean swallowV() {
		return awaitVRelease;
	}

	/** The wheel opened during this V hold -- the "screen opened" cleanup must not send V's release. */
	public static boolean wheelOpenedThisHold() {
		return wheelOpenedThisHold;
	}

	public static void tickWheelHold(Minecraft client) {
		boolean vDown = ModKeyBindings.ABILITY_SLOTS[AbilitySlot.SLOT_5.ordinal()].isDown();
		if (awaitVRelease && !vDown && client.screen == null) {
			awaitVRelease = false;
		}
		boolean eligible = client.screen == null && !awaitVRelease && vDown && Screen.hasShiftDown() && client.player != null
				&& kitOwnsV(client.player);
		if (!eligible) {
			vHeldTicks = 0;
			if (client.screen == null && !vDown) {
				wheelOpenedThisHold = false;
			}
			return;
		}
		vHeldTicks++;
		if (!wheelOpenedThisHold && vHeldTicks >= CyborgConfig.TOOL_WHEEL_TICKS) {
			wheelOpenedThisHold = true;
			awaitVRelease = true;
			ClientPlayNetworking.send(new CyborgToolPayload(CyborgToolPayload.WHEEL_OPENED));
			client.setScreen(new CyborgToolWheelScreen());
		}
	}
}
