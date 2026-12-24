package com.projecthero.mod.ghostrider;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;

/**
 * What hurts Ghost Rider, and who is <i>guilty</i> (v0.16.5).
 *
 * <ul>
 *   <li>Fire and lava never hurt the host (transformed or not); transformed he can't drown either.</li>
 *   <li>v0.18.7: the full Spirit takes 80% less damage from everything else, as Thor; the Half Spirit (by day) 60% less, the A tier,
 *       through {@code HeroToughness.registerTier}; no fall damage (host or Rider) ({@code HeroToughness}).</li>
 *   <li>v0.18.7: in the hellfire pillar (a killing blow at night) nothing hurts him but {@code /kill} and the void.</li>
 *   <li>Chain Guard (v0.18.11): shots from the front are stopped dead; what else gets through is halved and a melee attacker is set alight.</li>
 *   <li>A creature under his Judgement Mark takes +25% from him.</li>
 *   <li>Guilt: any creature (or player) that hurts a Ghost Rider, a villager or a player earns 1 guilt, killing a villager
 *       or a player earns 5 (capped at 10, forgotten after 5 minutes without new sins). Guilt feeds Vengeance and the
 *       Penance Stare.</li>
 * </ul>
 * Fabric's {@code ALLOW_DAMAGE} is a veto, so a change cancels the hit and re-issues the new amount behind a re-entrancy
 * guard (the pattern every power here uses).
 */
public final class GhostRiderDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private record Guilt(int points, long at) {
	}

	private record Mark(UUID owner, long until) {
	}

	/** Creature UUID -> its guilt. */
	private static final Map<UUID, Guilt> GUILT = new ConcurrentHashMap<>();
	/** Entity id -> who marked it, and until when. */
	private static final Map<Integer, Mark> MARKS = new ConcurrentHashMap<>();

	private GhostRiderDamage() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(GhostRiderDamage::allowDamage);
		// v0.18.7 (user): at night the full Spirit can't die -- a pillar of hellfire, then he reforms (GhostRider#hellfirePillar); by day
		// the Half Spirit and the human die like anyone (and the squad knockdown, later in ALLOW_DEATH, still applies)
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !(entity instanceof ServerPlayer p) || !GhostRider.hellfirePillar(p, source));
		// v0.18.7 (user): the Half Spirit is A tier -- 60% less damage (the Chain Guard halves what is left)
		com.projecthero.mod.combat.HeroToughness.registerTier(GhostRider.KEY, p -> GhostRider.halfSpirit(p) && !GhostRider.inPillar(p)
				? com.projecthero.mod.combat.HeroToughness.A_TIER_FACTOR * (GhostRider.guardUp(p) ? GhostRiderConfig.GUARD_FACTOR : 1f) : 1.0);
		// v0.16.5 (user): "make ghost riders punches set enemies on fire" -- any hand-to-hand hit while he is transformed
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (blocked || taken <= 0f || !(source.getEntity() instanceof ServerPlayer gr) || source.getDirectEntity() != gr || gr == entity
					|| !source.is(DamageTypes.PLAYER_ATTACK) || !GhostRider.transformed(gr) || entity.fireImmune()) {
				return;
			}
			entity.igniteForSeconds(GhostRiderConfig.PUNCH_BURN_SECONDS);
			if (entity.level() instanceof net.minecraft.server.level.ServerLevel level) {
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, entity.getX(), entity.getY() + entity.getBbHeight() * 0.6,
						entity.getZ(), 8, entity.getBbWidth() * 0.3, entity.getBbHeight() * 0.25, entity.getBbWidth() * 0.3, 0.03);
			}
		});
		// v0.18.7: in the hellfire pillar he can't act -- no punches either
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
				!level.isClientSide() && GhostRider.inPillar(player) ? net.minecraft.world.InteractionResult.FAIL
						: net.minecraft.world.InteractionResult.PASS);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof AbstractVillager || entity instanceof Player) {
				sin(source.getEntity(), entity, GhostRiderConfig.GUILT_KILL);
			}
			GUILT.remove(entity.getUUID());
			MARKS.remove(entity.getId());
		});
	}

	static void clearSessionState() {
		GUILT.clear();
		MARKS.clear();
	}

	// ---------------------------------------------------------------- guilt

	/** The creature's guilt right now (0 = innocent). Hostile monsters are born guilty (at least 1). */
	public static int guilt(Entity e) {
		int base = e instanceof net.minecraft.world.entity.monster.Enemy ? 1 : 0;
		Guilt g = GUILT.get(e.getUUID());
		if (g == null) {
			return base;
		}
		long now = e.level().getGameTime();
		if (now - g.at() > GhostRiderConfig.GUILT_MEMORY_TICKS || now < g.at()) {
			GUILT.remove(e.getUUID());
			return base;
		}
		return Math.max(base, g.points());
	}

	/** Adds guilt (tests / the command). */
	public static void addGuilt(LivingEntity e, int points) {
		int base = guilt(e); // a monster's born guilt counts as its first point
		GUILT.put(e.getUUID(), new Guilt(Math.min(GhostRiderConfig.GUILT_MAX, base + points), e.level().getGameTime()));
	}

	private static void sin(Entity culprit, LivingEntity victim, int points) {
		if (!(culprit instanceof LivingEntity sinner) || sinner == victim || !sinner.isAlive()) {
			return;
		}
		if (sinner instanceof Player p && GhostRider.hasPower(p)) {
			return; // the Spirit judges, it is not judged
		}
		addGuilt(sinner, points);
	}

	// ---------------------------------------------------------------- Judgement Mark

	static void mark(ServerPlayer owner, LivingEntity e, int ticks) {
		MARKS.put(e.getId(), new Mark(owner.getUUID(), owner.level().getGameTime() + ticks));
	}

	/** Is {@code e} marked by any Ghost Rider right now? */
	public static boolean isMarked(Entity e) {
		Mark m = MARKS.get(e.getId());
		if (m == null) {
			return false;
		}
		if (m.until() < e.level().getGameTime()) {
			MARKS.remove(e.getId());
			return false;
		}
		return true;
	}

	private static boolean markedBy(Entity e, Entity attacker) {
		Mark m = MARKS.get(e.getId());
		return m != null && attacker != null && m.owner().equals(attacker.getUUID()) && isMarked(e);
	}

	// ---------------------------------------------------------------- the veto

	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (REENTRANT.get() || amount <= 0.0f || com.projecthero.mod.combat.HeroToughness.reissuing()) {
			return true;
		}
		if (GhostRiderJudgement.helpless(source.getEntity()) && source.getEntity() != entity) {
			return false; // v0.18.11: held by the throat or bound in his chains
		}
		// sins: hurting a Ghost Rider, a villager or a player
		if (entity instanceof AbstractVillager || entity instanceof Player) {
			sin(source.getEntity(), entity, GhostRiderConfig.GUILT_HURT);
		}
		boolean bypass = source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)
				|| source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		// combat (H won't turn him back for a while): a Ghost Rider hitting something, or something hitting him
		Entity culprit = source.getEntity();
		if (culprit instanceof ServerPlayer gr && gr != entity && GhostRider.hasPower(gr)) {
			GhostRider.markCombat(gr);
		}
		if (entity instanceof ServerPlayer gr && culprit != null && culprit != entity && GhostRider.hasPower(gr)
				&& !source.is(DamageTypeTags.IS_FIRE)) {
			GhostRider.markCombat(gr);
		}
		if (!(entity instanceof ServerPlayer player) || !GhostRider.hasPower(player)) {
			if (!bypass && markedBy(entity, source.getEntity())) {
				reissue(entity, source, amount * GhostRiderConfig.MARK_MULTIPLIER);
				return false;
			}
			return true;
		}
		if (bypass) {
			return true;
		}
		if (GhostRider.inPillar(player)) {
			return false; // v0.18.7: the pillar of hellfire can't be hit
		}
		if (source.is(DamageTypeTags.IS_FIRE)) {
			player.clearFire();
			return false;
		}
		if (source.is(DamageTypeTags.IS_FALL)) {
			player.resetFallDistance();
			return false; // v0.18.7: no fall damage, host or Rider
		}
		if (GhostRiderChain.guardStops(player, source)) {
			return false; // v0.18.11 Chain Guard: a shot from the front, in any form
		}
		if (!GhostRider.transformed(player)) {
			if (GhostRider.guardUp(player)) {
				reissue(player, source, amount * GhostRiderConfig.GUARD_FACTOR);
				return false;
			}
			return true; // the host: only fire, falls and the guard (above)
		}
		if (source.is(DamageTypeTags.IS_DROWNING)) {
			return false;
		}
		// v0.18.7 (user: "S tier powers to take 80% less damage such as ... Ghost Rider"): 20% of every hit while the Rider is out, as
		// Thor; the Chain Guard halves what is left
		boolean half = GhostRider.halfSpirit(player);
		float factor = com.projecthero.mod.combat.HeroToughness.DAMAGE_TAKEN_FACTOR;
		if (GhostRider.guardUp(player)) {
			Entity attacker = source.getDirectEntity();
			if (attacker instanceof LivingEntity le && le != player && le.distanceToSqr(player) < 36.0 && !le.fireImmune()) {
				le.igniteForSeconds(GhostRiderConfig.GUARD_BURN_SECONDS);
				((ServerLevel) player.level()).sendParticles(ParticleTypes.FLAME, le.getX(), le.getY() + le.getBbHeight() * 0.5, le.getZ(),
						10, 0.3, 0.4, 0.3, 0.04);
			}
			factor *= GhostRiderConfig.GUARD_FACTOR;
		}
		if (half) {
			return true; // v0.18.7: the Half Spirit's cut is the registered A tier (HeroToughness, late phase), shield included
		}
		float reduced = amount * factor;
		if (reduced < 0.05f) {
			return false;
		}
		reissue(player, source, reduced);
		return false;
	}

	/** The share of a hit that still reaches a Ghost Rider (1 = untouched): for the tests. */
	public static float takenFactor(ServerPlayer player) {
		if (!GhostRider.hasPower(player) || !GhostRider.transformed(player)) {
			return GhostRider.guardUp(player) ? GhostRiderConfig.GUARD_FACTOR : 1f;
		}
		if (GhostRider.halfSpirit(player)) {
			return com.projecthero.mod.combat.HeroToughness.takenFactor(player); // v0.18.7: the A tier
		}
		float f = com.projecthero.mod.combat.HeroToughness.DAMAGE_TAKEN_FACTOR;
		return GhostRider.guardUp(player) ? f * GhostRiderConfig.GUARD_FACTOR : f;
	}

	private static void reissue(LivingEntity entity, DamageSource source, float amount) {
		if (entity instanceof ServerPlayer player && source.scalesWithDifficulty()) {
			// Player#hurt scales a mob's hit by the difficulty BEFORE this veto sees it, and would scale the re-issued
			// amount again: hand it the pre-scaling amount so it lands once
			amount = switch (player.level().getDifficulty()) {
				case HARD -> amount / 1.5f;
				case EASY -> amount >= 2f ? 2f * (amount - 1f) : amount;
				default -> amount;
			};
		}
		REENTRANT.set(true);
		try {
			entity.hurt(source, amount);
		} finally {
			REENTRANT.set(false);
		}
	}
}
