package com.projecthero.mod.space.mob;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 space phase 3: what every space mob shares. Player-model humanoids (the client draws each with its own skin), plain
 * hostile targeting -- they go for players and for whoever hurt them (and call the rest of their kind in), never for pets or
 * golems on their own -- and a small synced "action" byte the renderer reads for poses (aiming, charging, camouflage...).
 */
public abstract class SpaceHostile extends Monster {
	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(SpaceHostile.class, EntityDataSerializers.BYTE);

	public static final byte ACTION_NONE = 0;
	/** A ranged mob is aiming (arm raised). */
	public static final byte ACTION_AIM = 1;

	protected SpaceHostile(EntityType<? extends SpaceHostile> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, ACTION_NONE);
	}

	public byte action() {
		return entityData.get(DATA_ACTION);
	}

	public void setAction(byte a) {
		if (entityData.get(DATA_ACTION) != a) {
			entityData.set(DATA_ACTION, a);
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		registerCombatGoals();
		registerIdleGoals();
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, getClass()).setAlertOthers(getClass()));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	/** Priorities 1-5: how it fights. */
	protected abstract void registerCombatGoals();

	/** Priority 6-7: how it wanders. */
	protected abstract void registerIdleGoals();

	protected abstract SoundEvent ambient();

	protected abstract SoundEvent hurt();

	protected abstract SoundEvent death();

	@Override
	protected SoundEvent getAmbientSound() {
		return ambient();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return hurt();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return death();
	}

	@Override
	public int getAmbientSoundInterval() {
		return 200;
	}
}
