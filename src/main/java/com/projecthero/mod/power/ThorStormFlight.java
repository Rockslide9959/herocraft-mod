package com.projecthero.mod.power;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user: "give thor powers limited flight without the hammer, give him a lightning trail when he flies, he can fly about 30
 * seconds before he falls to the ground and he has to wait 10 seconds before he can fly again, dont have a bar or visual timer or
 * anything just make it work please").
 *
 * <p><b>Storm flight</b>: a Thor with his kit ({@link ThorState#hasKit}) and no Mjolnir / Stormbreaker in hand double-taps Jump in the
 * air -- the same take-off as hammer flight -- and flies as ordinary Thor flight ({@link ModAttachments#FLYING}, so the shared
 * {@code FlightSpeeds.THOR} cruise / sprint / boost, poses and landings) for {@link #LIMIT_TICKS} 30 s. Then flight shuts off and he
 * drops (Thor never takes fall damage, {@link ThorPassives#onAllowDamage}). Whenever a storm flight ends -- run out, landed, toggled
 * off, an ultimate or a leap taking over, Erased -- the next one waits {@link #COOLDOWN_TICKS} 10 s and then has the full 30 s again.
 * Picking a weapon up mid-flight hands straight over to normal hammer flight (no limit, no wait). No Storm Energy drain: the time is
 * the limit.
 *
 * <p>No bar, no timer, no text: the clock and the wait live only on the server (two unsynced attachments); the one synced flag,
 * {@link ModAttachments#THOR_STORM_FLIGHT}, lets every viewer draw the lightning trail (client {@code ThorFlightTrail}). The server adds
 * the crackling sparks and a soft crackle; a refused take-off gives a tiny fizzle, the end a short spark burst. No static state.
 */
public final class ThorStormFlight {
	public static final int LIMIT_TICKS = 30 * 20;
	public static final int COOLDOWN_TICKS = 10 * 20;

	private ThorStormFlight() {
	}

	public static boolean active(net.minecraft.world.entity.player.Player player) {
		return player.getAttachedOrElse(ModAttachments.THOR_STORM_FLIGHT, false);
	}

	/** Ticks until storm flight may start again (0 = ready). */
	public static int waitTicks(ServerPlayer player) {
		long ready = player.getAttachedOrElse(ModAttachments.THOR_STORM_FLIGHT_READY, 0L);
		return (int) Math.max(0L, ready - player.level().getGameTime());
	}

	/** Ticks flown in the current storm flight. */
	public static int flownTicks(ServerPlayer player) {
		return player.getAttachedOrElse(ModAttachments.THOR_STORM_FLIGHT_TICKS, 0);
	}

	/** Who may take off without a weapon: Thor's kit, empty of Thor weapons (a scripted throw still counts as held). */
	public static boolean eligible(net.minecraft.world.entity.player.Player player) {
		return ThorState.hasKit(player) && !ThorPowers.isHoldingThorWeapon(player) && !ThorThrown.any(player);
	}

	/**
	 * The take-off (from {@link ThorPowers#toggleFlight}, not already flying, no weapon in hand). Returns true if he took off.
	 */
	static boolean tryTakeOff(ServerPlayer player) {
		if (!eligible(player)) {
			return false;
		}
		if (waitTicks(player) > 0) {
			fizzle(player);
			return false;
		}
		player.setAttached(ModAttachments.THOR_STORM_FLIGHT_TICKS, 0);
		player.setAttached(ModAttachments.THOR_STORM_FLIGHT, true);
		ThorPowers.startFlight(player);
		return true;
	}

	/** A weapon came back into his hand mid-flight: normal hammer flight from here, no limit and no wait. */
	static void handOff(ServerPlayer player) {
		player.setAttached(ModAttachments.THOR_STORM_FLIGHT, false);
		player.setAttached(ModAttachments.THOR_STORM_FLIGHT_TICKS, 0);
	}

	/**
	 * Called from the one flight-off choke point ({@code ThorPowers.setFlying(false)}): a storm flight that ends for any reason starts
	 * the 10 s wait.
	 */
	static void onFlightEnded(ServerPlayer player) {
		if (!active(player)) {
			return;
		}
		player.setAttached(ModAttachments.THOR_STORM_FLIGHT, false);
		player.setAttached(ModAttachments.THOR_STORM_FLIGHT_TICKS, 0);
		player.setAttached(ModAttachments.THOR_STORM_FLIGHT_READY, player.level().getGameTime() + COOLDOWN_TICKS);
		if (player.level() instanceof ServerLevel level) {
			double y = player.getY() + player.getBbHeight() * 0.5;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), y, player.getZ(), 26, 0.35, 0.5, 0.35, 0.25);
			level.sendParticles(ParticleTypes.END_ROD, player.getX(), y, player.getZ(), 4, 0.25, 0.35, 0.25, 0.04);
			level.playSound(null, player.getX(), y, player.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.35f, 1.7f);
		}
	}

	/**
	 * One flying tick while storm-flying (from {@link ThorPowers#serverTick}). Returns false once the 30 s are spent (the caller ends
	 * the flight). Also streams the trail's sparks and the crackle.
	 */
	static boolean tick(ServerPlayer player) {
		int flown = flownTicks(player) + 1;
		player.setAttached(ModAttachments.THOR_STORM_FLIGHT_TICKS, flown);
		if (flown >= LIMIT_TICKS) {
			return false;
		}
		trail(player, flown);
		return true;
	}

	/** Blue-white sparks streaming off behind him (the client draws the arcs), and a soft crackle now and then. */
	private static void trail(ServerPlayer player, int flown) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 v = player.getDeltaMovement();
		Vec3 back = v.lengthSqr() > 1.0E-4 ? v.normalize().scale(-0.7) : Vec3.ZERO;
		double x = player.getX() + back.x;
		double y = player.getY() + player.getBbHeight() * 0.5 + back.y;
		double z = player.getZ() + back.z;
		if ((flown & 1) == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 3, 0.18, 0.3, 0.18, 0.06);
		}
		if (flown % 5 == 0) {
			level.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0.12, 0.2, 0.12, 0.01);
		}
		if (flown % 22 == 0) {
			float pitch = 1.6f + player.getRandom().nextFloat() * 0.35f;
			level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.12f, pitch);
		}
	}

	/** A refused take-off during the wait: a tiny puff of sparks and a quiet fizz, nothing else. */
	private static void fizzle(ServerPlayer player) {
		if (player.level() instanceof ServerLevel level) {
			double y = player.getY() + player.getBbHeight() * 0.4;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), y, player.getZ(), 5, 0.2, 0.2, 0.2, 0.05);
			level.playSound(null, player.getX(), y, player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.15f, 1.8f);
		}
	}
}
