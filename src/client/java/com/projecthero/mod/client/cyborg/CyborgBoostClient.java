package com.projecthero.mod.client.cyborg;

import com.projecthero.mod.cyborg.Cyborg;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.network.CyborgActionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * v0.17.7 (user: "make it so that player can boost fly by double pressing ctrl while sprint flying"): the client side of Cyborg's
 * Flight Boost, on the {@code IronManSprintBoostClient} pattern. Two presses of the physical sprint key within
 * {@link CyborgConfig#BOOST_DOUBLE_TAP_TICKS} while sprint-flying send {@link CyborgActionPayload.Action#SPRINT_BOOST} (the server
 * re-checks and sets the synced flag; {@code DirectionalFlight} then flies at {@link CyborgConfig#FLIGHT_BOOST_BPS}). The wearer gets an
 * FOV kick ({@link #fovFactor}, read by {@code IronManSpaceBoostFovMixin}).
 */
public final class CyborgBoostClient {
	private static boolean sprintWasDown;
	private static int sinceSprintPress = Integer.MAX_VALUE;
	private static long localBoostStart = -1L;

	private CyborgBoostClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(CyborgBoostClient::tick);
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
			boolean second = sinceSprintPress <= CyborgConfig.BOOST_DOUBLE_TAP_TICKS;
			sinceSprintPress = 0;
			if (second && Cyborg.flying(p) && p.isSprinting() && !Cyborg.boosting(p) && ClientPlayNetworking.canSend(CyborgActionPayload.TYPE)) {
				ClientPlayNetworking.send(new CyborgActionPayload(CyborgActionPayload.Action.SPRINT_BOOST));
				sinceSprintPress = Integer.MAX_VALUE;
			}
		}
		boolean on = Cyborg.boosting(p);
		if (on && localBoostStart < 0L) {
			localBoostStart = mc.level.getGameTime();
		} else if (!on) {
			localBoostStart = -1L;
		}
	}

	/** The local player's FOV kick while boosting: hard as it kicks in, then a little wide while it runs. */
	public static float fovFactor() {
		Minecraft mc = Minecraft.getInstance();
		if (localBoostStart < 0L || mc.level == null || mc.player == null || !Cyborg.boosting(mc.player)) {
			return 1.0f;
		}
		return mc.level.getGameTime() - localBoostStart < 5 ? 1.15f : 1.07f;
	}
}
