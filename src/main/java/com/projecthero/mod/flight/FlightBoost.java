package com.projecthero.mod.flight;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.network.FlightBoostPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user): the one flight boost, shared by every flight in {@link FlightSpeeds}. A double press of the sprint key while
 * sprint-flying ({@code client.flight.FlightBoostClient}) switches it on; it stays on, with no time limit, until the sprint flight
 * ends. A flight that costs energy costs {@link #cost double} while it runs; a free flight stays free.
 *
 * <p>The flag is {@link ModAttachments#FLIGHT_BOOSTING}, synced to everyone and only present while somebody boosts.
 */
public final class FlightBoost {
	/** Two sprint-key presses within this many ticks count as the double press. */
	public static final int DOUBLE_PRESS_TICKS = 7;
	public static final float COST_MULTIPLIER = 2f;

	private FlightBoost() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playC2S().register(FlightBoostPayload.TYPE, FlightBoostPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(FlightBoostPayload.TYPE, (payload, context) -> request(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(FlightBoost::tick));
	}

	/** Boosting right now. Either side. */
	public static boolean on(Player p) {
		return p != null && p.getAttachedOrElse(ModAttachments.FLIGHT_BOOSTING, false) && sprintFlying(p);
	}

	/** Sprint-flying in a flight that can boost. Either side. */
	public static boolean sprintFlying(Player p) {
		return p != null && p.isSprinting() && FlightSpeeds.of(p) != null;
	}

	/** What to multiply a flight's energy cost by: 2 while boosting, else 1. */
	public static float cost(Player p) {
		return on(p) ? COST_MULTIPLIER : 1f;
	}

	/** The client's double press. True if the boost switched on. */
	public static boolean request(ServerPlayer p) {
		if (on(p) || !sprintFlying(p) || !powered(p)) {
			return false;
		}
		p.setAttached(ModAttachments.FLIGHT_BOOSTING, true);
		ServerLevel level = p.serverLevel();
		Vec3 back = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(p.getLookAngle().scale(0.8));
		if (com.projecthero.mod.ironman.SuitCloak.whisper(p, SoundEvents.WIND_CHARGE_BURST.value(), 0.9f, 0.6f)) {
			return true; // v0.18.11: no burst off a cloaked Iron Man
		}
		level.sendParticles(ParticleTypes.GUST, back.x, back.y, back.z, 1, 0, 0, 0, 0);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.9f, 0.6f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.7f, 0.7f);
		if (com.projecthero.mod.saiyan.Saiyan.isFlying(p)) {
			com.projecthero.mod.saiyan.kit.SaiyanKit.boostBurst(p);
		}
		return true;
	}

	/** Ends the boost when the sprint flight does. Public for the gametests. */
	public static void tick(ServerPlayer p) {
		FlightChunks.tick(p);
		if (p.hasAttached(ModAttachments.FLIGHT_BOOSTING) && (!on(p) || !p.isAlive() || !powered(p))) {
			stop(p);
		}
	}

	public static void stop(ServerPlayer p) {
		p.removeAttached(ModAttachments.FLIGHT_BOOSTING);
	}

	/** Has this flight anything left to boost on? (Most flights simply end when they run dry.) */
	private static boolean powered(ServerPlayer p) {
		FlightSpeeds f = FlightSpeeds.of(p);
		if (f == null || f.boost <= f.sprint) { // (Undead as just a head: no body left to burn)
			return false;
		}
		if (p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)) {
			String suit = com.projecthero.mod.ironman.IronManArmor.wornSuitId(p);
			if (f == FlightSpeeds.ironMan(suit)) {
				return !com.projecthero.mod.ironman.IronManEnergy.brownedOut(p, suit) && !com.projecthero.mod.ironman.IronManIntegrity.disabled(p, suit);
			}
		}
		if (f == FlightSpeeds.FLIGHT_POWER) {
			return com.projecthero.mod.hero.power.p03.FlightHandlers.hasLift(p);
		}
		return true;
	}
}
