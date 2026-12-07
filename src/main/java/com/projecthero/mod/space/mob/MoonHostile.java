package com.projecthero.mod.space.mob;

import com.projecthero.mod.space.SpaceGravity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Moon mobs' shared knockback. Vanilla's upward kick would throw them and their victims five blocks up at 0.17 g, so
 * the lift is scaled by sqrt(gravity), which keeps the time in the air sane.
 */
public abstract class MoonHostile extends SpaceHostile {
	protected MoonHostile(EntityType<? extends MoonHostile> type, Level level) {
		super(type, level);
	}

	private static void settle(LivingEntity e, double before) {
		Vec3 v = e.getDeltaMovement();
		if (v.y > Math.max(0, before)) {
			double g = Math.max(0.05, SpaceGravity.factor(e.level(), e.getX(), e.getY(), e.getZ()));
			e.setDeltaMovement(v.x, v.y * Math.sqrt(Math.min(1, g)), v.z);
		}
	}

	@Override
	public void knockback(double strength, double x, double z) {
		double before = getDeltaMovement().y;
		super.knockback(strength, x, z);
		settle(this, before);
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		double before = target.getDeltaMovement().y;
		boolean hit = super.doHurtTarget(target);
		if (hit && target instanceof LivingEntity l && !(l instanceof MoonHostile)) {
			settle(l, before);
		}
		return hit;
	}
}
