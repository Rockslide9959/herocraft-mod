package com.projecthero.mod.client.wolverine;

import com.projecthero.mod.network.WolverineActionPayload;
import com.projecthero.mod.network.WolverineActionPayload.Action;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.Screen;

/** v0.18.2 (user): Wolverine's N -- tap: Sniff, hold: Focus, Shift: Scent Track. */
public final class WolverineNKey {
	/** Held this long it is a hold, not a tap. */
	private static final int HOLD_TICKS = 6;
	/** Ticks N has been down on a press that was his, or -1. */
	private static int held = -1;
	private static boolean focusing;

	private WolverineNKey() {
	}

	private static void send(Action action) {
		if (ClientPlayNetworking.canSend(WolverineActionPayload.TYPE)) {
			ClientPlayNetworking.send(new WolverineActionPayload(action));
		}
	}

	/** N went down and Wolverine owns it. */
	public static void pressed() {
		if (Screen.hasShiftDown()) {
			send(Action.SCENT_TRACK);
		} else {
			held = 0;
		}
	}

	/** Every client tick, with whether N is down. */
	public static void tick(boolean down) {
		if (held < 0) {
			return;
		}
		if (!down) {
			send(focusing ? Action.FOCUS_STOP : Action.SNIFF);
			held = -1;
			focusing = false;
		} else if (++held >= HOLD_TICKS && !focusing) {
			focusing = true;
			send(Action.FOCUS_START);
		}
	}
}
