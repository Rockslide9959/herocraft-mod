package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.IronManSprintBoost;
import com.projecthero.mod.network.IronManActionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * v0.17.7 (user) the client side of the per-suit sprint-flight boost ({@link IronManSprintBoost}; the Mk III's 45 b/s): two presses of
 * the physical sprint key within {@link IronManSprintBoost#DOUBLE_TAP_TICKS} while a suit with a boost sprint-flies send
 * {@link IronManActionPayload.Action#SPRINT_BOOST} (the server re-checks and sets the synced flag; the speed is
 * {@code DirectionalFlight} reading {@link IronManSprintBoost#multiplier}); the wearer gets an FOV kick ({@link #fovFactor}, read by
 * {@code IronManSpaceBoostFovMixin}). Only this client's own key state is kept.
 */
public final class IronManSprintBoostClient {
	private static boolean sprintWasDown;
	private static int sinceSprintPress = Integer.MAX_VALUE;
	private static long localBoostStart = -1L;

	private IronManSprintBoostClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IronManSprintBoostClient::tick);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			localBoostStart = -1L;
			return;
		}
		if (sinceSprintPress != Integer.MAX_VALUE) {
			sinceSprintPress++;
		}
		boolean down = mc.screen == null && com.projecthero.mod.client.speedforce.SpeedForceSprintKey.physicallyDown(mc);
		boolean pressed = down && !sprintWasDown;
		sprintWasDown = down;
		if (pressed) {
			boolean second = sinceSprintPress <= IronManSprintBoost.DOUBLE_TAP_TICKS;
			sinceSprintPress = 0;
			if (second && IronManSprintBoost.sprintFlying(p) && !IronManSprintBoost.boosting(p)
					&& ClientPlayNetworking.canSend(IronManActionPayload.TYPE)) {
				ClientPlayNetworking.send(new IronManActionPayload(IronManActionPayload.Action.SPRINT_BOOST));
				sinceSprintPress = Integer.MAX_VALUE;
			}
		}
		boolean on = IronManSprintBoost.boosting(p);
		if (on && localBoostStart < 0L) {
			localBoostStart = mc.level.getGameTime();
		} else if (!on) {
			localBoostStart = -1L;
		}
	}

	/** The local player's FOV kick while boosting: hard as it kicks in, then a little wide while it runs. */
	public static float fovFactor() {
		Minecraft mc = Minecraft.getInstance();
		if (localBoostStart < 0L || mc.level == null || mc.player == null || !IronManSprintBoost.boosting(mc.player)) {
			return 1.0f;
		}
		return mc.level.getGameTime() - localBoostStart < 5 ? 1.15f : 1.07f;
	}
}
