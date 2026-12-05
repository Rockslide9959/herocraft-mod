package com.projecthero.mod.stand.entity;

import com.projecthero.mod.stand.StandCombat;
import com.projecthero.mod.stand.TheWorld;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: one of DIO's throwing knives (The World's Knife Throw / Knife Ring). A real steel knife, so everyone sees it. It hits the
 * first thing in its path for {@link TheWorld#KNIFE_DAMAGE} through {@link StandCombat#hit} (the targeting rules; in stopped time it
 * hangs in the air like any of the caster's projectiles and its hit lands on resume).
 */
public class ThrowingKnifeEntity extends ThrowableProjectile {
	public static final int LIFE = 60;

	public ThrowingKnifeEntity(EntityType<? extends ThrowingKnifeEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected double getDefaultGravity() {
		return 0.015;
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && tickCount > LIFE) {
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && !(e instanceof ThrowingKnifeEntity) && e != getOwner()
				&& (!(getOwner() instanceof ServerPlayer sp) || StandCombat.isTarget(sp, e));
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!level().isClientSide() && getOwner() instanceof ServerPlayer sp && hit.getEntity() instanceof LivingEntity le) {
			Vec3 v = getDeltaMovement();
			StandCombat.hit(sp, le, TheWorld.KNIFE_DAMAGE, v.lengthSqr() < 1.0e-4 ? Vec3.ZERO : v.normalize().scale(0.15));
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (level() instanceof ServerLevel sl) {
			Vec3 at = hit.getLocation();
			sl.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.1);
			sl.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.4f, 1.6f);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!level().isClientSide()) {
			discard();
		}
	}
}
