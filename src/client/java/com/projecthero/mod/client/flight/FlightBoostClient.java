package com.projecthero.mod.client.flight;

import com.projecthero.mod.flight.FlightBoost;
import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.network.FlightBoostPayload;

import org.joml.Vector3f;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the client side of {@link FlightBoost}. Two presses of the sprint key itself (wherever it is bound, toggle-sprint or not;
 * never the double-tap of W) within {@link FlightBoost#DOUBLE_PRESS_TICKS} while sprint-flying ask the server for the boost. While it
 * runs the view widens a little, and everyone in sight sees a trail in the flight's own colour.
 */
public final class FlightBoostClient {
	private static boolean sprintWasDown;
	private static int sincePress = Integer.MAX_VALUE;
	private static long boostStart = -1L;

	private FlightBoostClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(FlightBoostClient::tick);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			boostStart = -1L;
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		press(p, mc.screen == null && com.projecthero.mod.client.speedforce.SpeedForceSprintKey.physicallyDown(mc));
		boostStart = !FlightBoost.on(p) ? -1L : boostStart < 0L ? mc.level.getGameTime() : boostStart;
		for (Player other : mc.level.players()) {
			if (FlightBoost.on(other) && !other.isInvisible() && !com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.cloaked(other)) {
				trail(mc, other);
			}
		}
	}

	/** One tick of the sprint key's state. The film harness presses it through here too. */
	static void press(LocalPlayer p, boolean down) {
		if (sincePress != Integer.MAX_VALUE) {
			sincePress++;
		}
		if (down && !sprintWasDown) {
			boolean second = sincePress <= FlightBoost.DOUBLE_PRESS_TICKS;
			sincePress = 0;
			if (second && FlightBoost.sprintFlying(p) && !FlightBoost.on(p) && ClientPlayNetworking.canSend(FlightBoostPayload.TYPE)) {
				ClientPlayNetworking.send(new FlightBoostPayload());
				sincePress = Integer.MAX_VALUE;
			}
		}
		sprintWasDown = down;
	}

	private static void trail(Minecraft mc, Player p) {
		FlightSpeeds flight = FlightSpeeds.of(p);
		Vec3 step = p.position().subtract(p.xOld, p.yOld, p.zOld);
		double length = step.length();
		if (flight == null || length < 0.3 || length > 20.0) {
			return;
		}
		Vec3 dir = step.scale(1.0 / length);
		int c = flight.color;
		DustParticleOptions dust = new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), 1.3f);
		Vec3 tail = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(dir.scale(1.6));
		int n = (int) Math.ceil(length * 1.5);
		for (int i = 0; i < n; i++) {
			Vec3 at = tail.subtract(dir.scale(length * i / n));
			mc.level.addParticle(dust, true, at.x + (p.getRandom().nextDouble() - 0.5) * 0.4, at.y + (p.getRandom().nextDouble() - 0.5) * 0.4,
					at.z + (p.getRandom().nextDouble() - 0.5) * 0.4, 0.0, 0.0, 0.0);
		}
	}

	/** The local player's FOV kick: wide as the boost kicks in, then a little wide while it runs. */
	public static float fovFactor() {
		Minecraft mc = Minecraft.getInstance();
		return boostStart < 0L || mc.level == null ? 1f : mc.level.getGameTime() - boostStart < 5 ? 1.15f : 1.07f;
	}
}
