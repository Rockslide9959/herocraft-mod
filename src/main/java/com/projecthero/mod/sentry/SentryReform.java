package com.projecthero.mod.sentry;

import java.util.ArrayList;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.network.SentryFxPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: what a killing blow does to him (never {@code /kill}, never falling out of the world), asked before anything else, a Totem of
 * Undying included -- so the totem is kept:
 * <ul>
 *   <li><b>The Sentry: Reform.</b> He bursts into light and rebuilds over {@link SentryConfig#REFORM_TICKS} ticks, out of reach of any harm,
 *   and is back at half health. It needs {@link SentryConfig#REFORM_SUN} Sun and burns all of it, adds {@link SentryConfig#REFORM_VOID} Void
 *   (at 100 the Void takes over once he is whole) and works again 10 minutes later (a saved time, like every cooldown).</li>
 *   <li><b>Merged with the Void by choice:</b> it doesn't kill him -- the Void takes the body.</li>
 *   <li><b>The takeover:</b> nothing kills it ({@link VoidTakeover}); this is only the last net under that.</li>
 * </ul>
 */
public final class SentryReform {
	private static final ResourceLocation PHASE = ProjectHeroMod.id("sentry_reform");

	private SentryReform() {
	}

	static void initialize() {
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(PHASE, Event.DEFAULT_PHASE);
		com.projecthero.mod.dampener.PowerHooks.DEATH.register(PHASE, (entity, source, amount) -> !(entity instanceof ServerPlayer p) || !averted(p, source));
	}

	/** Whether nothing of his may stop this one. */
	static boolean absolute(DamageSource source) {
		return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD);
	}

	/** A killing blow: true if he doesn't die of it. */
	private static boolean averted(ServerPlayer p, DamageSource source) {
		if (!Sentry.hasPower(p) || source.is(DamageTypes.GENERIC_KILL)) {
			return false;
		}
		if (Sentry.inTakeover(p)) {
			p.setHealth(p.getMaxHealth());
			return true;
		}
		if (absolute(source)) {
			return false;
		}
		if (Sentry.merged(p)) {
			p.setHealth(1f); // (the Void takes only the living)
			if (VoidTakeover.tryBegin(p)) {
				return true;
			}
			p.setHealth(0f);
			return false;
		}
		return begin(p);
	}

	/** Light, or gathering back out of it. Client-safe. */
	public static boolean reforming(Player player) {
		SentryState s = Sentry.peek(player);
		return s != null && s.hasPower && s.reformUntil > player.level().getGameTime();
	}

	/** Ticks since he burst, or -1 (a little past the end too, for the glow fading). Client-safe. */
	public static float age(Player player, float partial) {
		SentryState s = Sentry.peek(player);
		if (s == null || !s.hasPower || s.reformUntil == 0L) {
			return -1f;
		}
		float age = player.level().getGameTime() - (s.reformUntil - SentryConfig.REFORM_TICKS) + partial;
		return age > SentryConfig.REFORM_TICKS + 14 ? -1f : Math.max(0f, age);
	}

	/** A killing blow right now would be a Reform. Client-safe (the HUD). */
	public static boolean ready(Player player) {
		SentryState s = Sentry.peek(player);
		return s != null && s.hasPower && !s.voidForm && !s.inTakeover() && !reforming(player) && s.sun >= SentryConfig.REFORM_SUN
				&& Sentry.cooldownRemaining(player, SentryAbilityManager.REFORM) == 0;
	}

	private static boolean begin(ServerPlayer p) {
		if (!ready(p)) {
			return false;
		}
		Sentry.clearTransient(p);
		p.setHealth(Math.max(1f, p.getMaxHealth() * SentryConfig.REFORM_HEALTH));
		p.clearFire();
		p.setTicksFrozen(0);
		p.setAirSupply(p.getMaxAirSupply());
		for (Holder<MobEffect> bad : new ArrayList<>(p.getActiveEffects()).stream().map(MobEffectInstance::getEffect)
				.filter(e -> e.value().getCategory() == MobEffectCategory.HARMFUL).toList()) {
			p.removeEffect(bad);
		}
		if (p.isPassenger()) {
			p.stopRiding();
		}
		long now = Sentry.now(p);
		SentryState n = Sentry.state(p).copy();
		n.reformUntil = now + SentryConfig.REFORM_TICKS;
		n.sun = 0f;
		n.voidLevel = Math.min(SentryConfig.VOID_MAX, n.voidLevel + SentryConfig.REFORM_VOID); // flat; at 100 the takeover waits until he is whole
		n.abilityReadyAt.put(SentryAbilityManager.REFORM, now + SentryConfig.REFORM_COOLDOWN);
		Sentry.save(p, n);
		Vec3 at = p.position();
		SentryFx.send(p.serverLevel(), SentryFxPayload.REFORM, at, p.getBbHeight(), SentryConfig.REFORM_TICKS, new Vec3(p.yBodyRot, 0, 0), p.getId());
		p.serverLevel().sendParticles(ParticleTypes.FLASH, at.x, at.y + 1.0, at.z, 1, 0, 0, 0, 0);
		Sentry.sound(p, SoundEvents.TOTEM_USE, 0.7f, 1.5f);
		Sentry.sound(p, SoundEvents.AMETHYST_BLOCK_BREAK, 1.2f, 0.7f);
		return true;
	}

	/** Every tick of the Sentry: true while he is light (nothing else of his runs). */
	static boolean tick(ServerPlayer p) {
		SentryState s = Sentry.state(p);
		if (s.reformUntil == 0L) {
			return false;
		}
		long left = s.reformUntil - Sentry.now(p);
		if (left > 0) {
			AbilityHelpers.launchSelf(p, Vec3.ZERO); // held where he burst
			p.resetFallDistance();
			p.clearFire();
			if (left == 12) {
				Sentry.sound(p, SoundEvents.BEACON_ACTIVATE, 0.9f, 1.7f);
			} else if (left % 6 == 0) {
				Sentry.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.5f - left * 0.018f);
			}
			return true;
		}
		if (left == 0) {
			Sentry.sound(p, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, 0.6f, 1.5f);
			if (s.voidLevel >= SentryConfig.VOID_MAX) {
				VoidTakeover.tryBegin(p);
			}
		} else if (left < -20) {
			SentryState n = s.copy();
			n.reformUntil = 0L;
			Sentry.save(p, n);
		}
		return false;
	}

	/** Nothing hurts light. */
	static boolean untouchable(LivingEntity entity, DamageSource source) {
		return entity instanceof ServerPlayer p && !absolute(source) && reforming(p);
	}
}
