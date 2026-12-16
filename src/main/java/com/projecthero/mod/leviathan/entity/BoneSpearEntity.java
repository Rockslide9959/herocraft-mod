package com.projecthero.mod.leviathan.entity;

import com.projecthero.mod.leviathan.LeviathanEntityTypes;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a <b>bone spear</b> of the Bone Leviathan's Bone-Spear Volley -- a jagged rib shard flung in a straight line
 * (no gravity, no water drag), {@link #DAMAGE} to whoever it hits (never another of the cult), gone after
 * {@link #LIFE} ticks or on any hit. Drawn as a big bone item.
 */
public class BoneSpearEntity extends ThrowableItemProjectile {
	public static final float DAMAGE = 7.0f;
	public static final int LIFE = 60;

	public BoneSpearEntity(EntityType<? extends BoneSpearEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	/** A spear from {@code owner} at {@code from}, flying along {@code dir} at {@code speed} blocks a tick. */
	public static BoneSpearEntity launch(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 dir, double speed) {
		BoneSpearEntity s = new BoneSpearEntity(LeviathanEntityTypes.BONE_SPEAR, level);
		s.setOwner(owner);
		s.setPos(from.x, from.y, from.z);
		Vec3 v = dir.normalize().scale(speed);
		s.setDeltaMovement(v);
		s.setYRot((float) (Math.toDegrees(Math.atan2(v.x, v.z))));
		s.setXRot((float) (Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()))));
		level.addFreshEntity(s);
		return s;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.BONE;
	}

	@Override
	public void tick() {
		Vec3 v = getDeltaMovement();
		super.tick();
		if (isInWater()) {
			setDeltaMovement(v); // no water drag: the volley stays a volley underwater
		}
		if (level() instanceof ServerLevel server) {
			if (tickCount % 2 == 0) {
				server.sendParticles(isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.WHITE_ASH, getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0.0);
			}
			if (tickCount > LIFE) {
				discard();
			}
		}
	}

	@Override
	protected boolean canHitEntity(Entity target) {
		return super.canHitEntity(target) && !(target instanceof DrownedCultist) && !(target instanceof BoneLeviathanBoss)
				&& !(target instanceof BoneSpearEntity);
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		Entity owner = getOwner();
		hit.getEntity().hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null), DAMAGE);
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel server) {
			server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE)), getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.08);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.SKELETON_HURT, SoundSource.HOSTILE, 0.8f, 0.6f);
			discard();
		}
	}
}
