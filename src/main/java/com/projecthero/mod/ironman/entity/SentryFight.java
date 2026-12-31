package com.projecthero.mod.ironman.entity;

import com.projecthero.mod.combat.HeroTargets;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "then the suits should be able to fight with ai please"): how a suit under the Mk XIV's orders fights. It flies from firing
 * place to firing place round its target, each with room for it, a clear line to the target, out of its owner's line of fire and off its squad
 * mates; and it holds its fire while anybody who is no enemy stands in the way.
 */
final class SentryFight {
	/** How far off the edge of its target it keeps. */
	private static final double NEAR = 5.5, FAR = 9.5;
	/** How long it stays in one place (plus up to as long again). */
	private static final int STAY = 26;
	private static final int TRIES = 14;
	/** On its rounds it goes for enemies this near. */
	private static final double ROUND = 22;

	private SentryFight() {
	}

	/** Who to fight without an order: what they fight, then what fights them, then what fights this suit, then the nearest enemy. */
	static LivingEntity pick(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, LivingEntity hitMe) {
		LivingEntity theirs = owner.getLastHurtMob();
		if (theirs != null && owner.tickCount - owner.getLastHurtMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS && valid(s, owner, theirs)) {
			return theirs;
		}
		LivingEntity by = owner.getLastHurtByMob();
		if (by != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS && valid(s, owner, by)) {
			return by;
		}
		if (hitMe != null && valid(s, owner, hitMe)) {
			return hitMe;
		}
		LivingEntity best = null;
		double bestAt = Double.MAX_VALUE;
		double r = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_GUARD_RANGE;
		for (LivingEntity e : HeroTargets.hostiles(level, owner, HeroTargets.around(owner.position(), r))) {
			double d = e.distanceTo(owner) + (sees(level, s, s.getEyePosition(), e) ? 0 : 12); // one it can shoot at before one behind a wall
			if (d < bestAt && valid(s, owner, e)) {
				bestAt = d;
				best = e;
			}
		}
		return best;
	}

	/** At the House Party they look farther. */
	static final double PARTY = 22;

	/** The House Party: each of them on somebody else, as far as there are enough enemies; the nearest to the owner first. */
	static LivingEntity party(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, int slot) {
		java.util.List<LivingEntity> all = HeroTargets.hostiles(level, owner, HeroTargets.around(owner.position(), PARTY)).stream()
				.filter(e -> e.distanceTo(owner) <= PARTY && valid(s, owner, e) && sees(level, s, s.getEyePosition(), e))
				.sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(owner))).toList();
		return all.isEmpty() ? null : all.get(slot % all.size());
	}

	/** On its rounds, which it left at {@code from}: the nearest enemy it can see; nothing far off its way. */
	static LivingEntity round(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, Vec3 from) {
		LivingEntity best = null;
		double bestAt = Double.MAX_VALUE;
		for (LivingEntity e : HeroTargets.hostiles(level, owner, HeroTargets.around(from, ROUND))) {
			double d = e.distanceTo(s);
			if (d < bestAt && e.position().distanceTo(from) <= ROUND && valid(s, owner, e) && sees(level, s, s.getEyePosition(), e)) {
				bestAt = d;
				best = e;
			}
		}
		return best;
	}

	private static boolean valid(IronManSentryEntity s, ServerPlayer owner, LivingEntity e) {
		return e.isAlive() && e.level() == s.level() && s.distanceTo(e) < 40 && HeroTargets.isHostile(owner, e);
	}

	static boolean sees(ServerLevel level, Entity by, Vec3 eye, LivingEntity t) {
		return clear(level, by, eye, t.getEyePosition()) || clear(level, by, eye, t.position().add(0, t.getBbHeight() * 0.5, 0));
	}

	private static boolean clear(ServerLevel level, Entity by, Vec3 a, Vec3 b) {
		return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by)).getType() == HitResult.Type.MISS;
	}

	/** Time for another place: this one is used up, too near, too far, or something is in the way. */
	static boolean moveOn(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, LivingEntity t, Vec3 place, int since) {
		if (place == null || since > STAY + (s.getId() * 7 + s.tickCount / 40) % STAY) {
			return true;
		}
		double d = gap(place, t);
		return d < NEAR - 2 || d > FAR + 3 || s.tickCount % 5 == 0 && (!sees(level, s, place.add(0, 1.62, 0), t) || inTheWay(place, owner, t));
	}

	private static double gap(Vec3 place, LivingEntity t) {
		return place.distanceTo(t.position()) - t.getBbWidth() * 0.5;
	}

	/** Between its owner and what they shoot at, or right beside them? */
	private static boolean inTheWay(Vec3 place, ServerPlayer owner, LivingEntity t) {
		Vec3 a = owner.getEyePosition(), b = t.getEyePosition(), c = place.add(0, 1, 0);
		Vec3 ab = b.subtract(a);
		double f = Mth.clamp(c.subtract(a).dot(ab) / Math.max(1.0e-4, ab.lengthSqr()), 0, 1);
		Vec3 look = owner.getLookAngle();
		double along = Mth.clamp(c.subtract(a).dot(look), 0, 40);
		return a.add(ab.scale(f)).distanceTo(c) < 2.4 || a.add(look.scale(along)).distanceTo(c) < 2.2;
	}

	/** A firing place, or null when there is none it can fly straight to (then it finds its way to the target instead). */
	static Vec3 place(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, Entity chief, LivingEntity t, int slot) {
		var rnd = s.getRandom();
		double now = Mth.atan2(s.getZ() - t.getZ(), s.getX() - t.getX());
		boolean flier = !t.onGround() && !t.isInWater();
		Vec3 best = null;
		double bestScore = Double.MAX_VALUE;
		for (int i = 0; i < TRIES; i++) {
			double turn = (i % 2 == 0 ? 1 : -1) * (0.45 + rnd.nextDouble() * 1.3) * (slot == 2 ? -1 : 1);
			double r = NEAR + rnd.nextDouble() * (FAR - NEAR) + t.getBbWidth() * 0.5;
			double up = flier ? t.getBbHeight() * 0.4 - 2 + rnd.nextDouble() * 4 : 0.6 + rnd.nextDouble() * 3.4;
			Vec3 c = new Vec3(t.getX() + Math.cos(now + turn) * r, t.getY() + up, t.getZ() + Math.sin(now + turn) * r);
			if (!level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(c)) || !level.noCollision(s, box(c).inflate(0.15))
					|| chief.position().distanceTo(c) > com.projecthero.mod.ironman.ability.era1.EraThreeLegion.LINK_RANGE || inTheWay(c, owner, t)
					|| !sees(level, s, c.add(0, 1.62, 0), t) || !free(s, level, c)) {
				continue;
			}
			double score = c.distanceTo(s.position()) * 0.15 + rnd.nextDouble() * 2;
			for (IronManSentryEntity mate : level.getEntitiesOfClass(IronManSentryEntity.class, box(c).inflate(5), m -> m != s && !m.isRemoved() && !m.fallen())) {
				score += 14 - 2 * Math.min(6, mate.position().distanceTo(c));
			}
			score += Math.max(0, 4 - owner.position().distanceTo(c)) * 3;
			if (score < bestScore) {
				bestScore = score;
				best = c;
			}
		}
		return best;
	}

	private static AABB box(Vec3 feet) {
		return IronManEntityTypes.SENTRY.getDimensions().makeBoundingBox(feet);
	}

	/** Nothing solid on the straight way there. */
	private static boolean free(IronManSentryEntity s, ServerLevel level, Vec3 to) {
		Vec3 from = s.position(), d = to.subtract(from);
		int n = (int) Math.ceil(d.length() / 0.8);
		for (int i = 1; i <= n; i++) {
			if (!level.noCollision(s, box(from.add(d.scale(i / (double) n)).add(0, 0.05, 0)).deflate(0.05))) {
				return false;
			}
		}
		return true;
	}

	/** Would a shot from {@code from} touch somebody who is no enemy: on the line (a lance goes on behind the target)? */
	static boolean friendInLine(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, Vec3 from, LivingEntity t, boolean pierces) {
		Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0), d = to.subtract(from);
		Vec3 end = pierces ? from.add(d.normalize().scale(d.length() + 24)) : to;
		for (Entity e : level.getEntities(s, new AABB(from, end).inflate(1.2), e -> innocent(owner, e, t))) {
			AABB box = e.getBoundingBox().inflate(0.45);
			if (box.contains(from) || box.clip(from, end).isPresent()) {
				return true;
			}
		}
		return false;
	}

	/** Is somebody who is no enemy near enough to the target for a blast to reach? */
	static boolean friendNear(IronManSentryEntity s, ServerLevel level, ServerPlayer owner, LivingEntity t) {
		return !level.getEntities(s, t.getBoundingBox().inflate(3.0), e -> innocent(owner, e, t)).isEmpty();
	}

	private static boolean innocent(ServerPlayer owner, Entity e, LivingEntity t) {
		return e != t && !(e instanceof SentryBody) && !e.isSpectator() && e.isAlive() && (e instanceof IronManSentryEntity down && !down.fallen()
				|| e instanceof LivingEntity && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && !HeroTargets.isHostile(owner, e));
	}
}
