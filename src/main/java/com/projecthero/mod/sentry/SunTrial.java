package com.projecthero.mod.sentry;

import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.mind.SunClimb;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.12 (user): "getting the sentry powers players need to beat a mindscape mini game trial thing in order to not have the void take over immediately".
 * Drinking the Sentry Serum makes him the Sentry and pulls him into his own mind at once: the climb to the sun ({@link SunClimb}, played on his
 * client, {@code client.sentry.mind.MindScene}). His body kneels where it is and nothing can hurt it. This is the authority:
 * <ul>
 *   <li><b>Won</b> (not sooner than {@link SentryConfig#SUN_TRIAL_MIN_TICKS}, and only from the top): the power is his.</li>
 *   <li><b>Lost</b>, too quick to be true, or nothing heard for {@link SentryConfig#SUN_TRIAL_MAX_TICKS}: the Void takes the body there and then. He
 *   keeps the power; he has to beat it in the Shame Rooms first.</li>
 *   <li>Logging out doesn't settle it: the climb starts again from the bottom when he is back.</li>
 * </ul>
 * Only the serum asks for it: the power given by a command comes without.
 */
public final class SunTrial {
	/** What a report did. */
	public enum Result {
		IGNORED, WON, LOST
	}

	private SunTrial() {
	}

	/** Client-safe: the state is synced. */
	public static boolean running(SentryState s) {
		return s != null && s.hasPower && s.sunTrialStart != 0L && !s.inTakeover();
	}

	public static boolean running(Player p) {
		return running(Sentry.peek(p));
	}

	/** From the serum, right after the grant. */
	public static void begin(ServerPlayer p) {
		if (p.isPassenger()) {
			p.stopRiding();
		}
		start(p);
		p.serverLevel().sendParticles(Sentry.dust(Sentry.GOLD, 1.6f), p.getX(), p.getY() + 1.0, p.getZ(), 40, 0.5, 0.8, 0.5, 0.0);
		Sentry.sound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 0.6f);
		Sentry.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.7f);
	}

	private static void start(ServerPlayer p) {
		long now = Math.max(1L, Sentry.now(p));
		SentryState n = Sentry.state(p).copy();
		n.sunTrialStart = now;
		n.kneelUntil = now + SentryConfig.SUN_TRIAL_MAX_TICKS;
		Sentry.save(p, n);
	}

	/** Back after a log-out (or a respawn): from the bottom again. */
	static void restart(ServerPlayer p) {
		if (running(Sentry.state(p))) {
			start(p);
		}
	}

	/** The client's word ({@code reached}: the highest piece he stood on). */
	public static Result report(ServerPlayer p, boolean won, int reached) {
		SentryState s = Sentry.state(p);
		if (!running(s)) {
			return Result.IGNORED;
		}
		if (won && reached >= SunClimb.PIECES - 1 && Sentry.now(p) - s.sunTrialStart >= SentryConfig.SUN_TRIAL_MIN_TICKS) {
			win(p);
			return Result.WON;
		}
		lose(p);
		return Result.LOST;
	}

	/** Every tick of the Sentry: true while he is in there (nothing else of his runs). */
	static boolean tick(ServerPlayer p) {
		SentryState s = Sentry.state(p);
		if (!running(s)) {
			return false;
		}
		long ran = Sentry.now(p) - s.sunTrialStart;
		if (ran > SentryConfig.SUN_TRIAL_MAX_TICKS || ran < 0L) {
			lose(p);
			return true;
		}
		Vec3 v = p.getDeltaMovement();
		if (v.x != 0 || v.z != 0 || v.y > 0) {
			AbilityHelpers.launchSelf(p, new Vec3(0, Math.min(0, v.y), 0));
		}
		p.resetFallDistance();
		p.clearFire();
		p.setAirSupply(p.getMaxAirSupply());
		p.getFoodData().setExhaustion(0f);
		if (ran % 10 == 0) {
			float k = Math.min(1f, ran / 1200f); // the gold round him thins, the dark thickens
			p.serverLevel().sendParticles(Sentry.dust(Sentry.GOLD, 1.0f), p.getX(), p.getY() + 0.9, p.getZ(), 4, 0.4, 0.6, 0.4, 0.0);
			p.serverLevel().sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 0.3, p.getZ(), 1 + Math.round(4 * k), 0.5, 0.3, 0.5, 0.0);
		}
		return true;
	}

	private static SentryState over(ServerPlayer p) {
		SentryState n = Sentry.state(p).copy();
		n.sunTrialStart = 0L;
		n.kneelUntil = 0L;
		return n;
	}

	private static void win(ServerPlayer p) {
		SentryState n = over(p);
		n.voidLevel = 0f;
		n.sun = SentryConfig.SUN_MAX;
		n.kneelUntil = Sentry.now(p) + 20;
		Sentry.save(p, n);
		Vec3 c = p.position().add(0, 1, 0);
		p.serverLevel().sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		p.serverLevel().sendParticles(Sentry.dust(Sentry.GOLD, 2.0f), c.x, c.y, c.z, 70, 1.0, 1.2, 1.0, 0.0);
		p.serverLevel().sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 40, 0.6, 0.9, 0.6, 0.12);
		Sentry.sound(p, SoundEvents.TOTEM_USE, 0.8f, 1.4f);
		Sentry.welcome(p);
	}

	private static void lose(ServerPlayer p) {
		Sentry.save(p, over(p));
		p.displayClientMessage(Component.translatable("message.projecthero.sentry.sun_trial.lost").withStyle(ChatFormatting.DARK_RED), false);
		if (Sentry.free(p)) { // the Void never takes a creative player
			Sentry.welcome(p);
			return;
		}
		SentryState n = Sentry.state(p).copy();
		n.voidLevel = SentryConfig.VOID_MAX;
		Sentry.save(p, n);
		if (!VoidTakeover.tryBegin(p)) { // (spawn protection: it waits just under the edge)
			Sentry.welcome(p);
		}
	}

	/** Nothing reaches the body while he is away (except {@code /kill} and the bottom of the world). */
	static boolean untouchable(LivingEntity entity, DamageSource source) {
		return entity instanceof ServerPlayer p && !SentryReform.absolute(source) && running(p);
	}
}
