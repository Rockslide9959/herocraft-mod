package com.projecthero.mod.dinocharge.zord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a Zord's or the Megazord's hit. Same target rules as the Rangers ({@link RangerCombat#canHit}: never yourself, a squadmate
 * or a friendly pet; players only with PvP on), plus never a Zord or the Megazord. Damage is scaled by Super Charge / Team Bond,
 * then capped ({@link ZordMoves#MAX_HIT} 50, the Final Strike {@link ZordMoves#MAX_HIT_FINAL} 60; v0.18.7 A tier), and bosses take at
 * most a fraction of their max health a hit and are never knocked about.
 */
public final class ZordCombat {
	public static final int TIER_MOVE = 0, TIER_FINISHER = 1, TIER_FINAL = 2;

	private ZordCombat() {
	}

	public static boolean canHit(ServerPlayer owner, LivingEntity e) {
		return !(e instanceof ZordEntity) && !(e instanceof MegazordEntity) && !isRiderOfOurs(e) && RangerCombat.canHit(owner, e);
	}

	private static boolean isRiderOfOurs(LivingEntity e) {
		return e.getVehicle() instanceof ZordEntity || e.getVehicle() instanceof MegazordEntity ? e instanceof ServerPlayer : false;
	}

	public static float cap(int tier) {
		return tier == TIER_FINAL ? ZordMoves.MAX_HIT_FINAL : ZordMoves.MAX_HIT;
	}

	public static float bossFraction(int tier) {
		return switch (tier) {
			case TIER_FINAL -> ZordMoves.BOSS_FRACTION_FINAL;
			case TIER_FINISHER -> ZordMoves.BOSS_FRACTION_FINISHER;
			default -> ZordMoves.BOSS_FRACTION;
		};
	}

	/** The damage that would be dealt (before armour), for gametests and the guide. */
	public static float scaled(ServerPlayer owner, LivingEntity target, float base, int tier) {
		float mark = com.projecthero.mod.dinocharge.kit.RangerKit.marked(target) ? 1.2f : 1f;
		float dmg = Math.min(base * mark * DinoCharge.damageScale(owner), cap(tier));
		if (RangerCombat.isBoss(target)) {
			dmg = Math.min(dmg, target.getMaxHealth() * bossFraction(tier));
		}
		return Math.max(1f, dmg);
	}

	public static boolean hit(ServerPlayer owner, LivingEntity target, Vec3 origin, float base, double knockback, double lift, int tier,
			Energem colour) {
		if (base <= 0f || !canHit(owner, target)) {
			return false;
		}
		float dmg = scaled(owner, target, base, tier);
		target.invulnerableTime = 0;
		if (!AbilityHelpers.hurtBurst(owner, target, owner.level().damageSources().playerAttack(owner), dmg)) {
			return false;
		}
		if (!RangerCombat.isBoss(target)) {
			if (knockback > 0.0) {
				AbilityHelpers.knockbackFrom(target, origin, knockback);
			}
			if (lift > 0.0) {
				AbilityHelpers.push(target, new Vec3(0.0, lift, 0.0));
			}
		}
		Vec3 c = target.position().add(0, target.getBbHeight() * 0.55, 0);
		ServerLevel sl = (ServerLevel) owner.level();
		sl.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 8, 0.3, 0.3, 0.3, 0.3);
		sl.sendParticles(ZordFx.dust(colour, 1.8f), c.x, c.y, c.z, 8, 0.3, 0.35, 0.3, 0.0);
		if (tier != TIER_MOVE) {
			sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		}
		return true;
	}

	/** Everything that may be hit within {@code r} of {@code c}, nearest first. */
	public static List<LivingEntity> around(ServerPlayer owner, Entity vehicle, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>(owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
				e -> e != vehicle && canHit(owner, e) && e.position().add(0, e.getBbHeight() * 0.5, 0).distanceToSqr(c) <= (r + e.getBbWidth()) * (r + e.getBbWidth())));
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(c)));
		return out;
	}

	/** A cone in front of the vehicle (its facing), from {@code from}. */
	public static List<LivingEntity> cone(ServerPlayer owner, Entity vehicle, Vec3 from, Vec3 dir, double reach, double halfAngleDeg) {
		Vec3 flat = new Vec3(dir.x, 0, dir.z).normalize();
		double cos = Math.cos(Math.toRadians(halfAngleDeg));
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : around(owner, vehicle, from, reach + 2.0)) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(from);
			Vec3 toFlat = new Vec3(to.x, 0, to.z);
			if (toFlat.lengthSqr() < 1.0 || toFlat.normalize().dot(flat) >= cos) {
				if (to.length() <= reach + e.getBbWidth()) {
					out.add(e);
				}
			}
		}
		return out;
	}

	/** Everything within {@code width} of the segment a-b. */
	public static List<LivingEntity> line(ServerPlayer owner, Entity vehicle, Vec3 a, Vec3 b, double width) {
		AABB box = new AABB(a, b).inflate(width + 1.0);
		Vec3 ab = b.subtract(a);
		double len2 = Math.max(1.0e-6, ab.lengthSqr());
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, box, e -> e != vehicle && canHit(owner, e))) {
			Vec3 p = e.position().add(0, e.getBbHeight() * 0.5, 0);
			double t = Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len2));
			if (p.distanceTo(a.add(ab.scale(t))) <= width + e.getBbWidth() * 0.5) {
				out.add(e);
			}
		}
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(a)));
		return out;
	}
}
