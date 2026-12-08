package com.projecthero.mod.wolverine;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the three moves of the revamp. Each is one animation clip ({@code WolverineClawPose}, started by one action stamp) and every hit
 * is scheduled on the tick the claws visibly reach the target. While one runs no other claw move starts ({@link WolverineAbilities#lock}).
 * Who may be hit, grabbed and thrown is {@code AbilityHelpers.enemiesAround}'s rule: no squadmates, nobody with PvP off, nobody in creative.
 */
public final class WolverineCombos {
	/** Action stamps (synced {@code WolverineState.lastAction}) the client animates. */
	public static final int ACT_RUSH = 21;
	public static final int ACT_IMPALE = 22;
	public static final int ACT_BARRAGE = 23;
	/** The stab found nothing: no lift, he just draws the claws back. */
	public static final int ACT_IMPALE_MISS = 24;

	private WolverineCombos() {
	}

	private static Vec3 flatLook(ServerPlayer player) {
		return Vec3.directionFromRotation(0.0f, player.getYRot());
	}

	/** The lunge into a stab: closes the gap to whoever stands nearest ahead, so the claws really reach them. Nobody in range, no lunge. */
	private static void closeIn(ServerPlayer player, double range) {
		List<LivingEntity> ahead = WolverineAbilities.inCone(player, range, 0.6);
		if (ahead.isEmpty()) {
			return;
		}
		LivingEntity t = ahead.get(0);
		Vec3 to = t.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
		double gap = to.length() - t.getBbWidth() * 0.5 - 0.85;
		if (gap > 0.1) {
			Vec3 push = to.normalize().scale(Math.min(1.3, gap * 0.52)); // ground friction carries it about twice this far in four ticks
			AbilityHelpers.launchSelf(player, new Vec3(push.x, player.getDeltaMovement().y, push.z));
		}
	}

	// ---------------- R: Claw Rush ----------------

	public static void clawRush(ServerPlayer player) {
		if (!WolverineAbilities.prepare(player, WolverineAbilities.RUSH, "projecthero.wolverine.ability.claw_rush", true)) {
			return;
		}
		Wolverine.triggerCooldown(player, WolverineAbilities.RUSH, WolverineConfig.RUSH_COOLDOWN);
		int[] hits = WolverineConfig.RUSH_HITS;
		WolverineAbilities.lock(player, hits[hits.length - 1] + 1);
		Wolverine.markAction(player, ACT_RUSH);
		for (int i = 0; i < hits.length; i++) {
			final int n = i;
			WolverineScheduler.schedule(player, hits[i] - WolverineConfig.RUSH_PUSH_LEAD, () -> rushStep(player));
			WolverineScheduler.schedule(player, hits[i], () -> rushSlash(player, n));
		}
	}

	/** The step into each slash: forward, unless something already stands at his claws. */
	private static void rushStep(ServerPlayer player) {
		List<LivingEntity> ahead = WolverineAbilities.inBox(player, 1.2, 1.2);
		if (!ahead.isEmpty()) {
			return;
		}
		Vec3 push = flatLook(player).scale(WolverineConfig.RUSH_PUSH);
		AbilityHelpers.launchSelf(player, new Vec3(push.x, player.getDeltaMovement().y, push.z));
	}

	private static void rushSlash(ServerPlayer player, int n) {
		boolean last = n == WolverineConfig.RUSH_DAMAGE.length - 1;
		WolverineAbilities.slashFx(player, 1.6, last ? 0.0 : n == 0 ? 0.5 : -0.5, last ? 0.75f : 1.0f + 0.15f * n);
		for (LivingEntity t : WolverineAbilities.inBox(player, WolverineConfig.RUSH_RANGE, WolverineConfig.STRIKE_WIDTH)) {
			WolverineAbilities.strike(player, t, WolverineConfig.RUSH_DAMAGE[n], last ? 0.8 : 0.1);
		}
	}

	// ---------------- G: Impale ----------------

	public static void impale(ServerPlayer player) {
		if (!WolverineAbilities.prepare(player, WolverineAbilities.IMPALE, "projecthero.wolverine.ability.impale", true)) {
			return;
		}
		Wolverine.triggerCooldown(player, WolverineAbilities.IMPALE, WolverineConfig.IMPALE_COOLDOWN);
		WolverineAbilities.lock(player, WolverineConfig.IMPALE_THROW_TICK + 2);
		Wolverine.markAction(player, ACT_IMPALE);
		AbilityHelpers.sound(player, SoundEvents.WOLF_GROWL, 0.6f, 0.9f);
		closeIn(player, WolverineConfig.IMPALE_RANGE);
		WolverineScheduler.schedule(player, WolverineConfig.IMPALE_STAB_TICK, () -> stab(player));
	}

	/** Too big, or a boss: it takes both hits but its feet stay on the ground. */
	public static boolean liftable(LivingEntity t) {
		return t.getMaxHealth() < WolverineConfig.POUNCE_BOSS_HEALTH && !com.projecthero.mod.titanshifter.TitanCombat.isBoss(t)
				&& t.getBbWidth() <= WolverineConfig.IMPALE_MAX_WIDTH && t.getBbHeight() <= WolverineConfig.IMPALE_MAX_HEIGHT;
	}

	private static void stab(ServerPlayer player) {
		List<LivingEntity> targets = WolverineAbilities.inCone(player, WolverineConfig.IMPALE_RANGE, 0.6);
		AbilityHelpers.sound(player, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.9f, 1.2f);
		LivingEntity target = targets.isEmpty() ? null : targets.get(0);
		// a hit swallowed by the damage cooldown of a legitimate player target still runs him through (as the Claw Dash grab)
		if (target == null || !WolverineAbilities.strike(player, target, WolverineConfig.IMPALE_STAB_DAMAGE, 0.0)
				&& !(target instanceof ServerPlayer && target.isAlive())) {
			Wolverine.markAction(player, ACT_IMPALE_MISS);
			Wolverine.triggerCooldown(player, WolverineAbilities.IMPALE, WolverineConfig.IMPALE_MISS_COOLDOWN);
			WolverineAbilities.lock(player, 4);
			return;
		}
		AbilityHelpers.sound(player, SoundEvents.TRIDENT_HIT, 0.8f, 0.8f);
		boolean lift = liftable(target);
		int held = WolverineConfig.IMPALE_THROW_TICK - WolverineConfig.IMPALE_STAB_TICK;
		if (lift) {
			target.stopRiding();
			target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, held + 2, 9, true, false, false));
			target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, held + 2, 9, true, false, false));
			for (int i = 1; i < held; i++) {
				final float up = Math.min(1.0f, i / 8.0f);
				WolverineScheduler.schedule(player, i, () -> hold(player, target, up));
			}
		}
		WolverineScheduler.schedule(player, held, () -> tearOut(player, target, lift));
	}

	private static boolean onClaws(ServerPlayer player, LivingEntity target) {
		return target.isAlive() && !target.isRemoved() && target.level() == player.level() && target.distanceToSqr(player) < 36.0;
	}

	/** Carried on the claws: up off the ground in front of him, in step with the raised arms of the clip. */
	private static void hold(ServerPlayer player, LivingEntity target, float up) {
		if (!onClaws(player, target)) {
			return;
		}
		float ease = up * up * (3.0f - 2.0f * up);
		Vec3 to = player.position().add(flatLook(player).scale(1.15 + target.getBbWidth() * 0.3)).add(0.0, 1.15 * ease, 0.0);
		Vec3 gap = to.subtract(target.position());
		target.fallDistance = 0.0f;
		if (target instanceof ServerPlayer) { // their own client owns their position: steer them by velocity
			target.setDeltaMovement(gap.length() > 1.5 ? gap.normalize().scale(1.5) : gap.scale(0.8));
		} else {
			if (target.level().noCollision(target, target.getBoundingBox().move(gap))) {
				target.setPos(to.x, to.y, to.z);
			}
			target.setDeltaMovement(Vec3.ZERO);
		}
		target.hurtMarked = true;
	}

	private static void tearOut(ServerPlayer player, LivingEntity target, boolean lift) {
		if (!onClaws(player, target)) {
			return;
		}
		WolverineAbilities.strike(player, target, WolverineConfig.IMPALE_THROW_DAMAGE, 0.0);
		AbilityHelpers.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.7f);
		if (lift) {
			Vec3 v = flatLook(player).scale(WolverineConfig.IMPALE_THROW_SPEED);
			target.setDeltaMovement(v.x, WolverineConfig.IMPALE_THROW_UP, v.z);
			target.hasImpulse = true;
			target.hurtMarked = true;
		}
		if (player.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.6), target.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
		}
	}

	// ---------------- Z: Berserker Barrage ----------------

	public static void barrage(ServerPlayer player) {
		if (!WolverineAbilities.prepare(player, WolverineAbilities.BARRAGE, "projecthero.wolverine.ability.berserker_barrage", true)) {
			return;
		}
		Wolverine.triggerCooldown(player, WolverineAbilities.BARRAGE, WolverineConfig.BARRAGE_COOLDOWN);
		int end = WolverineConfig.BARRAGE_FIRST_HIT + (WolverineConfig.BARRAGE_STRIKES - 1) * WolverineConfig.BARRAGE_INTERVAL_TICKS;
		WolverineAbilities.lock(player, end + 2);
		Wolverine.markAction(player, ACT_BARRAGE);
		AbilityHelpers.sound(player, SoundEvents.WOLF_GROWL, 0.9f, 0.6f);
		closeIn(player, WolverineConfig.BARRAGE_RANGE);
		for (int i = 0; i < end; i += 3) { // feet planted until the last strike
			WolverineScheduler.schedule(player, i, () -> player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 6, true, false, false)));
		}
		Set<Integer> bleeding = new HashSet<>();
		for (int i = 0; i < WolverineConfig.BARRAGE_STRIKES; i++) {
			final int n = i;
			WolverineScheduler.schedule(player, WolverineConfig.BARRAGE_FIRST_HIT + i * WolverineConfig.BARRAGE_INTERVAL_TICKS, () -> barrageStrike(player, n, bleeding));
		}
	}

	private static void barrageStrike(ServerPlayer player, int n, Set<Integer> bleeding) {
		boolean last = n == WolverineConfig.BARRAGE_STRIKES - 1;
		WolverineAbilities.slashFx(player, 1.7, n % 2 == 0 ? 0.35 : -0.35, last ? 0.7f : 1.2f + 0.05f * n);
		for (LivingEntity t : WolverineAbilities.inBox(player, WolverineConfig.BARRAGE_RANGE, WolverineConfig.STRIKE_WIDTH)) {
			// nothing is knocked out of the flurry until the last strike throws it back
			if (WolverineAbilities.strike(player, t, WolverineConfig.BARRAGE_DAMAGE, last ? 1.0 : 0.0) && bleeding.add(t.getId())) {
				WolverineShiftAbilities.lacerate(player, t);
			}
		}
	}
}
