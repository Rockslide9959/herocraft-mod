package com.projecthero.mod.ghostgalleon.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Ghost Galleon: how the wreck's ghosts move -- they drift the same way through water and air (no swimming physics, no
 * gravity, no drowning), so they can chase a player from the flooded gun deck up into the dry captain's cabin. Also who counts as
 * crew (ghost pirates, the captain and the drowned sailors never hurt each other).
 */
public final class GhostFlight {
	/** Velocity kept per tick (the drift's drag). */
	public static final double DRAG = 0.82;

	private GhostFlight() {
	}

	public static PathNavigation navigation(Mob mob, Level level) {
		FlyingPathNavigation nav = new FlyingPathNavigation(mob, level);
		nav.setCanOpenDoors(false);
		nav.setCanFloat(true);
		nav.setCanPassDoors(true);
		return nav;
	}

	/** Lets the flying pathfinder go through water like air. */
	public static void setUp(Mob mob) {
		mob.setNoGravity(true);
		mob.setPathfindingMalus(PathType.WATER, 0f);
		mob.setPathfindingMalus(PathType.WATER_BORDER, 0f);
		mob.setPathfindingMalus(PathType.DANGER_FIRE, -1f);
	}

	/** The drift: the move control's speed, the same in water and air. Call from {@code travel}. */
	public static void travel(Mob mob, Vec3 input) {
		if (mob.isControlledByLocalInstance()) {
			mob.moveRelative(mob.getSpeed(), input);
			mob.move(MoverType.SELF, mob.getDeltaMovement());
			mob.setDeltaMovement(mob.getDeltaMovement().scale(DRAG));
		}
		mob.calculateEntityAnimation(false);
	}

	/** Ghost pirates, the ghost captain and the drowned sailors. */
	public static boolean isCrew(Entity e) {
		return e instanceof GhostPirate || e instanceof GhostCaptainBoss || e instanceof Drowned;
	}
}
