package com.projecthero.mod.doctordoom;

import java.util.List;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: every hit Doctor Doom's side lands goes through here: who may be hit ({@link BossTargets#isVictim}, never Doom's own
 * Doombots, clones, cores or variants) and the <b>per-hit cap</b> -- a player never takes more than {@link DoomTuning#HIT_CAP}
 * of their max health from one hit (before armour), so the hardest boss in the mod is hard but never one-shots anyone.
 */
public final class DoomCombat {
	/** Stamped on everything fighting for Doom (Doombots, demons, variants, clones). */
	public static final String DOOM_SIDE = "projecthero.doom_side";

	private DoomCombat() {
	}

	public static boolean isDoomSide(Entity e) {
		return e != null && (e.getTags().contains(DOOM_SIDE) || e instanceof com.projecthero.mod.doctordoom.entity.DoctorDoomEntity
				|| e instanceof com.projecthero.mod.doctordoom.entity.DoombotEntity && !(e instanceof DoomAlly) || e instanceof com.projecthero.mod.doctordoom.entity.DoomCoreEntity);
	}

	/** v0.18.11: a player wearing Doom's armour, or something he called up ({@link DoomAlly}): those hit by the players' rules. */
	public static boolean playerSide(Entity attacker) {
		return attacker instanceof Player || attacker instanceof DoomAlly;
	}

	public static boolean mayHit(Entity attacker, Entity victim) {
		if (attacker instanceof Player) {
			return HeroTargets.canHarm(attacker, victim); // v0.18.11: aimed by a player
		}
		if (attacker instanceof DoomAlly ally) {
			return ally.wielder() != null && HeroTargets.isHostile(ally.wielder(), victim); // v0.18.11: picks its own targets
		}
		return !isDoomSide(victim) && BossTargets.isVictim(attacker, victim);
	}

	/** The capped amount a hit of {@code amount} may do to {@code victim}. */
	public static float capped(LivingEntity victim, float amount) {
		return capped(victim, amount, false);
	}

	/** v0.18.8: two caps -- ordinary hits {@link DoomTuning#HIT_CAP}, telegraphed set pieces {@link DoomTuning#BIG_HIT_CAP}. */
	public static float capped(LivingEntity victim, float amount, boolean big) {
		if (victim instanceof Player) {
			return Math.min(amount, victim.getMaxHealth() * DoomTuning.cap(big));
		}
		return amount;
	}

	/**
	 * The amount to pass to {@code hurt} so that, after vanilla's difficulty scaling of mob hits on players (Easy: a/2+1, Hard: x1.5),
	 * the hit still lands at most {@link DoomTuning#HIT_CAP} of the victim's max health.
	 */
	public static float cappedFor(LivingEntity victim, DamageSource src, float amount) {
		return cappedFor(victim, src, amount, false);
	}

	public static float cappedFor(LivingEntity victim, DamageSource src, float amount, boolean big) {
		if (!(victim instanceof Player) || !src.scalesWithDifficulty()) {
			return capped(victim, amount, big);
		}
		net.minecraft.world.Difficulty d = victim.level().getDifficulty();
		float cap = victim.getMaxHealth() * DoomTuning.cap(big);
		return switch (d) {
			case HARD -> Math.min(amount * 1.5f, cap) / 1.5f;
			case EASY -> {
				float scaled = Math.min(Math.min(amount / 2f + 1f, amount), cap);
				yield scaled <= 2f ? scaled : (scaled - 1f) * 2f;
			}
			default -> capped(victim, amount, big);
		};
	}

	/**
	 * One hit from {@code attacker} (Doom, a Doombot, a projectile's owner). {@code rapid} clears the victim's hurt cooldown first
	 * (beams and shocks that tick faster than vanilla's half second). Returns whether it landed.
	 */
	public static boolean hit(LivingEntity attacker, LivingEntity victim, float amount, boolean rapid) {
		return hit(attacker, victim, amount, rapid, false);
	}

	/** v0.18.8: {@code big} = a named, telegraphed set piece (the higher cap). */
	public static boolean hit(LivingEntity attacker, LivingEntity victim, float amount, boolean rapid, boolean big) {
		if (!(victim.level() instanceof ServerLevel level) || !mayHit(attacker, victim)) {
			return false;
		}
		if (playerSide(attacker)) {
			return playerHit(attacker, victim, amount, rapid);
		}
		DamageSource src = attacker == null ? level.damageSources().magic() : level.damageSources().mobAttack(attacker);
		return hit(victim, src, amount, rapid, big);
	}

	/** v0.18.11: a hit for the player's side, dealt as the player's own (his kill, his squad's rules), whoever threw it. */
	private static boolean playerHit(LivingEntity attacker, LivingEntity victim, float amount, boolean rapid) {
		ServerPlayer owner = attacker instanceof ServerPlayer p ? p : ((DoomAlly) attacker).wielder();
		if (owner == null) {
			return false;
		}
		DamageSource src = victim.level().damageSources().playerAttack(owner);
		if (attacker != owner) {
			src = new DamageSource(src.typeHolder(), attacker, owner);
		}
		return rapid ? AbilityHelpers.hurtBurst(owner, victim, src, amount) : AbilityHelpers.hurt(owner, victim, src, amount);
	}

	public static boolean hit(LivingEntity victim, DamageSource src, float amount, boolean rapid) {
		return hit(victim, src, amount, rapid, false);
	}

	public static boolean hit(LivingEntity victim, DamageSource src, float amount, boolean rapid, boolean big) {
		if (rapid) {
			victim.invulnerableTime = 0;
		}
		return victim.hurt(src, cappedFor(victim, src, amount, big));
	}

	/** {@link #blast} for a set piece (the higher cap). */
	public static int bigBlast(ServerLevel level, LivingEntity attacker, Vec3 at, double radius, float amount, double push) {
		int n = 0;
		for (LivingEntity v : around(level, attacker, at, radius)) {
			if (hit(attacker, v, amount, false, true)) {
				n++;
				Vec3 out = v.position().subtract(at);
				out = out.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 0) : out.normalize();
				v.push(out.x * push, 0.35 * push, out.z * push);
				v.hurtMarked = true;
			}
		}
		return n;
	}

	/** Every victim of {@code attacker} within {@code radius} of {@code at}. */
	public static List<LivingEntity> around(ServerLevel level, LivingEntity attacker, Vec3 at, double radius) {
		AABB box = new AABB(at, at).inflate(radius);
		double r2 = radius * radius;
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> mayHit(attacker, e) && e.distanceToSqr(at) <= r2);
	}

	/** Hits every victim within {@code radius} of {@code at} (an area blast), with a push out and up. */
	public static int blast(ServerLevel level, LivingEntity attacker, Vec3 at, double radius, float amount, double push) {
		int n = 0;
		for (LivingEntity v : around(level, attacker, at, radius)) {
			if (hit(attacker, v, amount, false)) {
				n++;
				Vec3 out = v.position().subtract(at);
				out = out.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 0) : out.normalize();
				v.push(out.x * push, 0.35 * push, out.z * push);
				v.hurtMarked = true;
			}
		}
		return n;
	}

	/** Victims along a ray (a beam): every living thing within {@code width} of the segment. */
	public static List<LivingEntity> alongRay(ServerLevel level, LivingEntity attacker, Vec3 from, Vec3 to, double width) {
		AABB box = new AABB(from, to).inflate(width);
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> mayHit(attacker, e)
				&& e.getBoundingBox().inflate(width).clip(from, to).isPresent() || mayHit(attacker, e) && e.getBoundingBox().inflate(width).contains(from));
	}
}
