package com.projecthero.mod.stand.entity;

import com.projecthero.mod.stand.Tusk;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * v0.18.2: a spinning nail from Tusk (Johnny's own fingernail, so everyone sees it). {@link #kind}: 1 the plain Act 1 nail, 2 the
 * Golden Rectangle nail (it leaves a chasing hole where it hits), 3 the Wormhole Shot's nail, 4 the Act 4 Golden Spin nail (infinite
 * rotation). What a hit does is {@link Tusk#nailHit} / {@link Tusk#nailHitBlock}.
 */
public class TuskNailEntity extends ThrowableProjectile {
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(TuskNailEntity.class, EntityDataSerializers.INT);
	public static final int LIFE = 40;

	/** Damage this nail deals (set by whoever fires it). */
	public float damage = 6f;

	public TuskNailEntity(EntityType<? extends TuskNailEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 1);
	}

	public int kind() {
		return entityData.get(KIND);
	}

	public void setKind(int k) {
		entityData.set(KIND, k);
	}

	@Override
	protected double getDefaultGravity() {
		return 0.005;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (kind() >= 2 && tickCount % 2 == 0) {
				level().addParticle(kind() == 4 ? ParticleTypes.END_ROD : ParticleTypes.WAX_ON, getX(), getY(), getZ(), 0, 0, 0);
			}
		} else if (tickCount > LIFE) {
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && !(e instanceof TuskNailEntity) && e != getOwner()
				&& (!(getOwner() instanceof ServerPlayer sp) || com.projecthero.mod.stand.StandCombat.isTarget(sp, e));
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!level().isClientSide() && getOwner() instanceof ServerPlayer sp && hit.getEntity() instanceof LivingEntity le) {
			Tusk.nailHit(sp, this, le);
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CRIT, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 3, 0.05, 0.05, 0.05, 0.1);
			if (getOwner() instanceof ServerPlayer sp) {
				Tusk.nailHitBlock(sp, this, hit);
			}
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
