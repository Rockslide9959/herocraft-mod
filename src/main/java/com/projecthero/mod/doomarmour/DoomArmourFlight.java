package com.projecthero.mod.doomarmour;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doomarmour.data.DoomArmourState;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * v0.18.11: Doom's hover flight (X in Tech, double-tap Space in either mode): boot jets in Tech, floating on the cape in Sorcery. Built like
 * Doctor Fate's: vanilla {@code mayfly}/{@code flying} so the server never kicks him, the movement itself the clients' shared
 * directional flight. It ends on landing, on another press, and with the armour.
 */
public final class DoomArmourFlight {
	private static final Map<UUID, Long> STARTED = new ConcurrentHashMap<>();

	private DoomArmourFlight() {
	}

	static void clearSessionState() {
		STARTED.clear();
	}

	public static void toggle(ServerPlayer player) {
		if (DoomArmour.flying(player)) {
			stop(player);
		} else if (!DoomArmour.ready(player) || player.isPassenger() || player.isFallFlying()
				|| DoomArmour.cooldownRemaining(player, DoomArmourKeys.FLIGHT) > 0) {
			return;
		} else {
			start(player);
		}
		DoomArmour.cool(player, DoomArmourKeys.FLIGHT, DoomArmourConfig.FLIGHT_TOGGLE_COOLDOWN);
	}

	private static void start(ServerPlayer player) {
		DoomArmourState n = DoomArmour.state(player).copy();
		n.flying = true;
		DoomArmour.save(player, n);
		STARTED.put(player.getUUID(), player.level().getGameTime());
		grantAbilities(player);
		player.resetFallDistance();
		if (player.onGround()) {
			player.setDeltaMovement(player.getDeltaMovement().add(0, 0.45, 0));
			player.hurtMarked = true;
		}
		DoomArmour.sound(player, n.sorcery ? SoundEvents.ILLUSIONER_CAST_SPELL : SoundEvents.FIRECHARGE_USE, 0.6f, n.sorcery ? 1.2f : 0.6f);
	}

	private static void grantAbilities(ServerPlayer player) {
		if (!player.getAbilities().instabuild && !player.isSpectator()) {
			player.getAbilities().mayfly = true;
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
		}
	}

	public static void stop(ServerPlayer player) {
		DoomArmourState s = DoomArmour.peek(player);
		STARTED.remove(player.getUUID());
		if (s == null || !s.flying) {
			return;
		}
		DoomArmourState n = s.copy();
		n.flying = false;
		DoomArmour.save(player, n);
		if (!player.getAbilities().instabuild && !player.isSpectator() && !anyOtherFlightWants(player)) {
			player.getAbilities().mayfly = false;
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
		}
	}

	static void tick(ServerPlayer player) {
		if (!DoomArmour.flying(player)) {
			return;
		}
		if (player.isSpectator() || player.isPassenger() || player.isFallFlying() || !player.isAlive()) {
			stop(player);
			return;
		}
		long now = player.level().getGameTime();
		long start = STARTED.computeIfAbsent(player.getUUID(), k -> now);
		if (com.projecthero.mod.flight.FlightLanding.landed(player, start)) {
			stop(player);
			return;
		}
		if (!player.getAbilities().flying || !player.getAbilities().mayfly) {
			if (now - start >= com.projecthero.mod.flight.FlightLanding.LIFTOFF_GRACE_TICKS && !player.getAbilities().flying
					&& player.getAbilities().mayfly) {
				stop(player); // the client dropped vanilla flight itself
				return;
			}
			grantAbilities(player);
		}
		player.resetFallDistance();
		if (now % 3 == 0) {
			ServerLevel level = (ServerLevel) player.level();
			if (DoomArmour.sorcery(player)) {
				DoomFx.forced(level, ParticleTypes.ENCHANT, player.getX(), player.getY() + 0.1, player.getZ(), 2, 0.25, 0.05, 0.25, 0.2);
			} else {
				DoomFx.forced(level, ParticleTypes.SMALL_FLAME, player.getX(), player.getY() - 0.1, player.getZ(), 2, 0.12, 0.02, 0.12, 0.0);
			}
		}
	}

	private static boolean anyOtherFlightWants(ServerPlayer player) {
		return player.getAttachedOrElse(ModAttachments.FLYING, false) || player.getAttachedOrElse(ModAttachments.HERO_FLYING, false)
				|| player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false) || player.getAttachedOrElse(ModAttachments.REPULSOR_BOOTS_FLYING, false)
				|| player.getAttachedOrElse(ModAttachments.MAX_STEEL_FLYING, false) || player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_FLYING, false);
	}
}
