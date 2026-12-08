package com.projecthero.mod.space.mars.fighters;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Mars, match 6: only the eyes show in the storm. As dust it hardly feels a blow; it turns solid to strike and stays so for a
 * moment, and lightning bakes it solid and stuns it.
 */
public class DustWraithEntity extends Gladiator {
	/** Flag 0: solid. */
	public static final int SOLID = 0;
	private static final BlockParticleOption SAND = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.RED_SAND.defaultBlockState());

	private int ready = 40, solid, stunned, side;
	private boolean struck;

	public DustWraithEntity(EntityType<? extends DustWraithEntity> type, Level level) {
		super(type, level);
		ready += random.nextInt(60);
		side = random.nextBoolean() ? 1 : -1;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return stats(48, 12, 0.33, 0, 0.2);
	}

	/** Baked by lightning. */
	public void bake() {
		if (!isAlive()) {
			return;
		}
		stop();
		stunned = 60;
		solid = 90;
		flag(SOLID, true);
		loop("kneel");
		sound(SoundEvents.GLASS_BREAK, 1.5f, 0.6f);
	}

	private void harden(int ticks) {
		solid = Math.max(solid, ticks);
		flag(SOLID, true);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide) {
			if (!flag(SOLID) || random.nextInt(4) == 0) {
				level().addParticle(SAND, getRandomX(0.7), getY() + random.nextDouble() * 1.9, getRandomZ(0.7), 0, 0, 0);
			}
		} else if (solid > 0 && --solid == 0) {
			flag(SOLID, false);
		}
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		ready--;
		double gap = gap(v);
		if (ready <= 0 && above(v) < 2 && (match == null || match.turn(this, v, 2))) {
			if (gap < 2) {
				harden(60);
				play("rake");
				ready = 70 + random.nextInt(40);
				return;
			}
			if (gap > 5 && gap < 13) {
				struck = false;
				play("dive");
				face(v.position(), 360);
				sound(SoundEvents.PHANTOM_SWOOP, 1.5f, 0.7f);
				ready = 90 + random.nextInt(40);
				return;
			}
		}
		if (ready < 15) {
			go(v.position(), 1.15);
			return;
		}
		Vec3 off = position().subtract(v.position()).multiply(1, 0, 1);
		double a = Math.atan2(off.z, off.x) + side * 0.45, r = 9 + v.getBbWidth() / 2 + getId() % 3;
		go(new Vec3(v.getX() + Math.cos(a) * r, getY(), v.getZ() + Math.sin(a) * r), 0.95);
		getLookControl().setLookAt(v);
	}

	@Override
	protected void during(ServerLevel level, String clip, int t) {
		if (clip.equals("kneel")) {
			halt();
			if (--stunned <= 0) {
				stop();
			}
		} else if (clip.equals("dive")) {
			// a moment as a hanging cloud, then straight through you
			if (t < 12) {
				halt();
				LivingEntity v = getTarget();
				if (v != null && t < 9) {
					face(v.position(), 30);
				}
				return;
			}
			harden(50);
			Vec3 f = facing().scale(0.85);
			setDeltaMovement(f.x, getDeltaMovement().y, f.z);
			if (!struck) {
				for (LivingEntity e : victims(getBoundingBox().inflate(0.4))) {
					struck |= strike(e, 1.2f, 0.5, 0.2);
				}
			}
			if (t > 28 || horizontalCollision) {
				setDeltaMovement(getDeltaMovement().scale(0.3));
				stop();
			}
		}
	}

	@Override
	protected void strike(ServerLevel level, String clip, int hit) {
		if (clip.equals("rake")) {
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.7f);
			swing(2.2, 0.2, 1, 0.3, 0.1);
		}
	}

	@Override
	protected float taken(DamageSource source, float amount) {
		if (flag(SOLID)) {
			return amount;
		}
		if (level() instanceof ServerLevel s) {
			far(s, SAND, getBoundingBox().getCenter(), 14, 0.4, 0.7, 0.4, 0);
		}
		sound(SoundEvents.SAND_BREAK, 1, 0.7f);
		return amount * 0.1f;
	}

	@Override
	public boolean isPushable() {
		return flag(SOLID) && super.isPushable();
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BREEZE_IDLE_GROUND;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return flag(SOLID) ? SoundEvents.HUSK_HURT : SoundEvents.SAND_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.HUSK_DEATH;
	}
}
