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

	/** Shift + H: for how long it has been down (0 = it isn't, or it is done). */
	private static int heap;

	/** H is his while the Ten Rings are his. */
	public static boolean ownsH(LocalPlayer p) {
		return ownsKeys(p) && ShangChi.hasRings(p) && !ShangChi.peek(p).sealed && !com.projecthero.mod.hero.PowerSuppression.isSuppressed(p);
	}

	/** H: the rings on or off. With Shift: held, they go into a heap where he looks; tapped, it is the power selector as for everybody. */
	public static void pressH() {
		if (Screen.hasShiftDown()) {
			heap = 1;
		} else {
			ClientPlayNetworking.send(new ShangActionPayload(ShangActionPayload.TOGGLE));
		}
	}

	private static void tickHeap(Minecraft mc) {
		if (heap == 0) {
			return;
		}
		if (mc.screen != null || mc.player == null || !ownsH(mc.player)) {
			heap = 0;
		} else if (!ModKeyBindings.POWER_SELECT.isDown()) {
			heap = 0;
			com.projecthero.mod.client.ProjectHeroModClient.openPowerWheel(mc);
		} else if (++heap > 7) {
			heap = 0;
			if (ShangChi.ringed(mc.player)) {
				ClientPlayNetworking.send(new ShangActionPayload(ShangActionPayload.DROP));
			}
		}
	}

	public static boolean swallowV() {
		return awaitRelease;
	}

	public static boolean wheelOpenedThisHold() {
		return opened;
	}

	public static void tickWheelHold(Minecraft mc) {
		tickHeap(mc);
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
