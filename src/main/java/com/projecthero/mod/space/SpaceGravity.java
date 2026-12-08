package com.projecthero.mod.space;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel: gravity in the new dimensions.
 *
 * <ul>
 *   <li>{@link #factor}: every entity's {@code getGravity()} is scaled by it ({@code SpaceGravityMixin}) -- players, mobs, items,
 *       arrows and thrown things. Moon 0.17, Mars 0.38, icy moon 0.13, space 0 (0.15 inside the giant's ring band).</li>
 *   <li>{@link #zeroG}: a living thing in space that isn't flying drifts ({@code SpaceZeroGMixin} replaces its travel with
 *       {@link #travel}): it keeps its momentum, and next to a block it can push off it (move keys / jump).</li>
 *   <li>Falls in low gravity hurt like the landing speed, not the height ({@link SpaceMath#cappedFallDistance}).</li>
 * </ul>
 * Phase 3 (Space Pirates, jetpacks) adds an exemption with {@link #exempt}.
 */
public final class SpaceGravity {
	/** Push-off strength (blocks/tick added per tick of input next to a block) and the top speed it can reach. */
	public static final double PUSH = 0.06, PUSH_MAX = 0.55;
	/** A whisper of drag so drifting things eventually settle (per tick). */
	public static final double DRIFT_DRAG = 0.998;

	private static final List<Predicate<LivingEntity>> EXEMPT = new CopyOnWriteArrayList<>();

	private SpaceGravity() {
	}

	/** Living things that fly on their own in space (phase 3 jetpack mobs). */
	public static void exempt(Predicate<LivingEntity> rule) {
		EXEMPT.add(rule);
	}

	/** The gravity scale at an entity's position. */
	public static double factor(Level level, double x, double y, double z) {
		double f = SpaceDimensions.gravityFactor(level.dimension());
		if (f == 0.0 && SpaceBodies.inRingZone(x, y, z)) {
			return SpaceDimensions.RING_GRAVITY;
		}
		return f;
	}

	/** Whether this living thing drifts weightless right now. */
	public static boolean zeroG(LivingEntity e) {
		if (!SpaceDimensions.isSpace(e.level().dimension())) {
			return false;
		}
		if (SpaceBodies.inRingZone(e.getX(), e.getY(), e.getZ())) {
			return false; // the ring band pulls (walkable)
		}
		if (com.projecthero.mod.space.suit.SpaceSuit.magnetised(e)) {
			return false; // v0.18.2: the Space Suit's boots hold on
		}
		if (e.isPassenger() || e.isFallFlying() || e.isNoGravity() || e instanceof FlyingMob || e.isInWater()) {
			return false;
		}
		if (e instanceof Player p && (p.getAbilities().flying || p.isSpectator())) {
			return false;
		}
		for (Predicate<LivingEntity> rule : EXEMPT) {
			if (rule.test(e)) {
				return false;
			}
		}
		return true;
	}

	/** Zero-g movement: drift, push off nearby blocks. {@code input} is travel's (strafe, up, forward). */
	public static void travel(LivingEntity e, Vec3 input, boolean jumping) {
		Vec3 v = e.getDeltaMovement().scale(DRIFT_DRAG);
		if (nearBlock(e)) {
			Vec3 push = pushDirection(e.getYRot(), e.getXRot(), input, jumping);
			if (push.lengthSqr() > 1.0e-4) {
				Vec3 dir = push.normalize();
				double along = v.dot(dir);
				if (along < PUSH_MAX) {
					v = v.add(dir.scale(Math.min(PUSH, PUSH_MAX - along)));
				}
			} else {
				// touching a block with no input: friction against it, so you can hold on
				v = v.scale(0.8);
			}
		}
		e.setDeltaMovement(v);
		e.move(MoverType.SELF, v);
		e.fallDistance = 0f;
		e.calculateEntityAnimation(false);
	}

	/** The world direction of the move keys (forward follows the look, pitch included); jump pushes straight up the look. */
	public static Vec3 pushDirection(float yaw, float pitch, Vec3 input, boolean jumping) {
		double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
		Vec3 forward = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
		Vec3 left = new Vec3(Math.cos(yr), 0, Math.sin(yr)); // travel's x is "left" (A key) positive
		Vec3 d = forward.scale(input.z).add(left.scale(input.x));
		if (jumping) {
			d = d.add(forward);
		}
		return d;
	}

	/** Any solid block within half a block of the entity's box. */
	public static boolean nearBlock(LivingEntity e) {
		AABB box = e.getBoundingBox().inflate(0.5);
		Level level = e.level();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = (int) Math.floor(box.minX); x <= (int) Math.floor(box.maxX); x++) {
			for (int y = (int) Math.floor(box.minY); y <= (int) Math.floor(box.maxY); y++) {
				for (int z = (int) Math.floor(box.minZ); z <= (int) Math.floor(box.maxZ); z++) {
					m.set(x, y, z);
					if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
						return true;
					}
				}
			}
		}
		return false;
	}
}
