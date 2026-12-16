package com.projecthero.mod.coraltemple.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a <b>Water Jet</b> from the Tide Priestess -- a fast pressurised bolt of water (drawn as spray and bubbles, no
 * model), no gravity and no drag even underwater. A hit deals {@link #damage}, shoves the target along the jet and
 * slows them (Slowness I, 2 s). Lives {@value #LIFE} ticks.
 */
public class TideJet extends Projectile {
	public static final int LIFE = 50;
	private float damage = 6.0f;

	public TideJet(EntityType<? extends TideJet> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	/** Fires a jet from {@code from} along {@code dir}. */
	public static TideJet shoot(LivingEntity owner, Vec3 from, Vec3 dir, float speed, float damage) {
		TideJet jet = new TideJet(CoralTempleEntityTypes.TIDE_JET, owner.level());
		jet.setOwner(owner);
		jet.damage = damage;
		jet.setPos(from.x, from.y, from.z);
		jet.shoot(dir.x, dir.y, dir.z, speed, 0f);
		owner.level().addFreshEntity(jet);
		return jet;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public void tick() {
		super.tick();
		if (tickCount > LIFE) {
			discard();
			return;
		}
		HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
		if (hit.getType() != HitResult.Type.MISS) {
			hitTargetOrDeflectSelf(hit);
			if (isRemoved()) {
				return;
			}
		}
		Vec3 v = getDeltaMovement();
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
		ProjectileUtil.rotateTowardsMovement(this, 0.5f);
		if (level() instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.SPLASH, getX(), getY(), getZ(), 6, 0.12, 0.12, 0.12, 0.05);
			server.sendParticles(ParticleTypes.BUBBLE, getX() - v.x * 0.5, getY() - v.y * 0.5, getZ() - v.z * 0.5, 2, 0.08, 0.08, 0.08, 0.02);
			server.sendParticles(ParticleTypes.FALLING_WATER, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.0);
		}
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && !(e instanceof CoralTempleFoe);
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		Entity target = result.getEntity();
		Entity owner = getOwner();
		if (target.hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null), damage)) {
			Vec3 push = getDeltaMovement().normalize().scale(0.8);
			target.push(push.x, 0.15, push.z);
			target.hurtMarked = true;
			if (target instanceof LivingEntity l) {
				l.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
			}
		}
		splash();
		discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		splash();
		discard();
	}

	private void splash() {
		if (level() instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.SPLASH, getX(), getY(), getZ(), 24, 0.4, 0.4, 0.4, 0.2);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 0.8f, 1.3f);
		}
	}
}
