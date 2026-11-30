package com.projecthero.mod.space.mob;

import net.minecraft.core.particles.DustParticleOptions;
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

import org.joml.Vector3f;

/**
 * v0.17.7 space phase 3: the <b>Lunar Drone Sentinel</b> -- an old security robot of the abandoned Lunar Base, a humanoid in
 * white-and-grey plating with a cyan visor and a chest lamp. It hovers on thrusters 2.5 blocks up, patrols, and fights from 8-16
 * blocks: it raises its arm for {@link #WINDUP} ticks (the visor flares), then fires two cyan energy bolts. Robots don't breathe,
 * bleed or burn: it is fire-immune and ignores the cold.
 */
public class LunarSentinelEntity extends FlyingSpaceHostile {
	public static final float BOLT_DAMAGE = 5.0f;
	public static final float BOLT_SPEED = 1.4f;
	public static final int WINDUP = 14;

	public LunarSentinelEntity(EntityType<? extends LunarSentinelEntity> type, Level level) {
		super(type, level);
		this.xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 28.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FLYING_SPEED, 0.32)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, 40.0);
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	@Override
	protected double hoverHeight() {
		return 2.5;
	}

	@Override
	protected double minRange() {
		return 8.0;
	}

	@Override
	protected double maxRange() {
		return 16.0;
	}

	@Override
	protected float orbitSpeed() {
		return 1.2f;
	}

	@Override
	protected int shotCooldown() {
		return 40;
	}

	@Override
	protected int windup() {
		return WINDUP;
	}

	@Override
	protected int burst() {
		return 2;
	}

	@Override
	protected int burstGap() {
		return 6;
	}

	@Override
	protected void shoot(ServerLevel level, LivingEntity target) {
		Vec3 look = getViewVector(1f);
		Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
		Vec3 from = getEyePosition().add(look.scale(0.6)).add(right.scale(0.35)).add(0, -0.35, 0);
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.55, 0);
		float spread = 14 - level.getDifficulty().getId() * 4; // easy 10, normal 6, hard 2 -- the skeleton's
		SpaceBoltEntity.fire(level, this, from, at, BOLT_SPEED, Math.max(1f, spread), BOLT_DAMAGE, SpaceBoltEntity.CYAN);
		level.playSound(null, getX(), getY(), getZ(), SpaceMobSounds.SENTINEL_SHOOT, SoundSource.HOSTILE, 1.0f, 1.0f + random.nextFloat() * 0.2f);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level() instanceof ServerLevel server && tickCount % 4 == 0) {
			// thruster wash under the feet
			server.sendParticles(new DustParticleOptions(new Vector3f(0.4f, 0.9f, 1.0f), 0.8f), getX(), getY() - 0.1, getZ(), 1, 0.12, 0.0, 0.12, 0.0);
		}
	}

	@Override
	protected SoundEvent ambient() {
		return SpaceMobSounds.SENTINEL_AMBIENT;
	}

	@Override
	protected SoundEvent hurt() {
		return SpaceMobSounds.SENTINEL_HURT;
	}

	@Override
	protected SoundEvent death() {
		return SpaceMobSounds.SENTINEL_DEATH;
	}
}
