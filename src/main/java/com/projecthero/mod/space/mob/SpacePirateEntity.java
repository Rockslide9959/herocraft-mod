package com.projecthero.mod.space.mob;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space phase 3: the <b>Space Pirate</b> -- a scavenger of the asteroid belt in a patched flight suit, breather mask and
 * red goggles, flying on a jetpack (it never drifts: {@code SpaceGravity.exempt}). It strafes round its target at 10-18 blocks,
 * switching direction now and then, and fires three-shot bursts of red blaster bolts. They come in crews of two or three.
 */
public class SpacePirateEntity extends FlyingSpaceHostile {
	public static final float BOLT_DAMAGE = 4.0f;
	public static final float BOLT_SPEED = 1.6f;

	public SpacePirateEntity(EntityType<? extends SpacePirateEntity> type, Level level) {
		super(type, level);
		this.xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 24.0)
				.add(Attributes.ARMOR, 3.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.FLYING_SPEED, 0.42)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	@Override
	protected double hoverHeight() {
		return 3.0;
	}

	@Override
	protected double minRange() {
		return 10.0;
	}

	@Override
	protected double maxRange() {
		return 18.0;
	}

	@Override
	protected float orbitSpeed() {
		return 2.4f;
	}

	@Override
	protected int shotCooldown() {
		return 36;
	}

	@Override
	protected int windup() {
		return 10;
	}

	@Override
	protected int burst() {
		return 3;
	}

	@Override
	protected int burstGap() {
		return 4;
	}

	@Override
	protected void shoot(ServerLevel level, LivingEntity target) {
		Vec3 look = getViewVector(1f);
		Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
		Vec3 from = getEyePosition().add(look.scale(0.7)).add(right.scale(0.35)).add(0, -0.4, 0);
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.55, 0);
		float spread = 16 - level.getDifficulty().getId() * 4; // a little wilder than a Sentinel
		SpaceBoltEntity.fire(level, this, from, at, BOLT_SPEED, Math.max(2f, spread), BOLT_DAMAGE, SpaceBoltEntity.RED);
		level.playSound(null, getX(), getY(), getZ(), SpaceMobSounds.PIRATE_SHOOT, SoundSource.HOSTILE, 1.0f, 0.9f + random.nextFloat() * 0.3f);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level() instanceof ServerLevel server) {
			if (tickCount % 3 == 0) {
				// the jetpack's twin flames, behind the shoulders
				float yaw = (float) Math.toRadians(yBodyRot);
				double bx = Math.sin(yaw) * 0.35, bz = -Math.cos(yaw) * 0.35;
				double sx = Math.cos(yaw) * 0.18, sz = Math.sin(yaw) * 0.18;
				for (int s = -1; s <= 1; s += 2) {
					server.sendParticles(ParticleTypes.SMALL_FLAME, getX() + bx + sx * s, getY() + 0.85, getZ() + bz + sz * s, 1, 0.02, 0.02, 0.02, 0.0);
				}
				if (tickCount % 9 == 0) {
					server.sendParticles(ParticleTypes.SMOKE, getX() + bx, getY() + 0.7, getZ() + bz, 1, 0.05, 0.05, 0.05, 0.0);
				}
			}
			if (tickCount % 40 == 0 && getTarget() != null) {
				server.playSound(null, getX(), getY(), getZ(), SpaceMobSounds.PIRATE_JETPACK, SoundSource.HOSTILE, 0.5f, 1.0f);
			}
		}
	}

	@Override
	protected SoundEvent ambient() {
		return SpaceMobSounds.PIRATE_AMBIENT;
	}

	@Override
	protected SoundEvent hurt() {
		return SpaceMobSounds.PIRATE_HURT;
	}

	@Override
	protected SoundEvent death() {
		return SpaceMobSounds.PIRATE_DEATH;
	}
}
