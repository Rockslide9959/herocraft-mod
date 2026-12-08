package com.projecthero.mod.saiyan;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.data.SaiyanState;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The Saiyan's flight: <b>double-tap jump</b> in the air. Built like the Kryptonian's: vanilla
 * {@code mayfly}/{@code flying} so the server never kicks a hovering player, the movement itself the client's shared directional
 * flight (W along the look, Sprint faster, Sprint pressed twice faster still, a dead hover with no input). It costs no Ki and ends on landing or when
 * toggled again.
 */
public final class SaiyanFlight {
	public static final String FLIGHT = "flight";

	private static final Map<UUID, Long> STARTED = new ConcurrentHashMap<>();
	private static final Map<UUID, Vec3> LAST_POS = new ConcurrentHashMap<>();

	private SaiyanFlight() {
	}

	static void clearSessionState() {
		STARTED.clear();
		LAST_POS.clear();
	}

	static void forget(UUID id) {
		STARTED.remove(id);
		LAST_POS.remove(id);
	}

	static boolean isFlying(ServerPlayer player) {
		return Saiyan.isFlying(player);
	}

	// ---------------------------------------------------------------- double-tap jump: flight

	public static void toggle(ServerPlayer player) {
		if (isFlying(player)) {
			stop(player);
			Saiyan.startCooldown(player, FLIGHT, SaiyanConfig.FLIGHT_TOGGLE_COOLDOWN);
			return;
		}
		if (!SaiyanAbilityManager.canAct(player) || Saiyan.charging(player) || Saiyan.form(player).ape() || player.isPassenger() || player.isFallFlying()) {
			return;
		}
		if (Saiyan.cooldownRemaining(player, FLIGHT) > 0) {
			return;
		}
		start(player);
		Saiyan.startCooldown(player, FLIGHT, SaiyanConfig.FLIGHT_TOGGLE_COOLDOWN);
	}

	/** Sprint pressed twice: boosted until the sprint-flying ends. */
	public static void boost(ServerPlayer player) {
		if (!isFlying(player) || !player.isSprinting() || Saiyan.boosting(player)) {
			return;
		}
		setBoost(player, true);
		com.projecthero.mod.saiyan.kit.SaiyanKit.boostBurst(player);
	}

	private static void setBoost(ServerPlayer player, boolean on) {
		SaiyanState n = Saiyan.state(player).copy();
		n.boosting = on;
		Saiyan.save(player, n);
	}

	/** Takes off, or stays up if already flying. */
	public static void start(ServerPlayer player) {
		if (isFlying(player)) {
			return;
		}
		SaiyanState n = Saiyan.state(player).copy();
		n.flying = true;
		Saiyan.save(player, n);
		STARTED.put(player.getUUID(), player.level().getGameTime());
		grantAbilities(player);
		player.resetFallDistance();
		if (player.onGround()) {
			AbilityHelpers.launchSelf(player, new Vec3(player.getDeltaMovement().x, 0.6, player.getDeltaMovement().z)); // a jump the server hasn't seen yet
		}
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position();
		level.sendParticles(Saiyan.dust(Saiyan.form(player).auraColor, 1.6f), c.x, c.y + 0.5, c.z, 14, 0.4, 0.3, 0.4, 0.0);
		level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 10, 0.4, 0.1, 0.4, 0.05);
		level.playSound(null, c.x, c.y, c.z, SaiyanSounds.TAKE_OFF, SoundSource.PLAYERS, 0.55f, 1.0f); // the take-off
	}

	private static void grantAbilities(ServerPlayer player) {
		if (!player.getAbilities().instabuild && !player.isSpectator()) {
			player.getAbilities().mayfly = true;
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
		}
	}

	/** Ends the flight if it is running. */
	public static void stop(ServerPlayer player) {
		SaiyanState s = player.getAttachedOrElse(ModAttachments.SAIYAN_STATE, null);
		boolean was = s != null && s.flying;
		if (was) {
			SaiyanState n = s.copy();
			n.flying = false;
			n.boosting = false;
			Saiyan.save(player, n);
		}
		STARTED.remove(player.getUUID());
		if (was && !player.getAbilities().instabuild && !player.isSpectator() && !anyOtherFlightWants(player)) {
			player.getAbilities().mayfly = false;
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
		}
	}

	/** Per tick for every Saiyan. */
	static void tick(ServerPlayer player) {
		Vec3 pos = player.position();
		Vec3 last = LAST_POS.put(player.getUUID(), pos);
		if (!isFlying(player)) {
			return;
		}
		if (player.isSpectator() || player.isPassenger() || player.isFallFlying() || !player.isAlive()) {
			stop(player);
			return;
		}
		long now = player.level().getGameTime();
		Long start = STARTED.computeIfAbsent(player.getUUID(), k -> now);
		if (com.projecthero.mod.flight.FlightLanding.landed(player, start)) {
			stop(player);
			return;
		}
		if (!player.getAbilities().flying || !player.getAbilities().mayfly) {
			if (now - start >= SaiyanConfig.FLIGHT_LIFTOFF_GRACE && !player.getAbilities().flying && player.getAbilities().mayfly) {
				stop(player); // the client dropped vanilla flight on its own (landed / double-tapped): follow it
				// the same double-tap's toggle request may land after this: the cooldown keeps it from taking off again
				Saiyan.startCooldown(player, FLIGHT, SaiyanConfig.FLIGHT_TOGGLE_COOLDOWN);
				return;
			}
			grantAbilities(player);
		}
		if (Saiyan.boosting(player)) {
			if (!player.isSprinting()) {
				setBoost(player, false);
			} else if (now % 10 == 0) {
				com.projecthero.mod.saiyan.kit.SaiyanKit.boostTrail(player);
			}
		}
		player.resetFallDistance();
		double speed = last == null ? 0.0 : pos.distanceTo(last);
		if (speed > 20.0) {
			speed = 0.0;
		}
		if (speed > 0.6 && player.tickCount % 2 == 0) {
			ServerLevel level = (ServerLevel) player.level();
			Vec3 travel = pos.subtract(last);
			Vec3 dir = travel.lengthSqr() > 1.0e-6 ? travel.normalize() : player.getLookAngle();
			Vec3 tail = pos.add(0, player.getBbHeight() * 0.5, 0).subtract(dir.scale(1.0));
			level.sendParticles(Saiyan.dust(Saiyan.form(player).auraColor, 1.2f), tail.x, tail.y, tail.z, 2, 0.15, 0.15, 0.15, 0.0);
		}
	}

	private static boolean anyOtherFlightWants(ServerPlayer player) {
		return player.getAttachedOrElse(ModAttachments.FLYING, false)
				|| player.getAttachedOrElse(ModAttachments.HERO_FLYING, false)
				|| player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)
				|| player.getAttachedOrElse(ModAttachments.REPULSOR_BOOTS_FLYING, false)
				|| player.getAttachedOrElse(ModAttachments.MAX_STEEL_FLYING, false)
				|| player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_FLYING, false);
	}
}
