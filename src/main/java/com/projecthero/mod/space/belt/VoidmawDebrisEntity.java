package com.projecthero.mod.space.belt;

import com.projecthero.mod.entity.BigHitboxes;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.space.SpaceBlocks;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: a chunk of asteroid the Voidmaw spits (or flings out when it bursts from a rock). Flies straight (no gravity in space or
 * anywhere), hurts what it hits and crumbles. Never breaks blocks.
 */
public class VoidmawDebrisEntity extends ThrowableItemProjectile {
	private float damage = VoidmawEntity.SPIT_DAMAGE;
	private int life = 80;

	public VoidmawDebrisEntity(EntityType<? extends VoidmawDebrisEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public VoidmawDebrisEntity(Level level, VoidmawEntity owner, Vec3 at, Vec3 velocity, float damage) {
		this(BeltWorm.DEBRIS, level);
		setOwner(owner);
		setPos(at);
		setDeltaMovement(velocity);
		this.damage = damage;
	}

	@Override
	protected Item getDefaultItem() {
		return SpaceBlocks.ASTEROID_ROCK.asItem();
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && --life <= 0) {
			crumble();
		}
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		Entity body = BigHitboxes.body(e);
		return super.canHitEntity(e) && !(body instanceof VoidmawEntity) && !(e instanceof VoidmawDebrisEntity);
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		Entity e = hit.getEntity();
		if (e instanceof LivingEntity living && BossTargets.isVictim(getOwner(), living)) {
			living.hurt(damageSources().mobProjectile(this, getOwner() instanceof LivingEntity o ? o : null), damage);
			Vec3 push = getDeltaMovement().normalize().scale(0.8);
			living.push(push.x, push.y * 0.5, push.z);
			living.hurtMarked = true;
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!level().isClientSide) {
			crumble();
		}
	}

	private void crumble() {
		if (level() instanceof ServerLevel server) {
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.ASTEROID_ROCK.defaultBlockState()), getX(), getY(), getZ(), 18, 0.4, 0.4, 0.4, 0.15);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.TUFF_BREAK, SoundSource.HOSTILE, 1.4f, 0.7f);
		}
		discard();
	}

	@Override
	protected double getDefaultGravity() {
		return 0;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
