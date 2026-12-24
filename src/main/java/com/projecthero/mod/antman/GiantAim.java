package com.projecthero.mod.antman;

import java.util.List;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 round 10 (user: "Make the targetting and aiming for the giant man abilities better please, giant man should be able to hit
 * something in the air or on the ground or above them if they want to"): where a giant's crosshair points. A ray from his eye along his
 * look; the enemy nearest that ray wins (aim assist: within the move's hit radius of the ray, plus {@link AntManConfig#AIM_ASSIST_DEG}
 * degrees of cone, never behind a wall), else the block the ray meets, else the end of his reach. So a zombie at his feet, a flier at
 * his chest and a phantom over his head are all hit by looking at them. Client-safe (the client draws the same target's highlight).
 */
public final class GiantAim {
	private GiantAim() {
	}

	/** {@code block} is where the ray met a block (null if it met none). */
	public record Aim(Vec3 eye, Vec3 dir, Vec3 point, LivingEntity target, Vec3 block, double reach) {
		public double pitch() {
			return Math.toDegrees(-Math.asin(Math.max(-1.0, Math.min(1.0, dir.y))));
		}
	}

	/** How far a giant's moves reach along his look: the move's reach plus most of his eye height (he looks down from up there). */
	public static double reach(Player p, double range) {
		return range + p.getEyeHeight() * 1.1;
	}

	public static Aim aim(Player p, double range, double radius, List<? extends LivingEntity> candidates) {
		Vec3 eye = p.getEyePosition();
		Vec3 dir = p.getLookAngle();
		double reach = reach(p, range);
		BlockHitResult bh = p.level().clip(new ClipContext(eye, eye.add(dir.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		boolean wall = bh.getType() != HitResult.Type.MISS;
		double blockDist = wall ? bh.getLocation().distanceTo(eye) : reach;
		double tan = Math.tan(Math.toRadians(AntManConfig.AIM_ASSIST_DEG));
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (LivingEntity e : candidates) {
			if (e == p || !e.isAlive()) {
				continue;
			}
			Vec3 c = e.getBoundingBox().getCenter();
			Vec3 to = c.subtract(eye);
			double along = to.dot(dir);
			if (along <= 0.0 || along > reach + 1.0 || along > blockDist + e.getBbWidth() + 1.0) {
				continue;
			}
			double perp = to.subtract(dir.scale(along)).length();
			double allow = radius + Math.max(e.getBbWidth(), e.getBbHeight()) * 0.5 + along * tan;
			if (perp > allow) {
				continue;
			}
			double score = perp / allow + 0.35 * along / reach;
			if (score < bestScore) {
				bestScore = score;
				best = e;
			}
		}
		Vec3 point = best != null ? best.getBoundingBox().getCenter() : wall ? bh.getLocation() : eye.add(dir.scale(reach));
		return new Aim(eye, dir, point, best, wall ? bh.getLocation() : null, reach);
	}
}
