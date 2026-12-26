package com.projecthero.mod.client.shangchi;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.network.ShangActionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

/** v0.18.11 Shang-Chi: hold V opens the {@link RingWheelScreen}; a tap goes to the server as usual (the Max Steel wheel's handshake). */
public final class ShangWheelClient {
	private static final int HOLD = 5;
	private static int held;
	private static boolean opened, awaitRelease;

	private ShangWheelClient() {
	}

	static boolean ownsKeys(LocalPlayer p) {
		if (p == null || !p.isAlive() || !ShangChi.hasPower(p) || com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(p)
				|| com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return false;
		}
		var st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static boolean swallowV() {
		return awaitRelease;
	}

	public static boolean wheelOpenedThisHold() {
		return opened;
	}

	public static void tickWheelHold(Minecraft mc) {
		boolean down = ModKeyBindings.ABILITY_SLOTS[AbilitySlot.SLOT_5.ordinal()].isDown();
		if (awaitRelease && !down && mc.screen == null) {
			awaitRelease = false;
		}
		if (mc.screen != null || awaitRelease || !down || Screen.hasShiftDown() || mc.player == null || !ownsKeys(mc.player) || !ShangChi.ringed(mc.player)) {
			held = 0;
			if (mc.screen == null && !down) {
				opened = false;
			}
			return;
		}
		if (++held >= HOLD && !opened) {
			opened = true;
			awaitRelease = true;
			ClientPlayNetworking.send(new ShangActionPayload(ShangActionPayload.WHEEL_OPENED));
			mc.setScreen(new RingWheelScreen());
		}
	}
}
