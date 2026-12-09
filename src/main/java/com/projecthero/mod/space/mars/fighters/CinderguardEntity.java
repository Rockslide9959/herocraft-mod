package com.projecthero.mod.space.mars.fighters;

import com.projecthero.mod.space.mars.api.TrialHazards;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Mars, match 8: made for the lava. It wades through it, springs onto the pillar you stand on and shoves you off. Knocked back in
 * it burns up within a second ({@link #soak}): fire can't hurt it, lava can.
 */
public class CinderguardEntity extends Gladiator {
	private int ready = 20, jump = 40, soaked;
	/** Ticks in lava before it burns up. */
	public static final int MELT = 20;

	public CinderguardEntity(EntityType<? extends CinderguardEntity> type, Level level) {
		super(type, level);
		jump += random.nextInt(60);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return stats(60, 12, 0.27, 6, 0.2);
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		ready--;
		jump--;
		double gap = gap(v), dy = v.getY() - getY();
		if (Math.abs(dy) < 1.6) {
			if (ready <= 0 && gap < 2) {
				play("shove");
				ready = 40 + random.nextInt(20);
				return;
			}
			if (gap < 5 && onGround() && solid(v)) {
				if (gap > 1.2) {
					go(v.position(), 1.1);
				} else {
					halt();
					face(v.position(), 12);
				}
				return;
			}
		}
		// another pillar: spring onto the one the target is on, or under it
		if (jump <= 0 && onGround() && gap < 26) {
			play("spring");
			jump = 70 + random.nextInt(50);
			return;
		}
		if (dy > 1.6) {
			if (gap > 7) {
				go(new Vec3(v.getX(), getY(), v.getZ()), 1);
			} else {
				halt();
			}
		} else {
			halt();
		}
		face(v.position(), 10);
	}

	/** Can it walk straight to it without stepping off? */
	private boolean solid(LivingEntity v) {
		Vec3 half = position().lerp(v.position(), 0.5);
		return !level().noBlockCollision(this, getBoundingBox().move(half.x - getX(), -0.6, half.z - getZ()));
	}

	@Override
	protected void strike(ServerLevel level, String clip, int hit) {
		LivingEntity v = getTarget();
		if (clip.equals("shove")) {
			sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.6f);
			for (LivingEntity e : swing(2.3, 0.3, 1, 1.15, 0.25)) {
				e.igniteForSeconds(1);
			}
		} else if (clip.equals("spring") && v != null) {
			Vec3 to = v.position();
			if (match != null) {
				// onto its pillar, not into the gap beside it
				TrialHazards h = match.arena().hazards();
				int id = h.pillarAt(v.position().subtract(0, 1, 0), 1.5);
				Vec3 top = id < 0 ? null : h.pillarTop(id);
				if (top != null) {
					Vec3 off = v.position().subtract(top).multiply(1, 0, 1);
					to = top.add(off.scale(0.35));
				}
			}
			sound(SoundEvents.BLAZE_SHOOT, 1.2f, 0.6f);
			far(level, ParticleTypes.LAVA, position(), 10, 0.4, 0.2, 0.4, 0);
			leap(to.add(0, 0.4, 0), Mth.clamp((int) ((14 + gap(v) * 0.9) / Math.sqrt(gravity())), 16, 48));
		}
	}

	/**
	 * Once a tick: in lava or not (the arena's drawn lava, or a real block). After {@value #MELT} ticks in it, it dies, credited to whoever
	 * hit it last, so it still counts and drops what it drops.
	 */
	public void soak(boolean inLava) {
		if (!inLava || !isAlive() || level().isClientSide) {
			soaked = 0;
			return;
		}
		if (++soaked % 5 == 1 && level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1, getZ(), 3, 0.3, 0.3, 0.3, 0);
		}
		if (soaked >= MELT) {
			Entity by = lastHurtByPlayer != null ? lastHurtByPlayer : getLastHurtByMob();
			sound(SoundEvents.LAVA_EXTINGUISH, 1.5f, 0.6f);
			hurt(new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC_KILL), by), Float.MAX_VALUE);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (match == null && !level().isClientSide) {
			soak(isInLava()); // outside the Trials (a spawn egg): real lava
		}
		if (level().isClientSide && random.nextInt(5) == 0) {
			level().addParticle(ParticleTypes.SMALL_FLAME, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0.02, 0);
		}
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.BLAZE_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BLAZE_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.6f;
	}
}
