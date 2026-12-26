package com.projecthero.mod.vision;

import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.vision.data.VisionAttachments;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * v0.18.11 Vision, Z: Mind Control. The mark sits on the creature itself ({@link VisionAttachments#CONTROLLER}) and is never saved, so an
 * unload or a restart always gives it its own mind back; the time is counted by the player who holds it ({@code VisionMoves.Run}).
 * While it lasts {@code HeroTargets.ownerOf} names him as its owner, so he, his squad and their automatic attacks leave it alone.
 */
public final class VisionMind {
	private VisionMind() {
	}

	/** Who controls {@code e}, or null. Client-safe. */
	public static UUID controller(Entity e) {
		return e instanceof Mob ? e.getAttachedOrElse(VisionAttachments.CONTROLLER, null) : null;
	}

	public static boolean isBoss(LivingEntity e) {
		return e.getType().is(ConventionalEntityTypeTags.BOSSES) || e.getMaxHealth() >= VisionConfig.BOSS_HEALTH
				|| com.projecthero.mod.titanshifter.TitanCombat.isBoss(e);
	}

	/** Mobs only: no players, no bosses, nobody's pet and nothing already controlled. */
	public static boolean controllable(ServerPlayer p, LivingEntity t) {
		return t instanceof Mob && !isBoss(t) && HeroTargets.ownerOf(t) == null && HeroTargets.canHarm(p, t);
	}

	static void take(ServerPlayer p, Mob mob) {
		mob.setAttached(VisionAttachments.CONTROLLER, p.getUUID());
		mob.setTarget(null);
		mob.setLastHurtByMob(null);
		mob.getNavigation().stop();
		retarget(p, mob);
	}

	/** Its own mind again: it forgets whom it was fighting. */
	static void free(Mob mob) {
		mob.removeAttached(VisionAttachments.CONTROLLER);
		mob.setTarget(null);
		mob.setLastHurtByMob(null);
		if (mob.level() instanceof ServerLevel level && mob.isAlive()) {
			level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getEyeY() + 0.3, mob.getZ(), 8, 0.3, 0.2, 0.3, 0.01);
		}
	}

	/** Every tick while it lasts: its own goals can't win it back. */
	static void tick(ServerPlayer p, Mob mob) {
		LivingEntity t = mob.getTarget();
		if (t == null || !t.isAlive() || !HeroTargets.isHostile(p, t)) {
			mob.setTarget(null);
			if (mob.tickCount % 5 == 0) {
				retarget(p, mob);
			}
			if (mob.getTarget() == null && mob.distanceToSqr(p) > 36 && mob.tickCount % 10 == 0) {
				mob.getNavigation().moveTo(p, 1.1);
			}
		}
		if (mob.tickCount % 6 == 0) {
			((ServerLevel) mob.level()).sendParticles(Vision.dust(Vision.GOLD, 0.9f), mob.getX(), mob.getEyeY() + 0.45, mob.getZ(), 3, 0.2, 0.08, 0.2, 0.0);
		}
	}

	private static void retarget(ServerPlayer p, Mob mob) {
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (LivingEntity e : HeroTargets.hostiles(mob.level(), p, mob.getBoundingBox().inflate(VisionConfig.MIND_HUNT_RADIUS))) {
			double d = e.distanceToSqr(mob);
			if (e != mob && d < bestD) {
				best = e;
				bestD = d;
			}
		}
		mob.setTarget(best);
	}
}
