package com.projecthero.mod.space.mars.worm;

import com.projecthero.mod.event.boss.BossTargets;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** v0.18.2: a glob of molten sand the Sandworm spits at people it can't reach from below. Splashes; never saved. */
public class WormSpitEntity extends ThrowableItemProjectile {
	public WormSpitEntity(EntityType<? extends WormSpitEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.MAGMA_BLOCK;
	}

	@Override
	protected double getDefaultGravity() {
		return 0;
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return !(e instanceof SandwormPart) && !(e instanceof SandwormEntity) && !(e instanceof WormSpitEntity) && super.canHitEntity(e);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			level().addAlwaysVisibleParticle(ParticleTypes.FLAME, getX(), getY() + 0.5, getZ(), random.nextGaussian() * 0.04, 0.02, random.nextGaussian() * 0.04);
			level().addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 0, 0.02, 0);
		} else if (tickCount > 100) {
			discard();
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel server && !isRemoved()) {
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState()), getX(), getY() + 0.3, getZ(), 60, 1.2, 0.4, 1.2, 0.2);
			server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.3, getZ(), 12, 0.8, 0.2, 0.8, 0);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.HOSTILE, 1.5f, 0.6f);
			for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(2.6), v -> BossTargets.isVictim(getOwner(), v))) {
				if (getOwner() instanceof SandwormEntity w && w.strike(v, SandwormConfig.attacks().spit)) {
					v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), w);
				}
			}
			discard();
		}
	}
}
