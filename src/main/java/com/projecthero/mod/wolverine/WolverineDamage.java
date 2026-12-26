package com.projecthero.mod.wolverine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/**
 * Wolverine's incoming-damage rules: 35% less physical damage (20% at the bone tier) (a further 20% during Rage, multiplied
 * -- 0.65 x 0.80, never additive-to-zero), 75% less fall damage, a further 30% off anything shield-
 * blockable while he holds the right-click claw guard (v0.13.9), and the emergency-heal triggers.
 * Fabric's {@code ALLOW_DAMAGE} is a boolean veto, so this uses the same cancel-and-re-apply-smaller
 * pattern as {@code PunisherDamage} / {@code SymbioteDamageRules}, behind a re-entrancy guard so the
 * reduced hit is never reduced again.
 *
 * <p>Fire is deliberately not reduced (he is not fire-immune -- the healing factor outpaces it), and
 * neither are magic / poison / wither / hunger (armour-bypassing damage): those are answered by the
 * regeneration and the debuff-shortening mixin instead.
 */
public final class WolverineDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private WolverineDamage() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(WolverineDamage::onAllowDamage);
		// Started by damage as well as the tick, so a single big hit cannot slip past the 5-tick scan.
		com.projecthero.mod.dampener.PowerHooks.AFTER.register((entity, source, baseAmount, dealtAmount, blocked) -> {
			if (Wolverine.deployingClaws()) {
				return; // v0.12.20: deploying the claws is not a fight -- no Rage, no combat timer
			}
			if (entity instanceof ServerPlayer p && Wolverine.hasPower(p)) {
				Wolverine.markCombat(p);
				Wolverine.markHurt(p);
				WolverineHealSounds.onHurt(p, source, dealtAmount); // v0.17.3: burns / big wounds sizzle as they close
				Wolverine.addRage(p, WolverineConfig.RAGE_PER_HIT);
				WolverineFocus.stop(p); // v0.18.2: being hit breaks Focus
				// v0.18.2: one hit of a quarter of his health tears a wound open (not the hit a Death Surge just answered: that is all raw flesh)
				if (dealtAmount >= p.getMaxHealth() * WolverineConfig.WOUND_FRACTION && p.isAlive()
						&& Wolverine.state(p).fleshStartedAt != p.level().getGameTime()) {
					WolverinePassives.openWound(p);
				}
			}
			if (source.getEntity() instanceof ServerPlayer attacker && attacker != entity && Wolverine.hasPower(attacker)) {
				Wolverine.markCombat(attacker);
				WolverineFocus.stop(attacker);
				Wolverine.addRage(attacker, WolverineConfig.RAGE_PER_HIT);
			}
		});
		com.projecthero.mod.dampener.PowerHooks.DEATH.register(WolverineDamage::allowDeath);
	}

	/**
	 * The Death Surge: a lethal hit is survived at 30% health. v0.15.18: every lethal hit, no cooldown -- but each surge costs
	 * Healing Factor ({@link WolverinePassives#surgeCost}), and with less than that left he dies normally. Public for the gametests.
	 *
	 * @return true to let him die
	 */
	public static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer p) || !Wolverine.hasPower(p)) {
			return true;
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)
				|| source.is(com.projecthero.mod.wolverine.chamber.AdamantiumChamber.ADAMANTIUM_POISONING)) {
			return true; // /kill and the void still kill
		}
		if (WolverinePassives.tryEmergency(p)) {
			p.setHealth(Math.max(1.0f, p.getMaxHealth() * WolverineConfig.EMERGENCY_HEAL_FRACTION));
			return false;
		}
		return true;
	}

	/**
	 * v0.12.43: a fall that would kill him leaves him at half a heart instead. The Healing Factor pool takes the damage (at most
	 * {@code FALL_SURVIVE_MAX_ABSORB}; anything beyond that is simply not taken), his legs turn to raw flesh and he is slowed.
	 * v0.18.2: the pool must cover it -- otherwise it is a lethal hit like any other (a Death Surge, if he can pay for one).
	 */
	public static boolean survivedLethalFall(ServerPlayer player, float damage) {
		var s = Wolverine.state(player);
		if (damage < player.getHealth() + player.getAbsorptionAmount() || s.healPool < Math.min(damage, WolverineConfig.FALL_SURVIVE_MAX_ABSORB)) {
			return false;
		}
		long now = player.level().getGameTime();
		var c = s.copy();
		c.healPool = Math.max(0.0f, s.healPool - Math.min(damage, WolverineConfig.FALL_SURVIVE_MAX_ABSORB));
		c.lastHurtAt = now;
		c.legFleshStartedAt = now;
		Wolverine.save(player, c);
		player.setAbsorptionAmount(0.0f);
		player.setHealth(1.0f);
		player.fallDistance = 0.0f;
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,
				WolverineConfig.FALL_SLOW_TICKS, WolverineConfig.FALL_SLOW_AMPLIFIER, true, false, false));
		if (player.level() instanceof net.minecraft.server.level.ServerLevel level) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_BIG_FALL,
					net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 0.6f);
			level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.65f, 0.0f, 0.02f), 1.6f),
					player.getX(), player.getY() + 0.3, player.getZ(), 40, 0.5, 0.3, 0.5, 0.1);
		}
		WolverineHealSounds.surge(player); // v0.17.3: the legs knitting back
		return true;
	}

	private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (REENTRANT.get() || !(entity instanceof ServerPlayer player) || amount <= 0f || !Wolverine.hasPower(player)) {
			return true;
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)
				|| source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (Wolverine.inChamber(player)) {
			return false; // v0.18.2: sealed in the Adamantium Chamber, only the chamber itself can kill him
		}
		if (Wolverine.invulnerable(player)) {
			return false; // the resurrection window: nothing can hurt him (the void and /kill excepted above)
		}
		float factor = 1.0f;
		// v0.13.9: the right-click claw guard -- stacks multiplicatively with the passive reduction below
		boolean blocked = WolverineBlock.blocks(player, source);
		if (blocked) {
			factor *= 1.0f - WolverineConfig.BLOCK_DAMAGE_REDUCTION;
		}
		if (source.is(DamageTypes.FALL)) {
			factor *= 1.0f - WolverineConfig.FALL_REDUCTION;
		} else if (!source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypeTags.BYPASSES_ARMOR)) {
			factor *= 1.0f - (Wolverine.adamantium(player) ? WolverineConfig.DAMAGE_REDUCTION : WolverineConfig.BONE_DAMAGE_REDUCTION);
			if (Wolverine.raging(player)) {
				factor *= 1.0f - WolverineConfig.RAGE_DAMAGE_REDUCTION;
			}
		}
		if (factor >= 0.999f) {
			return true;
		}
		float reduced = amount * factor;
		if (reduced < 0.1f) {
			return false;
		}
		if (source.is(DamageTypes.FALL) && survivedLethalFall(player, reduced)) {
			return false;
		}
		REENTRANT.set(true);
		try {
			if (player.hurt(source, reduced) && blocked) {
				WolverineBlock.onBlockedHit(player);
			}
		} finally {
			REENTRANT.set(false);
		}
		return false;
	}
}
