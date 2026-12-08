package com.projecthero.mod.rogue;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.flight.FlightLanding;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/** v0.18.2 Rogue: double-tap Space, once she has awakened. The movement and the boost are the shared flight's ({@code FlightSpeeds.ROGUE}). */
public final class RogueFlight {
	private static final String ID = "flight";
	private static final Map<UUID, Long> STARTED = new ConcurrentHashMap<>();

	private RogueFlight() {
	}

	static void clearSessionState() {
		STARTED.clear();
	}

	static void toggle(ServerPlayer p) {
		if (Rogue.isFlying(p)) {
			stop(p);
		} else if (Rogue.awakened(p) && p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isFallFlying() && Rogue.cooldown(p, ID) <= 0) {
			start(p);
		} else {
			return;
		}
		Rogue.startCooldown(p, ID, RogueConfig.FLIGHT_TOGGLE_COOLDOWN);
	}

	static void start(ServerPlayer p) {
		Rogue.edit(p, s -> s.flying = true);
		STARTED.put(p.getUUID(), Rogue.now(p));
		lift(p);
		p.serverLevel().sendParticles(ParticleTypes.GUST, p.getX(), p.getY() + 0.2, p.getZ(), 1, 0, 0, 0, 0);
		Rogue.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 0.6f, 0.8f);
	}

	private static void lift(ServerPlayer p) {
		if (!p.getAbilities().instabuild) {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		}
	}

	public static void stop(ServerPlayer p) {
		if (!Rogue.isFlying(p)) {
			return;
		}
		Rogue.edit(p, s -> s.flying = false);
		STARTED.remove(p.getUUID());
		if (!p.getAbilities().instabuild && !p.isSpectator() && !otherFlight(p)) {
			p.getAbilities().mayfly = false;
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
	}

	static void tick(ServerPlayer p) {
		if (!Rogue.isFlying(p)) {
			return;
		}
		long start = STARTED.computeIfAbsent(p.getUUID(), k -> Rogue.now(p));
		if (p.isSpectator() || p.isPassenger() || p.isFallFlying() || !p.isAlive() || !RogueMoves.carriesHerself(p) && FlightLanding.landed(p, start)) {
			stop(p);
			return;
		}
		if (!p.getAbilities().flying || !p.getAbilities().mayfly) {
			if (p.getAbilities().mayfly && Rogue.now(p) - start >= RogueConfig.LIFTOFF_GRACE) {
				stop(p); // her client dropped out of the flight on its own
				return;
			}
			lift(p);
		}
		p.resetFallDistance();
	}

	private static boolean otherFlight(ServerPlayer p) {
		return p.getAttachedOrElse(ModAttachments.HERO_FLYING, false) || p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)
				|| p.getAttachedOrElse(ModAttachments.REPULSOR_BOOTS_FLYING, false) || p.getAttachedOrElse(ModAttachments.FLYING, false);
	}
}
