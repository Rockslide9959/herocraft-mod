package com.projecthero.mod.incursion.entity;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.incursion.IncursionItems;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: one of the dead who climb out of the ground for Doom's Damned Souls and rush the players. One of them carries his green flame: when
 * that one falls, all of them fall. They last twenty seconds. Never saved.
 */
public class DamnedSoulEntity extends Monster {
	public static final int RISE = 26, LASTS = 400;
	private static final EntityDataAccessor<Boolean> FLAME = SynchedEntityData.defineId(DamnedSoulEntity.class, EntityDataSerializers.BOOLEAN);
	/** 0 Doom's; 1 Amethyst's, still empty; 2 on its way back to her with what it took. */
	private static final EntityDataAccessor<Integer> CARRY = SynchedEntityData.defineId(DamnedSoulEntity.class, EntityDataSerializers.INT);
	private UUID master;
	private int nextHit;

	public DamnedSoulEntity(EntityType<? extends DamnedSoulEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1)
				.add(Attributes.ATTACK_DAMAGE, 4);
	}

	static DamnedSoulEntity rise(ServerLevel level, Vec3 at, LivingEntity master, boolean flame) {
		DamnedSoulEntity s = IncursionItems.SOUL.create(level);
		if (s == null) {
			return null;
		}
		s.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
		s.master = master.getUUID();
		s.entityData.set(FLAME, flame);
		s.addTag(DoomCombat.DOOM_SIDE);
		level.addFreshEntity(s);
		DoomFx.forced(level, ParticleTypes.SOUL, at.add(0, 0.2, 0), 8, 0.3, 0.02);
		return s;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(FLAME, false).define(CARRY, 0);
	}

	/** One of Amethyst's: it takes health and brings it back to her. */
	void carries() {
		entityData.set(CARRY, 1);
	}

	public int carry() {
		return entityData.get(CARRY);
	}

	boolean of(LivingEntity e) {
		return e.getUUID().equals(master);
	}

	public boolean flame() {
		return entityData.get(FLAME);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (tickCount > LASTS || master == null || !(level.getEntity(master) instanceof LivingEntity m && m.isAlive())) {
			fall();
			return;
		}
		if (tickCount < RISE) {
			getNavigation().stop();
			return;
		}
		if (carry() == 2) {
			LivingEntity her = (LivingEntity) level.getEntity(master);
			setTarget(null);
			if (tickCount % 10 == 0 || getNavigation().isDone()) {
				getNavigation().moveTo(her, 0.95);
			}
			if (distanceToSqr(her) < 4) {
				if (her instanceof AmethystEntity a) {
					a.fed(level);
				}
				fall();
			}
			return;
		}
		if (tickCount % 10 == 0 || getTarget() == null) {
			Player best = null;
			double most = 48 * 48;
			for (Player p : level.players()) {
				double d = p.distanceToSqr(this);
				if (d < most && BossTargets.isPlayerVictim(this, p)) {
					best = p;
					most = d;
				}
			}
			setTarget(best);
			if (best != null) {
				getNavigation().moveTo(best, flame() ? 0.75 : 1.15);
			}
		}
		LivingEntity t = getTarget();
		if (t != null && --nextHit <= 0 && t.distanceToSqr(this) < 2.6 && Math.abs(t.getY() - getY()) < 1.8) {
			nextHit = 24;
			swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			if (HeliodorEntity.strike(t, damageSources().mobAttack(this), 4) && carry() == 1) {
				entityData.set(CARRY, 2);
				DoomFx.sound(level, position(), SoundEvents.SOUL_ESCAPE.value(), 1.4f, 1.2f);
			}
		}
	}

	/** Back into the ground. */
	public void fall() {
		if (level() instanceof ServerLevel level) {
			DoomFx.forced(level, ParticleTypes.SOUL, position().add(0, 0.8, 0), 6, 0.25, 0.03);
			DoomFx.forced(level, ParticleTypes.LARGE_SMOKE, position().add(0, 0.6, 0), 6, 0.25, 0.02);
		}
		discard();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return !DoomCombat.isDoomSide(source.getEntity()) && super.hurt(source, amount);
	}

	@Override
	public void die(DamageSource source) {
		if (level() instanceof ServerLevel level && flame()) {
			DoomFx.sound(level, position(), SoundEvents.SOUL_ESCAPE.value(), 2, 0.6f);
			for (DamnedSoulEntity s : level.getEntitiesOfClass(DamnedSoulEntity.class, getBoundingBox().inflate(64), s -> s != this && java.util.Objects.equals(s.master, master))) {
				s.fall();
			}
		}
		fall();
	}

	@Override
	protected boolean shouldDropLoot() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	protected boolean isSunBurnTick() {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.VEX_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VEX_HURT;
	}

	@Override
	public float getVoicePitch() {
		return 0.6f;
	}
}
