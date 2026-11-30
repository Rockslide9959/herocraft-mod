package com.projecthero.mod.space.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import com.projecthero.mod.space.SpaceBlocks;

/**
 * v0.17.7 space phase 3: the <b>Cryo Stalker</b> -- an ice-armoured humanoid of the icy moon, pale blue-white crystal plates
 * over a dark body, frost-white eyes. Two rules make it dangerous:
 * <ul>
 *   <li><b>Freeze hits.</b> A hit chills ({@link #CHILL_TICKS} of Slowness II); a hit on someone already slowed freezes them
 *       solid for {@link #FREEZE_TICKS} ticks (rooted, the powder-snow frost overlay), at most once every
 *       {@link #FREEZE_COOLDOWN} ticks per Stalker.</li>
 *   <li><b>It blends in on ice.</b> Standing still on ice with nobody to hunt for {@link #CAMO_DELAY} ticks, it goes
 *       {@linkplain #camouflaged() camouflaged} -- nearly transparent and silent ({@code SpaceMobRenderer} draws it at a fifth
 *       of its opacity). Its first hit out of camouflage deals {@link #AMBUSH_BONUS} times damage.</li>
 * </ul>
 */
public class CryoStalkerEntity extends SpaceHostile {
	public static final int CHILL_TICKS = 60;
	public static final int FREEZE_TICKS = 30;
	public static final int FREEZE_COOLDOWN = 120;
	public static final int CAMO_DELAY = 40;
	public static final float AMBUSH_BONUS = 1.5f;

	private static final EntityDataAccessor<Boolean> DATA_CAMO = SynchedEntityData.defineId(CryoStalkerEntity.class, EntityDataSerializers.BOOLEAN);

	private int stillTicks;
	private long lastFreeze = -10_000L;
	/** The next hit is an ambush (it came out of camouflage to make it). */
	private boolean ambushReady;

	public CryoStalkerEntity(EntityType<? extends CryoStalkerEntity> type, Level level) {
		super(type, level);
		this.xpReward = 9;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 32.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_CAMO, false);
	}

	public boolean camouflaged() {
		return entityData.get(DATA_CAMO);
	}

	public void setCamouflaged(boolean camo) {
		if (camo && !camouflaged()) {
			ambushReady = true;
		}
		entityData.set(DATA_CAMO, camo);
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, false));
	}

	@Override
	protected void registerIdleGoals() {
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6, 0.002f) {
			@Override
			public boolean canUse() {
				return !camouflaged() && super.canUse();
			}
		});
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	@Override
	public boolean isSilent() {
		return camouflaged() || super.isSilent();
	}

	/** Ice it can hide on: vanilla ice and snow, Cryo Ice, Frozen Methane. */
	public static boolean isIce(BlockState s) {
		return s.is(BlockTags.ICE) || s.is(BlockTags.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)
				|| (SpaceBlocks.CRYO_ICE != null && s.is(SpaceBlocks.CRYO_ICE)) || (SpaceBlocks.FROZEN_METHANE != null && s.is(SpaceBlocks.FROZEN_METHANE));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide) {
			return;
		}
		boolean still = getDeltaMovement().horizontalDistanceSqr() < 1.0e-4;
		BlockState under = level().getBlockState(BlockPos.containing(getX(), getY() - 0.2, getZ()));
		if (getTarget() == null && still && isIce(under)) {
			if (++stillTicks >= CAMO_DELAY && !camouflaged()) {
				setCamouflaged(true);
			}
		} else {
			stillTicks = 0;
			if (camouflaged() && (getTarget() != null || !isIce(under))) {
				setCamouflaged(false);
				if (level() instanceof ServerLevel server) {
					server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), getX(), getY() + 1.0, getZ(),
							18, 0.3, 0.6, 0.3, 0.1);
				}
			}
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hit = super.hurt(source, amount);
		if (hit && camouflaged()) {
			setCamouflaged(false);
			ambushReady = false; // found out: no ambush
		}
		return hit;
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		float base = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
		boolean ambush = ambushReady;
		if (ambush) {
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(base * AMBUSH_BONUS);
		}
		boolean hit;
		try {
			hit = super.doHurtTarget(target);
		} finally {
			if (ambush) {
				getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(base);
			}
		}
		ambushReady = false;
		if (hit && target instanceof LivingEntity victim && level() instanceof ServerLevel server) {
			freezeHit(server, victim);
		}
		return hit;
	}

	/** The chill / freeze rule (public for tests). */
	public void freezeHit(ServerLevel server, LivingEntity victim) {
		long now = server.getGameTime();
		if (victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && now - lastFreeze >= FREEZE_COOLDOWN) {
			lastFreeze = now;
			victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FREEZE_TICKS, 6, false, true), this);
			victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + FREEZE_TICKS));
			victim.setDeltaMovement(0, Math.min(0, victim.getDeltaMovement().y), 0);
			victim.hurtMarked = true;
			server.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 24, 0.35, 0.6, 0.35, 0.02);
			server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SpaceMobSounds.STALKER_FREEZE, SoundSource.HOSTILE, 1.0f, 1.0f);
		} else {
			victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CHILL_TICKS, 1, false, true), this);
			server.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 6, 0.3, 0.4, 0.3, 0.01);
		}
	}

	/** Did the last {@link #freezeHit} freeze (tests)? */
	public boolean frozeRecently(long now) {
		return now - lastFreeze < 2;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Camouflaged", camouflaged());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(DATA_CAMO, tag.getBoolean("Camouflaged"));
	}

	@Override
	protected SoundEvent ambient() {
		return SpaceMobSounds.STALKER_AMBIENT;
	}

	@Override
	protected SoundEvent hurt() {
		return SpaceMobSounds.STALKER_HURT;
	}

	@Override
	protected SoundEvent death() {
		return SpaceMobSounds.STALKER_DEATH;
	}
}
