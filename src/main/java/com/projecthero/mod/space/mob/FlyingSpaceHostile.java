package com.projecthero.mod.space.mob;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space phase 3: a space mob that flies -- the Lunar Drone Sentinel (hover thrusters) and the Space Pirate (jetpack). No
 * gravity, a {@link FlyingMoveControl}, and one {@link RangedFlyerGoal} that moves and shoots together: keep between
 * {@link #minRange()} and {@link #maxRange()} of the target, circle it ({@link #orbitSpeed()}), wind up, then fire a
 * {@link #burst()} of {@link SpaceBoltEntity} bolts. Without a target it drifts round a hover height of {@link #hoverHeight()}
 * above the ground (in open space: round where it is).
 */
public abstract class FlyingSpaceHostile extends SpaceHostile {
	protected FlyingSpaceHostile(EntityType<? extends FlyingSpaceHostile> type, Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl(this, 20, true);
		setNoGravity(true);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
		nav.setCanOpenDoors(false);
		nav.setCanFloat(true);
		nav.setCanPassDoors(true);
		return nav;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {
	}

	@Override
	public boolean isNoGravity() {
		return true;
	}

	/** Preferred height above the ground while idle. */
	protected abstract double hoverHeight();

	protected abstract double minRange();

	protected abstract double maxRange();

	/** Degrees a tick it circles its target (0: holds still). */
	protected abstract float orbitSpeed();

	/** Ticks between bursts. */
	protected abstract int shotCooldown();

	/** Ticks of aiming before a burst. */
	protected abstract int windup();

	/** Bolts per burst. */
	protected abstract int burst();

	/** Ticks between the bolts of one burst. */
	protected abstract int burstGap();

	/** Fires one bolt at {@code target}. */
	protected abstract void shoot(ServerLevel level, LivingEntity target);

	/** Height of the ground below (or Double.NaN in open space within 24 blocks). */
	protected double groundBelow() {
		BlockPos.MutableBlockPos m = blockPosition().mutable();
		for (int i = 0; i < 24; i++) {
			m.move(0, -1, 0);
			if (!level().getBlockState(m).getCollisionShape(level(), m).isEmpty()) {
				return m.getY() + 1.0;
			}
		}
		return Double.NaN;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide && getTarget() == null && tickCount % 10 == 0) {
			// idle hover: settle toward hoverHeight above the ground
			double g = groundBelow();
			if (!Double.isNaN(g)) {
				double want = g + hoverHeight();
				double dy = want - getY();
				setDeltaMovement(getDeltaMovement().add(0, Math.max(-0.08, Math.min(0.08, dy * 0.05)), 0));
			}
		}
	}

	@Override
	protected void registerIdleGoals() {
		goalSelector.addGoal(7, new HoverWanderGoal(this));
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(2, new RangedFlyerGoal(this));
	}

	/** Idle: pick a nearby spot at hover height now and then and float to it. */
	static final class HoverWanderGoal extends Goal {
		private final FlyingSpaceHostile mob;

		HoverWanderGoal(FlyingSpaceHostile mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return mob.getTarget() == null && !mob.getMoveControl().hasWanted() && mob.getRandom().nextInt(60) == 0;
		}

		@Override
		public boolean canContinueToUse() {
			return false;
		}

		@Override
		public void start() {
			var r = mob.getRandom();
			double g = mob.groundBelow();
			double y = Double.isNaN(g) ? mob.getY() + (r.nextDouble() - 0.5) * 6 : g + mob.hoverHeight() + (r.nextDouble() - 0.5) * 2;
			mob.getMoveControl().setWantedPosition(mob.getX() + (r.nextDouble() - 0.5) * 16, y, mob.getZ() + (r.nextDouble() - 0.5) * 16, 0.7);
		}
	}

	/** Move and shoot in one goal, so it never wanders off mid-aim. */
	static final class RangedFlyerGoal extends Goal {
		private final FlyingSpaceHostile mob;
		private int cooldown;
		private int aiming;
		private int shotsLeft;
		private int gap;
		private float orbitDir = 1f;
		private int orbitFlip;

		RangedFlyerGoal(FlyingSpaceHostile mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity t = mob.getTarget();
			return t != null && t.isAlive();
		}

		@Override
		public void start() {
			cooldown = 20 + mob.getRandom().nextInt(20);
			orbitDir = mob.getRandom().nextBoolean() ? 1f : -1f;
		}

		@Override
		public void stop() {
			mob.setAction(ACTION_NONE);
			aiming = 0;
			shotsLeft = 0;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity t = mob.getTarget();
			if (t == null || !(mob.level() instanceof ServerLevel level)) {
				return;
			}
			mob.getLookControl().setLookAt(t, 30f, 30f);
			double dist = mob.distanceTo(t);
			boolean sees = mob.getSensing().hasLineOfSight(t);
			// movement: hold the band, circle, and stay a little above the target
			Vec3 to = t.position().subtract(mob.position());
			Vec3 flat = new Vec3(to.x, 0, to.z);
			double len = flat.length();
			Vec3 dir = len < 1.0e-3 ? new Vec3(1, 0, 0) : flat.scale(1.0 / len);
			if (--orbitFlip <= 0) {
				orbitFlip = 60 + mob.getRandom().nextInt(80);
				if (mob.getRandom().nextInt(3) == 0) {
					orbitDir = -orbitDir;
				}
			}
			double want = !sees ? mob.minRange() : dist < mob.minRange() ? mob.maxRange() : dist > mob.maxRange() ? mob.minRange() : dist;
			double a = Math.toRadians(mob.orbitSpeed() * orbitDir * 6);
			Vec3 radial = dir.scale(-want);
			Vec3 rot = new Vec3(radial.x * Math.cos(a) - radial.z * Math.sin(a), 0, radial.x * Math.sin(a) + radial.z * Math.cos(a));
			Vec3 goal = t.position().add(rot).add(0, 2.5 + Math.sin(mob.tickCount * 0.05) * 1.0, 0);
			mob.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, sees ? 1.0 : 1.2);

			if (shotsLeft > 0) {
				if (--gap <= 0) {
					if (sees) {
						mob.shoot(level, t);
					}
					shotsLeft--;
					gap = mob.burstGap();
					if (shotsLeft == 0) {
						mob.setAction(ACTION_NONE);
						cooldown = mob.shotCooldown();
					}
				}
				return;
			}
			if (aiming > 0) {
				if (!sees || dist > mob.maxRange() + 10) {
					aiming = 0;
					mob.setAction(ACTION_NONE);
					cooldown = 10;
					return;
				}
				if (--aiming == 0) {
					shotsLeft = mob.burst();
					gap = 0;
				}
				return;
			}
			if (--cooldown <= 0 && sees && dist <= mob.maxRange() + 6) {
				aiming = mob.windup();
				mob.setAction(ACTION_AIM);
			}
		}
	}
}
